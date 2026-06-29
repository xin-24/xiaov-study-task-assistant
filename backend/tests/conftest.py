import pytest

from app.api.dependencies import AuthenticatedUser, require_authenticated_user
from app.main import app
from app.services.ai_request_limiter import AiRequestLimiter, provide_ai_request_limiter


@pytest.fixture(autouse=True)
def bypass_auth_for_existing_endpoint_unit_tests():
    """Existing API tests exercise their own behavior, not authentication."""
    app.dependency_overrides[require_authenticated_user] = lambda: AuthenticatedUser(
        id=1,
        username="test_user",
    )
    limiter = AiRequestLimiter(
        requests_per_minute=100,
        max_concurrent_per_user=10,
        max_concurrent_global=100,
    )
    app.dependency_overrides[provide_ai_request_limiter] = lambda: limiter
    yield
    app.dependency_overrides.pop(require_authenticated_user, None)
    app.dependency_overrides.pop(provide_ai_request_limiter, None)
