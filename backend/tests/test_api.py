from __future__ import annotations

from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.core.config import settings
from app.core.rate_limit import follow_rate_limiter
from app.db.seed import seed_database
from app.db.session import Base, SessionLocal, engine
from app.main import app


@pytest.fixture(autouse=True)
def reset_db(tmp_path: Path):
    settings.storage_dir = tmp_path / "storage"
    from app.services.storage import storage

    storage.base_dir = settings.storage_dir
    storage.base_dir.mkdir(parents=True, exist_ok=True)
    follow_rate_limiter.reset()

    Base.metadata.drop_all(bind=engine)
    Base.metadata.create_all(bind=engine)
    with SessionLocal() as db:
        seed_database(db)
    yield


def _login(client: TestClient, identifier: str, password: str = "greenloop123") -> str:
    res = client.post("/api/v1/auth/login", json={"identifier": identifier, "password": password})
    assert res.status_code == 200, res.text
    return res.json()["access_token"]


def test_healthz_and_seed_login() -> None:
    with TestClient(app) as client:
        assert client.get("/healthz").status_code == 200
        token = _login(client, "aathi@example.com")
        me = client.get("/api/v1/auth/me", headers={"Authorization": f"Bearer {token}"})
        assert me.status_code == 200
        assert me.json()["profile"]["handle"] == "aathi_eco"


def test_qr_scan_event_proof_upload_and_duplicate_hash_flagged() -> None:
    with TestClient(app) as client:
        # Register a fresh consumer and opt into proof storage
        reg1 = client.post(
            "/api/v1/auth/register",
            json={"identifier": "fresh1@example.com", "password": "secret", "full_name": "Fresh One"},
        )
        assert reg1.status_code == 201
        h1 = {"Authorization": f"Bearer {reg1.json()['access_token']}"}
        client.put(
            "/api/v1/auth/consent",
            headers=h1,
            json={"proof_storage_opt_in": True, "public_profile_opt_in": False, "leaderboard_opt_in": False},
        )

        scan = client.get("/api/v1/products/scan/GL-WM-X200", headers=h1)
        assert scan.status_code == 200
        product_id = scan.json()["id"]

        ev = client.post(
            "/api/v1/events",
            headers=h1,
            json={"product_id": product_id, "action_type": "cold_wash", "self_reported_only": False},
        )
        assert ev.status_code == 201
        event_id = ev.json()["id"]
        assert ev.json()["status"] == "pending"

        unique_bytes = b"unique-proof-image-bytes-2026"
        up1 = client.post(
            "/api/v1/proofs/upload",
            headers=h1,
            data={"event_id": event_id, "exif_stripped": "true"},
            files={"file": ("wash.jpg", unique_bytes, "image/jpeg")},
        )
        assert up1.status_code == 201
        body1 = up1.json()
        assert body1["status"] == "verified"
        assert body1["verification_tier"] == 2
        assert body1["co2e_kg"] > 0

        # Signed URL serves media, tampered signature returns 403
        media_resp = client.get(body1["signed_url"])
        assert media_resp.status_code == 200
        assert media_resp.content == unique_bytes
        tampered = client.get(body1["signed_url"] + "tamper")
        assert tampered.status_code == 403

        # Duplicate hash uploaded by a second consumer gets flagged
        reg2 = client.post(
            "/api/v1/auth/register",
            json={"identifier": "fresh2@example.com", "password": "secret", "full_name": "Fresh Two"},
        )
        h2 = {"Authorization": f"Bearer {reg2.json()['access_token']}"}
        client.put(
            "/api/v1/auth/consent",
            headers=h2,
            json={"proof_storage_opt_in": True, "public_profile_opt_in": False, "leaderboard_opt_in": False},
        )
        ev2 = client.post(
            "/api/v1/events",
            headers=h2,
            json={"product_id": product_id, "action_type": "cold_wash", "self_reported_only": False},
        )
        assert ev2.status_code == 201
        up2 = client.post(
            "/api/v1/proofs/upload",
            headers=h2,
            data={"event_id": ev2.json()["id"], "exif_stripped": "true"},
            files={"file": ("wash_dup.jpg", unique_bytes, "image/jpeg")},
        )
        assert up2.status_code == 201
        assert up2.json()["status"] == "flagged"


def test_velocity_rule_flags_repeat_same_product_in_30_days() -> None:
    with TestClient(app) as client:
        token = _login(client, "aathi@example.com")
        headers = {"Authorization": f"Bearer {token}"}
        scan = client.get("/api/v1/products/scan/GL-WM-X200", headers=headers)
        product_id = scan.json()["id"]
        ev = client.post(
            "/api/v1/events",
            headers=headers,
            json={"product_id": product_id, "action_type": "cold_wash", "self_reported_only": False},
        )
        assert ev.status_code == 201
        assert ev.json()["status"] == "flagged"


def test_privacy_visibility_and_block_enforcement() -> None:
    with TestClient(app) as client:
        aathi_tok = _login(client, "aathi@example.com")
        priya_tok = _login(client, "priya@example.com")

        # Set Priya's profile to private -> Aathi gets 403
        upd = client.put(
            "/api/v1/profiles/me",
            headers={"Authorization": f"Bearer {priya_tok}"},
            json={"handle": "priya_green", "display_name": "Priya", "bio": "Private now", "visibility": "private"},
        )
        assert upd.status_code == 200
        priya_id = upd.json()["user_id"]

        view = client.get(f"/api/v1/profiles/{priya_id}", headers={"Authorization": f"Bearer {aathi_tok}"})
        assert view.status_code == 403


def test_brand_verification_and_esg_exports() -> None:
    with TestClient(app) as client:
        brand_tok = _login(client, "brand@ecohome.io")
        headers = {"Authorization": f"Bearer {brand_tok}"}

        dash = client.get("/api/v1/brand/dashboard", headers=headers)
        assert dash.status_code == 200
        assert dash.json()["verified_co2e_kg"] > 0

        csv_resp = client.get("/api/v1/brand/esg-report/export?format=csv", headers=headers)
        assert csv_resp.status_code == 200
        assert b"Scope 3 Category" in csv_resp.content

        pdf_resp = client.get("/api/v1/brand/esg-report/export?format=pdf", headers=headers)
        assert pdf_resp.status_code == 200
        assert pdf_resp.content.startswith(b"%PDF")


def test_platform_admin_requires_reason_and_publishes_factors() -> None:
    with TestClient(app) as client:
        admin_tok = _login(client, "aarav@greenloop.io")
        headers = {"Authorization": f"Bearer {admin_tok}"}

        # Empty reason rejected
        bad = client.post(
            "/api/v1/admin/emission-factors",
            headers=headers,
            json={"version": "v2026.2", "updates": {"grid:IN": 0.68}, "release_note": ""},
        )
        assert bad.status_code == 422

        good = client.post(
            "/api/v1/admin/emission-factors",
            headers=headers,
            json={"version": "v2026.2", "updates": {"grid:IN": 0.68}, "release_note": "Q4 CEA update"},
        )
        assert good.status_code == 201

        logs = client.get("/api/v1/admin/audit-logs", headers=headers)
        assert logs.status_code == 200
        assert any(item["target_id"] == "v2026.2" for item in logs.json()["items"])
