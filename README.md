# SMS → WhatsApp Forwarder

An Android app that forwards every incoming SMS to one fixed WhatsApp number. It sends from **your own WhatsApp app** on the phone. No WhatsApp Business API or server is used.

## How it works

1. `SmsReceiver` catches each incoming SMS (multi-part messages are joined) and adds it to a persistent queue.
2. **Auto-send:** if the Accessibility service is on and the phone is unlocked, the service opens the recipient's chat with the text filled in (`api.whatsapp.com/send?phone=…&text=…`). It checks that the message box holds that text, taps **Send**, confirms the box emptied, then leaves WhatsApp.
3. **One-tap fallback:** a notification "Tap to forward SMS to WhatsApp" is shown when:
   - the phone is locked (the message also goes out automatically on unlock, and the notification is then cleared),
   - the Accessibility service is off, or
   - WhatsApp doesn't show a Send button within 15 s (for example after a WhatsApp UI update).

   Tapping the notification opens the chat with the message ready. If the service is on, it taps Send for you.

## Build

Needs JDK 17 and the Android SDK (compileSdk 36).

```
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Install it with `adb install -r app/build/outputs/apk/debug/app-debug.apk`, or copy it to the phone.

## Phone setup

1. Open the app. Enter the recipient's number with country code, digits only (e.g. `923001234567`). Choose WhatsApp or WhatsApp Business, then tap **Save**.
2. Tap **Grant SMS + notification permissions**.
3. Tap **Turn on auto-send** and enable "SMS → WhatsApp auto-send".
   - If the switch is greyed out ("Restricted setting", Android 13+ for sideloaded apps): go to **Settings → Apps → SMS → WhatsApp → ⋮ → Allow restricted settings**, then try again.
4. Tap **Send test message** to check it end-to-end.
5. Recommended: set the app's battery usage to **Unrestricted**, so the system doesn't stop the Accessibility service.

## Limitations

- It can't send while the phone is locked with a PIN, pattern or biometric. Messages wait in the queue and go out on unlock.
- Each send briefly takes over the screen (about 1–2 s).
- It relies on WhatsApp's view IDs `id/send` and `id/entry`, with a content-description "Send" fallback. A WhatsApp update could break this; affected messages fall back to the notification.
- Automating WhatsApp goes against its Terms of Service. Keep the volume low.
- The SMS permission means this can't go on the Play Store. Sideload only.
- Forwarding moves OTPs and 2FA codes off the phone. Keep that in mind.
