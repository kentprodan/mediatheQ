package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.AudioFormat
import io.github.kentprodan.mediatheq.core.model.Genre
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.RecordLabel
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.provider.subsonic.dto.AlbumDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.ArtistDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.ItemDateDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.NamedDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.NamedIdDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PlaylistDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.ReplayGainDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.SongDto
import org.junit.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class SubsonicLibraryMappersTest {
    private val server = ServerId("sub-1")

    private fun id(raw: String) = MediaId(server, raw)

    @Test
    fun `ids carry their kind and come back without it`() {
        val album = SubsonicId.Album.of(server, "abc")

        assertThat(album).isEqualTo(id("al/abc"))
        assertThat(SubsonicId.raw(album, SubsonicId.Album)).isEqualTo("abc")
        assertThat(SubsonicId.raw(album, SubsonicId.Song)).isNull()
    }

    @Test
    fun `an artist maps with its cover, favorite and rating`() {
        val artist =
            ArtistDto(
                "a1",
                "Test Artist",
                "artist, test",
                "ar-a1_0",
                1,
                "2026-01-02T03:04:05Z",
                3,
                listOf("albumartist"),
            ).toArtist(server)!!

        assertThat(artist.id).isEqualTo(id("ar/a1"))
        assertThat(artist.sortName).isEqualTo("artist, test")
        assertThat(artist.artwork).isEqualTo(Artwork("ar-a1_0", ""))
        assertThat(artist.userData.isFavorite).isTrue()
        assertThat(artist.userData.rating).isEqualTo(6.0)
    }

    @Test
    fun `album artists by role, or by album count on a server without roles`() {
        assertThat(ArtistDto("a", "A", roles = listOf("artist", "albumartist")).isAlbumArtist()).isTrue()
        assertThat(ArtistDto("a", "A", albumCount = 2, roles = listOf("artist")).isAlbumArtist()).isFalse()
        assertThat(ArtistDto("a", "A", albumCount = 2).isAlbumArtist()).isTrue()
        assertThat(ArtistDto("a", "A", albumCount = 0).isAlbumArtist()).isFalse()
    }

    @Test
    fun `an album maps its artists, genres, labels, dates and gain`() {
        val album =
            AlbumDto(
                id = "al1",
                name = "First Album",
                artist = "Test Artist",
                artistId = "a1",
                artists = listOf(NamedIdDto("a1", "Test Artist")),
                coverArt = "al-al1_0",
                songCount = 6,
                duration = 125,
                playCount = 2,
                created = "2026-01-02T03:04:05.123Z",
                year = 2020,
                genres = listOf(NamedDto("Ambient")),
                recordLabels = listOf(NamedDto("Test Label")),
                userRating = 5,
                originalReleaseDate = ItemDateDto(2020, 5, 17),
                replayGain = ReplayGainDto(albumGain = -6.5),
            ).toAlbum(server)!!

        assertThat(album.id).isEqualTo(id("al/al1"))
        assertThat(album.albumArtists.map { it.id }).containsExactly(id("ar/a1"))
        assertThat(album.trackCount).isEqualTo(6)
        assertThat(album.duration).isEqualTo(125.seconds)
        assertThat(album.year).isEqualTo(2020)
        assertThat(album.dateAdded).isEqualTo(Instant.parse("2026-01-02T03:04:05.123Z"))
        assertThat(album.releaseDate).isEqualTo(Instant.parse("2020-05-17T00:00:00Z"))
        assertThat(album.genres).containsExactly(Genre(id("ge/Ambient"), "Ambient"))
        assertThat(album.labels).containsExactly(RecordLabel(id("lb/Test Label"), "Test Label"))
        assertThat(album.normalizationGainDb).isEqualTo(-6.5)
        assertThat(album.userData.rating).isEqualTo(10.0)
        assertThat(album.userData.playCount).isEqualTo(2)
    }

    @Test
    fun `a plain subsonic album falls back to its single artist and genre, and has no cover without coverArt`() {
        val album =
            AlbumDto(
                id = "al1",
                name = "Old",
                artist = "Someone",
                artistId = "a9",
                genre = "Rock",
            ).toAlbum(server)!!

        assertThat(album.albumArtists.map { it.id to it.name }).containsExactly(id("ar/a9") to "Someone")
        assertThat(album.genres.map { it.name }).containsExactly("Rock")
        assertThat(album.artwork).isNull()
        assertThat(album.userData.rating).isNull()
        assertThat(album.year).isNull()
    }

    @Test
    fun `a song maps its format, numbers, size, gains and album`() {
        val track =
            SongDto(
                id = "s1",
                title = "Hi-Res",
                album = "First Album",
                albumId = "al1",
                artists = listOf(NamedIdDto("a1", "Test Artist"), NamedIdDto("a2", "Guest")),
                track = 2,
                discNumber = 1,
                genres = listOf(NamedDto("Ambient")),
                coverArt = "mf-s1_0",
                size = 1234,
                suffix = "FLAC",
                duration = 30,
                bitRate = 2500,
                bitDepth = 24,
                samplingRate = 96000,
                channelCount = 2,
                starred = "2026-01-02T03:04:05Z",
                replayGain = ReplayGainDto(trackGain = -3.0, albumGain = -6.5),
            ).toTrack(server)!!

        assertThat(track.id).isEqualTo(id("s/s1"))
        assertThat(track.albumId).isEqualTo(id("al/al1"))
        assertThat(track.artists.map { it.id }).containsExactly(id("ar/a1"), id("ar/a2")).inOrder()
        assertThat(track.audioFormat).isEqualTo(AudioFormat("flac", 96000, 24, 2, 2500))
        assertThat(track.trackNumber).isEqualTo(2)
        assertThat(track.sizeBytes).isEqualTo(1234)
        assertThat(track.normalizationGainDb).isEqualTo(-3.0)
        assertThat(track.albumNormalizationGainDb).isEqualTo(-6.5)
        assertThat(track.userData.isFavorite).isTrue()
    }

    @Test
    fun `a lossy song reports no bit depth, and a song without suffix no format`() {
        val lossy = SongDto(id = "s", title = "t", suffix = "mp3", bitDepth = 0, channelCount = 2)
        assertThat(lossy.toTrack(server)!!.audioFormat)
            .isEqualTo(AudioFormat("mp3", channels = 2))
        assertThat(SongDto(id = "s", title = "t").toTrack(server)!!.audioFormat).isNull()
    }

    @Test
    fun `ratings 1 to 5 become 2 to 10, others unrated`() {
        assertThat((1..5).map { subsonicRating(it) }).containsExactly(2.0, 4.0, 6.0, 8.0, 10.0).inOrder()
        assertThat(subsonicRating(0)).isNull()
        assertThat(subsonicRating(null)).isNull()
    }

    @Test
    fun `items without an id or name are skipped`() {
        assertThat(ArtistDto(name = "x").toArtist(server)).isNull()
        assertThat(AlbumDto(id = "x").toAlbum(server)).isNull()
        assertThat(SongDto(title = "x").toTrack(server)).isNull()
        assertThat(PlaylistDto(name = "x").toPlaylist(server)).isNull()
    }

    @Test
    fun `a playlist maps its counts and cover`() {
        val playlist = PlaylistDto("p1", "Mix", 3, 90, "2026-01-02T03:04:05Z", "pl-p1_0").toPlaylist(server)!!

        assertThat(playlist.id).isEqualTo(id("pl/p1"))
        assertThat(playlist.trackCount).isEqualTo(3)
        assertThat(playlist.duration).isEqualTo(90.seconds)
        assertThat(playlist.artwork).isEqualTo(Artwork("pl-p1_0", ""))
        assertThat(playlist.readOnly).isFalse()
    }

    @Test
    fun `another user's or a smart playlist is read-only`() {
        assertThat(PlaylistDto("p2", "Smart", readonly = true).toPlaylist(server)!!.readOnly).isTrue()
    }
}
