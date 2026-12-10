# Women's Calculator

A clean native Android rebuild of the original Women's Calculator.

## Project direction

- Native Android: Kotlin, Jetpack Compose, MVVM, Coroutines and Flow.
- Local-first personal data: cycle records, wellness entries, calculator history, preferences and shopping calculations stay on-device.
- Online + offline FX: retrieve live exchange rates, cache the last successful response, and allow offline conversion with the cached timestamp clearly shown.
- Modular feature areas: Standard Calculator, Shopping & Split, Currency Converter, Cycle Estimator and Wellness.

## Migration safety

The source repository `sumengjin/RouguangCalculate` remains unchanged during migration. It will only be considered for deletion after the native app has passed feature parity checks, build verification and APK acceptance.

## Android application ID

`app.atelier.womenscalculator.nativeapp`

This is intentionally distinct from the legacy Capacitor application ID so both apps can coexist during migration.

## Build

Open this repository in Android Studio and run the `:app:assembleDebug` Gradle task. CI builds the debug APK on pushes to `main`.
