---
name: architecture
description: Architecture rules for mediatheQ - modules, layers, dependency rules, data flow, ViewModels, navigation, DI, playback boundaries, error handling. Use before creating a module, class, screen, repository or service, before adding a dependency between modules, and when unsure where code belongs.
---

# mediatheQ - Architecture

Goal: an app a non-programmer owner can keep extending with AI help for years without it rotting.
That means: small modules with one job, strict one-way dependencies, everything replaceable behind interfaces, everything testable without a device.

Base package placeholder below: `{base}` (decided in ADR 0001).

## 0. Stack (verified 2026-10-18)

| Concern | Choice | Notes |
|---|---|---|
| Language | Kotlin, JDK 21 | |
| Build | AGP stable (9.4.x), Gradle version catalog, convention plugins in `build-logic` | No AGP previews |
| UI | Compose + Material 3 Expressive (`material3` 1.5.x) | see `expressive-design` |
| Navigation | **Navigation 3** (`androidx.navigation3`, stable 1.2.x) | back stack is plain state we own |
| DI | Hilt (KSP) | |
| Database | **Room 3** (`androidx.room3`, stable 3.0.x) | KSP only, coroutine-only, FTS5 support |
| Settings | DataStore | |
| Network | OkHttp + kotlinx.serialization | own thin client, see `jellyfin` skill |
| Images | Coil 3 | |
| Playback | Media3 (ExoPlayer, session, downloads; `media3-inspector` for waveform analysis, ADR 0027) | |
| Widget | Glance (`glance-appwidget` 1.2.x), in `:feature:widget` only | ADR 0057 |
| Licenses | AboutLibraries Gradle plugin (15.x), in `:app` only, offline | the app parses its JSON with kotlinx.serialization (ADR 0022) |
| No | Firebase, analytics, crash SaaS, RxJava, LiveData, Gson, Moshi, KAPT, Room 2.x | |

Any change to this table = ADR in `docs/decisions/`.

## 1. Module map

```
:app                     phone app: Application, MainActivity, Hilt graph, NavDisplay host, nav shell
:app-tv                  TV app (ADR 0038): own applicationId, TvActivity (LEANBACK_LAUNCHER + LAUNCHER), banner
:baselineprofile         (com.android.test) baseline profile generator + macrobenchmarks for :app (ADR 0023)
:build-logic             (included build) convention plugins

:core:model              pure Kotlin domain types. Depends on nothing.
:core:common             pure Kotlin: MqResult, MqError, dispatcher qualifiers, Clock, small utils, helpers both UIs
                         read (formatDuration, timeAgo, nameComparator, QualityLabel; ADR 0038)
:core:navigation         NavKey types for every destination (tiny, no UI)
:core:network            OkHttp client factory, interceptors, Json config, connectivity monitor
:core:server             MediaServer provider INTERFACES + capabilities (no implementation)
:provider:jellyfin       Jellyfin implementation of :core:server (DTOs, mappers, auth, websocket)
:provider:subsonic       OpenSubsonic (Navidrome) implementation of :core:server (ADR 0042, #248; subsonic skill)
:provider:lrclib         LRCLIB (lrclib.net) lyrics for tracks the server has none for (#381), behind :core:server's OnlineLyricsSource
:provider:github         GitHub Releases: the newest app release for the update check, behind :core:server's AppReleaseSource
:core:database           Room 3 database, entities, DAOs, FTS, migrations
:core:datastore          DataStore: settings, server accounts (token stored encrypted)
:core:data               repositories: combine server + database + datastore; offline-first
:core:playback           Media3 MediaLibraryService, player config, queue, session, PlaybackConnection
:core:download           Media3 DownloadManager wrapper, download index -> repository
:core:designsystem       MediatheqTheme + Mq* components (no domain types)
:core:designsystem-tv    MediatheqTvTheme + MqTv* components, tv-material only (ADR 0037)
:core:ui                 domain-aware shared composables (AlbumCard, TrackRow) = designsystem + model
:core:ui-tv              domain-aware TV composables (MqTvAlbumCard, MqTvRowHeader, MqTvTrackRow, MqTvFormatBadge) = designsystem-tv + model (#236)
:core:testing            fakes, MainDispatcherRule, fixtures, test helpers

:feature:onboarding      server address, login, Quick Connect
:feature:home
:feature:library
:feature:search
:feature:downloads
:feature:album
:feature:artist
:feature:genre           genre page (#130)
:feature:playlist
:feature:nowplaying      full player, queue, lyrics
:feature:settings
:feature:video           Movies and Series poster grids (#270), the video player (#272), the movie and series pages (#273)
:feature:widget          the home screen widget (Glance, ADR 0057): now playing from NowPlayingWidgetState, media buttons
```

`:feature-tv:onboarding` server, Quick Connect first, password (ADR 0040); `:feature-tv:home` rows of the Home sections
(#236); `:feature-tv:library` tabs of cover grids, genre and year pages (#237); `:feature-tv:album` album and
playlist pages (#238); `:feature-tv:artist` the artist page (#239);
`:feature-tv:nowplaying` the full-screen player and queue (#240); `:feature-tv:search` Search with result rows and recent searches (#244); `:feature-tv:settings` Settings and the licenses (#243,
the licenses report parsed by `:core:common`'s `licenseEntries`, shared with the phone); more `:feature-tv:*` come with TV 1.

Later phases add (do not create early): `:auto`, `:wear`. No Plex provider (owner, 2026-11-18): Jellyfin and Navidrome only.
A module is created in the issue that first needs it, never "for later".

## 2. Dependency rules (enforced, not suggested)

```
:app            -> everything (wiring only, no business logic)
:feature:*      -> :core:model, :core:common, :core:navigation, :core:data, :core:playback (controller API only),
                   :core:designsystem, :core:ui
:core:data      -> :core:model, :core:common, :core:server, :core:database, :core:datastore
:core:playback  -> :core:model, :core:common, :core:data
:core:download  -> :core:model, :core:common, :core:data
:provider:*     -> :core:model, :core:common, :core:server, :core:network
:core:ui        -> :core:model, :core:common, :core:designsystem
:app-tv / :feature-tv:* / :core:designsystem-tv / :core:ui-tv -> never :core:designsystem, :core:ui, :feature:*,
                   androidx.compose.material3 (ADR 0038; `checkTvDependencies` fails the build, plugin mediatheq.android.tv)
:feature:* / :app -> never a TV module
:core:common    -> :core:model
:core:server    -> :core:model, :core:common
:core:navigation -> :core:model (keys carry typed ids, e.g. `AlbumKey(MediaId)`)
:core:database / :core:datastore / :core:network -> :core:model, :core:common
:core:model     -> nothing
```

Forbidden:
- `:feature:*` -> another `:feature:*` (navigate via NavKeys in `:core:navigation`).
- `:feature:*` -> `:provider:*`, `:core:database`, `:core:network` (go through `:core:data`).
- Anything -> `:app`.
- Android framework types in `:core:model`, `:core:common`, `:core:server`.
- Compose in `:core:data`, `:core:playback`, `:provider:*`.

Each convention plugin declares the allowed dependencies for its module type. A new edge in this graph needs an ADR.

## 3. Domain model (`:core:model`)

- Immutable `data class`es / `sealed interface`s. No nullable-everything DTO shapes - mapping happens in the provider.
- IDs are typed and include the server from day one: `MediaId(serverId: ServerId, itemId: String)`. Never pass raw strings across modules.
- Durations as `kotlin.time.Duration`, timestamps as `kotlin.time.Instant` (or `kotlinx-datetime`, per ADR). No `Long` millis in public APIs.
- Audio facts the app needs are first-class: `AudioFormat` (codec, sampleRate, bitDepth, channels, `isSpatial`/`SpatialFormat.DolbyAtmos`), `ReplayGain`.

## 4. Data layer (`:core:server`, `:provider:*`, `:core:data`)

### Provider interface

- `:core:server` defines `MediaServer` (and focused sub-interfaces: `LibrarySource`, `PlaybackSource`, `UserDataSink`, `PlaylistEditor`, `LyricsSource`, `LiveEvents`) plus `ServerCapabilities` (e.g. `supportsSyncedLyrics`, `supportsSpatialAudioInfo`, `maxIdsPerRequest`).
- Providers return domain types only. DTOs never leave `:provider:*`.
- Provider-specific quirks (chunking, auth, retries) live in the provider, documented in that provider's skill.
- Several providers (#249, ADR 0043 amended): `ProviderKind` (`:core:model`) is read from the server id (`sub-` = Subsonic); each provider registers a `MediaServer` (kind, `ServerCapabilities`, its sources) `@IntoSet`; `:core:data` binds the six source interfaces to `Routing*` delegates (generated by `tools/gen_routing.py`, regenerate after an interface change) that send each call to the provider of its `ServerId` (image URLs: of the saved account at that address). Behavior that differs per server reads `ProviderRegistry.capabilities(serverId)`, never `ProviderKind` in UI code.

### Repositories (offline-first)

- UI reads from **Room** via `Flow`. The network only writes into Room. Library size (< 10k tracks) allows a full local copy.
- Offline mode (#63, ADR 0021): `OfflineFilter` in `:core:data` (setting or no network) makes every `LibraryRepository` / `PlaylistRepository` / `VideoRepository` list keep only completed downloads (`DownloadRepository.completedIds` passed to the DAO queries); `LibraryRepository.offline` tells screens. New list queries take the same `all` / `downloaded` parameters.
- Accounts (#147, ADR 0036): several saved accounts, one active; each has its own Room database file (its id), opened once per process, so a switch restarts the app. `AccountStore.account` is the active account; code outside Room that is shared by every account (the Media3 download index, the downloaded covers folder) must keep to the active server's items. An account saved without a readable token (restored from a backup, #150, or its Keystore key lost) is listed by `AccountStore.saved` as signed out, never by `accounts`; signing in to it keeps its id.
- Video (#270, ADR 0048): `series`, `season`, `video` (movies and episodes) and `video_stream` in the account database, synced after the music by the same pager and swap (steps `Movies`, `Series`, `Seasons`, `Episodes`), only with `ServerCapabilities.video`; `VideoRepository` reads them. `ServerCapabilities` for the app mode and `VideoRepository` is the active account's provider's (`CapabilitiesModule` in `:core:data`, read once per process: a first sign-in keeps Jellyfin's until the next start).
- App mode (#271, ADR 0051): `AppModeRepository` (`app_mode` in the Library settings file, so it is in the backup; missing = Music, always Music without `ServerCapabilities.video`). The sync runs the music steps with `mode.music` and the video steps with `mode.video && capabilities.video`, and `SyncDao.swap(music, video)` replaces only those kinds; `sync_state` rows 1 (music) and 2 (video) record when each kind was last swapped in and, through `checkpoint_started_at` equal to row 0's, which kinds a pending checkpoint holds (a checkpoint of another mode is never resumed). A mode that turns on a kind never synced on the account syncs it (`syncNewKinds`).
- Sync = provider pages -> mapped -> upserted in a transaction. Live updates (WebSocket events): user data is written at once, library changes start a full sync (`LiveSync`, #18).
- Home's video sections (#275): `HomeSection.ContinueWatching`, `NextUp`, `RecentlyAddedMovies`, `RecentlyAddedEpisodes` (`HomeKind.Videos`, listed only with video in the app mode, never on the TV yet) read `VideoRepository.continueWatching` / `nextUpEpisodes` / `recentlyAdded`; Home refreshes the resume points from the server when it opens (`refreshResume`, R26).
- Track choices (#274, ADR 0050): `video_track_choice` (schema 14, per movie, episode or season id, kept across syncs, cleared on sign-out) behind `TrackChoiceRepository`; the pure `resolveChoice(streams, item, season, defaults)` decides, language codes compared across ISO 639 forms (`sameLanguage`). `TrackPicker` in `:feature:video` reads and saves them for the pages and the player.
- Watched (#273) goes through the same optimistic writes as favorite and rating (`pending_user_data.played`, schema 13); `UserDataDao` covers the `video`, `series` and `season` tables too, and a socket's user data also writes a video's resume point (`setVideoProgress`). Next up is the pure `nextUp(episodes)` over `VideoDao.seriesEpisodes` (watching order, specials last).
- User actions (favorite, rating, playlist edit): optimistic write to Room, then server call; on failure revert and surface an error. Exception (#56): a favorite or rating that fails for lack of network (`MqError.Network`) is kept in Room (`pending_user_data`, per user, survives restarts) and sent when the server is reachable again; only a server answer reverts it. Sign-out drops waiting changes.
- Repositories are interfaces in `:core:data` (`AlbumRepository`, ...) with one default implementation and one `Fake*` in `:core:testing`. The default implementation lives in `:core:data`, except when it needs a module `:core:data` cannot see: `DefaultDownloadRepository` lives in `:core:download` (Media3) and is bound there.
- Two modules that must share an object but may not depend on each other meet in the Hilt graph through a qualifier in `:core:common` (`@DownloadCache`, `@DownloadSource`), not through a new module edge.

### Results and errors

- One-shot suspend functions return `MqResult<T>` = `Success(value)` | `Failure(error: MqError)`.
- `MqError` is a closed set: `Network`, `Unauthorized`, `Forbidden`, `NotFound`, `Server(code)`, `Client(code, detail)`, `Storage`, `Unknown(cause)`.
- Flows emit data only; errors from background sync go to a `SyncStatus` flow, not thrown into UI flows.
- Never swallow exceptions silently. Never catch `CancellationException`.

## 5. UI layer (`:feature:*`)

Each screen = 4 files:

```
AlbumViewModel.kt      @HiltViewModel, exposes StateFlow<AlbumUiState>, fun onAction(AlbumAction)
AlbumUiState.kt        sealed interface: Loading | Content(...) | Empty | Error(MqError)
AlbumScreen.kt         AlbumRoute(viewModel) collects state  ->  AlbumScreen(state, onAction) stateless
AlbumEntry.kt          Navigation 3 entry registration for AlbumKey
```

- `UiState` built with `combine(...).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Loading)`.
- Collect with `collectAsStateWithLifecycle()`.
- Actions are a `sealed interface XAction`; one `onAction` entry point (easy to test, easy to log).
- One-off effects (snackbar, navigate after save) are modeled as state the UI consumes and acknowledges, not as hot channels.
- Stateless `XScreen` takes only `UiState` + lambdas -> previews and screenshot tests work without Hilt.
- No business logic in composables. Formatting helpers (durations, counts) live in `:core:ui`.
- App mode gates (ADR 0051): each screen reads `AppModeRepository.mode` in its ViewModel into its state (Home `VideoMode`, Search `VideoMode`, Library hub tiles via `LibraryShortcut.allowed`, Downloads lists, Settings `appMode`), never as a screen-level preference; the shell's tabs are `NavigationPreferences.entriesFor(mode)` and Video mode drops the Now Playing overlay and mini player (#272 brings a video mini player).
- Exception (#123): how every media list looks (`MediaListStyle`: track details, overlays, swipe sides, what is
  downloaded) comes from `LocalMediaListStyle`, provided once by `:app`, not through each screen's UiState.

## 6. Navigation (Navigation 3)

- Every destination is a `@Serializable` `NavKey` in `:core:navigation` (e.g. `data class AlbumKey(val id: MediaId)`).
- `:app` owns the back stack(s): one back stack per navigation tab (the entries chosen in Settings -> Navigation and media start, #122), switching tabs swaps stacks and preserves them.
- Library (#129, ADR 0028): `LibraryKey` is the hub; a tile pushes `LibraryListKey(shortcut)` (Back), a year `YearKey(year)`, a genre `GenreKey(id)` (the page lives in `:feature:genre`, #130) and a record label `RecordLabelKey(id, name)` (its albums, in `:feature:library` like a year page, #131). `GenresKey` and `RecordLabelsKey` are navigation entries. `AlbumsKey` / `AlbumArtistsKey` / `TracksKey` / `PlaylistsKey` stay navigation entries of their own (no Back). Every Library list is one `LibraryViewModel` with a fixed `LibraryFilter` (and the year, label or Home section for those pages). A Home section header pushes `HomeSectionListKey(section)` (#183): the section's items without the limit, in its order, sort hidden.
- Each feature exposes an `EntryProviderScope` extension (`fun EntryProviderScope<NavKey>.albumEntry(navigator: Navigator)`) registered in `:app`.
- Features navigate through a small `Navigator` interface (`navigateTo(key)`, `back()`), never by touching the back stack list.
- TV (ADR 0041, #235): `:app-tv` has one back stack (`TvNavigator`) with `HomeKey` always at the bottom: a drawer entry (`TvDestination`: Home, Library, Search, `NowPlayingKey`, Settings) replaces what is above Home, a detail page pushes; Back pops, from an entry lands on Home, on Home leaves. Each TV screen requests its initial focus once and keeps its focused item in a `FocusMemory` (`:core:designsystem-tv`), so coming back from a detail page focuses the item that opened it. A key without a TV screen shows a placeholder and is logged.
- ViewModels are scoped to their nav entry (use the Navigation 3 ViewModel entry decorator); arguments come from the key via Hilt assisted injection. Verify the exact artifact/decorator names against current docs when implementing.
- Now Playing is not a destination on the tab stacks; it is an overlay owned by the shell (mini player <-> full player).

## 7. Playback boundary (`:core:playback`)

- The player lives only in `MediaLibraryService` (needed later for Android Auto, Wear, Cast). UI never creates or touches `ExoPlayer`.
- UI talks to playback through `PlaybackConnection` (wraps an async `MediaController`) exposing:
  - `state: StateFlow<PlayerUiModel>` (current item, position, isPlaying, queue snapshot, output format incl. Atmos flag)
  - commands: `play(queue, startIndex)`, `pause()`, `seekTo()`, `skip()`, `setShuffle()`, ...
- Position updates are sampled (10 Hz, for synced lyrics) inside `PlaybackConnection`, not polled by composables.
- Stream URL resolution, transcoding choice and Atmos preference are decided in `:core:playback` via `:core:data` + `PlaybackSource`, unit-tested without a device.
- Playback progress reporting to the server happens in the service, not the UI.
- Where each album was left (#132) is recorded in the service too (`ResumeListener` -> `AlbumResumeRepository`, a local `album_resume` table, kept across syncs and cleared on sign-out); the album page turns it into Resume with `resumeTarget`.

## 8. DI (Hilt)

- Bindings live in the module that owns the implementation (`@Module @InstallIn(SingletonComponent::class)` in `:core:data`, `:provider:jellyfin`, ...).
- Dispatchers injected via qualifiers `@IoDispatcher`, `@DefaultDispatcher`; app-wide work in `@ApplicationScope CoroutineScope`.
- No `object` singletons holding state. No service locators.

## 9. Threading and performance

- Main thread: UI only. DB and network on injected dispatchers.
- Lists use stable keys (`MediaId`) and immutable/stable models (Compose stability: prefer `ImmutableList` from kotlinx.collections.immutable or `@Immutable` wrappers).
- Images: always request sized images from the server (thumbnail sizes), never full-size covers in lists.
- Baseline profile (#71, ADR 0023): `:baselineprofile` generates it on the Pixel 9 (cold start, Library grid and songs scroll) into `app/src/release/generated/baselineProfiles/`, committed; `profileinstaller` installs it. Regenerate after big UI changes of those paths.

## 10. Security and privacy

- Access tokens never in logs, crash output, screenshots, or test fixtures.
- Tokens stored encrypted with an Android Keystore AES-GCM key (ADR 0013), not in plain DataStore. App backup is off.
- Several addresses per server (#382, ADR 0053): `AddressFailover` in `:core:network` routes every request for the active account's addresses to the one that answers; `ServerAddressSource` (`:core:common`) is implemented in `:core:data`. Build URLs from the account's address as before.
- Subsonic credentials (#248, ADR 0046) are request parameters: only `SubsonicAuthInterceptor`, contributed to the shared client through `:core:network`'s `Set<Interceptor>` multibinding, adds them at request time, so URLs the app keeps, logs or caches never hold them.
- Cleartext HTTP only to LAN/Tailscale IPs, enforced on every connection by `CleartextPolicyInterceptor` in `:core:network` (ADR 0013; network security config cannot express IP ranges); HTTPS otherwise. Every HTTP stack (OkHttp, Media3) must go through it.
- No telemetry. Logs stay on device: code logs through `AppLog` (`:core:common`, injected; never `android.util.Log`), which redacts tokens, `ApiKey`, passwords and query strings and writes a rotating file (`FileAppLog`, 2 x 1 MB in `files/logs`, logcat too in debug builds, #169). It leaves the phone only through Settings -> About -> Export logs. Never log a `Request`, a full URL with its query, or a header.

## 11. Conventions

- Kotlin official code style, enforced by ktlint (Spotless) in CI.
- File = one public top-level type (plus its private helpers).
- Names: `XRepository` / `DefaultXRepository` / `FakeXRepository`; `XDao`, `XEntity`, `XDto`; `XViewModel`, `XUiState`, `XAction`, `XScreen`, `XRoute`.
- Public functions of `:core:*` modules get KDoc (one line is fine).
- Code, comments, commits, issues, ADRs in English.
- The old project on the Mac (`~/Documents/mediatheQ`) is **reference only**. Read it for lessons; never copy code.

## 12. When unsure where code goes

1. Is it a domain type? -> `:core:model`
2. Does it talk HTTP to a specific server? -> `:provider:<server>`
3. Does it persist or combine data for the UI? -> `:core:data` (+ `:core:database` / `:core:datastore`)
4. Does it control audio/video? -> `:core:playback`
5. Is it reusable UI without domain types? -> `:core:designsystem`; with domain types -> `:core:ui`
6. Is it one screen's logic or layout? -> that `:feature:*`
7. Still unsure -> ask with AskUserQuestion, recommended option first, before writing code.

## 13. Done checklist

- [ ] No new forbidden module edge; new edges have an ADR.
- [ ] No DTO or Android type leaked into `:core:model` / `:core:server`.
- [ ] New repository/provider interface has a `Fake*` in `:core:testing`.
- [ ] Screen follows the 4-file pattern; `XScreen` is stateless.
- [ ] Errors mapped to `MqError`; no swallowed exceptions.
- [ ] Behavior a provider may lack is capability-gated (`ServerCapabilities`), tested with `FakeMediaServer`.
- [ ] Tests per the `testing` skill.
