# Phase 2 — Compatibility App (Western, Subscription) — Technical Spec

_Last updated: 2026-08-11. Grounded in the current AstroVeda codebase._

> **What this is:** the concrete engineering spec for the "Co-Star, but for
> the two of you" bet in PLAN.md. Compatibility-first, two-user pairing via
> invite link, daily shareable paired reading, subscription paywall.
> Markets: EU/UK-first English, then JP, passive US.
>
> **What this is NOT:** a marketing plan (see PLAN.md § "Validate BEFORE
> building"), a Vedic feature list, or a blank-slate rewrite. This spec
> deliberately reuses the existing engine/UI plumbing and calls out only
> what genuinely changes.

---

## 0. Working name & scope guardrails

- **Working codename in this doc:** `astr-pair` (not a brand — brand TBD).
  New app package: `com.astr.pair` (do NOT reuse `com.astroveda.app`
  applicationId — different Play listing, different signing).
- **What's Vedic and stays with AstroVeda:** Guna Milan, nakshatras, dashas,
  yogas, mangal dosha, Devanagari language packs, Indian chart styles
  (North/South/East). Zero of these ship in `astr-pair`.
- **What's shared / reused:** the astronomy seam (`Ephemeris`), Julian-day +
  tz handling, the deterministic interpreter *pattern*, birth-input UI,
  auth, billing scaffolding, the screenshot→PNG→FileProvider share pipeline.
- **New product surface:** two-user pairing model, invite links,
  paired-daily-reading data model, Western tropical engine + synastry, a
  Western deterministic interpreter, a Play subscription tier.

---

## 1. Reuse map (concrete files)

Legend: **REUSE** = as-is, `astr-pair` calls it unchanged. **ADAPT** =
port with a small config swap or generalisation. **N/A** = Vedic-only, do
not carry over.

### `astrocore/` module

| File | Verdict | Notes |
|---|---|---|
| `Ephemeris.kt` | **ADAPT** | Interface talks in "sidereal longitude". Rename to `longitude(...)` and add a `Zodiac` enum on `ChartConfig`. Same seam otherwise. |
| `SwissEphemeris.kt` | **ADAPT** | Drop `SEFLG_SIDEREAL` when tropical; add Placidus house code; return the whole `ascmc[]` and all 12 cusps (see §2). |
| `ChartConfig.kt` | **ADAPT** | Add `Zodiac { SIDEREAL, TROPICAL }`; wire `HouseSystem.PLACIDUS`, `EQUAL`, `WHOLE_SIGN`; keep the existing Vedic defaults so Vedic golden tests don't move. |
| `Model.kt` (`BirthInput`, `Placement`, `Chart`) | **REUSE** | `signIndex/degreesInSign/retrograde/house` are equally valid in tropical zodiac. Drop the *display* of `nakshatra/pada/nakshatraLord` in the Western UI (fields remain, just unused). |
| `Derivation.kt` | **REUSE** | `norm360`, `signIndex`, whole-sign `placement` all zodiac-agnostic. When Placidus is picked, replace the whole-sign house computation with a cusp-based one (see §2.4). |
| `AstroConstants.kt` | **PARTIAL REUSE** | `SIGNS_EN` (Aries..Pisces) stays. `SIGNS` (Sanskrit) and `NAKSHATRAS*` unused in Western but harmless. |
| `KundliEngine.kt` | **ADAPT** | Rename → `NatalEngine`; keep the orchestration; the "Ketu = Rahu + 180 + retrograde" branch stays valid (nodes work identically in tropical). |
| `Aspects.kt` | **N/A → REPLACE** | This computes *graha drishti* (7th house etc.), not Western aspects. Write a new `SynastryAspects` (see §3). |
| `GunaMilan.kt` | **N/A** | Vedic-specific koota tables, mangal, nakshatra lookups. Do not port. |
| `VedicInterpreter.kt` | **N/A → RE-USE PATTERN** | The *code* is Vedic-only. The *pattern* — `Phrases` bundles + topic-dispatch + `houseClause/planetClause/timingFor` — is exactly what the Western interpreter should look like. Copy the shape, replace the astrological rules. |
| `Phrases*.kt` + `Phrases.kt` | **REUSE PATTERN** | The `.fmt("key" to value)` template DSL is language-neutral. Ship `WesternPhrasesEn.kt` (v1) + `WesternPhrasesJa.kt` (v2). Drop `Phrases{Hi,Ta,Te,Bn,Kn,Mr,Or,Pa,Gu}.kt`. |
| `Varga.kt`, `Yogas.kt`, `Dasha.kt`, `Transits.kt`, `ChartInsights.kt` | **N/A / partial** | Varga/Yogas/Dasha are Vedic-only. `Transits.kt` (current transit sign of each planet) is reusable for the daily reading engine. `ChartInsights.houseSign/houseLord/planetsInHouse` are zodiac-neutral; keep. |

### `app/` module (Compose UI + data)

| File | Verdict | Notes |
|---|---|---|
| `data/AuthManager.kt` | **ADAPT** | Reuse account-deletion flow verbatim. Phone-OTP works for EU/US too but is expensive; switch primary sign-in to **Google + Apple** (Google via Credential Manager, Apple via Firebase OAuth). Keep email-magic-link as a fallback. |
| `data/ProfileStore.kt`, `data/UserProfile.kt` | **REUSE** | DataStore-backed observable holder; the Western chart still fits the `Chart` shape. |
| `data/ConsentStore.kt`, `LegalLinks.kt` | **ADAPT** | Rewrite policy content for GDPR + Apple/Google privacy labels (birth details are still "sensitive personal data" under GDPR Art. 9). The Compose gate itself is reusable. |
| `data/AstroSettings.kt` | **ADAPT** | Drop ayanamsa/chart-style/language-picker-of-9. Add tropical/sidereal toggle (default TROPICAL for astr-pair), house-system pick (default PLACIDUS). |
| `data/Wallet.kt`, `data/WalletApi.kt`, `billing/ChatBillingController.kt` | **DO NOT USE** | These are the coin-wallet model PLAN.md § Phase 1 explicitly replaces. Skip them; go straight to subscriptions. |
| `billing/PlayBillingProvider.kt` | **REUSE PATTERN** | Connection/purchase/acknowledge scaffolding stays. Swap `ProductType.INAPP` → `SUBS`, drop `consumePurchase`, add `queryPurchasesAsync` on app start to restore entitlement (see §6). |
| `ui/birth/BirthEntry.kt` + `rememberBirthEntryState` | **REUSE** | Date + time + city geocoding + tz picker — exactly the input the Western engine needs. |
| `data/City.kt` (geocoding) | **REUSE** | Same. |
| `ui/share/ShareCard.kt` | **ADAPT** | The bitmap→PNG→FileProvider plumbing is the crown jewel here. Redesign the visual card (see §5); keep the `graphicsLayer.record{...} → toImageBitmap().asAndroidBitmap() → FileProvider` mechanic 1:1. |
| `ui/consent/ConsentScreen.kt`, `Navigation.kt`, `ui/PredictiveBack.kt`, `ui/BackButton.kt`, `theme/` | **REUSE** | UI shell / theming stays; tabs will change (see §7). |
| `ui/match/MatchScreen.kt` | **REPLACE** | Currently one user enters BOTH people's birth details in-line — the exact *anti-pattern* for the viral loop. This whole screen is thrown out and replaced by an invite/pair flow. |
| `ui/chat/*`, `data/ChatClient.kt`, `data/GeminiChatClient.kt`, `data/Persona.kt` | **DEFER** | The astr-pair MVP is deterministic (no AI). Chat is a v1.1 monetisation add-on and reuses this plumbing as-is; not on the Phase-2-MVP critical path. |
| `ui/kundli/*`, `ui/chart/*` (North/South/East chart drawing) | **N/A** | Indian chart styles. Do not ship in astr-pair. |
| `notif/DailyReminder.kt` | **REUSE** | WorkManager job that fires a local notification once a day — perfect for the "your paired reading is ready" hook. Change the deep-link target from a `ReadingTopic` to a pair id. |
| `data/TransitProvider.kt` | **REUSE** | Precomputes current transit positions on-device — feeds the daily-reading generator identically. |
| `MainActivity.kt`, `AstrApp.kt` | **ADAPT** | Same shape, different applicationId + Firebase project. Move to Navigation3 destinations (`Onboarding / Invite / Pair / Result`). |

**Estimated reuse (LOC):** astrocore is ~5,500 loc total; ~40% ports directly
(`Model`, `Derivation`, `Ephemeris` shape, `AstroConstants` English half,
`ChartInsights`, `Transits`); the *engine seam* is where the leverage is —
the hard work of "on-device ephemeris that survives Play policy and works
offline" is already paid for. App module is ~9,000 loc; ~55% reuses
(auth, birth entry, share pipeline, consent, theming, DataStore plumbing,
navigation shell, WorkManager notifier, billing scaffolding). New surface
area is ~35–40% of the total codebase, concentrated in: Western engine
config, synastry, pairing/invite data layer, Western interpreter phrases,
subscription paywall.

Headline number to tell the founder: **~60% of the platform reuses; the
new 40% is precisely the differentiating product** (Western zodiac +
paired-account model + shareable synastry card + subscription).

---

## 2. New: Western tropical engine

Today `SwissEphemeris.kt` is hard-configured for **sidereal Lahiri +
whole-sign + mean node**. That's precisely three flags plus a house code.
The engine seam already exists — this is a config swap, not a rewrite.

### 2.1 Config surface

Extend `ChartConfig`:

```kotlin
enum class Zodiac(val label: String) {
    SIDEREAL("Sidereal (Vedic)"),
    TROPICAL("Tropical (Western)"),
}

enum class HouseSystem(val code: Char, val label: String) {
    WHOLE_SIGN('W', "Whole sign"),
    PLACIDUS('P', "Placidus"),
    EQUAL('E', "Equal"),
    KOCH('K', "Koch"),
    PORPHYRY('O', "Porphyry"),
}

data class ChartConfig(
    val zodiac: Zodiac = Zodiac.SIDEREAL,
    val ayanamsa: Ayanamsa = Ayanamsa.LAHIRI,   // ignored when zodiac == TROPICAL
    val houseSystem: HouseSystem = HouseSystem.WHOLE_SIGN,
    val nodes: NodeType = NodeType.MEAN,         // MEAN | TRUE
)
```

`astr-pair` app default: `ChartConfig(zodiac = TROPICAL, houseSystem = PLACIDUS, nodes = TRUE)`.
AstroVeda default stays exactly as today so its golden tests do not move.

### 2.2 SwissEphemeris changes

Only three call sites change:

1. **Flags:** the current `SEFLG_SIDEREAL or SEFLG_SPEED or SEFLG_MOSEPH`
   becomes `SEFLG_SPEED or SEFLG_MOSEPH` when `zodiac == TROPICAL`. Swiss
   Ephemeris returns tropical longitudes by default; sidereal is the flag
   opt-in.
2. **Ayanamsa call:** skip `swe_set_sid_mode(...)` and let
   `swe.swe_get_ayanamsa_ut(jdUt)` return 0 (or expose `Chart.ayanamsa`
   as `null` in Western — cleaner).
3. **Houses:** pass `houseCode = config.houseSystem.code`. For Placidus,
   `swe_houses` returns 12 real cusps in `cusps[1..12]` (index 0 unused).
   Today we ignore all of `cusps[]` because whole-sign only needs the ASC.
   New code must **keep the full cusp array** so `Derivation` can place
   planets by cusp.

### 2.3 Ephemeris interface generalisation

```kotlin
interface Ephemeris {
    fun julianDayUt(birth: BirthInput): Double
    fun ayanamsa(jdUt: Double): Double?           // null in tropical
    fun houses(jdUt: Double, lat: Double, lon: Double): Houses
    fun body(jdUt: Double, body: Body): BodyPosition
}

data class Houses(
    val ascendant: Double,        // ecliptic longitude of ASC (deg 0..360)
    val midheaven: Double,        // MC — new, Western reading uses this
    val cusps: DoubleArray,       // size 13, index 1..12 are the house cusps
)
```

`BodyPosition` stays untouched — longitude+speed is zodiac-neutral.

### 2.4 House assignment for planets

For **whole-sign** (current): planet.house = `((planet.signIndex - ascSignIndex) mod 12) + 1`.
For **cusp-based** (Placidus/Koch/Porphyry/Equal): planet.house = the
1..12 index `i` such that `cusps[i] <= longitude < cusps[i+1]` (with
wrap-around at 360°). Care needed for the wrap; a helper:

```kotlin
fun houseFromCusps(longitude: Double, cusps: DoubleArray): Int {
    for (i in 1..12) {
        val start = cusps[i]
        val end = if (i == 12) cusps[1] else cusps[i + 1]
        val inside = if (start <= end) longitude in start..end
                     else longitude >= start || longitude < end   // wrap
        if (inside) return i
    }
    error("no house match: $longitude in ${cusps.toList()}")
}
```

Add this to `Derivation.kt` behind a new `Derivation.placement(...,
houses: Houses?)` overload; when `houses == null` fall through to the
existing whole-sign math. This preserves the AstroVeda golden tests
without change.

### 2.5 Validation — MUST NOT SKIP

`SCOPE.md` mandates the reference-first Python oracle: `engine/kundli/*`
already does this for Vedic. Add a **new** Python oracle:

- `engine/western/engine.py` — thin wrapper over `pyswisseph` in tropical
  mode, Placidus, true node. ~80 loc.
- `engine/golden/western_20_charts.json` — 20 known celebrity charts
  (public data: DOB/time/place) cross-checked against **astro.com** and
  **astro-seek** (both use Swiss Ephemeris). Each entry captures the
  reference: `ascendant`, `midheaven`, all 12 cusps, all 10 body
  longitudes + retrograde. Assert on the *degree* not the sign; the sign
  falls out.
- `astrocore/src/test/kotlin/com/astroveda/core/WesternEphemerisGoldenTest.kt`
  — mirrors `EphemerisGoldenTest`. Tolerance: **1 arcminute** (0.0167°)
  on longitudes/cusps, matching the current Vedic tolerance.

**This is the make-or-break test.** If it does not pass, everything else
in astr-pair is talking to a lying oracle. Do not build synastry, do not
build the interpreter, until this test is green on 20 charts.

### 2.6 Known Placidus edge cases (call out early)

- **Polar / high-latitude births** (> 66.5°): Placidus is undefined at
  the poles and produces wild cusps near the arctic/antarctic circles.
  Swiss Ephemeris returns `Porphyry` cusps as a fallback in those cases;
  document this in the UI ("Placidus unavailable at your latitude —
  switched to whole-sign"). Norway/Sweden/Finland users *will* hit this.
- **Southern hemisphere:** works fine, just needs the negative-latitude
  test in golden data.
- **Birth-time uncertainty:** ASC moves ~1° every ~4 minutes. UI must
  say "please enter time to the minute; unknown → we default to 12:00 and
  disable house-based readings." (See §7 UX.)

---

## 3. New: Western synastry

Guna Milan does not transfer. Western compatibility rests on **inter-chart
aspects** and **house overlays**, plus an optional composite chart.

### 3.1 Aspects to compute

The five Ptolemaic majors, with standard orbs (tunable):

| Aspect | Angle | Orb (default) | Nature |
|---|---|---|---|
| Conjunction | 0° | 8° | contextual (planet-dependent) |
| Opposition | 180° | 8° | tension |
| Trine | 120° | 6° | flow |
| Square | 90° | 6° | tension |
| Sextile | 60° | 4° | opportunity |

Tighter orbs for outer planets (Uranus/Neptune/Pluto): halve them.
Sun/Moon get the widest orb. This is standard; the tables live in
`WesternSynastry.kt`.

### 3.2 Planet set

Sun, Moon, Mercury, Venus, Mars, Jupiter, Saturn, Uranus, Neptune, Pluto,
Chiron, Ascendant, Midheaven, North Node. Body enum extension:

```kotlin
enum class Body { SUN, MOON, MERCURY, VENUS, MARS, JUPITER, SATURN,
                  URANUS, NEPTUNE, PLUTO, CHIRON,
                  RAHU_MEAN, RAHU_TRUE }   // last two reused Vedic
```

Uranus/Neptune/Pluto/Chiron are already in Swiss Ephemeris
(`SE_URANUS`, `SE_NEPTUNE`, `SE_PLUTO`, `SE_CHIRON` — Chiron may need a
supplementary data file for range; verify at licence-review time).

### 3.3 Synastry API

```kotlin
// astrocore/src/main/kotlin/com/astroveda/core/WesternSynastry.kt

data class InterAspect(
    val planetA: Body,
    val planetB: Body,
    val kind: AspectKind,   // CONJUNCTION | OPPOSITION | TRINE | SQUARE | SEXTILE
    val exactness: Double,  // 0.0 = exact, 1.0 = at max orb
    val orbDeg: Double,
    val applying: Boolean,  // is the faster planet catching up?
)

data class HouseOverlay(
    val fromPerson: Person,   // A or B
    val planet: Body,
    val overlayHouse: Int,    // 1..12 in the OTHER person's chart
)

data class Synastry(
    val aspects: List<InterAspect>,
    val overlaysAtoB: List<HouseOverlay>,
    val overlaysBtoA: List<HouseOverlay>,
    val summary: SynastryScore,
)

data class SynastryScore(
    val overall: Int,          // 0..100
    val romance: Int,          // Venus/Mars/5th/7th weighted
    val communication: Int,    // Mercury/3rd weighted
    val friction: Int,         // 0..100 how much square/opposition
    val bond: Int,             // 0..100 conjunction + trine weight
)

object WesternSynastry {
    fun compute(a: Chart, b: Chart, orbs: OrbTable = OrbTable.default): Synastry
}
```

### 3.4 Scoring

Rule-based, deterministic, published as a docstring so it's auditable and
un-mockable. Suggested weights (starting point; tune with golden charts):

```
overall = clamp(50
    + 4  × (Sun-Moon conj/trine)
    + 3  × (Venus-Mars conj/trine)
    + 3  × (Moon-Moon trine/sextile)
    + 2  × (Mercury-Mercury trine/sextile)
    - 4  × (Sun-Moon square/opposition)
    - 2  × (Venus-Mars square/opposition)
    - 3  × (Saturn-Sun/Moon/Venus hard aspect)
    + 1  × (each benefic-benefic soft aspect)
    - 1  × (each malefic-personal hard aspect)
    , 0, 100)
```

Every rule is a `WeightedRule` object in a list, so the docstring can
enumerate the rule set and unit tests can assert "given chart pair X,
overall = 74". No hidden magic.

### 3.5 Composite chart (later, not MVP)

Midpoint composite: for each body, `composite.body[i] = midpoint(a.body[i],
b.body[i])`. It's ~30 loc. Skip in MVP — the synastry aspects already
carry the interpretive weight. Add in v1.1 if analytics show users engage
with a "your relationship chart" surface.

### 3.6 Contrast with Guna Milan (docstring worth writing)

- Guna Milan operates on **Moon nakshatra + sign + Mars house**; 8 rule
  tables producing a 36-point score. Doesn't consider Sun, Venus,
  Mercury, or ANY inter-planet aspect.
- Synastry operates on **all planets of both charts**, computing pairwise
  angular separations. No nakshatra concept.
- The two systems are **not comparable** and should never be blended.
  A user's Guna Milan score and their synastry score answer different
  questions ("marriage compatibility under Vedic tradition" vs
  "psychological + emotional resonance under Western tradition").

### 3.7 Western interpreter (paired reading)

Follow the `VedicInterpreter` shape verbatim:

```kotlin
object WesternInterpreter {
    data class PairedReading(val title: String, val paragraphs: List<String>)

    fun daily(
        pair: PairContext,        // both charts + today's transits
        lang: String = "en",
    ): PairedReading

    fun compatibility(
        a: Chart, b: Chart,
        synastry: Synastry,
        lang: String = "en",
    ): PairedReading
}
```

Templates live in `WesternPhrasesEn.kt` — one file, ~600 loc of
sentence fragments — identical DSL to `PhrasesEn.kt`. Deterministic:
same inputs → same paragraphs, forever, offline, zero marginal cost.
This is the same trick that made AstroVeda's reading engine free —
just re-applied.

For **daily paired readings** the interpreter takes: both charts, today's
transit longitudes (from `TransitProvider`), and the synastry aspects.
It surfaces:
- the strongest transit hitting either person's Venus/Moon/Sun today,
- the strongest active synastry aspect today (transit hitting it),
- one shared "flavor" (Moon sign of the day → colour),
- a one-line teaser optimised for the share card.

---

## 4. Paired-account + invite data model

**This is the app.** Without a viral loop that's cheap to fire and
delightful to receive, it is a worse Co-Star with a compatibility screen.
Everything else in this doc is table-stakes; this is the differentiator.

### 4.1 Backend choice — Firestore

The current AstroVeda backend is FastAPI (chat proxy + wallet). For
astr-pair, **use Firestore directly** (client SDK) — no custom backend
needed for the MVP. Reasons:
- Pairing state is inherently multi-user + realtime (partner accepts →
  my UI must update within seconds). Firestore listeners give this for
  free; polling a REST endpoint does not.
- Firebase Auth is already wired; Firestore auth rules integrate 1:1.
- No FastAPI hosting cost during the "validate the loop" phase.
- Subscription entitlement is validated via
  **Google Play RTDN + a Cloud Function** (see §6), not a bespoke server.

Add `implementation(libs.firebase.firestore)` to
`app/build.gradle.kts` (it's already in the Firebase BOM).

### 4.2 Firestore schema

Collections and documents. All doc ids are Firebase Auth UIDs unless
noted. All timestamps are Firestore `serverTimestamp()`.

```
users/{uid}
  displayName: string?
  birth: {                       // sensitive; see privacy note below
    year:int month:int day:int hour:int minute:int
    tz:string lat:double lon:double
    cityLabel:string
    hasExactTime: boolean        // false = user chose "unknown time"
  }
  createdAt: ts
  entitlement: {                 // written by Play RTDN cloud fn only
    tier: "free" | "monthly" | "yearly"
    expiresAt: ts?
    autoRenewing: boolean
  }
  pairings: string[]             // denormalised list of pairIds (index)
  fcmToken: string?              // for pair-accepted push (v1.1)

invites/{inviteCode}             // 8-char base32, human-typeable
  ownerUid: string
  ownerDisplayName: string       // shown to invitee before accept
  createdAt: ts
  expiresAt: ts                  // owner + 14 days
  redeemedByUid: string?
  redeemedAt: ts?
  intendedRelation: "partner" | "crush" | "friend" | "family"

pairs/{pairId}                   // pairId = sorted("{uidA}_{uidB}")
  members: [uidA, uidB]          // sorted
  createdAt: ts
  createdFromInvite: inviteCode
  relation: "partner"|"crush"|"friend"|"family"
  status: "active" | "unpaired"

pairs/{pairId}/readings/{yyyymmdd}
  generatedAt: ts
  overallScore: number           // cached for fast list rendering
  paragraphs: string[]           // rendered from WesternInterpreter
  transitHighlights: [...]

  // NB: the reading is CLIENT-generated by WesternInterpreter and then
  // written by the first-online partner. The second partner reads the
  // same doc, verifying it (recomputes locally, hashes, compares) — if
  // they disagree it's a bug worth logging.
```

### 4.3 Consent & privacy — GDPR-critical

Under GDPR **Art. 9** (special category data), astrology birth details
are argued both ways in EU regulator guidance; conservatively treat
**birth time + location** as sensitive personal data because it can
identify an individual (~15 mins + a city is a near-unique fingerprint).

Rules that fall out:

1. **Person B must consent before their birth data is shared.** Flow:
   B opens invite link → auth → onboarding (enters *their own* birth
   details) → sees "You're pairing with Alex. Share your reading with
   them?" screen → must tap accept before `pairs/{pairId}` is created.
2. **Symmetric visibility.** Once paired, both members can read each
   other's `users/{uid}.birth` doc (Firestore rule below). Not before.
3. **Unpairing wipes reads.** When A unpairs from B, both users' access
   to the pair's readings collection is revoked; the pair doc goes
   `status: "unpaired"` and is retained only for A's own reading history
   until A account-deletes.
4. **Account deletion cascades.** Reuse `AuthManager.deleteAccount()` — on
   delete, a cloud function deletes: the user doc, every pair the user
   is a member of, every invite they created. B's copy of the reading
   history stays intact (the reading is *about* both, but no
   personally-identifying B data is in it).

### 4.4 Firestore security rules (sketch)

```
rules_version = '2';
service cloud.firestore {
  match /databases/{db}/documents {

    match /users/{uid} {
      allow read: if request.auth.uid == uid
                  || isPairedWith(uid);
      allow write: if request.auth.uid == uid
                   && !("entitlement" in request.resource.data.diff(resource.data).affectedKeys());
      // entitlement is written only by the Play-RTDN cloud function (server sdk).
    }

    match /invites/{code} {
      allow read: if request.auth.uid != null;            // anyone signed in can look up
      allow create: if request.auth.uid == request.resource.data.ownerUid
                    && request.resource.data.expiresAt > request.time;
      allow update: if request.auth.uid != null
                    && resource.data.redeemedByUid == null
                    && request.resource.data.redeemedByUid == request.auth.uid;
      // once redeemed, immutable.
    }

    match /pairs/{pairId} {
      allow read, write: if request.auth.uid in resource.data.members;
    }
    match /pairs/{pairId}/readings/{day} {
      allow read, write: if request.auth.uid in get(/databases/$(db)/documents/pairs/$(pairId)).data.members;
    }

    function isPairedWith(otherUid) {
      // rough sketch — real impl reads the current user's pairings array
      return request.auth.uid in
        get(/databases/$(db)/documents/users/$(request.auth.uid)).data.pairings
        && otherUid in get(/databases/$(db)/documents/users/$(otherUid)).data.pairings;
    }
  }
}
```

### 4.5 Invite deep-link mechanics

**Firebase Dynamic Links was deprecated in Aug 2025 and shuts down Aug 2026.**
Do NOT build on it. The 2026 replacement is a two-part combo:

1. **Android App Links (verified https:// links)** — a standard-Android
   deep link with autoVerify. The share URL is
   `https://astr-pair.app/i/A3B7-K9M2` where the last part is the
   invite code. The domain must serve a
   `/.well-known/assetlinks.json` file with the app's SHA-256 signing
   fingerprint so tapping the link opens the app directly (no chooser).
2. **A tiny landing page at `astr-pair.app/i/*`** — hosted on Firebase
   Hosting or Cloudflare Pages, static — for the case where the invitee
   doesn't have the app installed yet. Page detects Android → deep-link
   into Play Store with a referrer parameter; detects iOS → deep-link to
   App Store; falls back to a "Get the app" button. **The invite code
   travels as a URL path segment**, so once the app is installed and
   opened for the first time it can read it from the Play Install
   Referrer API (`com.android.installreferrer`) — this is the
   canonical post-Dynamic-Links pattern.

Concretely:
- Add `<intent-filter android:autoVerify="true">` for the `astr-pair.app`
  host in `AndroidManifest.xml`.
- Handle both the "installed → hot open via App Link" and the "fresh
  install → cold open, pull code from Install Referrer" paths in
  `MainActivity.onCreate` / `onNewIntent`.
- If the code exists AND the current user is signed in AND has completed
  their own birth-detail onboarding → jump straight into the invite
  accept screen.
- If not signed in → route through Auth → then onboarding → then invite
  accept. Preserve the code in `savedInstanceState` across the whole
  chain.

### 4.6 Pair-creation happy path

1. A signs in, completes onboarding (enters birth details, saved to
   `users/{uidA}`).
2. A taps "Invite partner" on the home screen → client generates an
   8-char code, writes `invites/{code}` with `ownerUid = uidA,
   expiresAt = now + 14d`.
3. A shares `https://astr-pair.app/i/{code}` via the standard
   `Intent.ACTION_SEND` sheet (reuse the existing `shareText` in
   `ShareCard.kt`).
4. B taps the link, installs if needed, opens app, signs in, completes
   B's own onboarding.
5. App reads code, fetches `invites/{code}`, shows "You're pairing with
   Alex (their display name). Share your reading with them?"
6. B accepts → client transaction:
   - update `invites/{code}` with `redeemedByUid = uidB, redeemedAt = now`
   - create `pairs/{pairId}` (pairId = sorted uids joined by `_`)
   - update `users/{uidA}.pairings` and `users/{uidB}.pairings` to include
     `pairId`
7. Both clients' Firestore listeners fire → both navigate to the paired
   result screen. If A is offline, A gets a push next open ("you've
   been paired with B — see your reading").

### 4.7 Multiple pairings

The `users/{uid}.pairings` array + `pairs/{pairId}.relation` supports
multiple simultaneous pairs from day 1 (partner + best friend + crush +
family). UI in v1 shows only the first; a v1.1 "pairs list" screen
selects between them. Data model does not change.

### 4.8 The single-sided teaser (viral trigger)

Before B accepts, A already has a shareable result: **a solo card that
teases what the paired reading would look like.** See §5. This is
critical — the ask can't be "give me your birth details before you know
what you'll get." It must be "here's the vibe of what we'd see together;
tap to see yours."

---

## 5. Shareable result card

Reuse `ShareCard.kt` bitmap pipeline verbatim — the
`graphicsLayer.record{...} → toImageBitmap().asAndroidBitmap() →
FileProvider` mechanism is exactly what's needed. What changes is the
*visual*.

### 5.1 Two card variants

**Variant A — "solo teaser"** (rendered BEFORE partner has joined):
- Big centred emoji glyph representing user's Sun-Moon combo (e.g.
  "♌ ♓" = Leo sun / Pisces moon).
- Headline: `"Sun in Leo × Moon in Pisces"`.
- Body: 2-sentence teaser from `WesternInterpreter.soloTeaser(chart)`.
- CTA at bottom: `"See who you match with →"` with a QR code linking to
  `astr-pair.app/i/{code}` (rendered with `zxing-core` — one dep).
- Bottom-right corner: app wordmark.

The teaser card **contains the invite QR** — that IS the loop. When A
posts it to Instagram Stories, followers see A's compatibility teaser and
scan → land on invite → install → their code auto-links → they get
paired with A. Distribution IS the product.

**Variant B — "we're a match"** (rendered AFTER pair is created):
- Split card: two glyphs on the left/right, an aspect symbol between
  them coloured by strength.
- Headline: `"{scoreOverall}"` big, `"Alex × Sam"` below.
- Two-row grid of the three most-notable synastry aspects with icon +
  one-line note.
- Bottom CTA: `"See your daily reading in astr-pair"`.

### 5.2 Implementation notes

- Both cards live in `app/src/main/java/com/astr/pair/ui/share/`.
- Reuse the current `TEASER_MAX = 360` idea for the free-text region.
- Card width fixed at 340dp (as today) — targets Instagram Story ratio
  when the user Stories-picks the image.
- No Android View interop; all Compose. Verified path in `ShareCard.kt`
  already handles the graphicsLayer capture; keep exact call site.
- **Do NOT let the image contain the raw invite code as OCR-able text.**
  Only the QR carries it — that way if a screenshot is cross-posted the
  URL is scannable but not typeable, so it lands users on the landing
  page (which can throttle or expire).

### 5.3 Track shares

Every "Share" tap logs an anonymous analytics event `share_card_solo`
or `share_card_paired`. This is the metric that tells you the viral
coefficient. Add before launch, not after.

---

## 6. Monetization — Play subscription

Skip the coin wallet entirely (PLAN.md § Phase 1 explicitly replaces it).

### 6.1 Products (Play Console)

- `astr_pair_monthly` — subscription, 1 month base plan, ~$4.99 USD
  region-priced.
- `astr_pair_yearly` — subscription, 1 year base plan, ~$29.99 USD
  (~50% discount vs monthly).
- A 7-day free trial on both, one per Google account (Play enforces).

### 6.2 What's free vs paid

| Feature | Free | Paid |
|---|---|---|
| Enter own birth details, see own natal chart | ✅ | ✅ |
| Generate invite, pair with 1 partner | ✅ | ✅ |
| First-look compatibility card (overall + top-3 aspects) | ✅ | ✅ |
| Daily paired reading | 3 free / week | Unlimited |
| Full synastry breakdown (all aspects, house overlays) | Preview | ✅ |
| Multiple pairings (partner + friend + crush + …) | 1 pair max | Unlimited |
| Reading history + save favourites | Last 7 days | Forever |
| Composite chart (v1.1) | ❌ | ✅ |

Free tier is deliberately generous on the *viral loop* (invite + share)
and constrained on *depth* (dailies, history, multi-pairs). This
preserves distribution and gates on continued engagement.

### 6.3 Play Billing wiring

Adapt `PlayBillingProvider.kt`:

1. Change `ProductType.INAPP` → `ProductType.SUBS` in
   `QueryProductDetailsParams`.
2. Replace `consumePurchase(...)` with acknowledge-only — subscriptions
   are never consumed.
3. Add `queryPurchasesAsync(SUBS)` on app start to restore an existing
   entitlement (users who reinstall).
4. On successful purchase, write `users/{uid}.entitlement` from the
   client tentatively (`tier`, `expiresAt`) so the paywall drops
   immediately — then let the server-verified cloud function overwrite
   it as the authoritative source.

### 6.4 Server verification

The AstroVeda spec has an explicit "PRODUCTION SECURITY NOTE" flag in
`PlayBillingProvider.kt`: client-side entitlement is spoofable. For
astr-pair, use **Google Play Real-time Developer Notifications (RTDN)**:

- Play sends a Pub/Sub message to a Cloud Function on every
  subscription lifecycle event (start, renew, grace, cancel, revoke).
- The function verifies the token via
  `androidpublisher.purchases.subscriptionsv2.get`, and writes the
  authoritative `users/{uid}.entitlement` doc.
- Client trusts only the Firestore-written entitlement for gated
  features (paywall check reads the Firestore doc, not local state).

This avoids the "coin wallet is exploitable" bind AstroVeda has — the
subscription entitlement lives on the Google server AND on Firestore,
both server-side, both trusted.

### 6.5 Paywall UX

- Reuse `ui/wallet/Paywall.kt` visual language.
- Trigger points: (a) 4th daily reading in a 7-day window, (b) attempt
  to see synastry beyond the top-3 aspects, (c) attempt to open a 2nd
  pairing.
- Show *what the user is missing right now* — the specific tomorrow's
  reading is blurred behind the paywall CTA.

---

## 7. MVP screen flow

Bottom nav is 3 tabs (not 5): **Today · Pairs · Me**.

### 7.1 First-run flow (single-user, no invite)

1. **Language pick** — `en` only in MVP (JP is v2b). Skip the current
   9-language picker.
2. **Consent screen** — GDPR-flavoured copy; require explicit accept for
   sensitive-data handling.
3. **Auth** — Google (Credential Manager) + Apple + email magic-link
   fallback. Drop phone-OTP (not the right identity for EU/US).
4. **Birth entry** — reuse `BirthEntry.kt`. Add a "I don't know my birth
   time" checkbox — if ticked, defaults to 12:00 local and the app
   flags every house-dependent reading with a caveat.
5. **Home / Today tab** — shows the user's own daily solo reading,
   Sun-Moon combo card, and a CTA card "Invite your partner to see
   your paired reading". Tapping "Invite" jumps to §7.2.

### 7.2 Invite-partner flow

6. **Invite screen** — generates code + share URL, shows the QR + solo
   teaser card preview, and a big **Share** button.
7. Share sheet fires; user posts / DMs the link.

### 7.3 Invitee flow (incoming link)

8. Cold open with invite code (either App Link or Install Referrer) →
   Auth → Consent → Birth entry (their own) → **Invite acceptance
   screen** ("You're pairing with Alex — share your reading with them?
   [Accept] [Not now]").
9. Accept → pair document created → both users land on the **Paired
   result screen**.

### 7.4 Paired-result screen (the viral trigger)

10. Full-screen: score, 2 avatars/glyphs, aspect symbols connecting
    them. Top-3 aspects listed with 1-liners.
11. Big **Share our compatibility** button → renders Variant B card
    (see §5.1) → share sheet.
12. Below: "Your daily paired reading" preview card (today's).

### 7.5 Pairs tab

13. List of all active pairs (v1 = 1 max on free; unlimited on paid).
14. Tap a pair → paired daily reading + past 7 days (30 for paid).

### 7.6 Me tab

15. My natal chart card, my Sun-Moon combo, my transits today (from
    `TransitProvider`), settings, subscription state, sign-out, delete
    account.

### 7.7 Paywall trigger points

16. Free 3-daily-reads-a-week counter is stored in Firestore
    (`users/{uid}.freeReadsWeekOf`) so it's not local-clock-spoofable.
    On the 4th read attempt → paywall.
17. Trying to add a 2nd pair on free → paywall.
18. Tapping "See all aspects" on synastry breakdown → paywall.

### 7.8 Screens list (MVP)

`Onboarding{Consent,Auth,Birth}` · `Home/Today` · `Invite` ·
`InviteAccept` · `PairedResult` · `PairsList` · `PairDetail` ·
`Me` · `Paywall` · `Settings` · `DeleteAccount`. **~12 composables.**

Compare to the current AstroVeda app which has ~25 screens. Simpler by
design.

---

## 8. Build sequence (dependencies first)

**Phase 2.0 — validation (do not skip; PLAN.md § "Validate BEFORE building")**
Not engineering. See PLAN.md.

**Phase 2.1 — engine port + validation (1–2 weeks)**
1. Extend `ChartConfig` (Zodiac, HouseSystem, NodeType). Keep AstroVeda
   defaults so its 100+ existing tests do not move.
2. Generalise `Ephemeris` interface (`houses(...)`, `body(...)`).
3. Extend `SwissEphemeris` for tropical + Placidus. Keep the sidereal
   path unchanged.
4. Add `Derivation.houseFromCusps(...)` and cusp-based placement.
5. Write `engine/western/engine.py` reference oracle in Python
   (pyswisseph, tropical, Placidus). ~1 day.
6. Assemble 20 celebrity golden charts against astro.com + astro-seek.
7. Write `WesternEphemerisGoldenTest.kt` — MUST pass to arcminute
   tolerance before ANY further work.
   **Riskiest step. Placidus cusp math has edge cases at high latitude
   and near sign-boundary transitions. If the oracle disagrees with
   Swiss Ephemeris at your Kotlin call site, debug the flag combo
   BEFORE writing synastry.**

**Phase 2.2 — synastry + interpreter (1 week)**
8. `WesternSynastry.kt` — aspects, orbs, scoring.
9. `WesternPhrasesEn.kt` + `WesternInterpreter.kt` — daily reading and
   compatibility reading.
10. Unit tests: pick 10 famous couples with public birth data (Kanye/Kim,
    Beyoncé/Jay-Z, whoever) — assert their computed scores and 3 top
    aspects match a manual expert reading. Deterministic → tests are
    stable.

**Phase 2.3 — data layer + auth (~1 week)**
11. Firebase project provisioning (separate from AstroVeda).
12. Firestore schema + security rules + emulator tests.
13. Auth: Google + Apple + email fallback.
14. Reuse `ProfileStore`, adapt `AuthManager.deleteAccount` to cascade
    via a cloud function.

**Phase 2.4 — pairing + invite (~2 weeks; riskiest non-engine block)**
15. Invite code generator + Firestore write.
16. `astr-pair.app` domain purchase + Firebase Hosting + assetlinks.json.
    **Domain + verified assetlinks is finicky. Time-box 2 days for the
    round trip.**
17. Install Referrer wiring for cold-install invite pickup.
18. Invite acceptance transaction (all-or-nothing update to invites +
    pairs + users).
19. Realtime pair-created listener + navigation to result.

**Phase 2.5 — shareable card (1 week)**
20. Design Variant A + Variant B (Figma).
21. Compose the cards using existing `ShareCard.kt` bitmap pipeline;
    add `zxing-core` for QR.
22. Analytics event on share tap.

**Phase 2.6 — subscription paywall (~1 week)**
23. Play Console: create both SKUs, 7-day trial.
24. Adapt `PlayBillingProvider` from `INAPP` → `SUBS`.
25. RTDN cloud function + entitlement Firestore doc.
26. Paywall triggers in the 3 gated locations.

**Phase 2.7 — polish + Play submission (1 week)**
27. Onboarding copy, empty-states, error states.
28. Localised Data Safety, privacy policy hosted, account-deletion
    endpoint public, Play listing.
29. Closed testing (14 days, ≥12 testers — same requirement AstroVeda
    hit).
30. Baseline profile + release audit (reuse the
    `auditing-android-release` skill).

**Total wall-clock:** 7–9 weeks for a solo founder working full-time,
assuming the engine validation lands cleanly. Double it if you have a
day job.

**Riskiest three, in order:**
1. **Placidus + high-latitude edge cases in the engine** — the golden
   test surfaces this; be ready to fall back to Porphyry above 66°.
2. **Deep-link + install-referrer + assetlinks handshake** — the
   post-Dynamic-Links world has no single documented recipe; expect
   2–3 days of frustration on real devices.
3. **The viral share card design** — this is a *design* risk not an
   engineering one. If the card is ugly, no amount of correct code
   makes people post it. Spend design time here disproportionately.

Everything else — engine port, synastry math, interpreter templates,
billing swap — is a straight port of a pattern already proven in this
codebase.

---

## 9. Open questions / decisions for the founder

1. **Brand name for astr-pair.** Blocks: domain purchase (§4.5),
   applicationId, Play listing, share card watermark. Do this first.
2. **Ephemeris licence.** Same open blocker as AstroVeda (PLAN.md
   Phase 0). If AGPL is confirmed, buying the Astrodienst commercial
   licence covers both apps — negotiate once for the platform. If
   swapping to Moshier/VSOP87 public-domain, do it in `astrocore` and
   both apps benefit.
3. **House system default.** Placidus is the Anglo-American default.
   Whole-sign is having a Co-Star-driven revival. Both are one line of
   config; suggest Placidus (matches astro.com, the app most Western
   users will cross-check against) with a settings toggle.
4. **True vs mean node.** Tropical Western readings mostly use **true
   node**. Different from AstroVeda's mean. Confirm.
5. **Chiron / minor bodies.** Include Chiron? Vertex? Lilith? Each is
   one Swiss Ephemeris constant + one interpreter block. Suggest ship
   Chiron in MVP (well-known, adds interpretive depth); vertex/lilith
   later.
6. **Composite chart in MVP or v1.1?** Recommendation: v1.1 — the
   synastry aspects already carry the reading. Composite is a "cool
   depth" that doesn't materially change month-one retention.
7. **Push notifications.** FCM setup adds a Cloud Function + one
   Android dep. Recommendation: yes in MVP for "your partner accepted!"
   (the pairing hit) — this is the single moment where a push
   materially changes the loop. Daily-reading push can be local via
   the existing `DailyReminder.kt` and doesn't need FCM.
8. **JP timeline.** English MVP first, JP as v2b — but if you have
   even one Japanese-native early user, involving them from week 1 to
   validate content tone is cheap and de-risks the localisation phase.
9. **Do we log any birth-detail data at all outside the user's own
   `users/{uid}` doc?** Recommendation: no. Analytics events carry only
   pair-scoped ids, share counts, entitlement tier — never raw birth
   coords. Makes the DPIA short.
10. **Solo-mode retention.** Some users invite nobody. Do you keep them
    engaged (solo natal readings + transits) or aggressively push the
    pair CTA until they either invite or churn? Recommendation: keep
    the solo dashboard clean and useful — a happy solo user is a
    future inviter.

---

_End of PHASE2_SPEC.md._
