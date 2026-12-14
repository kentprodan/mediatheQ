# 0057 - Home screen widget with Glance

Date: 2026-12-14. Status: accepted.

## Context

The owner wants a home screen widget (2026-12-13): a mini player, then favorite playlists and smart playlists.
Widgets are RemoteViews; written by hand they need XML layouts per size and a RemoteViewsService for lists.

## Decision

- `androidx.glance:glance-appwidget` and `glance-material3` 1.2.0 (stable), only in `:feature:widget`.
- The widget reads `NowPlayingWidgetState` (`:core:playback`), which the playback service writes; it never connects a
  `MediaController`, which would start the service. The service tells the widget through a Hilt set of
  `NowPlayingWatcher`s (empty in the TV app, which has no widget module).
- Buttons are media button broadcasts to `MediatheqMediaButtonReceiver`, so play with the app closed resumes the saved
  queue (#43).

## Consequences

One more library (Glance, Compose-based) in the phone app. Glance has no screenshot tests here; the state is unit-tested.
