# GazaHub — Android app (Kotlin + Jetpack Compose)

A native Android version of GazaHub, an app for running co-working spaces. One app serves two roles,
**hub manager** and **subscriber**, and talks to the same `/api/v1` API.

## Features

- **Manager:** dashboard, sessions (start / pause / resume / end and collect), point of sale with receipts,
  subscribers with payments and subscriptions, invoices, collections, product orders, seats, plans and
  products, support tickets and service requests.
- **Subscriber:** home, invoices, usage, product ordering, support tickets and service requests, profile,
  and a **test-mode** online payment.
- Sign-in asks for an authenticator code on accounts that use two-factor authentication.
- Optional Firebase push notifications. The interface is Arabic (right to left) in the Cairo font.

## Building

Requires JDK 17 and Android SDK 37.

```bash
./gradlew :core:test :app:assembleDebug
```

Build options:

| Option | Purpose |
|---|---|
| `-PapiBaseUrl=https://…` | Default server address (https only) |
| `-PstripeTestLink=https://buy.stripe.com/test_…` | Test payment link |

Or build on GitHub: **Actions → Build**, then download the `gazahub-apk` artifact.

The `debug` APK is for trying the app only. Do not hand it to real users.

## Test payment gateway (Stripe)

The app opens Stripe's hosted payment page. No Stripe key is stored in the app, card details never pass
through it, and the build rejects any link that is not a test link.

1. Create a free Stripe account and stay in **Test mode**.
2. Create a **Payment Link** with "Customers choose what to pay", in ILS.
3. In GitHub, go to **Settings → Secrets and variables → Actions → Variables**, add the link as
   `STRIPE_TEST_PAYMENT_LINK`, and rebuild.
4. Try it with card `4242 4242 4242 4242`, any future date and any CVC.

> A test payment **does not change the subscriber's balance**. Real payments need the server to create the
> payment session with the correct amount and to confirm it through a Stripe webhook. Never rely on the app
> to confirm a payment.

## GitHub secrets (all optional)

| Secret | Purpose |
|---|---|
| `GOOGLE_SERVICES_JSON_BASE64` | `base64 -w0 google-services.json`, enables notifications |
| `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` | Release signing |

Without a signing key the release APK is left unsigned. Never commit a key to the repository.

The application id is the same as the Flutter app's (`com.gazahub.gazahub_app`). Updating over it needs the
same signing key, and users will have to sign in again.

## Security

In the app:

- The login token and the cached notifications are encrypted with AES-GCM, using a key held in the Android
  Keystore. App data is not backed up.
- HTTPS only. Redirects to another host, and from https to http, are not followed.
- Signing out for any reason removes the token and the push registration.
- Data carried by a notification intent is treated as untrusted input.
- Payments and sales are not sent twice on a double tap.

The app cannot guarantee the following; the **server** must:

- Authorize every admin route, and show subscribers only their own data.
- Validate prices and amounts.
- Never send internal ticket notes to subscribers.
- Rate-limit sign-in and order creation.

CI runs unit tests, lint, a UI test over every screen on an emulator, a launch test of the release build,
CodeQL, and a check of shipped libraries against [OSV](https://osv.dev).

## Layout

```
core/   Plain Kotlin: API client, formatting and models (with tests)
app/    Android: data / push / ui
```

The Cairo font is licensed under the SIL Open Font License (`licenses/Cairo-OFL.txt`).
