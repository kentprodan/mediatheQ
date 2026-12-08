package io.github.kentprodan.mediatheq.feature.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.kentprodan.mediatheq.core.data.VideoPreferences
import io.github.kentprodan.mediatheq.core.data.WatchedRemoval
import io.github.kentprodan.mediatheq.core.designsystem.icon.MqIcons
import io.github.kentprodan.mediatheq.core.model.SkipMode
import io.github.kentprodan.mediatheq.core.model.SubtitleMode
import io.github.kentprodan.mediatheq.core.model.VideoQuality
import java.util.Locale

/**
 * Settings -> Playback -> Video (#276): the quality per network kind, the audio and subtitle defaults for items without
 * a choice, burn-in of styled subtitles, auto-play of the next episode, picture-in-picture and keeping the audio.
 */
internal fun LazyListScope.videoGroups(
    video: VideoPreferences,
    onAction: (SettingsAction) -> Unit,
    onOpenParental: () -> Unit = {},
    onRestore: () -> Unit,
) {
    fun set(change: VideoPreferences.() -> VideoPreferences) = onAction(SettingsAction.SetVideo { it.change() })
    item(key = "video_quality") {
        Group(R.string.settings_video_quality) {
            listOf(false to R.string.settings_quality_unmetered, true to R.string.settings_quality_metered)
                .forEach { (metered, title) ->
                    item { shapes ->
                        ChoiceItem(
                            shapes,
                            stringResource(title),
                            null,
                            VideoQuality.entries,
                            selected = video.quality(metered),
                            label = { it.label() },
                            onSelect = { quality ->
                                set {
                                    if (metered) {
                                        copy(
                                            meteredQuality = quality,
                                        )
                                    } else {
                                        copy(unmeteredQuality = quality)
                                    }
                                }
                            },
                        )
                    }
                }
        }
    }
    item(key = "video_tracks") {
        Group(R.string.settings_video_tracks) {
            item { shapes ->
                ChoiceItem(
                    shapes,
                    stringResource(R.string.settings_video_audio_language),
                    null,
                    LANGUAGES,
                    selected = video.audioLanguage,
                    label = { languageLabel(it, R.string.settings_video_file_default) },
                    onSelect = { set { copy(audioLanguage = it) } },
                )
            }
            item { shapes ->
                ChoiceItem(
                    shapes,
                    stringResource(R.string.settings_video_subtitles),
                    null,
                    SubtitleMode.entries,
                    selected = video.subtitleMode,
                    label = { stringResource(it.label) },
                    onSelect = { set { copy(subtitleMode = it) } },
                )
            }
            item { shapes ->
                ChoiceItem(
                    shapes,
                    stringResource(R.string.settings_video_subtitle_language),
                    stringResource(R.string.settings_video_subtitle_language_summary),
                    LANGUAGES,
                    selected = video.subtitleLanguage,
                    label = { languageLabel(it, R.string.settings_video_phone_language) },
                    onSelect = { set { copy(subtitleLanguage = it) } },
                    enabled = video.subtitleMode == SubtitleMode.Language,
                )
            }
            item { shapes ->
                SwitchItem(
                    shapes,
                    stringResource(R.string.settings_video_burn_in),
                    stringResource(R.string.settings_video_burn_in_summary),
                    video.burnInStyled,
                ) { set { copy(burnInStyled = it) } }
            }
        }
    }
    item(key = "video_skipping") {
        Group(R.string.settings_video_skipping) {
            listOf(
                R.string.settings_video_skip_intro to VideoPreferences::skipIntro,
                R.string.settings_video_skip_credits to VideoPreferences::skipCredits,
                R.string.settings_video_skip_recap to VideoPreferences::skipRecapPreview,
            ).forEach { (title, current) ->
                item { shapes ->
                    ChoiceItem(
                        shapes,
                        stringResource(title),
                        null,
                        SkipMode.entries,
                        selected = current(video),
                        label = { stringResource(it.label) },
                        onSelect = { mode ->
                            set {
                                when (title) {
                                    R.string.settings_video_skip_intro -> copy(skipIntro = mode)
                                    R.string.settings_video_skip_credits -> copy(skipCredits = mode)
                                    else -> copy(skipRecapPreview = mode)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
    item(key = "video_player") {
        Group(R.string.settings_video_player) {
            item { shapes ->
                SwitchItem(
                    shapes,
                    stringResource(R.string.settings_video_auto_play),
                    stringResource(R.string.settings_video_auto_play_summary),
                    video.autoPlayNext,
                ) { set { copy(autoPlayNext = it) } }
            }
            item { shapes ->
                SwitchItem(
                    shapes,
                    stringResource(R.string.settings_video_pip),
                    stringResource(R.string.settings_video_pip_summary),
                    video.pictureInPicture,
                ) { set { copy(pictureInPicture = it) } }
            }
            item { shapes ->
                SwitchItem(
                    shapes,
                    stringResource(R.string.settings_video_keep_audio),
                    stringResource(R.string.settings_video_keep_audio_summary),
                    video.keepAudio,
                ) { set { copy(keepAudio = it) } }
            }
        }
    }
    item(key = "video_parental") {
        Group(R.string.settings_parental_group) {
            pageRow(
                R.string.settings_parental,
                R.string.settings_parental_summary,
                { MqIcons.PrivacyTip },
                onOpenParental,
            )
        }
    }
    item(key = "video_notifications") {
        Group(R.string.settings_video_notifications) {
            item { shapes ->
                SwitchItem(
                    shapes,
                    stringResource(R.string.settings_video_new_episodes),
                    stringResource(R.string.settings_video_new_episodes_summary),
                    video.newEpisodeNotifications,
                ) { on -> set { copy(newEpisodeNotifications = on) } }
            }
        }
    }
    item(key = "video_downloads") {
        Group(R.string.settings_video_downloads) {
            item { shapes ->
                ChoiceItem(
                    shapes,
                    stringResource(R.string.settings_video_watched_removal),
                    stringResource(R.string.settings_video_watched_removal_summary),
                    WatchedRemoval.entries,
                    selected = video.watchedRemoval,
                    label = { stringResource(it.label) },
                    onSelect = { set { copy(watchedRemoval = it) } },
                )
            }
        }
    }
    item(key = "video_series") {
        Group(R.string.settings_video_series) {
            item { shapes ->
                SwitchItem(
                    shapes,
                    stringResource(R.string.settings_video_hide_overviews),
                    stringResource(R.string.settings_video_hide_overviews_summary),
                    video.hideUnwatchedOverviews,
                ) { on -> set { copy(hideUnwatchedOverviews = on) } }
            }
        }
    }
    restoreDefaultsGroup(onRestore)
}

/** `null` first ([languageLabel] names it); then the languages most libraries carry. */
private val LANGUAGES = listOf(null, "en", "ro", "ru", "fr", "de", "es", "it")

@Composable
private fun languageLabel(
    code: String?,
    unset: Int,
): String =
    code?.let { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()).replaceFirstChar(Char::titlecase) }
        ?: stringResource(unset)

@Composable
private fun VideoQuality.label(): String =
    maxHeight?.let { stringResource(R.string.settings_video_quality_height, it) }
        ?: stringResource(R.string.settings_video_quality_original)

private val SubtitleMode.label: Int
    get() =
        when (this) {
            SubtitleMode.Off -> R.string.settings_video_subtitles_off
            SubtitleMode.ForcedOnly -> R.string.settings_video_subtitles_forced
            SubtitleMode.Language -> R.string.settings_video_subtitles_language
        }

private val SkipMode.label: Int
    get() =
        when (this) {
            SkipMode.Off -> R.string.settings_video_skip_off
            SkipMode.Button -> R.string.settings_video_skip_button
            SkipMode.Auto -> R.string.settings_video_skip_auto
        }

private val WatchedRemoval.label: Int
    get() =
        when (this) {
            WatchedRemoval.Off -> R.string.settings_video_watched_removal_off
            WatchedRemoval.Now -> R.string.settings_video_watched_removal_now
            WatchedRemoval.OneDay -> R.string.settings_video_watched_removal_day
            WatchedRemoval.OneWeek -> R.string.settings_video_watched_removal_week
        }
