"""Claude-backed chat for the Astr AI astrologer companions.

Design notes
------------
* Models: ``claude-haiku-4-5`` powers the free-trial hook (cheap), and
  ``claude-sonnet-4-6`` powers paid conversations (more depth). Model IDs are
  complete as written — no date suffixes.
* Streaming: replies stream over SSE via ``client.messages.stream(...)`` so the
  Android app can render tokens live.
* Prompt caching: the persona system prompt and the user's birth-chart summary
  are stable across a conversation, so they go FIRST in the system prompt and
  carry ``cache_control: {"type": "ephemeral"}``. Caching is a prefix match — the
  volatile turn-by-turn ``messages`` come after, leaving the cached prefix
  byte-identical across turns for ~90% cheaper repeat reads.
* Thinking is intentionally NOT enabled for chat — replies should be short and
  human-feeling. ``max_tokens`` is kept small (~1024).
"""

from __future__ import annotations

import json
from typing import AsyncIterator, Literal

import anthropic
from pydantic import BaseModel, Field

from .personas import Persona

# Free-trial hook uses the cheap model; paid depth uses Sonnet.
FREE_MODEL = "claude-haiku-4-5"
PAID_MODEL = "claude-sonnet-4-6"

# Short, human-feeling replies.
MAX_TOKENS = 1024

# One async client, reused across requests. Reads ANTHROPIC_API_KEY from the
# environment — the key is NEVER hardcoded. Construction does not make a network
# call, so this is safe to create at import time even without a key set.
_client = anthropic.AsyncAnthropic()


class ChatMessage(BaseModel):
    """A single turn in the conversation."""

    role: Literal["user", "assistant"]
    content: str


class BirthChart(BaseModel):
    """A compact Vedic birth-chart summary supplied by the app.

    Free-form on purpose — the app decides how much detail to send. The named
    fields are the common ones; ``extra`` carries anything else.
    """

    lagna: str | None = Field(default=None, description="Ascendant / rising sign")
    moon_sign: str | None = Field(default=None, description="Rashi (moon sign)")
    nakshatra: str | None = Field(default=None, description="Birth nakshatra")
    sun_sign: str | None = None
    key_planets: dict[str, str] | None = Field(
        default=None,
        description="Planet -> placement, e.g. {'Saturn': '10th house in Libra'}",
    )
    extra: dict[str, str] | None = Field(
        default=None, description="Any additional chart details."
    )

    def to_prompt_block(self) -> str:
        """Render the chart deterministically for the cached system prefix.

        Keys are sorted so the serialized text is byte-stable across requests —
        an unsorted dict would silently break prompt caching.
        """
        lines: list[str] = ["The user's Vedic birth chart summary:"]
        if self.lagna:
            lines.append(f"- Lagna (ascendant): {self.lagna}")
        if self.moon_sign:
            lines.append(f"- Moon sign (rashi): {self.moon_sign}")
        if self.nakshatra:
            lines.append(f"- Nakshatra: {self.nakshatra}")
        if self.sun_sign:
            lines.append(f"- Sun sign: {self.sun_sign}")
        if self.key_planets:
            lines.append("- Key planets:")
            for planet, placement in sorted(self.key_planets.items()):
                lines.append(f"  - {planet}: {placement}")
        if self.extra:
            lines.append("- Additional details:")
            for k, v in sorted(self.extra.items()):
                lines.append(f"  - {k}: {v}")
        if len(lines) == 1:
            lines.append("- (No chart details were provided for this session.)")
        return "\n".join(lines)


class ChatRequest(BaseModel):
    """Body for ``POST /chat``."""

    persona_id: str
    birth_chart: BirthChart
    messages: list[ChatMessage]
    # Free-trial control. If ``free`` is True (or ``minutes`` is within the
    # persona's free allowance) the cheap model is used; otherwise the paid model.
    free: bool = False
    minutes: int | None = Field(
        default=None,
        ge=0,
        description="Minutes already consumed this session; drives model choice.",
    )


def select_model(persona: Persona, req: ChatRequest) -> str:
    """Pick the free (Haiku) or paid (Sonnet) model.

    The free hook applies when the caller explicitly flags ``free`` OR when the
    reported ``minutes`` used are still within the persona's free allowance.
    """
    if req.free:
        return FREE_MODEL
    if req.minutes is not None and req.minutes < persona.free_minutes:
        return FREE_MODEL
    return PAID_MODEL


def build_system(persona: Persona, chart: BirthChart) -> list[dict]:
    """Build the cached system prompt.

    Persona prompt + birth chart are stable for the whole conversation, so they
    form a single cached prefix block marked ``cache_control: ephemeral``. Placing
    them first and leaving them byte-identical across turns is what makes repeat
    turns hit the cache.
    """
    text = f"{persona.system_prompt}\n\n{chart.to_prompt_block()}"
    return [
        {
            "type": "text",
            "text": text,
            "cache_control": {"type": "ephemeral"},
        }
    ]


def _to_api_messages(messages: list[ChatMessage]) -> list[dict]:
    return [{"role": m.role, "content": m.content} for m in messages]


def _sse(event: str, data: dict) -> str:
    """Format a Server-Sent Event frame."""
    return f"event: {event}\ndata: {json.dumps(data, ensure_ascii=False)}\n\n"


async def stream_chat(persona: Persona, req: ChatRequest) -> AsyncIterator[str]:
    """Stream a Claude reply as SSE frames.

    Yields ``meta`` (model chosen) first, then ``delta`` frames of text as tokens
    arrive, then a ``done`` frame with usage, or an ``error`` frame on failure.
    """
    model = select_model(persona, req)
    system = build_system(persona, req.birth_chart)
    api_messages = _to_api_messages(req.messages)

    yield _sse("meta", {"model": model, "persona_id": persona.id})

    try:
        async with _client.messages.stream(
            model=model,
            max_tokens=MAX_TOKENS,
            system=system,
            messages=api_messages,
        ) as stream:
            async for text in stream.text_stream:
                yield _sse("delta", {"text": text})

            final = await stream.get_final_message()
            usage = final.usage
            yield _sse(
                "done",
                {
                    "stop_reason": final.stop_reason,
                    "usage": {
                        "input_tokens": usage.input_tokens,
                        "output_tokens": usage.output_tokens,
                        "cache_read_input_tokens": getattr(
                            usage, "cache_read_input_tokens", 0
                        ),
                        "cache_creation_input_tokens": getattr(
                            usage, "cache_creation_input_tokens", 0
                        ),
                    },
                },
            )
    except anthropic.APIError as e:
        # Surface a structured error frame instead of dropping the connection.
        yield _sse("error", {"message": str(e), "type": e.__class__.__name__})
