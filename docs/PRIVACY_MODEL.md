# Privacy model

Current scope: arq. v0.3.2. No arq. server account, remote financial database, advertising integration or cloud model-inference endpoint is configured in the application. The manifest **does include INTERNET and ACCESS_NETWORK_STATE** for optional AI model downloads; previous wording that these permissions were removed was outdated. Model files are downloaded from the configured HTTPS model sources and checked against their expected hashes. Receipt OCR is bundled; voice input uses Android’s on-device speech-recognition API where available.

Auto Capture processes notifications locally after explicit opt-in and Android notification access. Android grants broad access; arq. filters selected source packages locally. It persists minimum structured transaction evidence and drafts, not a complete raw-notification archive. Recognized OTP/password/security-code messages are rejected before evidence persistence. Capture code does not transmit notification content to an external service. Its diagnostic flags contain generic state/reason information. This source review is not an independent audit of every SDK or a Google policy certification.

Local AI chats, drafts and optional diagnostic/feedback files can contain financial context. Keep exports and development artifacts private. User-requested backups, CSV exports, calendar actions and sharing can move data outside app-private storage; these are distinct from capture processing.

The app-private database uses SQLCipher. A cryptographically random 256-bit database password is encrypted with an Android Keystore AES-GCM key; only the wrapped key is stored in private preferences. Android cloud backup is disabled because copying the encrypted database without its device-bound key is not a usable backup strategy.

Optional device authentication uses BiometricPrompt with strong biometrics or the device credential. It relocks after one minute in the background and on cold launch. This is an app access control, not a claim that a running/root-compromised device can never expose decrypted data. An independent Ledger PIN is not included.

Portable backups use PBKDF2-HMAC-SHA256 (210,000 iterations), random 16-byte salt, AES-256-GCM, random 12-byte nonce and authentication tag. The user supplies a password of at least 10 characters. Passwords are not saved by the app. Restore validates before replacing tables atomically. Password loss cannot be recovered.

CSV exports are deliberately unencrypted and warned about in the UI. Calendar export uses generic reminders without names or amounts; calendar apps may sync their own content. The user selects and confirms insertion. Original gallery images remain where the user stored them; Ledger only reads them and keeps no copy.


## Notification access and distribution

Listener access and outgoing Android notification permission are separate. Auto Capture starts disabled and Manual Review is the default. Smart Auto needs separate opt-in and confirmed bounded patterns. Reading, rejecting or archiving a notice does not approve a transaction. Android may conceal sensitive source content; arq. reports that condition without guessing an amount.

Direct-download APKs with notification-listener declarations can be blocked by Google Play Protect under its documented sensitive-permission protection. APK signature validation, emulator/ADB installation and functional tests do not establish Play Protect approval. A user-reported v0.3.2 installation block is under preparation for review; see [review status](security/PLAY_PROTECT_REVIEW.md). No Google approval or exemption is claimed.
