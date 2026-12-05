# Siyot: Google Play launch checklist

Things the code can't do for you. Tick them off in order.

## Before the first upload

- [ ] **Install Android SDK Platform 36** (SDK Manager). The project now compiles and
      targets API 36, which Google Play requires for new apps.
- [ ] Build and run on your phone: `.\gradlew.bat testDebugUnitTest assembleDebug`.
- [ ] **Logo.** Send the square PNG (1024 x 1024). I'll turn it into the adaptive icon.
- [ ] **Signing.** Create the upload keystore and a `keystore.properties` file
      (both are gitignored), and back the keystore up. Enrol in Play App Signing.
      ```
      keytool -genkeypair -v -keystore app\release.jks -alias siyot -keyalg RSA -keysize 2048 -validity 10000
      ```
      `keystore.properties` (repo root) holds four lines: `storeFile=app/release.jks`,
      `storePassword=...`, `keyAlias=siyot`, `keyPassword=...`.
- [ ] Build the release bundle: `.\gradlew.bat bundleRelease`, and test the
      *release* build on a phone (R8 shrinking can break things that debug hides).
- [ ] Deploy the backend and finish `backend/README.md` (Firebase + Play setup).
- [ ] Add `app/google-services.json`.

## Play Console

- [ ] Create the app `com.syot` (the package id can't change after this).
- [ ] Store listing: name Siyot, short and full description, screenshots (phone),
      feature graphic 1024 x 500, icon 512 x 512.
- [ ] **Privacy policy URL**: host `docs/PRIVACY_POLICY_DRAFT.md` (after filling it in).
- [ ] **Data safety form.** Declare, for the AI coach: *Photos* are sent off the
      device (processed, not stored), purpose App functionality. *Purchase
      history* and a *user id* are collected for the credits. Payment info is
      handled by Google Play. Data is encrypted in transit.
- [ ] Content rating questionnaire. Target audience (not for children).
- [ ] Subscriptions: product `siyot_ai` with base plans `starter`, `basic`, `pro`,
      `premium` (see `backend/README.md`).
- [ ] **Closed testing.** New personal developer accounts must run a closed test
      with real testers for a minimum period before they can apply for production
      access. Check the current requirement in the Play Console help.

## Known behaviours to be aware of

- Targeting API 36 means Android ignores the portrait lock on large screens
  (tablets, foldables). The camera UI is designed for portrait phones.
- The Subscription UI shows the price Google Play returns, in the buyer's currency.
  The peso list prices in the app are only used for the "per credit" hint.
