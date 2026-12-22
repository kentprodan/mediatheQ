# Navidrome 1: provider skeleton, auth and discovery (#248) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `:provider:subsonic` exists with its HTTP client, credentials interceptor, server discovery and login, tested against fixtures recorded from a local Navidrome 0.65.0; nothing is wired to the UI yet.

**Architecture:** A thin OkHttp client like `:provider:jellyfin` (`SubsonicHttp` builds `/rest/<endpoint>`, unwraps the `subsonic-response` envelope, maps Subsonic error codes to `MqError`). Credentials are never in a URL the provider returns: `SubsonicAuthInterceptor`, contributed to the shared client through a new `Set<Interceptor>` multibinding in `:core:network`, adds them at request time (ADR 0046).

**Tech Stack:** Kotlin, OkHttp 5 + MockWebServer3, kotlinx.serialization, Hilt, JUnit4 + Truth; Navidrome 0.65.0 Windows binary and ffmpeg for the local test server.

**Spec:** `docs/plans/2026-12-15-libraries-navidrome-audiomuse-design.md` (section 5.5), `docs/plans/servers1-navidrome.md`, issue #248, ADRs 0042, 0046.

## Global Constraints

- Package `io.github.kentprodan.mediatheq.provider.subsonic`; module plugins as `provider/lrclib/build.gradle.kts` (`mediatheq.android.library`, `mediatheq.android.hilt`, `kotlin.serialization`); deps only `:core:server`, `:core:network`, coroutines.
- Every request carries `v=1.16.1`, `c=mediatheQ`, `f=json`. Token auth: `t = md5(password + s)` lower-case hex, `s` = 16 hex chars, new per request. Never `p`.
- With an API key: `apiKey=<key>` and no `u`, `t`, `s`.
- No URL returned by the provider, logged, or handed to Coil / Media3 contains `u`, `t`, `s`, `p` or `apiKey`.
- Test server pinned to Navidrome **0.65.0** (the owner's version, checked 2026-12-15), not 0.64.2 as #248 says; fixtures never come from the owner's server or library.
- Gradle: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr" ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"`; commits `git commit --cleanup=verbatim -F -` with the session's attribution lines.

## Review Focus

- A `status: failed` answer arrives with HTTP 200: must map to the right `MqError`, never parse as success (Task 1 test `failed envelope on HTTP 200 maps the code`).
- A Coil or Media3 request to the Navidrome host (untagged) must get credentials; a request to Jellyfin, LRCLIB or GitHub must not (Task 2 tests `other host untouched`, `untagged request to the account host gets query credentials`).
- A server address with a base path (`http://nas/navidrome`) must keep it (`/navidrome/rest/ping`) (Task 1 test `keeps the base path`).
- A non-OpenSubsonic server (plain Subsonic answer, no `openSubsonic`) must be reported unsupported, not crash (Task 4 test `plain subsonic is unsupported`).
- Navidrome's `serverVersion` carries a commit suffix ("0.65.0 (b2debbb3)"): the version must read "0.65.0" (Task 4 test on the recorded fixture).

---

### Task 1: Module and `SubsonicHttp`

**Files:**
- Create: `provider/subsonic/build.gradle.kts`, `provider/subsonic/src/main/kotlin/.../SubsonicHttp.kt`, `.../SubsonicError.kt`
- Modify: `settings.gradle.kts` (`include(":provider:subsonic")` after `:provider:jellyfin`)
- Test: `provider/subsonic/src/test/kotlin/.../SubsonicHttpTest.kt`, `.../SubsonicErrorTest.kt`

**Interfaces:**
- Produces: `internal class SubsonicHttp(okHttpClient: OkHttpClient, val json: Json, ioDispatcher: CoroutineDispatcher)` with `suspend fun <Dto, R : Any> get(connection: ServerConnection, endpoint: String, serializer: KSerializer<Dto>, query: List<Pair<String, String>> = emptyList(), tag: Any? = null, map: (Dto) -> R?): MqResult<R>`; `Dto` is the content of `subsonic-response` (the whole object, so a DTO reads `status`, `type`, `serverVersion` and the endpoint's own key). `internal fun subsonicError(code: Int, message: String?): MqError`.
- The request is tagged `ServerConnection::class` -> connection, and `tag` (when not null) under its own class (Task 4 passes a `SubsonicLogin`).

- [ ] **Step 1: Write the failing tests**

`SubsonicErrorTest`: `0 -> Client(0, msg)`, `10, 20, 30 -> Client(code, msg)`, `40, 41, 42, 44 -> Unauthorized`, `43 -> Client(43, msg)`, `50 -> Forbidden`, `70 -> NotFound`, unknown `99 -> Client(99, msg)`. (44 "invalid API key" is `Unauthorized`, a deliberate change to ADR 0046's table: a wrong key must read as wrong credentials; recorded as R3 in Task 5.)

`SubsonicHttpTest` (MockWebServerRule, `mediatheqOkHttpClient()`, `MediatheqJson`, `Dispatchers.Unconfined`):
- `get builds rest path with standard params`: `get(conn, "ping", ...)` requests `/rest/ping` with query `v=1.16.1&c=mediatheQ&f=json` (these three are added by `SubsonicHttp` itself, not the interceptor, so unauthenticated calls carry them too).
- `keeps the base path`: base `server.url("/navidrome/")` -> `/navidrome/rest/ping`.
- `failed envelope on HTTP 200 maps the code`: body `{"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":40,"message":"Wrong username or password"}}}` -> `Failure(Unauthorized)`.
- `http 503 is retried then Server`: three 503s -> `Failure(Server(503))`, 3 requests.
- `malformed json is Unknown`.

- [ ] **Step 2: Run, expect failure**

Run: `./gradlew :provider:subsonic:testDebugUnitTest`
Expected: compilation fails (classes missing).

- [ ] **Step 3: Implement** the module, `subsonicError`, and `SubsonicHttp` modeled on `JellyfinHttp` (same retry constants: 3 attempts, 500 ms x attempt, retry on `Network` / `Server`). Parse: decode the body to `JsonObject`, take `"subsonic-response"`; when `status == "failed"` return `subsonicError(error.code, error.message)`; else `json.decodeFromJsonElement(serializer, it)` then `map`. HTTP non-2xx uses the same table as Jellyfin's `httpError` (copy, it is `internal` there).

- [ ] **Step 4: Run, expect pass** — same command, all green.

- [ ] **Step 5: Commit** — `git add provider/subsonic settings.gradle.kts` + commit "#248 :provider:subsonic module and SubsonicHttp".

### Task 2: Credentials interceptor and the `Set<Interceptor>` multibinding

**Files:**
- Create: `.../SubsonicAuthInterceptor.kt`, `.../SubsonicCredentials.kt`, `.../SubsonicModule.kt`
- Modify: `core/network/src/main/kotlin/.../NetworkModule.kt`
- Test: `.../SubsonicAuthInterceptorTest.kt`, `.../SubsonicTokenTest.kt`

**Interfaces:**
- Produces:
  - `data class SubsonicCredentials(val baseUrl: HttpUrl, val userName: String, val secret: String, val apiKey: Boolean, val formPost: Boolean)` with `toString()` hiding `secret`.
  - `fun interface SubsonicCredentialSource { fun credentialsFor(url: HttpUrl): SubsonicCredentials? }` — #249 implements it over the saved accounts; this task binds a default returning `null`.
  - `internal data class SubsonicLogin(val userName: String, val secret: String, val apiKey: Boolean)` — a request tag that wins over the source (sign-in before an account exists).
  - `internal fun subsonicToken(password: String, salt: String): String`, `internal fun newSalt(): String`.
  - `class SubsonicAuthInterceptor @Inject constructor(source: SubsonicCredentialSource) : Interceptor`.
  - `NetworkModule.okHttpClient(failover, interceptors: Set<@JvmSuppressWildcards Interceptor>)`, with `@Multibinds abstract fun interceptors(): Set<Interceptor>` in `NetworkBindings`; `SubsonicModule` contributes `@Binds @IntoSet`.

- [ ] **Step 1: Write the failing tests**

`SubsonicTokenTest`: `subsonicToken("sesame", "c19b2d") == "26719a1196d2a940705a59634eb18eab"` (the Subsonic API example); `newSalt()` matches `[0-9a-f]{16}` and 100 calls give 100 different values; a non-ASCII password is hashed as UTF-8 (`subsonicToken("pâté", "abcdef")` equals `md5("pâtéabcdef".toByteArray(UTF_8))` hex).

`SubsonicAuthInterceptorTest` (MockWebServer, a client with the interceptor and a fixed source):
- `tagged login on a formPost-less request adds query credentials`: tag `SubsonicLogin("mq", "pw", apiKey = false)` -> query has `u=mq`, `t`, `s` with `t == subsonicToken("pw", s)`; no `p`.
- `formPost sends credentials in a form body`: source with `formPost = true`, a request tagged `ServerConnection` -> method `POST`, `Content-Type: application/x-www-form-urlencoded`, body holds the original query + `u`, `t`, `s`; request URL has no query.
- `untagged request to the account host gets query credentials`: `GET /rest/getCoverArt?id=al-1&size=300` without tag -> stays GET, query gains `u`, `t`, `s` (Coil and Media3 requests are never turned into POST: they may resend with `Range`).
- `api key replaces user and token`: `apiKey = true` -> `apiKey=pw`, no `u`, `t`, `s`.
- `other host untouched` and `non rest path untouched` (`/auth/login` on the account host): request unchanged.
- `base path is respected`: credentials `baseUrl = http://h/navidrome/` match `/navidrome/rest/ping`, not `/rest/ping`.

- [ ] **Step 2: Run, expect failure** — `./gradlew :provider:subsonic:testDebugUnitTest`, compilation fails.

- [ ] **Step 3: Implement** the files above. A request matches when its scheme, host, port equal the credentials' and its path starts with `<basePath>rest/`. `MessageDigest.getInstance("MD5")`, `SecureRandom` for the salt. Then the multibinding in `NetworkModule` (`addInterceptor` each, before `failover`) and `SubsonicModule` (`@Binds @IntoSet interceptor`, `@Provides` default `SubsonicCredentialSource { null }`).

- [ ] **Step 4: Run, expect pass** — `./gradlew :provider:subsonic:testDebugUnitTest :core:network:testDebugUnitTest :app:assembleDebug` (the app graph builds with the empty set path).

- [ ] **Step 5: Commit** — "#248 Subsonic credentials interceptor, Set<Interceptor> in the shared client".

### Task 3: Local Navidrome test server and fixtures

**Files:**
- Create: `tools/navidrome/run.sh`, `tools/navidrome/make-music.sh`, `tools/navidrome/record.sh`, `tools/navidrome/strip.py`, `tools/navidrome/.gitignore` (`bin/`, `data/`, `music/`), `docs/dev/navidrome-test-server.md`
- Create (recorded): `provider/subsonic/src/test/resources/subsonic/ping/open_subsonic.json`, `ping/no_credentials.json`, `ping/wrong_password.json`, `get_open_subsonic_extensions/navidrome_0_65_0.json`; hand-written: `ping/plain_subsonic.json` (`{"subsonic-response":{"status":"ok","version":"1.16.1"}}`, marked hand-written in the doc)

**Interfaces:**
- Produces: the fixture paths above (Task 4 reads them); `docs/dev/navidrome-test-server.md` (used by every later Subsonic issue).

- [ ] **Step 1:** `run.sh` downloads `navidrome_0.65.0_windows_amd64.zip` from the GitHub release into `tools/navidrome/bin/` once (checks the release's checksum file), then runs `navidrome.exe --musicfolder tools/navidrome/music --datafolder tools/navidrome/data --port 4599`. Port 4599, so it never collides with a real server on 4533.
- [ ] **Step 2:** `make-music.sh` generates 8 CC0 files with ffmpeg sine waves (FLAC 16/44, FLAC 24/96, MP3 320, Opus, one 6-channel FLAC, an E-AC-3 5.1 file, two more tracks of a second album), tagged with made-up artists (two album artists, one credit-only artist), two genres, one label, embedded synced lyrics in one file, ReplayGain tags.
- [ ] **Step 3:** First user without the web UI: `curl -X POST localhost:4599/auth/createAdmin -d '{"username":"mq","password":"mq-test-pw"}'`; documented in the doc with the "Players" page note (no forced transcoding).
- [ ] **Step 4:** `record.sh <endpoint> <case> [params]` calls the server with token auth and pipes through `strip.py` (drops `t`, `s`, `u`, replaces host names and absolute paths with `test-host` / `/music`), writing `src/test/resources/subsonic/<endpoint>/<case>.json`. Record the four fixtures above (`wrong_password` with password `nope`, `no_credentials` without `u`/`t`/`s`).
- [ ] **Step 5:** Check: `grep -rE '"(t|s|u|p|apiKey)"|mq-test-pw|192\.168|100\.' provider/subsonic/src/test/resources` prints nothing.
- [ ] **Step 6: Commit** — "#248 local Navidrome 0.65.0 test server, generated CC0 music, first fixtures".

### Task 4: `SubsonicAuthSource` and the extensions mapper

**Files:**
- Create: `.../SubsonicAuthSource.kt`, `.../dto/PingDto.kt`, `.../dto/ExtensionsDto.kt`, `.../SubsonicExtensions.kt`
- Modify: `core/model/src/main/kotlin/.../ServerInfo.kt`
- Test: `.../SubsonicAuthSourceTest.kt`, `.../SubsonicExtensionsTest.kt`, `core/model/src/test/.../ServerInfoTest.kt` (exists? extend; else create)

**Interfaces:**
- Consumes: `SubsonicHttp.get(...)` (Task 1), `SubsonicLogin` (Task 2), fixtures (Task 3).
- Produces:
  - `ServerInfo(id: ServerId, name: String, version: String, isSupported: Boolean = <Jellyfin rule: major >= 12>)` — a constructor field with the old rule as default, so Jellyfin code and tests do not change.
  - `class SubsonicAuthSource : AuthSource` — `serverInfo(connection)`: `getOpenSubsonicExtensions` without credentials (public on OpenSubsonic); `ServerInfo(ServerId(""), name = type capitalized ("Navidrome"), version = serverVersion before the first space, isSupported = openSubsonic == true)`. `login(connection, userName, password)`: `ping` tagged `SubsonicLogin(userName, password, apiKey = false)` -> `AuthSession(ServerId("sub-" + UUID), userId = userName, userName, accessToken = password)` (#249 replaces the fresh id with the saved one, ADR 0044). Quick Connect methods -> `Failure(Client(0, "unsupported"))`; `logout` -> `Success(Unit)` with no request.
  - `data class SubsonicExtensions(songLyrics, formPost, transcodeOffset, transcoding, playbackReport, apiKeyAuthentication, topSongsByArtistId, sonicSimilarity: Boolean)` and `suspend fun SubsonicAuthSource.extensions(connection): MqResult<SubsonicExtensions>`; #249 maps it into `ServerCapabilities`.

- [ ] **Step 1: Write the failing tests**
  - `ServerInfoTest`: `ServerInfo(id, "J", "12.2.0").isSupported` true; `"10.11.0"` false; explicit `isSupported = true` with version "0.65.0" true.
  - `server info from navidrome 0.65.0`: fixture `get_open_subsonic_extensions/navidrome_0_65_0.json` -> `ServerInfo(ServerId(""), "Navidrome", "0.65.0", isSupported = true)`; the request has no `u`, `t`, `s`.
  - `plain subsonic is unsupported`: `ping/plain_subsonic.json` served for `getOpenSubsonicExtensions` -> `isSupported = false`; an HTTP 404 for `getOpenSubsonicExtensions` also -> `isSupported = false` after a fallback `ping` (a non-OpenSubsonic server may not know the endpoint).
  - `login succeeds`: `ping/open_subsonic.json` -> `AuthSession` with `serverId.value` starting `sub-`, `userName = "mq"`, `accessToken = "pw"`; the request carries `u=mq`, `t`, `s`.
  - `wrong password is Unauthorized`: `ping/wrong_password.json` -> `Failure(Unauthorized)`.
  - `quick connect is unsupported`, `logout sends nothing` (`server.requestCount == 0`).
  - `SubsonicExtensionsTest`: the 0.65.0 fixture -> songLyrics, formPost, transcodeOffset, transcoding, playbackReport, apiKeyAuthentication, topSongsByArtistId true; sonicSimilarity false; an unknown name is ignored.
  - `no url leaves the module with credentials`: run every request shape of this task through a recording interceptor placed before `SubsonicAuthInterceptor`; none of the URLs contains `u=`, `t=`, `s=`, `p=`, `apiKey=`.

- [ ] **Step 2: Run, expect failure** — `./gradlew :provider:subsonic:testDebugUnitTest :core:model:test`.
- [ ] **Step 3: Implement** the DTOs (`@SerialName("openSubsonicExtensions")`, `type`, `serverVersion`, `openSubsonic`), the mapper, `ServerInfo`'s field and `SubsonicAuthSource` (constructor like `JellyfinAuthSource`: `@Inject constructor(okHttpClient, json, @IoDispatcher ioDispatcher)` building `SubsonicHttp`). Not bound as `AuthSource` yet (#249 registers providers).
- [ ] **Step 4: Run, expect pass** — same command, plus `./gradlew :provider:jellyfin:testDebugUnitTest` unchanged and green.
- [ ] **Step 5: Commit** — "#248 SubsonicAuthSource: discovery, login, extensions".

### Task 5: The `subsonic` skill and skill updates

**Files:**
- Create: `.claude/skills/subsonic/SKILL.md`
- Modify: `.claude/skills/architecture/SKILL.md` (module map: `:provider:subsonic`; section 10: Subsonic credentials ride in an interceptor), `.claude/skills/testing/SKILL.md` (section 4: Subsonic fixtures under `src/test/resources/subsonic/`, the local test server doc)

- [ ] **Step 1:** Write the skill in the `jellyfin` skill's sections (source of truth: OpenSubsonic spec + Navidrome 0.65.0, dates; client design; auth; library; images; stream; reporting; user data; playlists; lyrics; errors; R-list; done checklist). Sections not built yet say "#251" etc. R-list starts with: `R1 No header auth: credentials are request parameters, added only by SubsonicAuthInterceptor`, `R2 Errors arrive as HTTP 200 with status failed`, `R3 Error 44 (invalid API key) is Unauthorized, unlike ADR 0046's table`, `R4 serverVersion carries a commit suffix`, `R5 Coil and Media3 requests keep GET with query credentials; only SubsonicHttp calls use the formPost body`.
- [ ] **Step 2:** Add an amendment line to ADR 0046 for R3 and R5.
- [ ] **Step 3:** Full check: `./gradlew spotlessCheck :provider:subsonic:testDebugUnitTest :provider:jellyfin:testDebugUnitTest :core:network:testDebugUnitTest :core:model:test :app:assembleDebug lintDebug` — all green.
- [ ] **Step 4: Commit** — "#248 subsonic skill; architecture and testing skills list the provider".
