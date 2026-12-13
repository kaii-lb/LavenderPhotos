package com.kaii.photos.helpers.editing

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.DefaultStrokeLineMiter
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import com.kaii.photos.R
import kotlinx.serialization.Serializable
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

class DrawingPaints {
    companion object {
        val Pencil =
            DrawingPaint(
                type = PaintType.Pencil,
                strokeWidth = 20f,
                strokeCap = StrokeCap.Round,
                strokeJoin = StrokeJoin.Round,
                strokeMiterLimit = DefaultStrokeLineMiter,
                pathEffect = PathEffect.cornerPathEffect(50f),
                blendMode = BlendMode.SrcOver,
                color = DrawingColors.Red,
                alpha = 1f
            )

        val Highlighter =
            DrawingPaint(
                type = PaintType.Highlighter,
                strokeWidth = 20f,
                strokeCap = StrokeCap.Square,
                strokeJoin = StrokeJoin.Miter,
                strokeMiterLimit = DefaultStrokeLineMiter,
                pathEffect = null,
                blendMode = BlendMode.SrcOver,
                color = DrawingColors.Red,
                alpha = 0.5f,
            )

        val Text =
            DrawingPaint(
                type = PaintType.Text,
                strokeWidth = 20f,
                strokeCap = StrokeCap.Round,
                strokeJoin = StrokeJoin.Round,
                strokeMiterLimit = DefaultStrokeLineMiter,
                pathEffect = PathEffect.cornerPathEffect(50f),
                blendMode = BlendMode.SrcOver,
                color = DrawingColors.Red,
                alpha = 1f
            )

        val Image =
            DrawingPaint(
                type = PaintType.Image,
                strokeWidth = 100f,
                strokeCap = StrokeCap.Round,
                strokeJoin = StrokeJoin.Round,
                strokeMiterLimit = DefaultStrokeLineMiter,
                pathEffect = PathEffect.cornerPathEffect(50f),
                blendMode = BlendMode.SrcOver,
                color = Color.Transparent,
                alpha = 1f
            )
    }
}

private interface ProcessingEffect {
    fun getMatrix(value: Float): FloatArray

    @OptIn(UnstableApi::class)
    fun getVideoEffect(value: Float): Effect

    @get:StringRes val title: Int
    @get:DrawableRes val icon: Int

    val startValue: Float
        get() = 0f
}

@Serializable
@OptIn(UnstableApi::class)
enum class MediaAdjustments : ProcessingEffect {
    Contrast {
        override val title = R.string.editing_contrast
        override val icon = R.drawable.contrast

        override fun getMatrix(value: Float): FloatArray {
            val contrast = (1 + value) / (1.0001f - value)
            val offset = 0.5f * (1f - contrast) * 255f

            val floatArray = floatArrayOf(
                contrast, 0f, 0f, 0f, offset,
                0f, contrast, 0f, 0f, offset,
                0f, 0f, contrast, 0f, offset,
                0f, 0f, 0f, 1f, 0f
            )

            return floatArray
        }

        override fun getVideoEffect(value: Float): Effect =
            ColorMatrixEffect(
                matrix = ColorMatrix(getMatrix(value)),
                isFilter = false
            )
    },

    Brightness {
        override val title = R.string.editing_brightness
        override val icon = R.drawable.brightness

        override fun getMatrix(value: Float): FloatArray {
            val offset = value * 127f
            return floatArrayOf(
                1f, 0f, 0f, 0f, offset,
                0f, 1f, 0f, 0f, offset,
                0f, 0f, 1f, 0f, offset,
                0f, 0f, 0f, 1f, 0f
            )
        }

        override fun getVideoEffect(value: Float): Effect =
            ColorMatrixEffect(
                matrix = ColorMatrix(getMatrix(value)),
                isFilter = false
            )
    },

    Saturation {
        override val title = R.string.editing_saturation
        override val icon = R.drawable.saturation

        override fun getMatrix(value: Float): FloatArray {
            return ColorMatrix().let {
                it.setToSaturation(value + 1f)
                it.values
            }
        }

        override fun getVideoEffect(value: Float): Effect =
            ColorMatrixEffect(
                matrix = ColorMatrix(getMatrix(value)),
                isFilter = false
            )
    },

    BlackPoint {
        override val title = R.string.editing_black_point
        override val icon = R.drawable.file_is_selected_background

        override fun getMatrix(value: Float): FloatArray {
            val blackPoint = 150f * value
            return floatArrayOf(
                1f, 0f, 0f, 0f, blackPoint,
                0f, 1f, 0f, 0f, blackPoint,
                0f, 0f, 1f, 0f, blackPoint,
                0f, 0f, 0f, 1f, 0f
            )
        }

        override fun getVideoEffect(value: Float): Effect =
            ColorMatrixEffect(
                matrix = ColorMatrix(getMatrix(value)),
                isFilter = false
            )
    },

    WhitePoint {
        override val title = R.string.editing_white_point
        override val icon = R.drawable.file_not_selected_background

        override fun getMatrix(value: Float): FloatArray {
            val whitePoint = -value + 1f
            return floatArrayOf(
                whitePoint, 0f, 0f, 0f, 0f,
                0f, whitePoint, 0f, 0f, 0f,
                0f, 0f, whitePoint, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        }

        override fun getVideoEffect(value: Float): Effect =
            ColorMatrixEffect(
                matrix = ColorMatrix(getMatrix(value)),
                isFilter = false
            )
    },

    Warmth {
        override val title = R.string.editing_warmth
        override val icon = R.drawable.skillet

        override fun getMatrix(value: Float): FloatArray {
            // linear equation y = ax + b
            // shifts input by 0.65f
            val slider = (-value * 0.4375f + 0.65f)

            // taken from https://tannerhelland.com/2012/09/18/convert-temperature-rgb-algorithm-code.html and modified for brighter blues
            // values rounded because idk if the quality difference is enough to warrant casting 700 things to float and double
            val warmth = slider * 100f
            var red: Float
            var green: Float
            var blue: Float

            if (warmth <= 66f) {
                red = 255f
            } else {
                red = warmth - 60f
                red = 329.69873f * red.pow(-0.13320476f)
                red = red.coerceIn(0f, 255f)
            }

            if (warmth <= 66) {
                green = ln(warmth) * 99.4708f
                green -= 161.11957f
                green = green.coerceIn(0f, 255f)
            } else {
                green = warmth - 60f
                green = 288.12216f * green.pow(-0.075514846f)
                green = green.coerceIn(0f, 255f)
            }

            if (warmth <= 19f) {
                blue = 0f
            } else {
                blue = warmth
                blue = 138.51773f * ln(blue) - 305.0448f

                blue = max(blue, blue * (1.25f * slider))
                blue = blue.coerceAtLeast(0f)
            }

            red /= 255f
            green /= 255f
            blue /= 255f

            val floatArray = floatArrayOf(
                red, 0f, 0f, 0f, 0f,
                0f, green, 0f, 0f, 0f,
                0f, 0f, blue, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )

            return floatArray
        }

        override fun getVideoEffect(value: Float): Effect =
            ColorMatrixEffect(
                matrix = ColorMatrix(getMatrix(value)),
                isFilter = false
            )
    },

    ColorTint {
        override val title = R.string.editing_color_tint
        override val icon = R.drawable.colors
        override val startValue = -1.2f

        override fun getMatrix(value: Float): FloatArray {
            if (value == -1.2f) {
                return ColorMatrix().values
            }

            val tint =
                (value * 0.5f + 0.5f).coerceIn(0f, DrawingColors.gradientColorList.size - 1f)

            val resolvedColor = DrawingColors.getColorFromLinearGradientList(tint, DrawingColors.gradientColorList)

            return floatArrayOf(
                0.6f, 0.2f, 0.2f, 0f, 0.2f * resolvedColor.red * 255f,
                0.2f, 0.6f, 0.2f, 0f, 0.2f * resolvedColor.green * 255f,
                0.2f, 0.2f, 0.6f, 0f, 0.2f * resolvedColor.blue * 255f,
                0f, 0f, 0f, 1f, 0f
            )
        }

        override fun getVideoEffect(value: Float): Effect =
            ColorMatrixEffect(
                matrix = ColorMatrix(getMatrix(value)),
                isFilter = false
            )
    },

    Highlights {
        override val title = R.string.editing_highlights
        override val icon = R.drawable.highlights

        override fun getMatrix(value: Float): FloatArray {
            val highlight = -value
            val floatArray = floatArrayOf(
                1 - highlight, 0f, 0f, 0f, 0f,
                0f, 1 - highlight, 0f, 0f, 0f,
                0f, 0f, 1 - highlight, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )

            return floatArray
        }

        override fun getVideoEffect(value: Float): Effect =
            ColorMatrixEffect(
                matrix = ColorMatrix(getMatrix(value)),
                isFilter = false
            )
    }
}

fun ImageBitmap.withColorFilter(filter: ColorMatrix): ImageBitmap {
    val holder = ImageBitmap(this.width, this.height)
    val canvas = Canvas(holder)

    canvas.drawImage(
        image = this,
        topLeftOffset = Offset(0f, 0f),
        paint = Paint().apply {
            colorFilter = ColorFilter.colorMatrix(filter)
        }
    )

    return holder
}

interface Modification

@Immutable
@Serializable
data class DrawablePath(
    val path: Path,
    val paint: DrawingPaint
) : Modification

@Immutable
@Serializable
data class DrawableImage(
    @Serializable(with = UriSerializer::class) val bitmapUri: Uri,
    val paint: DrawingPaint,
    val rotation: Float,
    @Serializable(with = OffsetSerializer::class) val position: Offset,
    @Serializable(with = IntSizeSerializer::class) val size: IntSize,
    val isAvif: Boolean
) : Modification

@Immutable
@Serializable
data class DrawableText(
    val text: String,
    @Serializable(with = OffsetSerializer::class) val position: Offset,
    val paint: DrawingPaint,
    val rotation: Float,
    @Serializable(with = IntSizeSerializer::class) val size: IntSize
) : Modification {
    @JvmInline
    value class Styles(val style: TextStyle) {
        companion object {
            val Default =
                TextStyle(
                    textAlign = TextAlign.Center,
                    platformStyle = PlatformTextStyle(
                        includeFontPadding = false
                    ),
                    lineHeightStyle = LineHeightStyle(
                        trim = LineHeightStyle.Trim.Both,
                        alignment = LineHeightStyle.Alignment.Center
                    ),
                    baselineShift = BaselineShift.None,
                )
        }
    }
}

@Immutable
@ConsistentCopyVisibility
data class CroppingAspectRatio private constructor(
    val preset: Preset,
    val ratio: Float,
    val width: Int? = null,
    val height: Int? = null
) : java.io.Serializable {
    enum class Preset(@param:StringRes val title: Int) {
        FreeForm(R.string.bottom_sheets_freeform),
        ByImage(R.string.bottom_sheets_image_ratio),
        Square(R.string.bottom_sheets_square),
        SixteenByNine(R.string.bottom_sheets_sixteen_by_nine),
        NineBySixteen(R.string.bottom_sheets_nine_by_sixteen),
        NineByTwentyOne(R.string.bottom_sheets_nine_by_twentyone),
        FiveByFour(R.string.bottom_sheets_five_by_four),
        FourByThree(R.string.bottom_sheets_four_by_three),
        ThreeByTwo(R.string.bottom_sheets_three_by_two),
        Custom(R.string.bottom_sheets_custom)
    }

    @get:StringRes
    val title get() = preset.title

    fun resolve(sourceSize: IntSize): CroppingAspectRatio? {
        if (preset != Preset.ByImage) return this
        if (sourceSize.width <= 0 || sourceSize.height <= 0) return null
        return copy(ratio = sourceSize.width.toFloat() / sourceSize.height)
    }

    companion object {
        val FreeForm = CroppingAspectRatio(Preset.FreeForm, 0f)
        val ByImage = CroppingAspectRatio(Preset.ByImage, -1f)
        val Square = CroppingAspectRatio(Preset.Square, 1f)
        val SixteenByNine = CroppingAspectRatio(Preset.SixteenByNine, 16f / 9f)
        val NineBySixteen = CroppingAspectRatio(Preset.NineBySixteen, 9f / 16f)
        val NineByTwentyOne = CroppingAspectRatio(Preset.NineByTwentyOne, 9f / 21f)
        val FiveByFour = CroppingAspectRatio(Preset.FiveByFour, 5f / 4f)
        val FourByThree = CroppingAspectRatio(Preset.FourByThree, 4f / 3f)
        val ThreeByTwo = CroppingAspectRatio(Preset.ThreeByTwo, 3f / 2f)
        val entries = listOf(
            FreeForm, ByImage, Square, SixteenByNine, NineBySixteen,
            NineByTwentyOne, FiveByFour, FourByThree, ThreeByTwo
        )

        fun custom(width: String, height: String, sourceSize: IntSize): CroppingAspectRatio? {
            fun String.positiveInt() = takeIf { it.all(Char::isDigit) }?.toIntOrNull()?.takeIf { it > 0 }

            val w = width.positiveInt() ?: return null
            val h = height.positiveInt() ?: return null
            // Check both one-pixel limits before rounding the quotient to Float.
            if (w > sourceSize.width.toLong() * h || h > sourceSize.height.toLong() * w) return null
            return CroppingAspectRatio(Preset.Custom, w.toFloat() / h, w, h)
        }
    }
}

@Immutable
enum class SelectedCropArea {
    TopLeftCorner,
    TopRightCorner,
    BottomLeftCorner,
    BottomRightCorner,
    TopEdge,
    LeftEdge,
    BottomEdge,
    RightEdge,
    None,
    Whole
}

@Immutable
interface SharedModification {
    @Immutable
    interface DrawingText : SharedModification {
        val type: DrawingItems
        val text: DrawableText
    }

    @Immutable
    interface DrawingPath : SharedModification {
        val type: DrawingItems
        val path: DrawablePath
    }

    @Immutable
    interface DrawingImage : SharedModification {
        val type: DrawingItems
        val image: DrawableImage
    }

    @Immutable
    interface Crop : SharedModification {
        val top: Float
        val left: Float
        val width: Float
        val height: Float

        val right: Float
            get() = left + width

        val bottom: Float
            get() = top + height
    }

    @Immutable
    interface Filter : SharedModification {
        val type: MediaColorFilters
    }
}

fun DrawableText.checkTapInText(
    tapPosition: Offset,
    padding: Float
) =
    tapPosition.x in position.x - padding / 2..position.x + padding / 2 + size.width // not subtracting on left or top since position is from top left
            && tapPosition.y in position.y - padding..position.y + padding + size.height

fun DrawableImage.checkTapInBitmap(
    tapPosition: Offset,
    padding: Float
) =
    tapPosition.x in position.x - padding / 2..position.x + padding / 2 + size.width // not subtracting on left or top since position is from top left
            && tapPosition.y in position.y - padding..position.y + padding + size.height


fun Size.toOffset() = Offset(x = this.width, y = this.height)