# Smart Desk Clock

A lightweight Android fullscreen digital desk clock, designed for older devices including Samsung Galaxy J2 Prime.

## Features
- 24-hour clock with seconds
- Indonesian date and weekday
- Current temperature, weather condition, and humidity from Open-Meteo
- Fullscreen immersive display and keep-screen-on while the app is open
- Adjustable screen brightness
- Android 6.0+ (API 23), no root required

Weather requires an internet connection. Clock, date, and weekday work offline. Default weather location: Purbalingga, Indonesia.

## Build
Run `gradle assembleDebug` with JDK 17 and Android SDK 34 installed, or use the GitHub Actions workflow.

APK output: `app/build/outputs/apk/debug/app-debug.apk`.
