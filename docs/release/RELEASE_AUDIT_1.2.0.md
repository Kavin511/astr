# Release Readiness Audit — Pushya 1.2.0 (8), 10 Dec 2026 (first written for build 7 on 2 Dec)

Scope: everything new since the live 1.1.1 (6). Release commit `f435acc` on `release/1.2`.
Signed AAB: `app/build/outputs/bundle/release/app-release.aab` (38.8 MB), upload key
`CN=AstroVeda` (SHA-256 a784…0cd4, same key as 1.1.1).

## Verdict: GO

Nothing blocks the upload. A signed 1.1.1 install updated in place to the signed 1.2.0 keeps the
user's chart, and the new features work in the minified build. Ask Pushya ships switched off.
Two owner tasks remain before or right after Submit (below); neither changes the build.

## Blockers
None.

## Before / right after Submit (owner)
| # | Item | Why |
|---|---|---|
| 1 | Paste the release notes below into Play | — |
| 2 | Leave `ask_enabled` unpublished (or `false`) in Remote Config until Gemini is set up | The code default is now off; publishing `true` turns Ask on for everyone |
| 3 | Add the life planner goals and partner checklist to the privacy policy's on-device table, then deploy | Both stay on the phone and are wiped with the account, so Data Safety doesn't change, but the policy should list them |

## Feature completeness (release build, LoopDrive suite `scripts/device/upgrade_check.py`)
| Feature | Status | Evidence |
|---|---|---|
| Update 1.1.1 → 1.2.0 keeps the chart | ✅ Pass | Birth profile in the DataStore is identical before and after; versionCode 6 → 7 |
| Today "Good day to start" card | ✅ Pass | Rendered after the update |
| Ask hidden by default | ✅ Pass | No Ask tab with network off (Remote Config default) |
| Life Planner (Room v2) | ✅ Pass | Goal saved, `user_version` 2, windows rendered in the R8 build |
| Weekly timing alert | ✅ Pass | For a 1.1.1 user with reminders on, `ChartEventsWorker` is ENQUEUED after the update, next to the daily reminder |
| Porutham | ✅ Pass | Card rendered in the R8 build |
| Good hours, step-backs, birth-time note, partner checklist, Premium switches | ✅ Pass (debug) | `depth_check.py` 5/5, `readiness_check.py` 6/6, `gates_check.py` 2/2, `planner_check.py` 6/6 |

## Play policy
| Item | Status | Notes |
|---|---|---|
| Permissions | ✅ Pass | Manifest unchanged since 1.1.1; no new permission |
| Data safety | ✅ Pass | New data (goals, checklist) is on-device only; analytics events carry goal type only |
| Account deletion | ✅ Pass | `PlannerStore.clear()` wipes goals and checklist in one transaction |
| Target API | ✅ Pass | targetSdk 36 |
| Debug-only code | ✅ Pass | The debug receiver and the Remote Config override string are absent from the release APK |
| Claims | ✅ Pass | Window and porutham copy avoids "loss"/"won't happen"; disclaimers on planner and porutham |

## DB / data migration
| Item | Status | Notes |
|---|---|---|
| planner.db 1 → 2 | ✅ Pass | Auto-migration adds `partner_criterion`; on-device upgrade from a v1 database kept the goal and its 3 steps (`readiness_check.py`) |
| Users on 1.1.1 | ✅ Pass | They have no planner.db yet; it is created at v2 |

## Build & security
| Item | Status | Notes |
|---|---|---|
| Minify / shrink / signing | ✅ Pass | R8 on, release keystore, not debuggable |
| Unit tests | ✅ Pass | 201 astrocore + 207 app on `f435acc` |

## Lower priority (after release)
- The 10 non-English translations of the new text need native review.
- Not tested on a real phone; planner compute time on a low-end device is unmeasured (≈ a few seconds on the emulator).
- Alert taps open Today, not the planner.
- Porutham vasya follows the Tamil table (Simha–Makara); some Tamil tables use Simha–Thula.
- Remaining device suites still use the old uiautomator layer; move them to `loop.LoopDevice`.

## Release notes (Play "What's new", en-IN, 431 chars; hi-IN 385, limit 500)

```
New in 1.2
• Life timeline: your life year by year and month by month, with your dasha period and a reading for every antardasha
• Life planner: pick goals like a job switch, marriage, a house or a car, and see the best stretches, days and hours
• Today tells you what the day is good to start
• Tamil 10-porutham beside Guna Milan, plus a partner checklist
• Your chart warns if a few minutes of birth-time error would change it
```

Hindi (hi-IN):

```
1.2 में नया
• जीवन समयरेखा: आपका जीवन साल-दर-साल और महीने-दर-महीने, आपकी दशा और हर अंतर्दशा का फल
• लाइफ़ प्लानर: नौकरी बदलना, शादी, घर या गाड़ी जैसे लक्ष्य चुनें और सबसे अच्छा समय, दिन और घंटे देखें
• आज का दिन किस नई शुरुआत के लिए अच्छा है
• गुण मिलान के साथ तमिल दस पोरुत्तम, और साथी चेकलिस्ट
• जन्म समय में कुछ मिनट की चूक से कुंडली बदले तो चेतावनी
```
