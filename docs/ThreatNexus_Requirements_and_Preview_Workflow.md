# ThreatNexus - Requirements & Preview Workflow

## 1) Requirements to Download & Build

### Hardware Requirements
| Component | Minimum | Recommended |
|---|---|---|
| RAM | 8 GB | 16 GB or more |
| Storage | 10 GB free (for Android SDK, JDK, Gradle, project) | 15-20 GB free |
| CPU | Intel i5 / Ryzen 5 (x64) | Intel i7 / Ryzen 7 or better |
| OS | Windows 10/11 (64-bit), macOS 13+, Linux (Ubuntu 20.04+) | Windows 11 / macOS 15+ / Linux (latest LTS) |

### Software Requirements
| Software | Version | Notes | Download Link |
|---|---|---|---|
| JDK (Java Development Kit) | 17 (Temurin/Oracle/Adoptium) | Required by AGP 8.13.0 and Kotlin 2.2.10 | [Adoptium JDK 17](https://adoptium.net/temurin/releases/?version=17) |
| Android SDK / Android Studio | Latest stable | Provides platform-tools, build-tools 36, emulator. You can also install cmdline-tools alone. | [Android Studio](https://developer.android.com/studio) |
| Gradle | 9.1.0 | Use the included Gradle wrapper; it downloads the official 9.1.0 distribution on first run. | [Gradle Releases](https://services.gradle.org/distributions/) |
| Android Build Tools | 36 | Recommended with compileSdk/targetSdk 36 | Installed via Android SDK Manager |
| ADB (platform-tools) | Latest | For installing/running on device/emulator | Included in Android SDK |
| VS Code | Latest | Optional, but great for editing code | [Visual Studio Code](https://code.visualstudio.com/) |

### VS Code Extensions (Recommended)
| Extension | Purpose |
|---|---|
| `fwcd.kotlin` or `mathiasfrohlich.Kotlin` | Kotlin language support |
| `vscjava.vscode-gradle` | Gradle task runner/visualization |
| `redhat.java` (optional) | Java tooling if needed |

### Environment Setup (Windows PowerShell)
```powershell
# Set for current session. Adjust these paths to match your installation.
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:ANDROID_HOME\emulator;$env:PATH"
```

Verify:
```powershell
java -version
adb version
```

## 2) Preview Workflow of the App

This is an **on-device** app. Analysis, accounts, incidents, and reports work without a network connection. The only network feature is optional password-reset OTP delivery, which requires a configured HTTPS recovery service. OTP recovery is disabled with a clear message when no service is configured.

### App Flow Overview
```text
Launch -> Splash/Loading -> Auth (Sign in / Sign up) -> Main App (Drawer/Bottom Nav)
```

### User Journey by Screen

| Screen | Route | Purpose | Preview Notes |
|---|---|---|---|
| **Splash** | - | Session validation/loading | Brief loading with ThreatNexus logo. If session valid -> main app, else -> Auth. |
| **Auth** | Auth flow | Create account / Sign in / Forgot password (OTP) | Passwords hashed with PBKDF2 (120k iterations). Account stored locally in Room. Lockout after 5 failed attempts (1 min). Forgot password sends an OTP through the configured recovery service, verifies it, then updates the local password hash and revokes sessions. |
| **Dashboard** | `dashboard` | Overview of activity | Shows total scans, verdict counts (Safe/Suspicious/Malicious), open incidents, and Cyber Safety Score snapshot. Tap cards to navigate to modules. |
| **URL Analyzer** | `url` | Analyze URLs for phishing/obfuscation | Paste URL, tap Analyze. Runs entirely on-device (no network fetch). Shows verdict, risk level, findings, explanations, and limitations. |
| **Message Analyzer** | `message` | Analyze suspicious SMS/email/text messages | Paste message. Detects urgency, credential requests, payment scams, impersonation, threats, and also analyzes embedded links. Has privacy option about storing redacted preview. |
| **Password Checker** | `password` | Local password strength estimation | Type password (never leaves Compose memory, never stored). Shows score, strength label, feedback, suggestions. Heuristic only, note says "not a guarantee of safety". |
| **Cyber Safety Score** | `score` | Provisional score calculation | Calculated only from the hardening checklist. Shows gauge, category scores, coverage %, tri-state checklist (Yes/No/Unknown), and explicit "provisional formula" disclosure. Unknown controls are excluded. |
| **Incident Management** | `incidents`, `incident/{id}`, `incident-edit` | SOC-style incident tracking | Create/edit incidents, filter/search, attach/delete evidence (private storage), timeline events, delete confirmations. Evidence stored in `filesDir/evidence/{userId}/{incidentId}/` with MIME/extension/size checks. |
| **Security Reports** | `reports` | Generate/export reports | Summarize scans, incidents, score. Export as HTML and CSV (MediaStore Downloads via FileProvider). CSV has formula-injection sanitization, HTML has escaping. No secrets included. Share via system share sheet. |
| **Profile & Settings** | `profile` | Account, session, privacy, theme, deletion | Show account info, theme mode, sign out, sign out other sessions, privacy/limitations, account deletion requires password confirmation and cleans private files. |
| **Adaptive Navigation** | - | Drawer (wide >=840dp) vs Modal Drawer (smaller) | Top level routes pop up to start destination with singleTop/restoreState; nested incident routes behave differently. Top app bar shows back button when not top-level. |

### Preview States to Check
| State | What to expect | Test Notes |
|---|---|---|
| **Empty Dashboard** | No scans and no incidents | Score will be "Not assessed" with coverage 0%. |
| **URL Safe** | `https://www.google.com` or similar | Verdict "Low risk", findings empty. |
| **URL Suspicious** | `https://bit.ly/xyz`, IP with login path, shortener, deep subdomain | Multiple findings, verdict suspicious/malicious per logic. You'll see disclaimer about no network fetch. |
| **Message Scam** | Gift card + urgency + shortener | Malicious classification, high risk, multiple findings. |
| **Password Checker** | `Password123` vs `correct-horse-battery-staple-42!` | Common password gets heavily penalized, passphrase scores high. Feedback/suggestions appear. |
| **Forgot Password Flow** | Sign out -> Forgot password -> enter email/phone -> OTP -> new password | OTP is verified by the configured HTTPS service. On success the local password hash is replaced, lockout is cleared, and all sessions for that account are revoked. When no service is configured, the screen explains that recovery is unavailable instead of faking delivery. |
| **Score Calculation** | Fill the hardening checklist partially | Only assessed categories contribute. Total is averaged over assessed categories, coverage % is shown, and the formula is marked provisional. |
| **Incident with Evidence** | Create incident, attach image/PDF/TXT | File validated (type/size), stored privately, can view/share/delete. |
| **Reports Export** | Generate report with data | HTML opens cleanly (escaped), CSV downloads to Downloads and is formula-sanitized. |
| **Account Deletion** | Profile -> Delete account with password | Requires password verification, clears all data + private evidence files, returns to Auth. |

## 3) Quick Start Commands (Windows PowerShell)

Navigate to the project root, set the environment, and build/run.

```powershell
# Go to the repository root
cd path\to\ThreatNexus

# Set env vars (adjust paths if different)
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:PATH"

# Check device/emulator
adb devices

# Compile
.\gradlew.bat :app:compileDebugKotlin --console=plain

# Build APK
.\gradlew.bat :app:assembleDebug --console=plain

# Install & launch
adb install -r ".\app\build\outputs\apk\debug\app-debug.apk"
adb shell am start -n com.threatnexus.app/.MainActivity

# Unit tests
.\gradlew.bat :app:testDebugUnitTest --console=plain
```

**Note:** If you get `Directory '...' does not contain a Gradle build`, you are in the wrong folder. Run the commands from the repository root that contains `settings.gradle.kts`.

## 4) Important Notes & Limitations
- **Network access is limited** - INTERNET permission exists only for password-reset OTP. No URL is fetched or opened; threat intelligence is not configured.
- **Heuristic only** - URL/Message/Password/Score are rule-based. No ML claims, no accuracy/precision/recall figures.
- **On-device records** - All records stay local (Room + private files). OTP delivery is the only network call.
- **Password safety** - Account passwords are hashed with PBKDF2 and never stored in plaintext. The password checker and reset fields operate in memory; secrets are never logged or exported.
- **Password recovery** - Requires `otp.requestUrl`, `otp.verifyUrl`, and a public `otp.apiKey` in `local.properties`; see `docs/OTP_RECOVERY.md`. Supabase Auth works directly with `/auth/v1/otp` and `/auth/v1/verify`; add `{{ .Token }}` to the Magic Link and Confirm sign up email templates. Without configuration, no OTP can be sent.
- **Reports** - Don't include secrets; CSV sanitized against formula injection; HTML escaped.
- **Evidence** - Strict validation, stored in private app files, deleted on incident/account deletion.
- **Formula is provisional** - Cyber Safety Score uses `TN-CSS-2.0-checklist-provisional` and is not externally validated.
- **No emulator attached in current environment** - Compile/unit tests/APK build are possible, runtime verification needs a device/emulator.

---

**Related documents:** See [`README.md`](../README.md) for setup and build instructions, and [`OTP_RECOVERY.md`](OTP_RECOVERY.md) for password-reset configuration.