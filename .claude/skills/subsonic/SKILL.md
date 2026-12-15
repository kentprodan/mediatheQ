---
name: subsonic
description: Rules and known behaviors of the OpenSubsonic API (Navidrome) for mediatheQ's :provider:subsonic module - auth (token, API key), the credentials interceptor, discovery and extensions, library sync, cover art, stream selection, reporting, user data, playlists, lyrics, errors and server quirks. Use for any code that talks to Navidrome or another Subsonic server, or maps its data.
---

# mediatheQ - Subsonic provider (Navidrome)

Target: **OpenSubsonic servers, Navidrome 0.65+** (the owner's server runs 0.65.0 as of 2026-12-15; the local test
server is pinned to the same, `docs/dev/navidrome-test-server.md`). Plain Subsonic servers without OpenSubsonic are
unsupported. All Subsonic code lives in `:provider:subsonic` and implements the interfaces in `:core:server` (see
`architecture`). Plan: `docs/plans/servers1-navidrome.md`, design `docs/plans/2026-12-15-libraries-navidrome-audiomuse-design.md`.

## 0. Source of truth

- OpenSubsonic API reference and extensions: https://opensubsonic.netlify.app/docs/ (checked 2026-11-11, 2026-12-15).
- Navidrome's Subsonic compatibility: https://www.navidrome.org/docs/developers/subsonic-api/
- Behavior is confirmed against the local test server before it becomes a fixture; never against the owner's server
  or library (personal data).

## 1. Client design

- `SubsonicHttp` is the one place calls are built: `<base>/rest/<endpoint>` with `v=1.16.1`, `c=mediatheQ`, `f=json`
  (the `c` value is the player name on Navidrome's Players page). It unwraps `subsonic-response` and maps a `failed`
  status to `MqError` (R2). GETs retry 3 times on network errors and 5xx like `JellyfinHttp`; writes never.
- DTOs (`dto/`) never leave the module; mappers produce `:core:model` types.
- Ids are Navidrome's strings (MD5 hashes or UUIDs); inside the provider they get a kind prefix (`s/`, `al/`, `ar/`,
  `pl/`, plan section 5) so `UserDataSink` / `PlaylistEditor` know which parameter to send (#251).

## 2. Authentication (ADR 0046)

- Token auth: `u`, `t = md5(password + s)` (lower-case hex, UTF-8), `s` = 16 random hex characters, new for every
  request. Never `p`. With `apiKeyAuthentication` the secret may be an API key: `apiKey=<key>`, no `u`/`t`/`s`.
- `SubsonicAuthInterceptor` (in the shared OkHttp client through `:core:network`'s `Set<Interceptor>`) is the only
  code that writes credentials (R1). It acts on `<base>/rest/*` requests whose scheme, host, port and base path match
  a saved account (`SubsonicCredentialSource`, #249), or on a request tagged `SubsonicLogin` (sign-in). Everything
  else (Jellyfin, LRCLIB, GitHub, `/auth/*`) passes untouched.
- `SubsonicHttp` calls go as a POST form when the server lists `formPost`; Coil and Media3 requests stay GET with
  query credentials (R5).
- `login` = `ping` with the credentials; the session's secret is the password (stored encrypted, ADR 0013). Quick
  Connect does not exist: those methods answer `Client(0, "unsupported")`. `logout` is local only.
- The `ServerId` is generated at the first sign-in (`sub-<uuid>`, ADR 0044); before that `ServerInfo.id` is
  `SUBSONIC_SERVER_INFO_ID`, never saved.

- Onboarding (#250): the picker passes `ProviderKind.Subsonic` through `OnboardingServerKey` / `AddAccountKey` /
  `OnboardingLoginKey` to `checkServer` and `login`; no Quick Connect. 41 / 42 read as wrong credentials (Navidrome
  always takes token auth).

## 3. Discovery

- `serverInfo` = `getOpenSubsonicExtensions` without credentials (public on OpenSubsonic). Name = `type` capitalized,
  version = `serverVersion` before the first space (R4), supported = `openSubsonic == true`. A server that does not
  know the endpoint is asked `ping` anonymously (its `failed` answer still identifies it) and reported unsupported.
- `SubsonicExtensions` lists the extensions the app uses: `songLyrics`, `formPost`, `transcodeOffset`, `transcoding`,
  `playbackReport`, `apiKeyAuthentication`, `topSongsByArtistId`, `sonicSimilarity`. Unknown names are ignored.

## 4. Library, images, stream, reporting, user data, playlists, lyrics

- Library (#251, `SubsonicLibrarySource`): album artists = `getArtists` entries with role `albumartist` (no `roles`:
  `albumCount > 0`), sliced in memory; albums = `getAlbumList2?type=alphabeticalByName&size&offset`; tracks =
  `search3?query=&artistCount=0&albumCount=0&songCount&songOffset`; playlists = `getPlaylists` (sliced), entries =
  `getPlaylist` all at once, an entry's id = its position. Ids carry their kind (`SubsonicId`: `s/`, `al/`, `ar/`, `pl/`,
  and `ge/` / `lb/` + the name for genres and labels, which have no id). Codec = the file's `suffix`; 0 bit depth,
  rate or channels = unknown. Ratings 1-5 = 2-10. Whole server for now; `musicFolderId` comes with the libraries
  project.
- Covers: `Artwork(coverArt, tag = "")`; `imageUrl` = `rest/getCoverArt?v&c&id&size` (size rounded up to 100) with no
  credentials, which the interceptor adds per request (R1).
- Playback (#252, `SubsonicPlaybackSource`): `getSong`, then the app chooses (`chooseStream`; the server does not):
  the file's `suffix` (as container and, mapped, codec) in the profile and its `bitRate` under the cap = `stream?id&format=raw`
  (`DirectPlay`, seekable, `sizeBytes`), else `stream?id&format=<profile codec>&maxBitRate=<kbps>` (`Transcode`, one live
  stream: `canSeek = false`, `segmented = false`). Nothing in headers or the URL; the interceptor signs each request.
- Reports: with the `playbackReport` extension (Navidrome 0.65 lists it; read once per address from
  `getOpenSubsonicExtensions`, a failed read asks again) every report is `reportPlayback?mediaId&mediaType=song&positionMs&state`:
  start and progress (pause, seek, resume, the tick) = `playing` / `paused`, stop = `stopped` with
  `ignoreScrobble=false` only when half the track or 4 minutes were heard (else `true`; a failed play stops with
  `true`); the server counts the play, so no `scrobble` then, and a stop is never retried. Without the extension: start =
  `scrobble?id&submission=false` (Now Playing), no progress calls, stop = `scrobble?id&submission=true&time=<ms>` under
  the same rule, a failed play sends nothing. A play from the cache or a download (unknown session) asks `getSong` for
  the length first. `stream` never counts a play.
- User data (#253, `SubsonicUserDataSink`): `star` / `unstar` with `id` (song), `albumId` or `artistId` by the id's
  kind; `setRating?id&rating=1..5` (the app's 0-10 / 2, half stars round up; 0 clears). Writes never retry. With
  `ratingSteps = 5` the app shows whole stars only and hides the half-star mode (`LibraryPreferences.halfStarsAvailable`).
- Lyrics (#253, `SubsonicLyricsSource`): `getLyricsBySongId?id`, the first synced entry with lines, else the first with
  lines; `start` ms minus `offset` (positive = sooner). No entry, or not found (code 70) = `null`, so LRCLIB
  may fill in; other errors stay errors. Playlists cannot be starred (no `pl/` in `star`).
- Downloads (#255): no provider code of their own. `StreamResolver.downloadStream` hands `DeviceProfileBuilder.download`
  to `chooseStream`: Original = `format=raw` (continues mid-file with `Range`), a bitrate or a file the device cannot
  play = `format=opus&maxBitRate=<kbps>` as one file (Navidrome's opus transcoding is Ogg), recorded in
  `CONVERTED_DOWNLOAD` and never continued (jellyfin R12 applies). Covers go through `LibrarySource.image`. Without live
  events `LiveSync` runs `catchUp` on each return to the app while online: a sync when the last one is 15+ minutes old.
- Not built yet: seeking in conversions (`transcodeOffset` = `timeOffset` in seconds), the lyrics language choice.
- Playlists (#254, `SubsonicPlaylistEditor`): create = `createPlaylist?name` (tracks follow through add); rename =
  `updatePlaylist?playlistId&name`; delete = `deletePlaylist?id`; add = `updatePlaylist` with `songIdToAdd` repeated,
  200 per request (the interceptor makes it a form POST with `formPost`). Entries have no ids of their own: an entry's
  id is its track's (`s/<id>`), so edits act as on Jellyfin (jellyfin R13) and stay right after other and queued edits:
  remove = `getPlaylist`, then every copy's index as `songIndexToRemove`, one request; move = `getPlaylist`, the first
  copy to the new index, then `createPlaylist?playlistId&songId...` with the whole new order (replaces the songs).
  `readonly` (another user's, and Navidrome's smart playlists) = `Playlist.readOnly` (Room `read_only`, schema 29): listed
  and played, no Edit / Rename / Delete / reorder, not offered in Add to playlist.

- Settings -> Servers (#256): the row shows "Navidrome 0.65.0" (asked with `checkServer` as its own kind when the page
  opens) and one sentence per `ServerGap` of the capabilities (no live updates, whole stars, no Atmos info, conversions
  do not seek). Sign in again opens this provider's login with the user name filled in.

## 5. Errors

| Subsonic code | `MqError` |
|---|---|
| 40 wrong credentials, 41 token auth not supported, 42 mechanism not supported, 44 invalid API key | `Unauthorized` (R3) |
| 50 not authorized | `Forbidden` |
| 70 not found | `NotFound` |
| 0, 10, 20, 30, 43, others | `Client(code, message)` |

HTTP statuses outside the envelope: 401 `Unauthorized`, 403 `Forbidden`, 404 `NotFound`, 5xx `Server`, others `Client`.

## 6. Regression list (each has a named test - see `testing` skill)

- **R1 No header auth.** Credentials are request parameters, added only by `SubsonicAuthInterceptor`; no URL the
  provider returns, logs or hands to Coil / Media3 contains `u`, `t`, `s`, `p` or `apiKey`
  (`no url leaves the module with credentials`).
- **R2 Errors arrive as HTTP 200** with `status: failed` (`failed envelope on HTTP 200 maps the code`).
- **R3 Error 44 (invalid API key) is `Unauthorized`**, unlike ADR 0046's first table (amended).
- **R4 `serverVersion` carries a commit suffix**: "0.65.0 (b2debbb3)" (`server info from navidrome 0_65_0`).
- **R5 Coil and Media3 requests keep GET** with query credentials even with `formPost`: they may resend with `Range`
  (`untagged request to the account host gets query credentials`).
- **R6 API calls never follow redirects**: a 3xx is `Client(code)`, because a followed redirect carries the query or
  form credentials to wherever it points (`a redirect is not followed, so credentials never go to another host`).
  Coil and Media3 requests still follow redirects (shortcut: a server-controlled redirect to another host would see
  their query credentials; restrict them to the same origin if a reverse proxy setup needs it).
- **R7 Discovery errors are errors**: a network or server error on `getOpenSubsonicExtensions` is that error, not
  "unsupported"; only a server that answered without the endpoint is asked `ping`
  (`a server error on discovery is that error, not unsupported`).

- **R8 Listings have no total**: `getAlbumList2` and `search3` say nothing of the size, so a full page reports one
  more than seen and the last (short or empty) page the exact count; the sync then pages on without restarting
  (`albums page through getAlbumList2 by name and ask again after a full page`,
  `listings that do not know their size (subsonic) are read until a short page, each page once`).
- **R9 `getCoverArt` errors answer 200 with an XML body** (no `f=json` there): only an `image/*` body is a cover
  (`a cover is fetched with the interceptor's credentials, and an error body is not an image`).
- Fixtures of #251 are hand-written in the shape of Navidrome 0.65.0 over the test audio, not recorded: re-record them
  with `record.sh` when the test server runs.

## 7. Done checklist

- [ ] Every new endpoint has a recorded fixture from the local test server and a contract test of request and parse.
- [ ] No credentials in any URL the provider returns (R1 test covers the new request shapes).
- [ ] Capability-gated: a feature that needs an extension checks `SubsonicExtensions`.
- [ ] New quirk = fixture + test + R line here, same PR.
