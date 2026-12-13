from __future__ import annotations

import argparse
import os
import sys
from datetime import datetime, timezone

import uvicorn

from .store import HostStore, PairingError


def _store() -> HostStore:
    return HostStore(os.environ.get("JARVIS_HOST_DATABASE", "jarvis-host.sqlite3"))


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(prog="jarvis-host")
    commands = parser.add_subparsers(dest="command", required=True)

    pair = commands.add_parser("pair", help="Enable one device-pairing attempt.")
    pair.add_argument("--ttl", type=int, default=300)

    commands.add_parser("pending", help="List pending device-pairing requests.")
    approve = commands.add_parser("approve", help="Approve one pending pairing request.")
    approve.add_argument("challenge_id")
    revoke = commands.add_parser("revoke", help="Revoke a paired device.")
    revoke.add_argument("device_id")
    commands.add_parser("devices", help="List active paired devices.")

    serve = commands.add_parser("serve", help="Run the trusted-host API.")
    serve.add_argument("--bind", default="127.0.0.1")
    serve.add_argument("--port", type=int, default=8765)
    serve.add_argument("--tls-cert")
    serve.add_argument("--tls-key")

    args = parser.parse_args(argv)
    store = _store()
    try:
        if args.command == "pair":
            code, expires = store.issue_pairing_code(args.ttl)
            print("Pairing window enabled. Enter this one-time code on the JARVIS mobile app:")
            print(code)
            print("Expires:", datetime.fromtimestamp(expires, timezone.utc).isoformat())
            print("The host owner must still approve the device using: jarvis-host pending / approve.")
            return 0
        if args.command == "pending":
            for item in store.pending_pairings():
                print(f'{item["id"]}  {item["device_name"]} ({item["device_id"]})  approved={bool(item["approved"])}  expires={item["expires_at"]}')
            return 0
        if args.command == "approve":
            store.approve_pairing(args.challenge_id)
            print("Pairing approved. The device must still prove possession of its private key.")
            return 0
        if args.command == "revoke":
            store.revoke_device(args.device_id)
            print("Device revoked.")
            return 0
        if args.command == "devices":
            for item in store.active_devices():
                print(f'{item["device_id"]}  {item["device_name"]}  scopes={item["scopes"]}')
            return 0
        if args.command == "serve":
            remote = args.bind not in {"127.0.0.1", "::1", "localhost"}
            if remote and not (args.tls_cert and args.tls_key):
                parser.error("Non-loopback binding requires both --tls-cert and --tls-key; cleartext LAN serving is forbidden.")
            if bool(args.tls_cert) != bool(args.tls_key):
                parser.error("--tls-cert and --tls-key must be provided together.")
            uvicorn.run(
                "jarvis_host.api:app", host=args.bind, port=args.port,
                ssl_certfile=args.tls_cert, ssl_keyfile=args.tls_key,
                access_log=False,
            )
            return 0
    except PairingError as error:
        print(f"Error: {error}", file=sys.stderr)
        return 2
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
