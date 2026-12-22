package io.github.kentprodan.mediatheq.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Raw audio preferences, exactly as stored; `:core:data` validates them. They survive sign-out. */
@Singleton
class AudioPreferencesStore
    @Inject
    constructor(
        @param:AudioPrefs private val dataStore: DataStore<Preferences>,
    ) {
        /** Stored values; empty preferences when the file cannot be read. */
        val values: Flow<StoredAudioPreferences> =
            dataStore.data
                .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
                .map(::read)

        /** What [prefs] hold; also run on a restored backup before it is written (#150). */
        internal fun read(prefs: Preferences) =
            StoredAudioPreferences(
                unmeteredQuality = prefs[UNMETERED_QUALITY],
                meteredQuality = prefs[METERED_QUALITY],
                streamingCacheGb = prefs[STREAMING_CACHE_GB],
                downloadsUnmeteredOnly = prefs[DOWNLOADS_UNMETERED_ONLY],
                downloadQuality = prefs[DOWNLOAD_QUALITY],
                maxParallelDownloads = prefs[MAX_PARALLEL_DOWNLOADS],
                autoDownloads = prefs[AUTO_DOWNLOADS],
                removeUnfavorited = prefs[REMOVE_UNFAVORITED],
                forceInstantTranscoding = prefs[FORCE_INSTANT_TRANSCODING],
                behavior =
                    StoredPlaybackBehavior(
                        preservePlayNextOrder = prefs[PB_PRESERVE_PLAY_NEXT],
                        rewindFirst = prefs[PB_REWIND_FIRST],
                        circular = prefs[PB_CIRCULAR],
                        keepPausedOnSkip = prefs[PB_KEEP_PAUSED],
                        stopRepeatOneOnSkip = prefs[PB_STOP_REPEAT_ONE],
                        retainPlayerState = prefs[PB_RETAIN_STATE],
                        weightedShuffle = prefs[PB_WEIGHTED_SHUFFLE],
                        bluetoothLyrics = prefs[PB_BLUETOOTH_LYRICS],
                        onlineLyrics = prefs[PB_ONLINE_LYRICS],
                        batterySaving = prefs[PB_BATTERY_SAVING],
                    ),
                outside =
                    StoredOutsideControls(
                        focusShortAction = prefs[AF_SHORT_ACTION],
                        focusNoResume = prefs[AF_NO_RESUME],
                        headsetSingle = prefs[HB_SINGLE],
                        headsetDouble = prefs[HB_DOUBLE],
                        headsetTriple = prefs[HB_TRIPLE],
                        headsetNext = prefs[HB_NEXT],
                        headsetPrevious = prefs[HB_PREVIOUS],
                        headsetSlow = prefs[HB_SLOW],
                        notificationPrevious = prefs[NB_PREVIOUS],
                        notificationNext = prefs[NB_NEXT],
                        notificationAction1 = prefs[NB_ACTION_1],
                        notificationAction2 = prefs[NB_ACTION_2],
                        notificationAction3 = prefs[NB_ACTION_3],
                    ),
                fadeInMs = prefs[TR_FADE_IN_MS],
                fadeOutMs = prefs[TR_FADE_OUT_MS],
                crossfadeMs = prefs[TR_CROSSFADE_MS],
                smartFades = prefs[TR_SMART_FADES],
                fadeOutCurve = prefs[TR_FADE_OUT_CURVE],
                fadeInCurve = prefs[TR_FADE_IN_CURVE],
                video =
                    StoredVideoPreferences(
                        unmeteredQuality = prefs[VIDEO_UNMETERED_QUALITY],
                        meteredQuality = prefs[VIDEO_METERED_QUALITY],
                        audioLanguage = prefs[VIDEO_AUDIO_LANGUAGE],
                        subtitleMode = prefs[VIDEO_SUBTITLE_MODE],
                        subtitleLanguage = prefs[VIDEO_SUBTITLE_LANGUAGE],
                        burnInStyled = prefs[VIDEO_BURN_IN_STYLED],
                        playbackDetails = prefs[VIDEO_PLAYBACK_DETAILS],
                        autoPlayNext = prefs[VIDEO_AUTO_PLAY_NEXT],
                        pictureInPicture = prefs[VIDEO_PICTURE_IN_PICTURE],
                        keepAudio = prefs[VIDEO_KEEP_AUDIO],
                        hideUnwatchedOverviews = prefs[VIDEO_HIDE_UNWATCHED_OVERVIEWS],
                        newEpisodeNotifications = prefs[VIDEO_NEW_EPISODE_NOTIFICATIONS],
                        watchedRemoval = prefs[VIDEO_WATCHED_REMOVAL],
                        watchedRemovalSince = prefs[VIDEO_WATCHED_REMOVAL_SINCE],
                        subtitleSize = prefs[VIDEO_SUBTITLE_SIZE],
                        displayMatch = prefs[VIDEO_DISPLAY_MATCH],
                        seekForwardSeconds = prefs[VIDEO_SEEK_FORWARD],
                        seekBackSeconds = prefs[VIDEO_SEEK_BACK],
                        subtitleBackground = prefs[VIDEO_SUBTITLE_BACKGROUND],
                        subtitleColor = prefs[VIDEO_SUBTITLE_COLOR],
                        skipIntro = prefs[VIDEO_SKIP_INTRO],
                        skipCredits = prefs[VIDEO_SKIP_CREDITS],
                        skipRecapPreview = prefs[VIDEO_SKIP_RECAP_PREVIEW],
                    ),
                autoActions =
                    StoredAutoActions(
                        volumePause = prefs[AA_VOLUME_PAUSE],
                        headphonePlay = prefs[AA_HEADPHONE_PLAY],
                        bluetoothPlay = prefs[AA_BLUETOOTH_PLAY],
                        pauseOnTaskRemoval = prefs[AA_PAUSE_TASK_REMOVAL],
                        ignoreRemoteStop = prefs[AA_IGNORE_REMOTE_STOP],
                    ),
            )

        /** Stores the streaming quality [name] for [metered] networks, or for unmetered ones. */
        suspend fun setStreamingQuality(
            metered: Boolean,
            name: String,
        ) {
            dataStore.edit { it[if (metered) METERED_QUALITY else UNMETERED_QUALITY] = name }
        }

        suspend fun setStreamingCacheGb(gb: Int) {
            dataStore.edit { it[STREAMING_CACHE_GB] = gb }
        }

        suspend fun setDownloadsUnmeteredOnly(on: Boolean) {
            dataStore.edit { it[DOWNLOADS_UNMETERED_ONLY] = on }
        }

        /** The download quality (#144), as its name. */
        suspend fun setDownloadQuality(name: String) {
            dataStore.edit { it[DOWNLOAD_QUALITY] = name }
        }

        suspend fun setMaxParallelDownloads(count: Int) {
            dataStore.edit { it[MAX_PARALLEL_DOWNLOADS] = count }
        }

        /** Automatic downloads of favorites (#145), as its name. */
        suspend fun setAutoDownloads(name: String) {
            dataStore.edit { it[AUTO_DOWNLOADS] = name }
        }

        suspend fun setRemoveUnfavorited(on: Boolean) {
            dataStore.edit { it[REMOVE_UNFAVORITED] = on }
        }

        /** Removes every Media page value (#144, #145): Wi-Fi only, quality, parallel, automatic downloads. */
        suspend fun clearDownloads() {
            dataStore.edit {
                it.remove(DOWNLOADS_UNMETERED_ONLY)
                it.remove(DOWNLOAD_QUALITY)
                it.remove(MAX_PARALLEL_DOWNLOADS)
                it.remove(AUTO_DOWNLOADS)
                it.remove(REMOVE_UNFAVORITED)
            }
        }

        suspend fun setForceInstantTranscoding(on: Boolean) {
            dataStore.edit { it[FORCE_INSTANT_TRANSCODING] = on }
        }

        /** Removes both streaming qualities and instant transcoding (#138): the defaults apply again. */
        suspend fun clearDecoding() {
            dataStore.edit {
                it.remove(UNMETERED_QUALITY)
                it.remove(METERED_QUALITY)
                it.remove(FORCE_INSTANT_TRANSCODING)
            }
        }

        /** Stores every Playback behavior value at once (#138); null removes it. */
        suspend fun setBehavior(behavior: StoredPlaybackBehavior) {
            dataStore.edit { prefs ->
                fun put(
                    key: Preferences.Key<Boolean>,
                    value: Boolean?,
                ) {
                    if (value == null) prefs.remove(key) else prefs[key] = value
                }
                put(PB_PRESERVE_PLAY_NEXT, behavior.preservePlayNextOrder)
                put(PB_REWIND_FIRST, behavior.rewindFirst)
                put(PB_CIRCULAR, behavior.circular)
                put(PB_KEEP_PAUSED, behavior.keepPausedOnSkip)
                put(PB_STOP_REPEAT_ONE, behavior.stopRepeatOneOnSkip)
                put(PB_RETAIN_STATE, behavior.retainPlayerState)
                put(PB_WEIGHTED_SHUFFLE, behavior.weightedShuffle)
                put(PB_BLUETOOTH_LYRICS, behavior.bluetoothLyrics)
                put(PB_ONLINE_LYRICS, behavior.onlineLyrics)
                put(PB_BATTERY_SAVING, behavior.batterySaving)
            }
        }

        /** Audio focus (#139): every value at once; null removes it (the default). */
        suspend fun setAudioFocus(
            shortAction: String?,
            noResume: Boolean?,
        ) {
            dataStore.edit {
                it.put(AF_SHORT_ACTION, shortAction)
                it.put(AF_NO_RESUME, noResume)
            }
        }

        /** Headset buttons (#139): single / double / triple click, next / previous button, slow clicks. */
        suspend fun setHeadset(
            actions: Pair<List<String>, Pair<String, String>>?,
            slow: Boolean?,
        ) {
            dataStore.edit {
                it.put(HB_SINGLE, actions?.first?.get(0))
                it.put(HB_DOUBLE, actions?.first?.get(1))
                it.put(HB_TRIPLE, actions?.first?.get(2))
                it.put(HB_NEXT, actions?.second?.first)
                it.put(HB_PREVIOUS, actions?.second?.second)
                it.put(HB_SLOW, slow)
            }
        }

        /** Notification buttons (#139): the three actions, previous and next shown. */
        suspend fun setNotificationButtons(
            actions: List<String>?,
            showPrevious: Boolean?,
            showNext: Boolean?,
        ) {
            dataStore.edit {
                it.put(NB_ACTION_1, actions?.get(0))
                it.put(NB_ACTION_2, actions?.get(1))
                it.put(NB_ACTION_3, actions?.get(2))
                it.put(NB_PREVIOUS, showPrevious)
                it.put(NB_NEXT, showNext)
            }
        }

        /** Automatic actions (#141): every value at once; null removes it (the default). */
        suspend fun setAutoActions(actions: StoredAutoActions) {
            dataStore.edit {
                it.put(AA_VOLUME_PAUSE, actions.volumePause)
                it.put(AA_HEADPHONE_PLAY, actions.headphonePlay)
                it.put(AA_BLUETOOTH_PLAY, actions.bluetoothPlay)
                it.put(AA_PAUSE_TASK_REMOVAL, actions.pauseOnTaskRemoval)
                it.put(AA_IGNORE_REMOTE_STOP, actions.ignoreRemoteStop)
            }
        }

        /** Transitions (#142, #219): the whole page at once; null removes a value (the default). */
        suspend fun setTransitions(transitions: StoredTransitions) {
            dataStore.edit {
                it.put(TR_FADE_IN_MS, transitions.fadeInMs)
                it.put(TR_FADE_OUT_MS, transitions.fadeOutMs)
                it.put(TR_CROSSFADE_MS, transitions.crossfadeMs)
                it.put(TR_SMART_FADES, transitions.smartFades)
                it.put(TR_FADE_OUT_CURVE, transitions.fadeOutCurve)
                it.put(TR_FADE_IN_CURVE, transitions.fadeInCurve)
            }
        }

        /**
         * Settings -> Video (#276): every value at once, in this file so Backup carries it (#150); null removes one (the
         * default).
         */
        suspend fun setVideo(video: StoredVideoPreferences) {
            dataStore.edit {
                it.put(VIDEO_UNMETERED_QUALITY, video.unmeteredQuality)
                it.put(VIDEO_METERED_QUALITY, video.meteredQuality)
                it.put(VIDEO_AUDIO_LANGUAGE, video.audioLanguage)
                it.put(VIDEO_SUBTITLE_MODE, video.subtitleMode)
                it.put(VIDEO_SUBTITLE_LANGUAGE, video.subtitleLanguage)
                it.put(VIDEO_BURN_IN_STYLED, video.burnInStyled)
                it.put(VIDEO_PLAYBACK_DETAILS, video.playbackDetails)
                it.put(VIDEO_AUTO_PLAY_NEXT, video.autoPlayNext)
                it.put(VIDEO_PICTURE_IN_PICTURE, video.pictureInPicture)
                it.put(VIDEO_KEEP_AUDIO, video.keepAudio)
                it.put(VIDEO_HIDE_UNWATCHED_OVERVIEWS, video.hideUnwatchedOverviews)
                it.put(VIDEO_NEW_EPISODE_NOTIFICATIONS, video.newEpisodeNotifications)
                it.put(VIDEO_WATCHED_REMOVAL, video.watchedRemoval)
                it.put(VIDEO_WATCHED_REMOVAL_SINCE, video.watchedRemovalSince)
                it.put(VIDEO_SUBTITLE_SIZE, video.subtitleSize)
                it.put(VIDEO_DISPLAY_MATCH, video.displayMatch)
                it.put(VIDEO_SEEK_FORWARD, video.seekForwardSeconds)
                it.put(VIDEO_SEEK_BACK, video.seekBackSeconds)
                it.put(VIDEO_SUBTITLE_BACKGROUND, video.subtitleBackground)
                it.put(VIDEO_SUBTITLE_COLOR, video.subtitleColor)
                it.put(VIDEO_SKIP_INTRO, video.skipIntro)
                it.put(VIDEO_SKIP_CREDITS, video.skipCredits)
                it.put(VIDEO_SKIP_RECAP_PREVIEW, video.skipRecapPreview)
            }
        }

        private fun <T> MutablePreferences.put(
            key: Preferences.Key<T>,
            value: T?,
        ) {
            if (value == null) remove(key) else this[key] = value
        }

        private companion object {
            val UNMETERED_QUALITY = stringPreferencesKey("unmetered_quality")
            val METERED_QUALITY = stringPreferencesKey("metered_quality")
            val STREAMING_CACHE_GB = intPreferencesKey("streaming_cache_gb")
            val DOWNLOADS_UNMETERED_ONLY = booleanPreferencesKey("downloads_unmetered_only")
            val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
            val MAX_PARALLEL_DOWNLOADS = intPreferencesKey("max_parallel_downloads")
            val AUTO_DOWNLOADS = stringPreferencesKey("auto_downloads")
            val REMOVE_UNFAVORITED = booleanPreferencesKey("remove_unfavorited")
            val FORCE_INSTANT_TRANSCODING = booleanPreferencesKey("force_instant_transcoding")
            val PB_PRESERVE_PLAY_NEXT = booleanPreferencesKey("pb_preserve_play_next")
            val PB_REWIND_FIRST = booleanPreferencesKey("pb_rewind_first")
            val PB_CIRCULAR = booleanPreferencesKey("pb_circular")
            val PB_KEEP_PAUSED = booleanPreferencesKey("pb_keep_paused")
            val PB_STOP_REPEAT_ONE = booleanPreferencesKey("pb_stop_repeat_one")
            val PB_RETAIN_STATE = booleanPreferencesKey("pb_retain_state")
            val PB_WEIGHTED_SHUFFLE = booleanPreferencesKey("pb_weighted_shuffle")
            val PB_BLUETOOTH_LYRICS = booleanPreferencesKey("pb_bluetooth_lyrics")
            val PB_ONLINE_LYRICS = booleanPreferencesKey("pb_online_lyrics")
            val PB_BATTERY_SAVING = booleanPreferencesKey("pb_battery_saving")
            val AF_SHORT_ACTION = stringPreferencesKey("af_short_action")
            val AF_NO_RESUME = booleanPreferencesKey("af_no_resume")
            val HB_SINGLE = stringPreferencesKey("hb_single")
            val HB_DOUBLE = stringPreferencesKey("hb_double")
            val HB_TRIPLE = stringPreferencesKey("hb_triple")
            val HB_NEXT = stringPreferencesKey("hb_next")
            val HB_PREVIOUS = stringPreferencesKey("hb_previous")
            val HB_SLOW = booleanPreferencesKey("hb_slow")
            val NB_PREVIOUS = booleanPreferencesKey("nb_previous")
            val NB_NEXT = booleanPreferencesKey("nb_next")
            val NB_ACTION_1 = stringPreferencesKey("nb_action_1")
            val NB_ACTION_2 = stringPreferencesKey("nb_action_2")
            val NB_ACTION_3 = stringPreferencesKey("nb_action_3")
            val TR_FADE_IN_MS = intPreferencesKey("tr_fade_in_ms")
            val TR_FADE_OUT_MS = intPreferencesKey("tr_fade_out_ms")
            val TR_CROSSFADE_MS = intPreferencesKey("tr_crossfade_ms")
            val TR_SMART_FADES = booleanPreferencesKey("tr_smart_fades")
            val TR_FADE_OUT_CURVE = stringPreferencesKey("tr_fade_out_curve")
            val TR_FADE_IN_CURVE = stringPreferencesKey("tr_fade_in_curve")
            val AA_VOLUME_PAUSE = booleanPreferencesKey("aa_volume_pause")
            val AA_HEADPHONE_PLAY = booleanPreferencesKey("aa_headphone_play")
            val AA_BLUETOOTH_PLAY = booleanPreferencesKey("aa_bluetooth_play")
            val AA_PAUSE_TASK_REMOVAL = booleanPreferencesKey("aa_pause_task_removal")
            val AA_IGNORE_REMOTE_STOP = booleanPreferencesKey("aa_ignore_remote_stop")
            val VIDEO_UNMETERED_QUALITY = stringPreferencesKey("video_unmetered_quality")
            val VIDEO_METERED_QUALITY = stringPreferencesKey("video_metered_quality")
            val VIDEO_AUDIO_LANGUAGE = stringPreferencesKey("video_audio_language")
            val VIDEO_SUBTITLE_MODE = stringPreferencesKey("video_subtitle_mode")
            val VIDEO_SUBTITLE_LANGUAGE = stringPreferencesKey("video_subtitle_language")
            val VIDEO_BURN_IN_STYLED = booleanPreferencesKey("video_burn_in_styled")
            val VIDEO_PLAYBACK_DETAILS = booleanPreferencesKey("video_playback_details")
            val VIDEO_AUTO_PLAY_NEXT = booleanPreferencesKey("video_auto_play_next")
            val VIDEO_PICTURE_IN_PICTURE = booleanPreferencesKey("video_picture_in_picture")
            val VIDEO_KEEP_AUDIO = booleanPreferencesKey("video_keep_audio")
            val VIDEO_HIDE_UNWATCHED_OVERVIEWS = booleanPreferencesKey("video_hide_unwatched_overviews")
            val VIDEO_NEW_EPISODE_NOTIFICATIONS = booleanPreferencesKey("video_new_episode_notifications")
            val VIDEO_WATCHED_REMOVAL = stringPreferencesKey("video_watched_removal")
            val VIDEO_WATCHED_REMOVAL_SINCE = longPreferencesKey("video_watched_removal_since")
            val VIDEO_SUBTITLE_SIZE = stringPreferencesKey("video_subtitle_size")
            val VIDEO_DISPLAY_MATCH = stringPreferencesKey("video_display_match")
            val VIDEO_SEEK_FORWARD = intPreferencesKey("video_seek_forward_seconds")
            val VIDEO_SEEK_BACK = intPreferencesKey("video_seek_back_seconds")
            val VIDEO_SUBTITLE_BACKGROUND = stringPreferencesKey("video_subtitle_background")
            val VIDEO_SUBTITLE_COLOR = stringPreferencesKey("video_subtitle_color")
            val VIDEO_SKIP_INTRO = stringPreferencesKey("video_skip_intro")
            val VIDEO_SKIP_CREDITS = stringPreferencesKey("video_skip_credits")
            val VIDEO_SKIP_RECAP_PREVIEW = stringPreferencesKey("video_skip_recap_preview")
        }
    }

/** Audio preferences as stored; any field may be missing or out of date. */
data class StoredAudioPreferences(
    val unmeteredQuality: String? = null,
    val meteredQuality: String? = null,
    val streamingCacheGb: Int? = null,
    val downloadsUnmeteredOnly: Boolean? = null,
    val downloadQuality: String? = null,
    val maxParallelDownloads: Int? = null,
    val autoDownloads: String? = null,
    val removeUnfavorited: Boolean? = null,
    val forceInstantTranscoding: Boolean? = null,
    val behavior: StoredPlaybackBehavior = StoredPlaybackBehavior(),
    val outside: StoredOutsideControls = StoredOutsideControls(),
    val autoActions: StoredAutoActions = StoredAutoActions(),
    val fadeInMs: Int? = null,
    val fadeOutMs: Int? = null,
    val crossfadeMs: Int? = null,
    val smartFades: Boolean? = null,
    val fadeOutCurve: String? = null,
    val fadeInCurve: String? = null,
    val video: StoredVideoPreferences = StoredVideoPreferences(),
)

/** Settings -> Playback -> Transitions as stored (#142, #219); `null` = not set. */
data class StoredTransitions(
    val fadeInMs: Int? = null,
    val fadeOutMs: Int? = null,
    val crossfadeMs: Int? = null,
    val smartFades: Boolean? = null,
    val fadeOutCurve: String? = null,
    val fadeInCurve: String? = null,
)

/** Settings -> Video as stored (#276); `null` = not set. */
data class StoredVideoPreferences(
    val unmeteredQuality: String? = null,
    val meteredQuality: String? = null,
    val audioLanguage: String? = null,
    val subtitleMode: String? = null,
    val subtitleLanguage: String? = null,
    val burnInStyled: Boolean? = null,
    val playbackDetails: Boolean? = null,
    val autoPlayNext: Boolean? = null,
    val pictureInPicture: Boolean? = null,
    val keepAudio: Boolean? = null,
    val skipIntro: String? = null,
    /** No spoilers (#428): unwatched episodes show no overview. */
    val hideUnwatchedOverviews: Boolean? = null,
    val newEpisodeNotifications: Boolean? = null,
    /** `WatchedRemoval` name (#413). */
    val watchedRemoval: String? = null,
    /** Epoch milliseconds (#413). */
    val watchedRemovalSince: Long? = null,
    /** The subtitle style's parts (#429), `SubtitleStyle` enum names. */
    val subtitleSize: String? = null,
    val subtitleBackground: String? = null,
    val subtitleColor: String? = null,
    /** `DisplayMatch` name (#384). */
    val displayMatch: String? = null,
    /** The player's seek steps (owner 2026-12-09). */
    val seekForwardSeconds: Int? = null,
    val seekBackSeconds: Int? = null,
    val skipCredits: String? = null,
    val skipRecapPreview: String? = null,
)

/** Automatic actions as stored (#141); `null` = not set. */
data class StoredAutoActions(
    val volumePause: Boolean? = null,
    val headphonePlay: Boolean? = null,
    val bluetoothPlay: Boolean? = null,
    val pauseOnTaskRemoval: Boolean? = null,
    val ignoreRemoteStop: Boolean? = null,
)

/** Audio focus, headset and notification buttons as stored (#139); `null` = not set. */
data class StoredOutsideControls(
    val focusShortAction: String? = null,
    val focusNoResume: Boolean? = null,
    val headsetSingle: String? = null,
    val headsetDouble: String? = null,
    val headsetTriple: String? = null,
    val headsetNext: String? = null,
    val headsetPrevious: String? = null,
    val headsetSlow: Boolean? = null,
    val notificationPrevious: Boolean? = null,
    val notificationNext: Boolean? = null,
    val notificationAction1: String? = null,
    val notificationAction2: String? = null,
    val notificationAction3: String? = null,
)

/** Playback behavior as stored (#138); `null` = not set. */
data class StoredPlaybackBehavior(
    val preservePlayNextOrder: Boolean? = null,
    val rewindFirst: Boolean? = null,
    val circular: Boolean? = null,
    val keepPausedOnSkip: Boolean? = null,
    val stopRepeatOneOnSkip: Boolean? = null,
    val retainPlayerState: Boolean? = null,
    val weightedShuffle: Boolean? = null,
    val bluetoothLyrics: Boolean? = null,
    val onlineLyrics: Boolean? = null,
    val batterySaving: Boolean? = null,
)
