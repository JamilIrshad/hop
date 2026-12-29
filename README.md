<p align="center">
  <img src="docs/icon.png" width="96" alt="Hop app icon" />
</p>

<h1 align="center">Hop</h1>

<p align="center">
  Your texts, delivered to WhatsApp.<br/>
  Hop forwards every SMS your Android phone receives to one WhatsApp chat, sent from your own WhatsApp.
</p>

<p align="center">
  <a href="../../releases/latest"><b>Download the latest APK</b></a> &nbsp;·&nbsp; <a href="https://jamilirshad.github.io/hop/">Website</a> &nbsp;·&nbsp; <a href="https://jamilirshad.github.io/hop/privacy.html">Privacy</a>
</p>

<p align="center">
  <img src="docs/screenshots/home.png" width="200" alt="Home screen: forwarding is on, with recent forwards" />
  &nbsp;
  <img src="docs/screenshots/settings.png" width="200" alt="Settings: chats to send to and filters" />
  &nbsp;
  <img src="docs/screenshots/home-dark.png" width="200" alt="Home screen in dark theme" />
  &nbsp;
  <img src="docs/screenshots/urdu.png" width="200" alt="Home screen in Urdu" />
</p>

---

## Why Hop

Some texts only ever arrive by SMS: delivery updates, bank alerts, appointment reminders. If you live in WhatsApp, or the SIM sits in a phone you don't carry, those texts are easy to miss. Hop sends each one on to a WhatsApp chat of your choice the moment it arrives, so they show up where you already look.

- **No servers, no accounts.** Hop uses the WhatsApp app already on the phone. Nothing passes through a third party.
- **Hands-free.** Hop opens the chat, fills in the text and taps Send for you.
- **Never loses a text.** If it can't send right away (the phone is locked, say), the text waits and goes out on unlock. You can also send it yourself with one tap from a notification.
- **Tells you what happened.** Every forward is listed with its outcome: sent automatically, waiting for unlock, needs your tap, or skipped by your filter.

### More than texts

All optional, in Settings:

- **Codes on their own line.** A one-time code in a text goes first, as `🔑 482913`, so it's easy to spot and copy.
- **Filters.** Forward every text, only texts with a code, only certain senders, or everyone except certain senders, optionally narrowed by keywords.
- **Up to three chats.** Each text goes to every number, one after another.
- **Notifications from apps.** Pick bank, delivery or shopping apps and their notifications are forwarded like texts. Android 15 and newer hide some sensitive notifications (such as codes) from apps like Hop; those are skipped.
- **Missed calls.** Says who called while you were away.
- **Low battery and a daily check-in.** A message when the battery runs low, and an optional note around 9 am that the phone is still forwarding.
- **Dual SIM.** Says which SIM a text arrived on when both are in use.
- **English, Urdu and Arabic**, with right-to-left layouts.

## How it works

```
SMS arrives ──► Hop queues it ──► phone unlocked? ──yes──► opens the chat in WhatsApp,
                                        │                  checks the text, taps Send
                                        no
                                        ▼
                          "Tap to forward" notification;
                          sends by itself on unlock
```

1. Hop receives each incoming SMS (long messages sent in parts are joined) and saves it to a queue that survives restarts.
2. If the phone is unlocked, Hop opens the recipient's chat in WhatsApp with the text already typed. Its Accessibility service checks that the message box holds exactly that text, taps **Send**, confirms the box emptied, and returns you to where you were.
3. If the phone is locked, auto-send is off, or WhatsApp doesn't respond within a few seconds, Hop shows a **Tap to forward** notification instead. Nothing is dropped.

## Setup

The first launch walks you through it in four steps.

<p align="center">
  <img src="docs/screenshots/onboarding-welcome.png" width="200" alt="Welcome" />
  &nbsp;
  <img src="docs/screenshots/onboarding-number.png" width="200" alt="Choose where texts go" />
  &nbsp;
  <img src="docs/screenshots/onboarding-permissions.png" width="200" alt="Permission checklist that ticks itself off" />
  &nbsp;
  <img src="docs/screenshots/onboarding-test.png" width="200" alt="Send a test message" />
</p>

1. **Install.** Download `Hop-<version>.apk` from [Releases](../../releases/latest) and open it on the phone. Allow installs from your browser or file manager if asked.
2. **Choose where texts go.** Enter the WhatsApp number with country code (it can be your own) and pick WhatsApp or WhatsApp Business.
3. **Grant permissions.** Each item opens the right settings screen and ticks itself off when you come back:
   - **Read incoming texts**: required.
   - **Tap Send in WhatsApp for you**: turn on *Hop auto-send* under Accessibility. If the switch is greyed out ("Restricted setting"), open App info → ⋮ → **Allow restricted settings**, then try again.
   - **Open WhatsApp from the background** (Xiaomi, Redmi, POCO only): in App info → Other permissions, allow **Display pop-up windows while running in the background**.
   - **Show a tap-to-send notice**: used for the fallback notification.
   - **Keep running in the background** (recommended): stops battery saving from putting Hop to sleep.
   - **Let Hop run on this phone** (Oppo, realme, OnePlus, Samsung, Vivo, Huawei and Honor): these phones have their own battery managers. Hop explains which switch to change in App info.
   - Turning on app notifications or missed calls later adds a matching item here (notification access, call permissions).
4. **Send a test.** Hop sends a test message to the chat and shows you whether it worked.

If something is turned off later, the home screen shows a **Things to fix** panel with a button for each item.

## Good to know

- **Locked phones:** Android doesn't let apps act behind a PIN, pattern or fingerprint lock. Texts that arrive while locked go out as soon as you unlock.
- **Each send takes about a second of screen time:** you'll see WhatsApp open and close.
- **Security:** forwarding includes one-time codes and bank alerts. Only forward to a chat you control.
- **WhatsApp updates:** Hop finds WhatsApp's Send button by its view ID, with a fallback on its label. If an update changes that, texts fall back to the tap notification until Hop is updated.
- **WhatsApp's terms:** automating WhatsApp is against them. Hop sends only what your phone receives, to one chat, but keep volumes personal.
- **Not on the Play Store:** Google restricts SMS permissions to default SMS apps, so Hop is installed from the APK.
- **Turn off "Pause app activity if unused"** in App info. Otherwise Android may remove Hop's permissions after a few months.
- **Updating on Xiaomi:** installing a new version can switch auto-send off. Hop's home screen will show it under Things to fix.

## Build from source

Requirements: JDK 17 and the Android SDK (compileSdk 36).

```sh
./gradlew assembleRelease     # app/build/outputs/apk/release/app-release.apk
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest   # unit tests for codes and filters
adb install -r app/build/outputs/apk/release/app-release.apk
```

The release build is shrunk with R8. It is signed only when signing details are available (see below); otherwise Gradle produces `app-release-unsigned.apk`.

### Signing and releases

Every official Hop APK is signed with the same release key. Android only installs an update over an existing install when the keys match, so always download Hop from this repo's Releases. You can check an APK with `apksigner verify --print-certs Hop-<version>.apk`. The SHA-256 certificate digest must be:

```
ED:79:98:3E:EC:7A:33:2D:1E:D0:4F:17:DC:A2:04:D4:85:79:E9:23:73:C6:8B:D8:12:1F:8A:51:09:09:80:FA
```

- **Local builds:** copy `keystore.properties.example` to `keystore.properties` (git-ignored) and point it at the keystore.
- **Automatic releases:** pushing a tag such as `v2.3` runs `.github/workflows/release.yml`. It builds and signs the APK, then attaches it to that release. It reads the repository secrets `HOP_KEYSTORE_BASE64`, `HOP_KEYSTORE_PASSWORD`, `HOP_KEY_ALIAS` and `HOP_KEY_PASSWORD`.
- **Version 2.1** was signed with a development key. Moving from it to 2.2 or later needs a one-time uninstall first.

To check Xiaomi's background pop-up permission from a computer:

```sh
adb shell appops get com.forwarder.smswa 10021   # should print "allow"
adb shell appops set com.forwarder.smswa 10021 allow
```

To follow what the forwarder is doing:

```sh
adb logcat -s SmsToWa
```

### Project layout

| Path | What it does |
| --- | --- |
| `SmsReceiver.kt` | Receives incoming SMS and queues them |
| `ForwarderAccessibilityService.kt` | Opens the chat, checks the text, taps Send, handles lock and timeouts |
| `TapToSendActivity.kt`, `Notifier.kt` | The one-tap fallback notification |
| `Storage.kt` | Settings, the send queue, and the forward history |
| `Rules.kt` | Finding one-time codes, filters, and the message layout (unit tested in `app/src/test`) |
| `AppNotificationListener.kt` | Forwarding notifications from the apps you pick |
| `Health.kt` | Battery level and the daily check-in |
| `Setup.kt` | Permission checks and shortcuts to the right settings screens |
| `ui/` | Jetpack Compose UI: theme, onboarding, home screen, settings, relay animation |
| `res/values-ur`, `res/values-ar` | Urdu and Arabic translations |
| `site/` | The website, published to GitHub Pages by `.github/workflows/pages.yml` |

Built with Kotlin, Jetpack Compose and Material 3. Headings use [Bricolage Grotesque](https://fonts.google.com/specimen/Bricolage+Grotesque) (SIL Open Font License).

---

<sub>Hop is an independent project and is not affiliated with, endorsed by, or connected to WhatsApp or Meta.</sub>
