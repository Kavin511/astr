"""Server-authoritative wallet for AstroVeda.

Security model
--------------
Balance storage, credit, and debit MUST live entirely on the server.
A client-side wallet (SharedPreferences / in-memory) can be manipulated by a
determined user: they can patch memory, replay purchase tokens, or send
arbitrary debit requests.  By keeping the single source of truth in the
server's SQLite ledger we guarantee:

  1. **Purchase verification** — the server calls the Google Play Developer API
     directly with a service-account credential.  The client cannot fake a
     verification result; it only supplies the raw purchase token.
  2. **Idempotency** — each purchase token is stored after first credit so a
     replayed or duplicate call cannot double-credit.
  3. **Server-side metering** — the ``POST /wallet/{uid}/debit`` endpoint checks
     the live balance atomically; the client has no trusted local counter.
  4. **Auditability** — every credit and debit is written to a ledger table with
     a timestamp and reason string so disputes can be investigated.

Balance unit
------------
All amounts are stored and exchanged in **PAISE** (integer).
1 rupee = 100 paise.  Using integers throughout eliminates floating-point
rounding errors in monetary arithmetic.

User identity
-------------
The Firebase UID is accepted as a ``{uid}`` path parameter.  The calling client
is expected to obtain a Firebase ID token, verify it server-side (future work:
see ``Depends`` comment below), and then use the UID extracted from the verified
token.  For now the UID is trusted from the path — add Firebase token
verification as a FastAPI ``Depends`` middleware before exposing this to the
public internet.

Environment variables
---------------------
``GOOGLE_APPLICATION_CREDENTIALS``
    Path to a service-account JSON key file with the
    ``androidpublisher.readonly`` (or full) role granted in Google Cloud.
``PLAY_PACKAGE_NAME``
    Your Android app's package name, e.g. ``com.astroveda.app``.
``WALLET_DEV_MODE``
    Set to ``1`` to skip real Play verification and accept any token in
    development.  **Never set this in production.**
``WALLET_DB_PATH``
    Path for the SQLite file (default: ``wallet.db`` in the working directory).
"""

from __future__ import annotations

import logging
import os
import sqlite3
import time
from contextlib import contextmanager
from typing import Generator

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, Field

logger = logging.getLogger(__name__)

# ---------------------------------------------------------------------------
# Configuration
# ---------------------------------------------------------------------------

_DB_PATH: str = os.environ.get("WALLET_DB_PATH", "wallet.db")
_DEV_MODE: bool = os.environ.get("WALLET_DEV_MODE", "").strip() == "1"
_PACKAGE_NAME: str = os.environ.get("PLAY_PACKAGE_NAME", "")

if _DEV_MODE:
    logger.warning(
        "WALLET_DEV_MODE=1 is active — Google Play purchase verification is "
        "BYPASSED.  This is NEVER safe for production."
    )

# ---------------------------------------------------------------------------
# Database helpers
# ---------------------------------------------------------------------------


def _init_db(conn: sqlite3.Connection) -> None:
    """Create tables if they do not yet exist."""
    conn.executescript(
        """
        PRAGMA journal_mode=WAL;

        CREATE TABLE IF NOT EXISTS wallets (
            uid         TEXT PRIMARY KEY,
            balance     INTEGER NOT NULL DEFAULT 0 CHECK (balance >= 0)
        );

        CREATE TABLE IF NOT EXISTS ledger (
            id          INTEGER PRIMARY KEY AUTOINCREMENT,
            uid         TEXT    NOT NULL,
            delta_paise INTEGER NOT NULL,
            reason      TEXT    NOT NULL,
            ts          REAL    NOT NULL
        );

        CREATE TABLE IF NOT EXISTS processed_tokens (
            purchase_token TEXT PRIMARY KEY,
            uid            TEXT NOT NULL,
            product_id     TEXT NOT NULL,
            credited_paise INTEGER NOT NULL,
            ts             REAL NOT NULL
        );
        """
    )
    conn.commit()


def _get_connection() -> sqlite3.Connection:
    """Return a new SQLite connection with row factory set."""
    conn = sqlite3.connect(_DB_PATH, check_same_thread=False)
    conn.row_factory = sqlite3.Row
    _init_db(conn)
    return conn


@contextmanager
def _db() -> Generator[sqlite3.Connection, None, None]:
    """Context manager that yields a connection and commits / rolls back."""
    conn = _get_connection()
    try:
        yield conn
        conn.commit()
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()


# ---------------------------------------------------------------------------
# Google Play purchase verification
# ---------------------------------------------------------------------------


def _verify_play_purchase(product_id: str, purchase_token: str) -> bool:
    """Verify a Google Play purchase token with the androidpublisher API.

    Returns ``True`` if the purchase is valid (``purchaseState == 0``).
    Returns ``False`` for any other state (pending, cancelled, refunded).

    In dev mode (``WALLET_DEV_MODE=1``) this function always returns ``True``
    and logs a prominent warning.  The real path requires:

    * ``GOOGLE_APPLICATION_CREDENTIALS`` pointing at a service-account JSON
      with the ``androidpublisher`` scope.
    * ``PLAY_PACKAGE_NAME`` set to your app's package name.

    The google-api-python-client library is used here; install it via:
        pip install google-api-python-client google-auth-httplib2 google-auth-oauthlib
    """
    if _DEV_MODE:
        logger.warning(
            "DEV MODE: skipping real Play verification for product_id=%s token=%.20s…",
            product_id,
            purchase_token,
        )
        return True  # simulated-valid result

    # --- Real verification path -------------------------------------------
    creds_path = os.environ.get("GOOGLE_APPLICATION_CREDENTIALS", "")
    if not creds_path or not _PACKAGE_NAME:
        raise RuntimeError(
            "GOOGLE_APPLICATION_CREDENTIALS and PLAY_PACKAGE_NAME must be set "
            "for production purchase verification."
        )

    try:
        from googleapiclient.discovery import build  # type: ignore[import]
        from google.oauth2 import service_account  # type: ignore[import]
    except ImportError as exc:
        raise RuntimeError(
            "google-api-python-client is required for production purchase "
            "verification. Install: pip install google-api-python-client"
        ) from exc

    credentials = service_account.Credentials.from_service_account_file(
        creds_path,
        scopes=["https://www.googleapis.com/auth/androidpublisher"],
    )
    service = build("androidpublisher", "v3", credentials=credentials, cache_discovery=False)

    try:
        result = (
            service.purchases()
            .products()
            .get(
                packageName=_PACKAGE_NAME,
                productId=product_id,
                token=purchase_token,
            )
            .execute()
        )
    except Exception as exc:
        logger.error("Play API call failed: %s", exc)
        return False  # treat API errors as verification failure

    purchase_state = result.get("purchaseState")
    if purchase_state != 0:
        logger.warning(
            "Purchase token %.20s… has purchaseState=%s (not purchased)",
            purchase_token,
            purchase_state,
        )
        return False

    logger.info(
        "Play purchase verified: product_id=%s token=%.20s…", product_id, purchase_token
    )
    return True


# ---------------------------------------------------------------------------
# Internal DB operations
# ---------------------------------------------------------------------------


def _ensure_wallet(conn: sqlite3.Connection, uid: str) -> None:
    """Create a zero-balance wallet row if one does not already exist."""
    conn.execute(
        "INSERT OR IGNORE INTO wallets (uid, balance) VALUES (?, 0)", (uid,)
    )


def _read_balance(conn: sqlite3.Connection, uid: str) -> int:
    row = conn.execute("SELECT balance FROM wallets WHERE uid = ?", (uid,)).fetchone()
    return int(row["balance"]) if row else 0


def _write_ledger(
    conn: sqlite3.Connection, uid: str, delta_paise: int, reason: str
) -> None:
    conn.execute(
        "INSERT INTO ledger (uid, delta_paise, reason, ts) VALUES (?, ?, ?, ?)",
        (uid, delta_paise, reason, time.time()),
    )


# ---------------------------------------------------------------------------
# Pydantic models
# ---------------------------------------------------------------------------


class BalanceResponse(BaseModel):
    """Returned by ``GET /wallet/{uid}``."""

    uid: str
    balance_paise: int


class VerifyPurchaseRequest(BaseModel):
    """Body for ``POST /wallet/{uid}/verify-purchase``."""

    product_id: str = Field(..., description="Google Play productId (SKU).")
    purchase_token: str = Field(..., description="Google Play purchase token.")
    pack_paise: int = Field(
        ...,
        gt=0,
        description=(
            "Amount to credit in paise. "
            "This value is provided by the client but is ONLY applied after the "
            "server has independently verified the purchase with Google Play."
        ),
    )


class VerifyPurchaseResponse(BaseModel):
    """Returned by ``POST /wallet/{uid}/verify-purchase``."""

    uid: str
    credited_paise: int
    balance_paise: int
    dev_mode: bool = False


class DebitRequest(BaseModel):
    """Body for ``POST /wallet/{uid}/debit``."""

    paise: int = Field(..., gt=0, description="Amount to debit in paise.")
    reason: str = Field(..., min_length=1, description="Reason for the debit (e.g. chat minute).")


class DebitResponse(BaseModel):
    """Returned by ``POST /wallet/{uid}/debit``."""

    uid: str
    debited_paise: int
    balance_paise: int


class TransactionEntry(BaseModel):
    """A single ledger row."""

    id: int
    uid: str
    delta_paise: int
    reason: str
    ts: float


class TransactionsResponse(BaseModel):
    """Returned by ``GET /wallet/{uid}/transactions``."""

    uid: str
    transactions: list[TransactionEntry]


# ---------------------------------------------------------------------------
# Router
# ---------------------------------------------------------------------------

router = APIRouter(prefix="/wallet", tags=["wallet"])


@router.get("/{uid}", response_model=BalanceResponse)
def get_balance(uid: str) -> BalanceResponse:
    """Return the server-authoritative balance for *uid* in paise.

    The client must display this value, never a locally-cached copy.
    """
    with _db() as conn:
        _ensure_wallet(conn, uid)
        balance = _read_balance(conn, uid)
    return BalanceResponse(uid=uid, balance_paise=balance)


@router.post("/{uid}/verify-purchase", response_model=VerifyPurchaseResponse)
def verify_purchase(uid: str, req: VerifyPurchaseRequest) -> VerifyPurchaseResponse:
    """Verify a Google Play purchase and credit the wallet.

    The flow is:

    1. Check idempotency: if this purchase token has already been processed,
       return the original credit result without re-crediting.
    2. Call the Google Play Developer API to confirm the token is valid and the
       purchase is in state ``0`` (purchased).  In production mode the wallet
       is NEVER credited on a failed verification.
    3. Record the token as processed (idempotency guard) and write a ledger
       entry.
    4. Return the new balance.

    In ``WALLET_DEV_MODE=1`` step 2 is simulated (always succeeds) so you can
    test the flow without a service account.
    """
    with _db() as conn:
        # --- Idempotency check ---
        existing = conn.execute(
            "SELECT credited_paise FROM processed_tokens WHERE purchase_token = ?",
            (req.purchase_token,),
        ).fetchone()
        if existing is not None:
            balance = _read_balance(conn, uid)
            logger.info(
                "Duplicate purchase token %.20s… for uid=%s — returning cached result",
                req.purchase_token,
                uid,
            )
            return VerifyPurchaseResponse(
                uid=uid,
                credited_paise=int(existing["credited_paise"]),
                balance_paise=balance,
                dev_mode=_DEV_MODE,
            )

        # --- Play verification ---
        try:
            verified = _verify_play_purchase(req.product_id, req.purchase_token)
        except RuntimeError as exc:
            logger.error("Verification runtime error: %s", exc)
            raise HTTPException(status_code=503, detail=str(exc)) from exc

        if not verified:
            raise HTTPException(
                status_code=402,
                detail=(
                    "Purchase verification failed. The purchase token was rejected by "
                    "Google Play. No credit has been applied."
                ),
            )

        # --- Credit ---
        _ensure_wallet(conn, uid)
        conn.execute(
            "UPDATE wallets SET balance = balance + ? WHERE uid = ?",
            (req.pack_paise, uid),
        )
        _write_ledger(conn, uid, req.pack_paise, f"purchase:{req.product_id}")
        conn.execute(
            "INSERT INTO processed_tokens (purchase_token, uid, product_id, credited_paise, ts) "
            "VALUES (?, ?, ?, ?, ?)",
            (req.purchase_token, uid, req.product_id, req.pack_paise, time.time()),
        )
        balance = _read_balance(conn, uid)

    logger.info(
        "Credited %d paise to uid=%s for product_id=%s (dev_mode=%s)",
        req.pack_paise,
        uid,
        req.product_id,
        _DEV_MODE,
    )
    return VerifyPurchaseResponse(
        uid=uid,
        credited_paise=req.pack_paise,
        balance_paise=balance,
        dev_mode=_DEV_MODE,
    )


@router.post("/{uid}/debit", response_model=DebitResponse)
def debit_wallet(uid: str, req: DebitRequest) -> DebitResponse:
    """Atomically debit *paise* from the wallet if the balance is sufficient.

    Returns ``402 Payment Required`` if the balance is insufficient.  The
    server is the single source of truth; the client must NOT decrement its
    own local copy until it receives a 200 from this endpoint.

    Typical callers: the chat backend debits one tick-worth of paise at
    regular intervals during a session.
    """
    with _db() as conn:
        _ensure_wallet(conn, uid)
        balance = _read_balance(conn, uid)
        if balance < req.paise:
            raise HTTPException(
                status_code=402,
                detail={
                    "error": "insufficient_balance",
                    "balance_paise": balance,
                    "required_paise": req.paise,
                },
            )
        conn.execute(
            "UPDATE wallets SET balance = balance - ? WHERE uid = ?",
            (req.paise, uid),
        )
        _write_ledger(conn, uid, -req.paise, req.reason)
        new_balance = _read_balance(conn, uid)

    logger.info(
        "Debited %d paise from uid=%s reason=%r new_balance=%d",
        req.paise,
        uid,
        req.reason,
        new_balance,
    )
    return DebitResponse(uid=uid, debited_paise=req.paise, balance_paise=new_balance)


@router.get("/{uid}/transactions", response_model=TransactionsResponse)
def get_transactions(uid: str, limit: int = 50) -> TransactionsResponse:
    """Return the most recent ledger entries for *uid* (newest first).

    Useful for displaying a transaction history in the app and for server-side
    dispute investigation.
    """
    limit = min(limit, 200)  # cap at 200 to protect the server
    with _db() as conn:
        rows = conn.execute(
            "SELECT id, uid, delta_paise, reason, ts "
            "FROM ledger WHERE uid = ? ORDER BY ts DESC LIMIT ?",
            (uid, limit),
        ).fetchall()

    entries = [
        TransactionEntry(
            id=row["id"],
            uid=row["uid"],
            delta_paise=row["delta_paise"],
            reason=row["reason"],
            ts=row["ts"],
        )
        for row in rows
    ]
    return TransactionsResponse(uid=uid, transactions=entries)
