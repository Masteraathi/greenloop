"""FastAPI application entrypoint for GreenLoop."""

from __future__ import annotations

from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.api import (
    admin,
    auth,
    brand,
    events,
    feed,
    follows,
    impact,
    leaderboard,
    posts,
    products,
    profiles,
    proofs,
    reports,
    rewards,
)
from app.core.config import settings
from app.db.seed import seed_database
from app.db.session import Base, SessionLocal, engine


@asynccontextmanager
async def lifespan(_: FastAPI):
    Base.metadata.create_all(bind=engine)
    db = SessionLocal()
    try:
        seed_database(db)
    finally:
        db.close()
    yield


app = FastAPI(title=settings.app_name, version="0.1.0", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.cors_origins,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

API_PREFIX = "/api/v1"
for router in [
    auth.router,
    products.router,
    events.router,
    proofs.router,
    rewards.router,
    impact.router,
    profiles.router,
    follows.router,
    posts.router,
    feed.router,
    leaderboard.router,
    reports.router,
    brand.router,
    admin.router,
]:
    app.include_router(router, prefix=API_PREFIX)


@app.get("/healthz")
def healthz() -> dict:
    return {"status": "ok", "service": "greenloop-backend"}
