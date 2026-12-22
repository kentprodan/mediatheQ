package io.github.kentprodan.mediatheq.core.designsystem.tv.component

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardBorder
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.CardScale
import androidx.tv.material3.ClassicCard
import androidx.tv.material3.CompactCard
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.StandardCardContainer
import androidx.tv.material3.Text
import androidx.tv.material3.WideCardContainer
import androidx.tv.material3.WideClassicCard

/**
 * The guideline's card variants (#518): Standard (text under the image, outside the card), Classic (text inside the
 * card under the image), Compact (text over the image with a scrim), Wide standard and Wide classic (the image beside
 * the text).
 */
enum class MqTvCardStyle {
    Standard,
    Classic,
    Compact,
    WideStandard,
    WideClassic,
    ;

    val wide: Boolean get() = this == WideStandard || this == WideClassic

    /** The guideline width: six cards per screen, or three for the wide variants (20 dp apart). */
    val width: Dp get() = if (wide) WIDE_CARD_WIDTH else CARD_WIDTH
}

/**
 * The guideline's card width when [count] cards fit across the screen, 20 dp apart with the next one peeking (#604):
 * 1 = 844 dp, 2 = 412, 3 = 268, 4 = 196, 6 = 124 (the guideline's own; any other count gets it too).
 */
fun cardWidth(count: Int): Dp = CARD_WIDTHS[count] ?: CARD_WIDTH

/**
 * A card in [style] with [image] at [imageAspectRatio], its [title] and an optional [subtitle]; no description, also
 * on the wide variants (owner, #715). Focus (#517, the guideline's card focus): a slight scale and a thin white outline, no
 * brand color. The content block follows the guideline's spacing (#603): 8 dp under a Standard image, 12 dp padding
 * inside Classic and Compact, 16 x 12 dp beside a wide image.
 */
@Composable
fun MqTvCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    /** Long-press of select: the item's menu. */
    onLongClick: (() -> Unit)? = null,
    imageAspectRatio: Float = 1f,
    style: MqTvCardStyle = MqTvCardStyle.Classic,
    /** The whole card's width; a wide card gives half of it to its image. */
    width: Dp = style.width,
    image: @Composable () -> Unit,
) {
    // The focus scale is this card's own (focusLook), drawn without recomposing; tv-material's would recompose per frame.
    val scale = CardScale.None
    // Classic, Compact and Wide classic: the card's own focus drives its pulsing outline.
    val source = remember { MutableInteractionSource() }
    val border = CardDefaults.border(focusedBorder = Border.None)
    val colors = translucentColors()
    // Standard and Wide standard keep their text outside the focusable card: the card itself carries it for
    // TalkBack, and the visible text is left out of the semantics.
    val outside = style == MqTvCardStyle.Standard || style == MqTvCardStyle.WideStandard
    val textSemantics = if (outside) Modifier.clearAndSetSemantics {} else Modifier
    val label = listOfNotNull(title, subtitle).joinToString(", ")
    val padding =
        when (style) {
            MqTvCardStyle.Standard -> {
                PaddingValues(top = STANDARD_GAP)
            }

            MqTvCardStyle.Classic, MqTvCardStyle.Compact -> {
                PaddingValues(INNER_PADDING)
            }

            MqTvCardStyle.WideStandard, MqTvCardStyle.WideClassic -> {
                PaddingValues(horizontal = WIDE_PADDING_H, vertical = INNER_PADDING)
            }
        }
    // The whole content block in the title slot: tv-material's slots have no spacing or padding of their own.
    val titleText: @Composable () -> Unit = {
        ContentBlock(
            title,
            subtitle,
            centered = style == MqTvCardStyle.Standard,
            modifier = textSemantics.padding(padding),
        )
    }
    val subtitleText: @Composable () -> Unit = {}
    // A wide card puts its image beside the text, at a fixed width.
    val pictureSize = if (style.wide) Modifier.width(width / 2) else Modifier.fillMaxWidth()
    val picture: @Composable () -> Unit = { Box(pictureSize.aspectRatio(imageAspectRatio)) { image() } }
    val sized = modifier.width(width)
    when (style) {
        MqTvCardStyle.Standard -> {
            StandardCardContainer(
                imageCard = { source -> ImageCard(label, onClick, onLongClick, scale, source, picture) },
                title = titleText,
                modifier = sized,
                subtitle = subtitleText,
            )
        }

        MqTvCardStyle.Classic -> {
            ClassicCard(
                onClick = onClick,
                interactionSource = source,
                colors = colors,
                image = { picture() },
                title = titleText,
                modifier = sized.mqTvPointer().focusLook(source),
                onLongClick = onLongClick,
                subtitle = subtitleText,
                scale = scale,
                border = border,
            )
        }

        MqTvCardStyle.Compact -> {
            CompactCard(
                onClick = onClick,
                interactionSource = source,
                colors = colors,
                image = { picture() },
                title = titleText,
                modifier = sized.mqTvPointer().focusLook(source),
                onLongClick = onLongClick,
                subtitle = subtitleText,
                scale = scale,
                border = border,
            )
        }

        MqTvCardStyle.WideStandard -> {
            WideCardContainer(
                imageCard = { source -> ImageCard(label, onClick, onLongClick, scale, source, picture) },
                title = titleText,
                modifier = sized,
                subtitle = subtitleText,
            )
        }

        MqTvCardStyle.WideClassic -> {
            WideClassicCard(
                onClick = onClick,
                interactionSource = source,
                colors = colors,
                image = { picture() },
                title = titleText,
                modifier = sized.mqTvPointer().focusLook(source),
                onLongClick = onLongClick,
                subtitle = subtitleText,
                scale = scale,
                border = border,
            )
        }
    }
}

@Composable
private fun ImageCard(
    label: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    scale: CardScale,
    source: MutableInteractionSource,
    picture: @Composable () -> Unit,
) = Card(
    onClick = onClick,
    modifier = Modifier.mqTvPointer().focusLook(source).semantics { contentDescription = label },
    onLongClick = onLongClick,
    scale = scale,
    border = CardDefaults.border(focusedBorder = Border.None),
    interactionSource = source,
) { picture() }

/** The guideline's content block: title, then subtitle. */
@Composable
private fun ContentBlock(
    title: String,
    subtitle: String?,
    centered: Boolean,
    modifier: Modifier,
) {
    val align = if (centered) TextAlign.Center else TextAlign.Start
    Column(
        modifier,
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            textAlign = align,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        subtitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The focus look (#517, owner 2026-12-14): the card grows 1.05x and its thin white outline breathes, bright, then dimmer,
 * and back, as on Google TV. Both are read only while drawing: tv-material's scale and a Border fixed at composition
 * recomposed the card on every frame of the animation (a pulsing Border: forever).
 */
@Composable
private fun Modifier.focusLook(source: InteractionSource): Modifier {
    val focused by source.collectIsFocusedAsState()
    val pressed by source.collectIsPressedAsState()
    // tv-material's timings (SurfaceScaleTokens): grow on focus, shrink slower on leaving, quick on a press.
    val grow =
        animateFloatAsState(
            if (focused && !pressed) FOCUSED_SCALE else 1f,
            tween(
                when {
                    pressed -> PRESS_MILLIS
                    focused -> FOCUS_MILLIS
                    else -> UNFOCUS_MILLIS
                },
                easing = SCALE_EASING,
            ),
            label = "focusScale",
        )
    // Scaled while drawing, not by a layer: a layer would also grow the bounds the focus brings into view, and Home's
    // rows would scroll a few pixels differently.
    val scaled =
        drawWithContent {
            val s = grow.value
            scale(s, s) { this@drawWithContent.drawContent() }
        }
    if (!focused) return scaled
    val pulse =
        rememberInfiniteTransition(label = "focusPulse").animateFloat(
            1f,
            PULSE_LOW,
            infiniteRepeatable(tween(PULSE_MILLIS), RepeatMode.Reverse),
            label = "focusPulse",
        )
    val shape = MaterialTheme.shapes.medium
    // Inside the scaled drawing, so it grows with the card; outline and stroke built once per size.
    return scaled.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val stroke = Stroke(FOCUS_BORDER.toPx())
        onDrawWithContent {
            drawContent()
            drawOutline(outline, Color.White, alpha = pulse.value, style = stroke)
        }
    }
}

/** Translucent cards (owner 2026-12-14): the page's color shows through, as on Google TV. */
@Composable
private fun translucentColors() =
    CardDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
    )

// Guideline widths (#507): 124 dp for six cards per screen, 268 dp for three.
private val CARD_WIDTH = 124.dp
private val WIDE_CARD_WIDTH = 268.dp
private val CARD_WIDTHS = mapOf(1 to 844.dp, 2 to 412.dp, 3 to 268.dp, 4 to 196.dp)
private const val FOCUSED_SCALE = 1.05f

// The guideline's content block spacing (#603).
private val STANDARD_GAP = 8.dp
private val INNER_PADDING = 12.dp
private val WIDE_PADDING_H = 16.dp
private val FOCUS_BORDER = 2.dp
private const val PULSE_LOW = 0.35f
private const val PULSE_MILLIS = 1000

// tv-material's focus scale timings (SurfaceScaleTokens).
private const val FOCUS_MILLIS = 300
private const val UNFOCUS_MILLIS = 500
private const val PRESS_MILLIS = 120
private val SCALE_EASING = CubicBezierEasing(0f, 0f, 0.2f, 1f)
