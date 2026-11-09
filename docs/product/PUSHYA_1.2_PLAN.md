# Pushya 1.2: Birth details and paid answers

Owner: Dev Studio Works · Plan date: 2026-11-09 (v2, after independent review) · Starts after 1.1.0 (5) is in production · Target: 1.2.0

Inputs:
- A competitor's emailed "Pathfinder" report (ClickAstro, 2026-11-08). It has a free birth-profile page and 15 paid questions at ₹99 each.
- A cross-check of our engine against that report for one real chart.
- The current code on `release/1.1`.
- An independent review of v1 of this plan. Its findings were checked against the code and are folded in below.

---

## 0. TL;DR

1.1 sells one thing: Premium, ₹199/month. Indians pay for astrology, but mostly one item at a time: a report, a consultation, a question. 1.2 tests that model without removing the subscription.

1. **Birth details (free).** A page of exact values from the user's chart: the Panchang at the moment of birth, sunrise that day, the dasha balance, gana, yoni and so on. Five short readings come with it. The engine already computes the values. The work is the text.
2. **Paid answers.** Ten specific questions, e.g. "When will I get married?" or "Is a good time to change jobs coming?". Each is a **₹99 one-time** purchase; Premium unlocks all of them. The free part shows the chart facts the answer uses. The answer itself is blurred.
3. **Measurement.** It must show whether ₹99 answers earn more per paywall view than the subscription.

**Two things the engine doesn't do yet, and 1.2 has to build them:**
- **Near-term timing.** Today's timing logic usually names the next *major* period (median ~17 years away). A paid "when" answer needs sub-periods in the next 3–7 years.
- **Unknown birth times.** They're cast at noon and never flagged. Answers depend on the lagna, so they can't be sold on a guessed time.

Size: about **4 weeks**. Not in 1.2: a backend, future-transit timing (moved to the stretch in §7), consultations, and the dark patterns in §6.

## 1. Evidence

**What the competitor's page does**
- **Free:** about 40 exact values in the user's language, five short readings, and Rasi and Navamsa charts. The values run from the ayanamsa in arc-seconds to the dasha balance to the day; the readings come from the birth weekday, nakshatra, tithi, karana and yoga.
- **Paid:** 15 questions at ₹99 each, sold as "lifetime predictions" and grouped by life area.
- **Checkout:** all 15 are pre-ticked. A permanent "20% offer" turns ₹1,485 into ₹1,188.
- **Delivery:** an email to someone who last used the site 3½ years earlier, framed as "your updated predictions are ready".

**Our engine against that report (one real chart, known birth time)**

These all matched:
- nakshatra, pada and nakshatra lord
- rasi, lagna and both their lords
- Sun sign and Sun's nakshatra
- tithi, paksha, karana and nitya yoga at birth
- the sunrise-based weekday
- sunrise and sunset to the minute, and day length
- dasha balance (Mars 6 y 5 m 11 d against our 11.5 d)
- gana, yoni, and the Western sign

The only difference is the displayed ayanamsa: 23°51′50″ against our 23°52′08″. The 18″ gap is most likely whether nutation is included, and it changes none of the results above.

**What the code has and lacks** (checked 2026-11-09)

| Needed | State | Evidence |
|---|---|---|
| Tithi, karana, nitya yoga, vara, sunrise/sunset for a day | Spans per Vedic day; the birth value is the span containing the birth instant | `PanchangEngine.compute`, Panchang.kt:114 |
| Nakshatra, pada, lords, gana, yoni | Yes | `Placement`, `NatalAttributes` |
| Dasha balance | Yes | `Dasha.balanceYears`, Dasha.kt:43 |
| Nakshatra one-liner in 11 languages | Yes | `Phrases.nakshatraTrait`, used by the reveal (RevealContent.kt:83) |
| Localized gana/yoni names | Yes, in the reveal strings | RevealStrings.kt:71-80 |
| Tithi, weekday, karana and nitya-yoga *readings* | **Missing.** New text. | — |
| **"Birth time unknown" flag** | **Not saved.** The form casts at noon (BirthEntry.kt:90). `BirthInput` has no field for it. The flag resets on edit (BirthEntry.kt:106). | Model.kt:11-22 |
| **Near-term timing windows** | **Missing.** `timingFor` returns the running major period (with only its end year) or the next relevant major period. Its sub-period branch almost never runs. | VedicInterpreter.kt:251-276. See the simulation note below. |
| **Future transits (sign ingress)** | **Missing.** `TransitContext` is current signs only. `AngleSearch` assumes a steadily increasing angle, so it can't follow retrograde Saturn or Jupiter. | VedicInterpreter.kt:37-45, Panchang.kt:261 |
| One-time product billing | **SUBS only.** Gating, acknowledgement, query and launch all filter on the subscription product. | PremiumStore.kt:383-409, PremiumBillingSession.kt:68-152 |
| Gate used by every screen | `ReadingAccess.freeSectionCount(topic, isPremium)` | ReadingAccess.kt:13; used at ReportDetailScreen.kt:265, ReportsScreen.kt:196, KundliScreen.kt:347, ReviewPrompt.kt:86 |

**Simulation note.** The reviewer re-implemented the selection logic of `timingFor` and `peakWindow` in Python; it wasn't run through the Kotlin. It used 20k random charts, born 1966–2004, with "now" = Nov 2026.
- In 62% of charts, `timingFor` picked the next major period. Its median start is 17 years away.
- The sub-period branch ran 0.1% of the time.
- `peakWindow` had a median start 15 years out.

Before step 4 starts, re-run this through the real engine as a unit test. It becomes the baseline the new timing must beat.

## 2. Decisions for the owner

| # | Decision | Recommendation |
|---|---|---|
| D1 | Price model | **Keep ₹199/month Premium (unlocks everything) and add ₹99 one-time per answer.** No bundle in 1.2. *(Owner agreed 2026-11-09.)* |
| D2 | What one answer purchase covers | **Option B below:** it belongs to the Google account and follows the current profile. |
| D3 | The ten questions | The list in §4. Children, disease, gemstones and fame left out. Questions 1–4 only for users aged 18+. |
| D4 | Where Birth details lives | A new Kundli tab, "Birth details", after Predictions. Also on page 1 of the Kundli PDF. |
| D5 | Chart-event notifications (§7) | **Not in 1.2.** They need the future-transit engine; build both together in 1.3. |
| D6 | Users without a birth time | **Save the flag. Hide time-dependent values. Don't sell answers.** Show "Add your birth time to unlock these answers". Details in §3.1. |

### D2: What a ₹99 purchase covers

There's one profile per install, and the user can edit its birth details. Billing Library 8.3 (our version) has **no purchase-history query**: `BillingClient` exposes only `queryPurchasesAsync`, checked in the 8.3.0 AAR. So a consumed purchase can't be found again after a reinstall without our own server.

| Option | How | For | Against |
|---|---|---|---|
| A. Consumable, one per person | Consume on purchase; store the unlock locally with a chart fingerprint | Matches the competitor: buy again for a family member | Lost on reinstall or a new phone with no backend. **Rejected.** |
| **B. Non-consumable, follows the profile** | One-time product, never consumed. `queryPurchasesAsync(INAPP)` restores it on any device on the same Google account. The answer is computed for the current chart. | Survives reinstall. No backend. | Someone could edit the profile to read a relative's answer. That takes deliberate effort. |
| C. Non-consumable, locked to the first chart | B plus `obfuscatedProfileId` = chart fingerprint | Stops reuse | Correcting a typo in the birth time loses what was paid for, and it can't be re-bought because it's already owned. **Rejected.** |

**Recommendation: B.** Revisit when a backend exists.

## 3. Birth details (free)

**Placement**
- Kundli → new tab "Birth details", after Predictions. Page 1 of the Kundli PDF shows the same values.
- No share button, because birth time and place are personal. The PDF stays the explicit way to share.

**Values**

| Group | Values | Needs birth time? |
|---|---|---|
| Birth | Name, date with civil weekday, time, place, latitude/longitude, time zone, local-mean-time offset | — |
| System | Ayanamsa name and value (d° m′ s″) for the chart's configured ayanamsa, dasha system (Vimshottari, year = 365.25 days) | — |
| Panchang at birth | Vedic weekday (sunrise-based), tithi + paksha, karana, nitya yoga | **Yes** |
| | Nakshatra + pada + lord, taken from the chart's Moon | **Yes** (pada and boundary cases) |
| Day of birth | Sunrise, sunset, day length (h:m and nazhika.vinazhika) | — (date only, except a pre-sunrise birth) |
| Signs | Rasi + lord, Sun sign + nakshatra, Western Sun sign | Rasi only near a sign boundary |
| | Lagna + lord | **Yes** |
| Nature | Gana, yoni, nadi | Through the nakshatra |
| Dasha | Balance at birth: lord and y/m/d | **Yes** (12 hours can shift it by years) |

**Varna is left out.** Its labels are caste names (MatchStrings.kt:52). They stay in Guna Milan scoring, where they're one koota among eight, but they don't go on a personal profile page.

**The sunrise rule.** The Vedic day runs from sunrise to sunrise. For a birth before that day's sunrise, the Panchang, Vedic weekday and sunrise/sunset come from the **previous** civil date. The cross-checked chart was one of these: born 01:12 on a Sunday, so the Vedic day is Saturday.
- India has had no daylight saving since 1945. Historical IST offsets come through the IANA zone.
- The atlas is India-only (City.kt:20), so polar cases can't occur.

### 3.1 Birth time unknown (D6)

- Add `timeKnown: Boolean` to the saved profile. Old profiles migrate to `true`.
- One exception: a saved time of exactly 12:00. Ask once: "Is 12:00 your real birth time?"
- **When the time isn't known:**
  - Birth details shows only the values marked "—" above, with "Add your birth time for the full details".
  - The rasi and nakshatra get a "may differ" note when the Moon is within one day's motion of a boundary.
  - Question cards say "Needs your birth time" instead of a price.
- The existing readings' handling of unknown times isn't changed here. Note it for a later fix.

### 3.2 Engine

```kotlin
data class BirthPanchang(
    val vedicDay: LocalDate, val vara: Int, val tithi: Int, val karana: Int, val yoga: Int,
    val sunrise: Instant, val sunset: Instant, val dashaBalance: DashaBalance,
)
object BirthPanchangEngine { fun of(eph: Ephemeris, chart: Chart): BirthPanchang }
```

- The caller builds `eph` from the chart's `ChartConfig`. Nitya yoga is defined on sidereal longitudes, so Raman and KP users get their own ayanamsa.
- It reuses `PanchangEngine.compute` and picks the span containing the birth instant. No new astronomy.

### 3.3 Five short readings

Born on weekday X, nakshatra, tithi, karana, nitya yoga.

| Text set | Count | State |
|---|---|---|
| Nakshatra | 27 | Exists |
| Weekday | 7 | New |
| Tithi | 16 (Pratipada to Chaturdashi = 14, plus Purnima and Amavasya) | New |
| Karana | 11 | New |
| Nitya yoga | 27 | New |

That's **61 new texts × 11 languages**. I write English, the other 10 are machine-translated, and the owner reviews them.

**Tone:** two sentences, constructive. Vyatipata and Vaidhriti are tendencies to manage, never doom.

**Tests**
- Golden tests against the dates and places in `PanchangDrikFixturesTest`, including:
  - a birth before sunrise
  - a birth within ±1 minute of sunrise
  - a kshaya-tithi day
  - a birth within a minute of a tithi change
  - a non-Lahiri config
- **No personal birth data in the repo.**

## 4. Paid answers

### 4.1 The ten questions

1. When will I get married?
2. How will my married life be?
3. Love or arranged marriage?
4. What will my spouse be like?
5. When will my career grow and my income rise?
6. Is a good time to change jobs coming?
7. Job or business?
8. Will I own a house, and when?
9. Which period of my life will be the hardest?
10. Do I have any doshas, and what can I do?

**Chart basis.** Every answer is built from dasha periods and natal factors only. Future transits are out (§7).

| # | Natal factors | Timing |
|---|---|---|
| 1 | 7th lord, Venus, Jupiter | Near-term window (§4.2) |
| 2 | 7th house, lord, occupants, aspects, Venus dignity, Mangal dosha, marriage yogas | Verdict only |
| 3 | Link between the 5th and 7th lords (conjunction, mutual aspect, exchange), Venus–Mars, Rahu in 5/7 | Verdict only |
| 4 | 7th sign trait, 7th lord's sign and house, Venus sign, planets in the 7th | Verdict only |
| 5 | 10th and 11th lords, Sun, Saturn, Mercury, career yogas | Near-term window |
| 6 | 10th lord, Saturn, Rahu | Near-term window over the next 3 years |
| 7 | 7th vs 10th/6th strength, Mercury, lagna lord's house | Verdict only |
| 8 | 4th house and lord, Mars, Venus | Near-term window |
| 9 | 6th/8th/12th lords and malefics | Periods in the next 10 years |
| 10 | Mangal dosha, current Sade Sati phase, Kemadruma (+ cancellation), then remedies | Verdict only |

Every one needs a **verdict and content the Premium readings don't have**. The Marriage, Career, Mangal dosha, Sade Sati and Remedies readings already use the same clauses (VedicInterpreter.kt:433-611). An answer that repeats a reading invites "I already paid for this" refunds. So:
- The free facts section may restate reading clauses.
- The paid section must open with a one-line verdict ("Strongest window: Jun 2027 – Feb 2029, Venus sub-period") and give near-term windows, which the readings don't.

**Left out on purpose**
- Disease predictions: a health claim that could cause harm.
- Gemstones: advice to spend money on stones.
- "Will I become famous?": too vague.
- Children: sensitive; deferred.

**Wording rules**
- **Q9** relies on the 8th lord, which classical texts tie to longevity. Ban any mortality or accident wording. Frame it as "a period to go carefully", with what helps. Test a banned-word list on the English output.
- **Q1–Q4** are only for users aged 18+. Younger users see the card without a price.
- **Q1 and Q8** don't know whether the user is already married or owns a house. The answer covers both cases.
- Answers are deterministic: the same chart, language and date give the same answer.

### 4.2 Near-term timing (new)

`NearTermWindows.find(chart, significators, now, horizonYears, ageYears)` returns ranked windows within the horizon.
- It searches sub-periods (antar), and sub-sub-periods (pratyantar) when an antar is long.
- It scores each by how many significators rule the maha, the antar and the pratyantar.
- It skips windows that don't make sense at the user's age.

**Relevance tests across 2,000 random charts**, using the real engine:

| Question | Requirement |
|---|---|
| Q1, Q5, Q8 | ≥ 85% of charts get a window starting within 7 years |
| Q6 | ≥ 70% get one within 3 years |
| Q1, Q5, Q6, Q8 | When no window qualifies, the answer says so plainly and names the best period after the horizon |

Never empty, never a one-liner.

### 4.3 Engine

```kotlin
enum class Question(val key: String) { MARRIAGE_WHEN("marriage_when"), /* … 10 */ }
object QuestionInterpreter {
    fun answer(chart: Chart, q: Question, lang: String, now: Instant, ageYears: Int?): Answer
}
data class Answer(val verdict: String, val facts: Section, val detail: List<Section>)
```

- The private helpers it needs in `VedicInterpreter` become `internal`; don't copy them.
- Phrases go into new `QuestionPhrases*` files per language.
- `Question` is a **separate enum, not new `ReadingTopic` entries**. Two problems with adding them to `ReadingTopic`:
  - `interpret()` matches with `startsWith`, so `"marriage_when"` would silently return the Marriage reading (VedicInterpreter.kt:101).
  - It would trip the size check in ReadingTopicStrings.kt:7.
- Add a test that no `Question` key ever reaches `interpret()`.

### 4.4 Billing and entitlement (for sign-off)

**Published state:**

```kotlin
sealed interface Access { object Free : Access; object Premium : Access; data class Answer(val productId: String) : Access }
data class Entitlements(val premium: Boolean, val answers: Set<String>) {
    fun unlocks(access: Access): Boolean = when (access) {
        Access.Free -> true
        Access.Premium -> premium
        is Access.Answer -> premium || access.productId in answers
    }
}
```

**Gate migration**
- `ReadingAccess.freeSectionCount(topic, isPremium)` becomes `freeSectionCount(access, entitlements)`.
- `ReadingTopic.isPremium` maps to `Access.Free` / `Access.Premium`; `Question` carries `Access.Answer("answer_<key>")`.
- Call sites to update:
  - ReportDetailScreen.kt:265
  - ReportsScreen.kt:196
  - KundliScreen.kt:347
  - ReviewPrompt.kt:86
  - ReadingPreview
  - the two tests
- `isPremium` stays as a derived flow for everything else.

**Billing changes**
- **Gating by product type.** `PremiumGating` gets INAPP versions of "owned" and "needs acknowledgement" for any `answer_*` product. A PENDING purchase never unlocks.
- **`refresh()`**
  - Queries SUBS and INAPP. Each result overwrites its own half of `Entitlements` **only when that query succeeds**, so a failed INAPP query never hides owned answers.
  - **Acknowledges every purchased, unacknowledged `answer_*` item.** This is how a UPI purchase that completes later gets acknowledged before Play auto-refunds it after 3 days.
- **Offline cache.** Save the owned-answers set next to `KEY_PREMIUM` (PremiumStore.kt:54). Restore both at `init`.
- **`buyAnswer(activity, productId)`**
  - Runs under the existing `Mutex`.
  - Builds `BillingFlowParams` from the one-time product's `ProductDetails`. In 8.x, pass the offer token when `oneTimePurchaseOfferDetailsList` is present; confirm on the internal track.
  - Outcomes:
    - Purchased: acknowledge, then unlock.
    - Pending: card shows "Payment pending".
    - Already owned: query INAPP and unlock. The existing branch re-queries SUBS only (PremiumStore.kt:171-186).
- **Debug builds** stub `refresh`/`subscribe` (PremiumStore.kt:127, 158). Add a stub for `buyAnswer` so emulator runs can unlock a question. Real INAPP is verified only on the internal track.

**Why one store, not a separate `AnswerStore`:** one refresh, one published `Entitlements` and one mutex. Screens then never combine two flows, and a refresh race can't show a paid answer as locked. Each call already creates its own `BillingClient` (PremiumBillingSession.kt:41), so connection count isn't the reason.

**Products (owner creates them in Play Console):**
- 10 one-time products, `answer_marriage_when` … `answer_doshas`.
- ₹99, India. Prices are always read from `ProductDetails`.

**Paywall for a question.** Two options side by side:
- "Unlock this answer: ₹99, one time"
- "Premium: ₹199/month, every reading and every answer"

The Premium option shows the existing auto-renew and cancel terms (`PremiumCopy.legal`, PremiumScreen.kt:260). Nothing is pre-selected, there are no strike-through prices, and there's no countdown.

### 4.5 UI

- **Readings:** a new first group, "Your questions", with one card per question. Each card has one of these states:
  - free preview
  - ₹99
  - payment pending
  - unlocked
  - included with Premium
  - needs birth time
  - 18+
- **Kundli → Predictions:** shows the same group.
- **Answer screen:** reuses the `ReportDetailScreen` building blocks (sections, blur, Why?, Listen, Share), through an explicit question branch in its view model.

## 5. Measurement

New consent-gated events:

| Event | Params |
|---|---|
| `birth_details_view` | `time_known` |
| `question_open` | `question` |
| `answer_paywall_view` | `question` |
| `answer_purchase_start`, `answer_purchase_result` | `question`, `result`, `price_micros`, `currency` |

The existing subscription `paywall_view` / `purchase_result` gain `source` (`reading` or `answer`), so Premium bought from an answer paywall is counted as such.

**How to compare**
- Compare ratios only **within the analytics data**, for consenting users. Use Play Console only for total revenue.
- Don't mix the two populations.
- **Minimum sample:** no decision until there are at least 300 answer-paywall views and 300 reading-paywall views. Below that, keep collecting.

**Decision at 8 weeks after 1.2 is in production** (if the sample is reached), by revenue per paywall view:
- **Answers earn more:** add questions (children, study abroad) and consider an honest bundle.
- **Premium earns more:** keep answers as an entry point and point answer screens at Premium.
- **Both near zero:** the problem is traffic or trust, not price. Put the effort into GTM.

## 6. Policy and trust

- **India's dark-pattern guidelines (2023):** no pre-ticked paid items ("basket sneaking"), no permanent or fake discounts ("false urgency"), no countdowns. Prices are Play's final prices.
- **Play Payments:** answers are digital content, so Play Billing applies.
- **No caste labels** on personal pages (varna removed). **No health or mortality predictions.**
- **Existing disclaimer stays:** "for reflection and guidance, not as certainty".
- **Data safety:** no new data. The owner confirms "Purchase history" is already declared for the subscription.

## 7. Next (1.3): future transits and chart-event notifications

Both need a **sign-ingress search for Saturn, Jupiter and Rahu that handles retrograde re-entry**, with golden tests against Swiss Ephemeris dates. `AngleSearch` can't do this.

Once it exists:
- Answers gain transit timing: Jupiter over the 7th; Saturn and Jupiter over the 10th; Sade Sati overlap.
- The app can send notifications about events it computes itself, without any email:
  - "Your Jupiter period begins in 30 days"
  - "Sade Sati starts for your Moon sign next month"
  - in late December, "Your 2027 reading is ready"
- Limits: at most one a week, never on top of the daily reminder, and off when reminders are off.

## 8. Order of work and size

| Step | Work | Size |
|---|---|---|
| 1 | Save `timeKnown` + the 12:00 prompt + migration | 1 day |
| 2 | `BirthPanchangEngine` + golden tests | 1 day |
| 3 | Birth details tab + PDF page 1 + 61 English texts | 2 days |
| 4 | `NearTermWindows` + baseline and relevance tests on the real engine | 3 days |
| 5 | `QuestionInterpreter`, 10 questions with verdicts, English phrases, banned-word and "never reaches interpret()" tests | 5 days |
| 6 | `Access`/`Entitlements`, gate migration, INAPP query/buy/ack/pending/already-owned, cache, debug stub, unit tests | 3 days |
| 7 | Questions group, answer paywall, card states, events | 2 days |
| 8 | Translations ×10 languages (owner reviews) | 2 days + owner |
| 9 | Emulator verification (en/hi/ta, unknown time, under 18). A licence tester buys an answer on the internal track: pending, refund, reinstall restore. | 2 days |

That's about **4 weeks**. Steps 1–3 (Birth details) can ship on their own if answers slip.

**Owner tasks**
- Decide D2–D6
- Create the 10 products in Play Console
- Review the translations
- Run the licence-tester purchase, including a refund from Play Console to confirm the answer locks again

## 9. Risks

| Risk | Mitigation |
|---|---|
| "When" answers point a decade or more ahead | `NearTermWindows` plus relevance thresholds (§4.2) |
| Answers repeat Premium readings | A verdict and near-term windows are required in every paid section (§4.1) |
| Answers sold on a guessed birth time | `timeKnown` flag; no answers without it (§3.1) |
| A UPI purchase is never acknowledged and is auto-refunded | `refresh()` acknowledges every purchased `answer_*` item; tested |
| ₹99 answers cannibalise Premium | That's what the test measures (§5). Premium stays the better deal for 3+ answers. |
| Profile edit reuses a purchase for relatives | Accepted (D2-B). Revisit with a backend. |
| Client-side-only purchase checks | Same known limit as the subscription. |
| Translation quality across ~210 new strings | Owner review; English and Hindi reviewed before release |
