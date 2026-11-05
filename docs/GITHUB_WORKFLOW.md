# GitHub progress tracking

Private repository: https://github.com/danialrafiarchitecture/arq

The main branch tracks the working application source, tests, Gradle wrapper, local build/preview scripts and reviewed patch notes. Each completed patch receives a descriptive commit after relevant checks. Future work must follow AGENTS.md and verify successful push.

Local financial backups, receipt images, raw feedback/training exports, encryption passwords, signing keys, SDK/tool downloads, model weights, caches and APKs are excluded. They are not needed to reconstruct the source history. APKs can be published as separate release assets when requested.

For a fresh checkout, install Java 21 and an Android SDK, set ANDROID_HOME or create local.properties from local.properties.example, then use the Gradle wrapper. Local scripts may bootstrap their own tools; those downloads are not committed.

Initial import captures the current source state; it does not reconstruct historical commits for earlier patches. Earlier version notes are retained as documentation where available.
