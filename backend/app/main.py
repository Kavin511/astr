"""Astr chat backend — FastAPI app.

Endpoints
---------
* ``POST /chat``                        — streaming SSE chat with an AI astrologer persona.
* ``GET  /personas``                    — list personas (id, name, specialties, languages,
                                          price_per_min, free_minutes).
* ``GET  /wallet/{uid}``                — server-authoritative paise balance.
* ``POST /wallet/{uid}/verify-purchase``— verify a Google Play purchase and credit balance.
* ``POST /wallet/{uid}/debit``          — atomically debit balance (server metering).
* ``GET  /wallet/{uid}/transactions``   — recent ledger entries for a user.
* ``GET  /health``                      — liveness probe.

Run with:  ``uvicorn app.main:app --reload``
Requires:  ``ANTHROPIC_API_KEY`` in the environment (see .env.example).
See backend/WALLET.md for wallet-specific env vars and integration notes.
"""

from __future__ import annotations

from fastapi import FastAPI, HTTPException
from fastapi.responses import StreamingResponse

from . import chat
from .personas import PersonaPublic, get_persona, list_personas
from .wallet import router as wallet_router

app = FastAPI(
    title="Astr Chat Backend",
    version="0.2.0",
    description=(
        "Proxies AI astrologer chat to Claude and provides a server-authoritative "
        "coin wallet with Google Play purchase verification."
    ),
)

# Mount the wallet router — all wallet routes live under /wallet/{uid}/…
app.include_router(wallet_router)


@app.get("/health")
def health() -> dict[str, str]:
    """Liveness probe."""
    return {"status": "ok"}


@app.get("/personas", response_model=list[PersonaPublic])
def get_personas() -> list[PersonaPublic]:
    """Return the list of AI astrologer companions (public metadata only)."""
    return list_personas()


@app.post("/chat")
async def post_chat(req: chat.ChatRequest) -> StreamingResponse:
    """Stream a Claude reply for the given persona + birth chart as SSE.

    The free-trial flag/minutes select Haiku (free hook) vs Sonnet (paid depth).
    """
    persona = get_persona(req.persona_id)
    if persona is None:
        raise HTTPException(status_code=404, detail=f"Unknown persona: {req.persona_id}")
    if not req.messages:
        raise HTTPException(status_code=400, detail="messages must not be empty")
    if req.messages[0].role != "user":
        raise HTTPException(status_code=400, detail="first message must be from user")

    return StreamingResponse(
        chat.stream_chat(persona, req),
        media_type="text/event-stream",
        headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"},
    )
