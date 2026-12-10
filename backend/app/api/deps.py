"""FastAPI dependencies for authentication and role-based access control."""

from __future__ import annotations

from typing import Annotated

import jwt
from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session

from app.core.security import decode_access_token
from app.db.models import User
from app.db.session import get_db

bearer_scheme = HTTPBearer(auto_error=False)


def get_current_user(
    creds: Annotated[HTTPAuthorizationCredentials | None, Depends(bearer_scheme)],
    db: Annotated[Session, Depends(get_db)],
) -> User:
    if creds is None:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Missing authentication token")
    try:
        payload = decode_access_token(creds.credentials)
        user_id = payload.get("sub")
    except jwt.PyJWTError as exc:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid token") from exc
    if not user_id:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid token subject")
    user = db.get(User, user_id)
    if not user or user.is_deleted:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="User not found")
    return user


def require_consumer(user: Annotated[User, Depends(get_current_user)]) -> User:
    if user.role != "consumer":
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Consumer access required")
    return user


def require_brand_staff(
    min_role: str = "brand_viewer",
):
    hierarchy = {"brand_viewer": 1, "brand_editor": 2, "brand_admin": 3}

    def _checker(user: Annotated[User, Depends(get_current_user)]) -> User:
        if user.role not in hierarchy or not user.brand_id:
            raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Brand staff access required")
        if hierarchy[user.role] < hierarchy[min_role]:
            raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail=f"Requires {min_role} role")
        return user

    return _checker


def require_platform_admin(user: Annotated[User, Depends(get_current_user)]) -> User:
    if user.role != "platform_admin":
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Platform admin access required")
    return user
