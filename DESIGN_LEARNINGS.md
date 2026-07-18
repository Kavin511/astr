# AstroTalk teardown → design learnings for Astr

Drove `com.astrotalk` on-device (browse-only; the money actions gate behind
phone+OTP login, so paid flows weren't entered). Captured: login, astrologer
home, login-wall-on-intent, Astromall (remedies). Below: the patterns worth
adopting, and where we must **diverge for honesty** (our personas are AI).

> IP note: we adopt **interaction patterns and information architecture**, not
> their assets, copy, logo, or brand color. Everything we ship is our own.

## Screen-by-screen patterns

**1. Login / Sign-up**
- Phone + country code (+91 default, India-first), OTP-based, "Login or Sign Up" unified.
- **"Skip"** to browse without an account — friction-free discovery.
- Terms/Privacy inline.

**2. Home = astrologer marketplace (the core screen)**
- Top: avatar + greeting, search, filter.
- **Category chips** (horizontal): All, New, Love, Education, … → filter the list.
- **Astrologer cards**, each with: avatar (+ offer ribbon), name, specialties
  (Vedic/Numerology/Tarot…), languages, experience, **rating + order count**
  (social proof), **₹/min price** (green), **online-status dot**, prominent **Chat** CTA.
- Bottom nav: **Home · Chat · Call · Remedies**.

**3. Login-wall on intent**
- Browsing is free; tapping **Chat** (a paid action) bounces to login.
- Capture the user at peak intent, not at the door.

**4. Remedies = Astromall (commerce)**
- Banner carousel; **trust-stats bar** (orders / rating / experts / in-session);
  category grid with imagery + "starts at ₹X" price anchors; cart + orders.

## Cross-cutting UX principles

- **One bold accent color** + clean white, rounded cards, heavy social proof.
- **Discovery-first, pay-later**: browse freely, gate the wallet action at intent.
- **Price transparency** everywhere (₹/min, starts-at).
- **Online status + counts** create urgency and trust.

## How Astr adopts this (with honest divergence)

| AstroTalk pattern | Astr adaptation |
|---|---|
| Astrologer marketplace list | List of **AI astrologer companions** — same card layout |
| Rating + "10k orders" + "Exp 9 yrs" | **Honest metadata only**: specialty, languages, style. NO fabricated orders/experience/human ratings — that's the deceptive pattern we already flagged as a Play-policy/legal risk in SCOPE.md |
| ₹/min per real astrologer | ₹/chat or coins for AI companions, shown upfront |
| Online-status dot | "Available now" (AI is always available — can still show it) |
| Chat gates behind login | Same: browse + **free kundli/match**, gate paid chat at intent |
| Bottom nav Home/Chat/Call/Remedies | **Home (companions) · Kundli · Match · Profile** — our free tools (kundli/match) are the discovery hook, not buried |
| Astromall commerce | Later: remedies/reports upsell |

**The honesty line:** we copy the *shape* (discovery cards, chips, bottom nav,
price transparency, pay-at-intent) but never the *deception* (fake human
astrologers, fabricated orders/experience). Same funnel, honest framing.

## Concrete redesign for our app (next build)

1. **Bottom navigation**: Home · Kundli · Match · Profile.
2. **Home**: category chips + a scrollable list of AI-companion cards (avatar,
   name, specialties, languages, "always available", ₹/chat, Chat CTA).
3. Keep the **validated Kundli & Match** screens as their own tabs (free hook).
4. **Chat CTA** → for now a "Chat — coming soon" sheet (chat backend is a later
   slice); wire the login/paywall gate when the backend lands.
5. Visual polish: one accent color, rounded cards, a trust/first-run banner.
