# Sthala: repository audit

26 December 2026

| Item | Value |
|---|---|
| Application ID | com.sqube.sthala |
| Version | 1.1 (2) |
| Minimum / target / compile SDK | 29 / 36 / 36 |
| Language | Kotlin 2.2, Jetpack Compose |
| Build | Android Gradle Plugin 8.13.2, Gradle 8.14.3 |
| Release signing | own key, 4096-bit RSA |
| Shrinking (R8) | on |

- **Features:** Camera with live stamp, address, coordinates, DIGIPIN, Plus Code, UTM, notes, name and logo, three styles, gallery, PDF report
- **Background work:** None. A photo that is still being saved when the app is closed is finished the next time it opens.
- **Storage:** Settings, logo and photo details in private storage, excluded from backup. Photos in Pictures/Sthala, reports in Download/Sthala.
- **Sign-in, server of our own, ads, analytics:** none
- **Libraries:** AndroidX, Jetpack Compose, CameraX 1.6 (small native parts), Kotlin

## Permissions

| Permission | Why |
|---|---|
| CAMERA | take photos |
| ACCESS_FINE/COARSE_LOCATION | optional: place on the photo; only while the app is open |

## Online services

| Service | For | What it receives |
|---|---|---|
| Android's address service, usually Google | street address, only after the user turns it on | the position. The app itself has no internet permission. |

## Problems found and fixed

| Problem | Severity | Fix |
|---|---|---|
| Closing the app while a photo was being saved could save it twice | Medium | The first try is removed before the photo is saved again |
| A tap before the camera had started did nothing | Medium | The button is dim until the camera is ready, and a message explains it |
| Photos could carry the place set by a mock location app, with a warning (1.0) | Medium | Mock locations are refused; the photo has no place and says why |
| On a sideways tablet the picture was turned | Medium | Picture and stamp follow the screen |

## Left as it is

- The screen stays upright on phones. On tablets it turns, and the app follows.
- Texts are in English only.
