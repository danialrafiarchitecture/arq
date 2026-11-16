# Play Protect review — arq. v0.3.2

Status on **16 November 2026: prepared, not submitted; no Google approval verified**. The user selected retaining Auto Capture and preparing a Google review. The original APK, package, certificate and version remain unchanged. This is a distribution/assessment follow-up, not a new app build or a claim that the block is fixed.

## Diagnosis and limits

The supplied screenshot says “App blocked to protect your device” and describes sensitive-data risk. Google documents this warning for internet-downloaded APKs declaring sensitive capabilities, including notification listeners. arq.’s merged APK declares its notification listener, matching that documented mechanism. This is an inference from the screenshot plus manifest, not a Google verdict for this exact file hash. The screenshot does not establish which file/hash was installed on the phone.

Official guidance: [Google Play Protect developer guidance](https://developers.google.com/android/play-protect/warning-dev-guidance). Review can be requested through [the official appeal form](https://support.google.com/googleplay/android-developer/contact/protectappeals). Submission requires the developer’s accurate identity and whatever evidence the signed-in form requests. Approval, exemption, turnaround time and future installation success are not guaranteed.

## Exact artifact to submit

| Field | Verified value |
| --- | --- |
| Package | `com.ledgerai.personal` |
| Version | `0.3.2`, code `26` |
| APK | `arq-v0.3.2.apk`, 149,327,531 bytes |
| SHA-256 | `698f579bb54d69b99f5294a8c7d7f6a1a002b93dae719d351f37e9b4f0e36e4f` |
| Binary source commit | `bcefc57e085424d15d34b802c8c146a4e7f07877` |
| Signing certificate SHA-256 | `fd27dee49148f69db74ea1b1268f859355624df6049a1113b9da65a7e445cc87` |
| Certificate subject | `C=US, O=Android, CN=Android Debug` |
| Debuggable flag | false |
| APK v2 signature / ZIP CRC / standard ZIP header | verified / passed / present |

The existing certificate subject is disclosed accurately: this is not claimed to be a registered Play/production signing identity. Replacing it blindly would break update compatibility and is not a demonstrated solution to this warning. No key was replaced or exported.

The merged APK requests neither READ_SMS nor RECEIVE_SMS, declares no accessibility service, and requests neither REQUEST_INSTALL_PACKAGES nor QUERY_ALL_PACKAGES. Its notification-listener service is protected by Android’s BIND_NOTIFICATION_LISTENER_SERVICE binding permission. POST_NOTIFICATIONS controls arq.’s outgoing notices, not access to other apps’ notifications.

## Capability rationale reviewed against source

Auto Capture is optional and disabled initially. A prominent disclosure explains Android’s broad notification access, selected-source filtering, local persistence and OTP/password rejection before opening Android’s grant screen. Users choose sources and funding-account mappings. Manual Review is the default; Smart Auto has separate opt-in and bounded confirmed patterns. Capture does not hide or cancel source apps’ notices, launch payment activities or log into bank accounts.

Minimal evidence/drafts are encrypted in the app-private SQLCipher database. Capture does not send notification content to a cloud endpoint. INTERNET is retained for optional model downloads; CAMERA and RECORD_AUDIO serve explicit receipt/voice actions. See the corrected [privacy model](../PRIVACY_MODEL.md). Whole-app SDK behavior, policy compliance and absence of all possible malware have not been independently certified.

Previous functional checks were 300 JVM tests plus native review, background/privacy, upgrade and layout checks. Background mechanics used a temporary emulator-only sensitive-notification app-op; stock redaction was tested separately. That grant is not a production capability and those tests are not Google approval or physical Samsung battery-life evidence.

## Prepared materials and handoff

The ignored local folder `deliverables/ARQ-v0.3.2-review/` contains the exact APK, checksum, extracted manifest/permissions/signature output, evidence JSON, English review drafts and the user-provided blocking screenshot. A ZIP bundle sits alongside the folder. No signing key, account token, personal ledger or banking credential is included. User screenshots and the full bundle are not committed or newly uploaded to GitHub.

The review request asks Google to examine this exact APK and, if the use/distribution is still blocked, identify the applicable requirements. It does not assert prior approval or an entitlement to an exception. The developer must confirm the blocked file/hash, supply accurate Google-account/contact information, review the submission and send it through the official channel. A private GitHub download link is not assumed to be accessible to Google reviewers; no public hosting or access token is provided.

The automated web reader could not load the form because Google redirected it to an automated-access restriction page. No form was filled and no request was sent. Local evidence preparation is complete; the external classification/installability issue remains unresolved until actual review and verification.
