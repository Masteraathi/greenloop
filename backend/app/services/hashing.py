"""SHA-256 hashing utilities for duplicate proof and media detection."""

from __future__ import annotations

import hashlib


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()
