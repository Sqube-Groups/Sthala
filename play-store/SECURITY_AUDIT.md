# Sthala: security audit

26 December 2026. Source and release build checked against the OWASP MASVS areas that apply. This was a review by an AI assistant, not an independent penetration test.

| Area | Result | Notes |
|---|---|---|
| Parts open to other apps | PASS | MainActivity only (launcher). Photos are shared through links that Android limits to the chosen app. |
| Input from other apps | NOT APPLICABLE | The app accepts none. |
| Web pages inside the app | NOT APPLICABLE | none |
| Network | PASS | The app has no internet permission. |
| Storage | PASS | Settings, logo and photo details in private storage, excluded from backup. Photos in Pictures/Sthala, reports in Download/Sthala. |
| Secrets in the code | PASS | None found. |
| Signing files | PASS | Outside the project. Git ignores key files. |
| Logs | PASS | The app writes none. |
| Debugging | PASS | off in the release |
| Pending intents | NOT APPLICABLE | none |
| Library holes | PASS | osv.dev, by release.py |
| Payments | NOT APPLICABLE | left out of this version |

## Remaining risks

| Risk | Severity | Note |
|---|---|---|
| Someone changes the app on their own phone | Low | harmless; there is nothing to buy |
