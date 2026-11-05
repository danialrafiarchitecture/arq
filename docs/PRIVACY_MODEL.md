# Privacy model

No account, remote database, advertising or cloud AI endpoint is configured. The final manifest explicitly removes INTERNET and ACCESS_NETWORK_STATE, including permissions contributed by dependencies. Receipt OCR uses a bundled local model. No financial records, OCR text or balances are intentionally logged.

The app-private database uses SQLCipher. A cryptographically random 256-bit database password is encrypted with an Android Keystore AES-GCM key; only the wrapped key is stored in private preferences. Android cloud backup is disabled because copying the encrypted database without its device-bound key is not a usable backup strategy.

Optional device authentication uses BiometricPrompt with strong biometrics or the device credential. It relocks after one minute in the background and on cold launch. This is an app access control, not a claim that a running/root-compromised device can never expose decrypted data. An independent Ledger PIN is not included.

Portable backups use PBKDF2-HMAC-SHA256 (210,000 iterations), random 16-byte salt, AES-256-GCM, random 12-byte nonce and authentication tag. The user supplies a password of at least 10 characters. Passwords are not saved by the app. Restore validates before replacing tables atomically. Password loss cannot be recovered.

CSV exports are deliberately unencrypted and warned about in the UI. Calendar export uses generic reminders without names or amounts; calendar apps may sync their own content. The user selects and confirms insertion. Original gallery images remain where the user stored them; Ledger only reads them and keeps no copy.
