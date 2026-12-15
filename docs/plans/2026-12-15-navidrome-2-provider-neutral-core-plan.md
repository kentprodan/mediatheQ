# Navidrome 2: provider-neutral core (#249) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Each account knows its provider; every server call goes to that account's provider; Jellyfin behaves exactly as before and a Subsonic account can be signed in from `SessionRepository` (no screen yet).

**Architecture:** Providers register a `MediaServer` in a Hilt map keyed by `ProviderKind`. `:core:data` binds routing delegates as `LibrarySource`, `PlaybackSource`, `UserDataSink`, `PlaylistEditor`, `LyricsSource`, `LiveEvents`: each call picks the provider **from the call itself** (the `ServerId` of its `SignedInServer` or `MediaId`: Subsonic ids start with `sub-`, ADR 0044), so repositories do not change and nothing is "resolved once per process" (the libraries plan switches accounts in the process later). Calls that carry only a `baseUrl` (images) look the kind up from the saved accounts kept in memory.

**Tech Stack:** Kotlin, Hilt multibindings (`@IntoMap` with a `ProviderKind` map key), DataStore Preferences, JUnit4 + Truth + Turbine.

**Spec:** `docs/plans/2026-12-15-libraries-navidrome-audiomuse-design.md` (5.2, 5.5), `docs/plans/servers1-navidrome.md` (sections 4-5), issue #249, ADRs 0043, 0044.

## Global Constraints

- `ProviderKind { Jellyfin, Subsonic }` in `:core:model`. Kind of a `ServerId`: `Subsonic` iff `value.startsWith("sub-")`, else `Jellyfin` (Jellyfin ids are 32 hex characters; ADR 0044).
- `StoredAccount.provider` stored under `provider@<id>`; missing = `Jellyfin` (no migration).
- Jellyfin: no fixture or contract test changes; every existing test of `:core:data`, `:provider:jellyfin`, `:feature:*` stays green unchanged except where a constructor gains the registry.
- Video stays as it is: `ServerCapabilities.video` keeps its single Jellyfin binding for `AppModeRepository` / `VideoRepository` until the libraries plan replaces the app mode; the Subsonic provider answers every video call with an empty list (Navidrome has no video), so a sync of a Subsonic account never fails on video steps.
- Architecture: no new module edge except `:app` and `:app-tv` -> `:provider:subsonic` (wiring, allowed). `:core:server` stays free of provider types.

## Review Focus

- An image URL for a Jellyfin account must still be Jellyfin's when a Subsonic account is saved beside it (Task 3 test `image urls follow the account of the base url`).
- A Subsonic account signed in twice (same normalized host, same user) must reuse its `sub-` id; another user on the same host is a new account (Task 5 tests).
- An account saved before this change (no `provider@` key) must read as Jellyfin and keep working (Task 2 test).
- `LiveSync` must never open a WebSocket for a Subsonic account (Task 4 test).
- Logout and the account list's avatar of a Subsonic account must not call Jellyfin (Task 5 test `logout of a subsonic account goes to the subsonic provider`).

---

### Task 1: `ProviderKind`, `ServerCapabilities`, `MediaServer`, `AuthSource.login(existingServerId)`

**Files:**
- Create: `core/model/src/main/kotlin/.../ProviderKind.kt`, `core/server/src/main/kotlin/.../MediaServer.kt`
- Modify: `core/server/.../ServerCapabilities.kt`, `core/server/.../AuthSource.kt`, `provider/jellyfin/.../JellyfinAuthSource.kt` (signature only), `provider/subsonic/.../SubsonicAuthSource.kt`, `core/testing/.../FakeAuthSource.kt`
- Test: `core/model/src/test/.../ProviderKindTest.kt`, `provider/subsonic/src/test/.../SubsonicAuthSourceTest.kt` (one new case)

**Interfaces:**
- Produces:
  - `enum class ProviderKind { Jellyfin, Subsonic; companion object { fun of(serverId: ServerId): ProviderKind } }`
  - `data class ServerCapabilities(val video: Boolean, val quickConnect: Boolean = true, val liveEvents: Boolean = true, val syncedLyrics: Boolean = true, val ratingSteps: Int = 10, val reportsProgress: Boolean = true, val spatialAudioInfo: Boolean = true, val seekableConversions: Boolean = true, val maxIdsPerRequest: Int = 200)` — defaults are Jellyfin's, so the 17 existing call sites compile unchanged.
  - `data class MediaServer(val kind: ProviderKind, val capabilities: ServerCapabilities, val auth: AuthSource, val library: LibrarySource, val playback: PlaybackSource, val userData: UserDataSink, val playlists: PlaylistEditor, val lyrics: LyricsSource, val live: LiveEvents)`
  - `AuthSource.login(connection, userName, password, existingServerId: ServerId? = null)`; Jellyfin ignores it; Subsonic returns `existingServerId ?: ServerId("sub-<uuid>")` (replaces Task 4's shortcut of plan 1).

- [ ] **Step 1: Failing tests** — `ProviderKindTest`: `of(ServerId("sub-1b2c"))` is Subsonic; `of(ServerId("0f1e2d3c4b5a69788796a5b4c3d2e1f0"))` is Jellyfin; `of(ServerId("subway"))` is Jellyfin (only the `sub-` prefix counts). `SubsonicAuthSourceTest`: `login keeps the saved server id` — `login(conn, "mq", "pw", existingServerId = ServerId("sub-saved"))` -> `session.serverId == ServerId("sub-saved")`.
- [ ] **Step 2: Run, expect failure** — `./gradlew :core:model:test :provider:subsonic:testDebugUnitTest` (compilation fails).
- [ ] **Step 3: Implement** the types and the parameter (KDoc on each `ServerCapabilities` field: what it means on a server without the concept, plan section 5).
- [ ] **Step 4: Run, expect pass** — same command plus `:provider:jellyfin:testDebugUnitTest :core:testing:compileDebugKotlin`.
- [ ] **Step 5: Commit** — "#249 ProviderKind, ServerCapabilities per provider, MediaServer; login keeps a saved server id".

### Task 2: `StoredAccount.provider`

**Files:**
- Modify: `core/datastore/.../StoredAccount.kt`, `core/datastore/.../AccountStore.kt` (write and read `provider@<id>`), `SavedAccount` if it mirrors the fields
- Test: `core/datastore/src/test/.../AccountStoreTest.kt`

**Interfaces:**
- Produces: `StoredAccount.provider: ProviderKind = ProviderKind.Jellyfin` (last constructor parameter), persisted under `provider@<id>`; `SavedAccount.provider` the same when it exists.

- [ ] **Step 1: Failing tests** — `provider is saved and read back` (save a Subsonic account, `accounts.first()` has `provider == Subsonic`); `an account saved before providers reads as Jellyfin` (write the preference keys of an account without `provider@<id>` the way the existing tests seed old data, read -> `Jellyfin`); `remove deletes the provider key`.
- [ ] **Step 2: Run, expect failure** — `./gradlew :core:datastore:testDebugUnitTest`.
- [ ] **Step 3: Implement** — the key in `key("provider", id)`, `enumValueOf` with fallback `Jellyfin` for an unknown value, cleared in `remove`. The backup (`SettingsBackupStore`, #150) copies account fields by key: check it lists fields explicitly; if so add `provider`.
- [ ] **Step 4: Run, expect pass** — `./gradlew :core:datastore:testDebugUnitTest :core:data:testDebugUnitTest`.
- [ ] **Step 5: Commit** — "#249 accounts remember their provider (provider@<id>, missing = Jellyfin)".

### Task 3: Provider registry and routing delegates

**Files:**
- Create: `core/data/src/main/kotlin/.../provider/ProviderRegistry.kt`, `.../provider/RoutingSources.kt` (the six delegates), `.../provider/ProviderModule.kt`, `core/server/src/main/kotlin/.../ProviderKindKey.kt` (`@MapKey annotation class ProviderKindKey(val value: ProviderKind)`)
- Modify: `provider/jellyfin/.../JellyfinModule.kt` (one `@Provides @IntoMap @ProviderKindKey(Jellyfin) MediaServer` with `JellyfinCapabilities`; the seven `@Binds` go), `provider/subsonic/.../SubsonicModule.kt` (`@IntoMap Subsonic` with `SubsonicAuthSource` and `NotImplemented*` stubs), `app/build.gradle.kts`, `app-tv/build.gradle.kts` (+ `:provider:subsonic`)
- Create: `provider/subsonic/.../SubsonicStubs.kt` (library / playback / user data / playlists / lyrics answering `MqError.Client(0, "not implemented")`, video methods empty lists, `imageUrl` returns `""`; live events `emptyFlow()`), `core/testing/.../FakeMediaServer.kt`
- Test: `core/data/src/test/.../provider/RoutingSourcesTest.kt`

**Interfaces:**
- Consumes: `MediaServer`, `ProviderKind.of` (Task 1); `StoredAccount.provider` (Task 2).
- Produces:
  - `class ProviderRegistry @Inject constructor(servers: Map<ProviderKind, @JvmSuppressWildcards MediaServer>, accounts: AccountStore, @ApplicationScope scope: CoroutineScope)` with `operator fun get(kind: ProviderKind): MediaServer`, `fun of(serverId: ServerId): MediaServer`, `fun forBaseUrl(baseUrl: String): MediaServer` (from saved accounts held in a `StateFlow` started eagerly; unknown -> Jellyfin), `fun capabilities(serverId: ServerId): ServerCapabilities`.
  - `RoutingLibrarySource`, `RoutingPlaybackSource`, `RoutingUserDataSink`, `RoutingPlaylistEditor`, `RoutingLyricsSource`, `RoutingLiveEvents` (each `@Inject constructor(registry: ProviderRegistry)`), bound in `ProviderModule` as the `:core:server` interfaces. Each method forwards to `registry.of(server.serverId)` (or the `MediaId`'s `serverId`; `imageUrl` / `image` by `forBaseUrl(baseUrl)`).
  - `FakeMediaServer(kind, capabilities = ServerCapabilities(video = true), auth = FakeAuthSource(), library = FakeLibrarySource(), ...)` returning a `MediaServer`.

- [ ] **Step 1: Failing tests** — `RoutingSourcesTest` with two `FakeMediaServer`s (Jellyfin, Subsonic) whose fakes record calls: for **every** method of the six interfaces (one test per interface, looping a list of calls), a `SignedInServer` with `ServerId("sub-x")` reaches the Subsonic fake only and `ServerId("0f1e…f0")` the Jellyfin fake only; `image urls follow the account of the base url` (accounts: Jellyfin at `http://a:8096`, Subsonic at `http://b:4533`; `imageUrl("http://b:4533", …)` goes to Subsonic, `imageUrl("http://a:8096", …)` and an unknown base url to Jellyfin).
- [ ] **Step 2: Run, expect failure** — `./gradlew :core:data:testDebugUnitTest --tests '*RoutingSourcesTest*'`.
- [ ] **Step 3: Implement** the registry, delegates, map key and modules; `JellyfinCapabilities = ServerCapabilities(video = true)` (all other defaults are Jellyfin's); Subsonic's: `ServerCapabilities(video = false, quickConnect = false, liveEvents = false, syncedLyrics = true, ratingSteps = 5, reportsProgress = true, spatialAudioInfo = false, seekableConversions = true, maxIdsPerRequest = 200)` (Navidrome 0.65 has `songLyrics`, `playbackReport`, `transcodeOffset`; design 5.5). Keep the existing `@Provides ServerCapabilities` (Jellyfin's, `video = true`) for the app mode and video repositories (Global Constraints).
- [ ] **Step 4: Run, expect pass** — `./gradlew :core:data:testDebugUnitTest :provider:jellyfin:testDebugUnitTest :provider:subsonic:testDebugUnitTest :app:assembleDebug :app-tv:assembleDebug`.
- [ ] **Step 5: Commit** — "#249 providers register a MediaServer; :core:data routes each call to the provider of its server".

### Task 4: `LiveSync` and the sync follow capabilities

**Files:**
- Modify: `core/data/.../LiveSync.kt`, `core/data/.../DefaultLibrarySyncRepository.kt` (video steps: `video && capabilities.video && registry.capabilities(server.serverId).video`)
- Test: `core/data/src/test/.../LiveSyncTest.kt`, `DefaultLibrarySyncRepositoryTest.kt`

**Interfaces:**
- Consumes: `ProviderRegistry.capabilities(serverId)` (Task 3).

- [ ] **Step 1: Failing tests** — `LiveSyncTest`: `no live events for a provider without them` (active account `sub-…`, Subsonic fake with `liveEvents = false`: `FakeLiveEvents` is never collected); `DefaultLibrarySyncRepositoryTest`: `a server without video skips the video steps` (Subsonic account in Both mode: no `Movies` / `Series` steps run, the music steps do).
- [ ] **Step 2: Run, expect failure** — `./gradlew :core:data:testDebugUnitTest --tests '*LiveSyncTest*' --tests '*DefaultLibrarySyncRepositoryTest*'`.
- [ ] **Step 3: Implement** — `LiveSync` returns before connecting when `!registry.capabilities(server.serverId).liveEvents`; the sync's `kinds()` takes the server.
- [ ] **Step 4: Run, expect pass** — `./gradlew :core:data:testDebugUnitTest`.
- [ ] **Step 5: Commit** — "#249 LiveSync and the video sync steps follow the account's provider".

### Task 5: Sessions per provider, Subsonic identity and credentials

**Files:**
- Modify: `core/data/.../SessionRepository.kt`, `DefaultSessionRepository.kt`, `DefaultAccountRepository.kt` (avatar and logout through `registry.of(account.serverId).auth`), `core/testing/.../FakeSessionRepository.kt`, `feature/settings/.../ProvidersScreen.kt` (`ProviderPickerBody(onPick: (ProviderKind) -> Unit)`, still one Jellyfin row) and its caller
- Create: `core/server/.../SavedServers.kt`, `core/data/.../provider/AccountSavedServers.kt` (from the registry's in-memory accounts). `:core:data` cannot see `:provider:subsonic`, so `SubsonicModule` builds its `SubsonicCredentialSource` from `SavedServers`: the `sub-` accounts' `baseUrl`, `userId` as user, token as secret, `apiKey = false`, `formPost = false` (shortcut: query credentials until #257 and the extensions are kept per account).
- Test: `core/data/src/test/.../DefaultSessionRepositoryTest.kt`, `provider/subsonic/src/test/.../SubsonicCredentialSourceTest.kt`

**Interfaces:**
- Consumes: registry (Task 3), `StoredAccount.provider` (Task 2), `login(existingServerId)` (Task 1).
- Produces:
  - `SessionRepository.checkServer(address: String, kind: ProviderKind = ProviderKind.Jellyfin): ServerCheck`; `login(baseUrl, serverName, userName, password, kind: ProviderKind = ProviderKind.Jellyfin)`; `val capabilities: Flow<ServerCapabilities?>` (the active account's, `null` signed out).
  - `fun interface SavedServers { fun signedIn(): List<SignedInServer> }` in `:core:server`, bound in `:core:data`.
  - `normalizedHost(baseUrl: String): String` (lower-case host, port, path without trailing `/`, no scheme) in `:core:data`.

- [ ] **Step 1: Failing tests** — `DefaultSessionRepositoryTest`: `subsonic sign-in saves a sub- id and the provider`; `the same subsonic host and user reuses the account and its id` (second login passes `existingServerId`, one account saved, token replaced); `another user on the same host is a new account`; `an address differing only in scheme or trailing slash is the same host` (`http://Nas:4533/` vs `https://nas:4533`); `check server asks the chosen provider`; `capabilities follow the active account`; `logout of a subsonic account goes to the subsonic provider` (Jellyfin fake's `logout` never called). `SubsonicCredentialSourceTest`: a `sub-` signed-in server at `http://b:4533/nd` gives credentials for `http://b:4533/nd/rest/ping`; a Jellyfin server gives none.
- [ ] **Step 2: Run, expect failure** — `./gradlew :core:data:testDebugUnitTest :provider:subsonic:testDebugUnitTest`.
- [ ] **Step 3: Implement** — `DefaultSessionRepository` takes `ProviderRegistry` instead of `AuthSource`; `save` matches an existing account by `ProviderKind.of(serverId) == Jellyfin ? (serverId, userId) : (kind, normalizedHost, userName)` and passes the match's `serverId` to `login` for Subsonic (look up before the call); stores `provider = kind`. Jellyfin's flow is unchanged.
- [ ] **Step 4: Run, expect pass** — `./gradlew :core:data:testDebugUnitTest :provider:subsonic:testDebugUnitTest :feature:settings:testDebugUnitTest :feature:onboarding:testDebugUnitTest`.
- [ ] **Step 5: Commit** — "#249 sign-in per provider: Subsonic accounts get a sub- id kept across sign-ins (same host and user), their credentials reach the interceptor; the picker passes a provider".

### Task 6: Docs and full check

**Files:**
- Modify: `docs/decisions/0043-*.md` (amendment: routing by the call's `ServerId` instead of an active provider resolved once per process; why: the libraries design switches accounts in the process), `.claude/skills/architecture/SKILL.md` (section 4: `MediaServer`, `ServerCapabilities`, `ProviderKind`, the routing rule; done checklist "capability-gated?"), `.claude/skills/jellyfin/SKILL.md` (section 0: applies to `:provider:jellyfin` only; `JellyfinCapabilities`)

- [ ] **Step 1:** Write the three doc changes.
- [ ] **Step 2:** Full check: `./gradlew spotlessCheck testDebugUnitTest validateDebugScreenshotTest :app:assembleDebug :app-tv:assembleDebug lintDebug` — all green (log to a file; read the tail).
- [ ] **Step 3: Commit** — "#249 ADR 0043 amended (route by the call's server), architecture and jellyfin skills".
- [ ] **Step 4:** Manual test for the owner (queued, not run by me): Pixel 9, install the daily build over the current one with the Jellyfin account; library, queue and downloads still there.
