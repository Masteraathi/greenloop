"""Private object storage abstraction (local disk with HMAC-signed URLs)."""

from __future__ import annotations

from pathlib import Path
from uuid import uuid4

from app.core.config import settings
from app.core.security import sign_media_key, verify_media_signature


class LocalSignedStorage:
    """Stores proof and post media privately on disk and issues expiring signed URLs."""

    def __init__(self, base_dir: Path | None = None) -> None:
        self.base_dir = base_dir or settings.storage_dir
        self.base_dir.mkdir(parents=True, exist_ok=True)

    def save_bytes(self, folder: str, extension: str, content: bytes) -> str:
        safe_ext = extension.lstrip(".").lower() or "bin"
        key = f"{folder}/{uuid4().hex}.{safe_ext}"
        dest = self.base_dir / key
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(content)
        return key

    def read_bytes(self, storage_key: str) -> bytes:
        target = (self.base_dir / storage_key).resolve()
        if not str(target).startswith(str(self.base_dir.resolve())) or not target.exists():
            raise FileNotFoundError(storage_key)
        return target.read_bytes()

    def build_signed_url(self, storage_key: str, base_url: str = "") -> str:
        sig, exp = sign_media_key(storage_key)
        prefix = base_url.rstrip("/")
        return f"{prefix}/api/v1/proofs/media?key={storage_key}&exp={exp}&sig={sig}"

    @staticmethod
    def verify_signed_params(storage_key: str, exp: int, sig: str) -> bool:
        return verify_media_signature(storage_key, exp, sig)


storage = LocalSignedStorage()
