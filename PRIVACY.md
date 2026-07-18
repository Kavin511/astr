# AstroVeda Privacy Policy

> **DRAFT — For internal review only. This document must be reviewed by qualified legal counsel
> familiar with India's Digital Personal Data Protection Act, 2023 (DPDP Act) and Google Play
> Developer Programme Policies before the app is published to users.**

**Effective date:** [TO BE SET BEFORE LAUNCH]
**Version:** 0.1 (draft)

---

## 1. About this policy

AstroVeda ("we", "our", "the app") is an India-first Vedic-astrology app. This Privacy Policy
explains what personal data we collect, how we use it, who we share it with, and what rights you
have under the Digital Personal Data Protection Act, 2023 (DPDP Act) and other applicable laws.

By tapping **Agree & continue** on the consent screen you acknowledge that you have read and
understood this policy. You may withdraw consent at any time by clearing the app's data or
uninstalling it (see Section 6).

---

## 2. What data we collect

| Data element | Optional / Required | Why we need it |
|---|---|---|
| Name or display name | Optional | Personalising greetings in the app |
| Birth date | Required | Computing the natal Kundli (birth chart) |
| Birth time | Required | Computing house cusps and ascendant |
| Birth place (city / coordinates) | Required | Localising the chart to the correct time zone and geographic position |
| Chat messages you type | Required for chat feature | Generating AI-powered astrological guidance |

We do **not** collect your phone number, government identity numbers, financial information,
health data, or precise real-time location.

---

## 3. How we use your data

| Purpose | Legal basis (DPDP Act) |
|---|---|
| Computing your natal Kundli on-device | Consent |
| Sending birth details, chart summary, and chat messages to Google's Gemini AI model (via Firebase AI Logic) to generate astrological readings and replies | Consent |
| Displaying your chart and readings within the app | Consent |

We do **not** use your data for advertising profiling, automated decision-making with legal
effects, or any purpose not listed above.

---

## 4. Where your data goes

### 4.1 On-device storage

Birth date, time, place, and chart results are stored locally on your device using Android
SharedPreferences and/or Jetpack DataStore. This data never leaves your device except as
described in Section 4.2.

### 4.2 Google Firebase and Gemini (AI inference)

When you request a chart reading or send a chat message, we transmit the following to
**Google LLC** via **Firebase AI Logic**:

- Your birth date, time, and place (to provide astrological context)
- A summary of the computed chart positions
- The text of your chat message

This data is processed by **Google Gemini**, Google's large-language-model service. Google's use
of this data is governed by the
[Google Cloud Privacy Notice](https://cloud.google.com/terms/cloud-privacy-notice) and the
[Firebase Terms of Service](https://firebase.google.com/terms). We do not enable optional data
sharing or model-training features for user-submitted content.

### 4.3 Place name lookups

City and place name lookups are resolved **entirely on-device** using an offline GeoNames
database bundled with the app. No place queries are sent to external servers.

### 4.4 No other third parties

We do not integrate analytics SDKs (e.g. Firebase Analytics, Crashlytics) in a way that
transmits personal data, and we do not embed advertising SDKs. If this changes before launch,
this policy will be updated and re-consent obtained.

---

## 5. What we do NOT do

- We do **not** sell, rent, or trade your personal data to any third party.
- We do **not** share your data with data brokers.
- We do **not** use your birth details or chat history for advertising targeting.
- We do **not** build profiles about you for commercial resale.

---

## 6. Data retention and deletion

| Data | Retained until |
|---|---|
| Birth profile and chart data (on-device) | You clear the app's storage or uninstall the app |
| Consent flag (on-device) | You clear the app's storage or uninstall the app |
| Data sent to Google Gemini | Subject to Google's own retention policy; we do not retain a server-side copy |

You can delete all locally stored data at any time via **Android Settings → Apps → AstroVeda →
Clear data**. Uninstalling the app has the same effect.

We do not currently offer a cloud-account or server-side data store. If we introduce one in a
future version, we will update this policy, obtain fresh consent, and provide an in-app deletion
flow.

---

## 7. Your rights under the DPDP Act, 2023

As a data principal under India's Digital Personal Data Protection Act, 2023, you have the
following rights:

- **Right to information (Section 11):** Know what personal data we hold and how it is processed.
- **Right of access (Section 11):** Obtain a summary of the personal data we process.
- **Right to correction and erasure (Section 12):** Request correction of inaccurate data or
  erasure of data we no longer need. Because all data is stored locally, you exercise this right
  by editing your profile or clearing the app's data (see Section 6).
- **Right to grievance redressal (Section 13):** Raise a complaint with us and expect a response
  within a reasonable time.
- **Right to nominate (Section 14):** Nominate another individual to exercise these rights on
  your behalf in the event of your death or incapacity.
- **Right to withdraw consent (Section 6(4)):** Withdraw your consent at any time. Withdrawal
  does not affect the lawfulness of processing before withdrawal. Withdrawing consent will mean
  the app's AI features no longer function.

To exercise any of these rights, or to raise a grievance, contact us at:

> **Grievance Officer / Data Protection Contact**
> Email: **[CONTACT EMAIL — TO BE FILLED BEFORE LAUNCH]**
> Response time: within 30 days of receipt

---

## 8. Children's privacy

AstroVeda is not directed at children under 18 years of age. We do not knowingly collect personal
data from minors. If you believe a minor has submitted data to the app, please contact us at the
address in Section 7 and we will take steps to delete it.

---

## 9. Changes to this policy

If we make material changes to this policy — particularly changes that affect what data is
collected or who it is shared with — we will display an updated consent screen before you
continue using the app. The version number and effective date at the top of this document will
be updated on each change.

---

## 10. Contact

For questions about this policy or your data, email:
**[CONTACT EMAIL — TO BE FILLED BEFORE LAUNCH]**

---

*This is a draft document prepared for internal review. It is not a final legal instrument.
Have it reviewed by a lawyer before publishing to end users.*
