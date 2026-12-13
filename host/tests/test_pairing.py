from __future__ import annotations

import base64
import hashlib
import sqlite3
import tempfile
import unittest
from pathlib import Path

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

from jarvis_host.store import HostStore, PairingError


class PairingTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.store = HostStore(Path(self.temp.name) / "host.sqlite3")
        self.private_key = ec.generate_private_key(ec.SECP256R1())
        self.public_pem = self.private_key.public_key().public_bytes(
            serialization.Encoding.PEM,
            serialization.PublicFormat.SubjectPublicKeyInfo,
        ).decode()

    def tearDown(self):
        self.temp.cleanup()

    def _challenge(self):
        code, _ = self.store.issue_pairing_code()
        return self.store.begin_pairing(code, "realme-xt", "Realme XT", self.public_pem)

    def test_owner_approval_and_key_possession_are_both_required(self):
        challenge = self._challenge()
        signature = self.private_key.sign(challenge["payload"].encode(), ec.ECDSA(hashes.SHA256()))
        encoded = base64.b64encode(signature).decode()
        with self.assertRaisesRegex(PairingError, "has not approved"):
            self.store.complete_pairing(challenge["challenge_id"], encoded)
        self.store.approve_pairing(challenge["challenge_id"])
        result = self.store.complete_pairing(challenge["challenge_id"], encoded)
        self.assertEqual(result["device_id"], "realme-xt")
        self.assertEqual(result["token_type"], "Bearer")
        self.assertNotIn(result["access_token"], str(self.store.active_devices()))

    def test_pairing_code_is_single_use(self):
        code, _ = self.store.issue_pairing_code()
        self.store.begin_pairing(code, "phone-a", "Phone A", self.public_pem)
        with self.assertRaisesRegex(PairingError, "invalid, expired, or already used"):
            self.store.begin_pairing(code, "phone-b", "Phone B", self.public_pem)

    def test_bad_signature_is_rejected(self):
        challenge = self._challenge()
        self.store.approve_pairing(challenge["challenge_id"])
        other = ec.generate_private_key(ec.SECP256R1())
        signature = other.sign(challenge["payload"].encode(), ec.ECDSA(hashes.SHA256()))
        with self.assertRaisesRegex(PairingError, "proof-of-possession"):
            self.store.complete_pairing(challenge["challenge_id"], base64.b64encode(signature).decode())

    def test_challenge_cannot_be_replayed(self):
        challenge = self._challenge()
        self.store.approve_pairing(challenge["challenge_id"])
        signature = self.private_key.sign(challenge["payload"].encode(), ec.ECDSA(hashes.SHA256()))
        self.store.complete_pairing(challenge["challenge_id"], base64.b64encode(signature).decode())
        with self.assertRaisesRegex(PairingError, "already completed"):
            self.store.complete_pairing(challenge["challenge_id"], base64.b64encode(signature).decode())

    def test_revoke_device(self):
        challenge = self._challenge()
        self.store.approve_pairing(challenge["challenge_id"])
        signature = self.private_key.sign(challenge["payload"].encode(), ec.ECDSA(hashes.SHA256()))
        self.store.complete_pairing(challenge["challenge_id"], base64.b64encode(signature).decode())
        self.store.revoke_device("realme-xt")
        self.assertEqual(self.store.active_devices(), [])

    def test_active_device_id_cannot_be_silently_replaced(self):
        challenge = self._challenge()
        self.store.approve_pairing(challenge["challenge_id"])
        signature = self.private_key.sign(challenge["payload"].encode(), ec.ECDSA(hashes.SHA256()))
        self.store.complete_pairing(challenge["challenge_id"], base64.b64encode(signature).decode())
        second = self._challenge()
        self.store.approve_pairing(second["challenge_id"])
        signature2 = self.private_key.sign(second["payload"].encode(), ec.ECDSA(hashes.SHA256()))
        with self.assertRaisesRegex(PairingError, "already paired"):
            self.store.complete_pairing(second["challenge_id"], base64.b64encode(signature2).decode())

    def test_bearer_token_is_stored_only_as_hash(self):
        challenge = self._challenge()
        self.store.approve_pairing(challenge["challenge_id"])
        signature = self.private_key.sign(challenge["payload"].encode(), ec.ECDSA(hashes.SHA256()))
        result = self.store.complete_pairing(challenge["challenge_id"], base64.b64encode(signature).decode())
        with sqlite3.connect(self.store.database) as db:
            stored = db.execute("SELECT token_hash FROM devices WHERE device_id='realme-xt'").fetchone()[0]
        self.assertEqual(stored, hashlib.sha256(result["access_token"].encode()).hexdigest())
        self.assertNotEqual(stored, result["access_token"])

    def test_non_p256_public_keys_are_rejected(self):
        bad = ec.generate_private_key(ec.SECP384R1()).public_key().public_bytes(
            serialization.Encoding.PEM,
            serialization.PublicFormat.SubjectPublicKeyInfo,
        ).decode()
        code, _ = self.store.issue_pairing_code()
        with self.assertRaisesRegex(PairingError, "P-256"):
            self.store.begin_pairing(code, "phone-a", "Phone A", bad)


if __name__ == "__main__":
    unittest.main(verbosity=2)
