package com.music.nikamp.ui.icons

import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.dp
import com.composables.sfsymbols.SfSymbols
import com.composables.sfsymbols.monochrome.SFArrowDownCircle
import com.composables.sfsymbols.monochrome.SFArrowTrianglehead2Clockwise
import com.composables.sfsymbols.monochrome.SFArrowUpLeftAndArrowDownRight
import com.composables.sfsymbols.monochrome.SFCellularbars
import com.composables.sfsymbols.monochrome.SFCharacterBubble
import com.composables.sfsymbols.monochrome.SFCheckmark
import com.composables.sfsymbols.monochrome.SFChevronRight
import com.composables.sfsymbols.monochrome.SFDropHalffull
import com.composables.sfsymbols.monochrome.SFFigureWalkMotion
import com.composables.sfsymbols.monochrome.SFGlobe
import com.composables.sfsymbols.monochrome.SFHifispeaker
import com.composables.sfsymbols.monochrome.SFInternaldrive
import com.composables.sfsymbols.monochrome.SFPaintbrushPointed
import com.composables.sfsymbols.monochrome.SFPerson
import com.composables.sfsymbols.monochrome.SFPerson2
import com.composables.sfsymbols.monochrome.SFPlayCircle
import com.composables.sfsymbols.monochrome.SFPuzzlepieceExtension
import com.composables.sfsymbols.monochrome.SFSliderHorizontal3
import com.composables.sfsymbols.monochrome.SFSparkles
import com.composables.sfsymbols.monochrome.SFSpeakerSlash
import com.composables.sfsymbols.monochrome.SFSpeakerWave2
import com.composables.sfsymbols.monochrome.SFTextAlignleft
import com.composables.sfsymbols.monochrome.SFTrash
import com.composables.sfsymbols.monochrome.SFVideo
import com.composables.sfsymbols.monochrome.SFWaterWaves
import com.composables.sfsymbols.monochrome.SFWaveform
import com.composables.sfsymbols.monochrome.SFWifi

/**
 * The SF Symbols drawn by the Settings pages, named for what they stand for
 * here and rebuilt onto a shared canvas with bold strokes so every glyph
 * shares the same optical size and weight.
 */
object SfIcons {
    val Animation: ImageVector by lazy { bold(SfSymbols.Monochrome.SFFigureWalkMotion) }
    val Appearance: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPaintbrushPointed) }
    val AutoAwesome: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSparkles) }
    val BlurOn: ImageVector by lazy { bold(SfSymbols.Monochrome.SFDropHalffull) }
    val Cached: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowTrianglehead2Clockwise) }
    val Check: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCheckmark) }
    val ChevronRight: ImageVector by lazy { bold(SfSymbols.Monochrome.SFChevronRight) }
    val DeleteSweep: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTrash) }
    val Download: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowDownCircle) }
    val Extension: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPuzzlepieceExtension) }
    val Fullscreen: ImageVector by lazy { bold(SfSymbols.Monochrome.SFArrowUpLeftAndArrowDownRight) }
    val GraphicEq: ImageVector by lazy { bold(SfSymbols.Monochrome.SFWaveform) }
    val Groups: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPerson2) }
    val Language: ImageVector by lazy { bold(SfSymbols.Monochrome.SFGlobe) }
    val Notes: ImageVector by lazy { bold(SfSymbols.Monochrome.SFTextAlignleft) }
    val Person: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPerson) }
    val PlayCircle: ImageVector by lazy { bold(SfSymbols.Monochrome.SFPlayCircle) }
    val SignalCellularAlt: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCellularbars) }
    val Storage: ImageVector by lazy { bold(SfSymbols.Monochrome.SFInternaldrive) }
    val SurroundSound: ImageVector by lazy { bold(SfSymbols.Monochrome.SFHifispeaker) }
    val Translate: ImageVector by lazy { bold(SfSymbols.Monochrome.SFCharacterBubble) }
    val Tune: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSliderHorizontal3) }
    val Video: ImageVector by lazy { bold(SfSymbols.Monochrome.SFVideo) }
    val VolumeOff: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSpeakerSlash) }
    val VolumeUp: ImageVector by lazy { bold(SfSymbols.Monochrome.SFSpeakerWave2) }
    val Waves: ImageVector by lazy { bold(SfSymbols.Monochrome.SFWaterWaves) }
    val Wifi: ImageVector by lazy { bold(SfSymbols.Monochrome.SFWifi) }

    private const val BOLD_STROKE = 0.9f
    private const val CANVAS = 31f

    private inline fun canvas(
        name: String,
        width: Float,
        height: Float,
        autoMirror: Boolean = false,
        content: ImageVector.Builder.() -> Unit,
    ): ImageVector {
        val fit = minOf(1f, CANVAS / width, CANVAS / height)
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = CANVAS,
            viewportHeight = CANVAS,
            autoMirror = autoMirror,
        ).apply {
            addGroup(
                translationX = (CANVAS - width * fit) / 2f,
                translationY = (CANVAS - height * fit) / 2f,
                scaleX = fit,
                scaleY = fit,
            )
            content()
            clearGroup()
        }.build()
    }

    private fun bold(regular: ImageVector): ImageVector {
        val pad = BOLD_STROKE / 2f
        return canvas(
            name = regular.name + ".bold",
            width = regular.viewportWidth + pad * 2f,
            height = regular.viewportHeight + pad * 2f,
            autoMirror = regular.autoMirror,
        ) {
            addGroup(translationX = pad, translationY = pad)
            copyInto(this, regular.root)
            clearGroup()
        }
    }

    private fun copyInto(builder: ImageVector.Builder, group: VectorGroup, extraStroke: Float = BOLD_STROKE) {
        for (node in group) {
            when (node) {
                is VectorGroup -> {
                    builder.addGroup(
                        name = node.name,
                        rotate = node.rotation,
                        pivotX = node.pivotX,
                        pivotY = node.pivotY,
                        scaleX = node.scaleX,
                        scaleY = node.scaleY,
                        translationX = node.translationX,
                        translationY = node.translationY,
                        clipPathData = node.clipPathData,
                    )
                    copyInto(builder, node, extraStroke)
                    builder.clearGroup()
                }
                is VectorPath -> builder.addPath(
                    pathData = node.pathData,
                    pathFillType = node.pathFillType,
                    name = node.name,
                    fill = node.fill,
                    fillAlpha = 1f,
                    stroke = node.stroke ?: node.fill,
                    strokeAlpha = 1f,
                    strokeLineWidth = node.strokeLineWidth + extraStroke,
                    strokeLineCap = node.strokeLineCap,
                    strokeLineJoin = StrokeJoin.Round,
                    strokeLineMiter = node.strokeLineMiter,
                )
            }
        }
    }
}
