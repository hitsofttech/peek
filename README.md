# Vista for Android

Vista is a GPL-3.0 fork of [Peek](https://github.com/RtiM0/peek). It retains the Kotlin/Compose post viewer, media player, link resolver and recent-media cache. The Android application ID is `com.hitsofttech.vista`.

Home opens without an account. It interleaves public media from locally followed usernames and starter accounts (Behold, NASA, National Geographic and Instagram), and includes previously resolved posts. Open Accounts, enter a username, and tap Follow on its profile. Following is stored on the device and never changes an Instagram account.

Available Stories appear above the feed. Swipe horizontally in the story viewer and vertically in Reels. Public Instagram responses determine whether profile media, video streams and stories are available. When Instagram limits requests, two licensed featured Reels still appear. The Behold starter photos use its [published example JSON feed](https://behold.so/docs/json-feeds/). These selections are editorial recommendations. No archived item is presented as a current Story. The app does not supply Instagram personalization or guarantee anonymous access.

Build with JDK 17 and Android SDK 36 using `gradlew.bat :app:assembleDebug :app:testDebugUnitTest`. The debug APK is in `app/build/outputs/apk/debug/`. On Android 12 and newer, use Settings → Apps → Vista → Open by default to select the supported Instagram domains. If another app owns them, first disable its association. Vista also accepts shared post links.

## Featured media

The videos stream from Wikimedia Commons. Each original Instagram permalink opens in the viewer. The app plays the Commons file without modifying it.

- [BR-MEA3 balloon video by golfierballons](https://commons.wikimedia.org/wiki/File:BR-MEA3_Ballon_Video.webm), [CC0](https://creativecommons.org/publicdomain/zero/1.0/), [Instagram Reel](https://www.instagram.com/reel/C_D4p1yOZE8/).
- [British Airways Flight 5390 by Zac Naoum and PunkeyDoodles8 for the Wikimedia Foundation](https://commons.wikimedia.org/wiki/File:British_Airways_Flight_5390_by_Zac_Naoum_and_PunkeyDoodles8_for_the_Wikimedia_Foundation.webm), [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), [Instagram Reel](https://www.instagram.com/reel/DZVaWrRtSy-/).

## Android verification

The JVM suite covers URL routing and Peek’s resolver and cache behavior. Compose instrumentation exercises clipboard navigation and both swipe directions. The gesture tests use controlled media so they can run without an Instagram session. Run `gradlew.bat :app:testDebugUnitTest :app:connectedDebugAndroidTest` with a connected device. On emulators that show Android’s native-library compatibility notice, dismiss it before testing clipboard access, which requires window focus.

The public feed was also checked on a fresh emulator install. The publisher’s photos appeared on Home, the first featured Reel rendered frames, and a vertical swipe selected the second Reel. Live Stories require Instagram to return current media to the signed-out device.
