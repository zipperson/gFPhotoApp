# Siyot backend

Firebase Cloud Functions that power the paid AI coach. The app never sees your
OpenAI key: it asks these functions, which check the user's credits first.

| Function | What it does |
|---|---|
| `getBalance` | Returns the user's credits. A new user is created with 3 free credits. |
| `analyzeScene` | Spends 1 credit, calls OpenAI with the photo, returns the advice. Refunds the credit if OpenAI fails. |
| `redeemPurchase` | Verifies a Google Play subscription with Google and grants that plan's credits, once per billing period. |

Everything lives in region `asia-southeast1`. The database is closed to the app
(`firestore.rules` denies all access); only these functions can change balances.

> This code was written without being able to run `npm install`, deploy, or test
> against Firebase or Google Play. The pure logic (credits, redeeming, Play
> response parsing, prompt) has unit tests; run them first. Expect to fix small
> things the first time you deploy, such as package versions.

## Plans and credits

| Base plan id | Price | Credits per month |
|---|---|---|
| `starter` | ₱99 | 100 |
| `basic` | ₱199 | 300 |
| `pro` | ₱399 | 700 |
| `premium` | ₱699 | 1,300 |

Rules: 1 credit per AI request. 3 free credits once per new user, they never
expire. Plan credits reset every billing period and do not roll over. Plan
credits are spent before free credits. The numbers live in `src/credits.ts` and
must match `CreditPlan` in the Android app (`domain/credits/Credits.kt`).

## One-time setup

1. **Firebase project.** Create one at <https://console.firebase.google.com>.
   Upgrade to the Blaze (pay as you go) plan, which Cloud Functions needs. Put
   your project id in `backend/.firebaserc`.
2. **Authentication.** Enable the *Anonymous* sign-in provider.
3. **Firestore.** Create a database (Native mode) in `asia-southeast1`.
4. **Add the Android app.** Package name `com.syot`. Add your debug and release
   SHA-256 fingerprints. Download `google-services.json` into `app/`
   (it is gitignored). Without this file the app builds, but the AI coach says
   it's unavailable.
5. **App Check.** In Firebase > App Check, register the Android app with the
   *Play Integrity* provider, then **enforce** it for Cloud Functions. For debug
   builds, run the app once, find the debug token in Logcat (search
   `DebugAppCheckProvider`), and add it under *Manage debug tokens*.
6. **OpenAI key.** Set it as a secret (it is never stored in code):
   ```
   cd backend
   firebase functions:secrets:set OPENAI_API_KEY
   ```
   Set a monthly spend limit on your OpenAI account too.
7. **Install, test, deploy.**
   ```
   cd backend/functions
   npm install
   npm test
   cd ..
   firebase deploy --only functions,firestore
   ```

## Google Play setup

1. Create the app `com.syot` in the Play Console and upload a build to an
   internal testing track (subscriptions can't be created until a build with the
   billing permission is uploaded).
2. **Monetize > Subscriptions**: create ONE subscription with product id
   `siyot_ai`. Add four **base plans**, each *monthly, auto-renewing*, with the
   ids `starter`, `basic`, `pro`, `premium` and the prices above in PHP. Do not
   add free trials or promo offers (the app shows only offers without an offer id).
3. **Let the server read purchases.** In the Play Console go to
   *Users and permissions*, invite the Cloud Functions service account
   (`<project-id>@appspot.gserviceaccount.com`, or the account the functions run
   as), and give it access to the app with permission to view orders and manage
   subscriptions. In Google Cloud, enable the *Google Play Android Developer API*
   for the same project.
4. Add yourself under *License testing* to buy plans without being charged.

## What to watch

- **OpenAI cost.** The server logs the real token counts for every request
  (`openai usage` in the function logs). Compare them with the price of
  `gpt-4o-mini` on OpenAI's pricing page and your credit prices. The image is sent
  at low detail to keep each request cheap.
- **Free-credit abuse.** Free credits are tied to an anonymous account, so
  reinstalling gives a new account and 3 more credits. App Check (Play Integrity)
  stops scripts and emulators; a determined person with real devices could still
  farm a few credits. If it becomes a problem, add Play Integrity's device recall.
- **Renewals.** Credits for a new month are added when the app next starts or
  opens the plans screen (it re-checks the user's purchases). For instant
  top-ups and handling of refunds or revocations, add Google Play real-time
  developer notifications later.
- **Rate limit.** 10 AI requests per user per minute, and `maxInstances: 20`
  caps how much traffic can run at once.
