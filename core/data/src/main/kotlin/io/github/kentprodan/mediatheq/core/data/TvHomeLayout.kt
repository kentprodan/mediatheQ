package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.model.HomeSection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * How a TV Home is laid out (#622), for the Music page's Home: its rows (hidden ones and the order), the carousel, and
 * each row's design. Home itself keeps the same values in [NavigationPreferences]' own fields.
 */
data class TvHomeLayout(
    /** `null` = the rows Home hides. */
    val hidden: Set<HomeSection>? = null,
    /** Row ids (`tvRowId`) in order; empty = the sections' own order. */
    val rowOrder: List<String> = emptyList(),
    val carousel: TvCarousel = TvCarousel.Card,
    /** `null` = the default (new albums). */
    val carouselSources: List<HomeSection>? = null,
    val immersiveRows: Set<HomeSection> = emptySet(),
    val cardStyles: Map<HomeSection, TvCardStyle> = emptyMap(),
    val cardsPerScreen: Map<HomeSection, Int> = emptyMap(),
)

/** Stored as one JSON string: the layout grows without a key per value. */
internal fun TvHomeLayout.toJson(): String? =
    takeUnless { it == TvHomeLayout() }?.let { layout ->
        buildJsonObject {
            layout.hidden?.let { put(HIDDEN, JsonArray(it.map { s -> JsonPrimitive(s.name) })) }
            put(ORDER, JsonArray(layout.rowOrder.map(::JsonPrimitive)))
            put(CAROUSEL, layout.carousel.name)
            layout.carouselSources?.let { put(SOURCES, JsonArray(it.map { s -> JsonPrimitive(s.name) })) }
            put(IMMERSIVE, JsonArray(layout.immersiveRows.map { JsonPrimitive(it.name) }))
            put(STYLES, JsonObject(layout.cardStyles.entries.associate { (k, v) -> k.name to JsonPrimitive(v.name) }))
            put(
                PER_SCREEN,
                JsonObject(
                    layout.cardsPerScreen.entries.associate { (k, v) ->
                        k.name to JsonPrimitive(v)
                    },
                ),
            )
        }.toString()
    }

/** The stored layout; unknown names (a section removed later) are dropped, anything unreadable is the default. */
internal fun tvHomeLayout(json: String?): TvHomeLayout {
    val root = json?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() } ?: return TvHomeLayout()

    fun strings(key: String) =
        root[key]
            ?.let {
                runCatching { it.jsonArray }.getOrNull()
            }?.mapNotNull { it.jsonPrimitive.contentOrNull }

    fun sections(key: String) = strings(key)?.mapNotNull { enumOrNull<HomeSection>(it) }

    fun pairs(key: String) = root[key]?.let { runCatching { it.jsonObject }.getOrNull() }.orEmpty()
    return TvHomeLayout(
        hidden = sections(HIDDEN)?.toSet(),
        rowOrder = strings(ORDER).orEmpty(),
        carousel = enumOrNull<TvCarousel>(root[CAROUSEL]?.jsonPrimitive?.contentOrNull) ?: TvCarousel.Card,
        carouselSources = sections(SOURCES)?.distinct()?.ifEmpty { null },
        immersiveRows = sections(IMMERSIVE).orEmpty().toSet(),
        cardStyles =
            pairs(STYLES)
                .mapNotNull { (k, v) ->
                    val section = enumOrNull<HomeSection>(k) ?: return@mapNotNull null
                    section to (enumOrNull<TvCardStyle>(v.jsonPrimitive.contentOrNull) ?: return@mapNotNull null)
                }.toMap(),
        cardsPerScreen =
            pairs(PER_SCREEN)
                .mapNotNull { (k, v) ->
                    val section = enumOrNull<HomeSection>(k) ?: return@mapNotNull null
                    section to (v.jsonPrimitive.intOrNull?.takeIf { it in CARDS_PER_SCREEN } ?: return@mapNotNull null)
                }.toMap(),
    )
}

private const val HIDDEN = "hidden"
private const val ORDER = "order"
private const val CAROUSEL = "carousel"
private const val SOURCES = "sources"
private const val IMMERSIVE = "immersive"
private const val STYLES = "styles"
private const val PER_SCREEN = "perScreen"
