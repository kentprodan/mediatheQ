package io.github.kentprodan.mediatheq.feature.settings

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.kentprodan.mediatheq.core.navigation.AboutSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.AddAccountKey
import io.github.kentprodan.mediatheq.core.navigation.AdvancedSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.AlbumPageSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.AppModeSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.ArtistPageSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.AudioFocusSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.AutoActionsSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.BackupSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.DecodingSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.GenrePageSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.HeadsetSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.HomeGenresSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.HomePageSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.HomeSectionSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.InterfaceSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.LibraryPageSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.LicensesKey
import io.github.kentprodan.mediatheq.core.navigation.MediaListsSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.NavigationSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.Navigator
import io.github.kentprodan.mediatheq.core.navigation.NotificationButtonsSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.NowPlayingSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.OnboardingLoginKey
import io.github.kentprodan.mediatheq.core.navigation.OutputKey
import io.github.kentprodan.mediatheq.core.navigation.OutputSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.ParentalControlsKey
import io.github.kentprodan.mediatheq.core.navigation.PlaybackBehaviorSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.PlaybackSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.PlaylistPageSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.PrivacyKey
import io.github.kentprodan.mediatheq.core.navigation.ProvidersSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.SearchPageSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.SettingsKey
import io.github.kentprodan.mediatheq.core.navigation.StorageGeneralSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.StorageImagesSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.StorageMediaSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.StoragePlaybackSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.StorageSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.ThemeSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.TransitionsSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.VideoSettingsKey

/**
 * Registers the Settings hub, its pages, the Audio page and the open-source licenses. [about] describes the app and the
 * phone; [onOpenShowcase] opens the theme showcase, which lives in the app (debug builds); [changelog],
 * [licensesReport] and [licenseNotices] read the bundled changelog (#151), the build's licenses report and the
 * libraries' NOTICE files (ADR 0022).
 */
fun EntryProviderScope<NavKey>.settingsEntry(
    navigator: Navigator,
    about: AboutInfo,
    onOpenShowcase: () -> Unit,
    changelog: () -> String,
    licensesReport: () -> String,
    licenseNotices: () -> String,
    onExportLogs: () -> Unit,
) {
    val back: () -> Unit = { navigator.back() }
    val openOutputs: () -> Unit = { navigator.navigateTo(OutputSettingsKey) }
    entry<SettingsKey> {
        SettingsHubRoute(
            onOpen = { navigator.navigateTo(it.key) },
            onOpenPage = { navigator.navigateTo(it.key) },
            onBack = back,
        )
    }
    entry<InterfaceSettingsKey> {
        SettingsPageRoute(
            SettingsPage.Interface,
            openOutputs,
            back,
            onOpenTheme = { navigator.navigateTo(ThemeSettingsKey) },
            onOpenNavigation = { navigator.navigateTo(NavigationSettingsKey) },
            onOpenMediaLists = { navigator.navigateTo(MediaListsSettingsKey) },
            onOpenNowPlaying = { navigator.navigateTo(NowPlayingSettingsKey) },
            onOpenHomePage = { navigator.navigateTo(HomePageSettingsKey) },
            onOpenLibraryPage = { navigator.navigateTo(LibraryPageSettingsKey) },
            onOpenAlbumPage = { navigator.navigateTo(AlbumPageSettingsKey) },
            onOpenArtistPage = { navigator.navigateTo(ArtistPageSettingsKey) },
            onOpenGenrePage = { navigator.navigateTo(GenrePageSettingsKey) },
            onOpenPlaylistPage = { navigator.navigateTo(PlaylistPageSettingsKey) },
            onOpenSearchPage = { navigator.navigateTo(SearchPageSettingsKey) },
            onOpenAdvanced = { navigator.navigateTo(AdvancedSettingsKey) },
            onOpenAppMode = { navigator.navigateTo(AppModeSettingsKey) },
        )
    }
    entry<AppModeSettingsKey> { SettingsPageRoute(SettingsPage.AppMode, openOutputs, back) }
    entry<ThemeSettingsKey> { SettingsPageRoute(SettingsPage.Theme, openOutputs, back) }
    entry<NavigationSettingsKey> { SettingsPageRoute(SettingsPage.Navigation, openOutputs, back) }
    entry<MediaListsSettingsKey> { SettingsPageRoute(SettingsPage.MediaLists, openOutputs, back) }
    entry<NowPlayingSettingsKey> { SettingsPageRoute(SettingsPage.NowPlaying, openOutputs, back) }
    entry<HomePageSettingsKey> {
        SettingsPageRoute(
            SettingsPage.Home,
            openOutputs,
            back,
            onOpenHomeSection = { navigator.navigateTo(HomeSectionSettingsKey(it)) },
            onOpenHomeGenres = { navigator.navigateTo(HomeGenresSettingsKey) },
        )
    }
    entry<HomeGenresSettingsKey> { HomeGenresRoute(back) }
    entry<LibraryPageSettingsKey> { SettingsPageRoute(SettingsPage.Library, openOutputs, back) }
    entry<AlbumPageSettingsKey> { SettingsPageRoute(SettingsPage.Album, openOutputs, back) }
    entry<ArtistPageSettingsKey> { SettingsPageRoute(SettingsPage.Artist, openOutputs, back) }
    entry<GenrePageSettingsKey> { SettingsPageRoute(SettingsPage.Genre, openOutputs, back) }
    entry<PlaylistPageSettingsKey> { SettingsPageRoute(SettingsPage.Playlist, openOutputs, back) }
    entry<SearchPageSettingsKey> { SettingsPageRoute(SettingsPage.Search, openOutputs, back) }
    entry<AdvancedSettingsKey> { SettingsPageRoute(SettingsPage.Advanced, openOutputs, back) }
    entry<PlaybackSettingsKey> {
        SettingsPageRoute(
            SettingsPage.Playback,
            openOutputs,
            back,
            onOpenBehavior = { navigator.navigateTo(PlaybackBehaviorSettingsKey) },
            onOpenDecoding = { navigator.navigateTo(DecodingSettingsKey) },
            onOpenAudioFocus = { navigator.navigateTo(AudioFocusSettingsKey) },
            onOpenHeadset = { navigator.navigateTo(HeadsetSettingsKey) },
            onOpenNotificationButtons = { navigator.navigateTo(NotificationButtonsSettingsKey) },
            onOpenAutoActions = { navigator.navigateTo(AutoActionsSettingsKey) },
            onOpenTransitions = { navigator.navigateTo(TransitionsSettingsKey) },
            onOpenVideo = { navigator.navigateTo(VideoSettingsKey) },
        )
    }
    entry<VideoSettingsKey> {
        SettingsPageRoute(
            SettingsPage.Video,
            openOutputs,
            back,
            onOpenParental = { navigator.navigateTo(ParentalControlsKey) },
        )
    }
    // Parental controls (#443): the TV's key, the phone's page.
    entry<ParentalControlsKey> { ParentalRoute(back) }
    entry<PlaybackBehaviorSettingsKey> { SettingsPageRoute(SettingsPage.PlaybackBehavior, openOutputs, back) }
    entry<DecodingSettingsKey> { SettingsPageRoute(SettingsPage.Decoding, openOutputs, back) }
    entry<AudioFocusSettingsKey> { SettingsPageRoute(SettingsPage.AudioFocus, openOutputs, back) }
    entry<HeadsetSettingsKey> { SettingsPageRoute(SettingsPage.Headset, openOutputs, back) }
    entry<NotificationButtonsSettingsKey> { SettingsPageRoute(SettingsPage.NotificationButtons, openOutputs, back) }
    entry<AutoActionsSettingsKey> { SettingsPageRoute(SettingsPage.AutoActions, openOutputs, back) }
    entry<TransitionsSettingsKey> { SettingsPageRoute(SettingsPage.Transitions, openOutputs, back) }
    entry<StorageSettingsKey> {
        SettingsPageRoute(
            SettingsPage.Storage,
            openOutputs,
            back,
            onOpenStoragePage = { page ->
                when (page) {
                    SettingsPage.StorageGeneral -> StorageGeneralSettingsKey
                    SettingsPage.StorageMedia -> StorageMediaSettingsKey
                    SettingsPage.StoragePlayback -> StoragePlaybackSettingsKey
                    else -> StorageImagesSettingsKey
                }.let(navigator::navigateTo)
            },
        )
    }
    entry<StorageGeneralSettingsKey> { SettingsPageRoute(SettingsPage.StorageGeneral, openOutputs, back) }
    entry<StorageMediaSettingsKey> { SettingsPageRoute(SettingsPage.StorageMedia, openOutputs, back) }
    entry<StoragePlaybackSettingsKey> { SettingsPageRoute(SettingsPage.StoragePlayback, openOutputs, back) }
    entry<StorageImagesSettingsKey> { SettingsPageRoute(SettingsPage.StorageImages, openOutputs, back) }
    entry<BackupSettingsKey> { BackupRoute(onBack = back) }
    entry<ProvidersSettingsKey> {
        ProvidersRoute(
            onAdd = { navigator.navigateTo(AddAccountKey(it)) },
            onSignInAgain = {
                navigator.navigateTo(
                    OnboardingLoginKey(
                        it.baseUrl,
                        it.serverName,
                        returnSteps = 1,
                        provider = it.provider,
                        userName = it.userName,
                    ),
                )
            },
            onBack = back,
        )
    }
    entry<AboutSettingsKey> {
        AboutRoute(
            about,
            changelog,
            onOpenLicenses = { navigator.navigateTo(LicensesKey) },
            onOpenPrivacy = { navigator.navigateTo(PrivacyKey) },
            onOpenShowcase = onOpenShowcase,
            onExportLogs = onExportLogs,
            onBack = back,
        )
    }
    entry<OutputSettingsKey> { OutputListRoute(onOpen = { navigator.navigateTo(OutputKey(it)) }, onBack = back) }
    entry<OutputKey> { OutputRoute(it.id, onBack = back) }
    entry<LicensesKey> { LicensesRoute(licensesReport, licenseNotices, onBack = back) }
    entry<PrivacyKey> { PrivacyScreen(onBack = back) }
}

/** The key that opens a Settings page (a search hit, #536). */
internal val SettingsPage.key: NavKey
    get() =
        when (this) {
            SettingsPage.Interface -> InterfaceSettingsKey
            SettingsPage.AppMode -> AppModeSettingsKey
            SettingsPage.Theme -> ThemeSettingsKey
            SettingsPage.Navigation -> NavigationSettingsKey
            SettingsPage.MediaLists -> MediaListsSettingsKey
            SettingsPage.NowPlaying -> NowPlayingSettingsKey
            SettingsPage.Home -> HomePageSettingsKey
            SettingsPage.Library -> LibraryPageSettingsKey
            SettingsPage.Album -> AlbumPageSettingsKey
            SettingsPage.Artist -> ArtistPageSettingsKey
            SettingsPage.Genre -> GenrePageSettingsKey
            SettingsPage.Playlist -> PlaylistPageSettingsKey
            SettingsPage.Search -> SearchPageSettingsKey
            SettingsPage.Advanced -> AdvancedSettingsKey
            SettingsPage.Playback -> PlaybackSettingsKey
            SettingsPage.PlaybackBehavior -> PlaybackBehaviorSettingsKey
            SettingsPage.Decoding -> DecodingSettingsKey
            SettingsPage.Video -> VideoSettingsKey
            SettingsPage.AudioFocus -> AudioFocusSettingsKey
            SettingsPage.Headset -> HeadsetSettingsKey
            SettingsPage.NotificationButtons -> NotificationButtonsSettingsKey
            SettingsPage.Transitions -> TransitionsSettingsKey
            SettingsPage.AutoActions -> AutoActionsSettingsKey
            SettingsPage.Storage -> StorageSettingsKey
            SettingsPage.StorageGeneral -> StorageGeneralSettingsKey
            SettingsPage.StorageMedia -> StorageMediaSettingsKey
            SettingsPage.StoragePlayback -> StoragePlaybackSettingsKey
            SettingsPage.StorageImages -> StorageImagesSettingsKey
        }

/** The page a hub entry opens. */
internal val SettingsHubEntry.key: NavKey
    get() =
        when (this) {
            SettingsHubEntry.Interface -> InterfaceSettingsKey
            SettingsHubEntry.Playback -> PlaybackSettingsKey
            SettingsHubEntry.Storage -> StorageSettingsKey
            SettingsHubEntry.Advanced -> AdvancedSettingsKey
            SettingsHubEntry.Backup -> BackupSettingsKey
            SettingsHubEntry.About -> AboutSettingsKey
        }
