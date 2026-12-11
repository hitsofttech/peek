# Vista for Android

Vista is a GPL-3.0 fork of [Peek](https://github.com/RtiM0/peek). It retains the Kotlin/Compose post viewer, media player, link resolver and recent-media cache. The Android application ID is `com.hitsofttech.vista`.

Home opens without an account. It interleaves public media from locally followed usernames and three starter accounts (NASA, National Geographic and Instagram), and includes previously resolved posts. Open Accounts, enter a username, and tap Follow on its profile. Following is stored on the device and never changes an Instagram account.

Available Stories appear above the feed. Swipe horizontally in the story viewer and vertically in Reels. Public Instagram responses determine whether profile media, video streams and stories are available. Requests that require a session or encounter rate limits may leave a new installation with an empty feed. The app does not supply Instagram personalization or guarantee anonymous access.

Build with JDK 17 and Android SDK 36 using `gradlew.bat :app:assembleDebug :app:testDebugUnitTest`. The debug APK is in `app/build/outputs/apk/debug/`. On Android 12 and newer, use Settings → Apps → Vista → Open by default to select the supported Instagram domains. If another app owns them, first disable its association. Vista also accepts shared post links.
