# Just Auto Brightness

[![Build APK](https://github.com/fstancu/just-auto-brightness/actions/workflows/build.yml/badge.svg)](https://github.com/fstancu/just-auto-brightness/actions/workflows/build.yml)

**Just Auto Brightness** is a small Android app that adjusts screen brightness from the device's ambient light sensor. It uses a configurable lux-to-brightness curve, so it works predictably across different rooms and lighting conditions without AI, machine learning, or cloud services.

## Features

- Reads the ambient light sensor while the phone's screen is on
- Converts ambient light into a brightness value from 1 to 255
- Uses a custom, editable `lux:brightness` curve
- Interpolates between configured curve points
- Reacts quickly when the environment becomes brighter
- Delays dimming for two seconds to avoid rapid flickering in changing light
- Applies a small hysteresis threshold before changing brightness
- Runs as a foreground service with a persistent notification
- Restarts automatically after boot when the required permission is granted
- Stores all settings locally on the device

## Requirements

- Android 8.0 (API 26) or newer
- A device with an ambient light sensor
- Android Studio or JDK 17 for local builds
- Permission to modify system settings
- Notification permission on Android 13 or newer

The app requires a physical light sensor. Devices without `Sensor.TYPE_LIGHT` cannot operate normally.

## Installation

### Download a built APK

Download the latest debug APK from the [Build APK GitHub Actions workflow](https://github.com/fstancu/just-auto-brightness/actions/workflows/build.yml). Open the downloaded APK on your Android device and allow installation from that source when prompted.

### Build from source

From the repository root:

```bash
gradle wrapper --gradle-version 8.9
./gradlew assembleDebug
```

The APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

You can also open the project in Android Studio and use **Run 'app'** to build and install it.

## Setup

1. Open **Just Auto Brightness**.
2. Grant notification permission if Android asks for it.
3. Tap **Acordă permisiune Modify System Settings**.
4. In Android's system settings, allow the app to modify system settings.
5. Review or edit the brightness curve.
6. Tap **Salvează curba și Pornește serviciul**.

The service stops listening while the screen is off and resumes when the screen turns on.

## Brightness Curve

The curve maps measured ambient light in lux to a manual brightness value in the range `1`-`255`.

```text
0:10
5:25
20:55
100:100
300:150
1000:210
5000:255
```

Each line uses this format:

```text
lux:brightness
```

- Lux values are floating-point numbers.
- Brightness values are integers from `1` to `255`.
- Points are sorted by lux value before use.
- Lux below the first point uses the first point's brightness.
- Lux above the last point uses the last point's brightness.
- Lux between two points is linearly interpolated.
- Invalid lines are ignored.

For example, `200 lux` falls between `100:100` and `300:150`, so the app produces a brightness value near `125`.

## How It Works

The app combines Android's ambient light sensor with a small foreground service:

- `MainActivity` grants system permissions, previews sensor readings, and edits the curve.
- `BrightnessCurve` parses and interpolates the configured points.
- `BrightnessService` listens for light changes and writes the Android manual brightness setting.
- `BootReceiver` restarts the service after boot when write permission is still available.

The service uses manual brightness mode and adjusts `Settings.System.SCREEN_BRIGHTNESS`. A nearby change of less than five brightness levels is ignored, bright environments are raised immediately, and darker environments are delayed briefly before dimming.

## Privacy

Just Auto Brightness does not use accounts, analytics, advertising, network APIs, or external storage. Sensor readings and curve settings remain on the device.

## Development

The project uses:

- Kotlin
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- Java 17
- `compileSdk 35`
- `minSdk 26`
- `targetSdk 35`

Run the debug build locally:

```bash
./gradlew assembleDebug
```

GitHub Actions builds the debug APK on pushes and pull requests to `main` or `master`.
