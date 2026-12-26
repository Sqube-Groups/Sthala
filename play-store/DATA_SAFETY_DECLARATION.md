# Sthala: Data safety answers

For **App content > Data safety**. Rules: [Data safety form](https://support.google.com/googleplay/android-developer/answer/10787469).

| Data | Leaves the phone? | Evidence |
|---|---|---|
| Precise location | Yes, but only if the user turns on the address | `Locator.kt` gives the position to Android's own address service, usually Google |
| Photos | No | Saved in the gallery. They leave the phone only when the user shares them. |
| Notes, name, logo | No | Private storage of the app, not in backups |

## Answers

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | Yes: Location > Precise location, and Approximate location |
| Is all data encrypted in transit? | Yes. Android's address service does the sending; the app has no internet permission. **Please confirm.** |
| Can users ask for their data to be deleted? | No. We hold no data. |
| Collected? | Yes. This is the careful answer: in this form, data that leaves the phone counts as collected, even if it does not come to us. |
| Shared? | No, under the form's exception for an action the user starts and expects. **Please confirm.** |
| Processed ephemerally? | No. The address service may keep logs. |
| Required or optional? | Optional: the address is off at first, and location can be refused. |
| Purpose | App functionality only |

The app was checked in the source: no analytics, no ads, no advertising ID, no contacts, no microphone, and no permission to read all photos.
