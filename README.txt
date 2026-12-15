NetHelper (DNS guard, accessibility version) - GitHub Actions build

BUILD
1. Upload everything in this zip to the ROOT of your GitHub repo (keep the .github folder at the root).
2. Repo > Actions > "Build APK" (runs on every push, or tap Run workflow).
3. When green: open the run > Artifacts > NetHelper-debug-apk > download, unzip, install app-debug.apk.

SETUP (one time, PC with adb)
  adb shell pm grant com.nethelper.dnsguard android.permission.WRITE_SECURE_SETTINGS
4. Open "Network Helper", enter the password, enter your NextDNS hostname (yourid.dns.nextdns.io), tap "Save and start".
5. The app turns its own accessibility service on. The status line should say "Guard service: on".
   If it says off, run on the PC:
     adb shell settings put secure enabled_accessibility_services com.nethelper.dnsguard/com.nethelper.dnsguard.GuardService
     adb shell settings put secure accessibility_enabled 1
6. Tap "Battery: allow background". Samsung: Settings > Battery > Background usage limits > Never sleeping apps > add Network Helper.
7. Close the app and swipe it out of recents.

USING THE PHONE AFTERWARDS
- Any Settings / uninstall screen that shows the name "Network Helper" sends the phone to the home screen. Use "Pause protection 10 min" in the app if the owner needs those screens.
- To remove the app: open it, unlock, tap Stop, then uninstall.
