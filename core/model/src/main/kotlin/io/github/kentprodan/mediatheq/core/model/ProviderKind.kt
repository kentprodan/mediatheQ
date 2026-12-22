package io.github.kentprodan.mediatheq.core.model

/** Which kind of media server an account uses (ADR 0043). */
enum class ProviderKind {
    Jellyfin,

    /** OpenSubsonic servers, Navidrome first (ADR 0042). */
    Subsonic,
    ;

    companion object {
        /** The kind of [serverId]: Subsonic ids are generated as `sub-<uuid>`, Jellyfin's are 32 hex (ADR 0044). */
        fun of(serverId: ServerId): ProviderKind = if (serverId.value.startsWith("sub-")) Subsonic else Jellyfin
    }
}
