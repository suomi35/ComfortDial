# Comfort Dials — Android

Jetpack Compose port of the Comfort Meter web app, tuned for on-device environmental sensors (humidity, ambient temperature, barometer) on Samsung Galaxy and similar hardware.

## Features

- Canvas-drawn Conant-style comfort dial matching the web geometry
- **Device sensors only** for dial readings: ambient temperature, relative humidity, and barometer
- Light/dark dial theme based on local sun times at GPS location
- Needles animate smoothly; refresh every 60 seconds
- Without usable readings, needles rest at the bottom of each scale

## Requirements

- Android Studio Ladybug or newer
- JDK 17
- Android SDK 35

## Run

1. Open the `android/` folder in Android Studio.
2. Let Gradle sync (Android Studio will download the wrapper if needed).
3. Run on a device with location permission granted.

Or from the `android/` directory:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

## Permissions

- `INTERNET` — Open-Meteo weather and sun times
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` — optional, for accurate sunrise/sunset theming

## Data sources

| Reading   | Source                                      |
|-----------|---------------------------------------------|
| Temperature | Device ambient temperature sensor (°C→°F) |
| Humidity  | Device RH sensor, or barometer mapped to dial |
| Theme     | Local sunrise/sunset fallback, or Open-Meteo at GPS (theming only) |
| Barometer | Shown in sensor summary                     |
