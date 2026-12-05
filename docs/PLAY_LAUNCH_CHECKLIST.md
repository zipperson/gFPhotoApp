# Siyot: Google Play launch checklist

Siyot is a free app with an optional tip jar. No server, no Firebase, no AI.

## Before the first upload

- [ ] Build and test on a phone: `.\gradlew.bat testPlayDebugUnitTest installPlayDebug`.
      Always ship the **play** flavor to Google Play. The github flavor's bank QR
      code breaks Play's payments policy.
- [ ] **Signing.** Create the upload keystore and a `keystore.properties` file
      (both are gitignored), and back the keystore up. Enrol in Play App Signing.
      ```
      keytool -genkeypair -v -keystore app\release.jks -alias siyot -keyalg RSA -keysize 2048 -validity 10000
      ```
      `keystore.properties` (repo root) holds four lines: `storeFile=app/release.jks`,
      `storePassword=...`, `keyAlias=siyot`, `keyPassword=...`.
- [ ] Build the release bundle: `.\gradlew.bat bundlePlayRelease`, and test the
      *release* build on a phone (R8 shrinking can break things debug hides).

## Play Console

- [ ] Create the app `com.syot` (the package id can't change after this).
- [ ] Store listing: name Siyot, short and full description, phone screenshots,
      feature graphic 1024 x 500, icon 512 x 512 (`docs/play-store-icon-512.png`).
- [ ] **Free app.** Set the price to Free. Mention "Optional tips" in the
      description, since the listing will show "In-app purchases".
- [ ] **Privacy policy URL**: host `docs/PRIVACY_POLICY_DRAFT.md` after filling it in.
- [ ] **Data safety form.** Siyot collects and shares no user data. Photos stay on
      the device. Purchases (tips) are handled by Google Play.
- [ ] Content rating questionnaire. Target audience.

## Tip jar (Monetize > In-app products)

Tips only appear in the app once these exist and a build has been uploaded to a
testing track. Create three **one-time products**:

| Product id | Suggested name | Suggested price |
|---|---|---|
| `siyot_tip_small` | Small tip | ₱49 |
| `siyot_tip_medium` | Buy me a coffee | ₱99 |
| `siyot_tip_large` | Big thanks | ₱249 |

Prices are up to you; the app shows whatever Google Play charges. The ids must
match exactly. Add yourself under *License testing* to try a tip without being
charged.

## Testing track

- [ ] **Closed testing.** New personal developer accounts must run a closed test
      with real testers for a minimum period before they can apply for production
      access. Check the current requirement in the Play Console help.

## Known behaviours

- The camera supports portrait and landscape.
- The ".5" zoom chip only appears on phones that let apps use their ultra-wide camera.
