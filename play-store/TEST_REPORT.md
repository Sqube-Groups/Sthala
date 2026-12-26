# Sthala 1.1: test report

26 December 2026. Only what was really run is marked PASS or FAIL.

| Test | Result | Notes |
|---|---|---|
| Unit tests | PASS | 11 tests: coordinates, UTM and Plus Code against pyproj and Google's library, DIGIPIN, stamp texts, file names |
| Lint (code check) | PASS | release.py; no errors |
| Release bundle and APK build, signature, 16 KB alignment, no internet permission | PASS | release.py |
| First start, permissions, address, note, name and logo | PASS | Android 16 emulator, 16 KB pages |
| Photo upright, sideways, square and 16:9; place and time stored in the file | PASS | Android 16 emulator, 16 KB pages |
| Three stamp styles with all fields, photo number, photo without stamp | PASS | Android 16 emulator, 16 KB pages |
| No location permission | PASS | The photo is saved without a place |
| Mock location | PASS | All sources faked: no place on the photo and none in the file. Fake GPS while a real place is fresh: the real one stays. Mock turned off: the real place returns. Also checked on a Samsung Galaxy M34 with the Mock Location app. |
| App closed during saving, five different moments | PASS | Every photo that the camera had delivered was saved once. A photo is lost only if the app is closed before the camera delivers it. |
| Gallery, copy, share, map, delete, PDF report | PASS | Android 16 emulator, 16 KB pages |
| 150% text | PASS | Android 16 emulator, 16 KB pages |
| Sideways tablet | PASS | 2560 × 1600 |
| Runs on a real phone | PASS | Samsung Galaxy M34, Android 16: camera, live stamp, address, place within 9 m, photo saved |
| Flash, focus and speed on a real camera | NOT RUN | not checked yet |
| Android 10 to 15 | NOT RUN | only Android 16 was used |
| Only GPS faked, real place from Wi-Fi and mobile masts | PASS | Samsung Galaxy M34: the fake place was ignored and the real one (within 57 m) was used |

## Memory

56 MB (total PSS), measured once with `dumpsys meminfo` on the emulator with the release build. Google measures its own figures on real phones.

## Still to do by people

- Take ten photos quickly, one after another, and check that all ten are in the gallery
- Take photos outdoors and compare the place with a map app
- Hold the phone sideways to both sides and check the stamp
- Turn on the address, then try with internet off
- Add your company name and logo, and send a photo by WhatsApp
- Make a PDF report from eight photos and open it
- Refuse location and take a photo
- Use flash and zoom in the dark
