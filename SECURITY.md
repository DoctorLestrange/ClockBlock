# Security & Privacy Policy

## Privacy Architecture

ClockBlock is designed to operate **100% locally on-device**:
- No `INTERNET` permission is declared or requested.
- No analytics, crash trackers, ads, or third-party telemetry SDKs are included.
- All focus sessions (Room SQLite) and timer preferences (DataStore) remain strictly on the user's device, subject only to standard Android Auto Backup / Device Transfer rules configured in `res/xml/`.

## Supported Versions

| Version | Supported |
| :--- | :---: |
| `0.1.x` | Yes |

## Reporting a Vulnerability

If you discover a security or privacy issue in ClockBlock, please do **not** open a public issue with exploit details. Instead, use GitHub's **Private Vulnerability Reporting** under the repository's **Security** tab (or contact the maintainer directly) with:
- Affected version and Android API level
- Steps to reproduce
- Potential impact and any suggested remediation

We aim to acknowledge reports promptly and release fixes transparently in the next patch version.
