package com.lienzo.palette.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.Display
import android.view.WindowManager

/** 从任意 Context 向上找到宿主 Activity */
fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * 高刷新率适配。
 *
 * 为什么需要它：很多 OEM 系统（MIUI/HyperOS、ColorOS、OriginOS、One UI 等）默认把
 * “非白名单”第三方应用限制在 60Hz，即使屏幕是 90/120/144Hz。仅靠 Compose/Vsync
 * 拿不到更高帧率，必须在 Window 上显式声明想要的显示模式与刷新率：
 *
 *  1. `WindowManager.LayoutParams.preferredDisplayModeId` —— API 23+，
 *     让窗口直接落到高刷 display mode（多数 OEM 唯一真正生效的手段）。
 *  2. `WindowManager.LayoutParams.preferredRefreshRate` —— API 23+，
 *     声明期望刷新率，系统合成器据此选择对应 vsync 周期。
 *  3. API 35+（Android 15）`setFrameRateBoostOnTouchEnabled` /
 *     `setFrameRatePowerSavingsBalanced` —— 反射调用，触摸时升频、关闭帧率省电。
 *
 * 注：`Surface.setFrameRate()` 只对 SurfaceView/自有 Surface 生效，普通 View 窗口
 * 拿不到 Surface，因此这里走 LayoutParams 路线（也是官方对普通窗口的推荐方式）。
 */
object RefreshRateCompat {

    data class DisplayInfo(
        val currentHz: Float,
        val maxHz: Float,
        val modeCount: Int,
        val appliedHz: Float?,
        val locked: Boolean
    )

    fun displayOf(activity: Activity): Display? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }

    private fun modesOf(activity: Activity): List<Display.Mode> {
        val display = displayOf(activity) ?: return emptyList()
        return runCatching { display.supportedModes?.toList() ?: emptyList() }.getOrDefault(emptyList())
    }

    /** 与当前分辨率相同的模式（避免切模式导致分辨率/像素密度变化） */
    private fun sameResModes(activity: Activity, modes: List<Display.Mode>): List<Display.Mode> {
        val display = displayOf(activity) ?: return modes
        val current = runCatching { display.mode }.getOrNull() ?: return modes
        val sameRes = modes.filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }
        return sameRes.ifEmpty { modes }
    }

    private fun pickMode(activity: Activity, targetHz: Float?): Display.Mode? {
        val modes = modesOf(activity)
        if (modes.isEmpty()) return null
        val pool = sameResModes(activity, modes)
        if (targetHz != null) {
            val atLeast = pool.filter { it.refreshRate >= targetHz - 0.5f }
            if (atLeast.isNotEmpty()) return atLeast.minByOrNull { it.refreshRate }
        }
        return pool.maxByOrNull { it.refreshRate }
    }

    /** 可选刷新率档位（降序），用于 UI 展示 */
    fun availableRates(activity: Activity): List<Float> {
        val modes = modesOf(activity)
        if (modes.isEmpty()) return emptyList()
        return sameResModes(activity, modes).map { it.refreshRate }.distinct().sortedDescending()
    }

    /** 查询当前显示信息 */
    fun info(activity: Activity): DisplayInfo {
        val display = displayOf(activity)
        val current = runCatching { display?.mode?.refreshRate }.getOrNull() ?: 0f
        val modes = modesOf(activity)
        val maxHz = modes.maxOfOrNull { it.refreshRate } ?: current
        val lp = activity.window?.attributes
        val applied = lp?.preferredRefreshRate?.takeIf { it > 0f }
        return DisplayInfo(
            currentHz = current,
            maxHz = maxHz,
            modeCount = modes.size,
            appliedHz = applied,
            locked = applied != null
        )
    }

    /**
     * 把窗口锁定到最高（或指定）刷新率。
     * @return 实际请求到的刷新率；失败返回 null。
     */
    fun apply(activity: Activity, targetHz: Float? = null): Float? {
        val mode = pickMode(activity, targetHz) ?: return null
        val window = activity.window ?: return null
        val hz = mode.refreshRate

        return runCatching {
            val lp = window.attributes
            lp.preferredDisplayModeId = mode.modeId
            lp.preferredRefreshRate = hz
            // Android 15 (API 35)+：触摸升频 / 关闭帧率省电（反射兼容低版本编译）
            runCatching {
                WindowManager.LayoutParams::class.java
                    .getMethod("setFrameRateBoostOnTouchEnabled", java.lang.Boolean.TYPE)
                    .invoke(lp, true)
            }
            runCatching {
                WindowManager.LayoutParams::class.java
                    .getMethod("setFrameRatePowerSavingsBalanced", java.lang.Boolean.TYPE)
                    .invoke(lp, false)
            }
            window.attributes = lp
            hz
        }.getOrNull()
    }

    /** 放开高刷锁定，交回系统调度 */
    fun reset(activity: Activity) {
        runCatching {
            val window = activity.window ?: return
            val lp = window.attributes
            lp.preferredDisplayModeId = 0
            lp.preferredRefreshRate = 0f
            window.attributes = lp
        }
    }
}
