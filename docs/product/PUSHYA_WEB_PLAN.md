# Pushya Web — "Pushya in the browser"

Owner: Dev Studio Works · Plan date: 2026-11-06 (v2, revised after independent review) · Status: **proposal, nothing built**. Owner decisions in §3 come first.

Inputs:
- the 1.1 codebase (`astrocore`, the app's l10n tables, `site/`)
- a portability scan of `astrocore`
- whois checks on candidate domains
- an independent review of v1 of this plan, with every finding checked against the code
- the primary sources in §14

---

## 0. TL;DR

Build Pushya on the web as a **search-traffic funnel into the Android app**, in three steps. Each step is gated on evidence from the one before.

1. **W1, static pages (low risk, ~1 week).**
   - Today's Panchang for the top Indian cities, plus a festivals/vrat calendar.
   - Pre-rendered **on CI by the existing JVM engine**, so `astrocore` doesn't change and there's no new ephemeris and no parity work.
   - Plain HTML on Cloudflare Pages, English and Hindi first, with "Get the app" on every page.
   - Starts the SEO clock immediately.
2. **W2, interactive pages in the browser (~2–3 weeks, only if W1 shows search traction).**
   - Free Kundli, cosmic profile, Guna Milan, personal day score and reading previews.
   - Computed **in the browser** (birth details never leave the device), using `astrocore` ported to Kotlin Multiplatform with a browser ephemeris adapter.
3. **W3, web Premium (separate plan).** Accounts, payments and entitlements, only if the data justifies it.

**Owner decisions (§3):**
- **D-W0:** the Android app's AGPL obligation, which exists today regardless of the web.
- **D-W1:** the browser ephemeris (W2 only).
- **D-W2:** domains. Buy `devstudioworks.com`, and `getpushya.com` if budget allows.

Hosting is Cloudflare Pages (free, no card).

## 1. Why web, and why not a full clone

| Signal | Implication |
|---|---|
| Panchang, kundli and matching are high-intent searches in India, and the leaders (Drik Panchang, AstroSage) are web-first | The web reaches users the Play listing alone can't |
| Panchang pages are the same for everyone in a city on a day | They can be pre-computed server-side with **no personal data**, so W1 needs no in-browser engine |
| The app promises "your birth details never leave your phone" | Personal features (W2) must compute in the browser |
| Premium is sold through Play Billing | The web can't share Play entitlements without accounts and a backend (1.2 work). Inside the app we may not steer users to web payments (§10) |
| Solo developer, with 1.0 in review and 1.1 in internal testing | Start with the cheapest thing that produces evidence. Don't refactor the engine while 1.1 is rolling out |

## 2. Goals, non-goals, metrics

**Goals**
- G1: a fast, ad-free Pushya presence on the web that earns search traffic.
- G2: measurable web → Play installs.
- G3 (W2): web and app results agree **within the §11 tolerances**. With a different ephemeris, results can't be bit-identical.

**Non-goals (W1–W2):**
- accounts or sign-in
- payments
- server-side computation of anything personal
- push notifications
- the chat or astrologers tab
- ads

**Metrics**

These are hypotheses to recalibrate after 30 days.

| Metric | How | Day-90 target |
|---|---|---|
| Organic clicks/day | Google Search Console | 300 (W1), 1,000 (W2) |
| "Get the app" clicks | `/get-app` redirect counted by a Worker (Cloudflare Web Analytics has **no custom events**) | ≥ 5% of sessions |
| Installs from the web | Play Console acquisition, using the Play URL with `&referrer=utm_source%3Dweb%26utm_medium%3D<page>` | ≥ 15% of new installs |
| Engine agreement (W2) | CI parity harness (§11) | Passes §11 |

## 3. Decisions the owner must make (recommendations in bold)

### D-W0: The Android app's AGPL obligation (exists today, independent of the web)

The app ships Swiss Ephemeris under AGPL-3.0, and the obligation is unmet:
- The root `LICENSE` is AGPL-3.0.
- The app says "Open source — AGPL-3.0." with no link (`ProfileScreen.kt:256`).
- `THIRD_PARTY_LICENSES.md:25` still has `<add your public repo URL here>`.
- The GitHub repo is **private**.

Distributing the APK conveys the object code, so recipients must be offered the source. The options:
1. Publish the source.
2. Buy the Swiss Ephemeris Professional License: **CHF 700, unlimited projects, valid 6 years** per the September 2026 contract. It covers app and web.
3. Replace Swiss Ephemeris in the app (see option C below).

This was 1.1 decision D3 ("owner handles"). It is listed again because the web depends on the answer.

### D-W1: Browser ephemeris (W2 only; W1 doesn't need it)

Shipping JS/WASM to browsers **conveys** code (AGPL §6, as with the APK), so the same obligation follows Swiss Ephemeris into the browser.

| Option | Cost | Licence effect | Engineering |
|---|---|---|---|
| A. Swiss Ephemeris compiled to WASM **by us** under the Professional License | CHF 700 / 6 yrs (shared with D-W0) | No source disclosure | Don't use `@swisseph/browser`: the wrapper is itself AGPL. Compile the C library ourselves. The C release differs slightly from the app's Java port 2.01.00, so it's still tolerance-gated |
| B. AGPL everywhere, publish the source | Free | Source public | Easiest to engineer |
| C. Astronomy Engine (MIT) on the web | Free | Web needs no disclosure. **The app still carries Swiss Ephemeris** unless it moves too | We implement Lahiri, Raman and KP ayanamsas, the mean node, the ascendant, and the unrefracted centre-of-disc rise/set mode the app uses (`Ephemeris.kt`). Accuracy ±1′, so tolerance-gated |

**Recommendation: decide D-W0 first.**
- If you buy the licence, choose **A**.
- If you publish the source, choose **B**.
- If neither, run the §11 parity spike for **C** (2–3 days). Choose C only if it passes, and decide separately whether the app should follow.

### D-W2: Domains

| Domain | whois (2026-11-06) | Use |
|---|---|---|
| `devstudioworks.com` | Looks available | **Company:** legal pages for all apps, `support@`, and the app's `LegalLinks` (keep in-app links here, see §10) |
| `getpushya.com` | Looks available | **Product:** the web app and share links. W3 sales would live here, never linked from inside the app |
| `pushya.com`, `pushya.in` | Taken | — |
| `pushya.app` | Inconclusive | Check at a registrar |
| `pushya.devstudioworks.com` | Free with the company domain | Fallback if you buy only one |

**Recommendation:**
- Buy `devstudioworks.com` now. It's the minimum.
- Add `getpushya.com` when W1 ships.
- Each costs roughly ₹800–1,500 a year. Registration needs a one-time card or UPI payment. DNS, SSL and email forwarding are free.

### D-W3: Hosting

**Cloudflare Pages (free plan):**
- static bandwidth unlimited
- 500 builds/month
- 20,000 files per site
- 25 MiB per file
- no card needed

Alternatives:
- **Firebase Hosting Spark** caps transfer at **360 MB/day**. Keep it only for the existing legal URLs (as redirects).
- **Email:** Cloudflare Email Routing (free) forwards `support@` to Gmail.

### D-W4: Indexed languages

**Index English and Hindi first.** Publish the other 9 as `noindex` until the native review (1.1 decision D4) is done, then index them. Public, indexed pages with bad translations hurt trust and rankings.

### D-W5: Web Premium (W3)

**Decide after 90 days of data.** It needs:
- Google Sign-In on web and app
- Razorpay or Stripe, with KYC and GST advice from a CA
- an entitlement backend (Cloudflare Workers + D1, as already planned for 1.2)

## 4. Scope and acceptance criteria

### W1: Static pages (no in-browser engine)

**W1-F1 City Panchang pages** (`/{lang}/panchang/{city}`, rolling today and tomorrow)
- Top 50 Indian cities.
- Sunrise and sunset, moonrise and moonset, tithi, nakshatra, yoga and karana with end times, Rahu kaal, Yamaganda and Gulika, Abhijit and Brahma muhurta, and upcoming observances.
- **AC:**
  - Values come from the same `astrocore` build as the app (JVM), so they are identical by construction.
  - Sunrise is within ±1 min of a published almanac for 5 spot-checked cities.

**W1-F2 Festivals / vrat calendar** (`/{lang}/festivals/{year}`)
- From `astrocore`'s observance rules.

**W1-F3 Get the app**
- A `/get-app` Worker redirect, counted, to the Play URL with the referrer parameter.
- A smart banner on every page.

**W1-F4 Legal and footer**
- Privacy v1.4 gains a "Website" section: no cookies, no personal data, hosting provider, aggregate analytics.
- GeoNames CC BY 4.0 attribution.
- Astrology disclaimer.

**W1-F5 Generator**
- A small JVM module `webgen` depends on `astrocore` (unchanged) and writes HTML.
- A daily GitHub Action builds and deploys with `wrangler`, using a Cloudflare API token the owner creates.
- **AC:**
  - A deterministic build: the same date gives the same HTML.
  - A failed build leaves yesterday's site up. Pages are dated, so stale pages say which day they show.

### W2: Interactive pages (in-browser; gated on W1 traction and D-W1)

**W2-F1 Free Kundli and cosmic profile**
- Birth form (including "time unknown → noon"), chart styles, basics, planets, dasha, D9/D10, profile card.

**W2-F2 Guna Milan**
- 36-point table and Mangal Dosha.

**W2-F3 Day score and reading previews**
- The first section is rendered. The rest shows a teaser and "Read it in the app".
- The full templates do ship in the engine bundle (computing in the browser requires it), so "locked" means **not rendered**. Accept that a determined user could extract the text.

**W2-F4 Privacy guarantees**
- The **whole atlas file** is loaded and searched in the browser, never fetched by prefix, so typed place names never leave the device.
- Atlas = Indian places with population ≥ 5,000 (exact count measured in W2), plus a manual lat/lon entry for villages.
- Strict CSP (`connect-src 'self'`). Fonts self-hosted.
- "Remember me on this device" is **opt-in**, because phones are often shared. "Forget me" clears it.
- **AC:**
  - A Playwright test intercepts every request during the Kundli, Match and Today flows.
  - It fails on any URL or body containing the birth date, time, coordinates or any typed place text.

**W2-F5 Share**
- The card is rendered to PNG in the browser and shared through the Web Share API.
- Links never carry birth details or chart results.

**W2-F6 Languages**
- Same indexing rule as D-W4.

## 5. Deferred (and why)

| Item | Why later |
|---|---|
| Web Premium, accounts, payments (W3) | Needs a backend, KYC/GST and entitlement design. Demand is unproven |
| Kundli PDF on the web | Browser PDF libraries shape Indic text poorly. W2 can offer "Print / Save as PDF" (the browser does the shaping) |
| Reminders and push | The app owns them |
| PWA / offline | After W2 |
| Kotlin/Wasm | Needs WasmGC, which iOS 16/17 Safari lacks. Kotlin/JS is stable and reaches everyone |
| Splitting phrase packs into per-language JSON | It touches the app's engine. Only if W2's bundle size hurts (§6.4) |

## 6. Architecture

### 6.1 W1 generator (no engine changes)
- The `webgen` module runs `astrocore` on the JVM and writes HTML with a tiny templating layer.
- The UI strings come from §6.3.
- `astrocore` stays untouched, so W1 can start while 1.1 is rolling out.

### 6.2 W2 engine: `astrocore` → Kotlin Multiplatform

Start only after 1.1 is in production.

**Targets**
- `jvm()` for the app: unchanged behaviour.
- `js(IR) { browser(); binaries.library() }`.

**Move to commonMain:**
- 45 of 46 files.
- The local-time → UT birth conversion. It currently lives in `SwissEphemeris.kt`; move it to common so every adapter shares it.

**Replace JVM-only APIs:**

| Current | Replacement | Note |
|---|---|---|
| `java.time` types (7 `Instant` imports, `ZoneId`/`LocalDate` in Panchang's public API) | `kotlin.time.Instant` (stable since Kotlin 2.3; the repo is on 2.3.20) + `kotlinx-datetime` | — |
| 7 fully qualified `java.time.OffsetDateTime.parse` calls (`ChartInsights.kt`, `VedicInterpreter.kt`) | kotlinx-datetime parsing | — |
| `Instant.now()` default arguments | `Clock.System.now()` | — |
| `Math.round` | `roundToLong()` | Same half-up rounding. **Not** `round()`, which rounds half-even and would break parity |
| `Math.floorMod` | `.mod()` | — |

The 6 `Math.round`/`floorMod` call sites are in `DailyOutlook.kt`, `Dasha.kt`, `Panchang.kt` and `LuckyRules.kt`.

**App impact:** about 12 main and 3 test files, roughly 30–60 edited lines. The main ones are `TodayCopy`, `TodayScreen`, `TodayRepository`, `ReportDetailScreen`, the `KundliPdf*` files, `TransitProvider`, and their tests.

**JS time zones:** kotlinx-datetime on JS needs `@js-joda/timezone`. Use the **lifetime** build. The 10- and 60-year builds drop Asia/Kolkata's history (+5:21:10 before 1906, +6:30 in 1941–45), which would mis-cast old birth charts.

### 6.3 Strings
- The app's `Localized` tables live in the Android module (`Localized.kt` imports Compose).
- Export them to `strings/{lang}.json` from an **app JVM unit test task**. It's the cheapest option and keeps one source of truth.
- Move them to a shared module only if W2 needs more than an export.

### 6.4 W2 web app
- Vite + TypeScript + Preact. Plain DOM, indexable.
- A `@JsExport` facade in `jsMain` returns plain DTOs/JSON. Kotlin `List`, `Long` and `Instant` don't cross into TypeScript cleanly.
- Measured gzip sizes and budgets:

| Component | Measured gzip size |
|---|---|
| Phrase packs, 11 languages (compiled into the engine) | ~144 kB |
| js-joda core | 42.5 kB |
| js-joda tz | 26–35 kB |
| Astronomy Engine | 47 kB |
| Swiss Ephemeris WASM | ~206 kB |

  - **Engine budget:** ≤ 450 kB (C) or ≤ 600 kB (A). Lazy-load it after first paint. App shell ≤ 100 kB. Atlas ≤ 300 kB.
  - Revisit splitting the phrases (§5) only if real-device load time misses §11.
- If D-W1 is C, regenerate W1's static pages with the **same JS engine in Node**, so the static and interactive values can't disagree.

### 6.5 Counters
- A Worker on `/get-app` (and optionally `/k` for "kundli generated") increments counters with **no request body** and no identifiers.
- Workers free tier: 100k requests/day.

### 6.6 App changes this enables (app 1.2)
- `LegalLinks` → `devstudioworks.com`.
- Share text → product domain.
- Optional Android App Links (`assetlinks.json`).
- Play listing website field.
- Old `web.app` URLs kept as redirects.

## 7. Workstreams and sequencing

| Phase | Work | Gate to start | Size |
|---|---|---|---|
| **W0** | Buy domain(s). Cloudflare account, DNS, Email Routing, Pages project, API token (owner). D-W0 decided | — | Owner: ~1 hour |
| **W1** | `webgen` module, top-50-city Panchang and festivals (en and hi indexed, others `noindex`), `/get-app` Worker, privacy v1.4, Search Console | W0 domain | ~1 week |
| **W2-spike** | §11 parity harness for the chosen D-W1 option (C needs it to decide; A needs it to bound tolerances) | D-W1 | 2–3 days |
| **W2** | KMP refactor (own branch), JS adapter, W2-F1…F6, Playwright privacy test | 1.1 in production; W1 shows ≥ 4 weeks of rising Search Console impressions; spike passes | ~2–3 weeks |
| **W3** | Separate plan | D-W5 after 90 days | TBD |

## 8. Localization rules (web)

- The same keys as the app. No web-only English strings. CI fails on any missing key.
- Latin digits and AM/PM everywhere (the 1.1 decision).
- `lang` attribute per page. Self-hosted Noto fonts, subset per script.
- `hreflang` across language versions. Indexing per D-W4.

## 9. SEO plan and guardrails

- **Pages:**
  - `/` (today's Panchang, default city)
  - `/{lang}/panchang/{city}` (rolling today and tomorrow)
  - `/{lang}/festivals/{year}`
  - `/{lang}/kundli`, `/{lang}/match` (W2)
- **Scaled-content guardrail.** Google's spam policy (since March 2024) targets "many pages … generated for the primary purpose of manipulating search rankings and not helping users". So:
  - pages carry real computed data, not filler prose
  - start with **≤ 50 cities**
  - **no dated archive URLs** (no `/panchang/chennai/2026-11-06` pages piling up)
  - grow the city list only when Search Console shows indexing and clicks
- No generic "Aries horoscope today" articles. No AI-written content farms.
- Lighthouse mobile ≥ 90, canonical URLs, a sitemap per indexed language.

## 10. Policy and compliance

- **Play payments policy:**
  - Inside the app, no steering to web payments: no direct links and no "buy on the web" language. Links to administrative pages (privacy, help) are allowed, provided they never lead to a purchase.
  - Outside the app we may talk about other offers freely.
  - Users may **access** content bought elsewhere.
  - So keep in-app links on `devstudioworks.com` (admin pages only). If W3 sells on the product domain, the app never links there.
  - India also allows alternative billing alongside Play Billing (4 points lower fee). A W3 option.
- **AGPL:** D-W0 for the app. D-W1 before any W2 public deploy.
  - W1 publishes only the engine's **output** (dates and times in HTML). It doesn't convey the program. Confirm when D-W0 is settled.
- **DPDP / privacy:**
  - W1 processes no personal data.
  - In W2, personal data stays in the browser (§W2-F4).
  - The policy describes the website, cookieless analytics and the hosting provider (v1.4).
- **Attribution and disclaimer:** GeoNames CC BY 4.0. Astrology disclaimer on every reading page.

## 11. Quality gates

1. **W1:**
   - Deterministic generator test.
   - Sunrise spot-check vs an almanac (±1 min).
   - Lighthouse mobile ≥ 90.
   - Every page has `hreflang` and canonical tags. `noindex` on unreviewed languages.
2. **W2 parity harness:**
   - 10,000 seeded births, 1900–2030, **Indian cities only** (the product is India-only).
   - Lahiri, Raman and KP. App JVM engine vs web JS engine, gated **per body**:

| Check | Tolerance |
|---|---|
| \|Δλ\| per planet and ascendant, p99 | ≤ 30″ (C) / ≤ 1″ (A) |
| \|Δλ\| max | ≤ 60″ |
| Dasha start dates | ≤ 1 day |
| Tithi, nakshatra and sunrise end times | ≤ 60 s |
| Day-score segment boundaries | ≤ 60 s |

   - Category agreement (rashi, nakshatra, pada, lagna) is **reported**, and every disagreement must be a boundary case: the reference position lies within the measured Δ of the boundary.
   - Why gate on angles rather than categories: a 1′ Moon error alone gives about 0.125% nakshatra flips, so category agreement can't be gated tighter than the angular error allows.
3. W2 refactor keeps the app green: astrocore (178) + app (198) unit tests, a device smoke test of the 1.1 flows, and an independent review before merge.
4. W2 privacy test (§W2-F4). Strict CSP verified.
5. Bundle budgets (§6.4) and real-device load on a mid-range Android phone over 4G: interactive ≤ 3 s.
6. String completeness for 11 languages (shared with the app's tests).
7. Cross-browser: Chrome Android, Samsung Internet, Safari iOS 16+, Firefox, desktop Chrome.

## 12. Release plan

1. **W0:** the owner buys the domain and sets up Cloudflare. D-W0 is decided.
2. **W1:**
   - The preview URL (`*.pages.dev`) gets an owner review on a phone.
   - The custom domain goes live.
   - Submit to Search Console.
   - The Play listing website field moves to the new domain with the next app update.
3. After 4+ weeks of W1 data and 1.1 in production: W2-spike → W2.
4. 90 days after W2: decide D-W5.

## 13. Risks

| Risk | Mitigation |
|---|---|
| The app's existing AGPL obligation stays unresolved | D-W0, now, independent of the web |
| Licensing gap in W2 | Hard gate: no W2 public deploy before D-W1 |
| Web and app numbers drift | W1 uses the app's own engine. W2 has the per-body parity gate in CI. Static pages use the same engine as the interactive ones |
| The KMP refactor regresses the app | Only after 1.1 is in production. Own branch, full suites, device smoke test, independent review |
| SEO is slow, or pages get classed as scaled content | Small city set with real data, no archive spam. Grow on Search Console evidence |
| The web cannibalises installs | Previews only. Personal depth and Premium stay in the app |
| Bundle size hurts mobile | Lazy-load the engine. Measured budgets. Phrase splitting held in reserve |
| Shared phones leak birth details | Opt-in "remember me", plus "Forget me" |
| Translation quality on public pages | Index en/hi only until the native review |
| Solo-developer bandwidth | W1 is small and independent of the app. W2 waits for 1.1 to settle |

## 14. Sources (checked 2026-11-06)

- Swiss Ephemeris licensing (Professional License vs AGPL, CHF 700, unlimited projects, 6 years): https://www.astro.com/swisseph/secont_e.pdf
- Swiss Ephemeris browser builds (`@swisseph/browser` is AGPL-3.0): https://www.pkgstats.com/pkg:@swisseph/browser · https://jsr.io/@fusionstrings/swisseph-wasm
- Astronomy Engine (MIT, ±1 arcminute vs NOVAS, JS and Kotlin/JVM, no sidereal frame): https://github.com/cosinekitty/astronomy
- Google Play payments policy (consumption-only, steering, admin links, India alternative billing): https://support.google.com/googleplay/android-developer/answer/10281818
- Cloudflare Pages limits: https://developers.cloudflare.com/pages/platform/limits · Cloudflare Web Analytics (no custom events): https://developers.cloudflare.com/web-analytics/faq/
- Firebase pricing, Hosting on Spark (10 GB storage, 360 MB/day): https://firebase.google.com/pricing
- Google spam policies, scaled content abuse: https://developers.google.com/search/docs/essentials/spam-policies
- kotlinx-datetime on JS (requires `@js-joda/timezone`): https://github.com/Kotlin/kotlinx-datetime
- Kotlin/Wasm browser support (WasmGC): https://kotlinlang.org/docs/wasm-configuration.html
