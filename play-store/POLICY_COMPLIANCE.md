# Sthala: Google Play policies

Checked on 26 December 2026 against Google's pages. PASS is our own reading. Only Google's review can approve the app.

| Policy | Status | Notes |
|---|---|---|
| Target API | PASS | [Target API level](https://support.google.com/googleplay/android-developer/answer/11926878) |
| Payments | NOT APPLICABLE | this app sells nothing. [Payments policy](https://support.google.com/googleplay/android-developer/answer/9858738) |
| Privacy policy | PENDING | In the app and ready for https://sqube.in/privacy/sthala/ |
| User data | PASS | matches DATA_SAFETY_DECLARATION.md |
| Ads | NOT APPLICABLE | none |
| Accounts and account deletion | NOT APPLICABLE | no accounts |
| Families | NOT APPLICABLE | if you choose ages 13 and over |
| Intellectual property | PASS | own icon; Outfit font (Open Font License); AndroidX and Kotlin libraries (Apache 2.0). DIGIPIN and Plus Code are open standards. Pictures in the screenshots are CC0 from Wikimedia Commons. |
| Health, finance, news, government, AI content | NOT APPLICABLE | none |

## Risks

| Risk | What can happen | What to do |
|---|---|---|
| Medium | Google may ask why precise location is needed. | Say: it is written on the photo at the wish of the user. The camera works without it. |
| Low | People may use a stamped photo as proof. | The listing says it is not legal proof. Mock locations are named on the photo. |
| Low | DIGIPIN could look like an official government app. | The listing says that Sqube is not connected with India Post. Do not use its logo. |
| Low | There are many GPS cameras. | Stress what is different: no ads, no watermark of ours, fast, DIGIPIN, PDF reports. |
| Low | Google now asks for verified developers and registered app IDs also for apps shared outside Google Play. It began in four countries on 30 September 2026 and becomes worldwide during 2027. | After your identity check, register the app ID and the signing key you use for APKs on GitHub, when Play Console offers it. |

## Rules that changed or will change

- 31 August 2026: new apps must target API 36. [Target API level](https://support.google.com/googleplay/android-developer/answer/11926878)
- 1 February 2027: updates without 16 KB page support are blocked. [16 KB page sizes](https://developer.android.com/guide/practices/page-sizes)
- 15 February 2027: memory limits, and code shrinking for large apps. [Quality requirements from 15 February 2027](https://support.google.com/googleplay/android-developer/answer/19029379)
