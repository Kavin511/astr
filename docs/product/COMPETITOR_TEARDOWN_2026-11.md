# Competitor teardown — November 2026

Method: installed from Google Play on our Nothing test phone, opened where possible, read each
APK's manifest and class index with the Android SDK tools (aapt2, dexdump), then uninstalled
(phone package list verified identical to before). Understanding only — no code, text or
assets were copied. AstroSage did not finish downloading and was not inspected.

| App | Installs | What the files show |
|---|---|---|
| Tarot99 – Astrology AI (Primetrace) | 10M+ in 13 months | AI chat, daily tarot, streaks, membership + trial |
| Astro99 – Astrology AI (Primetrace) | — | Same codebase as Tarot99, astrology-first |
| Astrotalk | 50M+ class | Human astrologers by chat / voice / video |
| Kundli – Vedic Rishi | large | Deep calculators + AI "Ask Astro" chat + shop |

## 1. How Tarot99 / Astro99 got to 10M

**Paid acquisition, then aggressive re-engagement.**
- Facebook SDK with a `FacebookAdsData` model, AppsFlyer attribution, install referrer,
  `AD_ID` and Privacy Sandbox ad permissions → they buy installs on Meta and measure them.
- CleverTap (875 classes), Firebase Messaging, a foreground notification service and
  `USE_FULL_SCREEN_INTENT` → heavy push / in-app re-engagement.
- No ad networks (no AdMob etc.): revenue is subscriptions and chat limits, not ads.

**Phone number first.** Login wall on launch: OTPless (WhatsApp OTP), Truecaller one-tap,
SMS auto-read. Every user becomes a contact for WhatsApp/SMS remarketing.

**Direct UPI payments, not only Google Play.** Cashfree, PhonePe, Paytm, Razorpay and Juspay
SDKs, `AutopayPopupData`, `CashFreeSubscriptionData` → UPI autopay subscriptions through their
own gateway (user-choice billing), keeping more of each rupee than Play's fee.

## 2. Their product (from class names)

- **AI "characters"** — `CharacterProfile`, `ProfileGallery`, `ProfileReview`, `RatingInfo`,
  `ReaderFilter`: AI readers presented like astrologers with profiles, reviews and ratings.
- **Streaming chat** — `ChatStreamEvent`, `SuggestedQuestionItem`, `QuestionStripQuestion`,
  `PrefillMessageInfo`, rich chat cards (`ChatMantraData`, `ChatMuhuratData`,
  `ChatLuckyElementsData`, `ChatCalculationData`, `ChatDetailsEditForm`).
- **Message limits as the paywall** — `MessageLimitData`, `MessageLimitBottomSheetData`,
  `MessageLimitPlanData`: free messages, then pay.
- **Daily habit** — `TarotDailyCard`, `DaySpread`, `YesNoTarotMarker`, `DailyHoroscopeData`,
  `LuckPrediction`, `QuoteData`, and **streaks** (`StreakCalendarView`, `StreakDotsStrip`).
- **Kundli basics** — `KundliData`, `PlanetPosition`, `ChartImageItem`.
- **Retention on cancel** — `CancelMembership`, `CancelOption`.
- **Trial** — `TrialInitData`, `TrialPlanDetails`, `TrialStatusData`.

## 3. Astrotalk

Marketplace of human astrologers: Agora voice/video calls, chat module, group chat, wallet,
cashback timers, "magic box", VIP, astrologer matching, video testimonials, AstroMall shop,
pay-later. Not reproducible by a solo developer; not our model.

## 4. Kundli – Vedic Rishi

Breadth of classical tools: Kundli Milan, KP, Lal Kitab, Jaimini, Prashna kundli, muhurat,
Varshphal, Tithi Pravesh, calculators, naam-jap counter, festival guides, plus a Firestore
"astroChat", chat passes, refer-and-earn, home-screen widgets and a shop.

## 5. Where Pushya stands

| Capability | Tarot99/Astro99 | Vedic Rishi | Pushya |
|---|---|---|---|
| Accurate on-device kundli, Panchang, Guna Milan | basic | yes | **yes** |
| 11 Indian languages | Hindi/Hinglish | several | **yes** |
| AI chat about your chart | **yes (core)** | yes | no |
| Daily card / quick daily ritual | yes | partial | day score only |
| Streaks | yes | no | no |
| Suggested questions | yes | — | no |
| Home-screen widget | — | yes | no |
| Refer and earn | — | yes | no |
| Phone-number capture | yes (forced) | — | optional, broken on Spark |
| Paid ads + attribution | yes | — | no |

## 6. What to build (ranked by expected effect on installs and revenue)

1. **"Ask Pushya" chat** grounded in the user's own computed chart, with suggested questions
   and a free-message allowance before Premium. This is the core product of the fastest-growing
   competitor and the top gap in Pushya. Our edge: answers cite the real dasha and placements.
2. **Daily ritual + streak** — one card or one question per day, a streak strip on Today, a
   notification at the user's chosen time. Cheap to build, drives daily opens.
3. **Hinglish copy** on the store and in the Hindi UI tone.
4. **Home-screen widget** with the day score and Rahu kaal.
5. **Refer and earn** — a free Premium week for both sides; WhatsApp share of the kundli PDF.
6. **Measure before buying ads** — add install attribution only when there is a budget; until
   then Firebase Analytics with UTM-tagged share links is enough.

Not recommended: forced phone login (needs paid SMS and hurts first-run conversion for an
app with no ad budget), human-astrologer marketplace, AI personas presented as real people.
