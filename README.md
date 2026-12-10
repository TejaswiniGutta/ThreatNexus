# ThreatNexus

ThreatNexus is an Android cybersecurity companion built with Kotlin and Jetpack Compose. It helps users assess suspicious URLs and messages, record security incidents, track hardening tasks, generate reports, and manage a local account with password-reset OTP verification.

> **Status:** Development/debug build. The analysis engines are rule-based heuristics, not machine-learning models. This project is not a security audit or a guarantee of safety.

## Features

- **URL Analyzer** — Detects common phishing and obfuscation indicators using local, deterministic checks. No URL is fetched or opened.
- **Message Analyzer** — Flags suspicious language, links, payment requests, and credential-collection patterns.
- **Password Checker** — Local-only password strength feedback. The password is never stored, logged, or exported.
- **Incident Management** — Create, update, track, and review security incidents with severity, status, events, and evidence.
- **Evidence Handling** — Validates and stores evidence in private app files with size and hash checks.
- **Cyber Safety Score** — Checklist-only score using credentials and hygiene controls. Formula version: `TN-CSS-2.0-checklist-provisional`.
- **Reports** — Generates HTML and CSV reports with HTML escaping and CSV formula-injection sanitization. Reports contain no passwords, OTPs, tokens, or service secrets.
- **Local Accounts** — PBKDF2-HMAC-SHA256 password hashing, session tokens, lockout handling, and session revocation.
- **Forgot Password** — Email or SMS OTP verification through Supabase Auth or a custom HTTPS OTP service.

## Tech Stack

- Kotlin
- Jetpack Compose + Material 3
- Navigation Compose
- Room (SQLite)
- Kotlin Coroutines
- AndroidX Security Crypto / encrypted preferences for session tokens
- Supabase Auth (optional, for password-reset OTP)
- Gradle 9.1 / JDK 17

## Requirements

- Android Studio or Android SDK 36
- JDK 17
- Android device or emulator running Android 10 (API 29) or newer
- Internet access only if you enable password-reset OTP

## Build

Clone the repository and create a local configuration file.

```bash
git clone https://github.com/TejaswiniGutta/ThreatNexus.git
cd ThreatNexus
```

Create `local.properties` in the project root:

```properties
# Windows example. On macOS/Linux use your own SDK path.
sdk.dir=C\:\\Users\\YOUR_NAME\\AppData\\Local\\Android\\Sdk
```

Build the debug APK:

**Windows**

```powershell
.\gradlew.bat :app:assembleDebug
```

**macOS / Linux**

```bash
./gradlew :app:assembleDebug
```

The APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Run unit tests:

**Windows**

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

**macOS / Linux**

```bash
./gradlew :app:testDebugUnitTest
```

## Password Reset / Supabase Setup

Password reset is disabled until OTP endpoints and a public client key are configured. The app shows a clear “not configured” message instead of pretending a code was sent.

### Option A — Supabase Auth directly (recommended)

Add these values to `local.properties`:

```properties
otp.requestUrl=https://YOUR_PROJECT.supabase.co/auth/v1/otp
otp.verifyUrl=https://YOUR_PROJECT.supabase.co/auth/v1/verify
otp.apiKey=YOUR_SUPABASE_ANON_OR_PUBLISHABLE_KEY
```

Use the Supabase **anon/publishable key only**. Never put a `service_role` or secret key in an Android APK.

In the Supabase dashboard:

1. Open **Authentication → Email Templates**.
2. Edit **Magic Link** and **Confirm sign up**.
3. Include `{{ .Token }}` in both templates, for example:

```html
<h2>Your ThreatNexus password reset code</h2>
<p>Enter this code in the app: <strong>{{ .Token }}</strong></p>
<p>If you did not request it, ignore this email.</p>
```

4. For production email, configure custom SMTP under **Authentication → Emails → SMTP Settings**. The default Supabase email service is rate-limited and intended for testing.

The app verifies the numeric code with Supabase Auth and then updates the matching **local** account password.

### Option B — Custom HTTPS OTP service

Set `otp.requestUrl`, `otp.verifyUrl`, and `otp.apiKey` to your own service. The service must implement the contract in [`docs/OTP_RECOVERY.md`](docs/OTP_RECOVERY.md).

### SMS recovery

SMS OTP requires a phone provider such as Twilio configured in Supabase Auth. ThreatNexus local accounts are email-based, so SMS verification also needs the Supabase auth user to have an email linked. Email recovery is the supported path for local-only accounts today.

## Security and Privacy

- Scan data, incidents, evidence, reports, and accounts stay on the device.
- Password-reset OTP is the only network feature.
- Account passwords are hashed with PBKDF2-HMAC-SHA256 and are never stored in plaintext.
- Passwords are never written to logs, databases, reports, or analytics.
- OTPs are never stored, logged, or exported.
- Reports escape HTML and sanitize CSV cells against formula injection.
- OTP and password fields are cleared from UI memory when no longer needed.
- The app does not claim ML accuracy, precision/recall figures, or a completed security audit.

## Project Structure

```text
ThreatNexus/
├── app/
│   ├── src/main/java/com/threatnexus/app/
│   │   ├── core/security/       # URL, message, password, score, report policies
│   │   ├── data/               # Room entities, DAOs, repositories
│   │   ├── domain/model/       # App models
│   │   ├── feature/            # Compose screens and view models
│   │   └── ui/                 # App shell and navigation
│   ├── src/test/               # JVM unit tests
│   └── schemas/                # Room schema exports
├── config/local.properties.example
├── docs/
│   ├── OTP_RECOVERY.md
│   └── ThreatNexus_Requirements_and_Preview_Workflow.md
├── gradle/wrapper/
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

## Limitations

- URL/message/password analysis is heuristic and may produce false positives or false negatives.
- The Cyber Safety Score is provisional and checklist-based; it is not externally validated.
- Local accounts exist only on the device. Resetting a password on a different device does not recover a local account.
- SMS recovery requires a Supabase user with a linked email.
- The debug APK is not a signed release build.
- No emulator or physical device is bundled with the repository.

## License

No open-source license has been added yet. Contact the repository owner before redistributing or reusing the code.
