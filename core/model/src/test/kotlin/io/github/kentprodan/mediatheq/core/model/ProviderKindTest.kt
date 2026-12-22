package io.github.kentprodan.mediatheq.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ProviderKindTest {
    @Test
    fun `a sub- server id is a Subsonic server, anything else Jellyfin (ADR 0044)`() {
        assertThat(ProviderKind.of(ServerId("sub-1b2c"))).isEqualTo(ProviderKind.Subsonic)
        assertThat(ProviderKind.of(ServerId("sub-"))).isEqualTo(ProviderKind.Subsonic)
        assertThat(ProviderKind.of(ServerId("0f1e2d3c4b5a69788796a5b4c3d2e1f0"))).isEqualTo(ProviderKind.Jellyfin)
        assertThat(ProviderKind.of(ServerId("subway"))).isEqualTo(ProviderKind.Jellyfin)
    }
}
