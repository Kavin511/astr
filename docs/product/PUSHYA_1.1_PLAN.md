# Pushya 1.1 — "From POC to product"

Owner: Dev Studio Works · Plan date: 2026-11-03 · Branch: `release/1.1` · Target: 1.1.0 (versionCode 5)

Inputs: live device test of 1.0 (3) on 2026-11-03, plus five discovery reports covering architecture, the astro engine, the market, billing/backend and localization. Play market data was fetched on 2026-11-03.

---

## 0. TL;DR

1.0 is engineering-complete but feels like a demo:
- It opens on a wall of 🔒 rows.
- The daily reading is 4 sentences.
- Nothing happens after you enter your birth details.
- There's nothing new tomorrow.
- Most screens are English-only, even after you pick another language.

1.1 fixes the *experience* rather than adding breadth:

1. **Today home.** A Panchang for your city, a personal day score with a reason, timings to use or avoid, a lucky colour/number/hora, and upcoming vrats.
2. **Cosmic-profile reveal.** A shareable "this is you" moment right after onboarding.
3. **Richer readings.** Each reading gets life-area sections with scores, a chart-grounded "why", and lucky elements.
4. **Premium preview, not lock walls.** Every reading opens; free users see the first section and the rest is blurred. Adds yearly plans and free trials with honest terms.
5. **Kundli PDF.** Free and shareable.
6. **Finish.** Every screen localized in all 11 languages, Help & feedback, Rate, notifications asked at the right moment, and a privacy policy that matches reality.
7. **Measurement.** Consent-gated funnel analytics. Today the app logs no events at all.

The backend is designed but deliberately **not** in 1.1 (see §5).

## 1. Why 1.0 feels like a POC (evidence)

| Symptom | Evidence |
|---|---|
| The first screen after onboarding is mostly 🔒 | `ReportsScreen.kt:353-359`; StartTab = REPORTS (`Navigation.kt:87`) |
| The daily reading is 4 sentences, and Day ≈ Week | `VedicInterpreter.horoscope()` :648-687 emits 4 phrases; Day and Week are both Moon-driven (:661) |
| No "aha" after birth details | Saving the profile just reveals the list |
| Nothing daily besides the reading | No Panchang, tithi, Rahu kaal or festival code in the repo |
| Mixed-language UI | ~300 reachable hardcoded English strings; only 48 keys in `AppStrings` |
| Can't measure anything | No custom analytics events anywhere |
| Raw errors / stale copy | `e.message` shown at Kundli:86, Match:64, Reports:258, Profile:100; About says "astrologers are AI companions" while chat is hidden |

Market reality (Play India, 2026-11-03):
- **Expected above the fold:** greeting, tithi/paksha/nakshatra, sunrise and sunset, a personal daily card with score and lucky elements, quick tiles.
- **What users complain about:** wallet and per-minute dark patterns, surprise charges after trials, generic templated predictions, ads.

**Our position:** no ads, no wallet, one honest price, the trial end date shown up front, a chart-grounded "why", on-device and private.

## 2. Goals, non-goals, metrics

**Goals:**
- Lift D1/D7 retention via a daily reason to open the app.
- Lift paywall → trial/purchase via previews and honest trials.
- Grow organic installs via shareable artefacts and ratings.

**Non-goals for 1.1:**
- Backend, chat, push campaigns, widgets, family profiles, a named-festival calendar, plan switching.

**Metrics** (Firebase Analytics, consent-gated; event names in §9):

| Metric | Definition |
|---|---|
| Onboarding completion | `onboarding_complete` / first_open |
| D1/D7 return | `today_view` on day 1 / day 7 |
| Reveal share rate | `reveal_share` / `reveal_view` |
| Paywall conversion | `purchase_result{result=success}` / `paywall_view` |
| Trial conversion | Play Console |
| Ratings volume | Play Console |

## 3. Decisions the owner must make (recommendations in bold)

| # | Decision | Why it matters | Recommendation |
|---|---|---|---|
| D1 | **Phone OTP on Firebase Spark.** Firebase docs list "Verification code SMS messages" as *Blaze plan only*. | The Play reviewer's fictional test number works, but **real users' sign-in likely fails**. Sign-in currently gives users no benefit (no sync); it exists for the reviewer premium grant and account deletion. | **Test once with your own number on a Play-installed build.** If it fails, either move the project to Blaze with a budget alert (a few rupees per SMS), or keep Spark and demote "Sign in" to a quiet "Account (optional)" row. |
| D2 | **Plans in Play Console.** The code supports any configuration. | Price is your call. | **Add base plan `yearly` ₹999 (P1Y) with offer `trial-7d`: 7 days free, eligibility "never had this subscription". Keep `monthly` ₹199 with no trial.** Present yearly as "₹83/month · save 58%". |
| D3 | **AGPL** (Swiss Ephemeris). About says "Open source — AGPL-3.0" but the repo is private. | Legal exposure, not a Play rejection. | Publish the source (strip test codes from `FIREBASE_SETUP.md` first) **or** buy the Swiss Ephemeris professional licence. 1.1 leaves the About line unchanged until you decide. |
| D4 | **Native translation review.** The existing packs show machine-translation errors (e.g. Tamil renders "lift" as "sleep"). | Credibility in 10 languages. | Paid native reviewers with astrology knowledge for hi, ta, te, bn and mr first, using a key/en/context CSV export. 1.1 translations are model-generated with a Jyotish glossary; treat them as drafts. |
| D5 | **Backend timing and platform.** | Needed for chat, push and authoritative entitlement. | **Cloudflare Workers + D1 in 1.2** ($0 at our scale, no cold starts). Do the long-lead Google steps now: service account and Play Console API access take ~24 h to propagate. |
| D6 | **Privacy-policy fix deploy.** The live policy says "we do not collect location" while Data safety declares approximate location. | Policy/Data-safety mismatch is a known flag reason. | Deploy the corrected policy (it's a website change, no app update needed) as soon as you approve. |

## 4. 1.1 scope and acceptance criteria

### F1 — Today home (new start tab)
- **Entry:** `Tab.TODAY` becomes the start tab, labelled "Today" and localized. If there's no chart yet, show the shared birth-onboarding section (extracted from Readings). Until `ProfileStore.restored` is true, show a skeleton, never a flash of onboarding.
- **Cards, top to bottom:**
  1. **Greeting:** name or a localized "Namaste", plus the date and vara in the app language.
  2. **Day score:**
     - 10–95, with a band: Favourable ≥70 / Mixed 45–69 / Careful <45.
     - A one-line *why* (the top factor, e.g. "Moon transits your 11th — gains and friends").
     - A practical tip.
     - "Shifts after HH:MM" when the Moon changes sign or nakshatra later today and the score moves by ≥10.
     - CTA → today's reading.
     - Formula: Chandrabala + Tarabala + vara-lord relation + dasha/antar transit + Jupiter background + Sade Sati, `clamp(round(55+Σ),10,95)` (engine report §g).
  3. **Panchang** for the selected city:
     - A chip shows the city. It defaults to the birth city; tapping opens the shared `CityPickerField`. No location permission is ever requested.
     - Sunrise/sunset, moonrise/moonset (nullable), tithi + paksha, nakshatra, yoga, karana, each with "upto HH:MM, then X".
     - Always Lahiri, regardless of the chart ayanamsa setting.
  4. **Timings:**
     - Avoid: Rahu kaal, Yamaganda, Gulika.
     - Good: Abhijit (none on Wednesday), Brahma muhurta.
     - A live "now" state, e.g. "Rahu kaal now · ends 12:04".
  5. **Lucky today:**
     - Colour (swatch + name): the vara lord's colour, unless that lord is an enemy of the natal Moon-sign lord, in which case use the lagna lord's.
     - Number: the Moon-nakshatra lord's number.
     - Hora: the first hora of the lagna lord that doesn't overlap Rahu, Yamaganda or Gulika.
  6. **Upcoming observances** for the next 30 days, at sunrise tithi:
     - Ekadashi, Purnima, Amavasya, Pradosh (Trayodashi), Sankashti Chaturthi (Krishna Chaturthi), Masik Shivaratri (Krishna Chaturdashi), and Sankranti (Sun sign ingress).
     - Each row shows the date and localized name.
  7. **Quick tiles:** Kundli, Match, Readings, plus Premium if not premium.
  8. **Upgraders** (profile exists, reveal never shown): a "See your cosmic profile" card that sets `RevealStore.pending`.
- **Engine:**
  - `astrocore/Panchang.kt` returns spans covering [sunrise, nextSunrise), which handles kshaya and vriddhi days.
  - End times by bisection to 1 s. `swe_rise_trans` with upper limb + refraction.
- **Accuracy and performance:**
  - Sunrise ±2 min and term end times ±2 min against a pyswisseph golden file (`engine/` reference pattern). Indices must match exactly.
  - Three Drik-style fixtures: 2024-04-08 new moon (Amavasya ends 23:51 IST), 2025-09-07 full moon, and Diwali 2024 Delhi.
  - Compute off the main thread; cache per (date, city); recompute at midnight and when the city changes.

### F2 — Cosmic-profile reveal
- **Trigger:** once, after the first `UserProfile.set()` (`RevealStore.pending`), or from the Today upgrader card. Shown as an `Overlay.REVEAL`.
- **Content:**
  - An archetype headline by Moon sign.
  - Rashi + trait; nakshatra + pada + lord + trait; lagna + trait.
  - Ruling planet (lagna lord); element (signIndex % 4) and modality (signIndex % 3).
  - Gana and yoni animal.
  - Natal lucky colour/number/day.
  - Current mahadasha line.
  - Use the existing translated sign and nakshatra traits; add ~40 new keys in `RevealStrings`.
- **Animation:** staggered reveal. Respect the system "remove animations" setting.
- **Share:** a 1080×1350 image card (WhatsApp-friendly) with "Made with Pushya" and the Play link in the share text; text fallback.
- **Continue:**
  - Show a soft-ask card for notifications ("Get your day score every morning at 9?") only if a runtime permission is needed and hasn't been asked yet.
  - Then the system dialog, then Today.
  - Mark `shown` so it never auto-repeats.

### F3 — Richer readings
- **Model** (extends the existing types, so share and TTS keep working):
  - `Section(heading, paragraphs, area, score, why)`
  - `Reading(title, sections, scores: List<AreaScore>, lucky)`
  - `LifeArea { OVERALL, LOVE, CAREER, HEALTH, MONEY }`
- **Horoscopes:**
  - Today, Week, Month and Year each get Overview + Love + Career + Health + Money + Guidance, each life-area section with a score and a why line.
  - Distinct drivers: Day = Moon, Week = Moon + Mercury/Venus, Month = Sun, Year = Jupiter + Saturn.
  - Day and Week must no longer read the same.
- **Life topics** (career, love, marriage, wealth, health, …): a header score for the topic's area plus a why line, alongside the existing natal analysis.
- **Score:** `clamp(50 + N + D + T, 5, 95)` — natal promise ±20, dasha ±15, transit from Moon ±15 (engine report §d). The why line comes from the largest-|weight| factor via one template per `FactorKind`.
- **Determinism:** `interpret(..., now: Instant = Instant.now())`. No `Instant.now()` remains inside astrocore logic (ChartInsights included). Golden tests pin outputs for a fixed chart and instant.
- **Phrases:**
  - New keys live in a new `ScorePhrases` data class with **no English defaults**, so a missing translation fails to compile.
  - A parity test checks every pack has the same map keys and `{placeholder}` sets.
  - Templates never attach a suffix directly to a placeholder (agglutinative languages).
- **Preview gating:**
  - Lists always open the reading.
  - Free users of premium topics see the score header and `sections[0]`; the rest is blurred (`Modifier.blur` on API 31+, a gradient fade plus placeholder bars below).
  - Blurred content is hidden from TalkBack (`clearAndSetSemantics`).
  - Listen and Share use only the free part.
  - CTA: "Unlock the full reading" plus trial text when a trial offer is available, else the price.

### F4 — Premium and paywall
- `billing/OfferCatalog.kt`: a pure, JVM-tested layer (billing report Part 1). Groups base plans, keeps monthly/yearly auto-renewing, prefers an eligible free-trial offer, ignores `hidden`/`winback` tags, sorts yearly first.
- **Plan picker:**
  - Yearly is the default and highlighted, showing per-month equivalent and a savings badge (≥10%).
  - The trial badge appears only if the offer is returned.
  - With monthly-only config, show a single card (today's UI). With ProductDetails unavailable, show a localized fallback price and still allow Subscribe.
- **Honest copy from pricing phases:**
  - "7 days free, then ₹999/year. Cancel anytime in Google Play before {date} and you won't be charged."
  - "We'll remind you 2 days before your trial ends."
- **Trial reminder:** a local notification at trialEnd − 48 h (WorkManager one-time, own channel).
- **Purchase handling:**
  - `FlowOutcome.OfferChanged` → refresh and show the new terms. Never charge without the terms the user saw.
  - `setObfuscatedAccountId(sha256(installUuid))`.
  - Persist `{token, basePlanId, offerId}` at purchase time.
- Plan switching is out of scope (the "Manage subscription" deep link remains).
- The debug build uses the fixture catalog so the picker is testable without Play.
- All paywall copy goes into `PremiumStrings` ×11.

### F5 — Kundli PDF (free)
- "Download PDF" sits in the Kundli action row. It renders on-device with `PdfDocument` + `StaticLayout` (Indic shaping), A4, in the app language.
- **Pages:**
  1. Cover: name, birth details and place, ayanamsa, generated date, branding.
  2. Rasi chart in the user's chart style (captured bitmap) + Navamsa D9.
  3. Planets table: sign, degree, nakshatra, pada, house, retrograde.
  4. Vimshottari maha + current antar periods.
  5. Yogas and Mangal dosha.
  6. The Personality reading (free section).
  7. Disclaimer, with page numbers throughout.
- **Share:** share sheet (FileProvider `exports/`) or "Save to Files" (SAF `CreateDocument`). No storage permission.
- Kundli screen, chart glyphs (Su/Mo/La) and the Varga section are localized here.

### F6 — Finish and localization
- **Every reachable screen localized** via per-feature string tables (`ui/l10n/Localized.kt` pattern, §7). That covers:
  - Profile, Auth, Consent (a DPDP §5(3) requirement), Settings, Match, BirthEntry, ReadingTopics, Share cards, language/onboarding sheets, UserFacingErrors, notifications.
  - Dead code (chat, wallet, persona, HomeScreen) is skipped.
- **Data and formatting:**
  - Show engine values in the app language: sign, planet and nakshatra names via `phrasesFor(lang)`, plus Guna-milan koota names and verdicts.
  - Dates and times use the app-language locale.
  - No `e.message` is shown anywhere.
- **Profile:**
  - **Help & feedback:** mailto to the support address with a prefilled subject and diagnostics (version, device, Android, language, premium yes/no). Never the UID or birth data.
  - **Rate Pushya:** `market://` link with https fallback.
- **In-app review** (`com.google.android.play:review-ktx`):
  - Only when streak ≥3 days and right after a reading.
  - At most once per 90 days.
  - Never in the first session, after an error, or after a paywall dismiss.
- **Settings:** the reminder toggle requests permission; after a permanent denial it opens the app's notification settings.
- **About:** replace the stale AI-astrologer line with accurate copy. Leave the AGPL line until D3 is decided.
- **Docs** (no deploy without D6):
  - PRIVACY.md v1.3: location sentence fixed, Panchang-city row, a PDF/share section, a contact section.
  - `site/privacy.html` regenerated.
  - `store/listing.md` updated for Today/Panchang, the PDF and plans/trial terms.
- **L10n completeness test:** no non-English table field may equal English, with an allowlist for brand and proper nouns.

### F7 — Funnel analytics
- **Wrapper:** `data/Analytics.kt` with `Analytics.log(event, params)`. It's a no-op unless Firebase is configured and consent is granted.
- **Params:** no PII, no birth data, no free text.

## 5. Deferred to 1.2+ (and why)

| Item | Why not 1.1 |
|---|---|
| Backend: server purchase verification, RTDN, FCM campaigns, chat proxy (Cloudflare Workers + D1) | Content is on-device, so a server gate doesn't stop a patched APK; Play's `queryPurchasesAsync` is already authoritative for honest clients. It adds new data flows and Data-safety changes mid-launch. Ship it with chat/push in 1.2, where server-side resources need gating. |
| Astrologer chat | Needs the backend proxy, cost limits, safety review and a policy update |
| Home-screen widget | Builds on the 1.1 Panchang engine; next obvious retention lever |
| Family profiles | Data-model change (multiple charts) |
| Named festival calendar (Diwali, Navratri…) + observance reminders | Needs lunar-month (amanta/purnimanta) logic and reminder scheduling; 1.1 ships tithi-based observances |
| Monthly ↔ yearly switching | Needs the current base plan from the server or saved prefs plus ReplacementMode handling |
| Dasha-change / Sade Sati alerts | Good premium hooks; after the notification UX settles |
| Email newsletter | Rejected for now: no emails collected (phone OTP), regional-language mobile audience, and it would weaken the privacy story. Prefer push/WhatsApp share cards. |

## 6. Architecture contracts (the foundation commit, made before fan-out)

Short paths: `A/` = `app/src/main/java/com/astroveda/app/`, `C/` = `astrocore/src/main/kotlin/com/astroveda/core/`.

| # | Contract | Details |
|---|---|---|
| K1 | Navigation | `Tab.TODAY` added as `StartTab`, rendering `ui/today/TodayScreen(onOpenReading: (ReadingTopic) -> Unit, onOpenReadings: () -> Unit, onOpenKundli: () -> Unit, onOpenMatch: () -> Unit, onOpenPremium: () -> Unit)` (a stub until W1). `Overlay.REVEAL` is shown while `RevealStore.pending`, rendering `ui/reveal/RevealScreen(onDone: () -> Unit)` (a stub until W3). |
| K2 | `AstroSettings.Language.code` | The engine language code, moved out of `ReportDetailScreen`. |
| K3 | `A/ui/l10n/Localized.kt` | `class Localized<T>(en: T, byLang: Map<Language, T>)` with `forLanguage(l)` and `@Composable current()`. Every feature owns `XxxStrings.kt` (data class with English defaults + a `Localized` instance). **Only W6 edits `ui/Strings.kt`.** Test helper `L10nAssert.assertComplete(tables, allowlist)`. |
| K4 | `C/ReadingModel.kt` | `Reading`/`Section` moved here, extended with defaulted fields; `LifeArea`, `Band`, `AreaScore(area, score, band, why)`, `Lucky(colourKey, number, weekday)`. |
| K5 | `C/LuckyRules.kt` | Planet→number/weekday/colourKey, Chaldean hora order, `colourName(colourKey, langCode)` for 9 colours × 11 languages. |
| K6 | `C/NatalAttributes.kt` | Public gana/yoni/nadi/varna from the nakshatra (exposed from GunaMilan with no behaviour change) + `PlanetRelations.relation(a, b): FRIEND/NEUTRAL/ENEMY`. |
| K7 | Thread safety | `SwissEphemeris` calls synchronized (the single cached engine is shared; Panchang root-finding makes ~200 calls). |
| K8 | Stores | `data/RevealStore` (persisted `shown`, observable `pending`, `markPendingIfFirst()` called from `UserProfile.set()`, main-thread-safe). `data/PanchangSettings` (city label/lat/lon/tz, default = birth place). `ProfileStore.restored` observable. |
| K9 | `data/ReadingAccess.kt` | `freeSectionCount(topic, isPremium): Int?` (null = all). Readings and Kundli Predictions lists always open the reading. The lock label becomes the localized `premiumPreview` chip. |
| K10 | `A/ui/share/ShareFiles.kt` | `saveBitmapToCache`, `exportFile(dir="exports")`, `shareFile(context, uri, mime, title)`; `file_paths.xml` gains `exports/`. |
| K11 | Birth entry | `ui/birth/CityPickerField(selected, onSelect)` made public. `ui/birth/BirthOnboarding.kt` extracted from ReportsScreen, used by Readings and Today. |
| K12 | `A/notif/NotificationPermission.kt` | `needsRuntimePermission(ctx)`, `ReminderSettings.permissionAsked`, `@Composable rememberNotificationPermissionRequester(onResult)`. The app-start request in MainActivity is removed. |
| K13 | `data/ValueMoments.kt` | Listener registry: `readingViewed(activity, topicId)` and `revealCompleted(activity)`. Used for the review prompt and the notification soft-ask. |
| K14 | `data/Analytics.kt` | See F7. |
| K15 | Version | 1.1.0 / versionCode 5. |
| K16 | `PremiumStore.upgradeHint: StateFlow<String?>` | A localized short CTA hint, e.g. "7 days free" when a trial is eligible, else "₹999/year". Null until known. Foundation adds the field; W4 populates it; the W2 preview CTA and W1 Premium tile read it. |

## 7. Workstreams and file ownership

Each workstream runs in its own git worktree from the foundation commit and is merged in order **W2 → W4 → W1 → W3 → W5 → W6**.

| WS | Feature | Owns (may edit) | Must not edit |
|---|---|---|---|
| W1 | Today + Panchang | `C/Panchang*.kt`, `C/DailyOutlook.kt`, `Ephemeris` rise/set + `julianDayUt(Instant)`, `engine/` golden script and data, `A/ui/today/*`, `data/PanchangSettings` impl, its tests | `ui/Strings.kt`, `VedicInterpreter`, `Phrases*` |
| W2 | Richer readings + preview | `C/VedicInterpreter.kt`, `C/ChartInsights.kt` (`now`), `C/ScorePhrases*.kt`, `C/ReadingModel.kt` (additive), `A/ui/reports/*`, astrocore tests | Navigation, Premium*, Kundli* |
| W3 | Reveal + notifications | `A/ui/reveal/*`, `C/` reveal helpers if needed, `A/notif/DailyReminder.kt` (localize), `MainActivity` (permission removal is already done in foundation; deep links only) | Strings.kt, Settings |
| W4 | Premium/billing | `A/billing/*`, `data/PremiumStore.kt`, `A/ui/premium/*`, `A/notif/TrialReminder.kt`, billing tests | Reports/Kundli screens |
| W5 | Kundli PDF + Kundli l10n | `A/ui/kundli/**`, `A/ui/chart/*`, `A/ui/kundli/pdf/*` | Reports, Premium |
| W6 | Finish + l10n + docs | `ui/Strings.kt`, Profile, Settings, Consent, Auth, Match (+ `C/GunaMilan.kt` display data), BirthEntry strings, ReadingTopics, share cards, language/onboarding UI, `UserFacingErrors` (signatures stay stable), `LegalLinks`, `PRIVACY.md`, `site/*.html`, `store/listing.md`, review/feedback code | Reports, Premium, Kundli, Today, Reveal |

Shared-file edits outside ownership (e.g. one init line in `AstrApp.kt`) are allowed if minimal; the integrator resolves the conflicts.

## 8. Localization rules (all workstreams)
- 11 languages: en, hi, bn, te, mr, ta, gu, kn, ml, pa, or. Every new user-facing string ships in all 11. **No placeholders left in English.**
- Use natural, idiomatic phrasing with standard Jyotish terms per language, e.g.:
  - Tamil: செவ்வாய் தோஷம், ஏழரைச் சனி, தசை, ராகு காலம்.
  - Hindi: राहु काल, शुभ मुहूर्त.
  - Bengali: রাহুকাল.
  - Avoid finance-term calques ("compound" ≠ चक्रवृद्धि).
- Never attach a grammatical suffix directly to a `{placeholder}` (ta/ml/kn/te/bn); restructure the sentence instead.
- Indic text renders with `FontFamily.Default` (Spectral/Poppins are Latin-only).
- Dates and numbers are formatted with the app language's `Locale` (e.g. `Locale("ta","IN")`).
- Every new table gets a completeness test (K3).

## 9. Analytics events (F7)

| Event | Params |
|---|---|
| `onboarding_complete` | — |
| `today_view` | — |
| `reveal_view` / `reveal_share` | — |
| `reading_open` | `topic`, `preview` |
| `paywall_view` | `source` |
| `plan_select` | `plan` |
| `purchase_result` | `result`, `plan`, `trial` |
| `pdf_export` | `action` (share/save) |
| `share_card` | `kind` |
| `review_prompt` | — |
| `feedback_open` | — |

## 10. Policy and compliance deltas
- **PRIVACY.md v1.3:** location wording fix (D6), Panchang-city row (on-device), PDF/share section (generated on device; leaves only when the user shares), contact section, version and date.
- **Data safety:** no change for 1.1. No new data leaves the device; mailto is user-initiated.
- **Consent screen:** localized; no new data flows, so `CONSENT_VERSION` stays 1.
- **Subscriptions:**
  - Trial terms, price after the trial, the renewal period and how to cancel are shown before purchase.
  - Paywall copy is derived from pricing phases (Play subscription policy).
- **Listing:** plan and trial terms, Panchang, PDF. Localized listings remain a D4 follow-up.

## 11. Quality gates
1. `:astrocore:test`, `:app:testDebugUnitTest` green, plus new tests:
   - Panchang golden and fixtures
   - DailyOutlook bounds and Chandrashtama ordering
   - ScorePhrases parity
   - Reading determinism
   - OfferCatalog matrix
   - ReadingAccess
   - L10n completeness
2. `:app:assembleRelease` (R8 full mode) succeeds.
3. Independent multi-lens review (correctness, product/i18n, policy) with adversarial verification. All confirmed High/Medium findings fixed.
4. **Device pass:**
   - Fresh install on API 36 and API 24 (blur fallback).
   - Upgrade over 1.0 with an existing profile (reveal card path, no data loss).
   - Language switch through every screen in hi and ta.
   - Paywall with the debug catalog.
   - The PDF opens with correct Indic shaping.
   - TalkBack can't read blurred text.
   - No crashes in logcat.

## 12. Release plan
1. 1.0 (3) is approved → goes live quietly (no promotion).
2. Owner: D1 test with your own number, D2 Play plans, D6 policy deploy.
3. Upload 1.1.0 (5) to production as a **staged rollout of 20%**, then 100% after 48 h if crash-free. 1.0.1 (4) is superseded and never uploaded.
4. After rollout: Play listing screenshots for Today/Reveal; start promotion.

## 13. Risks

| Risk | Mitigation |
|---|---|
| Translation quality (model-generated) | Glossary + rules (§8); D4 native review before promoting non-English |
| Panchang accuracy disputes | Golden + Drik fixtures; Lahiri always; show "upto" times; tolerance tests |
| Scope size / merge conflicts | Foundation contracts; strict file ownership; ordered integration with build+test after each merge |
| Billing regressions | Pure OfferCatalog tests; monthly-only fallback path identical to 1.0; real purchase test by owner after approval |
| SwissEph thread safety | K7 synchronization; Panchang off main thread |
| SMS on Spark (D1) | Owner test; Blaze or demote sign-in |
