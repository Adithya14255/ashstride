# Astride

A step and streak app for Android: every day you reach your goal, your star grows. Everything stays on the phone; there is no account and no internet access.

# Building and installing

## Get the APK (no Android Studio needed)
1. Open the **Actions** tab, pick "Build APK" and press **Run workflow** (it also runs on every push to main).
2. When it finishes, open the run and download **ashstride-apk**. Unzip it to get `app-release.apk`.
3. Send the APK to your phone and open it. Allow "Install unknown apps" for the app you opened it from when asked.

Every build uses the same signing key, so new APKs install over the old one and keep your data.

## Or build in Android Studio
Open this folder, let it sync (JDK 17), run the `app` configuration.

## Tests
`gradle :app:testDebugUnitTest` runs the rules and the real screens on a simulated phone. `PROJECT_STATE.md` tells how the app is built, `SPEC.md` what it should do.
