NetHelper (DNS guard, accessibility + code lock) - GitHub Actions build

ONE-TIME: CREATE THE PARENT CODE SECRET (keep the repo PRIVATE)
1. In Termux:   head -c 20 /dev/urandom | base32
   Copy the 32-letter result. This is your secret.
2. GitHub repo > Settings > Secrets and variables > Actions > New repository secret
   Name: TOTP_SECRET     Value: the secret
3. In an authenticator app (Aegis, 2FAS, Ente Auth, FreeOTP) add an entry MANUALLY:
   secret = the same secret, Time-based, SHA1, 6 digits, period 60 seconds.
   (Google Authenticator ignores custom periods, so it will not match.)
4. Save the secret somewhere safe. It cannot be recovered from the app.

BUILD
5. Upload everything in this zip to the ROOT of the repo (keep the .github folder at the root).
6. Repo > Actions > "Build APK" > when green, download artifact NetHelper-debug-apk, unzip, install app-debug.apk.

SETUP (adb)
  adb shell pm grant com.nethelper.dnsguard android.permission.WRITE_SECURE_SETTINGS
7. Open "Network Helper", enter the app password, enter the NextDNS hostname, tap "Save and start".
8. Status should say: Guard service: on, Code lock: on.
9. Tap "Battery: allow background". Samsung: Settings > Battery > Background usage limits > Never sleeping apps > add Network Helper.

USING THE PHONE AFTERWARDS
- Settings screens that show "Network Helper" (and, in English, the Accessibility installed-apps list and Device admin apps) show a full-screen code prompt. Correct code = protection paused 10 minutes. 5 wrong codes = locked 5 minutes. There is no reset option.
- To remove the app: adb uninstall com.nethelper.dnsguard always works, or open the app, unlock, Stop, then uninstall.

NOTIFICATION BLOCK
- The app also turns on its own notification listener and removes the Android system's "Private DNS ... cannot be accessed" message. It only looks at notifications from the Android system itself (English text only).
- Status line shows "Notification block: on". If it says off, run on the PC:
    adb shell cmd notification allow_listener com.nethelper.dnsguard/com.nethelper.dnsguard.NotifBlocker
