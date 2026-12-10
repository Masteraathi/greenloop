# GreenLoop

Circularity, verified carbon-avoidance, and sustainability rewards platform.

## Monorepo Structure

- `docs/` — Architecture specification ([greenloop_structure.pdf](docs/greenloop_structure.pdf)) and extracted HTML screen designs (`docs/screens/`).
- `emission-engine/` — Pure Python CO2e calculation, factor versioning, caps, and reward-tier module.
- `backend/` — FastAPI REST service, SQLAlchemy models, Alembic migrations, local signed-URL media storage, and anti-fraud engine.
- `web-dashboard/` — Next.js App Router web portals for **Brand / Organisation Admin** (`/brand/*`) and **Platform Admin** (`/platform/*`).
- `android-app/` — Kotlin + Jetpack Compose consumer mobile application (25 screens, MVVM, Hilt, Retrofit, Room, Paging 3, CameraX, ML Kit, WorkManager).
- `infra/` — Dockerfiles, `docker-compose.yml`, and CI workflows.

## Quick Start (Local Development)

### 1. Emission Engine
```bash
cd emission-engine
pip install -e ".[dev]"
pytest
```

### 2. Backend API
```bash
cd backend
pip install -e ".[dev]"
python -m app.db.seed
uvicorn app.main:app --reload --port 8000
```

### 3. Web Dashboard (Brand Admin & Platform Admin)
```bash
cd web-dashboard
npm install
npm run dev
```
Open `http://localhost:3000/brand` or `http://localhost:3000/platform`.

### 4. Android App
Open `android-app/` in Android Studio or run `./gradlew testDebugUnitTest assembleDebug`.
