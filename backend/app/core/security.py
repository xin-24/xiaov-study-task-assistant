from datetime import datetime, timedelta, timezone

import jwt
from pwdlib import PasswordHash

from app.core.config import settings
from app.data.auth_database import AuthUserRecord

password_hash = PasswordHash.recommended()


class AuthConfigurationError(RuntimeError):
    """Raised when required authentication secrets are missing or unsafe."""


class InvalidAccessTokenError(RuntimeError):
    """Raised when an access token cannot be trusted."""


def validate_jwt_configuration() -> None:
    if len(settings.jwt_secret.strip()) < 32:
        raise AuthConfigurationError("JWT_SECRET至少需要32个字符，请在backend/.env中配置")
    if settings.jwt_expire_minutes <= 0:
        raise AuthConfigurationError("JWT_EXPIRE_MINUTES必须大于0")


def hash_user_password(password: str) -> str:
    return password_hash.hash(password)


def verify_user_password(password: str, encoded_password: str) -> bool:
    try:
        return password_hash.verify(password, encoded_password)
    except Exception:
        return False


def create_access_token(user: AuthUserRecord) -> tuple[str, int]:
    validate_jwt_configuration()
    issued_at = datetime.now(timezone.utc)
    expires_in = settings.jwt_expire_minutes * 60
    payload = {
        "sub": str(user.id),
        "username": user.username,
        "iat": issued_at,
        "exp": issued_at + timedelta(seconds=expires_in),
        "iss": settings.jwt_issuer,
    }
    token = jwt.encode(payload, settings.jwt_secret, algorithm="HS256")
    return token, expires_in


def decode_access_token(token: str) -> int:
    validate_jwt_configuration()
    try:
        payload = jwt.decode(
            token,
            settings.jwt_secret,
            algorithms=["HS256"],
            issuer=settings.jwt_issuer,
            options={"require": ["sub", "iat", "exp", "iss"]},
        )
        return int(payload["sub"])
    except (jwt.PyJWTError, KeyError, TypeError, ValueError) as error:
        raise InvalidAccessTokenError("invalid access token") from error
