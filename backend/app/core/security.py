"""Password hashing, JWT issuance/verification, and HMAC media URL signing."""

from __future__ import annotations

import hashlib
import hmac
import time
from datetime import datetime, timedelta, timezone
from typing import Any

import bcrypt
import jwt

from .config import settings

ALGORITHM = "HS256"


def hash_password(plain: str) -> str:
    return bcrypt.hashpw(plain.encode("utf-8"), bcrypt.gensalt()).decode("utf-8")


def verify_password(plain: str, hashed: str) -> bool:
    try:
        return bcrypt.checkpw(plain.encode("utf-8"), hashed.encode("utf-8"))
    except Exception:
        return False


def create_access_token(subject: str, role: str, extra: dict[str, Any] | None = None) -> str:
    now = datetime.now(timezone.utc)
    payload: dict[str, Any] = {
        "sub": subject,
        "role": role,
        "iat": int(now.timestamp()),
        "exp": int((now + timedelta(minutes=settings.access_token_expire_minutes)).timestamp()),
    }
    if extra:
        payload.update(extra)
    return jwt.encode(payload, settings.secret_key, algorithm=ALGORITHM)


def decode_access_token(token: str) -> dict[str, Any]:
    return jwt.decode(token, settings.secret_key, algorithms=[ALGORITHM])


def sign_media_key(storage_key: str, expires_in_seconds: int | None = None) -> tuple[str, int]:
    """Generate an HMAC-SHA256 signature and expiration timestamp for private media access."""
    ttl = expires_in_seconds or settings.signed_url_ttl_seconds
    exp = int(time.time()) + ttl
    msg = f"{storage_key}:{exp}".encode("utf-8")
    sig = hmac.new(settings.secret_key.encode("utf-8"), msg, hashlib.sha256).hexdigest()
    return sig, exp


def verify_media_signature(storage_key: str, exp: int, sig: str) -> bool:
    """Verify an HMAC-signed media token has not expired or been tampered with."""
    if exp < int(time.time()):
        return False
    msg = f"{storage_key}:{exp}".encode("utf-8")
    expected = hmac.new(settings.secret_key.encode("utf-8"), msg, hashlib.sha256).hexdigest()
    return hmac.compare_digest(expected, sig)
