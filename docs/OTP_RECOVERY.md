# Password Reset OTP Setup

ThreatNexus now has a real Forgot Password flow. It is **not** a demo code and
it never displays an OTP in the app. A code is only sent when a recovery service
is configured and online.

You can use either:

- **Option A (recommended): Supabase Auth directly.** No Edge Functions and no
  custom OTP database are required.
- **Option B: A custom HTTPS OTP service.** Use this only if you already have a
  backend that implements the contract below.

## Option A: Supabase Auth directly

### 1. Configure the app

Add these lines to `local.properties` in the project root:

```properties
otp.requestUrl=https://YOUR_PROJECT.supabase.co/auth/v1/otp
otp.verifyUrl=https://YOUR_PROJECT.supabase.co/auth/v1/verify
otp.apiKey=YOUR_SUPABASE_ANON_OR_PUBLISHABLE_KEY
```

`otp.apiKey` is embedded in the APK, so use the **anon/publishable key only**.
Never use the Supabase service-role key.

### 2. Make Supabase send a numeric code

In the Supabase dashboard, open **Authentication > Email Templates** and add
`{{ .Token }}` to both templates used by this flow:

- **Magic Link** (existing users)
- **Confirm sign up** (new users)

Example:

```html
<h2>Your ThreatNexus password reset code</h2>
<p>Enter this code in the app: <strong>{{ .Token }}</strong></p>
<p>If you did not request it, ignore this email.</p>
```

Supabase sends a link instead of a code if either template contains only
`{{ .ConfirmationURL }}`. The app verifies the code with
`POST /auth/v1/verify` and type `email`.

### 3. Production email

The default Supabase email service is rate-limited and intended for testing.
For a live app, configure a custom SMTP provider in **Authentication > Emails >
SMTP Settings** and verify your sending domain.

Supabase's default limits apply: a code can be requested once every 60 seconds,
and an OTP expires after 1 hour by default. You can change the expiration under
**Authentication > Sign In / Providers > Auth Providers > Email**.

### 4. SMS recovery

Supabase can send SMS OTPs when a phone provider such as Twilio is enabled under
**Authentication > Sign In / Providers > Phone**. The app's local accounts are
email-based, so SMS verification must return the email linked to the phone
number. In Supabase, that means the auth user must have both the phone and email
linked. Email recovery is the supported path for local-only accounts today.

### 5. Rebuild and test

Changing `local.properties` requires a rebuild; it does not update an installed
APK by itself. Test on a real device with an email address you control.

Before testing, create a **local ThreatNexus account** with that email on the
same device, then sign out. OTP can verify an email that has no local account,
but the reset can only update a password that exists on that device.

Supabase may create an auth user for the recovery email. ThreatNexus stores the
new password only as a PBKDF2 hash in the local app database. Scan data,
incidents, and reports remain on the device.

### Supabase troubleshooting

- **Email contains a link but no code:** add `{{ .Token }}` to both the Magic
  Link and Confirm sign up templates, then save them.
- **HTTP 429 / email rate limit exceeded:** wait for the Supabase cooldown or
  configure custom SMTP. The default service is not suitable for production.
- **HTTP 400 "One of email or phone must be set":** the app sent a generic
  payload instead of the Supabase payload. Confirm the URLs end with
  `/auth/v1/otp` and `/auth/v1/verify`.
- **Publishable key rejected:** use the anon/publishable key, not the
  service-role/secret key. New `sb_publishable_...` keys go in the `apikey`
  header only; the app already handles that.
- **SMS verification succeeds but no email is returned:** link an email to the
  Supabase auth user, or use email recovery for local-only accounts.

---

## Option B: Custom HTTPS OTP service

A custom service is still supported. It must keep provider secrets on the server
and expose the contract documented below.

> Real email/SMS delivery requires an account with an email or SMS provider and
> a small HTTPS service that holds the private provider credentials. Those
> credentials must never be put in this Android app.

## 1. Configure the app (no secrets in source)

Add these keys to `local.properties` in the project root:

```properties
otp.requestUrl=https://YOUR_PROJECT.functions.supabase.co/otp-request
otp.verifyUrl=https://YOUR_PROJECT.functions.supabase.co/otp-verify
otp.apiKey=YOUR_PUBLIC_CLIENT_KEY
```

- `local.properties` is read at build time and the values become `BuildConfig`
  fields. It is not intended to be committed.
- `otp.apiKey` is embedded in the APK, so use a **public client key** only.
  Never use a Supabase service-role key, SMTP password, Twilio auth token, or
  any private provider secret here.
- If the values are blank, the Forgot Password screen shows a clear
  "not configured" message. It does not pretend an OTP was sent.

Build the APK normally after changing the file. Gradle must be re-run; changing
`local.properties` does not update an already-built APK.

## 2. HTTPS contract expected by the app

Both endpoints are `POST` with `Content-Type: application/json`. When
`otp.apiKey` is set the app sends:

```http
apikey: <OTP_API_KEY>
Authorization: Bearer <OTP_API_KEY>
```

### Request an OTP

```http
POST /otp-request
{"destination":"user@example.com","channel":"EMAIL"}
```

or

```http
POST /otp-request
{"destination":"+14155550123","channel":"SMS"}
```

Any `2xx` response means the request was accepted. The app then shows
"OTP request accepted" and asks for the code. It does **not** claim the message
was delivered, because only the provider can confirm that.

### Verify an OTP

```http
POST /otp-verify
{"destination":"user@example.com","channel":"EMAIL","otp":"123456"}
```

Success response:

```json
{"verified": true, "email": "user@example.com"}
```

For SMS, `email` is required so the app can find the matching local account
without storing phone numbers on the device:

```json
{"verified": true, "email": "user@example.com"}
```

Any non-2xx response should return a short JSON error such as:

```json
{"message": "The OTP is invalid or expired."}
```

The app displays that message but never logs the OTP or the request body.

## 3. What the backend must do

A minimal service can be a Supabase Edge Function, Cloudflare Worker, or any
HTTPS server. It must:

1. Accept only `EMAIL` and `SMS` channels and validate/normalize the
   destination (E.164 for phone numbers).
2. Rate-limit requests by destination and IP.
3. Generate a cryptographically random numeric OTP (for example 6 digits).
4. Store only a hash of the OTP with its destination, purpose
   (`password_reset`), expiry (5-10 minutes), and attempt count.
5. Send the OTP through a provider (for example Supabase Auth, Resend, or
   Twilio). Keep provider secrets in backend environment variables.
6. On verify, reject expired codes, enforce a small attempt limit, consume the
   code on success, and return the linked email for SMS.
7. Never log OTP values, passwords, or full provider responses containing them.

Example backend choices:

- **Email:** Supabase Auth email OTP, Resend, Postmark, or Amazon SES.
- **SMS:** Twilio, Vonage, or an SMS-capable Supabase Auth provider.
- **Hosting:** Supabase Edge Functions (Deno) or any small HTTPS API.

The app does not bundle a backend deployment because no provider account or
credentials were supplied. Configure the endpoints above once the service is
deployed.

## 4. How the app resets the password

After the service returns `verified: true` and the linked email:

1. `OtpRepository` returns the verified email to `AuthViewModel`.
2. `AuthRepository.resetPasswordAfterOtp` validates the new password with the
   same policy as registration.
3. The local `accounts` row is updated with a new PBKDF2-HMAC-SHA256 hash, salt,
   and iteration count.
4. Lockout counters are cleared and **all** sessions for that account are
   deleted.
5. The password character arrays are cleared, and the OTP string is not
   persisted; neither is written to the database, logs, or reports.

## 5. Security limitations

- Verification is enforced by the client after the HTTPS service responds.
  A rooted/modified device could patch the app; the backend must remain the
  authority for OTP validity.
- The local account database is inside the app sandbox, but it is not encrypted
  with SQLCipher. Passwords are hashed, not stored in plaintext.
- This flow does not create a cloud identity. The recovery service only proves
  control of an email address or phone number.
- Reviews of the backend, provider configuration, rate limits, and abuse
  monitoring are the operator's responsibility.
