<p align="center">
  <img src="docs/play-store-icon-512.png" alt="Siyot logo" width="128" height="128">
</p>

<h1 align="center">Siyot</h1>

<p align="center">
  A free Android camera that helps you frame better photos of people, live, as you shoot.
</p>

<p align="center">
  <img alt="Platform: Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin 2.3" src="https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="On-device only" src="https://img.shields.io/badge/privacy-on--device%20only-6B4F3A">
</p>

---

Siyot watches the camera preview, finds the person (or group) in it, and shows
you where they should be for the style of shot you picked. Guides turn from
"move" to "almost" to "good" as you get closer, so anyone holding the phone can
take the photo you actually wanted.

Everything runs on the phone. There's no account, no ads, no analytics, and the
camera feed never leaves the device.

## Features

**Guided framing**
- Live pose and face detection (ML Kit) with a target box that shows where the
  subject should sit, plus headroom, a level and a rule-of-thirds grid.
- Eight photo styles: Aesthetic Full-Body, Low Angle, Centered, Classic Portrait,
  Waist-Up, Close-Up, Scenic Wide and Top-Down (phone held flat, for food and flat lays).
- Three modes: **Guided** (one person), **Group** (frames everyone's faces) and
  **Minimal** (a clean camera with a subtle grid and horizon). Swipe to switch.
- High-contrast "halo" guides that stay visible on bright and busy scenes, with a
  one-time hint explaining what the colours mean.

**Looks**
- Built-in digicam filters: Digicam, Golden, Orange, Cool Cam and Mono.
- Siyot's own LUT looks: **Warm Film**, **Portrait** and **Dreamy**.
- Import your own `.cube` 3D LUTs (from Photoshop, DaVinci Resolve and others).
- One strength slider for every look. What you see in the preview is what's saved,
  including vignette and grain.

**Camera**
- Portrait and landscape layouts, 0.5x ultra-wide (on phones that expose it),
  pinch zoom, tap to focus.
- Front and back cameras, 3 s and 10 s self-timer, volume-key shutter.
- In-app gallery of the photos you took with Siyot.

**Free, with an optional tip jar**
- Every feature is free. Tips go through Google Play Billing and unlock nothing.

## How it works

Each preview frame goes through an analyzer that runs ML Kit pose detection (or
face detection in Group mode). The landmarks are smoothed over time, measured
against the chosen style's target (where the subject should be, how big, how much
headroom) and turned into a score and a hint. Compose draws the overlay on top of
the CameraX preview.

Looks are applied twice: live on the preview (a colour matrix layer, or an AGSL
shader for LUTs on Android 13+), and baked into the saved JPEG on the CPU with the
same maths. The EXIF orientation is preserved.

```
app/src/main/java/com/frame/app/
├── domain/      Pure Kotlin, unit tested: composition engines and scoring,
│                styles, filters, the .cube parser and LUT maths
├── platform/    Android side: CameraX, ML Kit, sensors, MediaStore,
│                filter rendering, DataStore, Play Billing
├── viewmodel/   Screen state
└── ui/          Jetpack Compose: camera, HUD, overlays, gallery, tip jar
```

The `domain` layer has no Android dependencies, which keeps the framing logic fast
to test.

## Tech stack

| | |
|---|---|
| Language | Kotlin 2.3 |
| UI | Jetpack Compose, Material 3 |
| Camera | CameraX 1.3 |
| Vision | ML Kit Pose Detection, ML Kit Face Detection (on-device) |
| Storage | MediaStore (photos), DataStore (settings) |
| Payments | Google Play Billing 9 (tips only) |
| Build | Gradle 8.13, AGP 8.13, JDK 21 toolchain |
| SDK | min 26 (Android 8.0), target and compile 36 |

## Building

You'll need Android Studio (a recent stable release) or JDK 21 and the Android SDK.

```bash
git clone https://github.com/zipperson/gFPhotoApp.git
cd gFPhotoApp

# Run the unit tests
./gradlew testDebugUnitTest

# Build and install a debug build on a connected phone
./gradlew installDebug
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

A camera is required, so use a real phone rather than an emulator for anything
beyond the UI. The tip jar only lists products when the app is installed from a
Google Play testing track.

### Release builds

Release signing reads a `keystore.properties` file in the repo root:

```properties
storeFile=app/release.jks
storePassword=...
keyAlias=siyot
keyPassword=...
```

Both that file and the keystore are gitignored. Without them the release build is
simply unsigned. Then:

```bash
./gradlew bundleRelease
```

## Importing a `.cube` look

1. Export a 3D LUT as `.cube` from your editor (Photoshop: *File → Export →
   Color Lookup Tables*; DaVinci Resolve: right-click a clip, *Generate LUT →
   33 Point Cube*), or use one you've downloaded.
2. Copy it to your phone.
3. In Siyot, open the filter strip and tap **Import .cube**.

Sizes 2 to 65 are supported. Imported looks preview live on Android 13 and newer.
On older versions the saved photo still gets the look. Only import LUTs you're
allowed to use.

## Privacy

- The camera picture is analysed on the phone and never uploaded.
- Photos are saved to `Pictures/Siyot` on your phone. Nothing is copied anywhere else.
- No account, sign-in, ads or analytics. The only permission is the camera, plus
  storage on Android 8 and 9.
- Tips are processed by Google Play. Siyot never sees payment details.

## Status

Siyot is being prepared for its first Google Play release. See
[`docs/PLAY_LAUNCH_CHECKLIST.md`](docs/PLAY_LAUNCH_CHECKLIST.md).

## License

No license has been chosen yet, so all rights are reserved for now. Please open an
issue before reusing the code.
