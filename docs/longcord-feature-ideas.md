# Feature ideas from Longcord

> Status: items 1 to 10 shipped in Hop 2.3 (missed calls, filters, notifications from apps, multiple chats, dual-SIM label, code line, health alerts, phone-maker setup help, Urdu and Arabic, privacy page).

Source: a scan of longcord.app on 27 December 2026 (home page, Privacy, Terms and Delete your data; the site has no features, pricing, FAQ, docs or changelog pages).

## What Longcord is

Longcord turns a spare Android phone holding your SIM into a "main phone" and shares its calls and texts with your other devices: Android phones, iPhone, iPad and Windows PCs. A family can share one number like a landline. It is free with no ads, works without an account, and needs an app on both ends.

## How it differs from Hop

Hop solves a narrower problem with a much lighter footprint:

| | Longcord | Hop |
| --- | --- | --- |
| Receiving end | Longcord app on every device | Any WhatsApp chat, no app needed |
| Calls | Rings and answers on other devices | Not handled |
| Server | Relay service, optional cloud account | None; Hop has no internet permission at all |
| Platforms | Android main phone; Android, iOS, iPadOS, Windows receivers | Android only |
| Two-way | Reply to texts and chats from other phones | One-way |

Hop's selling points (no second app, no server, no account) are worth keeping. Every idea below is judged by whether it fits that model.

## Features worth adding

Ranked by value against effort. Effort assumes the current code base.

### 1. Code highlighting for one-time codes (high value, small effort)

Longcord makes OTP codes easy to copy on the other phone. Hop could detect a code in the SMS (4 to 8 digits near words like "code", "OTP", "PIN", "verification") and put it on its own first line, for example `🔑 482913` and then the full text. WhatsApp turns a lone number into something you can long-press and copy.

- Where: `MessageQueue.add` in `Storage.kt` builds the message text.
- Also show the code in the history row on the home screen.

### 2. Sender and keyword filters (high value, medium effort)

Longcord lets you choose which apps feed into Texts, each with its own switch. Hop's equivalent is choosing which SMS get forwarded:

- Modes: **Everything** (today's behaviour), **Only codes**, **Only these senders**, **Everything except these senders**.
- Keyword rules ("forward if the text contains *debited*").
- Where: a check in `SmsReceiver` before queueing, and a new Filters screen in settings. Filtered texts can still appear in history as "Skipped by filter" so nothing seems lost.

### 3. Forward notifications from chosen apps (high value, medium effort)

Longcord's *Apps in Texts* section passes on new messages from WhatsApp, Telegram, Signal, banking and shopping apps. The useful part for Hop is the reverse direction: bank apps, delivery apps and authenticator pushes that never arrive by SMS. A `NotificationListenerService` would pass the title and text of notifications from apps the user ticks to the same WhatsApp chat.

- New permission: notification access (a settings toggle, like Accessibility). It needs a row in the setup checklist.
- Skip WhatsApp's own notifications to avoid loops.
- History rows label the source app, as Longcord does.

### 4. Phone health alerts (medium value, small effort)

Longcord tells your other phones the main phone's battery level and warns when it goes off. Hop can send a short WhatsApp message when:

- the battery drops below 15% (`ACTION_BATTERY_LOW`),
- the phone is plugged out while the level is low,
- auto-send has been switched off by the system (MIUI and ColorOS do this after updates). This one has to go through the fallback notification, since Hop can't send without Accessibility.

A daily "Hop is still running" message at a set time is a simple optional heartbeat for phones left in a drawer.

### 5. Dual-SIM label (medium value, small effort)

Longcord's main phone brings both numbers. Hop can read the SIM slot from the SMS intent (`subscription` extra, `SubscriptionManager`) and prefix the message with the SIM name, for example "SMS to Jazz (SIM 2) from 8558". Only shown on phones with two active SIMs.

### 6. Missed call alerts (medium value, medium effort; policy risk)

Hop can't forward calls, but it can say "Missed call from +92 300 …" in WhatsApp. This needs `READ_PHONE_STATE` and `READ_CALL_LOG`, which are restricted on Google Play in the same way as SMS. Since Hop is already distributed as an APK, the risk is a longer permission list, not store rejection. Make it opt-in.

### 7. More than one recipient (medium value, medium effort)

Longcord's family angle is one number reaching several people. Hop could send each text to up to three chats in turn. Sending to a **WhatsApp group** isn't possible through `api.whatsapp.com` links; it would need the Accessibility service to search the group by name, which is fragile. Start with individual numbers only.

### 8. Phone-maker setup checks (medium value, small effort)

Longcord checks during setup whether the phone maker blocks what it needs. Hop already handles Xiaomi's background pop-up permission. Testing on the Oppo (ColorOS 12) showed `adb` can't grant runtime permissions there, and ColorOS has its own auto-launch and background settings. Add the same kind of guidance for:

- ColorOS / realme UI: Auto launch, Allow background activity.
- Samsung One UI: Never sleeping apps.
- Vivo / iQOO: Background power consumption.

### 9. Languages (medium value, medium effort)

Longcord ships setup guides in Urdu, Arabic, French and Turkish. Translating Hop's strings to Urdu and Arabic would suit the same audience. Needs right-to-left checks for Arabic and Urdu in the Compose layouts and the relay graphic.

### 10. Clear privacy and data pages (small effort, needed for any public listing)

Longcord publishes Privacy, Terms and Delete-your-data pages in plain words. Hop's story is simpler and stronger: no server, no account, no internet permission, history stays on the phone (last 50 forwards). The new landing page includes that summary. A short standalone privacy page is still needed before listing Hop anywhere public.

## Not a fit for Hop

| Longcord feature | Why not |
| --- | --- |
| Answering calls on other devices | Needs a second app and a call relay. That would make Hop a different product. |
| Apps for iPhone, iPad, Windows | Hop's receiving end is WhatsApp itself, which already runs everywhere. |
| QR pairing, Bluetooth link, connected-phone list | There is nothing to pair: the recipient is a WhatsApp number. |
| Cloud account to keep history | Would need a server and the internet permission, which breaks the no-server promise. A local export (share history as a text file) covers the need. |
| Replying to texts from the other phone (two-way) | Needs `SEND_SMS` and reading incoming WhatsApp replies. Possible later, but it doubles the permission list and the ways things can go wrong. |
| Watching a child's phone | Forwarding someone else's texts raises consent issues. Hop's copy should keep saying it is for your own phone. |
| Over-the-air screen updates, session replay | Both need network access and send data off the phone. |

## Suggested order

1. Code highlighting and dual-SIM label (one release, both small).
2. Sender and keyword filters.
3. Phone health alerts and phone-maker setup checks.
4. Notification forwarding from chosen apps.
5. Languages, then multiple recipients and missed call alerts as opt-ins.
