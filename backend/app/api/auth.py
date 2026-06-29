from fastapi import APIRouter, Depends, HTTPException, status

from app.api.dependencies import AuthenticatedUser, require_authenticated_user
from app.core.security import AuthConfigurationError
from app.data.auth_database import (
    AuthDatabase,
    RegistrationLimitReachedError,
    UsernameAlreadyExistsError,
    provide_auth_database,
)
from app.schemas.auth import AuthTokenResponse, AuthUserResponse, LoginRequest, RegisterRequest
from app.services.auth_service import (
    AuthenticatedSession,
    AuthService,
    DisabledAccountError,
    InvalidCredentialsError,
    InvalidInviteCodeError,
)

router = APIRouter(prefix="/auth", tags=["auth"])


@router.post("/register", response_model=AuthTokenResponse, status_code=status.HTTP_201_CREATED)
def register(
        registration: RegisterRequest,
        database: AuthDatabase = Depends(provide_auth_database),
) -> AuthTokenResponse:
    try:
        session = AuthService(database).register(
            registration.username,
            registration.password,
            registration.invite_code,
        )
        return _to_response(session)
    except InvalidInviteCodeError as error:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="邀请码无效") from error
    except UsernameAlreadyExistsError as error:
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="用户名已存在") from error
    except RegistrationLimitReachedError as error:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="比赛账号名额已满") from error
    except AuthConfigurationError as error:
        raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=str(error)) from error


@router.post("/login", response_model=AuthTokenResponse)
def login(
        login_request: LoginRequest,
        database: AuthDatabase = Depends(provide_auth_database),
) -> AuthTokenResponse:
    try:
        session = AuthService(database).login(login_request.username, login_request.password)
        return _to_response(session)
    except InvalidCredentialsError as error:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="用户名或密码错误") from error
    except DisabledAccountError as error:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="账号已停用") from error
    except AuthConfigurationError as error:
        raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=str(error)) from error


@router.get("/me", response_model=AuthUserResponse)
def get_current_user(user: AuthenticatedUser = Depends(require_authenticated_user)) -> AuthUserResponse:
    return AuthUserResponse(id=user.id, username=user.username)


def _to_response(session: AuthenticatedSession) -> AuthTokenResponse:
    return AuthTokenResponse(
        access_token=session.access_token,
        expires_in=session.expires_in,
        user=AuthUserResponse(id=session.user.id, username=session.user.username),
    )
