# Sthala

A camera for Android 10 and newer that writes the place, date and your note on every photo. No ads, no account, no tracking, no watermark of ours, and no internet permission. *Sthala* means "place".

<p>
<img src="play-store/assets/screenshots/1-camera.png" width="24%" alt="Camera with a live stamp">
<img src="play-store/assets/screenshots/3-site.png" width="24%" alt="Site photo with company name and photo number">
<img src="play-store/assets/screenshots/2-stamp.png" width="24%" alt="Choosing a stamp">
<img src="play-store/assets/screenshots/5-settings.png" width="24%" alt="Settings">
</p>

## What it does

- **Ready at once:** open it and press the button. Coordinates, DIGIPIN, accuracy, date and time are already on.
- **One tap more:** street address, or your own note such as "Site A, third floor".
- **Your own look:** company name and logo, three stamp styles, six colours, size, top or bottom.
- **More if you need it:** Plus Code, UTM grid, degrees and minutes, height above the sea, direction, photo numbers, and a copy without the stamp.
- **Fast:** the next photo doesn't wait for the last one. The volume keys take photos too.
- **PDF report:** choose photos and get four on each page, with place, time and note.
- **Honest:** shows how exact the place is, and says on the photo when it is old. A mock location is never used: the app takes the real place from Wi-Fi and mobile masts if Android still gives it, or saves the photo without a place and says why.

## Install

Download the APK from [Sqube apps](https://github.com/Sqube-Groups/apps), open it on your phone, and allow installing from that source when asked.

## Privacy

Photos stay in `Pictures/Sthala` on your phone. Location is optional and only used while the app is open. The address is off at first. If you turn it on, Android's own address service (usually Google) gets your position to look it up. DIGIPIN, Plus Code and UTM are worked out on the phone. Coordinates are also stored inside the photo file, so people you send it to can read them.

A stamp helps to keep order. It is not legal proof of a place or time. Sqube is not connected with India Post or the government.

## Build

You need JDK 17, Python 3 and Android SDK 36.

```sh
./gradlew assembleDebug
```

`python3 release.py` runs the tests and checks, then writes the signed bundle and APK to `play-store/artifacts`. It never uploads anything. The signing key stays outside the project, in `~/.android/sthala-signing`.

## Code

Kotlin, Jetpack Compose and CameraX, in `app/src/main/java/com/sqube/sthala`.

| Folder | Purpose |
| --- | --- |
| `core` | Coordinates, DIGIPIN, Plus Code, UTM, stamp texts |
| `data/location` | Location, height, direction, address |
| `data/image` | Draws the stamp, saves photos, gallery, PDF |
| `ui` | Camera, gallery and settings screens |

Android 8 and 9 are left out because they can't save to the gallery without access to all files.

The font is Outfit, under the SIL Open Font License (`app/src/main/assets/outfit-OFL.txt`). The scenes in the screenshots are CC0 photos from Wikimedia Commons.

## Credits

Developed by [Sqube Groups](https://github.com/Sqube-Groups).

Contributor: Shreenidhi H D ([@ShreenidhiHD](https://github.com/ShreenidhiHD))
