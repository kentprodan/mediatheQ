package io.github.kentprodan.mediatheq.core.designsystem.tv

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource

/** The TV app's icons (ADR 0037): the phone's Material Symbols, copied by value like the other tokens. */
object MqTvIcons {
    val Home: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_home)
    val Library: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_library_music)
    val Search: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_search)
    val NowPlaying: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_queue_music)
    val Settings: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_settings)
    val Play: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_play_arrow_filled)
    val Pause: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_pause_filled)
    val MusicNote: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_music_note)
    val Person: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_person)
    val Shuffle: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_shuffle)
    val Radio: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_radio)
    val Add: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_add)
    val Favorite: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_favorite)
    val FavoriteFilled: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_favorite_filled)
    val Resume: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_resume)
    val PlayNext: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_queue_play_next)
    val Repeat: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_repeat)
    val RepeatOne: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_repeat_one)
    val SkipNext: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_skip_next_filled)
    val SkipPrevious: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_skip_previous_filled)
    val Playing: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_graphic_eq)
    val Lyrics: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_lyrics)
    val More: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_more_vert)

    /** The sleep timer (#393), filled while one runs. */
    val Bedtime: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_bedtime)
    val BedtimeFilled: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_bedtime_filled)

    /** Video (#426): Movies, Series, and the watched mark on a poster. */
    val Movie: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_movie)
    val Series: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_tv)
    val Watched: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_check_circle_filled)

    /** Settings' categories (#580). */
    val Subtitles: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_subtitles)
    val Audio: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_graphic_eq)
    val Palette: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_palette)
    val Sync: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_sync)
    val Info: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_info)
    val DragHandle: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_drag_handle)

    /** The video player's bar (owner 2026-12-09). */
    val Chapters: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_list)
    val Quality: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_high_quality)
    val Zoom: ImageVector @Composable get() = ImageVector.vectorResource(R.drawable.tv_ic_aspect_ratio)
}
