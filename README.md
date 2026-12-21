# Desktop 11 - Cloud Desktop (Android)

## Build the APK on GitHub
1. Upload this whole project to a GitHub repository (branch: main).
2. Actions tab -> "Build Android APK" -> Run workflow.
3. Download the "Desktop11-APK" artifact when the build finishes.

## One-time Termux setup (ON/OFF button support)
1. Install Termux from F-Droid or GitHub (not the Play Store version).
2. Copy termux/setup-termux.sh to your phone and run:  bash setup-termux.sh
3. Fully close Termux and open it again once.
4. Open Desktop 11 -> press "Turn ON Desktop" -> allow the
   "Run commands in Termux environment" permission.
5. In Android settings set Termux battery usage to "Unrestricted".

## Use a remote server instead
In app/src/main/java/com/desktop11/cloud/Config.kt set
USE_TERMUX_SERVER = false and DESKTOP_URL = "https://your-desktop-link".

Logos: see the /logo folder.
