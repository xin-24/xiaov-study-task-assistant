import secrets
from dataclasses import dataclass

from app.core.config import settings
from app.core.security import (
    AuthConfigurationError,
    create_access_token,
    hash_user_password,
    validate_jwt_configuration,
    verify_user_password,
)
from app.data.auth_database import AuthDatabase, AuthUserRecord


class InvalidInviteCodeError(RuntimeError):
    """Raised when a user cannot join the closed competition registration."""


class InvalidCredentialsError(RuntimeError):
    """Raised for both unknown usernames and incorrect passwords."""


class DisabledAccountError(RuntimeError):
    """Raised when an existing account has been disabled."""


@dataclass(frozen=True)
class AuthenticatedSession:
    access_token: str
    expires_in: int
    user: AuthUserRecord


class AuthService:
    def __init__(self, database: AuthDatabase) -> None:
        self.database = database

    def register(self, username: str, password: str, invite_code: str) -> AuthenticatedSession:
        self._validate_registration_configuration()
        if not secrets.compare_digest(invite_code, settings.registration_invite_code):
            raise InvalidInviteCodeError("invalid invite code")
        normalized_username = username.strip().lower()
        encoded_password = hash_user_password(password)
        user = self.database.create_user(
            normalized_username,
            encoded_password,
            settings.max_registered_users,
        )
        return self._create_session(user)

    def login(self, username: str, password: str) -> AuthenticatedSession:
        validate_jwt_configuration()
        normalized_username = username.strip().lower()
        user = self.database.get_user_by_username(normalized_username)
        if user is None or not verify_user_password(password, user.password_hash):
            raise InvalidCredentialsError("invalid credentials")
        if not user.enabled:
            raise DisabledAccountError("disabled account")
        self.database.update_last_login(user.id)
        return self._create_session(user)

    def _create_session(self, user: AuthUserRecord) -> AuthenticatedSession:
        token, expires_in = create_access_token(user)
        return AuthenticatedSession(token, expires_in, user)

    def _validate_registration_configuration(self) -> None:
        validate_jwt_configuration()
        if not settings.registration_invite_code:
            raise AuthConfigurationError("未配置REGISTRATION_INVITE_CODE，暂时无法注册")
        if settings.max_registered_users <= 0:
            raise AuthConfigurationError("MAX_REGISTERED_USERS必须大于0")
