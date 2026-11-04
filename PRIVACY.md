# Pushya Privacy Policy

**Effective date:** 4 November 2026
**Version:** 1.3
**Data fiduciary:** Dev Studio Works
**Contact / Grievance Officer:** kavinalmighty@gmail.com

---

## 1. About this policy

Pushya ("we", "our", "the app") is an India-first Vedic-astrology app published by Dev Studio
Works. This Privacy Policy explains what personal data we collect, how we use it, who we share it
with, and what rights you have under the Digital Personal Data Protection Act, 2023 (DPDP Act) and
other applicable laws.

By tapping **Agree & continue** on the consent screen you acknowledge that you have read and
understood this policy. You may withdraw consent at any time (see Sections 6 and 7).

---

## 2. What data we collect

| Data element | Optional / Required | Why we need it |
|---|---|---|
| Name or display name | Optional | Personalising your chart and readings |
| Birth date | Required | Computing the natal Kundli (birth chart) |
| Birth time | Required (or "unknown") | Computing house cusps and ascendant |
| Birth place (city / coordinates) | Required | Localising the chart to the correct time zone and position |
| Panchang city | Optional, stays on your device | Showing sunrise, sunset, tithi and the day's timings for the city you pick (it defaults to your birth place) |
| Phone number | Optional (only if you sign in) | Account sign-in via one-time password (OTP). You can use the app as a guest. |
| App usage events and crash reports | Only with your consent | Understanding which features are used and fixing crashes |
| Approximate location (country, derived by Firebase) | Only with your consent | Configuration and aggregate analytics |
| Purchase / subscription status | Only if you subscribe | Unlocking Pushya Premium |
| Support emails | Only if you email us | Replying to you and fixing the problem you report |

Payments are processed by **Google Play Billing**; we never receive your card, UPI or bank
details.

We do **not** collect government identity numbers, health data, contacts or photos. Pushya does not
request location permission and never reads your device's GPS or network location. The birth place
and Panchang city you choose from the offline city list stay on your device. The only
location-related data that leaves your device is an approximate location (country), which Google
Firebase derives from your IP address when the app contacts Firebase after you consent (see
Section 4.3).

---

## 3. How we use your data

| Purpose | Legal basis (DPDP Act) |
|---|---|
| Computing your Kundli, readings, predictions and matchmaking **on your device** | Consent |
| Signing you in with your phone number (optional) | Consent |
| Measuring app usage and diagnosing crashes (Firebase Analytics / Crashlytics) | Consent |
| Unlocking Pushya Premium after a Google Play purchase | Contract |
| Replying to an email you send us | Consent (you chose to write to us) |

We do **not** use your data for advertising, profiling for resale, or automated decisions with
legal effects.

---

## 4. Where your data goes

### 4.1 On-device storage
Your birth details, charts, readings and chosen Panchang city are stored only on your device
(Android Jetpack DataStore / SharedPreferences). All astrological calculations, including the daily
Panchang, run on the device. Automatic cloud backup of app data is disabled.

### 4.2 Place name lookups
Birth-place and Panchang-city lookups use an offline GeoNames database bundled with the app. No
place queries are sent to external servers.

### 4.3 Google Firebase
- **Firebase Authentication** (Google LLC) — if you sign in, your phone number is processed to send
  and verify a one-time password, and an account identifier is created.
- **Firebase Analytics and Crashlytics** (Google LLC) — only after you consent, we collect app
  interaction events (including Google Play purchase events), device model, OS version and crash
  diagnostics. These never include your birth details. You can switch this off any time in
  **Settings**.
- **Firebase Remote Config, Installations and App Check** (Google LLC) — only after you consent,
  the app fetches configuration values. To do so Google receives a per-install identifier, device and
  app version details and your approximate location (country). App Check uses Google Play Integrity
  to confirm requests come from the genuine app.

Google's processing is governed by the [Firebase Privacy and Security
information](https://firebase.google.com/support/privacy) and [Google's Privacy
Policy](https://policies.google.com/privacy).

### 4.4 Payments and subscriptions
Pushya Premium is a Google Play subscription. Google processes the payment; the app only receives
a purchase confirmation from Google Play to unlock premium readings. You can cancel any time in
Google Play → Payments & subscriptions.

### 4.5 Share images and Kundli PDF
Share cards (images of a reading or your chart) and the Kundli PDF are created on your device and
contain the birth details and readings shown in them. They leave your device only when you choose
to share or save them, and they go only to the app or place you pick. We never receive them.

### 4.6 Ratings and reviews
If Google Play shows its in-app review prompt, your rating and review are sent to and handled by
Google Play under Google's terms. We only see what Google Play shows to developers.

### 4.7 AI astrologer chat (coming soon)
Live AI chat is not yet available. When it launches, your messages and a summary of your chart will
be sent to Google's Gemini model to generate replies. We will update this policy and ask for your
consent before that happens.

### 4.8 No advertising
We do not include advertising SDKs and we do not sell or share your data with advertisers.

---

## 5. What we do NOT do

- We do **not** sell, rent, or trade your personal data.
- We do **not** share your data with data brokers or advertisers.
- We do **not** upload your birth details to our servers.

---

## 6. Data retention and deletion

| Data | Retained until |
|---|---|
| Birth profile, charts and readings (on-device) | You delete your account, clear the app's storage, or uninstall |
| Sign-in account (phone number, account ID) | You delete your account |
| Analytics events | Up to 14 months (Firebase default), then deleted |
| Crash reports | Up to 90 days (Crashlytics default), then deleted |
| Support emails | Up to 12 months after our last reply, then deleted |

**Delete your account in the app:** Profile → Delete account. This deletes your sign-in account and
all data stored on the device.

**Delete your account without the app:** email **kavinalmighty@gmail.com** from any address with
the subject "Delete my Pushya account" and the phone number you signed in with. We delete the
account and associated data within 30 days and confirm by email. See
[the account deletion page](delete-account.html).

---

## 7. Your rights under the DPDP Act, 2023

You have the right to information about and access to your data, to correction and erasure, to
grievance redressal, to nominate another person to exercise your rights, and to withdraw consent at
any time: turn off usage and crash reports in **Settings**. Core astrology features keep working
on-device.

**Grievance Officer / Data Protection Contact**
Dev Studio Works — kavinalmighty@gmail.com
Response time: within 30 days of receipt.

---

## 8. Children's privacy

Pushya is not directed at children under 18. We do not knowingly collect personal data from minors.
If you believe a minor has used the app, contact us and we will delete the data.

---

## 9. Changes to this policy

If we make material changes — especially to what data is collected or who it is shared with — we
will show an updated consent screen in the app and update the version and date above.

---

## 10. Contact

Dev Studio Works — **kavinalmighty@gmail.com**

You can also write to us from the app: **Profile → Help & feedback** opens your email app with a
message addressed to us. The message includes a short block of app and device details (app
version, device model, Android version, app language and whether Pushya Premium is active) to help
us fix problems; you can edit or delete it before sending. It never includes your account ID or
birth details. If you email us, we receive your email address, your message and anything you
attach. We use them only to reply to you and fix the problem, and keep them for up to 12 months.
