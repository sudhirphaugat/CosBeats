package com.cosbeats.music.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Curated Solar Icons (480 Design, CC BY 4.0) compiled natively onto a 24x24 grid
 * with analytic Compose strokes and rounded caps/joins for maximum crispness.
 */
internal object SolarVectors {
    private val ink = SolidColor(Color.Black)

    private data class Spec(
        val d: String,
        val fill: Boolean = false,
        val strokeWidth: Float = 0f,
        val cap: StrokeCap = StrokeCap.Round,
        val join: StrokeJoin = StrokeJoin.Round,
        val evenOdd: Boolean = false,
    )

    private fun build(
        name: String,
        vararg paths: Spec,
        rotate: Float = 0f,
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        if (rotate != 0f) {
            builder.addGroup(rotate = rotate, pivotX = 12f, pivotY = 12f)
        }
        for (p in paths) {
            builder.addPath(
                pathData = addPathNodes(p.d),
                pathFillType = if (p.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                fill = if (p.fill) ink else null,
                stroke = if (p.strokeWidth > 0f) ink else null,
                strokeLineWidth = p.strokeWidth,
                strokeLineCap = p.cap,
                strokeLineJoin = p.join,
            )
        }
        if (rotate != 0f) {
            builder.clearGroup()
        }
        return builder.build()
    }

    val InlineAdd: ImageVector by lazy { build("solar_inline_add", Spec("M12,5 V19 M5,12 H19", strokeWidth = 1.75f)) }
    val InlineClose: ImageVector by lazy { build("solar_inline_close", Spec("M6.5,6.5 L17.5,17.5 M17.5,6.5 L6.5,17.5", strokeWidth = 1.75f)) }
    val InlineCheck: ImageVector by lazy { build("solar_inline_check", Spec("M5,12.8 L9.5,17.3 L19,7.3", strokeWidth = 1.75f)) }
    val MenuDotsVertLinear: ImageVector by lazy {
        build("solar_menu_dots_vert_linear",
            Spec("M3,12 A2,2 0 1 0 7,12 A2,2 0 1 0 3,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M10,12 A2,2 0 1 0 14,12 A2,2 0 1 0 10,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M17,12 A2,2 0 1 0 21,12 A2,2 0 1 0 17,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            rotate = 90f,
        )
    }

    val HomeBold: ImageVector by lazy { build("solar_home_2_bold", Spec("M2.52 7.823C2 8.77 2 9.915 2 12.203v1.522c0 3.9 0 5.851 1.172 7.063S6.229 22 10 22h4c3.771 0 5.657 0 6.828 -1.212S22 17.626 22 13.725v-1.521c0 -2.289 0 -3.433 -.52 -4.381c-.518 -.949 -1.467 -1.537 -3.364 -2.715l-2 -1.241C14.111 2.622 13.108 2 12 2s-2.11 .622 -4.116 1.867l-2 1.241C3.987 6.286 3.038 6.874 2.519 7.823M11.25 18a.75,.75 0 0 0 1.5,0v-3a.75,.75 0 0 0 -1.5,0z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = true)) }
    val HomeLinear: ImageVector by lazy {
        build("solar_home_2_linear",
            Spec("M2 12.204c0 -2.289 0 -3.433 .52 -4.381c.518 -.949 1.467 -1.537 3.364 -2.715l2 -1.241C9.889 2.622 10.892 2 12 2s2.11 .622 4.116 1.867l2 1.241c1.897 1.178 2.846 1.766 3.365 2.715S22 9.915 22 12.203v1.522c0 3.9 0 5.851 -1.172 7.063S17.771 22 14 22h-4c-3.771 0 -5.657 0 -6.828 -1.212S2 17.626 2 13.725z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 15v3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val CompassBold: ImageVector by lazy { build("solar_compass_bold", Spec("M12 22c5.523 0 10 -4.477 10 -10S17.523 2 12 2S2 6.477 2 12s4.477 10 10 10m1.956 -7.905c-.193 .17 -.44 .268 -.932 .465c-2.31 .924 -3.465 1.386 -4.124 .938a1.5,1.5 0 0 1 -.398,-.398c-.448 -.66 .014 -1.814 .938 -4.124c.197 -.493 .295 -.74 .465 -.933q.065 -.073 .139 -.138c.193 -.17 .44 -.268 .932 -.465c2.31 -.924 3.464 -1.386 4.124 -.938a1.5,1.5 0 0 1 .398,.398c.448 .66 -.014 1.814 -.938 4.124c-.197 .493 -.295 .739 -.465 .932q-.065 .075 -.139 .139", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = true)) }
    val CompassLinear: ImageVector by lazy {
        build("solar_compass_linear",
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M13.024 14.56c-2.31 .924 -3.465 1.386 -4.124 .938a1.5,1.5 0 0 1 -.398,-.398c-.448 -.66 .014 -1.814 .938 -4.124c.197 -.493 .295 -.74 .465 -.933q.065 -.074 .139 -.138c.193 -.17 .44 -.268 .932 -.465c2.31 -.924 3.464 -1.386 4.124 -.938a1.5,1.5 0 0 1 .398,.398c.448 .66 -.014 1.814 -.938 4.124c-.197 .493 -.296 .739 -.465 .932a2,2 0 0 1 -.139,.139c-.193 .17 -.44 .268 -.932 .465Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val MusicLibraryBold: ImageVector by lazy {
        build("solar_music_library_2_bold",
            Spec("M8.51 2h6.98c.232 0 .41 0 .566 .015c1.108 .109 2.015 .775 2.4 1.672H5.544c.385 -.897 1.292 -1.563 2.4 -1.672C8.098 2 8.276 2 8.51 2m-2.2 2.723c-1.39 0 -2.53 .84 -2.91 1.954l-.024 .07c.398 -.12 .813 -.2 1.232 -.253c1.08 -.139 2.446 -.139 4.032 -.139h6.892c1.586 0 2.951 0 4.032 .139c.42 .054 .834 .132 1.232 .253l-.023 -.07c-.38 -1.114 -1.52 -1.954 -2.911 -1.954zM11.25 17a.75,.75 0 1 0 -1.5,0a.75,.75 0 0 0 1.5,0", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M8.672 7.542h6.656c3.374 0 5.062 0 6.01 .987s.724 2.511 .278 5.56l-.422 2.892c-.35 2.391 -.525 3.587 -1.422 4.303s-2.22 .716 -4.867 .716h-5.81c-2.646 0 -3.97 0 -4.867 -.716s-1.072 -1.912 -1.422 -4.303l-.422 -2.891c-.447 -3.05 -.67 -4.574 .278 -5.561s2.636 -.987 6.01 -.987M12.75 10.5a.75,.75 0 0 0 -1.5,0v4.378A2.25,2.25 0 1 0 12.75,17v-3.68c.67 .543 1.512 .93 2.25 .93a.75,.75 0 0 0 0,-1.5c-.305 0 -.886 -.219 -1.416 -.69c-.519 -.46 -.834 -1.021 -.834 -1.56", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = true),
        )
    }
    val MusicLibraryLinear: ImageVector by lazy {
        build("solar_music_library_2_linear",
            Spec("M2.384 13.793c-.447 -3.164 -.67 -4.745 .278 -5.77C3.61 7 5.298 7 8.672 7h6.656c3.374 0 5.062 0 6.01 1.024s.724 2.605 .278 5.769l-.422 3c-.35 2.48 -.525 3.721 -1.422 4.464s-2.22 .743 -4.867 .743h-5.81c-2.646 0 -3.97 0 -4.867 -.743s-1.072 -1.983 -1.422 -4.464z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 17a1.5,1.5 0 1 1 -3,0a1.5,1.5 0 0 1 3,0m0 0v-6.5c0 1.657 1.895 3 3 3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
            Spec("M19.562 7a2.132,2.132 0 0 0 -2.1,-2.5H6.538a2.132,2.132 0 0 0 -2.1,2.5M17.5 4.5c.028 -.26 .043 -.389 .043 -.496a2,2 0 0 0 -1.787,-1.993C15.65 2 15.52 2 15.26 2H8.74c-.26 0 -.391 0 -.497 .011a2,2 0 0 0 -1.787,1.993c0 .107 .014 .237 .043 .496", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val SearchActiveRing: ImageVector by lazy {
        build("solar_rounded_magnifer_linear_sw23",
            Spec("M2,11 A9,9 0 1 0 20,11 A9,9 0 1 0 2,11 Z", fill = false, strokeWidth = 2.35f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M21.812 20.975c-.063 .095 -.176 .208 -.403 .434c-.226 .227 -.34 .34 -.434 .403a1.13,1.13 0 0 1 -1.62,-.408c-.053 -.1 -.099 -.254 -.19 -.561c-.101 -.335 -.151 -.503 -.161 -.621a1.13,1.13 0 0 1 1.218,-1.218c.118 .01 .285 .06 .621 .16c.307 .092 .46 .138 .56 .192a1.13,1.13 0 0 1 .409,1.619Z", fill = false, strokeWidth = 2.35f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val SearchLinear: ImageVector by lazy {
        build("solar_rounded_magnifer_linear",
            Spec("M2,11 A9,9 0 1 0 20,11 A9,9 0 1 0 2,11 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M21.812 20.975c-.063 .095 -.176 .208 -.403 .434c-.226 .227 -.34 .34 -.434 .403a1.13,1.13 0 0 1 -1.62,-.408c-.053 -.1 -.099 -.254 -.19 -.561c-.101 -.335 -.151 -.503 -.161 -.621a1.13,1.13 0 0 1 1.218,-1.218c.118 .01 .285 .06 .621 .16c.307 .092 .46 .138 .56 .192a1.13,1.13 0 0 1 .409,1.619Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val PlayBold: ImageVector by lazy { build("solar_play_bold", Spec("M21.409 9.353a2.998,2.998 0 0 1 0,5.294L8.597 21.614C6.534 22.737 4 21.277 4 18.968V5.033c0 -2.31 2.534 -3.769 4.597 -2.648z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val PauseBold: ImageVector by lazy { build("solar_pause_bold", Spec("M2 6c0 -1.886 0 -2.828 .586 -3.414S4.114 2 6 2s2.828 0 3.414 .586S10 4.114 10 6v12c0 1.886 0 2.828 -.586 3.414S7.886 22 6 22s-2.828 0 -3.414 -.586S2 19.886 2 18zm12 0c0 -1.886 0 -2.828 .586 -3.414S16.114 2 18 2s2.828 0 3.414 .586S22 4.114 22 6v12c0 1.886 0 2.828 -.586 3.414S19.886 22 18 22s-2.828 0 -3.414 -.586S14 19.886 14 18z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val SkipNextBold: ImageVector by lazy { build("solar_skip_next_bold", Spec("M16.66 14.647c1.787 -1.154 1.787 -4.14 0 -5.294L5.87 2.385C4.135 1.264 2 2.724 2 5.033v13.934c0 2.31 2.134 3.769 3.87 2.648zM22.75 5a.75,.75 0 0 0 -1.5,0v14a.75,.75 0 0 0 1.5,0z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val SkipPreviousBold: ImageVector by lazy { build("solar_skip_previous_bold", Spec("M8.09 14.647c-1.787 -1.154 -1.787 -4.14 0 -5.294l10.79 -6.968c1.736 -1.121 3.87 .339 3.87 2.648v13.934c0 2.31 -2.134 3.769 -3.87 2.648zM2 5a.75,.75 0 0 1 1.5,0v14A.75,.75 0 0 1 2,19z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val FastForwardBold: ImageVector by lazy { build("solar_rewind_forward_bold", Spec("M2 17.574V6.426C2 4.58 3.6 3.411 4.903 4.308L11 8.768V7.123c0 -1.616 1.467 -2.638 2.661 -1.853l7.417 4.877c1.229 .807 1.229 2.899 0 3.706l-7.417 4.877c-1.194 .785 -2.661 -.237 -2.661 -1.853v-1.645l-6.097 4.46C3.601 20.589 2 19.422 2 17.574", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val FastRewindBold: ImageVector by lazy { build("solar_rewind_back_bold", Spec("M22 17.574V6.426c0 -1.847 -1.6 -3.015 -2.903 -2.118L13 8.768V7.123c0 -1.616 -1.467 -2.638 -2.661 -1.853L2.92 10.147c-1.228 .807 -1.228 2.899 0 3.706l7.418 4.877c1.194 .785 2.661 -.237 2.661 -1.853v-1.645l6.097 4.46c1.302 .897 2.903 -.27 2.903 -2.118", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val ShuffleLinear: ImageVector by lazy { build("solar_shuffle_linear", Spec("M2 16.25a.75,.75 0 0 0 0,1.5zm8.748 -2.163l-.643 -.386zm2.504 -4.174l.643 .386zM22 7l.53 .53a.75,.75 0 0 0 0,-1.06zm-2.53 1.47a.75,.75 0 0 0 1.06,1.06zm1.06 -4a.75,.75 0 1 0 -1.06,1.06zm-5.31 2.92l-.369 -.653zM2 17.75h3.603v-1.5H2zm9.39 -3.277l2.505 -4.174l-1.286 -.772l-2.504 4.174zm7.007 -6.723H22v-1.5h-3.603zm3.073 -1.28l-2 2l1.06 1.06l2 -2zm1.06 0l-2 -2l-1.06 1.06l2 2zm-8.635 3.829c.434 -.724 .734 -1.22 1.006 -1.589c.263 -.355 .468 -.543 .689 -.668l-.739 -1.305c-.467 .264 -.82 .627 -1.155 1.08c-.326 .44 -.668 1.011 -1.087 1.71zm4.502 -4.049c-.815 0 -1.48 0 -2.025 .052c-.562 .055 -1.054 .17 -1.521 .435l.739 1.305c.22 -.125 .487 -.204 .927 -.247c.456 -.044 1.036 -.045 1.88 -.045zM5.603 17.75c.815 0 1.48 0 2.025 -.052c.562 -.055 1.054 -.17 1.521 -.435l-.739 -1.305c-.22 .125 -.487 .204 -.927 .247c-.456 .044 -1.036 .045 -1.88 .045zm4.502 -4.049c-.435 .724 -.734 1.22 -1.006 1.589c-.263 .355 -.468 .543 -.689 .668l.74 1.305c.466 -.264 .819 -.627 1.154 -1.08c.326 -.44 .668 -1.011 1.087 -1.71zM2 6.25a.75,.75 0 0 0 0,1.5zM22 17l.53 .53a.75,.75 0 0 0 0,-1.06zm-1.47 -2.53a.75,.75 0 1 0 -1.06,1.06zm-1.06 4a.75,.75 0 1 0 1.06,1.06zm-3.345 -1.525l.144 -.736zm-1.682 -2.33a.75,.75 0 1 0 -1.286,.77zm.025 1.391l.558 -.501zm-6.593 -8.95l.143 -.737zm1.682 2.33a.75,.75 0 0 0 1.286,-.772zm-.025 -1.393l-.558 .502zM2 7.75h4.668v-1.5H2zm15.332 10H22v-1.5h-4.668zm5.198 -1.28l-2 -2l-1.06 1.06l2 2zm-1.06 0l-2 2l1.06 1.06l2 -2zm-4.138 -.22c-.645 0 -.867 -.003 -1.063 -.041l-.287 1.472c.372 .072 .765 .069 1.35 .069zm-4.175 -.864c.3 .502 .5 .84 .754 1.122l1.115 -1.003c-.134 -.149 -.25 -.337 -.583 -.89zm3.112 .823a2.25,2.25 0 0 1 -1.243,-.704l-1.115 1.003a3.75,3.75 0 0 0 2.071,1.173zM6.668 7.75c.645 0 .867 .003 1.063 .041l.287 -1.472c-.372 -.072 -.765 -.069 -1.35 -.069zm4.175 .864c-.3 -.502 -.5 -.84 -.754 -1.122L8.974 8.495c.134 .149 .25 .337 .583 .89zm-3.112 -.823c.48 .094 .916 .34 1.243 .704l1.115 -1.003a3.75,3.75 0 0 0 -2.071,-1.173z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val RepeatLinear: ImageVector by lazy { build("solar_repeat_linear", Spec("M9.5 19.75a.75,.75 0 0 0 0,-1.5zM11 5v.75a.75,.75 0 0 0 .53,-1.28zM9.53 2.47a.75,.75 0 0 0 -1.06,1.06zM9.5 18.25H9v1.5h.5zM9 5.75h2v-1.5H9zm2.53 -1.28l-2 -2l-1.06 1.06l2 2zM1.25 12A7.75,7.75 0 0 0 9,19.75v-1.5A6.25,6.25 0 0 1 2.75,12zm1.5 0A6.25,6.25 0 0 1 9,5.75v-1.5A7.75,7.75 0 0 0 1.25,12zM13 19v-.75a.75,.75 0 0 0 -.53,1.28zm1.47 2.53a.75,.75 0 1 0 1.06,-1.06zm.03 -17.28a.75,.75 0 0 0 0,1.5zm.5 14h-2v1.5h2zm-2.53 1.28l2 2l1.06 -1.06l-2 -2zM14.5 5.75h.5v-1.5h-.5zM21.25 12A6.25,6.25 0 0 1 15,18.25v1.5A7.75,7.75 0 0 0 22.75,12zm1.5 0A7.75,7.75 0 0 0 15,4.25v1.5A6.25,6.25 0 0 1 21.25,12z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val RepeatOnceLinear: ImageVector by lazy {
        build("solar_repeat_one_linear",
            Spec("M9.5 19.75a.75,.75 0 0 0 0,-1.5zM11 5v.75a.75,.75 0 0 0 .53,-1.28zM9.53 2.47a.75,.75 0 0 0 -1.06,1.06zM9.5 18.25H9v1.5h.5zM9 5.75h2v-1.5H9zm2.53 -1.28l-2 -2l-1.06 1.06l2 2zM1.25 12A7.75,7.75 0 0 0 9,19.75v-1.5A6.25,6.25 0 0 1 2.75,12zm1.5 0A6.25,6.25 0 0 1 9,5.75v-1.5A7.75,7.75 0 0 0 1.25,12zM13 19v-.75a.75,.75 0 0 0 -.53,1.28zm1.47 2.53a.75,.75 0 1 0 1.06,-1.06zm.03 -17.28a.75,.75 0 0 0 0,1.5zm.5 14h-2v1.5h2zm-2.53 1.28l2 2l1.06 -1.06l-2 -2zM14.5 5.75h.5v-1.5h-.5zM21.25 12A6.25,6.25 0 0 1 15,18.25v1.5A7.75,7.75 0 0 0 22.75,12zm1.5 0A7.75,7.75 0 0 0 15,4.25v1.5A6.25,6.25 0 0 1 21.25,12z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M10.5 11.5L12 10v4", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val InfinityLinear: ImageVector by lazy { build("solar_infinity_linear", Spec("M10 8a5,5 0 1 0 -3,9c2.761 0 3.5 -2 5 -5s2.239 -5 5 -5a5,5 0 1 1 -3,9", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false)) }
    val PlaylistLinear: ImageVector by lazy {
        build("solar_playlist_linear",
            Spec("M21 6H3m18 4H3m8 4H3m8 4H3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M18.875 14.118c1.654 .955 2.48 1.433 2.602 2.121a1.5,1.5 0 0 1 0,.521c-.121 .69 -.948 1.167 -2.602 2.121c-1.654 .955 -2.48 1.433 -3.138 1.194a1.5,1.5 0 0 1 -.451,-.261c-.536 -.45 -.536 -1.404 -.536 -3.314s0 -2.865 .536 -3.314a1.5,1.5 0 0 1 .451,-.26c.657 -.24 1.484 .238 3.138 1.192Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val Playlist2Linear: ImageVector by lazy {
        build("solar_playlist_2_linear",
            Spec("M16 16.429C16 17.849 14.88 19 13.5 19S11 17.849 11 16.429s1.12 -2.572 2.5 -2.572S16 15.008 16 16.43Zm0 0V10", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m18.675 7.116l-1.755 .842c-.341 .164 -.512 .246 -.636 .373a1,1 0 0 0 -.223,.356C16 8.853 16 9.042 16 9.42c0 .877 0 1.315 .191 1.578a1,1 0 0 0 .63,.396c.319 .058 .714 -.132 1.504 -.51l1.755 -.843c.341 -.164 .512 -.246 .636 -.372a1,1 0 0 0 .223,-.356C21 9.147 21 8.957 21 8.578c0 -.876 0 -1.315 -.191 -1.578a1,1 0 0 0 -.63,-.395c-.319 -.059 -.714 .13 -1.504 .51ZM15 5H3m10 4H3m6 4H3m5 4H3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val PlaylistMinimal2Linear: ImageVector by lazy {
        build("solar_playlist_minimalistic_2_linear",
            Spec("M15 6H3m10 4H3m6 4H3m5 4H3m14 -1.5V8", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12,16.5 A2.5,2.5 0 1 0 17,16.5 A2.5,2.5 0 1 0 12,16.5 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M21 12a4,4 0 0 1 -4,-4", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val ChatRoundLineLinear: ImageVector by lazy {
        build("solar_chat_round_line_linear",
            Spec("M12 22c5.523 0 10 -4.477 10 -10S17.523 2 12 2S2 6.477 2 12c0 1.6 .376 3.112 1.043 4.453c.178 .356 .237 .763 .134 1.148l-.595 2.226a1.3,1.3 0 0 0 1.591,1.592l2.226 -.596a1.63,1.63 0 0 1 1.149,.133A9.96,9.96 0 0 0 12,22Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M8 10.5h8M8 14h5.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val MusicNotesBold: ImageVector by lazy { build("solar_music_notes_bold", Spec("m12.75 12.508l8.5 -3.4v5.653a3.25,3.25 0 1 0 1.5,2.74V7.945c0 -1.143 0 -2.101 -.08 -2.865a8,8 0 0 0 -.04,-.315c-.078 -.522 -.214 -1.008 -.479 -1.415a2.2,2.2 0 0 0 -.62,-.63l-.007 -.005c-.708 -.47 -1.503 -.437 -2.322 -.228c-.792 .202 -1.774 .613 -2.978 1.117l-2.094 .876c-.565 .236 -1.043 .437 -1.418 .644c-.4 .22 -.743 .48 -1.001 .868s-.366 .805 -.415 1.259c-.046 .426 -.046 .945 -.046 1.557v7.952a3.25,3.25 0 1 0 1.5,2.74zM7.75 2a.75,.75 0 0 0 -1.5,0v5.76a3.25,3.25 0 1 0 1.5,2.74V5.005c.699 .504 1.53 .745 2.25 .745a.75,.75 0 0 0 0,-1.5a2.44,2.44 0 0 1 -1.488,-.552c-.434 -.357 -.762 -.9 -.762 -1.698", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val HeartLinear: ImageVector by lazy { build("solar_heart_linear", Spec("m8.962 18.91l.464 -.588zM12 5.5l-.54 .52a.75,.75 0 0 0 1.08,0zm3.038 13.41l.465 .59zm-5.612 -.588C7.91 17.127 6.253 15.96 4.938 14.48C3.65 13.028 2.75 11.335 2.75 9.137h-1.5c0 2.666 1.11 4.7 2.567 6.339c1.43 1.61 3.254 2.9 4.68 4.024zM2.75 9.137c0 -2.15 1.215 -3.954 2.874 -4.713c1.612 -.737 3.778 -.541 5.836 1.597l1.08 -1.04C10.1 2.444 7.264 2.025 5 3.06C2.786 4.073 1.25 6.425 1.25 9.137zM8.497 19.5c.513 .404 1.063 .834 1.62 1.16s1.193 .59 1.883 .59v-1.5c-.31 0 -.674 -.12 -1.126 -.385c-.453 -.264 -.922 -.628 -1.448 -1.043zm7.006 0c1.426 -1.125 3.25 -2.413 4.68 -4.024c1.457 -1.64 2.567 -3.673 2.567 -6.339h-1.5c0 2.198 -.9 3.891 -2.188 5.343c-1.315 1.48 -2.972 2.647 -4.488 3.842zM22.75 9.137c0 -2.712 -1.535 -5.064 -3.75 -6.077c-2.264 -1.035 -5.098 -.616 -7.54 1.92l1.08 1.04c2.058 -2.137 4.224 -2.333 5.836 -1.596c1.659 .759 2.874 2.562 2.874 4.713zm-8.176 9.185c-.526 .415 -.995 .779 -1.448 1.043s-.816 .385 -1.126 .385v1.5c.69 0 1.326 -.265 1.883 -.59c.558 -.326 1.107 -.756 1.62 -1.16z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val HeartBold: ImageVector by lazy { build("solar_heart_bold", Spec("M2 9.137C2 14 6.02 16.591 8.962 18.911C10 19.729 11 20.5 12 20.5s2 -.77 3.038 -1.59C17.981 16.592 22 14 22 9.138S16.5 .825 12 5.501C7.5 .825 2 4.274 2 9.137", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val StarLinear: ImageVector by lazy { build("solar_star_linear", Spec("M9.153 5.408C10.42 3.136 11.053 2 12 2s1.58 1.136 2.847 3.408l.328 .588c.36 .646 .54 .969 .82 1.182s.63 .292 1.33 .45l.636 .144c2.46 .557 3.689 .835 3.982 1.776c.292 .94 -.546 1.921 -2.223 3.882l-.434 .507c-.476 .557 -.715 .836 -.822 1.18c-.107 .345 -.071 .717 .001 1.46l.066 .677c.253 2.617 .38 3.925 -.386 4.506s-1.918 .051 -4.22 -1.009l-.597 -.274c-.654 -.302 -.981 -.452 -1.328 -.452s-.674 .15 -1.328 .452l-.596 .274c-2.303 1.06 -3.455 1.59 -4.22 1.01c-.767 -.582 -.64 -1.89 -.387 -4.507l.066 -.676c.072 -.744 .108 -1.116 0 -1.46c-.106 -.345 -.345 -.624 -.821 -1.18l-.434 -.508c-1.677 -1.96 -2.515 -2.941 -2.223 -3.882S3.58 8.328 6.04 7.772l.636 -.144c.699 -.158 1.048 -.237 1.329 -.45s.46 -.536 .82 -1.182z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val StarBold: ImageVector by lazy { build("solar_star_bold", Spec("M9.153 5.408C10.42 3.136 11.053 2 12 2s1.58 1.136 2.847 3.408l.328 .588c.36 .646 .54 .969 .82 1.182s.63 .292 1.33 .45l.636 .144c2.46 .557 3.689 .835 3.982 1.776c.292 .94 -.546 1.921 -2.223 3.882l-.434 .507c-.476 .557 -.715 .836 -.822 1.18c-.107 .345 -.071 .717 .001 1.46l.066 .677c.253 2.617 .38 3.925 -.386 4.506s-1.918 .051 -4.22 -1.009l-.597 -.274c-.654 -.302 -.981 -.452 -1.328 -.452s-.674 .15 -1.328 .452l-.596 .274c-2.303 1.06 -3.455 1.59 -4.22 1.01c-.767 -.582 -.64 -1.89 -.387 -4.507l.066 -.676c.072 -.744 .108 -1.116 0 -1.46c-.106 -.345 -.345 -.624 -.821 -1.18l-.434 -.508c-1.677 -1.96 -2.515 -2.941 -2.223 -3.882S3.58 8.328 6.04 7.772l.636 -.144c.699 -.158 1.048 -.237 1.329 -.45s.46 -.536 .82 -1.182z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val AirbudsLinear: ImageVector by lazy {
        build("solar_airbuds_linear",
            Spec("M13.5 18v.75a2.25,2.25 0 0 0 4.5,0V18m-4.5 0V8.313c0 -.29 0 -.436 .006 -.558a5,5 0 0 1 4.749,-4.749C18.377 3 18.522 3 18.813 3c.174 0 .26 0 .334 .004a3,3 0 0 1 2.85,2.849c.003 .073 .003 .16 .003 .335V8.3a3,3 0 0 1 -3,3a1,1 0 0 0 -1,1V18m-4.5 0H18m-7.5 0v.75a2.25,2.25 0 0 1 -4.5,0V18m4.5 0V8.313c0 -.29 0 -.436 -.006 -.558a5,5 0 0 0 -4.749,-4.749C5.623 3 5.478 3 5.187 3c-.174 0 -.26 0 -.334 .004a3,3 0 0 0 -2.85,2.849C2 5.926 2 6.013 2 6.188V8.3a3,3 0 0 0 3,3a1,1 0 0 1 1,1V18m4.5 0H6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M19.5 6v2.5M4.5 6v2.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val SpeakerLinear: ImageVector by lazy {
        build("solar_speaker_linear",
            Spec("M4 10c0 -3.771 0 -5.657 1.172 -6.828S8.229 2 12 2s5.657 0 6.828 1.172S20 6.229 20 10v4c0 3.771 0 5.657 -1.172 6.828S15.771 22 12 22s-5.657 0 -6.828 -1.172S4 17.771 4 14z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M14 7.5a2,2 0 1 1 -4,0a2,2 0 0 1 4,0Zm1 8a3,3 0 1 1 -6,0a3,3 0 0 1 6,0Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val HeadphonesRoundLinear: ImageVector by lazy {
        build("solar_headphones_round_linear",
            Spec("M21 17v-5a9,9 0 1 0 -18,0v5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M22 15.5v2m-20 -2v2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M8 13.845c0 -.765 0 -1.147 -.175 -1.413a1,1 0 0 0 -.34,-.322c-.271 -.156 -.637 -.12 -1.368 -.048c-1.232 .121 -1.848 .182 -2.29 .514a2.1,2.1 0 0 0 -.55,.63C3 13.697 3 14.34 3 15.629v1.565c0 1.275 0 1.913 .282 2.406q.16 .277 .392 .492c.413 .38 1.014 .5 2.218 .736c.847 .167 1.271 .251 1.584 .075a1,1 0 0 0 .3,-.259C8 20.356 8 19.908 8 19.01zm8 0c0 -.765 0 -1.147 .175 -1.413c.088 -.133 .204 -.244 .34 -.322c.271 -.156 .637 -.12 1.368 -.048c1.232 .121 1.848 .182 2.29 .514c.223 .169 .41 .383 .55 .63c.277 .49 .277 1.133 .277 2.422v1.565c0 1.275 0 1.913 -.282 2.406q-.16 .277 -.392 .492c-.413 .38 -1.014 .5 -2.218 .736c-.847 .167 -1.271 .251 -1.584 .075a1,1 0 0 1 -.3,-.259C16 20.356 16 19.908 16 19.01z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val ScreencastLinear: ImageVector by lazy {
        build("solar_screencast_2_linear",
            Spec("M20 18.415a3,3 0 0 0 .828,-.587C22 16.657 22 14.771 22 11s0 -5.657 -1.172 -6.828S17.771 3 14 3h-4C6.229 3 4.343 3 3.172 4.172S2 7.229 2 11s0 5.657 1.172 6.828c.242 .243 .514 .435 .828 .587", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M9.95 16.05c.93 -.93 1.396 -1.396 1.97 -1.427q.08 -.003 .159 0c.574 .03 1.04 .496 1.971 1.427c2.026 2.026 3.039 3.039 2.755 3.913a1.5,1.5 0 0 1 -.09,.218C16.297 21 14.865 21 12 21s-4.298 0 -4.715 -.819a1.5,1.5 0 0 1 -.09,-.218c-.284 -.874 .729 -1.887 2.755 -3.913Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val ScreencastBold: ImageVector by lazy {
        build("solar_screencast_2_bold",
            Spec("M9.95 16.05c.93 -.93 1.396 -1.396 1.97 -1.427q.08 -.003 .159 0c.574 .03 1.04 .496 1.971 1.427c2.026 2.026 3.039 3.039 2.755 3.913a1.5,1.5 0 0 1 -.09,.218C16.297 21 14.865 21 12 21s-4.298 0 -4.715 -.819a1.5,1.5 0 0 1 -.09,-.218c-.284 -.874 .729 -1.887 2.755 -3.913", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M14 3h-4C6.229 3 4.343 3 3.172 4.172S2 7.229 2 11s0 5.657 1.172 6.828c.242 .243 .514 .435 .828 .587c.481 .234 1.06 .375 1.77 .459c.167 -.533 .473 -.992 .745 -1.347c.532 -.696 1.35 -1.514 2.297 -2.46l.13 -.131c.42 -.42 .827 -.827 1.207 -1.122c.426 -.331 .977 -.651 1.693 -.689a3,3 0 0 1 .316,0c.716 .038 1.267 .358 1.693 .69c.38 .294 .787 .702 1.206 1.12l.13 .131c.948 .947 1.766 1.765 2.298 2.46c.272 .356 .577 .815 .744 1.348c.712 -.084 1.29 -.225 1.771 -.459a3,3 0 0 0 .828,-.587C22 16.657 22 14.771 22 11s0 -5.657 -1.172 -6.828S17.771 3 14 3", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val BluetoothLinear: ImageVector by lazy {
        build("solar_bluetooth_linear",
            Spec("M16.263 8.262L11 12V5.225c0 -1.887 0 -2.83 .605 -3.14c.604 -.309 1.376 .24 2.92 1.336l1.738 1.234C17.421 5.477 18 5.888 18 6.46c0 .57 -.579 .981 -1.737 1.803Zm0 11.083l-1.738 1.234c-1.544 1.096 -2.316 1.645 -2.92 1.335C11 21.605 11 20.662 11 18.775V12l5.263 3.738C17.421 16.56 18 16.97 18 17.54s-.579 .982 -1.737 1.804Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M5.57 14.886a.75,.75 0 1 0 .86,1.228zm.86 1.228l5 -3.5l-.86 -1.228l-5 3.5z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M5.57 9.114a.75,.75 0 0 1 .86,-1.228zm.86 -1.228l5 3.5l-.86 1.228l-5 -3.5z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val UsbLinear: ImageVector by lazy {
        build("solar_usb_linear",
            Spec("M10,20 A2,2 0 1 0 14,20 A2,2 0 1 0 10,20 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M5,6 A1,1 0 1 0 7,6 A1,1 0 1 0 5,6 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M11.25 18a.75,.75 0 0 0 1.5,0zM12 2l.624 -.416a.75,.75 0 0 0 -1.248,0zm1.376 3.416a.75,.75 0 1 0 1.248,-.832zm-4 -.832a.75,.75 0 0 0 1.248,.832zm2 -2.168l2 3l1.248 -.832l-2 -3zm0 -.832l-2 3l1.248 .832l2 -3zM12.75 18v-3h-1.5v3zm0 -3V2h-1.5v13z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6 7v2.558a2,2 0 0 0 1.368,1.898l3.265 1.088A2,2 0 0 1 12,14.441V15m6 -5v2.559a2,2 0 0 1 -1.367,1.897l-3.265 1.088A2,2 0 0 0 12,17.442V18", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M17 9c0 -.471 0 -.707 .146 -.854C17.293 8 17.53 8 18 8s.707 0 .854 .146C19 8.293 19 8.53 19 9s0 .707 -.146 .854C18.707 10 18.47 10 18 10s-.707 0 -.854 -.146C17 9.707 17 9.47 17 9Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val PlugCircleLinear: ImageVector by lazy {
        build("solar_plug_circle_linear",
            Spec("m10.013 21.967l-.15 .735zm6.021 -1.482a.75,.75 0 1 0 .66,1.347zm-5.872 .747c-4.224 -.858 -7.412 -4.625 -7.412 -9.149h-1.5c0 5.242 3.696 9.62 8.613 10.62zM2.75 12.083c0 -5.16 4.147 -9.333 9.25 -9.333v-1.5c-5.943 0 -10.75 4.856 -10.75 10.833zM12 2.75c5.103 0 9.25 4.173 9.25 9.333h1.5C22.75 6.106 17.943 1.25 12 1.25zm.75 17.4v-5.042h-1.5v5.042zm8.5 -8.067c0 3.697 -2.13 6.89 -5.216 8.402l.66 1.347a10.84,10.84 0 0 0 6.056,-9.749zM9.863 22.703c1.658 .336 2.887 -1.085 2.887 -2.553h-1.5c0 .759 -.58 1.186 -1.088 1.082z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M9 11.8a.8,.8 0 0 1 .8,-.8h4.4a.8,.8 0 0 1 .8,.8v.2a3,3 0 1 1 -6,0z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M13.5 11V9m-3 2V9", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val TvLinear: ImageVector by lazy {
        build("solar_tv_linear",
            Spec("M22 16c0 2.828 0 4.243 -.879 5.121C20.243 22 18.828 22 16 22H8c-2.828 0 -4.243 0 -5.121 -.879C2 20.243 2 18.828 2 16v-4c0 -2.828 0 -4.243 .879 -5.121C3.757 6 5.172 6 8 6h8c2.828 0 4.243 0 5.121 .879C22 7.757 22 9.172 22 12z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m9 2l3 3.5L15 2m1 4v16", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M20 16a1,1 0 1 0 -2,0a1,1 0 0 0 2,0m0 -4a1,1 0 1 0 -2,0a1,1 0 0 0 2,0", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val SmartphoneLinear: ImageVector by lazy {
        build("solar_smartphone_linear",
            Spec("M4 10c0 -3.771 0 -5.657 1.172 -6.828S8.229 2 12 2s5.657 0 6.828 1.172S20 6.229 20 10v4c0 3.771 0 5.657 -1.172 6.828S15.771 22 12 22s-5.657 0 -6.828 -1.172S4 17.771 4 14z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M15 19H9", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val WatchRoundLinear: ImageVector by lazy {
        build("solar_watch_round_linear",
            Spec("m17 6.5l-.304 -1.368c-.334 -1.501 -.5 -2.252 -1.049 -2.692S14.33 2 12.791 2H11.21c-1.54 0 -2.31 0 -2.857 .44c-.549 .44 -.715 1.19 -1.05 2.692L7 6.5m10 11l-.304 1.368c-.334 1.501 -.5 2.252 -1.049 2.692s-1.317 .44 -2.856 .44H11.21c-1.539 0 -2.308 0 -2.856 -.44c-.549 -.44 -.715 -1.19 -1.05 -2.692L7 17.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M19.5 12a7.5,7.5 0 1 1 -15,0a7.5,7.5 0 0 1 15,0Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 8.923V12l2 1.923", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val WheelAngleLinear: ImageVector by lazy {
        build("solar_wheel_angle_linear",
            Spec("M16.5 22c2.485 0 4.5 -4.477 4.5 -10S18.985 2 16.5 2M12 12c0 5.523 -2.015 10 -4.5 10S3 17.523 3 12S5.015 2 7.5 2S12 6.477 12 12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M7.5 22c2.485 0 4.5 -4.477 4.5 -10S9.985 2 7.5 2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M9 12c0 3.314 -.672 6 -1.5 6S6 15.314 6 12s.672 -6 1.5 -6S9 8.686 9 12ZM7.5 2h9m-9 20h9", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M9 12H8", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val Tuning2Linear: ImageVector by lazy {
        build("solar_tuning_2_linear",
            Spec("M9.5 14a3,3 0 1 1 0,6a3,3 0 0 1 0,-6Zm5 -10a3,3 0 1 0 0,6a3,3 0 0 0 0,-6Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M15 16.959h7m-13 -10H2m0 10h2m18 -10h-2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val SliderHorizontalLinear: ImageVector by lazy { build("solar_slider_horizontal_linear", Spec("M8 18c-2.828 0 -4.243 0 -5.121 -.879C2 16.243 2 14.828 2 12s0 -4.243 .879 -5.121C3.757 6 5.172 6 8 6h8c2.828 0 4.243 0 5.121 .879C22 7.757 22 9.172 22 12s0 4.243 -.879 5.121C20.243 18 18.828 18 16 18zM19.5 6c0 -1.4 0 -2.1 -.273 -2.635a2.5,2.5 0 0 0 -1.092,-1.093C17.6 2 16.9 2 15.5 2h-7c-1.4 0 -2.1 0 -2.635 .272a2.5,2.5 0 0 0 -1.093,1.093C4.5 3.9 4.5 4.6 4.5 6m15 12c0 1.4 0 2.1 -.273 2.635a2.5,2.5 0 0 1 -1.092,1.092C17.6 22 16.9 22 15.5 22h-7c-1.4 0 -2.1 0 -2.635 -.273a2.5,2.5 0 0 1 -1.093,-1.092C4.5 20.1 4.5 19.4 4.5 18", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val SoundwaveLinear: ImageVector by lazy { build("solar_soundwave_linear", Spec("M12 4v16m4 -13v10M8 7v10m12 -6v2M4 11v2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false)) }
    /** The equalizer's horizontal counterpart: the same wave turned a quarter turn. */
    val SoundwaveHorizontalLinear: ImageVector by lazy {
        build(
            "cosbeats_soundwave_horizontal_linear",
            Spec("M12 4v16m4 -13v10M8 7v10m12 -6v2M4 11v2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            rotate = 90f,
        )
    }
    val VolumeLoudLinear: ImageVector by lazy {
        build("solar_volume_loud_linear",
            Spec("M1.535 10.971c.073 -1.208 .11 -1.813 .424 -2.394a3.2,3.2 0 0 1 1.38,-1.3C3.94 7 4.627 7 6 7c.512 0 .768 0 1.016 -.042a3,3 0 0 0 .712,-.214c.23 -.101 .444 -.242 .871 -.524l.22 -.144C11.36 4.399 12.632 3.56 13.7 3.925c.205 .07 .403 .17 .58 .295c.922 .648 .993 2.157 1.133 5.174A68,68 0 0 1 15.5,12c0 .532 -.035 1.488 -.087 2.605c-.14 3.018 -.21 4.526 -1.133 5.175a2.3,2.3 0 0 1 -.58,.295c-1.067 .364 -2.339 -.474 -4.882 -2.151L8.6 17.78c-.427 -.282 -.64 -.423 -.871 -.525a3,3 0 0 0 -.712,-.213C6.768 17 6.512 17 6 17c-1.374 0 -2.06 0 -2.66 -.277a3.2,3.2 0 0 1 -1.381,-1.3c-.314 -.582 -.35 -1.186 -.424 -2.395A17,17 0 0 1 1.5,12c0 -.323 .013 -.671 .035 -1.029Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M20 6s1.5 1.8 1.5 6s-1.5 6 -1.5 6m-2 -9s.5 .9 .5 3s-.5 3 -.5 3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val VolumeSmallLinear: ImageVector by lazy {
        build("solar_volume_small_linear",
            Spec("M1.535 10.971c.073 -1.208 .11 -1.813 .424 -2.394a3.2,3.2 0 0 1 1.38,-1.3C3.94 7 4.627 7 6 7c.512 0 .768 0 1.016 -.042a3,3 0 0 0 .712,-.214c.23 -.101 .444 -.242 .871 -.524l.22 -.144C11.36 4.399 12.632 3.56 13.7 3.925c.205 .07 .403 .17 .58 .295c.922 .648 .993 2.157 1.133 5.174A68,68 0 0 1 15.5,12c0 .532 -.035 1.488 -.087 2.605c-.14 3.018 -.21 4.526 -1.133 5.175a2.3,2.3 0 0 1 -.58,.295c-1.067 .364 -2.339 -.474 -4.882 -2.151L8.6 17.78c-.427 -.282 -.64 -.423 -.871 -.525a3,3 0 0 0 -.712,-.213C6.768 17 6.512 17 6 17c-1.374 0 -2.06 0 -2.66 -.277a3.2,3.2 0 0 1 -1.381,-1.3c-.314 -.582 -.35 -1.186 -.424 -2.395A17,17 0 0 1 1.5,12c0 -.323 .013 -.671 .035 -1.029Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M18 9s.5 .9 .5 3s-.5 3 -.5 3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val VolumeLinear: ImageVector by lazy { build("solar_volume_linear", Spec("M5.035 10.971c.073 -1.208 .11 -1.813 .424 -2.394a3.2,3.2 0 0 1 1.38,-1.3C7.44 7 8.127 7 9.5 7c.512 0 .768 0 1.016 -.042q.37 -.063 .712 -.214c.23 -.101 .444 -.242 .871 -.524l.22 -.144C14.86 4.399 16.132 3.56 17.2 3.925c.205 .07 .403 .17 .58 .295c.922 .648 .992 2.157 1.133 5.174A68,68 0 0 1 19,12c0 .532 -.035 1.488 -.087 2.605c-.14 3.018 -.21 4.526 -1.133 5.175a2.3,2.3 0 0 1 -.58,.295c-1.067 .364 -2.339 -.474 -4.882 -2.151l-.219 -.144c-.427 -.282 -.64 -.423 -.871 -.525a3,3 0 0 0 -.712,-.213C10.268 17 10.012 17 9.5 17c-1.374 0 -2.06 0 -2.66 -.277a3.2,3.2 0 0 1 -1.381,-1.3c-.314 -.582 -.35 -1.186 -.424 -2.395A17,17 0 0 1 5,12c0 -.323 .013 -.671 .035 -1.029Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val VolumeCrossLinear: ImageVector by lazy {
        build("solar_volume_cross_linear",
            Spec("M16.25 12a.75,.75 0 0 0 -1.5,0zM7.016 6.958l.125 .74zM8.6 6.22l-.413 -.626zm-.871 .524l.303 .687zM3.34 16.723l-.315 .68zm-1.805 -3.695l-.749 .046zm.424 2.395l.66 -.356zM13.7 20.075l-.242 -.71zm1.713 -5.47l.749 .035zM14.28 19.78l.43 .613zM8.818 6.076l.413 .626zM13.7 3.925l-.242 .71zm.58 .295l.43 -.614zM3.34 7.277l-.315 -.68zm-1.805 3.694l-.749 -.045zm.424 -2.394l.66 .356zm7.952 9.168A.75,.75 0 0 0 9.09,19zM9.012 6.846l.22 -.144l-.827 -1.252l-.219 .144zm-6.729 6.137c-.02 -.347 -.033 -.68 -.033 -.983H.75c0 .341 .014 .706 .036 1.074zM2.25 12c0 -.303 .012 -.636 .033 -.983l-1.497 -.091A18,18 0 0 0 .75,12zm12.5 0c0 .512 -.034 1.45 -.086 2.57l1.498 .07A68,68 0 0 0 16.25,12zM6 7.75c.488 0 .817 .002 1.141 -.053l-.25 -1.479c-.171 .03 -.354 .032 -.89 .032zm2.186 -2.156c-.447 .295 -.602 .394 -.76 .464l.605 1.373c.3 -.133 .574 -.316 .981 -.585zM7.141 7.697a3.8,3.8 0 0 0 .89,-.266l-.606 -1.373q-.256 .114 -.534 .16zM6.001 17.75c.536 0 .719 .002 .89 .031l.25 -1.479c-.324 -.055 -.653 -.052 -1.14 -.052zm0 -1.5c-1.445 0 -1.932 -.017 -2.346 -.208l-.63 1.361c.784 .363 1.67 .347 2.975 .347zM.785 13.074c.07 1.153 .104 1.947 .512 2.704l1.32 -.711c-.217 -.405 -.258 -.82 -.335 -2.084zm2.869 2.968a2.47,2.47 0 0 1 -1.036,-.975l-1.32 .711a3.96,3.96 0 0 0 1.726,1.625zm11.009 -1.472c-.072 1.531 -.123 2.603 -.262 3.378c-.14 .771 -.337 1.066 -.553 1.218l.862 1.227c.706 -.496 1.005 -1.28 1.167 -2.18c.161 -.895 .215 -2.086 .284 -3.573zm-.722 6.215a3,3 0 0 0 .769,-.392l-.863 -1.227a1.6,1.6 0 0 1 -.39,.199zM9.232 6.702c1.289 -.85 2.194 -1.445 2.908 -1.792c.712 -.346 1.069 -.36 1.318 -.275l.484 -1.42c-.818 -.28 -1.631 -.056 -2.457 .345c-.824 .4 -1.826 1.063 -3.08 1.89zm4.226 -2.067c.137 .047 .272 .115 .39 .198l.863 -1.227a3,3 0 0 0 -.769,-.39zM6 6.25c-1.304 0 -2.19 -.016 -2.975 .346l.63 1.362c.414 -.192 .901 -.208 2.345 -.208zm-3.717 4.767c.077 -1.264 .118 -1.68 .336 -2.084l-1.32 -.712C.89 8.979 .855 9.772 .785 10.926zm.742 -4.42A3.96,3.96 0 0 0 1.298,8.22l1.32 .712a2.47,2.47 0 0 1 1.037,-.975zM9.089 19c1.039 .68 1.899 1.224 2.631 1.549c.743 .328 1.48 .489 2.222 .236l-.484 -1.42c-.226 .077 -.54 .074 -1.13 -.188c-.602 -.266 -1.358 -.738 -2.417 -1.432zm7.034 -10.46c-.06 -1.227 -.127 -2.233 -.296 -3.01c-.172 -.789 -.477 -1.474 -1.116 -1.924l-.863 1.227c.196 .138 .377 .392 .513 1.016c.139 .635 .202 1.514 .264 2.765z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M20 18s1.5 -1.8 1.5 -6c0 -2.433 -.503 -4.061 -.927 -5M18 15s.5 -.9 .5 -3c0 -.862 -.084 -1.522 -.183 -2M22 2L2 22", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val UserLinear: ImageVector by lazy {
        build("solar_user_linear",
            Spec("M8,6 A4,4 0 1 0 16,6 A4,4 0 1 0 8,6 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M20 17.5c0 2.485 0 4.5 -8 4.5s-8 -2.015 -8 -4.5S7.582 13 12 13s8 2.015 8 4.5Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val UsersGroupLinear: ImageVector by lazy {
        build("solar_users_group_rounded_linear",
            Spec("M5,6 A4,4 0 1 0 13,6 A4,4 0 1 0 5,6 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M15 9a3,3 0 1 0 0,-6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M2,17 A7,4 0 1 0 16,17 A7,4 0 1 0 2,17 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M18 14c1.754 .385 3 1.359 3 2.5c0 1.03 -1.014 1.923 -2.5 2.37", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val WidgetAddLinear: ImageVector by lazy {
        build("solar_widget_add_linear",
            Spec("M14.5 6.5h3m0 0h3m-3 0v3m0 -3v-3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M2.5 6.5c0 -1.886 0 -2.828 .586 -3.414S4.614 2.5 6.5 2.5s2.828 0 3.414 .586s.586 1.528 .586 3.414s0 2.828 -.586 3.414s-1.528 .586 -3.414 .586s-2.828 0 -3.414 -.586S2.5 8.386 2.5 6.5Zm11 11c0 -1.886 0 -2.828 .586 -3.414s1.528 -.586 3.414 -.586s2.828 0 3.414 .586s.586 1.528 .586 3.414s0 2.828 -.586 3.414s-1.528 .586 -3.414 .586s-2.828 0 -3.414 -.586s-.586 -1.528 -.586 -3.414Zm-11 0c0 -1.886 0 -2.828 .586 -3.414S4.614 13.5 6.5 13.5s2.828 0 3.414 .586s.586 1.528 .586 3.414s0 2.828 -.586 3.414s-1.528 .586 -3.414 .586s-2.828 0 -3.414 -.586S2.5 19.386 2.5 17.5Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val HomeWifiAngleLinear: ImageVector by lazy {
        build("solar_home_wifi_angle_linear",
            Spec("M2.364 12.958c-.38 -2.637 -.57 -3.956 -.029 -5.083s1.691 -1.813 3.992 -3.183l1.385 -.825C9.8 2.622 10.846 2 12 2s2.199 .622 4.288 1.867l1.385 .825c2.3 1.37 3.451 2.056 3.992 3.183s.35 2.446 -.03 5.083l-.278 1.937c-.487 3.388 -.731 5.081 -1.906 6.093S16.553 22 13.106 22h-2.212c-3.447 0 -5.17 0 -6.345 -1.012s-1.419 -2.705 -1.906 -6.093z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6 11.683c3.314 -3.577 8.686 -3.577 12 0M8 13.84c2.21 -2.384 5.79 -2.384 8 0M10 16c1.105 -1.192 2.896 -1.192 4 0", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val Chart2Linear: ImageVector by lazy {
        build("solar_chart_2_linear",
            Spec("M3 22h18", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
            Spec("M3 11c0 -.943 0 -1.414 .293 -1.707S4.057 9 5 9s1.414 0 1.707 .293S7 10.057 7 11v6c0 .943 0 1.414 -.293 1.707S5.943 19 5 19s-1.414 0 -1.707 -.293S3 17.943 3 17zm7 -4c0 -.943 0 -1.414 .293 -1.707S11.057 5 12 5s1.414 0 1.707 .293S14 6.057 14 7v10c0 .943 0 1.414 -.293 1.707S12.943 19 12 19s-1.414 0 -1.707 -.293S10 17.943 10 17zm7 -3c0 -.943 0 -1.414 .293 -1.707S18.057 2 19 2s1.414 0 1.707 .293S21 3.057 21 4v13c0 .943 0 1.414 -.293 1.707S19.943 19 19 19s-1.414 0 -1.707 -.293S17 17.943 17 17z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val CloudDownloadLinear: ImageVector by lazy {
        build("solar_cloud_download_linear",
            Spec("M6.286 19C3.919 19 2 17.104 2 14.765s1.919 -4.236 4.286 -4.236q.427 .001 .83 .08m7.265 -2.582a5.8,5.8 0 0 1 1.905,-.321c.654 0 1.283 .109 1.87 .309m-11.04 2.594a5.6,5.6 0 0 1 -.354,-1.962C6.762 5.528 9.32 3 12.476 3c2.94 0 5.361 2.194 5.68 5.015m-11.04 2.594a4.3,4.3 0 0 1 1.55,.634m9.49 -3.228C20.392 8.78 22 10.881 22 13.353c0 2.707 -1.927 4.97 -4.5 5.52", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 22v-6m0 6l2 -2m-2 2l-2 -2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val DownloadMinimalLinear: ImageVector by lazy { build("solar_download_minimalistic_linear", Spec("M3 15c0 2.828 0 4.243 .879 5.121C4.757 21 6.172 21 9 21h6c2.828 0 4.243 0 5.121 -.879C21 19.243 21 17.828 21 15M12 3v13m0 0l4 -4.375M12 16l-4 -4.375", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val PlayCircleLinear: ImageVector by lazy {
        build("solar_play_circle_linear",
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M15.414 10.941c.781 .462 .781 1.656 0 2.118l-4.72 2.787C9.934 16.294 9 15.71 9 14.786V9.214c0 -.924 .934 -1.507 1.694 -1.059z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val VideocameraRecordLinear: ImageVector by lazy {
        build("solar_videocamera_record_linear",
            Spec("m17 9.5l.658 -.329c1.946 -.973 2.92 -1.46 3.63 -1.02c.712 .44 .712 1.528 .712 3.703v.292c0 2.176 0 3.263 -.711 3.703c-.712 .44 -1.685 -.047 -3.63 -1.02L17 14.5zm-3.44 -2.06a1.5,1.5 0 1 1 -2.121,2.12a1.5,1.5 0 0 1 2.122,-2.12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M2 11.5c0 -3.287 0 -4.931 .908 -6.038a4,4 0 0 1 .554,-.554C4.57 4 6.212 4 9.5 4c3.287 0 4.931 0 6.038 .908a4,4 0 0 1 .554,.554C17 6.57 17 8.212 17 11.5v1c0 3.287 0 4.931 -.908 6.038a4,4 0 0 1 -.554,.554C14.43 20 12.788 20 9.5 20c-3.287 0 -4.931 0 -6.038 -.908a4,4 0 0 1 -.554,-.554C2 17.43 2 15.788 2 12.5z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val PaletteLinear: ImageVector by lazy {
        build("solar_palette_linear",
            Spec("M2 6c0 -1.4 0 -2.1 .272 -2.635a2.5,2.5 0 0 1 1.093,-1.093C3.9 2 4.6 2 6 2s2.1 0 2.635 .272a2.5,2.5 0 0 1 1.093,1.093C10 3.9 10 4.6 10 6v12c0 1.4 0 2.1 -.272 2.635a2.5,2.5 0 0 1 -1.093,1.092C8.1 22 7.4 22 6 22s-2.1 0 -2.635 -.273a2.5,2.5 0 0 1 -1.093,-1.092C2 20.1 2 19.4 2 18z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M7 19H5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m13.314 4.929l-2.142 2.142c-.578 .578 -.867 .867 -1.02 1.235C10 8.673 10 9.082 10 9.9v9.656l8.97 -8.97c.99 -.99 1.486 -1.485 1.671 -2.056a2.5,2.5 0 0 0 0,-1.545c-.185 -.57 -.68 -1.066 -1.67 -2.056s-1.486 -1.485 -2.056 -1.67a2.5,2.5 0 0 0 -1.545,0c-.571 .185 -1.066 .68 -2.056 1.67Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6 22h12c1.4 0 2.1 0 2.635 -.273a2.5,2.5 0 0 0 1.092,-1.092C22 20.1 22 19.4 22 18s0 -2.1 -.273 -2.635a2.5,2.5 0 0 0 -1.092,-1.092C20.1 14 19.4 14 18 14h-2.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val SpedometerMaxLinear: ImageVector by lazy {
        build("solar_spedometer_max_linear",
            Spec("M22 12c0 5.523 -4.477 10 -10 10S2 17.523 2 12S6.477 2 12 2s10 4.477 10 10Z", fill = false, strokeWidth = 1.55f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m19 19l-1.5 -1.5M19 5l-1.5 1.5M5 19l1.5 -1.5M5 5l1.5 1.5M2 12h2m16 0h2M12 4V2", fill = false, strokeWidth = 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M10.121 14.364a3,3 0 1 1 4.243,-4.243c.446 .446 .757 1.371 .971 2.346c.321 1.459 .482 2.188 -.099 2.77c-.58 .58 -1.31 .42 -2.769 .098c-.975 -.214 -1.9 -.525 -2.346 -.971Z", fill = false, strokeWidth = 1.55f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val MusicNotesLinear: ImageVector by lazy {
        build("solar_music_notes_linear",
            Spec("M12 19.5a2.5,2.5 0 1 1 -5,0a2.5,2.5 0 0 1 5,0Zm10 -2a2.5,2.5 0 1 1 -5,0a2.5,2.5 0 0 1 5,0Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m22 8l-10 4", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m14.456 5.158l.29 .692zm2 -.837l-.29 -.692zm4.652 -.98l-.416 .624zM12.75 19V8.847h-1.5V19zm10 -1.847V8.011h-1.5v9.143zM14.745 5.85l2 -.837l-.579 -1.384l-2 .837zm8.005 2.16c0 -1.333 .002 -2.42 -.12 -3.24c-.123 -.837 -.4 -1.583 -1.106 -2.054l-.832 1.249c.185 .123 .355 .353 .455 1.024c.101 .686 .103 1.638 .103 3.022zm-6.005 -2.997c1.276 -.534 2.156 -.9 2.828 -1.072c.657 -.167 .935 -.099 1.12 .024l.83 -1.249c-.707 -.47 -1.502 -.437 -2.32 -.228c-.805 .205 -1.806 .626 -3.037 1.141zM12.75 8.848c0 -.662 .001 -1.098 .037 -1.434c.035 -.317 .095 -.474 .172 -.59l-1.248 -.83c-.258 .387 -.366 .805 -.415 1.258c-.047 .436 -.046 .967 -.046 1.596zm1.416 -4.382c-.58 .243 -1.07 .447 -1.454 .659c-.4 .22 -.743 .48 -1.001 .868l1.248 .831c.077 -.115 .199 -.232 .478 -.386c.296 -.163 .698 -.333 1.308 -.588z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M7 11V2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M2,10.5 A2.5,2.5 0 1 0 7,10.5 A2.5,2.5 0 1 0 2,10.5 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M10 5c-1.243 0 -3 -.929 -3 -3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val SsdSquareLinear: ImageVector by lazy {
        build("solar_ssd_square_linear",
            Spec("M19 17v1m-2.5 -1v1M14 17v1m-2.5 -1v1", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m19 5.118l.72 -.21l-.002 -.007l-.003 -.009zm-14 0l-.715 -.226l-.003 .009l-.002 .008zM2.889 20.643l.433 -.612zm-.552 -.584l.634 -.4zm19.326 0l-.634 -.4zm-.552 .584l-.433 -.612zm0 -6.698l-.433 .612zm.552 .584l-.634 .4zm-18.774 -.584l.433 .612zm-.552 .584l.634 .4zM7.5 3.75h9v-1.5h-9zm9 0c.428 0 .753 .1 1.016 .305c.269 .21 .549 .59 .769 1.288l1.43 -.45c-.28 -.89 -.698 -1.57 -1.277 -2.021c-.587 -.457 -1.261 -.622 -1.938 -.622zm-9 -1.5c-.676 0 -1.351 .165 -1.938 .622c-.58 .451 -.997 1.13 -1.277 2.02l1.43 .45c.22 -.697 .5 -1.077 .77 -1.287c.262 -.205 .587 -.305 1.015 -.305zm10.78 3.076l2.851 9.839l1.44 -.418l-2.85 -9.838zm-14 -.417l-2.852 9.838l1.44 .418L5.72 5.326zm1.22 9.43h13v-1.5h-13zm13 5.911h-13v1.5h13zm-13 0c-.719 0 -1.198 -.001 -1.563 -.04c-.35 -.038 -.509 -.104 -.615 -.18l-.866 1.225c.398 .282 .842 .395 1.32 .446c.464 .05 1.038 .049 1.724 .049zm-4.25 -2.956c0 .729 0 1.329 .046 1.812c.047 .493 .15 .945 .407 1.353l1.268 -.8c-.08 -.126 -.145 -.313 -.182 -.697c-.038 -.394 -.039 -.91 -.039 -1.668zm2.072 2.737a1.3,1.3 0 0 1 -.35,-.372l-1.27 .8c.198 .313 .453 .584 .754 .796zm17.928 -2.737c0 .758 0 1.274 -.039 1.668c-.037 .384 -.103 .57 -.182 .697l1.268 .8c.258 -.408 .36 -.86 .407 -1.353c.047 -.483 .046 -1.083 .046 -1.812zM18.5 21.75c.686 0 1.26 .001 1.723 -.049c.479 -.052 .923 -.164 1.321 -.446l-.866 -1.224c-.106 .075 -.265 .141 -.615 .179c-.365 .039 -.844 .04 -1.563 .04zm2.529 -2.091a1.3,1.3 0 0 1 -.351,.372l.866 1.224c.3 -.212 .556 -.483 .753 -.796zm-2.529 -5.32c.719 0 1.198 0 1.563 .04c.35 .037 .509 .103 .615 .178l.866 -1.224c-.398 -.282 -.842 -.394 -1.32 -.446c-.464 -.05 -1.038 -.049 -1.724 -.049zm4.25 2.955c0 -.729 0 -1.329 -.046 -1.811c-.047 -.494 -.15 -.946 -.407 -1.354l-1.268 .8c.08 .127 .145 .313 .182 .697c.038 .394 .039 .91 .039 1.668zm-2.072 -2.737c.136 .097 .256 .223 .35 .373l1.27 -.8a2.8,2.8 0 0 0 -.754,-.797zM5.5 12.838c-.686 0 -1.26 0 -1.723 .05c-.479 .05 -.923 .163 -1.321 .445l.866 1.224c.106 -.075 .265 -.14 .615 -.178c.365 -.04 .844 -.04 1.563 -.04zm-2.75 4.456c0 -.758 0 -1.274 .039 -1.668c.037 -.384 .103 -.57 .182 -.696l-1.268 -.8c-.258 .407 -.36 .86 -.407 1.353c-.047 .482 -.046 1.082 -.046 1.811zm-.294 -3.961c-.3 .212 -.556 .484 -.753 .796l1.268 .8a1.3,1.3 0 0 1 .351,-.372z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val ArchiveLinear: ImageVector by lazy {
        build("solar_archive_linear",
            Spec("M9 12c0 -.466 0 -.699 .076 -.883a1,1 0 0 1 .541,-.54c.184 -.077 .417 -.077 .883 -.077h3c.466 0 .699 0 .883 .076a1,1 0 0 1 .54,.541c.077 .184 .077 .417 .077 .883s0 .699 -.076 .883a1,1 0 0 1 -.541,.54c-.184 .077 -.417 .077 -.883 .077h-3c-.466 0 -.699 0 -.883 -.076a1,1 0 0 1 -.54,-.541C9 12.699 9 12.466 9 12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M20.5 7v6c0 3.771 0 5.657 -1.172 6.828S16.271 21 12.5 21h-1c-3.771 0 -5.657 0 -6.828 -1.172S3.5 16.771 3.5 13V7", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M2 5c0 -.943 0 -1.414 .293 -1.707S3.057 3 4 3h16c.943 0 1.414 0 1.707 .293S22 4.057 22 5s0 1.414 -.293 1.707S20.943 7 20 7H4c-.943 0 -1.414 0 -1.707 -.293S2 5.943 2 5Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val MenuDotsCircleLinear: ImageVector by lazy {
        build("solar_menu_dots_circle_linear",
            Spec("M8 12h.009m3.996 0h.008m3.978 0H16", fill = false, strokeWidth = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val GlobalLinear: ImageVector by lazy {
        build("solar_global_linear",
            Spec("M22 12a10,10 0 1 1 -20.001,0A10,10 0 0 1 22,12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M16 12c0 1.313 -.104 2.614 -.305 3.827c-.2 1.213 -.495 2.315 -.867 3.244c-.371 .929 -.812 1.665 -1.297 2.168c-.486 .502 -1.006 .761 -1.531 .761s-1.045 -.259 -1.53 -.761c-.486 -.503 -.927 -1.24 -1.298 -2.168c-.372 -.929 -.667 -2.03 -.868 -3.244A23.6,23.6 0 0 1 8,12c0 -1.313 .103 -2.614 .304 -3.827s.496 -2.315 .868 -3.244c.371 -.929 .812 -1.665 1.297 -2.168C10.955 2.26 11.475 2 12 2s1.045 .259 1.53 .761c.486 .503 .927 1.24 1.298 2.168c.372 .929 .667 2.03 .867 3.244C15.897 9.386 16 10.687 16 12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M2 12h20", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    /**
     * The app's Settings glyph: two solid toggle bars, drawn on the same 24dp
     * grid and with the same outer silhouette as the old outlined switches.
     */
    val ToggleSwitchesLinear: ImageVector by lazy {
        build(
            "cosbeats_toggle_switches_linear",
            Spec("M6.5 4h11a3 3 0 0 1 0 6h-11a3 3 0 0 1 0-6Z", fill = true, strokeWidth = 1.6f),
            Spec("M6.5 14h11a3 3 0 0 1 0 6h-11a3 3 0 0 1 0-6Z", fill = true, strokeWidth = 1.6f),
        )
    }
    val SettingsLinear: ImageVector by lazy {
        build("solar_settings_linear",
            Spec("M9,12 A3,3 0 1 0 15,12 A3,3 0 1 0 9,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M13.765 2.152C13.398 2 12.932 2 12 2s-1.398 0 -1.765 .152a2,2 0 0 0 -1.083,1.083c-.092 .223 -.129 .484 -.143 .863a1.62,1.62 0 0 1 -.79,1.353a1.62,1.62 0 0 1 -1.567,.008c-.336 -.178 -.579 -.276 -.82 -.308a2,2 0 0 0 -1.478,.396C4.04 5.79 3.806 6.193 3.34 7s-.7 1.21 -.751 1.605a2,2 0 0 0 .396,1.479c.148 .192 .355 .353 .676 .555c.473 .297 .777 .803 .777 1.361s-.304 1.064 -.777 1.36c-.321 .203 -.529 .364 -.676 .556a2,2 0 0 0 -.396,1.479c.052 .394 .285 .798 .75 1.605c.467 .807 .7 1.21 1.015 1.453a2,2 0 0 0 1.479,.396c.24 -.032 .483 -.13 .819 -.308a1.62,1.62 0 0 1 1.567,.008c.483 .28 .77 .795 .79 1.353c.014 .38 .05 .64 .143 .863a2,2 0 0 0 1.083,1.083C10.602 22 11.068 22 12 22s1.398 0 1.765 -.152a2,2 0 0 0 1.083,-1.083c.092 -.223 .129 -.483 .143 -.863c.02 -.558 .307 -1.074 .79 -1.353a1.62,1.62 0 0 1 1.567,-.008c.336 .178 .579 .276 .819 .308a2,2 0 0 0 1.479,-.396c.315 -.242 .548 -.646 1.014 -1.453s.7 -1.21 .751 -1.605a2,2 0 0 0 -.396,-1.479c-.148 -.192 -.355 -.353 -.676 -.555A1.62,1.62 0 0 1 19.562,12c0 -.558 .304 -1.064 .777 -1.36c.321 -.203 .529 -.364 .676 -.556a2,2 0 0 0 .396,-1.479c-.052 -.394 -.285 -.798 -.75 -1.605c-.467 -.807 -.7 -1.21 -1.015 -1.453a2,2 0 0 0 -1.479,-.396c-.24 .032 -.483 .13 -.82 .308a1.62,1.62 0 0 1 -1.566,-.008a1.62,1.62 0 0 1 -.79,-1.353c-.014 -.38 -.05 -.64 -.143 -.863a2,2 0 0 0 -1.083,-1.083Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val CpuLinear: ImageVector by lazy {
        build("solar_cpu_linear",
            Spec("M7 10c0 -1.414 0 -2.121 .44 -2.56C7.878 7 8.585 7 10 7h4c1.414 0 2.121 0 2.56 .44c.44 .439 .44 1.146 .44 2.56v4c0 1.414 0 2.121 -.44 2.56c-.439 .44 -1.146 .44 -2.56 .44h-4c-1.414 0 -2.121 0 -2.56 -.44C7 16.122 7 15.415 7 14z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M4 12c0 -3.771 0 -5.657 1.172 -6.828S8.229 4 12 4s5.657 0 6.828 1.172S20 8.229 20 12s0 5.657 -1.172 6.828S15.771 20 12 20s-5.657 0 -6.828 -1.172S4 15.771 4 12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M4 12H2m20 0h-2M4 9H2m20 0h-2M4 15H2m20 0h-2m-8 5v2m0 -20v2M9 20v2M9 2v2m6 16v2m0 -20v2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val Server2Linear: ImageVector by lazy {
        build("solar_server_2_linear",
            Spec("M2 17c0 -1.886 0 -2.828 .586 -3.414S4.114 13 6 13h12c1.886 0 2.828 0 3.414 .586S22 15.114 22 17s0 2.828 -.586 3.414S19.886 21 18 21H6c-1.886 0 -2.828 0 -3.414 -.586S2 18.886 2 17ZM2 6c0 -1.886 0 -2.828 .586 -3.414S4.114 2 6 2h12c1.886 0 2.828 0 3.414 .586S22 4.114 22 6s0 2.828 -.586 3.414S19.886 10 18 10H6c-1.886 0 -2.828 0 -3.414 -.586S2 7.886 2 6Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M13.5 6H18M6 7V5m3 2V5m4.5 12H18M6 18v-2m3 2v-2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val StopwatchLinear: ImageVector by lazy {
        build("solar_stopwatch_linear",
            Spec("M21 13a9,9 0 1 1 -18,0a9,9 0 0 1 18,0Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 13V9", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
            Spec("M10 2h4", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val RunningLinear: ImageVector by lazy {
        build("solar_running_linear",
            Spec("M16,4.5 A2.5,2.5 0 1 0 21,4.5 A2.5,2.5 0 1 0 16,4.5 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m9 17l-1 1.2c-.738 .886 -1.107 1.328 -1.61 1.564S5.31 20 4.157 20H3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m5.436 8.82l-.37 -.652zm-1.807 .164a.75,.75 0 0 0 .742,1.304zm12.121 1.141l-.624 .416zm.063 .094l.624 -.417zm-4.844 -3.566l.077 -.746zm-.23 -.017l-.033 .75zm-.584 .037l-.103 -.743zM21 12.75a.75,.75 0 0 0 0,-1.5zM5.065 8.168l-1.436 .816l.742 1.304l1.435 -.816zm10.061 2.373l.063 .093l1.248 -.832l-.063 -.093zm-4.08 -4.634a5,5 0 0 0 -.273,-.02l-.066 1.498q.073 .003 .184 .014zm-5.24 3.565c2.319 -1.317 3.386 -1.909 4.451 -2.056l-.205 -1.486c-1.419 .196 -2.779 .983 -4.987 2.238zm13.335 3.278H21v-1.5h-1.86zm-8.368 -6.863a4,4 0 0 0 -.72,.043l.204 1.486c.178 -.024 .322 -.037 .45 -.03zm4.416 4.748a4.75,4.75 0 0 0 3.952,2.115v-1.5a3.25,3.25 0 0 1 -2.704,-1.448zm1.185 -.926c-1.177 -1.766 -2.945 -3.554 -5.328 -3.802L10.891 7.4c1.703 .177 3.134 1.49 4.235 3.142z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m14 8.5l-2.22 2.776c-.837 1.045 -1.255 1.568 -1.322 2.137a2,2 0 0 0 .118,.945c.204 .536 .737 .94 1.805 1.749c.813 .616 1.219 .923 1.495 1.326q.236 .347 .37 .744c.154 .462 .154 .972 .154 1.992V22", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val RadialBlurLinear: ImageVector by lazy {
        build("solar_radial_blur_linear",
            Spec("M3.34 17c2.761 4.783 8.877 6.421 13.66 3.66a9.96,9.96 0 0 0 4.197,-4.731a9.99,9.99 0 0 0 -.537,-8.93a9.99,9.99 0 0 0 -7.464,-4.928A9.96,9.96 0 0 0 7,3.339C2.217 6.101 .58 12.217 3.34 17Z", fill = false, strokeWidth = 1.55f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M15.5 14.25a1.25,1.25 0 1 1 -2.5,0a1.25,1.25 0 0 1 2.5,0Zm0 -4.5a1.25,1.25 0 1 1 -2.5,0a1.25,1.25 0 0 1 2.5,0Zm-4.5 4.5a1.25,1.25 0 1 1 -2.5,0a1.25,1.25 0 0 1 2.5,0Zm0 -4.5a1.25,1.25 0 1 1 -2.5,0a1.25,1.25 0 0 1 2.5,0Z", fill = false, strokeWidth = 1.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M15 18.25a.75,.75 0 1 1 -1.5,0a.75,.75 0 0 1 1.5,0m-4.5 0a.75,.75 0 1 1 -1.5,0a.75,.75 0 0 1 1.5,0", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M15 18.25a.75,.75 0 1 1 -1.5,0a.75,.75 0 0 1 1.5,0m0 -12.5a.75,.75 0 1 1 -1.5,0a.75,.75 0 0 1 1.5,0m-4.5 12.5a.75,.75 0 1 1 -1.5,0a.75,.75 0 0 1 1.5,0m0 -12.5a.75,.75 0 1 1 -1.5,0a.75,.75 0 0 1 1.5,0M18.25 9a.75,.75 0 1 1 0,1.5a.75,.75 0 0 1 0,-1.5M5.75 9a.75,.75 0 1 1 0,1.5a.75,.75 0 0 1 0,-1.5m12.5 4.5a.75,.75 0 1 1 0,1.5a.75,.75 0 0 1 0,-1.5m-12.5 0a.75,.75 0 1 1 0,1.5a.75,.75 0 0 1 0,-1.5", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val WaterdropLinear: ImageVector by lazy {
        build("solar_waterdrop_linear",
            Spec("M3 13.193C3 18.057 6.855 22 11.612 22h.777C17.145 22 21 18.057 21 13.193v-.265c0 -4.611 -2.729 -8.765 -6.903 -10.507a5.43,5.43 0 0 0 -4.194,0C5.73 4.163 3 8.317 3 12.928z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M7.615 10.724c.634 -2.006 2.016 -3.636 3.77 -4.448", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val Sun2Linear: ImageVector by lazy {
        build("solar_sun_2_linear",
            Spec("M7,12 A5,5 0 1 0 17,12 A5,5 0 1 0 7,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 2v2m0 16v2M4 12H2m20 0h-2m-.222 -7.777l-2.222 2.031M4.222 4.223l2.222 2.031m0 11.302l-2.222 2.222m15.556 -.001l-2.222 -2.222", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val FiltersLinear: ImageVector by lazy {
        build("solar_filters_linear",
            Spec("M18 8A6,6 0 1 1 6,8a6,6 0 0 1 12,0Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6.5 10.189a6,6 0 1 0 7.106,3.669", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 20.472a6,6 0 1 0 5.5,-10.283", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val TextLinear: ImageVector by lazy { build("solar_text_linear", Spec("M12 3H8c-1.886 0 -2.828 0 -3.414 .586S4 5.114 4 7v.95M12 3h4c1.886 0 2.828 0 3.414 .586S20 5.114 20 7v.95M12 3v18m-5 0h10", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val PenNewRoundLinear: ImageVector by lazy {
        build("solar_pen_new_round_linear",
            Spec("m16.652 3.455l.649 -.649A2.753,2.753 0 0 1 21.194,6.7l-.65 .649m-3.892 -3.893s.081 1.379 1.298 2.595c1.216 1.217 2.595 1.298 2.595 1.298m-3.893 -3.893L10.687 9.42c-.404 .404 -.606 .606 -.78 .829q-.308 .395 -.524 .848c-.121 .255 -.211 .526 -.392 1.068L8.412 13.9m12.133 -6.552l-5.965 5.965c-.404 .404 -.606 .606 -.829 .78a4.6,4.6 0 0 1 -.848,.524c-.255 .121 -.526 .211 -1.068 .392l-1.735 .579m0 0l-1.123 .374a.742,.742 0 0 1 -.939,-.94l.374 -1.122m1.688 1.688L8.412 13.9", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M22 12c0 5.523 -4.477 10 -10 10S2 17.523 2 12S6.477 2 12 2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val StopCircleLinear: ImageVector by lazy {
        build("solar_stop_circle_linear",
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M8 12c0 -1.886 0 -2.828 .586 -3.414S10.114 8 12 8s2.828 0 3.414 .586S16 10.114 16 12s0 2.828 -.586 3.414S13.886 16 12 16s-2.828 0 -3.414 -.586S8 13.886 8 12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val Dialog2Linear: ImageVector by lazy {
        build("solar_dialog_2_linear",
            Spec("m10.87 21.51l.645 .382zm.259 -.438l-.646 -.382zm-2.258 0l.646 -.382zm.26 .438l-.646 .382zm-6.827 -4.38l.693 -.286zm3.985 2.455l.024 -.75zm-1.82 -.29l-.287 .693zm13.226 -2.164l.693 .287zm-3.984 2.454l-.024 -.75zm1.82 -.29l.287 .693zM16.09 6.59l.392 -.639zm1.32 1.321l.64 -.392zM3.91 6.59l-.392 -.64zM2.59 7.91l-.64 -.392zm5.326 11.912l-.381 .646zm3.599 2.07l.26 -.438l-1.292 -.764l-.26 .438zm-3.29 -.438l.26 .438l1.291 -.764l-.26 -.438zm1.999 -.326a.25,.25 0 0 1 -.224,.122a.25,.25 0 0 1 -.224,-.122l-1.29 .764c.676 1.144 2.352 1.144 3.029 0zM8.8 6.75h2.4v-1.5H8.8zm8.45 6.05v.8h1.5v-.8zm-14.5 .8v-.8h-1.5v.8zm-1.5 0c0 .922 0 1.65 .04 2.24c.04 .596 .125 1.104 .322 1.578l1.385 -.574c-.108 -.261 -.175 -.587 -.21 -1.106c-.037 -.527 -.037 -1.196 -.037 -2.138zm5.063 5.235c-.792 -.025 -1.223 -.094 -1.557 -.232l-.574 1.385c.597 .248 1.255 .32 2.083 .347zm-4.701 -1.417a4.75,4.75 0 0 0 2.57,2.57l.574 -1.385a3.25,3.25 0 0 1 -1.759,-1.76zM17.25 13.6c0 .942 0 1.611 -.036 2.138c-.036 .52 -.103 .845 -.211 1.106l1.385 .574c.197 -.474 .281 -.982 .322 -1.578c.04 -.59 .04 -1.318 .04 -2.24zm-3.515 6.735c.828 -.027 1.486 -.1 2.083 -.347l-.574 -1.385c-.335 .138 -.765 .207 -1.557 .232zm3.268 -3.491a3.25,3.25 0 0 1 -1.76,1.759l.575 1.385a4.75,4.75 0 0 0 2.57,-2.57zM11.2 6.75c1.324 0 2.264 0 2.995 .07c.72 .069 1.16 .199 1.503 .409l.784 -1.279c-.619 -.38 -1.315 -.544 -2.145 -.623c-.818 -.078 -1.842 -.077 -3.137 -.077zm7.55 6.05c0 -1.295 0 -2.319 -.077 -3.137c-.079 -.83 -.244 -1.526 -.623 -2.145l-1.279 .784c.21 .343 .34 .783 .409 1.503c.07 .73 .07 1.671 .07 2.995zm-3.052 -5.571a3.25,3.25 0 0 1 1.073,1.073l1.279 -.784a4.75,4.75 0 0 0 -1.568,-1.568zM8.8 5.25c-1.295 0 -2.319 0 -3.137 .077c-.83 .079 -1.526 .244 -2.145 .623l.784 1.279c.343 -.21 .783 -.34 1.503 -.409c.73 -.07 1.671 -.07 2.995 -.07zM2.75 12.8c0 -1.324 0 -2.264 .07 -2.995c.069 -.72 .199 -1.16 .409 -1.503L1.95 7.518c-.38 .619 -.544 1.315 -.623 2.145c-.078 .818 -.077 1.842 -.077 3.137zm.768 -6.85A4.75,4.75 0 0 0 1.95,7.518l1.279 .784a3.25,3.25 0 0 1 1.073,-1.073zm5.999 14.74c-.201 -.34 -.377 -.638 -.548 -.874a2.2,2.2 0 0 0 -.67,-.64l-.764 1.292c.046 .027 .11 .077 .22 .23c.12 .165 .256 .393 .47 .756zm-3.252 -.355c.446 .014 .73 .024 .947 .05c.204 .025 .281 .058 .323 .083l.763 -1.291c-.29 -.171 -.594 -.243 -.905 -.28c-.298 -.037 -.661 -.048 -1.08 -.062zm5.51 1.119c.214 -.363 .35 -.591 .47 -.756c.11 -.153 .174 -.203 .22 -.23l-.763 -1.291a2.2,2.2 0 0 0 -.67,.64c-.172 .235 -.348 .534 -.549 .873zm1.912 -2.619c-.419 .014 -.782 .025 -1.08 .061c-.31 .038 -.616 .11 -.905 .28l.763 1.292c.042 -.025 .119 -.058 .323 -.083c.216 -.026 .501 -.036 .947 -.05z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m21.715 12.435l.692 .287zm-2.03 2.03l.287 .693zm.524 -11.912l-.392 .64zm1.238 1.238l.64 -.392zM8.791 2.553l-.392 -.64zM7.553 3.79l-.64 -.392zm5.822 -1.041h2.25v-1.5h-2.25zm7.875 5.625v.75h1.5v-.75zm0 .75c0 .884 0 1.51 -.034 2c-.033 .486 -.096 .785 -.194 1.023l1.385 .574c.187 -.451 .267 -.933 .305 -1.494c.038 -.554 .038 -1.24 .038 -2.103zm-.228 3.023a3,3 0 0 1 -1.624,1.624l.574 1.386a4.5,4.5 0 0 0 2.435,-2.436zM15.625 2.75c1.242 0 2.12 0 2.804 .066c.671 .064 1.075 .184 1.388 .376l.784 -1.279c-.588 -.36 -1.249 -.516 -2.03 -.59c-.77 -.074 -1.733 -.073 -2.946 -.073zm7.125 5.625c0 -1.213 0 -2.175 -.073 -2.946c-.074 -.781 -.23 -1.442 -.59 -2.03l-1.28 .784c.193 .313 .313 .717 .377 1.388c.065 .683 .066 1.562 .066 2.804zm-2.933 -5.183a3,3 0 0 1 .99,.99l1.28 -.783A4.5,4.5 0 0 0 20.6,1.913zM13.375 1.25c-1.213 0 -2.175 0 -2.946 .072c-.781 .075 -1.442 .23 -2.03 .591l.783 1.28c.314 -.193 .718 -.313 1.39 -.377c.682 -.065 1.56 -.066 2.803 -.066zm-4.976 .663A4.5,4.5 0 0 0 6.913,3.4l1.279 .784a3,3 0 0 1 .99,-.99zM7.782 6.04c.05 -.96 .175 -1.473 .41 -1.856L6.913 3.4c-.437 .713 -.576 1.538 -.629 2.562zm10.243 9.446c.767 -.026 1.384 -.094 1.947 -.327l-.574 -1.386c-.302 .125 -.694 .19 -1.423 .214z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6.51 13h.008M10 13h.009m3.482 0h.009", fill = false, strokeWidth = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val NotesLinear: ImageVector by lazy {
        build("solar_notes_linear",
            Spec("m20.312 12.647l.517 -1.932c.604 -2.255 .907 -3.382 .68 -4.358a4,4 0 0 0 -1.162,-2.011c-.731 -.685 -1.859 -.987 -4.114 -1.591c-2.255 -.605 -3.383 -.907 -4.358 -.68a4,4 0 0 0 -2.011,1.162c-.587 .626 -.893 1.543 -1.348 3.209l-.244 .905l-.517 1.932c-.605 2.255 -.907 3.382 -.68 4.358a4,4 0 0 0 1.162,2.011c.731 .685 1.859 .987 4.114 1.592c2.032 .544 3.149 .843 4.064 .73q.15 -.019 .294 -.052a4,4 0 0 0 2.011,-1.16c.685 -.732 .987 -1.86 1.592 -4.115Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M16.415 17.974a4,4 0 0 1 -1.068,1.678c-.731 .685 -1.859 .987 -4.114 1.591s-3.383 .907 -4.358 .679a4,4 0 0 1 -2.011,-1.161c-.685 -.731 -.988 -1.859 -1.592 -4.114l-.517 -1.932c-.605 -2.255 -.907 -3.383 -.68 -4.358a4,4 0 0 1 1.162,-2.011c.731 -.685 1.859 -.987 4.114 -1.592q.638 -.172 1.165 -.309", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m11.777 10l4.83 1.294M11 12.898l2.898 .776", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val KeyLinear: ImageVector by lazy {
        build("solar_key_linear",
            Spec("M15.68 14.587c3.49 0 6.32 -2.818 6.32 -6.294S19.17 2 15.68 2S9.363 4.818 9.363 8.293c0 1.61 .734 2.781 .734 2.781l-7.642 7.61c-.343 .342 -.823 1.23 0 2.05l.882 .878c.343 .293 1.205 .703 1.91 0l1.03 -1.024c1.028 1.024 2.204 .439 2.645 -.147c.734 -1.024 -.147 -2.049 -.147 -2.049l.294 -.293c1.41 1.406 2.645 .586 3.086 0c.735 -1.024 0 -2.049 0 -2.049c-.294 -.585 -.882 -.585 -.147 -1.317l.882 -.878c.705 .585 2.155 .732 2.792 .732Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Round, evenOdd = false),
            Spec("M17.885 8.294a2.2,2.2 0 0 1 -2.204,2.195a2.2,2.2 0 0 1 -2.204,-2.195a2.2,2.2 0 0 1 2.204,-2.196a2.2,2.2 0 0 1 2.204,2.196Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val LockKeyholeLinear: ImageVector by lazy {
        build("solar_lock_keyhole_linear",
            Spec("M2 16c0 -2.828 0 -4.243 .879 -5.121C3.757 10 5.172 10 8 10h8c2.828 0 4.243 0 5.121 .879C22 11.757 22 13.172 22 16s0 4.243 -.879 5.121C20.243 22 18.828 22 16 22H8c-2.828 0 -4.243 0 -5.121 -.879C2 20.243 2 18.828 2 16Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M10,16 A2,2 0 1 0 14,16 A2,2 0 1 0 10,16 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6 10V8a6,6 0 1 1 12,0v2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val LockKeyholeUnlockedLinear: ImageVector by lazy {
        build("solar_lock_keyhole_unlocked_linear",
            Spec("M2 16c0 -2.828 0 -4.243 .879 -5.121C3.757 10 5.172 10 8 10h8c2.828 0 4.243 0 5.121 .879C22 11.757 22 13.172 22 16s0 4.243 -.879 5.121C20.243 22 18.828 22 16 22H8c-2.828 0 -4.243 0 -5.121 -.879C2 20.243 2 18.828 2 16Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M10,16 A2,2 0 1 0 14,16 A2,2 0 1 0 10,16 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6 10V8a6,6 0 0 1 11.811,-1.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val CloudLinear: ImageVector by lazy { build("solar_cloud_linear", Spec("M14.381 9.027a5.8,5.8 0 0 1 1.905,-.321c.654 0 1.283 .109 1.87 .309m-11.04 2.594a4.4,4.4 0 0 0 -.83,-.08C3.919 11.53 2 13.426 2 15.765S3.919 20 6.286 20h10C19.442 20 22 17.472 22 14.353c0 -2.472 -1.607 -4.573 -3.845 -5.338M7.116 11.609a5.6,5.6 0 0 1 -.354,-1.962C6.762 6.528 9.32 4 12.476 4c2.94 0 5.361 2.194 5.68 5.015m-11.04 2.594a4.3,4.3 0 0 1 1.55,.634", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false)) }
    val CloudCheckLinear: ImageVector by lazy {
        build("solar_cloud_check_linear",
            Spec("M6.286 19C3.919 19 2 17.104 2 14.765s1.919 -4.236 4.286 -4.236q.427 .001 .83 .08m7.265 -2.582a5.8,5.8 0 0 1 1.905,-.321c.654 0 1.283 .109 1.87 .309m-11.04 2.594a5.6,5.6 0 0 1 -.354,-1.962C6.762 5.528 9.32 3 12.476 3c2.94 0 5.361 2.194 5.68 5.015m-11.04 2.594a4.3,4.3 0 0 1 1.55,.634m9.49 -3.228C20.392 8.78 22 10.881 22 13.353c0 2.707 -1.927 4.97 -4.5 5.52", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m10 19.8l1.143 1.2L14 18", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val CloudCrossLinear: ImageVector by lazy { build("solar_cloud_cross_linear", Spec("M6.286 19C3.919 19 2 17.104 2 14.765s1.919 -4.236 4.286 -4.236q.427 .001 .83 .08m7.265 -2.582a5.8,5.8 0 0 1 1.905,-.321c.654 0 1.283 .109 1.87 .309m-11.04 2.594a5.6,5.6 0 0 1 -.354,-1.962C6.762 5.528 9.32 3 12.476 3c2.94 0 5.361 2.194 5.68 5.015m-11.04 2.594a4.3,4.3 0 0 1 1.55,.634m9.49 -3.228C20.392 8.78 22 10.881 22 13.353c0 2.707 -1.927 4.97 -4.5 5.52m-4 -1.373L12 19m0 0l-1.5 1.5M12 19l-1.5 -1.5M12 19l1.5 1.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false)) }
    val ChartLinear: ImageVector by lazy {
        build("solar_chart_linear",
            Spec("M22 22H2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M21 22v-7.5a1.5,1.5 0 0 0 -1.5,-1.5h-3a1.5,1.5 0 0 0 -1.5,1.5V22m0 0V5c0 -1.414 0 -2.121 -.44 -2.56C14.122 2 13.415 2 12 2s-2.121 0 -2.56 .44C9 2.878 9 3.585 9 5v17m0 0V9.5A1.5,1.5 0 0 0 7.5,8h-3A1.5,1.5 0 0 0 3,9.5V22", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val GraphUpLinear: ImageVector by lazy {
        build("solar_graph_up_linear",
            Spec("M2 12c0 -4.714 0 -7.071 1.464 -8.536C4.93 2 7.286 2 12 2s7.071 0 8.535 1.464C22 4.93 22 7.286 22 12s0 7.071 -1.465 8.535C19.072 22 16.714 22 12 22s-7.071 0 -8.536 -1.465C2 19.072 2 16.714 2 12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m7 14l2.293 -2.293a1,1 0 0 1 1.414,0l1.586 1.586a1,1 0 0 0 1.414,0L17 10m0 0v2.5m0 -2.5h-2.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val CursorLinear: ImageVector by lazy { build("solar_cursor_linear", Spec("m16.574 19.2l-3.938 -3.938l-1.203 1.202c-1.23 1.232 -1.846 1.847 -2.508 1.702s-.963 -.963 -1.565 -2.596l-2.007 -5.45C4.152 6.861 3.55 5.232 4.39 4.392s2.47 -.24 5.73 .962l5.45 2.006c1.633 .602 2.45 .903 2.596 1.565s-.47 1.277 -1.702 2.508l-1.202 1.203l3.938 3.938c.408 .408 .612 .612 .706 .84c.125 .303 .125 .643 0 .947c-.094 .227 -.298 .431 -.706 .839s-.612 .612 -.84 .706a1.24,1.24 0 0 1 -.947,0c-.227 -.094 -.43 -.298 -.839 -.706", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val BugLinear: ImageVector by lazy {
        build("solar_bug_linear",
            Spec("M19 15v-3.062A3.94,3.94 0 0 0 15.063,8H8.936A3.94,3.94 0 0 0 5,11.938V15a7,7 0 1 0 14,0Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M16.5 8.5v-1a4.5,4.5 0 1 0 -9,0v1", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M19 14h3M5 14H2M14.5 3.5L17 2M9.5 3.5L7 2m13.5 18l-2 -.8m2 -11.2l-2 .8M3.5 20l2 -.8M3.5 8l2 .8M12 21.5V15", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val EyeClosedLinear: ImageVector by lazy { build("solar_eye_closed_linear", Spec("M2.69 6.705a.75,.75 0 0 0 -1.38,.59zm12.897 6.624l-.274 -.698zm-6.546 .409a.75,.75 0 1 0 -1.257,-.818zm-2.67 1.353a.75,.75 0 1 0 1.258,.818zM22.69 7.295a.75,.75 0 0 0 -1.378,-.59zM19 11.13l-.513 -.547zm.97 2.03a.75,.75 0 1 0 1.06,-1.06zm-8.72 3.34a.75,.75 0 0 0 1.5,0zm5.121 -.591a.75,.75 0 1 0 1.258,-.818zm-10.84 -4.25A.75,.75 0 0 0 4.47,10.6zm-2.561 .44a.75,.75 0 0 0 1.06,1.06zM12 13.25c-3.224 0 -5.539 -1.605 -7.075 -3.26a13.6,13.6 0 0 1 -1.702,-2.28a12,12 0 0 1 -.507,-.946l-.022 -.049l-.004 -.01l-.001 -.001L2 7l-.69 .296h.001l.001 .003l.003 .006l.04 .088q.039 .088 .117 .243c.103 .206 .256 .496 .462 .841c.41 .69 1.035 1.61 1.891 2.533C5.54 12.855 8.224 14.75 12 14.75zm3.313 -.62c-.97 .383 -2.071 .62 -3.313 .62v1.5c1.438 0 2.725 -.276 3.862 -.723zm-7.529 .29l-1.413 2.17l1.258 .818l1.412 -2.171zM22 7l-.69 -.296h.001v.002l-.007 .013l-.028 .062a12,12 0 0 1 -.64,1.162a13.3,13.3 0 0 1 -2.15,2.639l1.027 1.094a14.8,14.8 0 0 0 3.122,-4.26l.039 -.085l.01 -.024l.004 -.007v-.003h.001v-.001zm-3.513 3.582c-.86 .806 -1.913 1.552 -3.174 2.049l.549 1.396c1.473 -.58 2.685 -1.444 3.651 -2.351zm-.017 1.077l1.5 1.5l1.06 -1.06l-1.5 -1.5zM11.25 14v2.5h1.5V14zm3.709 -.262l1.412 2.171l1.258 -.818l-1.413 -2.171zm-10.49 -3.14l-1.5 1.5L4.03 13.16l1.5 -1.5z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val SlashCircleLinear: ImageVector by lazy {
        build("solar_slash_circle_linear",
            Spec("M13.294 7.17L12 12l-1.294 4.83", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val BoltLinear: ImageVector by lazy { build("solar_bolt_linear", Spec("m5.67 9.914l3.062 -4.143c1.979 -2.678 2.969 -4.017 3.892 -3.734s.923 1.925 .923 5.21v.31c0 1.185 0 1.777 .379 2.148l.02 .02c.387 .363 1.003 .363 2.236 .363c2.22 0 3.329 0 3.704 .673l.018 .034c.354 .683 -.289 1.553 -1.574 3.29l-3.062 4.144c-1.98 2.678 -2.969 4.017 -3.892 3.734s-.923 -1.925 -.923 -5.21v-.31c0 -1.185 0 -1.777 -.379 -2.148l-.02 -.02c-.387 -.363 -1.003 -.363 -2.236 -.363c-2.22 0 -3.329 0 -3.703 -.673l-.019 -.034c-.354 -.683 .289 -1.552 1.574 -3.29Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val DumbbellLargeLinear: ImageVector by lazy { build("solar_dumbbell_large_linear", Spec("m3.924 18.607l.53 -.53zm1.469 1.469l-.53 .53zm3.67 0l-.53 .53zm.735 .734l.53 -.53zm4.807 -1.433l-.724 -.194zm0 -.806l-.724 .194zm-2.569 3.376l-.194 -.724zm-.806 0l.194 -.724zm-9.177 -9.983l.725 .194zm1.137 2.238l-.53 .53zM2.053 12.77l-.724 .194zm2.57 -3.375l.194 .724zm.806 0l.194 -.725zm14.647 -.332l-.53 .53zm.734 .735l.53 -.53zm-1.433 4.807l-.194 -.724zm-.806 0l.194 -.724zm3.376 -2.569l-.724 -.194zm0 -.806l-.724 .194zm-9.983 -9.177l-.194 -.724zm2.238 1.137l-.53 .53zM12.77 2.053l-.194 .725zm-3.375 2.57l-.725 -.195zm0 .806l.724 -.194zm-2.37 11.547a.75,.75 0 0 1 -1.061,1.06zm11.01 -11.012a.75,.75 0 1 1 -1.06,1.06zm-6.403 1.998l.53 -.53zM4.455 18.077l1.468 1.468l-1.06 1.06l-1.469 -1.467zm15.09 -12.154l-1.468 -1.468l1.06 -1.06l1.469 1.467zm0 1.876c.361 -.361 .578 -.58 .713 -.757a.8,.8 0 0 0 .099,-.156c.008 -.02 .007 -.024 .007 -.025h1.5c0 .445 -.19 .797 -.413 1.09c-.211 .277 -.514 .578 -.845 .909zm1.06 -2.937c.332 .331 .635 .632 .846 .908c.223 .294 .413 .646 .413 1.091h-1.5s0 -.005 -.007 -.025a.8,.8 0 0 0 -.099,-.156c-.135 -.177 -.352 -.396 -.713 -.757zM5.924 19.545c.361 .361 .58 .578 .757 .713a.8,.8 0 0 0 .156,.099c.02 .008 .024 .007 .025 .007v1.5c-.445 0 -.797 -.19 -1.09 -.413c-.277 -.211 -.578 -.514 -.909 -.845zm2.937 1.06c-.331 .332 -.632 .635 -.908 .846c-.294 .223 -.646 .413 -1.091 .413v-1.5s.005 0 .025 -.007a.8,.8 0 0 0 .156,-.099c.177 -.135 .396 -.352 .757 -.713zm-4.405 -4.404c-.361 .361 -.578 .58 -.713 .757a.8,.8 0 0 0 -.099,.156c-.008 .02 -.007 .024 -.007 .025h-1.5c0 -.445 .19 -.797 .413 -1.09c.211 -.277 .514 -.577 .845 -.909zm-1.06 2.937c-.332 -.332 -.635 -.632 -.846 -.908c-.223 -.294 -.413 -.646 -.413 -1.091h1.5s0 .005 .007 .025a1,1 0 0 0 .099,.156c.135 .177 .352 .396 .713 .757zM15.14 3.394c.332 -.331 .632 -.634 .908 -.845c.294 -.223 .646 -.413 1.091 -.413v1.5s-.005 0 -.025 .007a.8,.8 0 0 0 -.156,.099c-.177 .135 -.396 .352 -.757 .713zm2.937 1.06c-.361 -.36 -.58 -.577 -.757 -.712a.8,.8 0 0 0 -.156,-.099c-.02 -.008 -.024 -.007 -.025 -.007v-1.5c.445 0 .797 .19 1.09 .413c.277 .211 .578 .514 .909 .845zM9.594 19.546l.734 .734l-1.06 1.061l-.735 -.734zm3.344 .734c.353 -.352 .581 -.582 .74 -.772c.151 -.182 .189 -.27 .203 -.324l1.449 .389c-.094 .35 -.282 .634 -.5 .896c-.212 .254 -.498 .539 -.831 .872zm1.06 -3.67c.334 .333 .62 .618 .832 .872c.218 .262 .406 .546 .5 .896l-1.449 .388c-.014 -.053 -.052 -.142 -.203 -.323c-.159 -.19 -.387 -.42 -.74 -.773zm-.117 2.574a.8,.8 0 0 0 0,-.418l1.449 -.388c.105 .391 .105 .803 0 1.195zM14 21.34c-.334 .333 -.619 .62 -.873 .831c-.262 .219 -.546 .407 -.896 .5l-.388 -1.448c.053 -.015 .142 -.052 .324 -.204c.19 -.158 .42 -.387 .772 -.74zm-3.671 -1.06c.353 .352 .582 .58 .772 .74c.182 .15 .271 .188 .324 .203l-.388 1.448c-.35 -.093 -.634 -.281 -.896 -.5c-.255 -.212 -.54 -.498 -.873 -.831zm1.902 2.391a2.3,2.3 0 0 1 -1.194,0l.388 -1.448a.8,.8 0 0 0 .418,0zM3.72 11.062a13,13 0 0 0 -.74,.772c-.15 .182 -.188 .271 -.202 .324l-1.45 -.388c.094 -.35 .282 -.634 .5 -.896c.213 -.254 .499 -.54 .832 -.873zm-1.06 3.67c-.333 -.333 -.62 -.617 -.831 -.872c-.219 -.262 -.407 -.546 -.5 -.896l1.449 -.388c.014 .053 .051 .142 .203 .324c.158 .19 .387 .42 .74 .772zm.118 -2.574a.8,.8 0 0 0 0,.418l-1.45 .388a2.3,2.3 0 0 1 0,-1.194zm-.118 -2.157c.333 -.333 .618 -.619 .872 -.83c.262 -.22 .546 -.407 .896 -.5l.389 1.448c-.053 .014 -.142 .052 -.324 .203c-.19 .159 -.42 .387 -.772 .74zm3.67 1.061a13,13 0 0 0 -.772,-.74c-.181 -.151 -.27 -.189 -.323 -.203l.388 -1.449c.35 .094 .634 .282 .896 .5c.254 .212 .539 .498 .872 .831zM4.429 8.67a2.3,2.3 0 0 1 1.195,0l-.388 1.449a.8,.8 0 0 0 -.418,0zm16.178 -.137l.734 .734l-1.06 1.06l-.735 -.733zM21.34 14c-.333 .333 -.618 .619 -.872 .83c-.262 .22 -.546 .407 -.896 .5l-.389 -1.448c.053 -.014 .142 -.052 .324 -.203c.19 -.159 .42 -.387 .772 -.74zm-3.67 -1.061c.352 .353 .582 .581 .772 .74c.181 .151 .27 .189 .323 .203l-.388 1.449c-.35 -.094 -.634 -.282 -.896 -.5c-.254 -.212 -.539 -.498 -.872 -.831zm1.901 2.392a2.3,2.3 0 0 1 -1.194,0l.388 -1.449a.8,.8 0 0 0 .418,0zm.708 -2.392c.353 -.353 .582 -.583 .74 -.772c.152 -.182 .19 -.271 .204 -.324l1.448 .388c-.093 .35 -.281 .634 -.5 .896c-.212 .254 -.498 .54 -.831 .873zm1.061 -3.67c.333 .333 .62 .617 .831 .872c.219 .262 .407 .546 .5 .896l-1.448 .388c-.015 -.053 -.052 -.142 -.204 -.324c-.158 -.19 -.387 -.42 -.74 -.772zm-.117 2.574a.8,.8 0 0 0 0,-.418l1.448 -.388c.105 .391 .105 .803 0 1.194zM10 2.66c.334 -.333 .619 -.62 .873 -.831c.262 -.219 .546 -.407 .896 -.5l.388 1.449c-.053 .014 -.142 .051 -.324 .203c-.19 .158 -.42 .387 -.772 .74zm3.671 1.06a13,13 0 0 0 -.772,-.74c-.182 -.15 -.271 -.188 -.324 -.202l.388 -1.45c.35 .094 .634 .282 .896 .5c.255 .213 .54 .499 .873 .832zM11.77 1.33a2.3,2.3 0 0 1 1.194,0l-.388 1.449a.8,.8 0 0 0 -.418,0zm-.708 2.392c-.353 .352 -.581 .582 -.74 .772c-.151 .182 -.189 .27 -.203 .324l-1.449 -.39c.094 -.35 .282 -.634 .5 -.896c.212 -.254 .498 -.539 .831 -.872zm-1.06 3.67c-.334 -.333 -.62 -.618 -.832 -.872c-.218 -.262 -.406 -.546 -.5 -.896l1.449 -.388c.014 .053 .052 .142 .203 .323c.159 .19 .387 .42 .74 .773zm.117 -2.574a.8,.8 0 0 0 0,.418l-1.449 .388a2.3,2.3 0 0 1 0,-1.195zM3.72 13.672l3.303 3.304l-1.06 1.06l-3.304 -3.303zM14.733 2.66l3.303 3.304l-1.06 1.06l-3.304 -3.303zm-1.795 15.01l-1.101 -1.102l1.06 -1.06l1.102 1.1zm-1.101 -2.163l3.67 -3.67l1.061 1.06l-3.67 3.671zM16.609 14l-1.102 -1.102l1.061 -1.06l1.101 1.101zm-4.772 2.57l-4.405 -4.406l1.06 -1.06l4.405 4.405zm-4.405 -4.406L6.33 11.062l1.06 -1.06l1.102 1.1zm4.731 -3.67l-3.67 3.67l-1.061 -1.06l3.67 -3.671zm3.345 4.404l-4.405 -4.404l1.06 -1.061l4.405 4.405zm-4.405 -4.404L10 7.39l1.061 -1.06l1.101 1.1zm8.442 1.1a1.27,1.27 0 0 1 0,-1.794l1.06 1.06a.23,.23 0 0 0 0,-.326zM8.533 20.607c.09 .09 .236 .09 .327 0l-1.061 -1.06a1.27,1.27 0 0 1 1.795,0z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val MeditationRoundLinear: ImageVector by lazy {
        build("solar_meditation_round_linear",
            Spec("M14.5 4.5a2.5,2.5 0 1 1 -5,0a2.5,2.5 0 0 1 5,0Z", fill = false, strokeWidth = 1.55f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m21 17l-1.158 -.39a2.7,2.7 0 0 1 -.642,-.317l-.101 -.069A2.5,2.5 0 0 1 18,14.15c0 -2.437 -1.744 -4.517 -4.123 -4.918l-.89 -.15C12.5 9 11.5 9 11.013 9.082l-.891 .15C7.743 9.633 6 11.713 6 14.15a2.5,2.5 0 0 1 -1.099,2.074l-.1 .069q-.301 .201 -.643 .317L3 17", fill = false, strokeWidth = 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
            Spec("m9.5 16l-.925 1.233c-.147 .196 -.22 .295 -.304 .381a2,2 0 0 1 -.732,.486c-.112 .043 -.23 .073 -.47 .133l-1.793 .448A1.685,1.685 0 0 0 5.685,22h.683c1.709 0 3.37 -.554 4.737 -1.579L13 19m1.5 -3l.727 .969c.343 .458 .515 .687 .738 .856q.1 .076 .21 .14c.242 .14 .52 .209 1.075 .348l1.474 .368A1.685,1.685 0 0 1 18.315,22h-.937c-.563 0 -.844 0 -1.123 -.016a10,10 0 0 1 -2.425,-.44c-.267 -.083 -.53 -.181 -1.056 -.379L11 20.5", fill = false, strokeWidth = 1.55f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val AtomLinear: ImageVector by lazy {
        build("solar_atom_linear",
            Spec("M20.942 3.058c2.47 2.469 .468 8.474 -4.47 13.413c-4.94 4.939 -10.945 6.94 -13.414 4.471c-2.47 -2.47 -.468 -8.474 4.471 -13.413S18.473 .589 20.942 3.058Zm-17.884 0c-2.47 2.47 -.468 8.475 4.47 13.413c4.94 4.939 10.945 6.94 13.414 4.471c2.47 -2.469 .468 -8.474 -4.471 -13.413S5.527 .589 3.058 3.058Z", fill = false, strokeWidth = 1.55f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M14.5 12a2.5,2.5 0 1 1 -5,0a2.5,2.5 0 0 1 5,0Z", fill = false, strokeWidth = 1.55f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val SmileCircleLinear: ImageVector by lazy {
        build("solar_smile_circle_linear",
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M9 16c.85 .63 1.885 1 3 1s2.15 -.37 3 -1", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M16 10.5c0 .828 -.448 1.5 -1 1.5s-1 -.672 -1 -1.5s.448 -1.5 1 -1.5s1 .672 1 1.5", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M8,10.5 A1,1.5 0 1 0 10,10.5 A1,1.5 0 1 0 8,10.5 Z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val AddFolderLinear: ImageVector by lazy {
        build("solar_add_folder_linear",
            Spec("M10 14h2m0 0h2m-2 0v2m0 -2v-2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M2 6.95c0 -.883 0 -1.324 .07 -1.692A4,4 0 0 1 5.257,2.07C5.626 2 6.068 2 6.95 2c.386 0 .58 0 .766 .017a4,4 0 0 1 2.18,.904c.144 .119 .28 .255 .554 .529L11 4c.816 .816 1.224 1.224 1.712 1.495a4,4 0 0 0 .848,.352C14.098 6 14.675 6 15.828 6h.374c2.632 0 3.949 0 4.804 .77q.119 .105 .224 .224c.77 .855 .77 2.172 .77 4.804V14c0 3.771 0 5.657 -1.172 6.828S17.771 22 14 22h-4c-3.771 0 -5.657 0 -6.828 -1.172S2 17.771 2 14z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val ListCrossMinimalLinear: ImageVector by lazy {
        build("solar_list_cross_minimalistic_linear",
            Spec("M20 6H3m8 5H3m8 5H3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m15 16l5 -5m0 5l-5 -5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val VinylRecordLinear: ImageVector by lazy {
        build("solar_vinyl_record_linear",
            Spec("M9,12 A3,3 0 1 0 15,12 A3,3 0 1 0 9,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M4.929 19.071c3.905 3.905 10.237 3.905 14.142 0s3.905 -10.237 0 -14.142s-10.237 -3.905 -14.142 0s-3.905 10.237 0 14.142Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M7.404 16.597a6.5,6.5 0 0 1 0,-9.193m9.192 0a6.5,6.5 0 0 1 0,9.193", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val Microphone2Linear: ImageVector by lazy {
        build("solar_microphone_2_linear",
            Spec("M7 8a5,5 0 0 1 10,0v3a5,5 0 0 1 -10,0z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M13.5 8H17m-3.5 3H17M7 8h2m-2 3h2m11 -1v1a8,8 0 1 1 -16,0v-1m8 9v3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val RadioLinear: ImageVector by lazy {
        build("solar_radio_linear",
            Spec("M2 14c0 -3.771 0 -5.657 1.172 -6.828S6.229 6 10 6h4c3.771 0 5.657 0 6.828 1.172S22 10.229 22 14s0 5.657 -1.172 6.828S17.771 22 14 22h-4c-3.771 0 -5.657 0 -6.828 -1.172S2 17.771 2 14Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M5 11a2,2 0 0 1 2,-2h10a2,2 0 1 1 0,4H7a2,2 0 0 1 -2,-2Zm4 6a1.5,1.5 0 1 1 -3,0a1.5,1.5 0 0 1 3,0Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M15 11.5V13m-2 4h5M6.5 6L15 2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val ListUpMinimalLinear: ImageVector by lazy {
        build("solar_list_up_minimalistic_linear",
            Spec("M20 6H3m17 5H3m8 5H3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m14 18l3.5 -3l3.5 3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val ListDownMinimalLinear: ImageVector by lazy {
        build("solar_list_down_minimalistic_linear",
            Spec("M20 6H3m17 5H3m7 5H3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m14 15l3.5 3l3.5 -3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val SortVerticalLinear: ImageVector by lazy { build("solar_sort_vertical_linear", Spec("M16 18V6m0 0l4 4.125M16 6l-4 4.125M8 6v12m0 0l4 -4.125M8 18l-4 -4.125", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val HamburgerMenuLinear: ImageVector by lazy { build("solar_hamburger_menu_linear", Spec("M20 7H4m16 5H4m16 5H4", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false)) }
    val PinLinear: ImageVector by lazy { build("solar_pin_linear", Spec("m15.99 4.95l.53 -.53zm3.082 3.086l-.531 .53zM8.738 19.429l-.53 .53zm-4.116 -4.12l.53 -.53zm12.945 -.315l-.264 -.702zm-1.917 .72l.264 .703zM8.332 8.383l-.704 -.258zm.695 -1.896l.704 .258zm-3.182 4.188l.2 .723zm1.457 -.539l-.439 -.609zm.374 -.345l.57 .487zm6.575 6.59l.491 .568zm-.87 1.821l-.724 -.199zm.536 -1.454l-.61 -.438zM2.718 12.755l-.75 .005zm.212 -.803l-.65 -.374zm8.375 9.391l.001 -.75zm.788 -.208l-.371 -.652zm-.396 -19.099l.162 .732zM1.47 21.47a.75,.75 0 0 0 1.062,1.06zm5.715 -3.598a.75,.75 0 0 0 -1.061,-1.06zM15.459 5.48l3.082 3.086l1.061 -1.06L16.52 4.42zM9.269 18.9l-4.117 -4.12l-1.06 1.06l4.116 4.12zm8.034 -4.607l-1.917 .72l.528 1.405l1.917 -.72zM9.036 8.64l.695 -1.896l-1.409 -.516l-.694 1.896zm-2.992 2.756c.712 -.196 1.253 -.334 1.696 -.652l-.877 -1.218c-.172 .125 -.397 .198 -1.217 .424zm1.584 -3.272c-.293 .8 -.385 1.018 -.523 1.18l1.142 .973c.353 -.415 .535 -.944 .79 -1.637zm.112 2.62q.281 -.203 .507 -.467l-1.142 -.973a1.4,1.4 0 0 1 -.242,.222zm7.646 4.268c-.689 .26 -1.214 .445 -1.626 .801l.982 1.135c.16 -.14 .377 -.233 1.172 -.531zM14.104 18.4c.225 -.819 .298 -1.043 .422 -1.216l-1.219 -.875c-.317 .443 -.454 .983 -.65 1.693zm-.344 -2.586q-.256 .22 -.453 .495l1.22 .875q.093 -.132 .215 -.236zm-8.608 -1.036c-.646 -.647 -1.084 -1.087 -1.368 -1.444c-.286 -.359 -.315 -.514 -.316 -.583l-1.5 .009c.004 .582 .293 1.07 .642 1.508c.35 .44 .861 .95 1.481 1.57zm.494 -4.828c-.846 .234 -1.542 .424 -2.063 .634c-.52 .208 -1.012 .49 -1.302 .994l1.3 .748c.034 -.06 .136 -.18 .56 -.35s1.022 -.337 1.903 -.58zm-2.178 2.8a.84,.84 0 0 1 .112,-.424l-1.3 -.748a2.34,2.34 0 0 0 -.312,1.182zm4.74 7.21c.624 .624 1.137 1.139 1.578 1.49c.441 .352 .932 .642 1.518 .643l.002 -1.5c-.07 0 -.225 -.029 -.585 -.316c-.36 -.286 -.802 -.727 -1.452 -1.378zm4.45 -1.958c-.245 .888 -.412 1.49 -.583 1.917c-.172 .428 -.293 .53 -.353 .564l.743 1.303c.509 -.29 .792 -.786 1.002 -1.309c.21 -.524 .402 -1.225 .637 -2.077zm-1.354 4.091c.407 0 .807 -.105 1.161 -.307l-.743 -1.303a.84,.84 0 0 1 -.416,.11zm7.237 -13.527c1.064 1.064 1.8 1.803 2.25 2.413c.444 .598 .495 .917 .441 1.167l1.466 .317c.19 -.878 -.16 -1.647 -.701 -2.377c-.534 -.72 -1.366 -1.551 -2.395 -2.58zm-.71 7.13c1.361 -.511 2.463 -.923 3.246 -1.358c.795 -.44 1.431 -.996 1.621 -1.875l-1.466 -.317c-.054 .25 -.232 .52 -.883 .88c-.663 .369 -1.638 .737 -3.046 1.266zM16.52 4.42c-1.036 -1.037 -1.872 -1.876 -2.595 -2.414c-.734 -.544 -1.508 -.897 -2.39 -.702l.324 1.464c.25 -.055 .569 -.005 1.171 .443c.613 .455 1.358 1.197 2.429 2.27zM9.73 6.744c.522 -1.423 .886 -2.41 1.251 -3.08c.36 -.66 .628 -.84 .878 -.896l-.323 -1.464c-.882 .194 -1.435 .84 -1.872 1.642c-.431 .792 -.837 1.906 -1.342 3.282zM2.53 22.53l4.654 -4.658l-1.061 -1.06l-4.654 4.658z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val Pen2Linear: ImageVector by lazy {
        build("solar_pen_2_linear",
            Spec("M4 22h16", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m13.888 3.663l.742 -.742a3.146,3.146 0 1 1 4.449,4.45l-.742 .74m-4.449 -4.448s.093 1.576 1.483 2.966s2.966 1.483 2.966 1.483m-4.449 -4.45L7.071 10.48c-.462 .462 -.693 .692 -.891 .947a5.2,5.2 0 0 0 -.599,.969c-.139 .291 -.242 .601 -.449 1.22l-.875 2.626m14.08 -8.13l-6.817 6.817c-.462 .462 -.692 .692 -.947 .891q-.451 .352 -.969 .599c-.291 .139 -.601 .242 -1.22 .448l-2.626 .876m0 0l-.641 .213a.848,.848 0 0 1 -1.073,-1.073l.213 -.641m1.501 1.5l-1.5 -1.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val TrashBinLinear: ImageVector by lazy {
        build("solar_trash_bin_trash_linear",
            Spec("M20.5 6h-17m15.333 2.5l-.46 6.9c-.177 2.654 -.265 3.981 -1.13 4.79s-2.196 .81 -4.856 .81h-.774c-2.66 0 -3.991 0 -4.856 -.81c-.865 -.809 -.954 -2.136 -1.13 -4.79l-.46 -6.9M9.5 11l.5 5m4.5 -5l-.5 5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6.5 6h.11a2,2 0 0 0 1.83,-1.32l.034 -.103l.097 -.291c.083 -.249 .125 -.373 .18 -.479a1.5,1.5 0 0 1 1.094,-.788C9.962 3 10.093 3 10.355 3h3.29c.262 0 .393 0 .51 .019a1.5,1.5 0 0 1 1.094,.788c.055 .106 .097 .23 .18 .479l.097 .291A2,2 0 0 0 17.5,6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val ShareLinear: ImageVector by lazy {
        build("solar_share_linear",
            Spec("M9 12a2.5,2.5 0 1 1 -5,0a2.5,2.5 0 0 1 5,0Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M14 6.5L9 10m5 7.5L9 14", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M19 18.5a2.5,2.5 0 1 1 -5,0a2.5,2.5 0 0 1 5,0Zm0 -13a2.5,2.5 0 1 1 -5,0a2.5,2.5 0 0 1 5,0Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val LinkLinear: ImageVector by lazy {
        build("solar_link_linear",
            Spec("M10.046 14c-1.506 -1.512 -1.37 -4.1 .303 -5.779l4.848 -4.866c1.673 -1.68 4.25 -1.816 5.757 -.305s1.37 4.1 -.303 5.78l-2.424 2.433", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M13.954 10c1.506 1.512 1.37 4.1 -.303 5.779l-2.424 2.433l-2.424 2.433c-1.673 1.68 -4.25 1.816 -5.757 .305s-1.37 -4.1 .303 -5.78l2.424 -2.433", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val CopyLinear: ImageVector by lazy {
        build("solar_copy_linear",
            Spec("M6 11c0 -2.828 0 -4.243 .879 -5.121C7.757 5 9.172 5 12 5h3c2.828 0 4.243 0 5.121 .879C21 6.757 21 8.172 21 11v5c0 2.828 0 4.243 -.879 5.121C19.243 22 17.828 22 15 22h-3c-2.828 0 -4.243 0 -5.121 -.879C6 20.243 6 18.828 6 16z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6 19a3,3 0 0 1 -3,-3v-6c0 -3.771 0 -5.657 1.172 -6.828S7.229 2 11 2h4a3,3 0 0 1 3,3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val MoonStarsLinear: ImageVector by lazy {
        build("solar_moon_stars_linear",
            Spec("M19.9 2.307a.483,.483 0 0 0 -.9,0l-.43 1.095a.48,.48 0 0 1 -.272,.274l-1.091 .432a.486,.486 0 0 0 0,.903l1.091 .432a.48,.48 0 0 1 .272,.273L19 6.81c.162 .41 .74 .41 .9 0l.43 -1.095a.48,.48 0 0 1 .273,-.273l1.091 -.432a.486,.486 0 0 0 0,-.903l-1.091 -.432a.48,.48 0 0 1 -.273,-.274zM16.033 8.13a.483,.483 0 0 0 -.9,0l-.157 .399a.48,.48 0 0 1 -.272,.273l-.398 .158a.486,.486 0 0 0 0,.903l.398 .157c.125 .05 .223 .148 .272 .274l.157 .399c.161 .41 .739 .41 .9 0l.157 -.4a.48,.48 0 0 1 .272,-.273l.398 -.157a.486,.486 0 0 0 0,-.903l-.398 -.158a.48,.48 0 0 1 -.272,-.273z", fill = false, strokeWidth = 1.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m21.067 11.857l-.642 -.388zm-8.924 -8.924l-.388 -.642zM21.25 12A9.25,9.25 0 0 1 12,21.25v1.5c5.937 0 10.75 -4.813 10.75 -10.75zM12 21.25A9.25,9.25 0 0 1 2.75,12h-1.5c0 5.937 4.813 10.75 10.75 10.75zM2.75 12A9.25,9.25 0 0 1 12,2.75v-1.5C6.063 1.25 1.25 6.063 1.25 12zm12.75 2.25A5.75,5.75 0 0 1 9.75,8.5h-1.5a7.25,7.25 0 0 0 7.25,7.25zm4.925 -2.781A5.75,5.75 0 0 1 15.5,14.25v1.5a7.25,7.25 0 0 0 6.21,-3.505zM9.75 8.5a5.75,5.75 0 0 1 2.781,-4.925l-.776 -1.284A7.25,7.25 0 0 0 8.25,8.5zM12 2.75a.38,.38 0 0 1 -.268,-.118a.3,.3 0 0 1 -.082,-.155c-.004 -.031 -.002 -.121 .105 -.186l.776 1.284c.503 -.304 .665 -.861 .606 -1.299c-.062 -.455 -.42 -1.026 -1.137 -1.026zm9.71 9.495c-.066 .107 -.156 .109 -.187 .105a.3,.3 0 0 1 -.155,-.082a.38,.38 0 0 1 -.118,-.268h1.5c0 -.717 -.571 -1.075 -1.026 -1.137c-.438 -.059 -.995 .103 -1.299 .606z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val StarsLinear: ImageVector by lazy {
        build("solar_stars_linear",
            Spec("m9.99 16.5l-.975 .474c-1.98 .548 -2.971 .822 -3.505 .245c-.534 -.576 -.258 -1.62 .295 -3.71l.142 -.54c.157 -.595 .236 -.891 .197 -1.186c-.04 -.294 -.193 -.553 -.499 -1.07l-.278 -.47C4.29 8.422 3.752 7.512 4.11 6.787c.36 -.724 1.379 -.783 3.418 -.9l.527 -.03c.58 -.034 .869 -.05 1.122 -.185c.252 -.135 .439 -.372 .813 -.848l.34 -.432c1.316 -1.673 1.974 -2.509 2.73 -2.38s1.11 1.137 1.817 3.154l.183 .522c.201 .573 .302 .86 .497 1.07c.196 .212 .464 .324 1.001 .547l.489 .204c1.89 .786 2.835 1.18 2.942 1.983c.092 .686 -.477 1.283 -1.64 2.29", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M15.252 10.689c-.987 -1.18 -1.48 -1.77 -2.048 -1.68c-.567 .091 -.832 .803 -1.362 2.227l-.138 .368c-.15 .405 -.226 .607 -.373 .756c-.146 .149 -.348 .228 -.75 .386l-.367 .143c-1.417 .555 -2.126 .833 -2.207 1.4s.52 1.049 1.721 2.011l.31 .25c.342 .273 .513 .41 .611 .597c.1 .187 .115 .404 .146 .837l.029 .394c.11 1.523 .166 2.285 .683 2.545s1.154 -.155 2.427 -.983l.329 -.215c.362 -.235 .543 -.353 .75 -.387c.208 -.033 .42 .022 .841 .132l.385 .1c1.485 .386 2.228 .58 2.629 .173s.193 -1.144 -.221 -2.62l-.108 -.38c-.117 -.42 -.176 -.63 -.147 -.837c.03 -.208 .145 -.39 .374 -.756l.21 -.332c.807 -1.285 1.21 -1.927 .94 -2.438c-.269 -.511 -1.033 -.553 -2.562 -.635l-.396 -.022c-.434 -.023 -.652 -.035 -.841 -.13c-.19 -.095 -.33 -.263 -.61 -.599z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val StarsBold: ImageVector by lazy {
        build("solar_stars_bold",
            Spec("M15.252 10.689c-.987 -1.18 -1.48 -1.77 -2.048 -1.68c-.567 .091 -.832 .803 -1.362 2.227l-.138 .368c-.15 .405 -.226 .607 -.373 .756c-.146 .149 -.348 .228 -.75 .386l-.367 .143c-1.417 .555 -2.126 .833 -2.207 1.4s.52 1.049 1.721 2.011l.31 .25c.342 .273 .513 .41 .611 .597c.1 .187 .115 .404 .146 .837l.029 .394c.11 1.523 .166 2.285 .683 2.545s1.154 -.155 2.427 -.983l.329 -.215c.362 -.235 .543 -.353 .75 -.387c.208 -.033 .42 .022 .841 .132l.385 .1c1.485 .386 2.228 .58 2.629 .173s.193 -1.144 -.221 -2.62l-.108 -.38c-.117 -.42 -.176 -.63 -.147 -.837c.03 -.208 .145 -.39 .374 -.756l.21 -.332c.807 -1.285 1.21 -1.927 .94 -2.438c-.269 -.511 -1.033 -.553 -2.562 -.635l-.396 -.022c-.434 -.023 -.652 -.035 -.841 -.13c-.19 -.095 -.33 -.263 -.61 -.599z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m14.878 5.167l.183 .522c.201 .573 .302 .86 .497 1.07c.196 .212 .464 .324 1.001 .547l.489 .204c1.89 .786 2.835 1.18 2.942 1.983c.045 .334 -.067 .648 -.33 .998a4,4 0 0 0 -.254,-.06c-.526 -.107 -1.195 -.143 -1.877 -.18l-.49 -.026l-.23 -.013l-.151 -.18l-.316 -.377c-.44 -.528 -.87 -1.043 -1.272 -1.401c-.427 -.382 -1.141 -.88 -2.103 -.726c-.972 .156 -1.49 .863 -1.77 1.367c-.259 .468 -.492 1.094 -.728 1.727l-.17 .458l-.072 .193q-.08 .03 -.193 .076l-.456 .178c-.63 .247 -1.253 .49 -1.717 .757c-.498 .287 -1.2 .817 -1.339 1.793c-.137 .967 .378 1.673 .767 2.092c.29 .311 .681 .64 1.098 .978c-1.569 .425 -2.403 .584 -2.877 .072c-.534 -.576 -.258 -1.62 .295 -3.71l.142 -.54c.157 -.595 .236 -.891 .197 -1.186c-.04 -.294 -.193 -.553 -.499 -1.07l-.278 -.47C4.29 8.422 3.752 7.512 4.11 6.787c.36 -.724 1.379 -.783 3.418 -.9l.527 -.03c.58 -.034 .869 -.05 1.122 -.185c.252 -.135 .439 -.372 .813 -.848l.34 -.432c1.316 -1.673 1.974 -2.509 2.73 -2.38s1.11 1.137 1.817 3.154", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val UndoLeftRoundLinear: ImageVector by lazy { build("solar_undo_left_round_linear", Spec("M4 7h11a5,5 0 0 1 0,10H8M4 7l3 -3M4 7l3 3", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val RefreshLinear: ImageVector by lazy { build("solar_refresh_linear", Spec("M3.68 11.333h-.75zm0 1.667l-.528 .532a.75,.75 0 0 0 1.056,0zm2.208 -1.134A.75,.75 0 1 0 4.83,10.8zM2.528 10.8a.75,.75 0 0 0 -1.056,1.065zm16.088 -3.408a.75,.75 0 1 0 1.277,-.786zM12.079 2.25c-5.047 0 -9.15 4.061 -9.15 9.083h1.5c0 -4.182 3.42 -7.583 7.65 -7.583zm-9.15 9.083V13h1.5v-1.667zm1.28 2.2l1.679 -1.667L4.83 10.8l-1.68 1.667zm0 -1.065L2.528 10.8l-1.057 1.065l1.68 1.666zm15.684 -5.86A9.16,9.16 0 0 0 12.08,2.25v1.5a7.66,7.66 0 0 1 6.537,3.643zM20.314 11l.527 -.533a.75,.75 0 0 0 -1.054,0zM18.1 12.133a.75,.75 0 0 0 1.055,1.067zm3.373 1.067a.75,.75 0 1 0 1.054,-1.067zM5.318 16.606a.75,.75 0 1 0 -1.277,.788zm6.565 5.144c5.062 0 9.18 -4.058 9.18 -9.083h-1.5c0 4.18 -3.43 7.583 -7.68 7.583zm9.18 -9.083V11h-1.5v1.667zm-1.276 -2.2L18.1 12.133l1.055 1.067l1.686 -1.667zm0 1.066l1.686 1.667l1.054 -1.067l-1.686 -1.666zM4.04 17.393a9.2,9.2 0 0 0 7.842,4.357v-1.5a7.7,7.7 0 0 1 -6.565,-3.644z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val InfoCircleLinear: ImageVector by lazy {
        build("solar_info_circle_linear",
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 17v-6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M11,8 A1,1 0 1 0 13,8 A1,1 0 1 0 11,8 Z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val DangerCircleLinear: ImageVector by lazy {
        build("solar_danger_circle_linear",
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 7v6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M11,16 A1,1 0 1 0 13,16 A1,1 0 1 0 11,16 Z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val DangerTriangleLinear: ImageVector by lazy {
        build("solar_danger_triangle_linear",
            Spec("M5.312 10.762C8.23 5.587 9.689 3 12 3s3.77 2.587 6.688 7.762l.364 .644c2.425 4.3 3.638 6.45 2.542 8.022S17.786 21 12.364 21h-.728c-5.422 0 -8.134 0 -9.23 -1.572s.117 -3.722 2.542 -8.022z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 8v5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M11,16 A1,1 0 1 0 13,16 A1,1 0 1 0 11,16 Z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val Folder2Linear: ImageVector by lazy {
        build("solar_folder_2_linear",
            Spec("M22 11H2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M2 6.95c0 -.883 0 -1.324 .07 -1.692A4,4 0 0 1 5.257,2.07C5.626 2 6.068 2 6.95 2c.386 0 .58 0 .766 .017a4,4 0 0 1 2.18,.904c.144 .119 .28 .255 .554 .529L11 4c.816 .816 1.224 1.224 1.712 1.495a4,4 0 0 0 .848,.352C14.098 6 14.675 6 15.828 6h.374c2.632 0 3.949 0 4.804 .77q.119 .105 .224 .224c.77 .855 .77 2.172 .77 4.804V14c0 3.771 0 5.657 -1.172 6.828S17.771 22 14 22h-4c-3.771 0 -5.657 0 -6.828 -1.172S2 17.771 2 14z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val DocumentTextLinear: ImageVector by lazy {
        build("solar_document_text_linear",
            Spec("M3 10c0 -3.771 0 -5.657 1.172 -6.828S7.229 2 11 2h2c3.771 0 5.657 0 6.828 1.172S21 6.229 21 10v4c0 3.771 0 5.657 -1.172 6.828S16.771 22 13 22h-2c-3.771 0 -5.657 0 -6.828 -1.172S3 17.771 3 14z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M8 12h8M8 8h8m-8 8h5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val FileDownloadLinear: ImageVector by lazy {
        build("solar_file_download_linear",
            Spec("m15.393 4.054l-.502 .557zm3.959 3.563l-.502 .557zm2.302 2.537l-.685 .305zM3.172 20.828l.53 -.53zm17.656 0l-.53 -.53zM14 21.25h-4v1.5h4zM2.75 14v-4h-1.5v4zm18.5 -.437V14h1.5v-.437zM14.891 4.61l3.959 3.563l1.003 -1.115l-3.958 -3.563zm7.859 8.952c0 -1.689 .015 -2.758 -.41 -3.714l-1.371 .61c.266 .598 .281 1.283 .281 3.104zm-3.9 -5.389c1.353 1.218 1.853 1.688 2.119 2.285l1.37 -.61c-.426 -.957 -1.23 -1.66 -2.486 -2.79zM10.03 2.75c1.582 0 2.179 .012 2.71 .216l.538 -1.4c-.852 -.328 -1.78 -.316 -3.248 -.316zm5.865 .746c-1.086 -.977 -1.765 -1.604 -2.617 -1.93l-.537 1.4c.532 .204 .98 .592 2.15 1.645zM10 21.25c-1.907 0 -3.261 -.002 -4.29 -.14c-1.005 -.135 -1.585 -.389 -2.008 -.812l-1.06 1.06c.748 .75 1.697 1.081 2.869 1.239c1.15 .155 2.625 .153 4.489 .153zM1.25 14c0 1.864 -.002 3.338 .153 4.489c.158 1.172 .49 2.121 1.238 2.87l1.06 -1.06c-.422 -.424 -.676 -1.004 -.811 -2.01c-.138 -1.027 -.14 -2.382 -.14 -4.289zM14 22.75c1.864 0 3.338 .002 4.489 -.153c1.172 -.158 2.121 -.49 2.87 -1.238l-1.06 -1.06c-.424 .422 -1.004 .676 -2.01 .811c-1.027 .138 -2.382 .14 -4.289 .14zM21.25 14c0 1.907 -.002 3.262 -.14 4.29c-.135 1.005 -.389 1.585 -.812 2.008l1.06 1.06c.75 -.748 1.081 -1.697 1.239 -2.869c.155 -1.15 .153 -2.625 .153 -4.489zm-18.5 -4c0 -1.907 .002 -3.261 .14 -4.29c.135 -1.005 .389 -1.585 .812 -2.008l-1.06 -1.06c-.75 .748 -1.081 1.697 -1.239 2.869C1.248 6.661 1.25 8.136 1.25 10zm7.28 -8.75c-1.875 0 -3.356 -.002 -4.511 .153c-1.177 .158 -2.129 .49 -2.878 1.238l1.06 1.06c.424 -.422 1.005 -.676 2.017 -.811c1.033 -.138 2.395 -.14 4.312 -.14z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M13 2.5V5c0 2.357 0 3.536 .732 4.268S15.643 10 18 10h4", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M8.5 13.5v5m0 0l2 -1.875m-2 1.875l-2 -1.875", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val FileSendLinear: ImageVector by lazy {
        build("solar_file_send_linear",
            Spec("m15.393 4.054l-.502 .557zm3.959 3.563l-.502 .557zm2.302 2.537l-.685 .305zM3.172 20.828l.53 -.53zm17.656 0l-.53 -.53zM14 21.25h-4v1.5h4zM2.75 14v-4h-1.5v4zm18.5 -.437V14h1.5v-.437zM14.891 4.61l3.959 3.563l1.003 -1.115l-3.958 -3.563zm7.859 8.952c0 -1.689 .015 -2.758 -.41 -3.714l-1.371 .61c.266 .598 .281 1.283 .281 3.104zm-3.9 -5.389c1.353 1.218 1.853 1.688 2.119 2.285l1.37 -.61c-.426 -.957 -1.23 -1.66 -2.486 -2.79zM10.03 2.75c1.582 0 2.179 .012 2.71 .216l.538 -1.4c-.852 -.328 -1.78 -.316 -3.248 -.316zm5.865 .746c-1.086 -.977 -1.765 -1.604 -2.617 -1.93l-.537 1.4c.532 .204 .98 .592 2.15 1.645zM10 21.25c-1.907 0 -3.261 -.002 -4.29 -.14c-1.005 -.135 -1.585 -.389 -2.008 -.812l-1.06 1.06c.748 .75 1.697 1.081 2.869 1.239c1.15 .155 2.625 .153 4.489 .153zM1.25 14c0 1.864 -.002 3.338 .153 4.489c.158 1.172 .49 2.121 1.238 2.87l1.06 -1.06c-.422 -.424 -.676 -1.004 -.811 -2.01c-.138 -1.027 -.14 -2.382 -.14 -4.289zM14 22.75c1.864 0 3.338 .002 4.489 -.153c1.172 -.158 2.121 -.49 2.87 -1.238l-1.06 -1.06c-.424 .422 -1.004 .676 -2.01 .811c-1.027 .138 -2.382 .14 -4.289 .14zM21.25 14c0 1.907 -.002 3.262 -.14 4.29c-.135 1.005 -.389 1.585 -.812 2.008l1.06 1.06c.75 -.748 1.081 -1.697 1.239 -2.869c.155 -1.15 .153 -2.625 .153 -4.489zm-18.5 -4c0 -1.907 .002 -3.261 .14 -4.29c.135 -1.005 .389 -1.585 .812 -2.008l-1.06 -1.06c-.75 .748 -1.081 1.697 -1.239 2.869C1.248 6.661 1.25 8.136 1.25 10zm7.28 -8.75c-1.875 0 -3.356 -.002 -4.511 .153c-1.177 .158 -2.129 .49 -2.878 1.238l1.06 1.06c.424 -.422 1.005 -.676 2.017 -.811c1.033 -.138 2.395 -.14 4.312 -.14z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M13 2.5V5c0 2.357 0 3.536 .732 4.268S15.643 10 18 10h4", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M8.5 18.5v-5m0 0l-2 1.875m2 -1.875l2 1.875", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val UploadLinear: ImageVector by lazy {
        build("solar_upload_linear",
            Spec("M17 9.002c2.175 .012 3.353 .109 4.121 .877C22 10.758 22 12.172 22 15v1c0 2.829 0 4.243 -.879 5.122C20.243 22 18.828 22 16 22H8c-2.828 0 -4.243 0 -5.121 -.878C2 20.242 2 18.829 2 16v-1c0 -2.828 0 -4.242 .879 -5.121c.768 -.768 1.946 -.865 4.121 -.877", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 15V2m0 0l3 3.5M12 2L9 5.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val MusicNote2Linear: ImageVector by lazy {
        build("solar_music_note_2_linear",
            Spec("M13 18V2", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M5,18 A4,4 0 1 0 13,18 A4,4 0 1 0 5,18 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M19 8a6,6 0 0 1 -6,-6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val Widget2Linear: ImageVector by lazy { build("solar_widget_2_linear", Spec("M2.5 6.5a4,4 0 1 1 8,0a4,4 0 0 1 -8,0Zm11 11a4,4 0 1 1 8,0a4,4 0 0 1 -8,0Zm8 -11c0 -1.886 0 -2.828 -.586 -3.414S19.386 2.5 17.5 2.5s-2.828 0 -3.414 .586S13.5 4.614 13.5 6.5s0 2.828 .586 3.414s1.528 .586 3.414 .586s2.828 0 3.414 -.586s.586 -1.528 .586 -3.414Zm-11 11c0 -1.886 0 -2.828 -.586 -3.414S8.386 13.5 6.5 13.5s-2.828 0 -3.414 .586S2.5 15.614 2.5 17.5s0 2.828 .586 3.414s1.528 .586 3.414 .586s2.828 0 3.414 -.586s.586 -1.528 .586 -3.414Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val ListLinear: ImageVector by lazy { build("solar_list_linear", Spec("M20 7H4m11 5H4m5 5H4", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false)) }
    val SortFromTopLinear: ImageVector by lazy {
        build("solar_sort_from_top_to_bottom_linear",
            Spec("M4 16h9m-7 -5h7M8 6h5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M17 4v16l3 -4", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val FilterLinear: ImageVector by lazy { build("solar_filter_linear", Spec("M19 3H5c-1.414 0 -2.121 0 -2.56 .412S2 4.488 2 5.815v.69c0 1.037 0 1.556 .26 1.986s.733 .698 1.682 1.232l2.913 1.64c.636 .358 .955 .537 1.183 .735c.474 .411 .766 .895 .898 1.49c.064 .284 .064 .618 .064 1.285v2.67c0 .909 0 1.364 .252 1.718c.252 .355 .7 .53 1.594 .88c1.879 .734 2.818 1.101 3.486 .683S15 19.452 15 17.542v-2.67c0 -.666 0 -1 .064 -1.285a2.68,2.68 0 0 1 .899,-1.49c.227 -.197 .546 -.376 1.182 -.735l2.913 -1.64c.948 -.533 1.423 -.8 1.682 -1.23c.26 -.43 .26 -.95 .26 -1.988v-.69c0 -1.326 0 -1.99 -.44 -2.402C21.122 3 20.415 3 19 3Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val HistoryLinear: ImageVector by lazy {
        build("solar_history_linear",
            Spec("M12 8v4l2.5 2.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
            Spec("m5.604 5.604l-.53 -.53zM4.338 6.871l-.75 .003a.75,.75 0 0 0 .746,.747zm2.542 .762a.75,.75 0 1 0 .007,-1.5zM5.075 4.321a.75,.75 0 1 0 -1.5,.008zm-1.248 6.464a.75,.75 0 1 0 -1.486,-.204zm15.035 -5.647c-3.82 -3.82 -9.993 -3.86 -13.788 -.064l1.06 1.06c3.2 -3.199 8.423 -3.18 11.668 .064zM5.138 18.862c3.82 3.82 9.993 3.86 13.788 .064l-1.06 -1.06c-3.2 3.199 -8.423 3.18 -11.668 -.064zm13.788 .064c3.795 -3.795 3.756 -9.968 -.064 -13.788l-1.06 1.06c3.244 3.245 3.263 8.468 .064 11.668zM5.074 5.074L3.807 6.34L4.868 7.4l1.266 -1.266zm-.74 2.547l2.546 .012l.007 -1.5l-2.545 -.012zm.754 -.754L5.075 4.32l-1.5 .008l.013 2.545zM2.34 10.58a9.81,9.81 0 0 0 2.797,8.281l1.06 -1.06a8.31,8.31 0 0 1 -2.371,-7.017z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val ClockCircleLinear: ImageVector by lazy {
        build("solar_clock_circle_linear",
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 8v4l2.5 2.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val TagLinear: ImageVector by lazy {
        build("solar_tag_linear",
            Spec("M4.728 16.137c-1.545 -1.546 -2.318 -2.318 -2.605 -3.321c-.288 -1.003 -.042 -2.068 .45 -4.197l.283 -1.228c.413 -1.792 .62 -2.688 1.233 -3.302s1.51 -.82 3.302 -1.233l1.228 -.284c2.13 -.491 3.194 -.737 4.197 -.45c1.003 .288 1.775 1.061 3.32 2.606l1.83 1.83C20.657 9.248 22 10.592 22 12.262c0 1.671 -1.344 3.015 -4.033 5.704c-2.69 2.69 -4.034 4.034 -5.705 4.034c-1.67 0 -3.015 -1.344 -5.704 -4.033z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M6.607,8.879 A2,2 0 1 0 10.607,8.879 A2,2 0 1 0 6.607,8.879 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m11.542 18.5l6.979 -6.98", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val CheckCircleLinear: ImageVector by lazy {
        build("solar_check_circle_linear",
            Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("m8.5 12.5l2 2l5 -5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
        )
    }
    val CheckCircleBold: ImageVector by lazy { build("solar_check_circle_bold", Spec("M22 12c0 5.523 -4.477 10 -10 10S2 17.523 2 12S6.477 2 12 2s10 4.477 10 10m-5.97 -3.03a.75,.75 0 0 1 0,1.06l-5 5a.75,.75 0 0 1 -1.06,0l-2 -2a.75,.75 0 1 1 1.06,-1.06l1.47 1.47l2.235 -2.235L14.97 8.97a.75,.75 0 0 1 1.06,0", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = true)) }
    val RecordCircleBold: ImageVector by lazy {
        build("solar_record_circle_bold",
            Spec("M14.25 12a1.75,1.75 0 1 1 3.5,0a1.75,1.75 0 0 1 -3.5,0M8 13.75a1.75,1.75 0 1 0 0,-3.5a1.75,1.75 0 0 0 0,3.5", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M12 22c5.523 0 10 -4.477 10 -10S17.523 2 12 2S2 6.477 2 12s4.477 10 10 10m1.26 -8.25a3.25,3.25 0 1 1 2.74,1.5H8a3.25,3.25 0 1 1 2.74,-1.5z", fill = true, strokeWidth = 0.0f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = true),
        )
    }
    val RecordLinear: ImageVector by lazy { build("solar_record_linear", Spec("M2,12 A10,10 0 1 0 22,12 A10,10 0 1 0 2,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false)) }
    val MaximizeSquare2Linear: ImageVector by lazy {
        build("solar_maximize_square_2_linear",
            Spec("M17 7h-3m3 0v3m0 -3l-3.5 3.5M7 17h3m-3 0v-3m0 3l3.5 -3.5M7 7h3M7 7v3m0 -3l3.5 3.5M17 17h-3m3 0v-3m0 3l-3.5 -3.5", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
            Spec("M2 12c0 -4.714 0 -7.071 1.464 -8.536C4.93 2 7.286 2 12 2s7.071 0 8.535 1.464C22 4.93 22 7.286 22 12s0 7.071 -1.465 8.535C19.072 22 16.714 22 12 22s-7.071 0 -8.536 -1.465C2 19.072 2 16.714 2 12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val MinimizeSquare2Linear: ImageVector by lazy {
        build("solar_minimize_square_2_linear",
            Spec("M10.5 13.5h-3m3 0v3m0 -3L7 17m6.5 -6.5h3m-3 0v-3m0 3L17 7m-6.5 3.5h-3m3 0v-3m0 3L7 7m6.5 6.5h3m-3 0v3m0 -3L17 17", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false),
            Spec("M2 12c0 -4.714 0 -7.071 1.464 -8.536C4.93 2 7.286 2 12 2s7.071 0 8.535 1.464C22 4.93 22 7.286 22 12s0 7.071 -1.465 8.535C19.072 22 16.714 22 12 22s-7.071 0 -8.536 -1.465C2 19.072 2 16.714 2 12Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
    val AltArrowLeftLinear: ImageVector by lazy { build("solar_alt_arrow_left_linear", Spec("m15 5l-6 7l6 7", fill = false, strokeWidth = 1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val AltArrowRightLinear: ImageVector by lazy { build("solar_alt_arrow_right_linear", Spec("m9 5l6 7l-6 7", fill = false, strokeWidth = 1.7f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val ArrowDownLinear: ImageVector by lazy { build("solar_arrow_down_linear", Spec("M12 4v16m0 0l6 -6m-6 6l-6 -6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val ArrowRightLinear: ImageVector by lazy { build("solar_arrow_right_linear", Spec("M4 12h16m0 0l-6 -6m6 6l-6 6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val ArrowLeftLinear: ImageVector by lazy { build("solar_arrow_left_linear", Spec("M20 12H4m0 0l6 -6m-6 6l6 6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val ArrowUpLinear: ImageVector by lazy { build("solar_arrow_up_linear", Spec("M12 20V4m0 0l6 6m-6 -6l-6 6", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val ArrowLeftUpLinear: ImageVector by lazy { build("solar_arrow_left_up_linear", Spec("M18 18L6 6m0 0h9M6 6v9", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round, evenOdd = false)) }
    val MenuDotsLinear: ImageVector by lazy {
        build("solar_menu_dots_linear",
            Spec("M3,12 A2,2 0 1 0 7,12 A2,2 0 1 0 3,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M10,12 A2,2 0 1 0 14,12 A2,2 0 1 0 10,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
            Spec("M17,12 A2,2 0 1 0 21,12 A2,2 0 1 0 17,12 Z", fill = false, strokeWidth = 1.6f, cap = StrokeCap.Butt, join = StrokeJoin.Miter, evenOdd = false),
        )
    }
}
