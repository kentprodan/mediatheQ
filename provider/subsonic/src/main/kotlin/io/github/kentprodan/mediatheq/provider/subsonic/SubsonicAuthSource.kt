package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.IoDispatcher
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.common.errorOrNull
import io.github.kentprodan.mediatheq.core.model.QuickConnectCode
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.ServerInfo
import io.github.kentprodan.mediatheq.core.server.AuthSession
import io.github.kentprodan.mediatheq.core.server.AuthSource
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import io.github.kentprodan.mediatheq.provider.subsonic.dto.ExtensionsDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PingDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.UUID
import javax.inject.Inject

/** [AuthSource] for OpenSubsonic servers (subsonic skill). No Quick Connect; logging out is local only. */
class SubsonicAuthSource internal constructor(
    private val http: SubsonicHttp,
) : AuthSource {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(SubsonicHttp(okHttpClient, json, ioDispatcher))

    /**
     * `getOpenSubsonicExtensions`, public on OpenSubsonic servers; a server without it is asked `ping` anonymously,
     * whose envelope still says whether it is OpenSubsonic. Subsonic has no server id: [SUBSONIC_SERVER_INFO_ID] stands in until sign-in makes one (ADR 0044).
     */
    override suspend fun serverInfo(connection: ServerConnection): MqResult<ServerInfo> {
        val extensions = http.get(connection, "getOpenSubsonicExtensions", ExtensionsDto.serializer()) { it }
        if (extensions is MqResult.Success) {
            return MqResult.Success(
                info(extensions.value.type, extensions.value.serverVersion, extensions.value.openSubsonic),
            )
        }
        // A plain Subsonic server may not know the endpoint; its anonymous ping still says it is a Subsonic server.
        // Only a server that answered without the endpoint is asked again; a network or server error is that error.
        val error = extensions.errorOrNull()
        if (error == MqError.Network || error is MqError.Server) return MqResult.Failure(error)
        return http.get(connection, "ping", PingDto.serializer(), acceptFailed = true) {
            info(it.type, it.serverVersion, it.openSubsonic)
        }
    }

    /** `ping` with token auth; the session's secret is the password (ADR 0046). */
    override suspend fun login(
        connection: ServerConnection,
        userName: String,
        password: String,
        existingServerId: ServerId?,
    ): MqResult<AuthSession> =
        http.get(connection, "ping", PingDto.serializer(), tag = SubsonicLogin(userName, password, apiKey = false)) {
            // The protocol has no server id: the saved account's, or a new one (ADR 0044).
            AuthSession(
                existingServerId ?: ServerId("sub-${UUID.randomUUID()}"),
                userId = userName,
                userName = userName,
                accessToken = password,
            )
        }

    /** The extensions the server lists (public, no credentials). */
    suspend fun extensions(connection: ServerConnection): MqResult<SubsonicExtensions> =
        http.get(connection, "getOpenSubsonicExtensions", ExtensionsDto.serializer()) {
            it.openSubsonicExtensions.toExtensions()
        }

    override suspend fun isQuickConnectEnabled(connection: ServerConnection): MqResult<Boolean> = UNSUPPORTED

    override suspend fun startQuickConnect(connection: ServerConnection): MqResult<QuickConnectCode> = UNSUPPORTED

    override suspend fun isQuickConnectApproved(
        connection: ServerConnection,
        code: QuickConnectCode,
    ): MqResult<Boolean> = UNSUPPORTED

    override suspend fun loginWithQuickConnect(
        connection: ServerConnection,
        code: QuickConnectCode,
    ): MqResult<AuthSession> = UNSUPPORTED

    /** The Subsonic API is stateless: nothing to end on the server. */
    override suspend fun logout(connection: ServerConnection): MqResult<Unit> = MqResult.Success(Unit)

    private fun info(
        type: String?,
        serverVersion: String?,
        openSubsonic: Boolean?,
    ) = ServerInfo(
        id = SUBSONIC_SERVER_INFO_ID,
        name = type?.replaceFirstChar { it.uppercase() } ?: "Subsonic",
        // Navidrome adds the commit: "0.65.0 (b2debbb3)" (R4).
        version = serverVersion?.substringBefore(' ').orEmpty(),
        isSupported = openSubsonic == true,
    )

    private companion object {
        val UNSUPPORTED = MqResult.Failure(MqError.Client(0, "unsupported"))
    }
}

/** The id of a Subsonic [ServerInfo]: the protocol has none; the account's own `sub-<uuid>` comes at sign-in. */
val SUBSONIC_SERVER_INFO_ID = ServerId("subsonic")
