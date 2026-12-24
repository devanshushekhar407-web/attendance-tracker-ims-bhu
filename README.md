# Attendance Tracker Android project

This project wraps the current Attendance Tracker interface in an Android app and adds native scheduled notifications.

## Build from your phone (GitHub Actions)

1. Sign in to GitHub in your phone browser and create a **new public or private repository** named `attendance-tracker`.
2. Download and extract this ZIP on your phone.
3. Upload the **contents** of the extracted `AttendanceTrackerAndroid` folder to the root of the GitHub repository. Keep the `.github/workflows/build-apk.yml` path intact. GitHub's web upload can upload multiple files; if folder upload is awkward, use GitHub's web editor or the GitHub mobile app.
4. Open the repository's **Actions** tab. Allow Actions if prompted.
5. Choose **Build Attendance Tracker APK** and tap **Run workflow** (or wait for the first push build).
6. When the workflow finishes, open its run, scroll to **Artifacts**, and download `attendance-tracker-apk`.
7. Extract the downloaded artifact ZIP. Install `app-debug.apk` on your Android phone. Android may ask you to allow installs from your browser or file manager.

## App behavior

- Runs offline using a local WebView asset.
- Keeps the attendance interface, group selection, class types, thresholds, and local attendance data.
- Android background reminder alarm checks attendance daily at the selected time (default 7:00 AM).
- Notification permission is requested from inside the app.
- Reminder is re-scheduled after device restart.

## Important notification notes

- Android may deliver inexact alarms a little later than the selected time if exact-alarm access is not granted. The app uses exact alarms where Android allows them and falls back to battery-friendly inexact alarms.
- Allow notifications when prompted. Avoid force-stopping the app; Android may suppress scheduled work until it is opened again.
- The first installed build is a debug APK. It is fine for personal installation, but do not share it as a production release.

## Technical details

- Package: `com.attendancetracker.mbbs`
- Min Android: 6.0 (API 23)
- Target SDK: 35
