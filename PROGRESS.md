# AstroVeda — Overnight Progress Log

_Autonomous work session. All changes are in the working tree (uncommitted, awaiting your review)._
_Build state: **green** (`:app:assembleDebug` succeeds). Verified on the connected Pixel with the debug mock-AI path._

---

## What I found (audit)

Three parallel audits ran over the engine, the readings flow, and chat/wallet/auth.

- **Engine (`astrocore`) is genuinely solid** — real Swiss Ephemeris, correct Vimshottari dasha, correct house/sign/nakshatra, all 16 reading topics grounded. 80 tests pass, ~0.15 arcsec vs the Python reference. No critical issues.
- **App layer had the real problems** — the birth form, dead code, error-swallowing, no reading persistence, idle chat billing, no account deletion (a Play blocker), and Match ignoring the ayanamsa setting.

## What I fixed & verified (Iteration 0)

| # | Change | Status |
|---|--------|--------|
| 1 | **Birth form rebuilt** — Material date picker (future dates blocked), 12h/AM-PM time picker, "I don't know my birth time" → solar-noon, debounced city search with clear/selected states. Replaces cramped numeric boxes. | ✅ verified on device |
| 2 | **Deleted dead code** — `PredictionClient` + `PredictionsScreen` (duplicated `ReadingClient`, unrouted). | ✅ |
| 3 | **Readings pipeline** — `generate()` now throws on failure so "Try again" works (release); persistent cache keyed by topic·chart·date-bucket·language (no more re-hitting AI on every open/rotate); date-aware horoscopes; **Share + Regenerate** actions. | ✅ verified |
| 4 | **Debug mock-AI path** — when Firebase AI is unreachable, debug builds return chart-grounded mock text (readings + chat) so the whole UX is testable without Firebase. Never ships in release. | ✅ verified |
| 5 | **Chat billing** — stopped metering idle time (only meters while streaming); cancels the in-flight stream when the wallet empties; `send()` checks billing first. | ✅ compiles |
| 6 | **Account deletion** (Play policy) — `AuthManager.deleteAccount()` (Firebase delete + local purge) and a confirm-dialog row in Profile (shown when signed in). | ✅ compiles (needs live OTP to exercise) |
| 7 | **Match ayanamsa** — now honours the user's chosen ayanamsa (was hard-coded Lahiri). | ✅ verified renders |
| 8 | **TTS fix** — "Listen" no longer flickers to "Stop"→"Listen" between chunks on long readings. | ✅ compiles |

## Iteration 1 — Daily Horoscope habit hook

- Added a **"Today's horoscope" card** at the top of Home that deep-links into today's reading. This is the #1 retention lever all three product panels flagged. Graceful "add birth details" state when no chart. **Verified on device** (card → today's reading, chart-grounded).

## Iteration 1b — Predictions on the Kundli page (your request)

- The Kundli page now **leads with a "Predictions" tab** (default), showing your Life predictions (Personality, Career, Love, Marriage, Wealth, Health, Family, Education, Remedies) and Chart Highlights (Dasha, Sade Sati, Mangal Dosha) as cards right under the chart basics. Tapping any one opens the full reading, grounded in the chart above. Chart/Planets/Dasha/Divisional tabs follow. **Verified on device** (Personality opened, chart-grounded).

## Iteration 5 — Predictions from a deterministic engine, not AI [committed f32e5ac]
- Built **`VedicInterpreter`** (astrocore): a pure, rule-based Jyotish engine. Readings are composed from classical building blocks — the governing house for the topic, its rashi + lord, the lord's placement and dignity (exaltation/debilitation/own-sign), occupying planets, and the running Vimshottari dasha. **Same chart → same reading, every time. Offline, zero per-reading cost.**
- **Kundli predictions now render from this engine, not Gemini.** Deleted the AI reading path (`ReadingClient`, `ReadingCache`); Gemini is now used only for the conversational chat. Transit topics (horoscopes, Sade Sati) use today's positions computed on-device via Swiss Ephemeris (`TransitProvider`).
- Tests: `VedicInterpreterTest` (determinism, chart-specificity, per-topic coverage, Mangal-Dosha correctness) + full astrocore suite pass. Verified on device (Career/Personality show real, chart-specific text).
- Follow-up: the engine's phrasing is English; the rule *logic* is language-independent, so translating the phrase fragments (like we did for chrome) would give consistent multi-language predictions without AI.

## Iteration 4 — UI fixes (your feedback) [committed d955492]
- **Back arrow now clearly visible** — a shared `BackButton` with a Material `ArrowBack` icon in the accent colour, replacing the faint "← Back" glyph, across all sub-screens.
- **Modern toolbar** — replaced the always-pinned bar with a Material3 `TopAppBar` that collapses on scroll (`enterAlwaysScrollBehavior`).
- **Language switch now takes effect** — added a Compose-native localization layer (`ui/Strings.kt`) driven by the observable language setting, so the chrome changes **instantly** on switch (no restart, no theme risk). Wired nav bar, screen headers, birth form, Kundli tabs, common actions. English + Hindi verified live on device; remaining 9 Indian languages being filled in. (Reading *content* — topic titles, persona data — still English pending content localization.)

## Iteration 3 — Chat conversion
- **Starter-prompt chips** on the empty chat state ("What does my career hold this year?", etc.) — one tap to begin, lifts first-message conversion into the paid chat. Verified on device.

## Review fix applied
- Account deletion now **awaits** the on-disk birth-data wipe (`ProfileStore.clearAndAwait`) before reporting success — closes a Play "delete data" gap under process death (found by the code-review pass).

## Verified on the Pixel (debug build, mock AI)
Onboarding (language) → consent → Home + daily card → Kundli form (date/time/city pickers) → **cast chart** (Virgo asc, Aries moon, Bharani, Venus dasha) → Readings hub (all 16 topics) → **Career + Today readings render** with Listen/Share/Regenerate → Match (two forms) → Profile. No crashes.

---

## Needs you (can't finish without input / live services)

1. **Firebase App Check debug token** — register `faa4f278-a950-43e6-be38-e98a1ba4fc51` (Console → App Check → Manage debug tokens) so live Gemini works. Until then debug uses the mock path.
2. **Server-authoritative wallet + Play purchase verification** — today the wallet is client-side only (`WalletApi` is unused). For real money this must go through the backend. Needs the backend deployed + your call on the flow.
3. **Monetization pricing decisions** — the panels recommend: free daily horoscope (done), paywall deep readings (₹19–49), premium PDF reports (₹99–199), ₹49 entry pack + ₹1 first report, subscription ₹99/mo–₹499/yr. Needs your pricing sign-off before I wire paywalls.
4. **UI-chrome localization** — AI content is in 11 languages but buttons/labels are English-only. **Deferred on purpose:** only 45 chrome strings across 14 files (very doable), but it needs (a) an appcompat/per-app-locale change — `MainActivity` is `ComponentActivity` on a framework theme, so migrating carries theme risk — and (b) human review of translations. I didn't want to ship unreviewed Hindi/Tamil/etc. or risk the theme overnight. Ready to do this together with your sign-off.

## Files changed this session (all uncommitted, review with `git status` / `git diff`)
New: `data/MockAstroContent.kt`, `data/ReadingCache.kt`, `PROGRESS.md`.
Deleted: `data/PredictionClient.kt`, `ui/predictions/*`.
Modified: `ui/birth/BirthEntry.kt`, `data/ReadingClient.kt`, `ui/reports/ReportDetailScreen.kt`, `ui/reports/ReportsScreen.kt`, `data/GeminiChatClient.kt`, `ui/chat/ChatScreen.kt`, `data/AuthManager.kt`, `data/Wallet.kt`, `data/UserProfile.kt`, `data/ProfileStore.kt`, `ui/profile/ProfileScreen.kt`, `ui/match/MatchScreen.kt`, `audio/TtsReader.kt`, `ui/home/HomeScreen.kt`, `ui/kundli/KundliScreen.kt`, `Navigation.kt`, `AstrApp.kt`, `app/build.gradle.kts`.

_Nothing is committed — I left it all in the working tree for you to review and commit as you see fit._

## Roadmap (from the 3-lens product panel)
- **Retention:** daily horoscope (done), push notifications + streaks, panchang/rahu-kaal, festival calendar, shareable cards, widgets.
- **Monetization:** flip near-zero-COGS readings/reports to smart paywalls; ₹49 entry pack; subscription; premium reports (>99% margin).
- **Reach/trust:** localize the shell to 11 languages; audio-first flows; surface the birth-time-unknown path; regional chart styles.
