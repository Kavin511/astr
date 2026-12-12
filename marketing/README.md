# JeeveAstro marketing

Weekly metrics for JeeveAstro (`com.devstudioworks.pushya`). Every Monday 09:00 IST a GitHub Action reads
last week's numbers, saves a snapshot in `data/<sunday>.json`, writes `reports/<sunday>.md` comparing it with
the week before, and opens an issue with the report (GitHub emails it to you).

| Source | What it gives | Needs |
|---|---|---|
| Play Console bulk reports (Cloud Storage) | installs, uninstalls, active devices, rating, listing visitors and conversion per channel (search / explore / referrers), subscriptions | `PLAY_BUCKET` |
| Play Developer API | this week's reviews and whether they have a reply | service account added in Play Console |
| GA4 (Firebase Analytics) | active and new users, funnel events (onboarding → paywall → purchase) | `GA4_PROPERTY_ID` |

A source that isn't set up is listed under "Not collected"; the rest of the report still goes out.
Play search terms are not in the bulk reports; read them in Play Console → Statistics.

## One-time setup

Keys never go in chat or in this repo — only in GitHub secrets.

1. **Service account** (Google Cloud console, the Firebase project): IAM → Service accounts → create
   `metrics-reader` → Keys → add JSON key (downloads a file). Enable *Google Play Android Developer API* and
   *Google Analytics Data API* for the project.
2. **Play Console** → Users and permissions → Invite new user → the service account's email → app
   JeeveAstro with: *View app information and download bulk reports*, *View financial data*, *Reply to
   reviews*. Bucket access can take up to a day to start working.
3. **Bucket name**: Play Console → Download reports → Statistics → *Copy Cloud Storage URI*. Keep only the
   bucket part, e.g. `pubsite_prod_rev_0123456789`.
4. **GA4**: Firebase → Project settings → Integrations → Google Analytics → note the property ID. In Google
   Analytics → Admin → Property access management → add the service account email as *Viewer*.
5. **GitHub** (the `astr` repo): Settings → Secrets and
   variables → Actions:
   - secret `GCP_SA_KEY` = the whole JSON key file's contents (then delete the downloaded file)
   - variables `PLAY_BUCKET`, `GA4_PROPERTY_ID` and `GA4_STREAM_ID` (the Pushya/JeeveAstro Android stream, so the old
     AstroVeda stream in the same property isn't counted)
6. Actions → *Marketing weekly metrics* → Run workflow once now to record the baseline.

## Run locally

```sh
python3 marketing/fixtures/make_fixtures.py                      # made-up sample data, no Google access needed
python3 marketing/metrics/report.py --fixtures marketing/fixtures/sample --week-end 2026-12-13 --out /tmp/mkt
```
