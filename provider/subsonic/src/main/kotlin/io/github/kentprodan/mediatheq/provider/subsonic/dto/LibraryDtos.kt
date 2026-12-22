package io.github.kentprodan.mediatheq.provider.subsonic.dto

import kotlinx.serialization.Serializable

/** `getArtists`: every artist, grouped by index letter. */
@Serializable
internal data class ArtistsResponseDto(
    val artists: ArtistsIndexDto = ArtistsIndexDto(),
)

@Serializable
internal data class ArtistsIndexDto(
    val index: List<ArtistIndexDto> = emptyList(),
)

@Serializable
internal data class ArtistIndexDto(
    val artist: List<ArtistDto> = emptyList(),
)

/** `ArtistID3`; [roles] is OpenSubsonic (Navidrome lists `albumartist`, `artist`, `composer`...). */
@Serializable
internal data class ArtistDto(
    val id: String? = null,
    val name: String? = null,
    val sortName: String? = null,
    val coverArt: String? = null,
    val albumCount: Int? = null,
    val starred: String? = null,
    val userRating: Int? = null,
    val roles: List<String>? = null,
)

/** `getAlbumList2`. */
@Serializable
internal data class AlbumListResponseDto(
    val albumList2: AlbumListDto = AlbumListDto(),
)

@Serializable
internal data class AlbumListDto(
    val album: List<AlbumDto> = emptyList(),
)

/** `AlbumID3` with its OpenSubsonic fields. */
@Serializable
internal data class AlbumDto(
    val id: String? = null,
    val name: String? = null,
    val sortName: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val artists: List<NamedIdDto> = emptyList(),
    val coverArt: String? = null,
    val songCount: Int? = null,
    val duration: Long? = null,
    val playCount: Int? = null,
    val created: String? = null,
    val starred: String? = null,
    val year: Int? = null,
    val genre: String? = null,
    val genres: List<NamedDto> = emptyList(),
    val recordLabels: List<NamedDto> = emptyList(),
    val played: String? = null,
    val userRating: Int? = null,
    val releaseDate: ItemDateDto? = null,
    val originalReleaseDate: ItemDateDto? = null,
    val replayGain: ReplayGainDto? = null,
)

@Serializable
internal data class NamedIdDto(
    val id: String? = null,
    val name: String? = null,
)

@Serializable
internal data class NamedDto(
    val name: String? = null,
)

@Serializable
internal data class ItemDateDto(
    val year: Int? = null,
    val month: Int? = null,
    val day: Int? = null,
)

@Serializable
internal data class ReplayGainDto(
    val trackGain: Double? = null,
    val albumGain: Double? = null,
)

/** `search3`: only the songs are asked for. */
@Serializable
internal data class SearchResponseDto(
    val searchResult3: SearchResultDto = SearchResultDto(),
)

@Serializable
internal data class SearchResultDto(
    val song: List<SongDto> = emptyList(),
)

/** `Child` (a song) with its OpenSubsonic fields. */
@Serializable
internal data class SongDto(
    val id: String? = null,
    val title: String? = null,
    val sortName: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val artist: String? = null,
    val artistId: String? = null,
    val artists: List<NamedIdDto> = emptyList(),
    val track: Int? = null,
    val discNumber: Int? = null,
    val genre: String? = null,
    val genres: List<NamedDto> = emptyList(),
    val coverArt: String? = null,
    val size: Long? = null,
    val suffix: String? = null,
    val duration: Long? = null,
    val bitRate: Int? = null,
    val bitDepth: Int? = null,
    val samplingRate: Int? = null,
    val channelCount: Int? = null,
    val created: String? = null,
    val starred: String? = null,
    val userRating: Int? = null,
    val playCount: Int? = null,
    val played: String? = null,
    val replayGain: ReplayGainDto? = null,
)

/** `getPlaylists`. */
@Serializable
internal data class PlaylistsResponseDto(
    val playlists: PlaylistListDto = PlaylistListDto(),
)

@Serializable
internal data class PlaylistListDto(
    val playlist: List<PlaylistDto> = emptyList(),
)

/** `getPlaylist`: the playlist with its [entry] songs. */
@Serializable
internal data class PlaylistResponseDto(
    val playlist: PlaylistDto? = null,
)

@Serializable
internal data class PlaylistDto(
    val id: String? = null,
    val name: String? = null,
    val songCount: Int? = null,
    val duration: Long? = null,
    val created: String? = null,
    val coverArt: String? = null,
    val readonly: Boolean? = null,
    val entry: List<SongDto> = emptyList(),
)

/** `getSong`. */
@Serializable
internal data class SongResponseDto(
    val song: SongDto? = null,
)
