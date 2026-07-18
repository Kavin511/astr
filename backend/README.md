# Astr Chat Backend

A thin FastAPI service for the **Astr** Android Vedic-astrology app. It:

1. Proxies AI-astrologer chat to the **Claude API** for six persona companions.
2. Stubs a coin wallet + Google Play purchase verification (to be replaced with
   real Play Billing later).

The personas are presented as **AI companions, not real humans** — their system
prompts never claim to be a real person, and every reading is grounded in the
birth chart the app sends with each request.

## Layout

```
backend/
  requirements.txt
  .env.example
  .gitignore
  app/
    __init__.py
    main.py       # FastAPI app + routes
    personas.py   # persona catalog (mirrors the app) + system prompts
    chat.py       # Claude streaming, model selection, prompt caching
    wallet.py     # STUB coin wallet + purchase verification
```

## Setup

```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt

cp .env.example .env
# edit .env and set ANTHROPIC_API_KEY
```

The API key is **read from the environment** (`ANTHROPIC_API_KEY`) — it is never
hardcoded. Load `.env` however you prefer (e.g. `export $(grep -v '^#' .env | xargs)`,
`direnv`, or your process manager).

## Run

```bash
uvicorn app.main:app --reload
```

Interactive docs at <http://127.0.0.1:8000/docs>.

## Models & the free-hook → paid path

| Tier         | Model               | Why                                  |
| ------------ | ------------------- | ------------------------------------ |
| Free trial   | `claude-haiku-4-5`  | Cheap hook for the free minutes      |
| Paid depth   | `claude-sonnet-4-6` | More depth once the user is paying   |

`POST /chat` picks the model from the request: `free: true`, or `minutes` still
within the persona's `free_minutes` allowance, → Haiku; otherwise → Sonnet.

**Prompt caching:** the persona system prompt + the birth-chart summary are
stable for a whole conversation, so they are placed first and marked
`cache_control: {"type": "ephemeral"}`. Caching is a prefix match, so keeping
that block byte-identical across turns (chart keys are sorted deterministically)
makes repeat turns ~90% cheaper on cached input. Chat uses **no extended
thinking** and a small `max_tokens` (~1024) to keep replies short and
human-feeling.

## Endpoints

### `GET /personas`

Returns the persona list (public metadata only — no system prompts):

```json
[
  {
    "id": "aarav",
    "name": "Aarav",
    "tagline": "Direct, practical guidance",
    "specialties": ["Vedic", "Career"],
    "languages": ["Hindi", "English"],
    "price_per_min": 19,
    "free_minutes": 2
  }
]
```

### `POST /chat` (streaming SSE)

Request body:

```json
{
  "persona_id": "meera",
  "birth_chart": {
    "lagna": "Cancer",
    "moon_sign": "Taurus",
    "nakshatra": "Rohini",
    "key_planets": { "Venus": "7th house in Capricorn", "Mars": "3rd house" }
  },
  "messages": [
    { "role": "user", "content": "Will things improve with my partner soon?" }
  ],
  "free": true,
  "minutes": 0
}
```

Response is `text/event-stream` with these frames:

* `event: meta`  — `{ "model": "...", "persona_id": "..." }`
* `event: delta` — `{ "text": "..." }` (one per streamed chunk)
* `event: done`  — `{ "stop_reason": "...", "usage": { ... } }`
* `event: error` — `{ "message": "...", "type": "..." }`

`curl` example:

```bash
curl -N -X POST http://127.0.0.1:8000/chat \
  -H 'Content-Type: application/json' \
  -d '{
        "persona_id": "aarav",
        "birth_chart": {"lagna": "Leo", "moon_sign": "Aries", "nakshatra": "Ashwini"},
        "messages": [{"role": "user", "content": "Is this a good time to switch jobs?"}],
        "free": true
      }'
```

### `POST /wallet/verify` — **STUB**

Accepts a Google Play purchase token and returns a stubbed success + coins
credited. **It does not verify anything with Google Play.** See the `TODO(billing)`
in `app/wallet.py` for the real Play Billing verification to implement.

```json
{ "user_id": "u123", "purchase_token": "tok_abc", "product_id": "coins_500" }
```

### `GET /wallet/{user_id}` — **STUB**

Returns a stubbed (in-memory) coin balance for the user.

## Notes / assumptions

* Persona ids, names, specialties, languages, `price_per_min`, and `free_minutes`
  mirror the app's `Persona.kt`.
* `birth_chart` is a flexible summary (lagna, moon sign + nakshatra, key planets,
  plus an `extra` map) — the app decides how much to send.
* Wallet state is in-memory and non-persistent; both wallet endpoints are stubs.
* No auth layer yet — add API-key/JWT auth before exposing this publicly.
