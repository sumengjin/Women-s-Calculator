# Women's Calculator

A native Kotlin / Jetpack Compose migration of the original RouguangCalculate project.

## Migration status

The migration is in progress. The new repository contains native Android screens and domain logic for:

- Standard and scientific calculator expressions, live preview, and local calculation history.
- Shopping discounts, Asian fold notation, tax / tax refund, threshold rebates, global currencies, tips, and bill splitting.
- Currency conversion with live rates, six-hour local cache, offline fallback rates, manual refresh, and a market-rate comparison board.
- Local menstrual-cycle estimates, ovulation / fertile-window estimates, and three upcoming cycle forecasts.
- Wellness estimates for BMI, female Mifflin–St Jeor BMR, TDEE, water tracking, capacity conversion, and shoe-size reference conversion.
- Four original appearance palettes and locally saved preferences.

Personal entries and preferences are stored on the device. Exchange rates are the only feature that requests network access; cached rates remain available offline.

## Validation — no APK

GitHub Actions runs the Gradle unit-test task only. This compiles the app source and runs unit tests; it does not assemble, upload, or publish an APK. No APK is to be produced as part of this migration.

## Migration safety

The source repository sumengjin/RouguangCalculate remains unchanged during migration. It will not be deleted until the native source migration is complete, the feature set has been checked, and the user has accepted the transferred project.

## Android application ID

app.atelier.womenscalculator.nativeapp

This is intentionally distinct from the legacy Capacitor application ID so both apps can coexist during migration.

## Development

Open this repository in Android Studio for native source work. CI validation uses JDK 17 and Gradle 8.11.1 and runs unit tests only.
