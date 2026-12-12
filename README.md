# Vista for Android

Vista is a GPL-3.0 fork of [Peek](https://github.com/RtiM0/peek). It retains the Kotlin/Compose post viewer, media player, link resolver and recent-media cache. The Android application ID is `com.hitsofttech.vista`.

Home opens without an account. Use Search to enter a username or profile URL. Tap Follow to save the creator on this device. On the next launch, Following shows available media from those creators. For you includes suggestions and previously resolved posts. The profile and feed show a notice when Instagram declines a signed-out request.

## Vista 1.2.1

- **Reels** ranks followed creators first. Within each source group it favors unwatched videos, rotates creators, and uses local likes, saves and watch history to choose the order. Previously watched clips return oldest first within each creator. Tap the Reels heading for Following only. The order updates on a new visit or refresh.
- **Profile → Video history** lists playback sessions with the device date and time. Opening a thumbnail does not add a session. Clear removes local watch events after confirmation. The Video links tab lists discovered videos. A public profile has its own Video links button.
- **Indexing** starts when opening a profile or loading followed accounts. Vista follows available pages while the app process runs. SQLite stores permalinks, previews, media URLs and carousel positions locally. Signed URLs can expire. A stopped or restricted source can leave gaps.
- **Comments** opens public comment threads on posts, Reels and the viewer. Available replies and subsequent pages depend on the source. Likes, saves and follows stay local.
- **Facebook** has separate code under `data/facebook` and `ui/facebook`. Open Profile → Facebook pages, or share a supported Facebook URL. The page viewer depends on Facebook allowing anonymous access. Instagram code lives in `data/instagram` and `ui/instagram`.

Available Stories appear above the feed. Swipe horizontally in the story viewer and vertically in Reels. Public Instagram responses determine whether profile media, video streams and stories are available. When Instagram limits requests, two licensed featured Reels still appear. The Behold starter photos use its [published example JSON feed](https://behold.so/docs/json-feeds/). These selections are editorial recommendations. No archived item is presented as a current Story. The app does not supply Instagram personalization or guarantee anonymous access.

Build with JDK 17 and Android SDK 36 using `gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest`. The debug APK is in `app/build/outputs/apk/debug/`. On Android 12 and newer, use Settings → Apps → Vista → Open by default to select supported domains. Another app may already own a domain. Vista also accepts shared links.

## Featured media

The videos stream from Wikimedia Commons. Each original Instagram permalink opens in the viewer. The app plays the Commons file without modifying it.

- [BR-MEA3 balloon video by golfierballons](https://commons.wikimedia.org/wiki/File:BR-MEA3_Ballon_Video.webm), [CC0](https://creativecommons.org/publicdomain/zero/1.0/), [Instagram Reel](https://www.instagram.com/reel/C_D4p1yOZE8/).
- [British Airways Flight 5390 by Zac Naoum and PunkeyDoodles8 for the Wikimedia Foundation](https://commons.wikimedia.org/wiki/File:British_Airways_Flight_5390_by_Zac_Naoum_and_PunkeyDoodles8_for_the_Wikimedia_Foundation.webm), [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), [Instagram Reel](https://www.instagram.com/reel/DZVaWrRtSy-/).

## Android verification

See [VISTA-QA.md](VISTA-QA.md) for the frozen emulator passes, APK hashes, controlled Android checks and open issues. The instrumentation suite includes a controlled SQLite and ranking test in `VistaLibraryTest`. Install the app and Android test APKs on an emulator, then run `adb -e shell am instrument -w -e class com.mustafashakir.peek.VistaLibraryTest com.hitsofttech.vista.test/androidx.test.runner.AndroidJUnitRunner`.

The public feed was also checked on a fresh emulator install. The publisher’s photos appeared on Home, the first featured Reel rendered frames, and a vertical swipe selected the second Reel. Live Stories require Instagram to return current media to the signed-out device.
