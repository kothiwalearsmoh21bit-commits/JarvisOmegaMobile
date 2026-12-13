from __future__ import annotations

import os
from pathlib import Path

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

from .store import HostStore, PairingError

DATABASE = os.environ.get("JARVIS_HOST_DATABASE", "jarvis-host.sqlite3")
store = HostStore(DATABASE)
app = FastAPI(
    title="JARVIS Ω Trusted Host",
    version="0.18.0-dev",
    docs_url=None,
    redoc_url=None,
    openapi_url=None,
)


class PairChallengeRequest(BaseModel):
    pairing_code: str = Field(min_length=20, max_length=128)
    device_id: str = Field(min_length=1, max_length=96)
    device_name: str = Field(min_length=1, max_length=80)
    public_key_pem: str = Field(min_length=80, max_length=4096)


class PairCompleteRequest(BaseModel):
    challenge_id: str = Field(min_length=36, max_length=36)
    signature: str = Field(min_length=20, max_length=512)


def _reject(error: PairingError) -> None:
    raise HTTPException(status_code=400, detail=str(error)) from error


@app.get("/v1/host/identity")
def host_identity():
    return {"host_id": store.host_id, "product": "JARVIS Ω", "protocol_version": "1"}


@app.post("/v1/pair/challenge")
def pair_challenge(request: PairChallengeRequest):
    try:
        return store.begin_pairing(
            request.pairing_code, request.device_id, request.device_name, request.public_key_pem
        )
    except PairingError as error:
        _reject(error)


@app.post("/v1/pair/complete")
def pair_complete(request: PairCompleteRequest):
    try:
        return store.complete_pairing(request.challenge_id, request.signature)
    except PairingError as error:
        _reject(error)
