# Comfort Dials — Android

Jetpack Compose port of the Comfort Meter web app, tuned for on-device environmental sensors (humidity, ambient temperature, barometer) on Samsung Galaxy and similar hardware.

## Features

- Canvas-drawn Conant-style comfort dial matching the web geometry
- **Device sensors first**: uses `TYPE_RELATIVE_HUMIDITY`, `TYPE_AMBIENT_TEMPERATURE`, and `TYPE_PRESSURE` when present
- **Open-Meteo fallback** for missing sensor channels and for sunrise/sunset theming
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
```

## Permissions

- `INTERNET` — Open-Meteo weather and sun times
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` — sunrise/sunset for your location

## Data sources

| Reading   | Primary              | Fallback    |
|-----------|----------------------|-------------|
| Humidity  | Device sensor        | Open-Meteo  |
| Temperature | Device sensor (°C→°F) | Open-Meteo |
| Theme     | Open-Meteo sun times at GPS | 06:00–20:00 local |
| Barometer | Shown in sensor summary | —        |
