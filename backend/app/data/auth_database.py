import sqlite3
import threading
import time
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path

from app.core.config import settings


class UsernameAlreadyExistsError(RuntimeError):
    """Raised when a normalized username is already registered."""


class RegistrationLimitReachedError(RuntimeError):
    """Raised when the competition account limit has been reached."""


@dataclass(frozen=True)
class AuthUserRecord:
    id: int
    username: str
    password_hash: str
    enabled: bool
    created_at: int
    last_login_at: int | None


class AuthDatabase:
    """Persist competition accounts in a small, independently replaceable SQLite store."""

    def __init__(self, database_path: Path) -> None:
        self.database_path = database_path
        self._initialize_lock = threading.Lock()
        self._initialized = False

    def initialize(self) -> None:
        if self._initialized:
            return
        with self._initialize_lock:
            if self._initialized:
                return
            self.database_path.parent.mkdir(parents=True, exist_ok=True)
            with self._connect() as connection:
                connection.execute("PRAGMA journal_mode=WAL")
                connection.execute(
                    """
                    CREATE TABLE IF NOT EXISTS auth_user (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL UNIQUE COLLATE NOCASE,
                        password_hash TEXT NOT NULL,
                        enabled INTEGER NOT NULL DEFAULT 1,
                        created_at INTEGER NOT NULL,
                        last_login_at INTEGER
                    )
                    """
                )
            self._initialized = True

    def create_user(self, username: str, password_hash: str, max_users: int) -> AuthUserRecord:
        self.initialize()
        created_at = int(time.time())
        with self._connect() as connection:
            try:
                connection.execute("BEGIN IMMEDIATE")
                user_count = connection.execute("SELECT COUNT(*) FROM auth_user").fetchone()[0]
                if user_count >= max_users:
                    raise RegistrationLimitReachedError("registration limit reached")
                cursor = connection.execute(
                    "INSERT INTO auth_user(username, password_hash, created_at) VALUES (?, ?, ?)",
                    (username, password_hash, created_at),
                )
                connection.commit()
            except sqlite3.IntegrityError as error:
                connection.rollback()
                raise UsernameAlreadyExistsError(username) from error
            except Exception:
                connection.rollback()
                raise
        return AuthUserRecord(
            id=int(cursor.lastrowid),
            username=username,
            password_hash=password_hash,
            enabled=True,
            created_at=created_at,
            last_login_at=None,
        )

    def get_user_by_username(self, username: str) -> AuthUserRecord | None:
        return self._query_one("SELECT * FROM auth_user WHERE username = ?", (username,))

    def get_user_by_id(self, user_id: int) -> AuthUserRecord | None:
        return self._query_one("SELECT * FROM auth_user WHERE id = ?", (user_id,))

    def update_last_login(self, user_id: int) -> int:
        self.initialize()
        last_login_at = int(time.time())
        with self._connect() as connection:
            connection.execute(
                "UPDATE auth_user SET last_login_at = ? WHERE id = ?",
                (last_login_at, user_id),
            )
        return last_login_at

    def _query_one(self, query: str, parameters: tuple[object, ...]) -> AuthUserRecord | None:
        self.initialize()
        with self._connect() as connection:
            row = connection.execute(query, parameters).fetchone()
        if row is None:
            return None
        return self._to_record(row)

    def _connect(self) -> sqlite3.Connection:
        connection = sqlite3.connect(self.database_path, timeout=5.0)
        connection.row_factory = sqlite3.Row
        connection.execute("PRAGMA busy_timeout=5000")
        return connection

    def _to_record(self, row: sqlite3.Row) -> AuthUserRecord:
        return AuthUserRecord(
            id=int(row["id"]),
            username=str(row["username"]),
            password_hash=str(row["password_hash"]),
            enabled=bool(row["enabled"]),
            created_at=int(row["created_at"]),
            last_login_at=int(row["last_login_at"]) if row["last_login_at"] is not None else None,
        )


@lru_cache(maxsize=1)
def provide_auth_database() -> AuthDatabase:
    return AuthDatabase(settings.resolved_auth_database_path)
