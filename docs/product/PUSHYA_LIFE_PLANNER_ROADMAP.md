# Pushya roadmap: from readings to a life planner

Owner: Dev Studio Works · Drafted 2026-12-01 · Follows 1.2 (Ask Pushya, Birth details, paid answers)

Source: a working session in which the owner used the engine (pyswisseph 2.10 with the JPL-based data files) to plan his own next five years: job switch, car, house construction, finding a partner and marriage, saving and investing, and a startup. Every feature below is something he asked for and got from the raw engine output. The app can't do any of it today.

---

## 0. TL;DR

Today Pushya *describes* a chart. Users actually want to know **when** to act on decisions they've already made. The session produced that answer in three layers, and each one becomes a release:

1. **1.3 Timing engine + "Good for today".** Future transits that handle retrograde, near-term dasha windows, blocked windows (combustion, retrograde, eclipses), and a purpose-based day score. It's shown as chips on Today, plus chart-event notifications. It also supplies the near-term timing the 1.2 paid answers need.
2. **1.4 Life Planner.** The user picks goals (job, car, house, marriage, investment, business). The app returns windows, best days and a checklist, then tracks progress. Export to calendar and PDF.
3. **1.5 Depth.** Hour-level muhurta, Tamil 10-porutham matching, a "why astrologers differ" explainer, and the money calendar (only if the compliance review in §6 clears it).

The engine work is on-device and fits the Spark-only constraint. There's no backend.

## 1. What the session showed

| The owner asked | What answered it | In the app today? |
|---|---|---|
| "When should I do X in the next 5 years?" | Jupiter/Saturn/Rahu sign changes with retrograde re-entries, Vimshottari to pratyantar | No. Only current signs; `timingFor` names major periods ~17 y out (1.2 plan §1) |
| "Which exact days?" | Daily score: Tara bala, Chandra bala, tithi, yoga, karana, weekday, purpose nakshatra lists | No. Today has one generic day score |
| "Car / house / job / marriage, separately" | A different rule set for each purpose (e.g. marriage needs Jupiter and Venus not combust, no Aadi/Purattasi/Margazhi) | No |
| "Is there a bad time coming? Job loss?" | Saturn 4th/8th from the Moon, Jupiter 8th, Saturn return, Ketu over natal 10th-house planets, sub-period overlaps | Partially (Sade Sati phase only) |
| "My local astrologer says no marriage until 2031" | Guru balam × Saturn-4th table, retrograde step-back windows | No |
| "Make it goals, not astrology" | A goal blueprint: windows, best days, prerequisites, checkboxes | No |
| "When to invest, when to sell" | Gains windows, hold windows | No (see §6 before building) |
| "Set a bar for a partner" | Non-astrological criteria + porutham as the last check | Guna Milan only |

The engine accuracy concern was measured, not assumed. Moshier against the JPL-based files over 5,000 dates (1900–2100) gave a worst Moon error of 2.6″ (≈5 s of birth time) and ≤1.1″ for the planets. **Keep Moshier.** Data files aren't worth the APK size.

## 2. Release 1.3: Timing engine + "Good for today"

### 2.1 Engine (astrocore, pure Kotlin)

| Piece | What | Notes |
|---|---|---|
| `IngressSearch` | Sign changes and stations for Jupiter, Saturn and Rahu over N years, including retrograde re-entry | Step 0.5 d + bisect. Replaces the 1.2 plan's deferred item; `AngleSearch` can't follow retrograde |
| `DashaWindows` | Maha/antar/pratyantar intersected with a date range | `VimshottariDasha` already has antars; add one more level |
| `Gochara` | House from the Moon and from the lagna for each slow planet, plus phases: Sade Sati, Kantaka (4th), Ashtama (8th), Guru balam | With retrograde breaks, e.g. Saturn back in Meena Oct 2027–Feb 2028 for a Makara Moon |
| `DoubleTransit` | Days when Jupiter *and* Saturn both occupy or aspect house H or its lord | Jupiter 5/7/9, Saturn 3/7/10 |
| `BlockedWindows` | Jupiter combust (<11°), Venus combust (<10°/8° retrograde), Mercury/Venus/Mars retrograde | Speed sign is already in `BodyPosition` |
| `Eclipses` | Solar/lunar dates, sign, local visibility | **Verify** the Java port exposes `swe_sol_eclipse_when_loc` / `swe_lun_eclipse_when_loc` before committing |
| `NatalHits` | Exact dates a slow planet crosses a natal planet's degree (Saturn return etc.) | Both directions |
| `MuhurtaScore` | Per-day, per-purpose score + hard excludes (Chandrashtama, Naidhana tara, Rikta, Amavasya) + reasons | Purposes: career, marriage, property/construction, vehicle, finance/business, general. Reuses `PanchangEngine` |

**Golden tests.** Export from `engine/` (pyswisseph 2.10) for ~50 charts × 2026–2036 and compare ingress, station and combustion dates within 1 day, and day scores exactly. The session's scripts (`natal.py`, `periods.py`, `daily.py`, `life.py`) are the reference. Move them into `engine/timing/`; they're in a scratchpad today. `engine/.venv` is broken (its python binary is missing) and must be rebuilt first.

### 2.2 Product

- **Today: "Good for" chips.** E.g. "Good for: signing · travel · starting", "Not today: big purchases (Chandrashtama)", with Rahu Kaal hours alongside. Free.
- **Chart-event notifications.** Already planned for 1.3 in the 1.2 plan §7: at most one a week, off when reminders are off. New triggers: "A strong window for career moves opens on 25 Jan", "Mercury turns retrograde Friday: sign contracts before then".
- **Paid answers get real windows.** Q1 (marriage), Q5/Q6 (career), Q8 (home) use `DoubleTransit` + `Gochara` + `DashaWindows`. That meets the 1.2 acceptance bar (≥85% of charts get a window within 7 years).

Size: ~8–10 days engine + tests, ~4 days product.

## 3. Release 1.4: Life Planner

The session's final artifact was a goal blueprint, and that's the screen to build. The owner explicitly didn't want it to read as astrology. **Goals first; timing is the quiet engine underneath.**

### 3.1 Flow
1. **Pick goals** from a catalogue (multi-select): switch job, buy a car, buy land, build a house, find a partner, get married, start a business or startup, invest a lump sum, emergency fund, insurance, health habit, plus "add my own".
2. **For each goal** the app shows:
   - its **windows** (strong / good / weak, plain-language reason in one line)
   - **best days** in each window, with the hours to avoid
   - **avoid** periods
   - a **prerequisite checklist**, e.g. "offer in hand before resigning", "loan approved before the construction start", "18 months of runway before going full-time"
3. **Roadmap view:** goals laid out as phases on one timeline (Prepare → Launch → Hold → Commit → …), generated from the windows.
4. **Conflict hints:** when several big expenses land in the same year: "House, car and wedding all fall in 2027–28. Windows for the car come back; the wedding window is rare."
5. **Progress:** tick off goals and subtasks; a streak-free progress count.
6. **Export:** add a best day to Google Calendar (`.ics` intent, no permission needed), and the blueprint as pages in the Kundli PDF.

### 3.2 Gating (at ₹30/month)
- Free: one goal with its windows and the top 2 dates.
- Premium: all goals, all dates, hours, export.

### 3.3 Data
One local table, `life_goal` (goal type, status, chosen date, subtasks JSON). No backend. Deleted with the account (same path as PDFs, `44ebd50`).

Size: ~8 days, plus translations.

## 4. Release 1.5: Depth

| Feature | Why | Size |
|---|---|---|
| **Hour-level muhurta** for a chosen day: rising sign at each moment, Abhijit, avoiding Rahu Kaal/Yamaganda/Gulika | Owner asked "the best hour" several times | 3 d |
| **Tamil 10 porutham** (Dina, Gana, Mahendra, Stree Deergha, Yoni, Rasi, Rasi-adhipati, Vasya, Rajju, Vedha) beside Guna Milan | Tamil users ask for porutham, not Ashtakoota | 3 d + golden vectors |
| **"Why astrologers differ" card** | The owner was told "no marriage until 2031". The data showed Nov 2027–Feb 2028 open because Saturn steps back. Show the retrograde breaks and name the system (Thirukanitha vs Vakya) | 2 d |
| **Birth-time sensitivity note** | Lagna 3.7° into Simha changes with a 15-minute error. Flag charts within ~2° of a lagna or nakshatra boundary | 1 d (pairs with 1.2 `timeKnown`) |
| **Relationship readiness** (non-astrological checklist: must-haves, preferences, how to test) | Owner asked to "set the bar"; porutham as the last check, not the first filter | 2 d, copy-heavy |
| **Money calendar** | See §6 first | — |
| **Full marriage report** (later) | Owner asked whether the app has a detailed marriage report. Today the pieces are spread out: the Premium Marriage reading (7th house, Venus, Mangal Dosha, yogas, coarse dasha timing), two Ask questions, Guna Milan and porutham on Match, and the planner's marriage windows. One report should add the Navamsa (D9, already computed), the 7th lord's placement and strength, spouse indicators, dated windows from the timing engine, porutham when a partner is entered, and a Kundli PDF section | After 1.5; ~5 d, copy-heavy |

Research, not scheduled: **Vakya panchangam** as an optional system for Tamil users. Its transit dates differ by weeks to months. It's a large engine piece with its own golden data.

## 5. Order and dependencies

```
1.2 (in progress) Ask Pushya, Birth details, paid answers
        │ needs near-term timing ─────────────┐
1.3 Timing engine ─► Today chips, notifications, answers get windows
        │
1.4 Life Planner (goals, windows, checklists, calendar/PDF export)
        │
1.5 Hour muhurta · porutham · "why astrologers differ" · readiness · (money calendar)
```

If 1.2's paid answers ship before 1.3, they ship with verdict-only timing. Better: pull `IngressSearch` + `DashaWindows` + `DoubleTransit` forward into 1.2 step 4. It's the same work.

## 6. Policy and trust

- **No fear selling.** The session's honest findings, e.g. "stress, not job loss" and "not blocked until 2031", were what built trust. Caution periods are worded as "go easy on big commitments", never "loss", "danger" or "won't happen". Extend the 1.2 banned-word test to the new texts.
- **No deterministic claims.** Every window card links to one line: "Traditional timing rules on exact astronomy. Use it to schedule decisions you've already judged sound."
- **Money calendar needs a review first.** Telling users when to buy or sell investments risks looking like investment advice (SEBI) and may run into Play's financial-services policy. If it's built at all, frame it as "auspicious days for financial decisions" with no instruments, prices or buy/sell verbs, and get it checked before shipping.
- **Personal data.** Life goals and the partner checklist are sensitive. Keep them local, include them in account deletion, and leave them out of analytics payloads (events carry goal *type* only).
- **Marriage dates** carry a note that the wedding muhurta is traditionally fixed from both charts.

## 7. Measurement

| Event | Params |
|---|---|
| `good_for_chip_tap` | `purpose` |
| `goal_add`, `goal_done` | `goal_type` |
| `window_view` | `goal_type`, `tier` |
| `best_day_export` | `goal_type`, `target` (`calendar` / `pdf`) |
| `planner_paywall_view` | `goal_type` |

Success for 1.4: Day-30 retention of planner users vs non-users, and paywall conversion from `planner_paywall_view`.

## 8. Open questions for the owner

1. Pull the timing engine into 1.2 (§5), or ship answers verdict-only first?
2. Planner gating: is one free goal enough to show the value?
3. Money calendar: build after a compliance check, or drop?
4. Vakya panchangam: worth researching for the Tamil market?
