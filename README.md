# ApnoFix — Village Electric & Plumbing Booking App

ApnoFix connects village households with local electricians and plumbers, featuring live worker availability, transparent visit charges, neighbor reviews, new customer welcome offers, and an Owner Dashboard.

## Build APK on GitHub (No Android Studio Needed)

1. Export or push this project to your GitHub repository (`main` or `master` branch).
2. Open your repository on GitHub and click the **Actions** tab.
3. Select **Build ApnoFix Android APK** (it starts automatically on push, or click **Run workflow**).
4. Once finished, scroll down to **Artifacts** and download **ApnoFix-debug-apk**.
5. Unzip the downloaded file on your Android phone and tap `app-debug.apk` to install (enable *Install unknown apps* when prompted).

> **Note on Google Sign-In for CI-built APKs:** If you sign the APK with a different keystore on GitHub Actions, copy its SHA-1 fingerprint from the workflow log or `keytool -list -v -keystore debug.keystore` and add it in Firebase Console → Project Settings → Your Android App (`com.aistudio.apnofix.vrmkqp`), then download the updated `app/google-services.json`.
