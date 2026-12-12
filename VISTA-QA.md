# Vista Android issue register

## Baseline

Version 1.1.0 (2), commit `645d191`, APK SHA-256 `16CB0B59D38117C6F49B4AB655C710FCE00C4A91262717AD5BD28607492AE69E`. Read-only Small_Phone emulator, 720 × 1280, package `com.hitsofttech.vista`. Installed over version 1.0.1, inspected the UI with Android accessibility dumps, launched package-scoped Android intents, followed NASA, force-stopped and cold-launched the app. No source edits during testing.

| ID | Observed behavior | Acceptance check |
|---|---|---|
| 01 | Public links for @nasa and @natgeo reached their named profile screens, both with “Could not load this public profile” and zero posts and reels. | Show real author media when supplied. Distinguish unavailable data from verified zero counts. |
| 02 | @nasa remained in Following across a force-stop. Home led with @behold.social publisher content. No current NASA items appeared. | Automatically load followed media on launch and distinguish suggestions from the followed feed. |
| 03 | The direct /stories/nasa/ view reported the story unavailable without login. Home showed Quick peek but no verified live Story. No active story could be independently established. | Show and open current Stories for followed creators when available. Distinguish failure from a valid empty response. |
| 04 | Reels swiped from @golfierballons (1/2) to @wikipedia (2/2), both Commons selections. No followed-account reels or account library appeared. | Automatically synchronize and retain discovered account video links, including subsequent pages where provided. |
| 05 | After browsing both Reels, Profile still showed zero Recent with no watch timestamps or watch-history screen. | Record actual playback with local date/time, reopen the video, retain across relaunch and avoid recording previews. |
| 06 | The Reel interaction offered Viewer. A direct C_D4p1yOZE8 link opened a Commons preview with a Thread reporting 0 comments. Live comments and replies could not be confirmed. | Expose comments from the relevant media, show real entries and replies when available, indicate unsupported sources and distinguish unknown counts from zero. |
| 07 | Android could not resolve the package-scoped https://www.facebook.com/NASA/ intent. | Reach a separate public Facebook page surface using valid Facebook links. |
| 08 | The 16 KB compatibility notice was present at upgrade from 1.0.1. Dismissing it enabled app interaction. | Check the updated build on the same emulator for any recurring notice. |

Baseline passes include signed-out launch, local follow persistence, package-scoped Instagram routing, a publisher photo in Home and vertical Reel navigation. Routing tests did not establish system-wide default association.

## Planner handoff

1. **P0 · 01–04** Load followed accounts first on launch and sync a profile when opened. Follow the source’s pagination while it yields new cursors. Store canonical video links by account and media ID in SQLite. Keep earlier discoveries on a failed refresh. Show available cached media immediately, identify suggested items, and exclude expired Stories. Use separate states for a successful empty response, restricted access and a failed request.
2. **P0 · 05** Save the local viewing time once per actual playback session in Reels, video Stories and the full player. Add a newest-first watch history with dates, times and a way to reopen each item.
3. **P1 · 06–07** Connect comment icons to the corresponding post’s thread with replies, pagination and a clear unavailable state. Route validated links from Android, sharing and paste into separate Instagram and Facebook public-page screens.
4. **P2 · 08** Recheck installation and launch for Android’s compatibility notice.

## Retest protocol

Freeze the candidate APK and record its version and digest before emulator testing. Upgrade over the baseline, confirm existing follows, then cold-start twice. Compare owner names and links in Following, Reels and Stories with media actually returned by each source. Check duplicate suppression after refresh and the account library after restart. Test a preview without playback, a completed first frame, replay and history reopening. Check comments on a real post and a limited source. Exercise both domains, a lookalike domain and Back. Record pass, fail or blocked against each ID here. Close the test pass before editing code, then repeat on the next build. A rate limit or login prompt leaves live-content verification blocked.

## Frozen emulator retest · Vista 1.2.0 (3)

Upgraded the existing read-only Small_Phone emulator in place. The SHA-256 hash was `638EB232AFC474B1CFB0D9A616C766796528DA865AC74ACAA3E979E5C4077AFF` before and after testing. No build, source edits or app-data resets during this pass. The Android crash log showed no Vista fatal exception.

| ID | Result | Emulator evidence |
|---|---|---|
| 01 | Partial, live access blocked | Both @nasa and @natgeo showed unknown counts and explicit signed-out restrictions. The @behold.social publisher profile loaded six photos and zero Reels. |
| 02 | Pass for available content | NASA remained followed through upgrade. Following opened by default and excluded recommendations. After following @behold.social and cold-starting, its publisher photo appeared automatically alongside an explicit NASA status. |
| 03 | Blocked | The /stories/nasa/ screen reported unavailable without login. No live Story playback was established. |
| 04 | Partial | Video links showed two distinct featured entries before and after restart. The tested Instagram accounts provided no video pages. Full live-account pagination remains unverified. |
| 05 | Pass for Reel and player | Watched showed one @golfierballons session at 12:48:36 PM IST, December 12. It survived cold restart. Opening the history preview alone left the count at one. Playing it again added a separate 12:50:45 PM entry above the original. No live video Story was available. |
| 06 | Partial | The Reel Comments sheet explained the missing featured-source comments. The CEuzg1FhqDF post sheet explained missing publisher comment text. Actual live comments, replies and pagination remain unverified. |
| 07 | Routing passed, page content blocked | The NASA Facebook link opened a dedicated page with the correct URL and Retry. The page reported unavailable. Android rejected www.facebook.com.evil.invalid. Back restored Instagram. |
| 08 | No recurrence on this upgrade | No system notice appeared during the upgrade or three cold launches. This emulator had previously dismissed the warning. Fresh-device native compatibility remains unverified. |
| 09 | Pass for observed ranking | Reels ▾ excluded all featured media in Following and offered Show all Reels. After @golfierballons playback, the next visit placed unwatched @wikipedia first, at position 1 of 2. |

Testing stopped with the emulator left running for the next iteration.

## Final iteration handoff

1. **P0 · 04, 09** Run a controlled Android test with followed and suggested accounts, each with watched and unwatched Reels. Verify that Following contains only followed Reels and that the default feed prioritizes followed creators, then unwatched items within each group. Repeat after a cold launch. Record controlled results separately from live Instagram availability.
2. **P0 · 04, 05** Index each carousel video using the post URL and its one-based `img_index`, including photos when counting positions. For a photo, video, photo, video carousel, expect only positions 2 and 4 in Video links. Refresh twice and reopen each link to verify selection and deduplication. Upgrade without clearing data, confirm both earlier viewing times remain intact, and verify that only playback adds a session for the selected video.
3. **P1 · 07** Follow normal public Facebook page redirects on validated Facebook hosts. Keep the original page link for Retry, distinguish a login prompt from a network failure, and reject lookalike hosts. Verify a public page, a login redirect, Retry and Back on Android.

Freeze the next build before testing. Append results and any remaining live-source blockers here after the emulator pass stops.

## Final manual emulator pass · Vista 1.2.1 (4)

Tested the installed upgrade on Small_Phone with existing app data. The frozen build supplied for this pass had SHA-256 `E434E1C7EF23133AB73AB8976FB2B8A6AC4D9FE08EC1D9902B36D91BC21CAAE1`.

- **Following and signed-out launch.** The cold launch opened Following, with a labeled @behold.social publisher photo and the @nasa signed-out availability message. No live NASA media was returned.
- **History and retention.** Watched retained both December 12 events at 12:50:45 PM and 12:48:36 PM, newest first. Clear opened a confirmation. Cancel preserved both entries. Video links retained both distinct accounts, @wikipedia and @golfierballons.
- **Reels.** The first entry was @wikipedia, labeled Featured · Wikimedia Commons, with the Comments action visible.
- **Facebook.** The NASA link opened Facebook public pages at https://www.facebook.com/NASA/. Retry retained that URL and returned the same load error. Back returned to Reels. Live Facebook content remains unverified.
- **Stability.** No Vista fatal exception appeared in the emulator crash buffer. The sampled logs showed no SQLite or ExoPlayer playback errors.

Manual testing stopped. This pass made no source edits, builds or app data resets.

## Android instrumentation · Vista 1.2.1 (4)

The same frozen APK passed all four `VistaLibraryTest` checks twice on emulator-5554, first in 0.411 s and again after a force-stop in 0.382 s. The existing `SocialSwipeTest#swipeBetweenStories` passed in 4.824 s. A final cold launch returned Android status OK. No app source edits during these runs.

| Check | Controlled result |
|---|---|
| Ranking | Followed creators came before other sources. Within each group, unwatched clips came first. Duplicate shortcodes were removed. Following excluded featured and suggested videos. |
| Personalization | Local likes and saves changed creator priority. The next creator received a turn before a prolific creator’s second clip. |
| Carousel and library | Android SQLite indexed video positions 2 and 4 from a mixed four-item post. Three indexing passes retained only two links. Both destinations selected the correct viewer index. Mapping alone added no views. A simulated watch stored the selected URL, and clearing its history preserved both links. The test used a separate in-memory database. |
| Facebook | The mobile HTTPS host passed. Lookalike domains, credentials in URLs and insecure HTTP failed validation. |
| Story gesture | The horizontal gesture selected the next sample Story. |

These controlled checks establish local behavior. They did not exercise a live carousel stream, live Facebook login redirect, remote profile pagination, real Story playback or live comment replies. The service limitations from the manual checks remain open.

## Frozen baseline · Vista 1.2.4 (7)

The installed emulator package matched the local APK, SHA-256 `FADF408A932633F928B763E8C537859406592E636621FB0F8DD9F6FB6B6580FA`. No installation or data clearing was needed.

- The Android 16 KB compatibility warning appeared on cold and warm launch. After dismissal, Home displayed the publisher photo feed, Quick peek, account shortcuts and a Reel count that changed from 4 to 28.
- Back after an attempted Reel tab switch left Vista for the preceding application. Transient UI hierarchy failures prevented confirmation of the active tab at the moment of Back. Recheck Back on each settled tab.
- The Reels & Stories library opened with an empty Watched tab. Automatic playback, its starting time and current Stories could not be verified in the available pass. Profile showed zero followed accounts.
- Profile exposed Facebook pages and Settings and appearance. No update control was visible on the Profile screen. A complete Facebook switching and settings check remains pending.

Baseline stopped before development. Source and app data were preserved.

## Planner handoff for 1.3

- Verify local publication date and time from metadata and distinguish missing dates from watch and indexing times.
- Check swipe, pause, resume, ending, auto-advance and failure recovery for one visible player. Verify that leaving the app pauses audio.
- Check Back from nested screens and tabs, scrolled Home and Home at the top. Check switching to Facebook, Watch, pages and the return path.
- Use controlled Android data for topic affinity, followed creators, unseen ordering, freshness and source validation. Check scheduled discovery, failure handling and cached data.
- Upgrade without clearing data. Verify token handling and refusal of invalid packages. Keep blocked live-service checks separate from controlled results.

## Frozen manual retest · Vista 1.3.0 (8)

The installed APK on emulator-5554 had SHA-256 `59A75F931B46B8E0FA4111656137505A773D2E80344FF009F612495A94DF757C`. Cold launch reached Home without a visible 16 KB warning. No Vista fatal exception appeared in the Android crash buffer.

- **Tab navigation.** Settled Reels displayed Pause and Profile displayed vista.local. Android Back from each returned to Home. After the Explore tap and Back, Home was visible. An accessibility timeout prevented independent confirmation of the intermediate Explore screen.
- **Scrolled Home.** Screenshots before and after Back confirmed a return from the lower portion of a post to the top account row. The app displayed “Press Back again to exit Vista.” A second Back within three seconds returned to the previous Android application.
- **Facebook.** The header switch opened Facebook with Feed, Pages, Watch and Web. Watch displayed a labeled Wikimedia Commons video, Pause video and position 1 of 2. Back remained within Facebook. The next Back returned to Vista Home. This verifies the switch and player controls without establishing a live Facebook video source.

Manual testing stopped before this section was appended. No credentials, source edits, builds or data resets were used.

## Android instrumentation and search follow-up

The first 1.3.0 build passed 12 of 13 checks. The video Story rendered and advanced, and the visible Reel autoplayed and advanced. The manual-play test targeted Pause as an icon description although the button uses visible text. Retest with its visible label. An actual @natgeo Reel played on the emulator with a December 11 posting time. JobScheduler ran 13001 and reported 10 trends and 14 Facebook feed items including publisher sources. No API key was used. The test pass is closed.

The next iteration uses a desktop Android WebView and a shared rendered-link parser for every web search. Verify desktop viewport and browser identity, redirect links from several providers, cancellation and blocked results. Recheck playback with autoplay disabled, closed settings and the private update screen.
