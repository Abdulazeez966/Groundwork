# Groundwork

Do the groundwork before you build: Groundwork turns a rough idea into a one-page decision sheet and a build plan, then lists the gaps you still need to close. It works offline and keeps projects on the device.

## What is in here
| Folder | What it is |
|---|---|
| `web/groundwork.html` | The app itself. Both the phone and the laptop apps show this one file, so they always match. Edit this to change Groundwork. It also runs on its own in any browser. |
| `windows/` | The Windows app (Electron), like UltraCast's laptop app. `main.js` opens the window and handles saving files. |
| `android/` | The Android app (Kotlin). `MainActivity.kt` shows the page and lets it save files, copy text and use the Back button. |
| `brand/` | The Groundwork icon: your source image, and the tile cut just outside its grey border (`icon-16.png` to `icon-1024.png`, plus `icon.ico`). The 16, 24 and 32 px sizes are cropped tighter and sharpened so they stay clear on the taskbar. |
| `.github/workflows/` | Cloud builds: `android.yml` makes the APK, `windows.yml` makes the installer and the portable zip. |

## Getting the apps
- **On GitHub:** push this folder to a repository. Open the **Actions** tab, pick *Android APK* or *Windows installer*, wait for the green tick, then download the file under **Artifacts**. Each push that changes the app builds again by itself.
- **Windows from source:** in `windows/`, run `npm install`, then `npm start` to run it or `npm run dist` to build (`dist/` gets `Groundwork-Setup-1.0.0.exe` and a portable zip). On Windows this makes the installer too.
- **Android from source:** open the `android/` folder in Android Studio and press Run.

## Good to know
- Projects are kept inside each app on its own device. To move them between the browser, the laptop and the phone, use **Back up all projects** on one and **Import a file** on the other.
- On Android, Word files and backups save to **Downloads/Groundwork** (on Android 9 and older you choose where).
- The APK is signed with a fixed debug key (`android/app/debug.keystore`) so updates install over the old version. It is Android's standard throwaway key, not a secret; make a private key before any Play Store release.
- Version numbers: `windows/package.json` (`version`) and `android/app/build.gradle.kts` (`versionName`, and raise `versionCode` by 1 for each Android update).
