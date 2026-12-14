# RideOS

An open-source Android motorcycle dashboard for giving an older phone a dedicated place on your bike.

RideOS is a native Kotlin launcher and ride companion. It runs on Android; it is not a replacement operating system or a custom ROM. Developed and checked on an OPPO A12 with Android 9 and 3 GB RAM. Other devices need their own validation.

## What it does

- A movable, resizable widget cockpit with a scrollable app drawer.
- Dial and Split clocks, a ticking perimeter trail, and separate day/night hour and minute colours.
- A small idle speed dot that expands during movement; tap for a landscape analogue GPS speedometer.
- GPS ride recording, pause/resume, naming, deletion with confirmation, GPX export and shareable ride-card images.
- Shortcuts to installed navigation apps including Google Maps and OsmAnd; navigation remains inside those apps.
- A separate CarPlay receiver shortcut. Install and configure a compatible receiver independently; RideOS does not implement or bundle CarPlay.
- Day, night and automatic themes; a native logo and tile wake animation.
- Charging-aware standby. Unlock once, tap the floating ball for a black screen, mount the phone, then let the next charging connection restore RideOS with the animation.
- Hold the ball to switch between RideOS and the normal launcher; drag to reposition. Hold the black screen to return manually.
- Optional current-location weather from Open-Meteo, with locally cached forecasts.

No advertising or analytics SDK is included. See [privacy](docs/PRIVACY.md).

## Build

Use JDK 17 and Android SDK Platform 35 / Build Tools 35.0.0. The project uses Gradle 8.9, Android Gradle Plugin 8.7.3 and Kotlin 2.0.21. Accept the Android SDK licences through your SDK installation.

Set `ANDROID_HOME` to your SDK, or set `sdk.dir` in an untracked `local.properties`. Open the project in Android Studio, or run:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Windows PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The APK is `app/build/outputs/apk/debug/app-debug.apk`. Development builds are debug-signed; keep your signing key private and stable if you distribute your own updates.

## Install and set up

1. Back up any existing RideOS rides before replacing an installation signed with a different key.
2. Install your build: `adb install -r app/build/outputs/apk/debug/app-debug.apk`, or transfer the APK to the phone and open it.
3. Open RideOS, grant location permission for instruments and recording, and choose it as your Home app if desired.
4. Set your own administration PIN when prompted. Configure charging automation in Settings. Fresh installations keep charging automation and auto-record off.
5. Enable the floating ball in Quick controls and grant Display over other apps. Tapping it needs no screen-lock administrator permission.
6. Install navigation/receiver apps from their official sources. Download offline maps inside the navigation app you choose.
7. While parked, validate mounting, orientation, charging, GPS reception, audio and power transitions on your device.

### Bike power flow

Unlock the phone before mounting. Tap the floating ball to make the screen black without locking. When the bike's ignition-switched USB supply begins charging, RideOS restores brightness and plays the wake animation. If the phone is already charging when you tap the ball, it waits for a disconnect/reconnect. This manual standby works without GPS and does not stop a ride recording.

With charging automation enabled, disconnecting power automatically enters black standby only when a fresh GPS reading confirms a stationary speed (at most 1 km/h, no more than three seconds old). Missing/stale GPS or movement keeps navigation visible. Auto-record is a separate setting. The screen remains electrically on at minimum brightness in black standby, so it uses more battery than true screen-off sleep. Use the physical power button for an Android lock.

## Scope and limitations

- Minimum and target Android API are 28; this is an experimental sideloaded Android 9 project, not a Google Play-ready release. Newer Android versions have additional permission and background-launch restrictions.
- GPS readings are estimates. This is not a certified motorcycle instrument or safety system. Configure and interact while parked.
- The Maps tile is bundled sample street artwork from Bengaluru, not a live map or traffic view. There is no built-in routing engine.
- Ride cards currently draw the recorded route outline, not street-map tiles.
- CarPlay requires a separate receiver app and a compatible paired iPhone. Compatibility and audio routing depend on those apps/devices.
- A launcher cannot boot a powered-off phone or bypass Android credentials. Black standby is not guaranteed across process death or an OS restart.
- Weather refresh sends current coordinates to Open-Meteo. Recording/export can reveal precise location; review files before sharing.
- Unit tests and lint are included; road, heat, battery-endurance and broad-device testing are still needed.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Bug reports should include Android/device version, clear reproduction steps and redacted logs. Do not upload PINs, signing keys, account information or real ride tracks.

## Licence and credits

RideOS code and original artwork: [MIT](LICENSE). Lucide icons and OpenStreetMap sample data retain their own licences; see [third-party notices](docs/THIRD-PARTY.md). The public build uses an original companion-display icon and does not redistribute Apple's CarPlay image asset.

RideOS is independent of Apple, Garmin, Google, OPPO, OsmAnd and other named companies/projects. Their names identify compatibility or inspiration, not affiliation or endorsement.
