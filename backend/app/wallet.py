"""Coin wallet + purchase verification — STUB.

This module fakes a coin wallet and Google Play purchase verification so the
Android app can be wired end-to-end before real billing exists.

TODO(billing): Replace every stub here with real Google Play Billing server-side
verification:
  * Verify the purchase token with the Google Play Developer API
    (``androidpublisher.purchases.products.get`` /
    ``purchases.subscriptions.get``), authenticated with a service account.
  * Check ``purchaseState == 0`` (purchased) and that the token has not already
    been consumed/refunded.
  * Acknowledge the purchase within Google's window.
  * Map the verified productId -> coin amount from a trusted server-side table
    (never trust a client-supplied amount).
  * Persist balances in a real datastore and make credit idempotent on the
    purchase token so a replayed token cannot double-credit.
"""

from __future__ import annotations

from pydantic import BaseModel, Field

# In-memory balances — STUB. Replace with a real datastore.
_BALANCES: dict[str, int] = {}

# STUB product -> coins table. The real one lives server-side and is the only
# trusted source of coin amounts.
_STUB_PRODUCT_COINS: dict[str, int] = {
    "coins_100": 100,
    "coins_500": 550,
    "coins_1000": 1200,
}
_DEFAULT_STUB_COINS = 100


class VerifyRequest(BaseModel):
    """Body for ``POST /wallet/verify``."""

    user_id: str
    purchase_token: str = Field(..., description="Google Play purchase token.")
    product_id: str | None = Field(
        default=None, description="Google Play productId (SKU)."
    )


class VerifyResponse(BaseModel):
    """Result of a (stubbed) purchase verification."""

    success: bool
    coins_credited: int
    balance: int
    stub: bool = True
    message: str


class BalanceResponse(BaseModel):
    """Result of ``GET /wallet/{user_id}``."""

    user_id: str
    balance: int
    stub: bool = True


def verify_purchase(req: VerifyRequest) -> VerifyResponse:
    """STUB: pretend the purchase token is valid and credit coins.

    TODO(billing): perform real Play Billing verification (see module docstring)
    before crediting anything. This stub credits unconditionally and is NOT safe
    for production.
    """
    coins = _STUB_PRODUCT_COINS.get(req.product_id or "", _DEFAULT_STUB_COINS)
    new_balance = _BALANCES.get(req.user_id, 0) + coins
    _BALANCES[req.user_id] = new_balance
    return VerifyResponse(
        success=True,
        coins_credited=coins,
        balance=new_balance,
        message=(
            "STUB verification — purchase token was NOT checked with Google Play. "
            "Do not use in production."
        ),
    )


def get_balance(user_id: str) -> BalanceResponse:
    """STUB: return the (in-memory) coin balance for a user."""
    return BalanceResponse(user_id=user_id, balance=_BALANCES.get(user_id, 0))
