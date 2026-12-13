from __future__ import annotations

import base64
import tempfile
import unittest
from pathlib import Path

from fastapi.testclient import TestClient
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

import jarvis_host.api as api
from jarvis_host.store import HostStore


class PairingApiTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        api.store = HostStore(Path(self.temp.name) / "api.sqlite3")
        self.client = TestClient(api.app)
        self.private_key = ec.generate_private_key(ec.SECP256R1())
        self.public_pem = self.private_key.public_key().public_bytes(
            serialization.Encoding.PEM,
            serialization.PublicFormat.SubjectPublicKeyInfo,
        ).decode()

    def tearDown(self):
        self.client.close()
        self.temp.cleanup()

    def test_identity_is_stable_and_contains_no_secrets(self):
        first = self.client.get("/v1/host/identity").json()
        second = self.client.get("/v1/host/identity").json()
        self.assertEqual(first["host_id"], second["host_id"])
        self.assertEqual(first["protocol_version"], "1")
        self.assertNotIn("access_token", first)

    def test_pairing_requires_owner_approval(self):
        code, _ = api.store.issue_pairing_code()
        challenge = self.client.post("/v1/pair/challenge", json={
            "pairing_code": code,
            "device_id": "realme-xt",
            "device_name": "Realme XT",
            "public_key_pem": self.public_pem,
        })
        self.assertEqual(challenge.status_code, 200)
        payload = challenge.json()
        signature = self.private_key.sign(payload["payload"].encode(), ec.ECDSA(hashes.SHA256()))
        complete = self.client.post("/v1/pair/complete", json={
            "challenge_id": payload["challenge_id"],
            "signature": base64.b64encode(signature).decode(),
        })
        self.assertEqual(complete.status_code, 400)
        self.assertIn("not approved", complete.json()["detail"])


if __name__ == "__main__":
    unittest.main(verbosity=2)
