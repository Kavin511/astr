# AstroVeda

India-first Vedic astrology app. On-device kundli, matchmaking, dasha, transits
and divisional charts, plus AI astrologer chat and predictions.

- **On-device engine** (`astrocore/`) — Lahiri sidereal calculations (kundli /
  rashi, whole-sign houses, nakshatras, Vimshottari dasha, Ashtakoot Guna Milan,
  Mangal Dosha, transits & Sade Sati, D9/D10 divisional charts). Validated
  against a Python reference (`engine/`) via golden vectors.
- **AI astrologer chat & predictions** — Google Gemini via Firebase AI Logic,
  grounded in the user's cast chart. Honest AI framing (companions, not humans).
- **Offline place atlas** — bundled GeoNames India dataset (~547k places) with
  FTS4 fuzzy search (old names like Bombay→Mumbai, any-word matching).
- **Ayanamsa / chart-style options** — Lahiri / Raman / KP; North / South / East
  Indian rendering.
- **Accounts & wallet** — Firebase phone-OTP sign-in; per-minute consultation
  metering with a wallet + paywall (client-side for v1; move server-side for
  production money handling).

## Modules

| Path | What |
|------|------|
| `app/` | Android app (Kotlin, Jetpack Compose, Material 3) |
| `astrocore/` | Pure-Kotlin astrology engine (no Android deps; unit + golden tests) |
| `engine/` | Python reference engine + golden-vector exporters |
| `backend/` | Optional FastAPI + Claude "scale" path (not required for v1) |

## Build

```bash
./gradlew :app:assembleDebug        # build the app
./gradlew :astrocore:test           # run engine unit + golden tests
```

Firebase features (AI chat, predictions, auth) require an
`app/google-services.json` for a Firebase project with **AI Logic (Gemini
Developer API)**, **Authentication (Phone)**, and **App Check** enabled. The file
is gitignored (it contains an API key); the app still builds and runs without it
(AI/auth degrade gracefully). See `FIREBASE_SETUP.md`.

## License

**AGPL-3.0** — see [`LICENSE`](LICENSE). AstroVeda bundles the AGPL-licensed
Swiss Ephemeris, so the whole app is AGPL-3.0. Third-party components and the
network-use (§13) source-availability note are listed in
[`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md). Place data © GeoNames
(CC BY 4.0).
