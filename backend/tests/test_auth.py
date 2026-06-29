from pathlib import Path

import pytest
from fastapi.testclient import TestClient

from app.api.dependencies import require_authenticated_user
from app.core.config import settings
from app.data.auth_database import AuthDatabase, provide_auth_database
from app.main import app


@pytest.fixture
def auth_database(tmp_path: Path, monkeypatch) -> AuthDatabase:
    monkeypatch.setattr(settings, "jwt_secret", "test-secret-that-is-longer-than-32-characters")
    monkeypatch.setattr(settings, "registration_invite_code", "invite-2026")
    monkeypatch.setattr(settings, "max_registered_users", 30)
    database = AuthDatabase(tmp_path / "auth.db")
    database.initialize()
    app.dependency_overrides[provide_auth_database] = lambda: database
    yield database
    app.dependency_overrides.pop(provide_auth_database, None)


def test_register_hashes_password_and_returns_token(auth_database: AuthDatabase) -> None:
    client = TestClient(app)

    response = client.post(
        "/api/v1/auth/register",
        json={"username": "Student_01", "password": "password123", "invite_code": "invite-2026"},
    )

    assert response.status_code == 201
    assert response.json()["access_token"]
    assert response.json()["expires_in"] == settings.jwt_expire_minutes * 60
    assert response.json()["user"]["username"] == "student_01"
    stored_user = auth_database.get_user_by_username("student_01")
    assert stored_user is not None
    assert stored_user.password_hash != "password123"


def test_register_rejects_invalid_invite_and_duplicate_username(
        auth_database: AuthDatabase,
) -> None:
    client = TestClient(app)
    invalid_invite = client.post(
        "/api/v1/auth/register",
        json={"username": "student01", "password": "password123", "invite_code": "wrong"},
    )
    first = client.post(
        "/api/v1/auth/register",
        json={"username": "student01", "password": "password123", "invite_code": "invite-2026"},
    )
    duplicate = client.post(
        "/api/v1/auth/register",
        json={"username": "STUDENT01", "password": "password456", "invite_code": "invite-2026"},
    )

    assert invalid_invite.status_code == 403
    assert first.status_code == 201
    assert duplicate.status_code == 409


def test_login_rejects_wrong_password_and_accepts_registered_user(
        auth_database: AuthDatabase,
) -> None:
    client = TestClient(app)
    client.post(
        "/api/v1/auth/register",
        json={"username": "student01", "password": "password123", "invite_code": "invite-2026"},
    )

    rejected = client.post(
        "/api/v1/auth/login",
        json={"username": "student01", "password": "not-the-password"},
    )
    accepted = client.post(
        "/api/v1/auth/login",
        json={"username": "student01", "password": "password123"},
    )

    assert rejected.status_code == 401
    assert accepted.status_code == 200
    assert accepted.json()["access_token"]


def test_ai_routes_require_valid_bearer_token(auth_database: AuthDatabase) -> None:
    app.dependency_overrides.pop(require_authenticated_user, None)
    client = TestClient(app)
    missing_token = client.post(
        "/api/v1/ai/chat",
        json={"messages": [{"role": "user", "content": "你好"}]},
    )
    registration = client.post(
        "/api/v1/auth/register",
        json={"username": "student01", "password": "password123", "invite_code": "invite-2026"},
    )
    token = registration.json()["access_token"]
    authenticated = client.post(
        "/api/v1/ai/chat",
        headers={"Authorization": f"Bearer {token}"},
        json={"messages": [{"role": "user", "content": "你好"}]},
    )

    assert missing_token.status_code == 401
    assert missing_token.headers["www-authenticate"] == "Bearer"
    assert authenticated.status_code == 200
    assert authenticated.json()["model"] == "local-rule"


def test_me_returns_identity_from_token(auth_database: AuthDatabase) -> None:
    app.dependency_overrides.pop(require_authenticated_user, None)
    client = TestClient(app)
    registration = client.post(
        "/api/v1/auth/register",
        json={"username": "student01", "password": "password123", "invite_code": "invite-2026"},
    )

    response = client.get(
        "/api/v1/auth/me",
        headers={"Authorization": f"Bearer {registration.json()['access_token']}"},
    )

    assert response.status_code == 200
    assert response.json()["username"] == "student01"
