# Desktop 11 - Cloud Desktop (Android)

Build the APK on GitHub:
1. Upload this whole project to a GitHub repository (branch: main).
2. Open the Actions tab -> "Build Android APK" -> Run workflow.
3. Download the "Desktop11-APK" artifact when the build finishes.

Load your original cloud desktop:
Edit app/src/main/java/com/desktop11/cloud/Config.kt and set CLOUD_DESKTOP_URL.
Leave it empty to run the built-in Desktop 11 demo.

Logos: see the /logo folder (512, 1024, Play Store icon, foreground layer).
