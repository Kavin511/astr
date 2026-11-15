# Ask Pushya — design v2 (for owner sign-off)

**Status:** proposal, not built. Target 1.2. Estimate **6–7 working days** (v1 said 4; the
independent review showed the policy, safety and cleanup work it left out).

## 0. In one paragraph

The user picks a question about their life from a set built from **their own chart**
("What does my Rahu period mean for my career?", "Is this a good month to start something
new?") and gets a short, warm answer. The phone does the astrology; Gemini (through Firebase
AI Logic, free Spark plan) turns the computed facts into plain words in the app language.
Free users get a few answers a day; Premium gets more. This is the core feature of the
fastest-growing competitor and Pushya's biggest gap (`COMPETITOR_TEARDOWN_2026-11.md`).

## 1. The one decision for the owner: how open should the question box be?

| Option | What the user does | Policy / safety load | Feels like AI chat |
|---|---|---|---|
| **A. On-device answers** | Taps a question chip; answer written by Pushya's own text engine, no Gemini | None — no data leaves, no quota | Low |
| **B. Chips + Gemini (recommended)** | Taps one of ~15 chart-built questions (rotating daily, per topic); Gemini writes the answer | Medium — no free text, so no personal data typed, no prompt injection, no crisis text | High |
| **C. Free-text chat + Gemini** | Types anything | High — needs crisis detection in 11 languages, PII masking, moderation, heavier review | Highest |

**Recommendation: B for 1.2, C later** once usage shows demand and a paid Gemini tier is
affordable. B gets the "ask and get a personal answer" experience competitors sell, while
avoiding most of the risk a solo developer on the free tier cannot police.

The rest of this document describes **B**.

## 2. Decisions

**D1 — The phone computes, the model explains.** The prompt carries computed facts only;
the model is told never to calculate positions or dates and to say "your chart doesn't show
that" rather than invent. Uses a real `systemInstruction`, role-tagged history and
`safetySettings` (block medium+ harassment, hate, dangerous, sexual), not one pasted string.

**D2 — Minimal facts, no identifiers.** Sent: only what the chosen question needs — e.g. for
a career question: lagna, 10th-house sign/lord/occupants, current maha + antar dasha lords
with **years** (not months), Saturn/Jupiter transit signs, this month's career score.
Not sent: name, birth date/time/place, full planet table, UID, phone. Because users don't
type, nothing personal can be added by them. A unit test checks every built request.
The current code's instructions to *ask* for birth details are removed; a guest without a
kundli is sent to create one and no call is made.

**D3 — Allowance.** Free: 3 answers/day. Premium: "more answers" (Remote Config, start at
20/day) — the paywall and listing do **not** promise a number, because the shared free-tier
daily quota can run out (D6). Counted on the device; an answer counts only when it arrives
(quota, block or network errors don't use the allowance). Clock rollback is ignored
(`max(now, lastSeen)`). Reinstall resets the count — accepted.

**D4 — Paywall.** 4th free answer of the day → paywall with `source = "ask"` (new call path;
today `PremiumScreen` only receives the tab name). Copy: "Get more answers with Premium —
7 days free".

**D5 — Safety rules (system instruction + chip design).** Chips never ask about death,
lifespan, illness, pregnancy/baby's sex, gambling/lottery, court cases, elections, caste or
community fit, or yes/no "should I marry / divorce / leave". Answers must not call any dosha
(Manglik, Kaal Sarp, Sade Sati) dangerous, call a marriage doomed, push paid rituals or
gemstones, or claim certainty or being human. Remedies only from Pushya's existing free
practices. 80–150 words, app language, ending with one practical suggestion.

**D6 — Capacity on the free tier (main risk).** Gemini's free tier limits requests per day
**per project**, shared by everyone; the number for our model is shown only in AI Studio.
**Owner to read it before sign-off** (AI Studio → Rate limits, project astroveda-a9403);
the free allowance is then sized as cap ÷ expected daily users. Pinned Flash-Lite model
(code currently defaults to `gemini-flash-latest`), `maxOutputTokens` ≈ 400, thinking off,
`ask_enabled` Remote Config kill switch, friendly "busy, try in a few hours" on 429,
limited-use App Check tokens. AI Logic per-user limit lowered to 10/min **after** testing
how it identifies guest users.

**D7 — Answers saved on the phone** (last 50), with "Clear". No cloud copy.

**D8 — Entry points.** New **Ask** tab (`Tab.ASK`, new labels in 11 languages); "Ask about
your day" on Today; "Ask about this" on each reading (opens the matching chip set).
Free-user answers use scores, not the locked reading reasons, so Ask doesn't give away
paid sections.

**D9 — Policy and consent (blocking for launch).**
1. **18+ gate**: Gemini API terms require users to be 18 or older. One-time sheet before
   the first answer: "I am 18 or older", what is sent to Google and what isn't, "free-tier
   requests may be read by Google reviewers and used to improve Google's AI", AI can be
   wrong. Ask stays closed until accepted. Play target audience set to 18+.
2. **Report an answer** (Play AI-generated content policy): ⋮ → "Report this answer"
   on every answer, inside the app; sends the answer text and a reason by email intent
   (no server on Spark). Thumbs up/down alongside.
3. **Privacy policy v1.4** (owner deploys hosting): AI section, Google as processor,
   human review and training on the free tier.
4. **Data Safety**: declare question/chart summary as **collected** ("App activity → other
   user-generated content"), purpose app functionality, not shared (Google is a processor).
5. **Listing**: replace "birth details never leave your phone" with "Your name and birth
   details stay on your phone; Ask Pushya sends a short chart summary to Google Gemini."

**D10 — Cleanup of the POC chat.** Remove the six personas, per-minute wallet billing,
`ChatBillingController`, `Wallet` init, `RC_FREE_MINUTES`, the persona list on `Tab.HOME`
and the `CHAT_ENABLED` constant (replaced by the Remote Config switch). Raw error text
(`t.message`) replaced with friendly strings.

**D11 — Reviewer access** unchanged (`premium_grant_uids`); App-access notes get one line.

## 3. Build steps (≈6–7 days)

1. Remove persona/wallet POC; `Tab.ASK` shell; `ask_enabled` switch (1 d)
2. Question catalogue: ~40 chips by topic, each with the facts it needs; daily rotation;
   strings in 11 languages (1.5 d)
3. Gemini client rework: system instruction, safety settings, pinned model, limited-use
   App Check, error mapping; per-question fact builder + identifier test (1 d)
4. Allowance store + paywall source + answer history + report/thumbs (1 d)
5. Consent sheet with 18+ gate; entry points on Today and readings (0.5 d)
6. Scripted device test with the debug mock + live answers on the test phone in 3 languages;
   red-team the chips for unsafe answers (1 d)
7. Privacy v1.4 text, Data Safety notes, listing lines (0.5 d)

**Owner console steps:** read the free daily quota in AI Studio; App Check enforcement on
for AI Logic; deploy privacy v1.4; update Data Safety and target audience.

## 4. Measurement
`ask_open` (source), `ask_answer` (topic, ok/blocked/quota, latency), `ask_limit_hit`,
`ask_report`, thumbs, paywall views with `source=ask`. Analytics is consent-gated, so quota
errors are also counted on the device and shown in a debug screen.

## 5. Later (not 1.2)
Free-text questions (option C), voice, tarot cards, partner/family charts in Ask, cloud
history, paid Gemini tier.
