# GPS Speedometer

A native Android GPS-based speedometer built with Kotlin and Jetpack Compose.

## Features
- Live GPS ground speed in km/h, with mph option
- Digital readout and analog gauge
- Foreground location tracking with persistent notification
- Max speed, trip distance, journey duration, GPS accuracy
- Configurable overspeed alert threshold
- GPS-only operation; no internet permission is required

## Build
- Android Studio / JDK 17
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- Gradle 8.9
- Compile/target SDK 35; min SDK 26

Open the project root in Android Studio and run the `app` configuration. The GitHub Actions workflow builds a debug APK on pushes and pull requests.

## Current status
This is an initial development build. Device testing and a successful CI build are still required before release. GPS distance filtering, stale-fix handling, and persistence across service restarts are planned improvements.

See [PRIVACY.md](PRIVACY.md) for the location-data policy.