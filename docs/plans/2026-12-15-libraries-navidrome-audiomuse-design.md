# Design: libraries, Navidrome, AudioMuse-AI

- Status: Approved by the owner 2026-12-15 (switch pauses and restores the other library's queue, as proposed)
- Date: 2026-12-15
- Builds on: [servers1-navidrome.md](servers1-navidrome.md) (accepted 2026-11-11, issues #248-#257), ADRs 0036, 0042-0046, 0051.

## 1. Intent

The owner will listen to music mostly from Navidrome (two libraries: stereo and spatial) and keep Jellyfin for
movies and series. Today the app merges every library of a server into one, and switching servers restarts the app.
The owner wants:

- Navidrome as a full second provider: everything Jellyfin does, plus what Navidrome does better.
- **Libraries, not servers, as the unit.** The owner checks which libraries of which servers the app may use; Home's
  menu (today Music / Video / Both) lists those libraries, each with its name, the server's mark (Jellyfin or
  Navidrome) and an icon of its kind (music, movies, series). **One library is shown at a time**: with the spatial
  library chosen, only spatial music is visible, never mixed with the stereo one. The owner's words: merging is not
  wanted, and the Jellyfin merge of today is a fault.
- **Switching never restarts the app** ("a restart is hypocrisy").
- **As much from AudioMuse-AI as possible** (sonic analysis connected to the owner's Navidrome).
- The waveform is next, after this work (not here).

## 2. Goals, non-goals, anti-goals

Goals
- Sign in to Navidrome 0.65 (OpenSubsonic), sync, play, favorite, rate, playlists, lyrics, downloads (plan #248-#256).
- Libraries per account: listed, checked on / off, one active; the active one alone feeds Home, Library, Search,
  Downloads, mixes and playback.
- In-process switch between any two checked libraries, of the same server or of different servers.
- Spatial library: its Atmos tracks carry the Dolby Atmos mark and the Atmos playback rule.
- AudioMuse: sonic radio, instant mix, similar artists through Navidrome; later its own API for more.
- Navidrome extras: Now Playing report on the server, seeking in converted streams, top songs by artist, API keys.

Non-goals
- No merged view of two libraries (anti-goal, see below). No server switcher that keeps two libraries on screen.
- Play queue sync between devices (`indexBasedQueue`), shares, podcasts, internet radio, jukebox: later.
- The TV picker: the TV keeps working (section 5.7) but gets no library menu now.
- Waveform rework: the next project.

Anti-goals (a failure even if it works)
- Anything from another library visible in the active one: a list, a search hit, a mix track, a download, a Home row.
- A switch that restarts, flashes the splash screen, or loses the place in the queue.
- A switch that loses waiting favorites / ratings or downloads of the library left.

## 3. Approaches (chosen with the owner)

| | How | Trade-off |
|---|---|---|
| **A. One database per library (chosen)** | Each library has its own Room file and is synced alone (Jellyfin `ParentId`, Subsonic `musicFolderId`). The switch opens another file. | Separation by construction, no query changes, reuses ADR 0036's per-account files. A playlist with tracks from two libraries shows, in each library, only that library's tracks. |
| B. One database per server, filtered by library | Each row carries its library; every list query filters. | Playlists stay whole, but dozens of queries change, artists / genres need link tables, and every forgotten filter leaks another library. |
| C. Keep the restart, make it faster | ADR 0036 as is. | Rejected by the owner. |

The owner chose A on 2026-12-15 ("Da, mergem pe varianta").

## 4. What the owner decided

- Navidrome plan #248-#256 as written, with API keys (#257) now in scope: Navidrome 0.65.0 (the owner's server,
  `192.168.178.34:4533`, checked 2026-12-15) advertises `apiKeyAuthentication`.
- Libraries as the unit, checked to be available, one shown at a time, no merging (also for Jellyfin).
- Home's mode menu becomes the library menu: name, server mark, kind icon.
- No restart on a switch.
- AudioMuse: everything we can get.

## 5. Design

### 5.1 Libraries

- `Library` (`:core:model`): `id` (local uuid), `account` (account id), `serverLibraryId` (Jellyfin view id /
  Subsonic music folder id), `name` (the server's), `kind` (`Music`, `Movies`, `Series`), `enabled`, `spatial`,
  `database` (file name).
- The provider lists them: Jellyfin `/UserViews` (`CollectionType` `music`, `movies`, `tvshows`; `mixed` / others are
  left out), Subsonic `getMusicFolders` (all `Music`). `LibrarySource.libraries()` is new in `:core:server`.
- Stored in DataStore beside the accounts (`LibraryStore`), refreshed at each sign-in and each sync of the account
  (a library gone from the server is unchecked and its file deleted; a new one is listed unchecked, so nothing
  appears without the owner's check).
- `spatial`: a switch per library; on by default when the name contains "spatial", "atmos" or "dolby" (case
  ignored). On a Subsonic library with `spatial`, a track whose codec is E-AC-3, TrueHD or AC-4 with more than two
  channels maps to `SpatialFormat.DolbyAtmos` (Subsonic itself has no spatial field). Jellyfin keeps its own
  `AudioSpatialFormat`.

### 5.2 One database per library, switched in the process

- ADR 0036 becomes "one database per library" (new ADR, supersedes 0036's restart). `AccountDatabases` becomes
  `LibraryDatabases`: `active: StateFlow<MediatheqDatabase>`, opened databases cached for the process (a handful; never
  closed while the process lives, so no in-flight write hits a closed file).
- DAOs stay injected as today, but each is bound to a **forwarding DAO**: calls go to the active database's DAO; a
  method that returns a `Flow` returns `active.flatMapLatest { it.dao().method(args) }`, so every screen's flow
  re-emits from the new library by itself. Implementation choice is the builder's (a `java.lang.reflect.Proxy` per
  DAO interface needs about one small class and R8 keep rules; hand-written delegates are the fallback). Repositories
  and ViewModels do not change.
- `@ActiveDatabase String` becomes a `StateFlow<String>`; its few readers (download origins, waveforms, covers)
  follow it.
- The active provider (ADR 0043's delegates) follows the active library's account in the same way.
- **The switch** (`LibrarySwitcher` in `:core:data`), in this order: playback pauses and the queue's place is saved
  in the old database; the active library is written (DataStore); the forwarding DAOs move; the new library's saved
  queue is restored paused; navigation stacks reset to Home; a sync starts when the library's last sync is older than
  15 minutes (the plan's stale rule). My call: pausing and restoring the other library's queue matches what the
  restart did; keeping the old library's track playing across the switch is possible later.
- Only the active library syncs (the others keep their last copy, offline included). My call: syncing every checked
  library in the background doubles server load and work for libraries not looked at.
- **Migration:** at the first start of this version each account's existing database is given to the account's first
  music library (or, without one, its first library): the queue, resumes, waveforms, smart playlists, waiting user
  data and downloads stay. Its next sync replaces the other libraries' items (the sync's table swap already does
  this). The other libraries start empty and sync when first opened.

### 5.3 App mode becomes the library kind

- `AppMode` (ADR 0051) is no longer chosen: the active library's kind decides it (`Music` -> music, `Movies` /
  `Series` -> video). Home's video sections show movies in a Movies library and episodes in a Series library.
- Settings -> Interface -> App mode and the onboarding mode step go; the onboarding step becomes the library checklist.

### 5.4 What the owner sees

Home, the mode button in the search bar opens:

```
┌ Libraries ──────────────────────────────┐
│ ✓ ♪  Music              (N)             │
│   ♪  Spatial music      (N)             │
│   🎬 Filme              (J)             │
│   📺 Seriale            (J)             │
│ ─────────────────────────────────────── │
│   ⚙  Manage libraries                   │
└─────────────────────────────────────────┘
```

- Only checked libraries are listed; the active one has the check (radio semantics). The button shows the active
  library's kind icon. Server marks: monochrome Jellyfin / Navidrome marks (licenses checked by the builder; letter
  marks "J" / "N" if a license does not allow it).
- **Manage libraries** = Settings -> Manage media providers (#147): under each account its libraries as checkbox rows
  (kind icon, name, a "Spatial audio" switch on music libraries). At least one library stays checked.
- Onboarding: after sign-in, the account's libraries as the same checklist (music libraries checked by default),
  then the first checked library opens.
- A switch shows the new library's Home at once from its database (no spinner); a stale one syncs behind it.

### 5.5 Navidrome

As [servers1-navidrome.md](servers1-navidrome.md), with these changes:

- Sign-in: address + user + password (token auth, ADR 0046) or an API key (#257, now possible on 0.65).
- Sync per library: `getArtists`, `getAlbumList2`, `search3` with `musicFolderId`; playlists are synced into every
  music library, each keeping only the tracks of that library (entries kept in server order with their indexes, so
  `songIndexToRemove` and the rewrite still address the server's positions).
- Extras: `playbackReport` (start / progress / stop, so Navidrome's Now Playing shows the app; supersedes "scrobble
  only"), `transcodeOffset` (seeking in a converted stream restarts it at the offset; `canSeek = true` then),
  `topSongsByArtistId` (the artist page's top tracks).
- Reachability away from home: the owner's Navidrome did not answer over Tailscale on 2026-12-15; that is server
  setup on the owner's side (an address is added in the account like Jellyfin's, ADR 0053).

### 5.6 AudioMuse-AI

Step 1, through Navidrome (no extra setup in the app; needs the AudioMuse plugin enabled in Navidrome):
- "Start radio" on a track = `getSimilarSongs2` (AudioMuse's sonic similarity, Navidrome's Instant Mix).
- Artist radio = `getSimilarSongs` on the artist (AudioMuse artist similarity).
- Artist page: a "Similar artists" row from `getArtistInfo2` `similarArtist`, kept to artists of the active library.
- Album page "More like this" (#380) = the albums of `getSimilarSongs2` on the album's tracks, in this library.
- Track mix / Album mix on Home seed from these when the server answers, else as today.
- The OpenSubsonic `sonicSimilarity` extension (`GetSonicSimilarTracks`, `FindSonicPath`) when the server lists it:
  the owner's 0.65.0 does not (checked 2026-12-15), so it is used only when it appears.

Step 2, AudioMuse's own API (an optional "AudioMuse" address and API token on the Navidrome account, `Authorization:
Bearer`; AudioMuse uses Navidrome's song ids, so results map to the library directly):
- Song path: "Path to..." from a track's menu to another track (`/api/find_path`), played as a queue.
- Song Alchemy: a mix from several chosen tracks (`/api/alchemy`).
- Similar by other engines (lyrics `/api/sem_grove/search`, CLAP `/api/clap/search_by_song`) as choices of the radio.
- Text search by mood / sound ("calm piano") and the sonic fingerprint mix, if the owner's instance exposes them
  (paths not confirmed: read its `/apidocs` first).
- Every result is kept to the active library's tracks.

### 5.7 TV

The TV app shares `:core:data`. Until its own picker comes with the TV music screens, the TV keeps one library per
account that is "the whole server" (kind `Mixed`, synced without `ParentId`), so it behaves as today. My call: the
TV redesign order puts music last and the TV needs music and video rows together on its Home now.

## 6. Constraints

- Architecture rules: no new module edges beyond the plan's; `:core:server` stays neutral; ADRs for 0036's change,
  the library model and the AudioMuse API client (it is a second HTTP service, in `:provider:subsonic` or its own
  `:provider:audiomuse`, the builder's call with an ADR).
- Secrets: the Navidrome password / API key and the AudioMuse token are stored like the Jellyfin token (ADR 0013).
- Tests per the testing skill: contract fixtures from the pinned test Navidrome (never the owner's library), the
  migration tested on a copy of a real-shaped database, the switch tested for "nothing from the old library".
- The owner's real servers are used for manual tests only; no destructive call on them from automation.

## 7. Left to the builder

- Forwarding DAO technique; how the library list is kept fresh; the order of issues (the plan's #248-#256 first,
  then libraries, then AudioMuse is the expected order, since a second server is what makes the picker useful).
- Exact icons and strings; the server marks' licenses.
- Whether AudioMuse's client is its own module.
