package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.model.Album
import io.github.kentprodan.mediatheq.core.model.Artist
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.AudioFormat
import io.github.kentprodan.mediatheq.core.model.Genre
import io.github.kentprodan.mediatheq.core.model.Playlist
import io.github.kentprodan.mediatheq.core.model.RecordLabel
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.model.UserData
import io.github.kentprodan.mediatheq.provider.subsonic.dto.AlbumDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.ArtistDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.ItemDateDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.NamedDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.NamedIdDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PlaylistDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.SongDto
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** An album artist: by its OpenSubsonic `roles`, else (a server without roles) an artist with albums. */
internal fun ArtistDto.isAlbumArtist(): Boolean = roles?.contains("albumartist") ?: ((albumCount ?: 0) > 0)

internal fun ArtistDto.toArtist(serverId: ServerId): Artist? {
    val id = id?.takeIf { it.isNotEmpty() } ?: return null
    val name = name ?: return null
    return Artist(
        id = SubsonicId.Artist.of(serverId, id),
        name = name,
        sortName = sortName?.takeIf { it.isNotBlank() } ?: name,
        artwork = coverArt.artwork(),
        userData = userData(starred, userRating, playCount = 0, played = null),
    )
}

internal fun AlbumDto.toAlbum(serverId: ServerId): Album? {
    val id = id?.takeIf { it.isNotEmpty() } ?: return null
    val name = name ?: return null
    val date = originalReleaseDate ?: releaseDate
    return Album(
        id = SubsonicId.Album.of(serverId, id),
        title = name,
        albumArtists = artists(serverId, artists, artistId, artist),
        year = year?.takeIf { it > 0 } ?: date?.year?.takeIf { it > 0 },
        trackCount = songCount ?: 0,
        duration = seconds(duration),
        sortName = sortName?.takeIf { it.isNotBlank() } ?: name,
        dateAdded = instant(created),
        normalizationGainDb = replayGain?.albumGain,
        artwork = coverArt.artwork(),
        userData = userData(starred, userRating, playCount, played),
        genres = genres(serverId, genres, genre),
        labels =
            recordLabels
                .mapNotNull { it.name?.takeIf(String::isNotBlank) }
                .distinct()
                .map { RecordLabel(SubsonicId.Label.of(serverId, it), it) },
        releaseDate = date?.instant(),
    )
}

internal fun SongDto.toTrack(serverId: ServerId): Track? {
    val id = id?.takeIf { it.isNotEmpty() } ?: return null
    val title = title ?: return null
    return Track(
        id = SubsonicId.Song.of(serverId, id),
        title = title,
        artists = artists(serverId, artists, artistId, artist),
        duration = seconds(duration),
        albumId = albumId?.takeIf { it.isNotEmpty() }?.let { SubsonicId.Album.of(serverId, it) },
        albumTitle = album,
        trackNumber = track?.takeIf { it > 0 },
        discNumber = discNumber?.takeIf { it > 0 },
        audioFormat = audioFormat(),
        sortName = sortName?.takeIf { it.isNotBlank() } ?: title,
        dateAdded = instant(created),
        normalizationGainDb = replayGain?.trackGain,
        albumNormalizationGainDb = replayGain?.albumGain,
        artwork = coverArt.artwork(),
        userData = userData(starred, userRating, playCount, played),
        genres = genres(serverId, genres, genre),
        sizeBytes = size?.takeIf { it > 0 },
    )
}

internal fun PlaylistDto.toPlaylist(serverId: ServerId): Playlist? {
    val id = id?.takeIf { it.isNotEmpty() } ?: return null
    val name = name ?: return null
    return Playlist(
        id = SubsonicId.Playlist.of(serverId, id),
        name = name,
        trackCount = songCount ?: 0,
        duration = seconds(duration),
        dateAdded = instant(created),
        artwork = coverArt.artwork(),
        readOnly = readonly == true,
    )
}

/** A Subsonic rating (1-5 stars) on the app's 0-10 scale; 0 and anything else is unrated. */
internal fun subsonicRating(stars: Int?): Double? = stars?.takeIf { it in 1..5 }?.times(2.0)

// Subsonic has no codec field: the file's suffix stands in (no spatial format, the libraries project adds it).
private fun SongDto.audioFormat(): AudioFormat? {
    val codec = suffix?.takeIf { it.isNotBlank() }?.lowercase() ?: return null
    return AudioFormat(
        codec = codec,
        sampleRateHz = samplingRate?.takeIf { it > 0 },
        bitDepth = bitDepth?.takeIf { it > 0 },
        channels = channelCount?.takeIf { it > 0 },
        bitrateKbps = bitRate?.takeIf { it > 0 },
    )
}

/** OpenSubsonic `artists`, else the single `artistId` / `artist` of plain Subsonic. */
private fun artists(
    serverId: ServerId,
    list: List<NamedIdDto>,
    singleId: String?,
    singleName: String?,
): List<Artist> {
    val pairs = list.ifEmpty { listOf(NamedIdDto(singleId, singleName)) }
    return pairs
        .mapNotNull { dto ->
            val id = dto.id?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            Artist(SubsonicId.Artist.of(serverId, id), dto.name.orEmpty())
        }.distinctBy { it.id }
}

/** OpenSubsonic `genres`, else the single `genre`; a genre's id is its name (Subsonic genres have no id). */
private fun genres(
    serverId: ServerId,
    list: List<NamedDto>,
    single: String?,
): List<Genre> =
    (list.mapNotNull { it.name }.ifEmpty { listOfNotNull(single) })
        .filter { it.isNotBlank() }
        .distinct()
        .map { Genre(SubsonicId.Genre.of(serverId, it), it) }

private fun userData(
    starred: String?,
    userRating: Int?,
    playCount: Int?,
    played: String?,
) = UserData(
    isFavorite = starred != null,
    rating = subsonicRating(userRating),
    playCount = playCount ?: 0,
    lastPlayedAt = instant(played),
    played = played != null || (playCount ?: 0) > 0,
)

/** A cover id is all `getCoverArt` needs; Subsonic has no image version, so the tag stays empty. */
private fun String?.artwork(): Artwork? = this?.takeIf { it.isNotEmpty() }?.let { Artwork(it, "") }

private fun seconds(value: Long?): Duration = (value ?: 0).coerceAtLeast(0).seconds

private fun instant(value: String?): Instant? = value?.let { runCatching { Instant.parse(it) }.getOrNull() }

private fun ItemDateDto.instant(): Instant? {
    val year = year?.takeIf { it > 0 } ?: return null
    val month = month?.takeIf { it in 1..12 } ?: return null
    val day = day?.takeIf { it in 1..31 } ?: return null
    return runCatching {
        Instant.parse(String.format(Locale.ROOT, "%04d-%02d-%02dT00:00:00Z", year, month, day))
    }.getOrNull()
}
