# Panels Assistive

**Android floating assistant with customizable panels, quick actions, widgets, and background recording.**

## Screenshots

Ảnh chụp màn hình ứng dụng · Application screenshots

![screen-01.jpg](screenshots/screen-01.jpg)

![screen-02.jpg](screenshots/screen-02.jpg)

![screen-03.jpg](screenshots/screen-03.jpg)

![screen-04.jpg](screenshots/screen-04.jpg)

![screen-05.jpg](screenshots/screen-05.jpg)

![screen-06.jpg](screenshots/screen-06.jpg)

![screen-07.jpg](screenshots/screen-07.jpg)

![screen-08.jpg](screenshots/screen-08.jpg)

![screen-09.jpg](screenshots/screen-09.jpg)

![screen-10.jpg](screenshots/screen-10.jpg)

## Features

- Floating ball with appearance, edge, and idle-mode customization.
- Floating panels for apps, shortcuts, and Android widgets.
- Radial menu and customizable touch gestures.
- Quick system controls: brightness, volume, flashlight, and rotation.
- Background audio recording with playback and saved-recording management.
- Home-screen widgets for clock, brightness, volume, music, and images.
- Themes, blur effects, quick settings tiles, and configuration import/export.

## Permissions

Basic floating-ball and panel features can work without Accessibility when overlay permission is granted. Accessibility and Shizuku are optional and only needed for specific advanced actions. Feature availability varies by Android version and device manufacturer.

## Build

Requires JDK 17 and Android SDK. Build a debug APK with:

```bash
./gradlew assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.
