# Google Play Console Declarations — AgentPro CRM

**Package Name:** `com.aistudio.agentprocrm.kvnxtr`
**Support / Privacy Contact:** `satyamrajpoot1286@gmail.com`
**Last Prepared:** December 25, 2026

> **Important:** AI Studio cannot log into your Google Play Console or publish an external HTTPS website for you. Use the exact files and answers below to complete those two browser steps in ~5 minutes.

---

## Step A: Host Your Privacy Policy URL (Free, ~2 minutes)

Upload `docs/privacy-policy.html` using **any** free static HTTPS host:

### Option 1 — GitHub Pages (Fastest)
1. Push this project to GitHub (or upload `docs/privacy-policy.html` as `index.html` in a new public repo like `agentpro-crm-privacy`).
2. In the GitHub repo, open **Settings → Pages**.
3. Under **Build and deployment**, set **Source** to `Deploy from a branch`, **Branch** to `main`, folder `/ (root)` or `/docs`.
4. Copy the live HTTPS URL (e.g., `https://<username>.github.io/agentpro-crm-privacy/privacy-policy.html`).
5. Paste that URL into:
   - **Play Console → App content → Privacy policy**
   - **Play Console → App content → Data safety → Privacy policy URL**

### Option 2 — Netlify Drop / Cloudflare Pages / Firebase Hosting
Drag and drop `docs/privacy-policy.html` (renamed to `index.html`) to Netlify Drop to receive an instant HTTPS URL.

---

## Step B: Google Play Data Safety Form (Copy-Paste Answers)

Based directly on `app/build.gradle.kts`, `AndroidManifest.xml`, `firebase-blueprint.json`, and `AgentAiAssistant.kt`.

### Overview Questions
| Question | Answer |
| :--- | :--- |
| Does your app collect or share any of the required user data types? | **Yes** |
| Is all of the user data collected by your app encrypted in transit? | **Yes** (HTTPS/TLS via Firebase & Google Identity) |
| Do you provide a way for users to request that their data is deleted? | **Yes** — In-app deletion (`Settings & Privacy → Delete All Account Data`) + email request (`satyamrajpoot1286@gmail.com`). Provide your hosted Privacy Policy URL (deletion section) or a dedicated deletion URL. |
| Independent security review badge (optional)? | Leave **No** unless you have a third-party MASA audit. |

### Data Types Collected (None Sold / No Ad Sharing)

1. **Personal info → Name**
   - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Required** (for Google Sign-In profile & advisor-entered client records)
   - Purposes: **App functionality**, **Account management**
2. **Personal info → Email address**
   - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Required** (Google Sign-In)
   - Purposes: **App functionality**, **Account management**
3. **Personal info → User IDs**
   - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Required** (Firebase Auth UID for per-agent Firestore isolation)
   - Purposes: **App functionality**, **Account management**, **Fraud prevention, security, and compliance**
4. **Personal info → Phone number**
   - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Optional** (agent profile & client/lead records)
   - Purposes: **App functionality**
5. **Personal info → Address**
   - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Optional** (client profile notes entered by agent)
   - Purposes: **App functionality**
6. **Personal info → Other info**
   - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Optional** (advisor code, branch, DOB/anniversary, nominee info, consent flags, family links)
   - Purposes: **App functionality**
7. **Financial info → Other financial info**
   - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Optional** (agent-entered policy premium amounts, sum assured, confirmed paid receipts, commission configs & credited commission ledger — no bank accounts/cards processed)
   - Purposes: **App functionality**
8. **Health and fitness → Health info** *(Declare conservatively!)*
   - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Optional** (only if an agent enters medical appointment follow-up status/notes in Servicing Trackers; masked in UI & redacted before AI calls)
   - Purposes: **App functionality**
9. **Messages → Other in-app messages**
   - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Optional** (agent-created message templates, logs, and optional AI assistant chat/summary history)
   - Purposes: **App functionality**
10. **Photos and videos → Photos** / **Files and docs → Files and docs**
    - Note: Original scanned images/PDFs stay **on-device only** in app-private storage (never uploaded to Firebase Storage). Metadata (filename, MIME type, SHA-256 checksum, OCR status) is saved to Firestore. Declare **Files and docs → Collected: Yes (Optional), Shared: No, Purpose: App functionality** so OCR metadata and optional extracted-text AI analysis are accurately disclosed.
11. **App info and performance → Diagnostics** (if applicable via Firebase App Check / reCAPTCHA Enterprise)
    - Collected: **Yes** | Shared: **No** | Ephemeral: **Yes** (or **No** for App Check token logs) | Required/Optional: **Required**
    - Purposes: **Fraud prevention, security, and compliance**
12. **Device or other IDs → Device or other IDs** (Firebase App Check / Google Sign-In SDK attestation)
    - Collected: **Yes** | Shared: **No** | Ephemeral: **No** | Required/Optional: **Required**
    - Purposes: **Fraud prevention, security, and compliance**, **Account management**

### Data Types NOT Collected (Leave Unchecked)
- Location (Approximate / Precise)
- Financial: User payment info / Credit score / Purchase history
- Contacts (no `READ_CONTACTS` permission)
- SMS or MMS (no `READ_SMS`/`SEND_SMS` permission)
- Call logs, Audio, Calendar, Web browsing, Installed apps, App activity analytics (no Analytics/Crashlytics SDK added)

---

## Step C: Content Rating (IARC Questionnaire Answers)

- **Category:** **Utility, Productivity, Communication, or Other**
- **Email address:** `satyamrajpoot1286@gmail.com`
- **Violence, Sexuality, Profanity, Controlled Substances, Gambling:** **No** to every question.
- **User interaction / Share location:** **No** (no public chat, no user-to-user marketplace, no location sharing).
- **Digital purchases / In-app purchases:** **No**
- **Web browser / Unrestricted web access:** **No**
- **Expected Rating:** **Everyone (US) / Rated for 3+ (IARC/PEGI/India)**

---

## Step D: Other Required Play Console App Content Declarations

| Section | Answer |
| :--- | :--- |
| **Ads** | **No**, my app does not contain ads. |
| **Target audience & content** | **18 and over** (business productivity tool for adult insurance advisors). |
| **News app** | **No** |
| **COVID-19 contact tracing / status** | **No** |
| **Government apps** | **No** — AgentPro CRM is an independent app, NOT affiliated with LIC of India or any government agency. |
| **Financial features** | Select **"My app doesn't provide any financial features"** (it is a personal CRM/record-keeping utility; it does **not** issue loans, process payments, execute trades, or connect to banking APIs). If asked about personal record-keeping, note it is advisor record-tracking only. |
| **Health apps** | Select **"No"** (medical servicing tracker is strictly advisor appointment scheduling notes, not medical diagnosis, treatment, or clinical advice). |
| **App access (for reviewers)** | Select **"All or some functionality in my app is restricted"** → Google Sign-In is required. Explain clearly: *"Reviewers may sign in with any Google account via Credential Manager Google Sign-In. Each account starts with an isolated empty workspace; reviewers can immediately create test clients, policies, leads, tasks, scans, and test the AI Daily Summary."* |
| **Foreground services / Exact alarms** | None declared (`POST_NOTIFICATIONS` and `CAMERA` are the only runtime permissions). |
