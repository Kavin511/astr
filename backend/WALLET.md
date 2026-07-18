# AstroVeda Server-Authoritative Wallet

## Why the wallet must be server-side

Client-side wallets (SharedPreferences, in-memory) are unsafe for real money:

- A rooted device or patched APK can write an arbitrary balance.
- A replayed HTTP request can double-credit a purchase.
- The client cannot independently verify a Google Play purchase token.

The backend wallet solves all three: balances live in SQLite, every purchase token is checked against the Google Play Developer API before any credit is applied, and tokens are stored after first use so they cannot be replayed.

---

## Endpoints

All balance amounts are in **paise** (integers). 1 rupee = 100 paise.

### `GET /wallet/{uid}`

Returns the user's current server balance.

**Response 200**
```json
{
  "uid": "firebase-uid-abc123",
  "balance_paise": 45000
}
```

---

### `POST /wallet/{uid}/verify-purchase`

Verifies a Google Play in-app purchase and credits the balance.

**Request body**
```json
{
  "product_id": "coins_500",
  "purchase_token": "<google-play-purchase-token>",
  "pack_paise": 50000
}
```

| Field | Description |
|-------|-------------|
| `product_id` | The Play Store SKU (e.g. `coins_500`) |
| `purchase_token` | The raw token returned by the Google Play Billing client on-device |
| `pack_paise` | The rupee value in paise to credit; this is provided by the client but is **only applied after server-side verification with Google Play** |

**Response 200**
```json
{
  "uid": "firebase-uid-abc123",
  "credited_paise": 50000,
  "balance_paise": 95000,
  "dev_mode": false
}
```

**Response 402** — token rejected by Google Play (no credit applied)

**Idempotency**: if the same `purchase_token` is sent twice, the second call returns the original credit without double-crediting.

---

### `POST /wallet/{uid}/debit`

Server-side metering: atomically debits the balance. The client **must not** decrement its own local counter before receiving a 200.

**Request body**
```json
{
  "paise": 317,
  "reason": "chat:aarav:tick"
}
```

**Response 200**
```json
{
  "uid": "firebase-uid-abc123",
  "debited_paise": 317,
  "balance_paise": 94683
}
```

**Response 402** — insufficient balance
```json
{
  "detail": {
    "error": "insufficient_balance",
    "balance_paise": 100,
    "required_paise": 317
  }
}
```

---

### `GET /wallet/{uid}/transactions?limit=50`

Returns recent ledger entries (newest first, max 200).

**Response 200**
```json
{
  "uid": "firebase-uid-abc123",
  "transactions": [
    { "id": 42, "uid": "firebase-uid-abc123", "delta_paise": -317, "reason": "chat:aarav:tick", "ts": 1721234567.89 },
    { "id": 41, "uid": "firebase-uid-abc123", "delta_paise": 50000, "reason": "purchase:coins_500", "ts": 1721234500.00 }
  ]
}
```

---

## Environment variables

| Variable | Required | Description |
|----------|----------|-------------|
| `GOOGLE_APPLICATION_CREDENTIALS` | Production | Absolute path to a service-account JSON key with `androidpublisher` scope |
| `PLAY_PACKAGE_NAME` | Production | App package name, e.g. `com.astroveda.app` |
| `WALLET_DEV_MODE` | Dev only | Set to `1` to skip real Play verification (simulated-valid). **Never set in production.** |
| `WALLET_DB_PATH` | Optional | Path for the SQLite file (default: `wallet.db` in the working directory) |

---

## Google Play service account setup

1. In Google Cloud Console, create a service account in your project.
2. Grant it the **Google Play Android Developer API** role (or a custom role with `androidpublisher.purchases.get`).
3. In Google Play Console → Setup → API access, link the project and grant the service account **View financial data** + **Manage orders** permissions.
4. Download the JSON key and set `GOOGLE_APPLICATION_CREDENTIALS=/path/to/key.json`.
5. Set `PLAY_PACKAGE_NAME=com.astroveda.app`.
6. Ensure `WALLET_DEV_MODE` is **not** set (or is empty) in the production environment.

The verification call uses `androidpublisher.purchases.products.get` which checks:
- That the token exists and belongs to your package.
- That `purchaseState == 0` (purchased, not pending or cancelled).

---

## Making the app server-authoritative (integration switch)

The current app uses `Wallet.kt` (SharedPreferences) for balance and debit. To switch to server authority:

### What to change in the Android app

1. **`ChatBillingController`** — replace every call to `Wallet.debit(paise)` with a call to `WalletApi.debit(uid, paise, reason)`. Use the `Result` to decide whether to continue the session or surface a top-up screen.

2. **Recharge / purchase flow** — after `BillingClient` delivers a `Purchase` object, call `WalletApi.verifyPurchase(uid, productId, purchaseToken, packPaise)` instead of `Wallet.credit(paise)`. Display the returned `balance_paise` as the new balance.

3. **Balance display** — call `WalletApi.getBalance(uid)` on app resume or after any transaction. Drive the UI from the server value, not from `Wallet.balancePaise`.

4. **`Wallet.kt`** — can be left in place temporarily as a UI cache. Read from it for immediate display, then refresh from `WalletApi` and overwrite the cache. Ultimately it can be removed.

### What does NOT need to change immediately

- `Wallet.addFreeSeconds` / `Wallet.freeSecondsUsed` — free-minute tracking is a UX convenience and not a billing gate; it can remain client-side until a later milestone.
- The SSE chat flow in `ChatClient` — unchanged.

---

## SQLite schema (summary)

```sql
wallets(uid TEXT PK, balance INTEGER NOT NULL DEFAULT 0 CHECK(balance >= 0))
ledger(id, uid, delta_paise, reason, ts)
processed_tokens(purchase_token TEXT PK, uid, product_id, credited_paise, ts)
```

`WAL` mode is enabled so concurrent readers don't block writers.
