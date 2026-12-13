from __future__ import annotations

import hashlib
import os
import secrets
import sqlite3
import time
import uuid
from pathlib import Path
from typing import Any

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import ec


class PairingError(ValueError):
    """A safe, user-displayable pairing rejection."""


def _sha256(value: str) -> str:
    return hashlib.sha256(value.encode("utf-8")).hexdigest()


def _load_device_key(pem: str):
    if len(pem.encode("utf-8")) > 4096:
        raise PairingError("Device public key is too large.")
    try:
        key = serialization.load_pem_public_key(pem.encode("utf-8"))
    except (ValueError, TypeError) as exc:
        raise PairingError("Device public key is invalid.") from exc
    if not isinstance(key, ec.EllipticCurvePublicKey) or not isinstance(key.curve, ec.SECP256R1):
        raise PairingError("Device key must be an ECDSA P-256 public key.")
    return key


class HostStore:
    """SQLite-backed host identity, one-time pairing and device registry."""

    def __init__(self, database: str | Path = "jarvis-host.sqlite3"):
        self.database = str(database)
        Path(self.database).parent.mkdir(parents=True, exist_ok=True) if self.database != ":memory:" else None
        self._initialize()
        if self.database != ":memory:":
            # The database contains device public keys and hashed bearer tokens.
            # Restrict the main database file to the owning OS account where supported.
            try:
                os.chmod(self.database, 0o600)
            except OSError:
                pass

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self.database, timeout=10, isolation_level=None)
        connection.row_factory = sqlite3.Row
        connection.execute("PRAGMA foreign_keys=ON")
        connection.execute("PRAGMA journal_mode=WAL")
        return connection

    def _initialize(self) -> None:
        with self._connect() as db:
            db.executescript("""
                CREATE TABLE IF NOT EXISTS host_meta (
                    key TEXT PRIMARY KEY,
                    value TEXT NOT NULL
                );
                CREATE TABLE IF NOT EXISTS pairing_codes (
                    id TEXT PRIMARY KEY,
                    code_hash TEXT NOT NULL UNIQUE,
                    expires_at INTEGER NOT NULL,
                    consumed INTEGER NOT NULL DEFAULT 0
                );
                CREATE TABLE IF NOT EXISTS pairing_challenges (
                    id TEXT PRIMARY KEY,
                    device_id TEXT NOT NULL,
                    device_name TEXT NOT NULL,
                    public_key_pem TEXT NOT NULL,
                    nonce_b64 TEXT NOT NULL,
                    payload TEXT NOT NULL,
                    expires_at INTEGER NOT NULL,
                    approved INTEGER NOT NULL DEFAULT 0,
                    completed INTEGER NOT NULL DEFAULT 0
                );
                CREATE TABLE IF NOT EXISTS devices (
                    device_id TEXT PRIMARY KEY,
                    device_name TEXT NOT NULL,
                    public_key_pem TEXT NOT NULL,
                    token_hash TEXT NOT NULL UNIQUE,
                    scopes TEXT NOT NULL,
                    created_at INTEGER NOT NULL,
                    revoked_at INTEGER
                );
            """)
            row = db.execute("SELECT value FROM host_meta WHERE key='host_id'").fetchone()
            if row is None:
                db.execute("INSERT INTO host_meta(key,value) VALUES('host_id',?)", (str(uuid.uuid4()),))

    @property
    def host_id(self) -> str:
        with self._connect() as db:
            return db.execute("SELECT value FROM host_meta WHERE key='host_id'").fetchone()["value"]

    def issue_pairing_code(self, ttl_seconds: int = 300) -> tuple[str, int]:
        if not 30 <= ttl_seconds <= 900:
            raise PairingError("Pairing-code lifetime must be between 30 and 900 seconds.")
        code = secrets.token_urlsafe(24)
        expires = int(time.time()) + ttl_seconds
        with self._connect() as db:
            db.execute("DELETE FROM pairing_codes")
            db.execute(
                "INSERT INTO pairing_codes(id,code_hash,expires_at) VALUES(?,?,?)",
                (str(uuid.uuid4()), _sha256(code), expires),
            )
        return code, expires

    def begin_pairing(self, code: str, device_id: str, device_name: str, public_key_pem: str) -> dict[str, Any]:
        if not (1 <= len(device_id) <= 96) or not all(c.isalnum() or c in "-_." for c in device_id):
            raise PairingError("Device identifier is invalid.")
        if not (1 <= len(device_name.strip()) <= 80):
            raise PairingError("Device name must contain 1 to 80 characters.")
        _load_device_key(public_key_pem)
        now = int(time.time())
        challenge_id = str(uuid.uuid4())
        nonce_b64 = secrets.token_urlsafe(32)
        expires = now + 120
        payload = "\n".join((
            "JARVIS-PAIR-V1", self.host_id, challenge_id, nonce_b64,
            device_id, str(now), str(expires),
        ))
        with self._connect() as db:
            db.execute("BEGIN IMMEDIATE")
            row = db.execute(
                "SELECT id,expires_at,consumed FROM pairing_codes WHERE code_hash=?",
                (_sha256(code),),
            ).fetchone()
            if row is None or row["consumed"] or row["expires_at"] < now:
                db.rollback()
                raise PairingError("Pairing code is invalid, expired, or already used.")
            db.execute("UPDATE pairing_codes SET consumed=1 WHERE id=?", (row["id"],))
            db.execute(
                """INSERT INTO pairing_challenges
                   (id,device_id,device_name,public_key_pem,nonce_b64,payload,expires_at)
                   VALUES(?,?,?,?,?,?,?)""",
                (challenge_id, device_id, device_name.strip(), public_key_pem, nonce_b64, payload, expires),
            )
            db.commit()
        return {
            "host_id": self.host_id,
            "challenge_id": challenge_id,
            "nonce": nonce_b64,
            "payload": payload,
            "expires_at": expires,
        }

    def pending_pairings(self) -> list[dict[str, Any]]:
        with self._connect() as db:
            rows = db.execute(
                """SELECT id,device_id,device_name,expires_at,approved
                   FROM pairing_challenges WHERE completed=0 ORDER BY expires_at"""
            ).fetchall()
        return [dict(row) for row in rows]

    def approve_pairing(self, challenge_id: str) -> None:
        with self._connect() as db:
            cursor = db.execute(
                """UPDATE pairing_challenges SET approved=1
                   WHERE id=? AND completed=0 AND expires_at>=?""",
                (challenge_id, int(time.time())),
            )
            if cursor.rowcount != 1:
                raise PairingError("Pending pairing was not found or has expired.")

    def complete_pairing(self, challenge_id: str, signature_b64: str) -> dict[str, Any]:
        from base64 import b64decode
        from cryptography.exceptions import InvalidSignature
        from cryptography.hazmat.primitives import hashes
        from cryptography.hazmat.primitives.asymmetric import ec

        if len(signature_b64) > 512:
            raise PairingError("Pairing signature is invalid.")
        with self._connect() as db:
            db.execute("BEGIN IMMEDIATE")
            row = db.execute(
                "SELECT * FROM pairing_challenges WHERE id=?",
                (challenge_id,),
            ).fetchone()
            if row is None or row["completed"] or row["expires_at"] < int(time.time()):
                db.rollback()
                raise PairingError("Pairing challenge is missing, expired, or already completed.")
            if not row["approved"]:
                db.rollback()
                raise PairingError("The host owner has not approved this device.")
            try:
                signature = b64decode(signature_b64, validate=True)
                _load_device_key(row["public_key_pem"]).verify(
                    signature, row["payload"].encode("utf-8"),
                    ec.ECDSA(hashes.SHA256()),
                )
            except (ValueError, InvalidSignature, TypeError) as exc:
                db.rollback()
                raise PairingError("Device proof-of-possession failed.") from exc

            existing = db.execute(
                "SELECT revoked_at FROM devices WHERE device_id=?", (row["device_id"],)
            ).fetchone()
            if existing is not None and existing["revoked_at"] is None:
                db.rollback()
                raise PairingError("This device ID is already paired. Revoke it before pairing again.")
            token = secrets.token_urlsafe(32)
            scopes = "host:read,chat:propose,tasks:read,tasks:propose,approvals:read"
            db.execute(
                """INSERT INTO devices
                   (device_id,device_name,public_key_pem,token_hash,scopes,created_at,revoked_at)
                   VALUES(?,?,?,?,?,?,NULL)
                   ON CONFLICT(device_id) DO UPDATE SET
                     device_name=excluded.device_name,
                     public_key_pem=excluded.public_key_pem,
                     token_hash=excluded.token_hash,
                     scopes=excluded.scopes,
                     created_at=excluded.created_at,
                     revoked_at=NULL""",
                (row["device_id"], row["device_name"], row["public_key_pem"],
                 _sha256(token), scopes, int(time.time())),
            )
            db.execute("UPDATE pairing_challenges SET completed=1 WHERE id=?", (challenge_id,))
            db.commit()
        return {"device_id": row["device_id"], "access_token": token, "token_type": "Bearer", "scopes": scopes.split(",")}

    def revoke_device(self, device_id: str) -> None:
        with self._connect() as db:
            cursor = db.execute(
                "UPDATE devices SET revoked_at=? WHERE device_id=? AND revoked_at IS NULL",
                (int(time.time()), device_id),
            )
            if cursor.rowcount != 1:
                raise PairingError("Active device was not found.")

    def active_devices(self) -> list[dict[str, Any]]:
        with self._connect() as db:
            rows = db.execute(
                "SELECT device_id,device_name,created_at,scopes FROM devices WHERE revoked_at IS NULL ORDER BY created_at"
            ).fetchall()
        return [dict(row) for row in rows]
