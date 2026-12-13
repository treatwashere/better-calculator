# Better Calculator — iPhone & Android

A native calculator in the style of the modern iOS Calculator, in two versions with the same features:

- **iPhone:** SwiftUI, in [`iOSApp/`](iOSApp). See *Run it* and *Make an IPA* below.
- **Android:** Kotlin + Jetpack Compose, in [`AndroidApp/`](AndroidApp). See *Android* below.

## Features

- **Edge-to-edge layout** that respects the Dynamic Island, notch and home indicator, and fits every iPhone from SE to Pro Max.
- **Light & Dark mode.** Follows the system setting, or you can force it from the top-right menu (*Appearance*) or from Settings (*Dark Mode* toggle and System / Light / Dark picker).
  - Dark: `#000000` background, `#2B2B2E` number keys, `#5C5C5F` function keys, `#FF9F0A` operator keys.
  - Light: `#F2F2F7` background, white number keys with a soft shadow, `#D1D1D6` function keys, `#FF9F0A` operator keys.
- **Native haptics** (`UIImpactFeedbackGenerator`, selection and notification feedback), which you can turn off in Settings.
- **Top controls:** a frosted History button on the left, and a frosted calculator menu on the right with a checkmark next to the active mode (Basic, Scientific, Maths Notes, Convert), plus Appearance and Settings & Info.
- **Basic:** a 4 × 5 round keypad with press scaling, a large thin display that shrinks as digits grow, a muted expression preview, swipe-to-delete on the display, operator highlighting, correct operator precedence, repeat-equals and iOS-style `%`.
- **Scientific:** five rows of capsule keys above the keypad: brackets, memory (`mc m+ m- mr`), `2nd` alternates (inverse trig, `yˣ`, `2ˣ`, `logᵧ`, `log₂`), powers, roots, logs, `x!`, trig and hyperbolic functions, `e`, `EE`, `π`, `Rand`, and a Rad/Deg toggle that shows a small **Rad** label on the display.
- **Convert:** two rows split by a divider, with an orange `↑↓` swap button. Covers currencies (22 of them, with live rates from open.er-api.com cached on the device and built-in fallback rates when offline), Length, Weight and Temperature. The keypad drives the input, so you can type sums too.
- **Maths Notes:** a header with the note count, a notes list, a bottom search bar with on-device voice search, and a compose button. In the editor, type any sum ending in `=` (for example `500 × 10 =`) and the answer `5,000` appears in orange and stays live as you edit. Percentages, brackets, `√`, `^`, `π`, trig functions and labelled lines such as `Rent: 1,850 ÷ 3 =` all work. A maths-symbol bar sits above the keyboard.
- **History sheet:** a frosted, draggable sheet (`.medium` / `.large`) grouped into Today, Yesterday, Previous 7 Days, Previous 30 Days, then by month. Tap a row to load it back into the calculator. **Edit** shows selection circles, an orange ✓ and a **Clear All** pill (which becomes **Delete (n)** when rows are selected).
- **Persistent local storage:** history and notes are saved as JSON in Application Support. Settings and converter choices are saved in `UserDefaults`.
- **"Web & Desktop Apps Coming Soon" banner** in Settings and at the bottom of Maths Notes.

## Requirements

- Xcode 16 or later
- iOS 17.0 or later (iPhone, portrait)

## Run it

Everything for the app lives in the `iOSApp/` folder.

1. Open `iOSApp/BetterCalculator.xcodeproj` in Xcode.
2. Select the **BetterCalculator** scheme and an iPhone simulator or device.
3. To run on a device, choose your team under *Signing & Capabilities*. You may also need to change the bundle identifier (`com.bettercalculator.app`).
4. Press **⌘R**.

The project uses Xcode 16 synchronized folders, so new files you add under `BetterCalculator/` are picked up automatically. To regenerate the project with XcodeGen instead, run `xcodegen` with the included `project.yml`.

## Make an IPA

**Ready-made IPA:** [`iOSApp/BetterCalculator.ipa`](iOSApp/BetterCalculator.ipa). Open it on GitHub and choose **Download raw file**.

**Without a Mac (GitHub Actions):** every push that changes `iOSApp/` runs the *Build iOS IPA* workflow on a macOS runner. The workflow rebuilds `iOSApp/BetterCalculator.ipa` and commits it back to the branch. You can also start it by hand from the repository's **Actions** tab (*Run workflow*). Each run also attaches the IPA as the **BetterCalculator-ipa** artifact. The IPA is unsigned, so install it with a sideloading tool such as AltStore or Sideloadly, which signs it with your Apple ID.

**On a Mac:**

```bash
cd iOSApp
./build-ipa.sh                               # unsigned IPA, for sideloading
TEAM_ID=ABCDE12345 ./build-ipa.sh --signed   # signed IPA (needs an Apple Developer team)
```

The IPA is written to `iOSApp/build/BetterCalculator.ipa`. For signed builds, change `method` in `iOSApp/ExportOptions.plist` to `ad-hoc` or `app-store-connect` as needed.

## Structure

```
iOSApp/
├── BetterCalculator.xcodeproj          Xcode project (shared scheme included)
├── build-ipa.sh                        IPA build script
├── ExportOptions.plist                 Export settings for signed IPAs
└── BetterCalculator/
    ├── App/BetterCalculatorApp.swift   App entry, environment, appearance override
    ├── Models/                         Calculator engine, notes maths, converter, storage
    ├── Utilities/                      Formatting, maths helpers, theme, haptics, speech
    ├── Views/                          Content, keypads, display, sheets, notes, convert
    └── Assets.xcassets                 App icon (light + dark), orange accent
```

## Android

The Android app in `AndroidApp/` is a Kotlin + Jetpack Compose port of the iPhone app. It has the same four modes, the same colours, light/dark toggle, history sheet, Maths Notes and coming-soon banner, using Android's own haptics, voice input and bottom sheets. It needs Android 8.0 (API 26) or later.

**Ready-made APK:** [`AndroidApp/BetterCalculator.apk`](AndroidApp/BetterCalculator.apk). Open it on GitHub, choose **Download raw file**, then open it on your phone and allow installing from that source.

**Without Android Studio (GitHub Actions):** every push that changes `AndroidApp/` runs the *Build Android APK* workflow. It runs the unit tests, builds a release APK, and commits it back to the branch as `AndroidApp/BetterCalculator.apk`. Each run also attaches the APK as the **BetterCalculator-apk** artifact.

**With Android Studio:** open the `AndroidApp` folder and press **Run**. From a terminal, run:

```bash
cd AndroidApp
./gradlew assembleRelease      # → app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest    # calculator, notes, converter and history tests
```

APKs are signed with `app/sideload.keystore`, which is committed to the repo, so every build installs as an update over the last one. Anyone with the repo can sign with that key. Before publishing on Google Play, create your own private key and change `signingConfigs` in `app/build.gradle.kts`.

```
AndroidApp/app/src/main/java/com/bettercalculator/app/
├── MainActivity.kt          Edge-to-edge activity, light/dark system bars
├── logic/                   Calculator engine, notes parser, converter, history grouping (pure Kotlin)
├── data/                    Settings, saved history & notes, live rates, ViewModel
└── ui/                      Keypads, display, sheets, notes, convert, theme & haptics
```
