# Release Readiness Audit — AstroVeda 1.0 (versionCode 1) — 2026-08-02

## Verdict: **NO-GO (today)** — short, mostly-external path to GO

The app is **functionally production-ready**: 8 of 9 features are wired end-to-end with real
implementations (real Swiss Ephemeris, deterministic predictions, Guna Milan, Gemini chat,
Firebase phone auth, Play Billing with acknowledgement, account deletion, reminders, shareable
cards). Security hygiene is largely good (no hardcoded secrets, correct `.gitignore`, hardened
FileProvider, minimal exported surface, R8 shrinking works).

It cannot ship **today** for four reasons: (1) `assembleRelease` currently **fails on a fatal lint
gate** so no signed bundle can be produced — a ~5-minute code fix; (2) Play **account-deletion web
URL** and (3) **hosted privacy policy + legal entity** are missing; (4) the **"AstroVeda" vs
"AstroVed" trademark** risk must be cleared. Items 2–4 are external ops, not code.

**Shortest path to a FREE v1:** fix the lint gate + backup exposure (code, I can do now), host a
privacy policy + account-deletion page, fill the legal entity, clear the trademark, then run Play's
closed-testing requirement. The **paid** path additionally needs server-side purchase verification.

---

## Blockers (must fix before release)

| # | Area | Finding | Evidence | Fix |
|---|------|---------|----------|-----|
| B1 | Build | `./gradlew :app:assembleRelease` **FAILS** on fatal lint `InvalidFragmentVersionForActivityResult`. R8 minify/shrink itself passes — only the lint gate blocks the bundle. No `.aab` can be produced. | `MainActivity.kt:34` (`registerForActivityResult`); `assembleRelease` → BUILD FAILED; `minifyReleaseWithR8` → SUCCESSFUL | Disable this lint (app is ComponentActivity/Compose, no Fragments) or add a lint baseline. **Code — I can fix now.** |
| B2 | Play policy | **Account-deletion web URL** missing. Play requires a public URL (in Data Safety) *in addition* to the in-app flow, which is fully implemented. | in-app path `AuthManager.kt:207-261`, `ProfileScreen.kt:117-124`; no URL anywhere in repo | Host a deletion-request page; enter URL in Play Console. **External.** |
| B3 | Play policy | **Hosted privacy-policy URL** missing. `PRIVACY.md` is a solid draft but isn't hosted; consent screen link is a TODO. | `PRIVACY.md` exists; `ConsentScreen.kt:109,118-123` TODO | Host `PRIVACY.md`; add the URL to the listing + consent screen. **External (+ small code to link it).** |
| B4 | Play policy | Privacy-policy **legal entity + grievance email are placeholders**. | `PRIVACY.md:10,153,178` (`[YOUR LEGAL ENTITY NAME]`, `[CONTACT EMAIL…]`) | Fill real data fiduciary + grievance-officer email. **External.** |
| B5 | Legal | **Trademark**: "AstroVeda" is confusingly close to the established **AstroVed / astroved.com** — takedown/IP-dispute risk. | app label `strings.xml:2`; `applicationId=com.astroveda.app` | Trademark search + counsel; consider neutral branding. **External.** |

---

## High-risk (ship-risk / likely rejection or data exposure)

| # | Area | Finding | Evidence | Fix |
|---|------|---------|----------|-----|
| H1 | Security | `allowBackup="true"` with **no scoped backup rules** → Android auto-backs-up **birth details + wallet** to Google cloud. The `backup_rules.xml`/`data_extraction_rules.xml` files are untouched IDE templates, not referenced by the manifest. | `AndroidManifest.xml:10`; data in `ProfileStore.kt:45-58`, `Wallet.kt` | Set `allowBackup="false"` or wire real exclude rules. **Code — I can fix now.** |
| H2 | Monetization | **Wallet is client-side only** — no server-side purchase verification. Play Billing purchase→acknowledge→consume is real, but the balance is credited/metered on-device and can be tampered. `WalletApi` (server verify/debit) exists but is **never instantiated**. | credit `WalletScreen.kt:108`; ack/consume `PlayBillingProvider.kt:333-360`; `WalletApi.kt` unused | **Blocker only for a PAID launch.** Move credit/debit server-side before selling. Fine to defer for a free v1. |

---

## Feature completeness

| Feature | Status | Evidence | Gap |
|---|---|---|---|
| Kundli / chart casting | ✅ Pass | Real Moshier Swiss Ephemeris `SwissEphemeris.kt:26-78`; `KundliEngine.kt:14-42`; cast `KundliScreen.kt:74-84` | None (on-device) |
| Predictions (VedicInterpreter) | ✅ Pass | `VedicInterpreter.kt:35-521`; rendered `ReportDetailScreen.kt:114-134` | None |
| Guna Milan matchmaking | ✅ Pass | `GunaMilan.kt:118-205`; `MatchScreen.kt:53-66` | None |
| Chat (Gemini) | ✅ Pass | `GeminiChatClient.kt:31-59`; mock is debug-only (`:35,53`), release graceful | None (shipping path) |
| Wallet + metering + Paywall | 🚧 Partial | Billing real `PlayBillingProvider.kt:56-360`; metering `ChatBillingController.onTick():112-142` | Client-side only; no server verification (H2) |
| Account deletion | ✅ Pass | `AuthManager.deleteAccount():207-261` (Firebase delete + local purge) | None in-app (needs web URL B2) |
| Phone OTP auth | ✅ Pass | `AuthManager.kt:144,292-294`; `AstrApp.kt:29` | None |
| Daily reminder + streak | ✅ Pass | `DailyReminder.kt`; `StreakStore`; `ReportDetailScreen.kt:113` | None |
| Shareable cards | ✅ Pass | `ShareCard.kt:203-217` (bitmap→PNG→FileProvider→ACTION_SEND) | None |

Debug-only stubs (`StubPaymentProvider` `Payments.kt:59`, `MockAstroContent` `GeminiChatClient.kt:35`)
are correctly gated by `BuildConfig.DEBUG`/`FLAG_DEBUGGABLE` — not in release. `ChatClient.kt`
(OkHttp/`localhost:8000`) is unused dead code.

---

## Play policy compliance

| Item | Status | Severity | Notes |
|---|---|---|---|
| applicationId real | ✅ | — | `com.astroveda.app` (not com.example) |
| Trademark | ⚠️ | BLOCKER | B5 — vs AstroVed |
| Permissions (INTERNET, POST_NOTIFICATIONS) | ✅ | — | Both used/justified; runtime request + graceful denial `MainActivity.kt:88-94` |
| Sensitive permissions | ✅ | — | None. No AD_ID / QUERY_ALL_PACKAGES / location / SMS |
| Target API (36) | ✅ | LOW | High; confirm current Play floor in Console before submit |
| Account deletion (in-app) | ✅ | — | Implemented |
| Account deletion (web URL) | ❌ | BLOCKER | B2 |
| Privacy policy (hosted URL) | ❌ | BLOCKER | B3 / B4 |
| Data safety form | ⚠️ | MED | Must declare: name, phone, birth details, chat text, purchase history; shared with Google/Gemini. No Analytics/Crashlytics/AdMob |
| Billing uses Play Billing + ack/restore/pending | ✅ | — | `PlayBillingProvider.kt:283-360` |
| Product IDs in Console | ⚠️ | MED | `recharge_100/250/500/1000` must be created live |
| Foreground services | ✅ | — | None app-declared; reminder is WorkManager periodic |
| Content rating (not gambling) | ✅ | — | Prepaid AI-chat minutes, no wagering |
| Closed-testing requirement | ⚠️ | — | New personal accounts must run closed testing (confirm current tester count/days) — gates launch timing |

---

## DB / persistence migration

- **No Room** → no schema migrations. Uses DataStore (`astr_profile`) + SharedPreferences (wallet,
  consent, settings, streak, reminder).
- **`K_CITY` addition is backward-compatible ✅** — missing key reads as `null`; `UserProfile.restore(...,
  cityLabel: String? = null)` (`UserProfile.kt:41`) defaults gracefully; required keys use `?: return`
  guards (`ProfileStore.kt:88-99`). No crash on old data.
- **Bundled cities SQLite** — decompressed once, opened `OPEN_READONLY`, filename-versioned
  (`City.kt:53-71`). No user data, no migration risk.
- Account deletion wipes DataStore + wallet prefs.

---

## Build & security

| Item | Status | Notes |
|---|---|---|
| R8 minify + shrink | ✅ | `isMinifyEnabled`/`isShrinkResources` true (`build.gradle.kts:49-50`); `minifyReleaseWithR8` passes |
| assembleRelease | ❌ | B1 — fails on lint gate |
| Signing | ✅ | Release keystore from gitignored `keystore.properties`; debug fallback when absent (`build.gradle.kts:36-53`) |
| Secrets in APK | ✅ | None. All `token`/`password` hits are Billing `purchaseToken` / `NumberPassword` / comments |
| `.gitignore` | ✅ | Ignores `local.properties`, `*.keystore`, `google-services.json`, `*.jks`, `keystore.properties`; none tracked |
| FileProvider | ✅ | `exported=false`, grantUriPermissions, scoped `cache-path` (`AndroidManifest.xml:29-37`) |
| Exported components | ✅ | Only MainActivity (launcher). No exported services/receivers/providers; no deep links |
| Cleartext traffic | ⚠️ MED | `usesCleartextTraffic="true"` (`AndroidManifest.xml:15`); only consumer is unused `localhost:8000` backend. Remove or scope. |
| TLS | ✅ | No trust-all managers/verifiers |
| ProGuard keeps | ⚠️ LOW | Over-broad package keeps (`proguard-rules.pro:19,23,25,29`) — redundant/size, not a hole |
| Logging | ⚠️ LOW | 27 sites; UIDs logged unguarded in release (`AuthManager.kt:83,295`); no PII/tokens/birth data |
| App Check | ✅ | Debug provider reflective + debugImpl-only; no hardcoded token |

---

## Prioritized fix list

**Code (I can do now):**
1. **B1** — unblock `assembleRelease` (disable `InvalidFragmentVersionForActivityResult` lint / baseline).
2. **H1** — `allowBackup="false"` (or scoped rules) to keep birth details + wallet out of cloud backup.
3. **M (cleanup)** — remove `usesCleartextTraffic="true"`; guard UID logs behind `BuildConfig.DEBUG`; trim over-broad ProGuard keeps.

**External (you):**
4. **B2/B3/B4** — host privacy policy + account-deletion page; fill legal entity + grievance email.
5. **B5** — trademark clearance.
6. **Play Console** — create in-app products; complete Data Safety + content rating; run closed testing.

**Only if launching PAID:**
7. **H2** — deploy server-side purchase verification (backend + `WalletApi`) before selling chat minutes.
