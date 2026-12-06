# My Home 3D — Offline Android starter

A native Kotlin Android Studio project for a guided, offline room-capture workflow.

## Included in this starter build

- Native Android app home screen with offline-first messaging.
- Import a hand-drawn 2D floor-plan image from device storage.
- Select predefined rooms and add custom rooms.
- Guided capture checklist: left wall, right wall, front wall, back wall, floor and ceiling.
- Launches the phone's camera for a local reference photo for each selected surface.
- Saves room list, capture status, dimensions and photo paths locally using SharedPreferences / app storage.
- Enter measured width, length and height in metres.
- Generate a simple dimension-based room box as an OBJ file and view an isometric preview.
- No internet permission, cloud service, login, analytics or AI API.

## Important scope / accuracy note

This is a working offline **guided capture + dimension-based 3D room prototype**, not yet an automatic photogrammetry / LiDAR reconstruction product. The six camera photos are saved as reference captures; this version does not infer exact wall geometry, openings, furniture, or scale from those photos. The generated OBJ is a rectangular room shell based on dimensions entered by the user. The combined-home screen is currently a room summary and does not automatically register rooms against the uploaded floor-plan image.

For automatic 3D reconstruction, integrate ARCore motion tracking and its Depth API, accumulate depth points in a common coordinate frame, filter/mesh the point cloud, detect planar surfaces, and register each room against the floor-plan coordinate system. ARCore Depth is not supported on every ARCore-capable Android phone, so the app must check device support at runtime. Google's documentation explains that depth must be enabled and that only a subset of devices supports it: https://developers.google.com/ar/develop/java/depth/raw-depth

## Open in Android Studio

1. Extract the ZIP.
2. Open the `MyHome3D` folder in Android Studio (Giraffe or newer recommended).
3. Allow Gradle sync. Android Studio will download Android Gradle Plugin / Kotlin plugin dependencies; internet is needed for this one-time development setup, not by the installed app's features.
4. Connect an Android phone, enable Developer options and USB debugging.
5. Press **Run**.

## Build APK

From Android Studio: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

Or from a terminal with Android SDK + JDK 17 and Gradle 8.9 installed:

```bash
gradle assembleDebug
```

(The included launcher is a convenience shim; Android Studio project import is the recommended route.)

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub

Create a new empty GitHub repository, then from this folder run:

```bash
git init
git add .
git commit -m "Initial My Home 3D Android project"
git branch -M main
git remote add origin https://github.com/YOUR-USERNAME/YOUR-REPOSITORY.git
git push -u origin main
```

## Project details

- Application ID: `com.myhome3d.app`
- Min Android: API 24 (Android 7.0)
- Compile SDK: 35
- Kotlin / Android Gradle Plugin: Kotlin 2.0.21 / AGP 8.7.3
- Runtime network permission: none
