package com.ctodrs.saqrcode.core.agent.cloud

import kotlin.math.roundToInt

/**
 * v0.2.14 · what the cloud desktop sends and at what size (pure, JVM-tested in V0214Test).
 *
 *  - **Picture quality:** the machine's helper (services/cloud/MachineAgent) grabs the screen with Pillow and encodes
 *    JPEG or WebP at a chosen quality and scale. Each frame must fit in one command reply (the proxy cuts a reply at
 *    60 000 characters), so every spec carries a byte budget and the helper lowers quality, then size, until it fits.
 *  - **Desktop resolution:** xrandr modes on the machine's Xvfb. Xvfb was started at 1024×768, which is also its
 *    maximum framebuffer, so every preset is fitted inside the machine's reported maximum: portrait and landscape
 *    phone shapes are real, but never larger than the maximum (a bigger desktop needs the proxy to start Xvfb bigger).
 */
object CloudScreen {

    // ---------------------------------------------------------------- picture quality

    enum class Quality(val id: String) {
        AUTO("auto"), SHARP("sharp"), BALANCED("balanced"), SAVER("saver"), ORIGINAL("png");
        companion object { fun of(id: String?): Quality = entries.firstOrNull { it.id == id } ?: AUTO }
    }

    /** One frame request: format ("jpeg" · "webp" · "png"), quality 10–95, scale 0.2–1 and the byte budget. */
    data class Spec(val format: String, val quality: Int, val scale: Float, val budget: Int = BUDGET)

    /** Bytes one frame may take so its base64 fits in a 60 000-character reply with room for the header. */
    const val BUDGET = 43_000

    /**
     * The spec for a preset. Auto follows the link (good → sharp, fair → balanced, poor/offline → saver) and never
     * sends more pixels than the view shows: [viewPx] is the picture's width on the phone in pixels.
     */
    fun spec(q: Quality, link: CloudVitals.Quality, viewPx: Int, webp: Boolean, screenW: Int = CloudWindow.W): Spec {
        val fmt = if (webp) "webp" else "jpeg"
        val base = when (q) {
            Quality.SHARP -> Spec(fmt, 80, 1f)
            Quality.BALANCED -> Spec(fmt, 60, 0.75f)
            Quality.SAVER -> Spec(fmt, 40, 0.5f)
            Quality.ORIGINAL -> Spec("png", 95, 1f)
            Quality.AUTO -> when (link) {
                CloudVitals.Quality.GOOD -> Spec(fmt, 72, 1f)
                CloudVitals.Quality.FAIR -> Spec(fmt, 55, 0.75f)
                CloudVitals.Quality.POOR, CloudVitals.Quality.OFFLINE -> Spec(fmt, 40, 0.5f)
            }
        }
        if (q != Quality.AUTO || viewPx <= 0 || screenW <= 0) return base
        // no point sending more pixels than the view has (a small popup gets a small frame)
        val fit = (viewPx.toFloat() / screenW).coerceIn(0.35f, 1f)
        return base.copy(scale = minOf(base.scale, roundTo(fit, 0.05f)))
    }

    private fun roundTo(v: Float, step: Float): Float = ((v / step).roundToInt() * step).coerceIn(step, 1f)

    // ---------------------------------------------------------------- desktop resolution

    enum class Res(val id: String) {
        /** Follow the phone: its shape in full screen (landscape), the classic 4:3 elsewhere. */
        AUTO("auto"),
        /** The machine's own size (1024×768 today). */
        NATIVE("native"),
        /** The phone held sideways. */
        LANDSCAPE("landscape"),
        /** The phone held upright. */
        PORTRAIT("portrait");
        companion object { fun of(id: String?): Res = entries.firstOrNull { it.id == id } ?: AUTO }
    }

    data class Size(val w: Int, val h: Int) {
        val portrait get() = h > w
        override fun toString() = "${w}x$h"
    }

    /** Smallest desktop we ask for; below this most apps no longer fit. */
    const val MIN_W = 320
    const val MIN_H = 240

    /**
     * The largest size with the aspect [aw]:[ah] that fits inside [maxW]×[maxH], rounded down to multiples of 8
     * (xrandr and most encoders prefer it) and never below the minimum.
     */
    fun fit(aw: Int, ah: Int, maxW: Int, maxH: Int): Size {
        if (aw <= 0 || ah <= 0 || maxW <= 0 || maxH <= 0) return Size(maxW.coerceAtLeast(MIN_W), maxH.coerceAtLeast(MIN_H))
        var w = maxW.toFloat(); var h = w * ah / aw
        if (h > maxH) { h = maxH.toFloat(); w = h * aw / ah }
        return Size(down8(w.toInt()).coerceIn(MIN_W, maxOf(MIN_W, maxW)), down8(h.toInt()).coerceIn(MIN_H, maxOf(MIN_H, maxH)))
    }

    private fun down8(v: Int) = v - v % 8

    /**
     * The desktop size for [r] on a phone of [phoneW]×[phoneH] (any orientation), on a machine whose maximum is
     * [maxW]×[maxH]. [fullScreen] = the window is the immersive full-screen view.
     */
    fun target(r: Res, phoneW: Int, phoneH: Int, maxW: Int, maxH: Int, fullScreen: Boolean): Size {
        val long = maxOf(phoneW, phoneH).coerceAtLeast(1); val short = minOf(phoneW, phoneH).coerceAtLeast(1)
        return when (r) {
            Res.NATIVE -> Size(maxW, maxH)
            Res.LANDSCAPE -> fit(long, short, maxW, maxH)
            Res.PORTRAIT -> fit(short, long, maxW, maxH)
            Res.AUTO -> if (fullScreen) fit(long, short, maxW, maxH) else Size(maxW, maxH)
        }
    }

    /** True when the machine is not at [want] yet (a few pixels off counts as there). */
    fun needsChange(current: Size?, want: Size): Boolean =
        current == null || kotlin.math.abs(current.w - want.w) > 8 || kotlin.math.abs(current.h - want.h) > 8
}
