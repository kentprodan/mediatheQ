package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.server.ServerCapabilities

/** Something an account's server cannot do, said in Settings -> Servers (#256). Video is left out: it is plain to see. */
enum class ServerGap {
    LiveUpdates,
    SyncedLyrics,
    HalfStars,
    AtmosInfo,
    ConversionSeek,
}

/** What these capabilities lack, in a fixed order; empty for a server that can do everything. */
internal fun ServerCapabilities.gaps(): List<ServerGap> =
    listOfNotNull(
        ServerGap.LiveUpdates.takeUnless { liveEvents },
        ServerGap.SyncedLyrics.takeUnless { syncedLyrics },
        ServerGap.HalfStars.takeIf { ratingSteps < 10 },
        ServerGap.AtmosInfo.takeUnless { spatialAudioInfo },
        ServerGap.ConversionSeek.takeUnless { seekableConversions },
    )
