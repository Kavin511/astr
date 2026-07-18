# Astr — v1 Scope (One-Pager)

**Product:** A Vedic (Jyotish) astrology app — India-first. Users enter birth details, get a
trustworthy kundli, check marriage compatibility, and chat with AI "astrologers" for
personalized guidance behind a paywall.

**Date:** 2026-07-18 · **Status:** v1 scope, pre-build

---

## Guiding principle

Establish **calculation trust first**, monetize the two highest-intent moments
(**matchmaking** + **chat**), and cut everything else. If the kundli is wrong, nothing else
matters.

## The product loop

> **Know me** (kundli) → **answer my big question** (matching / chat) → **pay to continue** →
> **come back daily** (horoscope).

## System decision

- **Vedic (sidereal), India-first.** Ayanamsa: **Lahiri**.
- Architect the engine so **Western (tropical) is a later config swap** — don't hard-code Vedic
  assumptions so deep that adding Western means a rewrite. Do *not* build Western in v1.

---

## v1 — MUST HAVE

| # | Feature | Why it's in v1 | Notes |
|---|---------|----------------|-------|
| 1 | **Onboarding + profile** | Captures the inputs for everything | DOB, **exact birth time**, place → geocode to lat/long + timezone (incl. historical DST) |
| 2 | **Kundli generation** | Trust foundation | Rashi, planets, houses, **lagna**, **nakshatra**. Lahiri. Must match AstroSage exactly. |
| 3 | **Kundli Matching (Guna Milan)** | Killer feature + paywall + shareable | 36-point Ashtakoot + **Mangal Dosha**. Deterministic. High willingness to pay. |
| 4 | **Daily horoscope** | Daily retention hook | Moon-sign/nakshatra based. Precompute via Batch API (50% off). |
| 5 | **AI astrologer chat** | Monetization engine | Personas grounded in the user's chart. Free window → paywall. |
| 6 | **Wallet + payments** | Intent → revenue | Google Play Billing. Coins (pay-per-chat) for v1; subscription later. |
| 7 | **Auth** | Identity + saved charts | Phone OTP or Google. |

## SHOULD HAVE — v1.1 (right after launch)

- **Dasha timeline** (Vimshottari) — powers "when will X happen"; deepens chat.
- **Push notifications** — cheapest retention lever (daily horoscope nudge).
- **Subscription tier** — better LTV once retention data exists.
- **Hindi language** — major reach unlock.

## CUT from v1 (valid, but later)

Divisional charts (D9 Navamsa etc.) · Panchang / Muhurta · Remedies & gemstone commerce ·
**Live human astrologers** · Video/voice calls · Transit reports · Multi-profile family accounts.

---

## Build sequence (order matters)

```
1. Engine + validation    → kundli that matches incumbents. Do NOT proceed until this passes.
2. Matchmaking            → Guna Milan on top of the engine (reuses same data).
3. Chat + personas        → interpretation layer, grounded in the chart.
4. Paywall + wallet       → monetize chat + matching.
5. Daily horoscope + push → retention, batched/cheap.
```

## Non-negotiables

- **Validate step 1 before building features.** Take ~20 known birth details; compare kundli
  field-by-field against AstroSage. Nakshatra / lagna / dasha must match. Make-or-break.
- **If forced to choose, ship matchmaking before chat** — clearest paid value, no persona/prompt
  tuning, inherently shareable ("check our compatibility").

---

## Architecture — hybrid (confirmed)

A backend is **mandatory** (AI chat must proxy the Claude key; purchases must be
verified server-side). But the astrology *computation* runs **on-device** — it's
the free, high-volume hook, so it should be instant, work offline, and cost ₹0
per chart even for users who never convert.

```
ON-DEVICE (free, instant, offline, ₹0/chart)
  └─ Kundli engine + Guna Milan matchmaking   (Kotlin/Java Swiss Ephemeris)

BACKEND — thin, mostly managed (the paid & stateful parts)
  ├─ AI chat proxy   (holds Claude key)        ← forced
  ├─ Purchase verify + wallet balance          ← forced
  ├─ Daily horoscope (batched, cheap)
  └─ Chat history + profile sync

FIREBASE
  └─ Auth + Firestore (datastore)
```

Engines are developed **reference-first in Python** (validated against AstroSage),
then ported to on-device Kotlin and regression-checked against the Python oracle.

## Tech stack (reference)

| Layer | Choice |
|-------|--------|
| App | Kotlin + Jetpack Compose, MVVM, Hilt |
| Astrology engine | Swiss Ephemeris — **on-device** (Java port); Python reference oracle in `engine/` |
| Chat AI | Claude API (Sonnet 4.6 for depth; Haiku 4.5 for the free hook) — **server-proxied** |
| Backend | Thin, mostly managed — chat proxy + purchase verify + wallet + horoscope batch |
| Auth | Firebase Auth |
| Data | Firestore — charts, chat history, wallet |
| Payments | Google Play Billing (verified server-side) |

## Economics (at a glance)

- **AI COGS** is the real variable cost; servers are minor. Prompt caching (system prompt + chart)
  is the biggest lever (up to ~90% off repeated context).
- Free 6-turn session ≈ **₹2** (Haiku) to **₹5** (Sonnet). Paid 30-turn session ≈ **₹8–25**.
- With a ₹100–300 price point, AI gross margin is **80–90%**. Risk is **conversion rate**, not
  inference cost.

## Compliance flags

- **AI personas** — present transparently (AI companions, not fake humans). Presenting AI as real
  named astrologers risks Google Play deceptive-behavior policy and consumer-protection law. Same
  mechanics, same revenue — honest framing.
- **Swiss Ephemeris licensing (LAUNCH BLOCKER)** — the on-device engine uses Swiss Ephemeris (Java
  port), which is **dual-licensed AGPL-3.0 OR a paid commercial license from Astrodienst**. AGPL is
  incompatible with a closed-source paid app. Before launch: **buy the commercial license**, or swap
  to a permissively-licensed ephemeris (Moshier/VSOP87 are public-domain at the source level). The
  Python reference and `astrocore` are architected so the ephemeris is a pluggable seam
  (`Ephemeris` interface), so switching backends later is low-cost.
