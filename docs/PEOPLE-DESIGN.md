# Saved charts ("People") — design, rev 2

Kavin, 22 Dec 2026: "edit experience, chart saving … are not friendly". He chose a people list: Profile shows the
user's own details plus saved people (family, partner); add, edit, delete and view their charts; Match picks from
the list and can save new people; editing makes clear whether it updates or adds. Free users keep 3 charts
(themselves and 2 others); Premium keeps any number.

Rev 2 follows an independent review of rev 1, which kept one list with `UserProfile` as "the viewed chart". The
review found that rev 1 could overwrite one person's details with another's (the Kundli view model and birth form
cache the chart once), lose profiles on a rollback (legacy keys deleted), race a first save against the migration,
and mix people in stores that are per user today (planner goals, Ask history, Panchang city, reveal, streak).

## Decisions
- **"Me" does not move.** The 12 legacy keys in `astr_profile` stay the only record of the user. `UserProfile` stays
  "me", and everything that reads it today (Today, Planner, Timeline, Ask, notifications, Panchang, reveal, streak,
  account deletion) is unchanged. No migration, so a rollback loses nothing.
- **Other people are a separate list.** `PeopleStore` keeps `List<Person>` as one JSON string under key `others` in
  the same DataStore, through a single shared delegate (moved from ProfileStore.kt to an internal top-level
  `astrProfileStore` so there is one `DataStore` instance for the file).
- **Viewing someone else is local to four places:** Kundli, Readings, PDF and Match. A `Viewing` holder exposes
  `chart`, `config`, `name`, `cityLabel` and `personId` (null = me), Compose-observable. Those screens read
  `Viewing`, not `UserProfile`. Today, Planner, Timeline and Ask always show me.

## Data
```kotlin
@Serializable data class Person(
    val id: String,              // UUID
    val birth: SavedBirth,       // serializable copy of BirthInput
    val ayanamsa: String,
    val cityLabel: String?,
    val relation: String? = null,
)
```
`PeopleStore.add / update(id, …) / delete(id)` each run one `dataStore.edit {}` and set the in-memory
`StateFlow<List<Person>>` from the committed value. `viewing` (a person id) is kept in memory only: the app opens on
me every launch, so a stale view never survives a restart.

## Writes always name their target
- The birth form is opened with an explicit target: `Me`, `Person(id)` or `New`. The target and the form state are
  keyed on that target (no plain `remember {}`), so switching the viewed person resets the form.
- Saving `Me` goes through `UserProfile.set` exactly as today (persists legacy keys, reveal unchanged).
- Saving `Person(id)` updates that id; `New` appends. "Save as new person" on an edit turns the target into `New`.
- The Kundli view model stops caching: it reads `Viewing.chart`, so a switch recomposes it.

## Limit
`PeopleStore.canAdd(isPremium)`: `others.size < 2` for free users (me + 2 = 3 charts), unlimited for Premium.
- Checked on every add path: People "Add person", the form's "Save as new person", Match "Save to People" (each
  side).
- `isPremium` is read after `PremiumStore` has restored its cached value.
- A lapsed Premium user keeps and can view and edit everyone; only adding is blocked.
- Editing an existing person into someone else is allowed (it does not add a chart).
- Adding needs me to exist; People and Match hide "save" until onboarding is done.

## Screens
- **Profile:** "My details" card (name, date, time or "time unknown", place, Edit) and "People": each saved person
  with relation and date of birth; tap to view their Kundli; Edit; Delete (confirm); "Add person" (shows the limit
  and the Premium link when reached).
- **Kundli / Readings:** a chip under the title, "Viewing: Priya · Back to me", when not viewing me; a person picker
  from the same chip.
- **Match:** each side gets "Choose: Me / saved people / type details"; after a match, "Save <name> to People" for a
  side typed by hand.
- **Birth form:** edit shows "Save changes" and "Save as new person"; add shows "Save".

## Account deletion
`ProfileStore.clearAndAwait()` already clears the whole DataStore (including `others`). Account deletion also
empties `PeopleStore`'s in-memory list and resets `Viewing` to me.

## Alternatives considered
1. Rev 1: one list, `UserProfile` = viewed person, migrate legacy keys. Rejected after review (above).
2. A Room table. New schema and more code for a short list. Not needed.

## Tests
JVM unit tests: add/update/delete, limit for free and Premium, lapsed Premium keeps everyone, form target
round-trip, JSON round-trip of `Person`. Device check (scripted): onboarding; add two people; view each in Kundli
and Readings; edit one, then "save as new"; delete; Match from saved people and save a typed side; confirm Today,
reminder text and Panchang still show me throughout; free limit blocks the third add.
