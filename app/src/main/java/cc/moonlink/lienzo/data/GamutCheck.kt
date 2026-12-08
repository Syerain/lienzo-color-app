package cc.moonlink.lienzo.data

/**
 * 色彩空间外的指示。
 *
 * 说明：本应用的色值最终以 sRGB HEX 存储，因此“超出”只在这几种可判定情形下提示：
 *  - CMYK：总墨量 TAC 超过常规印刷上限，或高饱和色（近似）超出标准印刷色域；
 *  - NCS：黑度超过近似可表示上限；
 *  - sRGB：输入源（LAB/NCS 等）换算后需要裁剪才能落到 sRGB。
 * 其余空间（RGB/HSL/HSV/LAB/LCh/xyz）数学上覆盖 sRGB 全部颜色，不做提示。
 */
object GamutCheck {

    const val TAC_LIMIT = 300.0
    const val NCS_MAX_BLACKNESS = 90.0

    /** 单行定义级别的提示（null 表示该色值在此空间内正常） */
    fun noteFor(key: String, spec: ColorMath.Spec): String? = when (key) {
        "CMYK" -> cmykNote(spec)
        "NCS" -> ncsNote(spec)
        "RGB", "HEX" -> if (!ColorMath.inSrgbGamut(spec.xy)) "超出色度三角形（sRGB 外围）" else null
        else -> null
    }

    private fun cmykNote(spec: ColorMath.Spec): String? {
        val tac = ColorMath.cmykTotalInk(spec.cmyk)
        if (tac > TAC_LIMIT) return "总墨量 %.0f%% 超出常规印刷上限 300%%".format(tac)
        // 保守近似：只有 sRGB 原色/纯高饱和亮色确定落在标准印刷 CMYK 色域之外
        if (spec.hsv.s >= 99.0 && spec.hsv.v >= 95.0) {
            return "sRGB 原色，超出标准印刷 CMYK 色域（近似）"
        }
        return null
    }

    private fun ncsNote(spec: ColorMath.Spec): String? {
        val blackness = ColorMath.ncsBlackness(spec.rgb)
        if (blackness > NCS_MAX_BLACKNESS) {
            return "黑度 %.0f 超出 NCS 近似上限 90".format(blackness)
        }
        return null
    }

    /** 添加颜色时：输入源换算到 sRGB 是否被裁剪 */
    fun clippingNote(mode: String, clipped: Boolean): String? {
        if (!clipped) return null
        return when (mode) {
            "LAB", "NCS" -> "该值超出 sRGB 色域，已映射为最接近的可显示色"
            else -> "数值超出 sRGB 范围，已裁剪"
        }
    }
}
