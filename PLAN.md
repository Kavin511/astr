# Astr — Product Plan & Roadmap

_Last updated: 2026-08-11. Supersedes the roadmap section of PROGRESS.md._

## The thesis (why we're doing this)

Astrology/fortune-telling is a **high-LTV, emotionally-driven** category where a *small*
paying base gets you to real money — unlike ads-based apps that need internet-scale traffic.
The expensive, hard-to-copy asset (a correct, on-device, offline, zero-marginal-cost
astrology engine) **is already built and validated.** The plan below squeezes two products
out of that one engine:

1. **AstroVeda (India, Vedic)** — nearly done. Ship it as a *free* launch to break paralysis,
   warm up the Play account, and get real retention data. Low ARPU, so this is the **learning
   launch**, not the money engine.
2. **The Compatibility app (EU → JP → US, Western/subscription)** — where the money is.
   High-ARPU markets, subscription model, viral-by-design distribution. This is **the next goal.**

Guiding rule for a solo, stressed founder: **sequential, not parallel.** Finish the thing that's
80% done before starting the exciting thing. Momentum compounds; half-finished products don't.

---

## Phase 0 — Ship AstroVeda India (Free v1)  ← finish line, ~2 weeks

Status: **code-complete for a free launch.** Chat/wallet gated behind "coming soon", so no
server-wallet work needed. Remaining work is mostly external ops.

### Code (small, mostly done)
- [x] B1 — `assembleRelease` lint gate fixed
- [x] H1 — `allowBackup="false"` (PII stays out of cloud backup)
- [x] Cleartext removed, release logs guarded, chat gated to "coming soon"
- [ ] Wire hosted privacy-policy URL into `ConsentScreen` (currently a TODO)
- [ ] Run `./gradlew :app:assembleRelease` once and confirm a signed `.aab` is produced

### External (you) — these gate the launch date
- [ ] **Rename off "AstroVeda"** (trademark risk vs AstroVed). Pick a neutral brand → update
      `applicationId`, app label, keystore alias references, store listing. Do this FIRST — it
      touches everything downstream.
- [ ] **Verify the ephemeris license** (`de.thmac.swisseph` port). Get the port's license in
      writing; if it's AGPL, buy the Astrodienst commercial license or swap to a public-domain
      ephemeris (Moshier/VSOP87 at source). **Launch blocker — do not skip.**
- [ ] Host privacy policy (from `PRIVACY.md`) + an account-deletion request page (public URLs)
- [ ] Fill real legal entity + grievance-officer email in the privacy policy
- [ ] Play Console: create listing, complete **Data Safety** (declare name/phone/birth
      details/chat/purchase history) + content rating
- [ ] **Start closed testing NOW** — new personal accounts need ~12 testers for 14 days. This is
      the longest-lead item; everything else can happen in parallel with it.

**Definition of done:** signed `.aab` uploaded, closed testing complete, listing live. No revenue
expected — this is the learning launch.

---

## Phase 1 — Turn on money the SIMPLE way  ← after Phase 0 retention data

The audit's blocker (H2) is that the **coin wallet is client-side and tamperable**. Don't fix the
coin wallet — **replace the model.** Ship a **Play Billing subscription** instead:

- Play verifies subscription entitlement itself → **no custom server wallet needed** for a lean launch.
- Subscription unlocks: unlimited Guna Milan matches, premium PDF reports, and (when ready) chat.
- Far less exploitable than a coin balance; also aligns with the EU/JP/US model below.
- Only build the server-side `WalletApi` path later, if/when coin-style micro-purchases prove worth it.

This is the cheapest path from "free app" to "app that makes money."

---

## Phase 2 — THE MONEY GOAL: Compatibility app (EU → JP → US)  ← the real bet

**Positioning:** "Co-Star, but for the two of you." A compatibility-*first* app where two people
connect and get a daily, shareable, paired reading. Subscription. Viral invite loop is the growth engine.

**Why it's the money play:** high-ARPU markets, subscription LTV, and distribution built into the
product (every user invites a second user → no ad budget required). ~1,700 subs ≈ $10k/mo;
~14k subs ≈ $1M/yr ceiling.

### Reused from the AstroVeda platform (~60–70% — the expensive part is done)
- `astrocore` engine skeleton + pluggable `Ephemeris` interface
- Firebase auth, chat proxy, Play Billing plumbing, chart-casting UI
- The deterministic-interpreter pattern (zero marginal cost per reading)

### Genuinely NEW (do not underestimate)
1. **Western tropical engine** — the "later config swap" from SCOPE.md, now actually built
   (tropical zodiac, Placidus/whole-sign houses, aspects). Architecture already supports it.
2. **Western synastry** — compatibility between two charts (aspects between partners' planets).
   This is NOT Guna Milan; Guna Milan is Vedic/India-specific.
3. **The viral invite loop** — the current `Match` screen has one person type in both people's
   details. The new model is **two separate users connecting via an invite link** (paired accounts,
   invites, shared daily reading). New data model. *This is the app's whole edge — without it, it's
   just a worse Co-Star.*
4. **Shareable result** — the compatibility result must be a screenshot people *want* to post.
   This is the viral trigger; invest design time here.
5. **Subscription paywall** (from Phase 1) + **English-first content**; Japanese (相性占い) as a
   later localization once revenue funds native-quality translation.

### Validate BEFORE building (1 week, ~$0)
Do not build Phase 2 on faith. First:
- Post couple-compatibility short-video content (TikTok/Reels) — free, this niche is huge there.
  View counts = your future organic growth rate, measured before writing code.
- Stand up a one-page waitlist. If short-video traffic converts to signups → demand confirmed.
- Only then build the MVP: connect two users → shareable compatibility result → daily paired
  reading → paywall after a few free days.

### Market order & localization
- **English first** — covers UK/Ireland natively + high-pay Nordics/Netherlands + passive US revenue.
- **Japan phase 2b** — huge 占い market, localization moat, but requires native-quality Japanese +
  correct Japanese fortune systems. Only after English traction funds it.
- **Don't geo-block the US** — just don't spend on it; take the passive revenue.

---

## Open decisions (need you)
1. **New brand name** for the India app (unblocks Phase 0 listing).
2. **Ephemeris license** — verify or swap (blocks any paid distribution of either app).
3. **India monetization depth** — keep AstroVeda lean/free-ish and pour energy into Phase 2, or
   invest in India subscription too? (Recommendation: keep India lean; the money is Phase 2.)
4. **Japanese quality path** — do you have a realistic route to native Japanese? This decides
   whether Japan is a core bet or a distant phase 2b.
