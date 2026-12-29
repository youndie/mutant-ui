@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class, kotlin.wasm.ExperimentalWasmInterop::class)

package io.github.youndie.mutant.surface

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import kotlin.wasm.unsafe.UnsafeWasmMemoryApi
import kotlin.wasm.unsafe.WebAssembly
import kotlin.wasm.unsafe.wasmMemory
import kotlin.wasm.unsafe.withScopedMemoryAllocator

internal actual val lossBandInMemory: Boolean = true

/** Read from Skiko's memory in one block (B-158), where `readPixels` would come a byte a call. */
@OptIn(UnsafeWasmMemoryApi::class)
internal actual fun readImagePixels(
    image: ImageBitmap,
    into: IntArray,
) {
    val b = image.asSkiaBitmap()
    val pm = b.peekPixels()
    // Compose's bitmaps are Skia's N32: RGBA or BGRA by platform, premultiplied, rows packed.
    val type = pm?.info?.colorType
    val direct =
        pm != null && (type == ColorType.RGBA_8888 || type == ColorType.BGRA_8888) &&
            pm.info.colorAlphaType == ColorAlphaType.PREMUL && pm.rowBytes == b.width * 4
    if (pm == null || !direct) {
        pm?.close()
        val info = ImageInfo(b.width, b.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
        val bytes = b.readPixels(info, b.width * 4, 0, 0) ?: return
        for (i in into.indices) {
            into[i] = (bytes[4 * i].toInt() and 255) or ((bytes[4 * i + 1].toInt() and 255) shl 8) or
                ((bytes[4 * i + 2].toInt() and 255) shl 16) or ((bytes[4 * i + 3].toInt() and 255) shl 24)
        }
        return
    }
    val source = pm.addr
    pm.close()
    val n = minOf(into.size, b.width * b.height)
    withScopedMemoryAllocator { allocator ->
        val target = allocator.allocate(n * 4)
        copyFromSkiko(loadedWasm, wasmMemory, source, target.address.toInt(), n * 4)
        if (type == ColorType.BGRA_8888) {
            for (i in 0 until n) {
                val v = (target + 4 * i).loadInt()
                into[i] = (v and 0xFF00FF00.toInt()) or ((v and 0xFF) shl 16) or ((v ushr 16) and 0xFF)
            }
        } else {
            for (i in 0 until n) into[i] = (target + 4 * i).loadInt()
        }
    }
}

internal actual fun imageOfPixels(
    px: IntArray,
    width: Int,
    height: Int,
): ImageBitmap = bandImageOf(px, width, height).image()

internal actual fun bandImageOf(
    px: IntArray,
    width: Int,
    height: Int,
): BandImage = BandInSkiko(width, height).also { it.put(px, 0, 0, width, height) }

/** In a bitmap's pixels in Skiko's memory, each put in one block (B-157's way); immutable once drawn, so drawing it does not copy it. */
private class BandInSkiko(
    private val width: Int,
    height: Int,
) : BandImage {
    private val bitmap =
        Bitmap().also {
            it.allocPixels(ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL), width * 4)
        }
    private val address =
        if (width * height == 0) {
            0
        } else {
            val pixmap = checkNotNull(bitmap.peekPixels()) { "a bitmap just allocated has its pixels" }
            pixmap.addr.also { pixmap.close() }
        }

    @OptIn(UnsafeWasmMemoryApi::class)
    override fun put(
        px: IntArray,
        x0: Int,
        y0: Int,
        x1: Int,
        y1: Int,
    ) {
        val w = x1 - x0
        val h = y1 - y0
        if (w <= 0 || h <= 0) return
        withScopedMemoryAllocator { allocator ->
            val source = allocator.allocate(w * h * 4)
            var to = 0
            for (y in y0 until y1) {
                for (i in y * width + x0 until y * width + x1) {
                    (source + to).storeInt(px[i])
                    to += 4
                }
            }
            copyRowsIntoSkiko(
                loadedWasm,
                wasmMemory,
                source.address.toInt(),
                address + (y0 * width + x0) * 4,
                w * 4,
                width * 4,
                h,
            )
        }
    }

    override fun image(): ImageBitmap {
        bitmap.notifyPixelsChanged()
        bitmap.setImmutable()
        return bitmap.asComposeImageBitmap()
    }
}

/** [rows] rows of [size] bytes, one after another from [source] in this module's memory [own], to [target] in Skiko's, [stride] apart. */
@JsFun(
    "(skiko, own, source, target, size, stride, rows) => {" +
        " const to = new Uint8Array(skiko._.memory.buffer), from = new Uint8Array(own.buffer);" +
        " if (size === stride) { to.set(from.subarray(source, source + size * rows), target); return; }" +
        " for (let y = 0; y < rows; y++) to.set(from.subarray(source + y * size, source + (y + 1) * size), target + y * stride); }",
)
private external fun copyRowsIntoSkiko(
    skiko: JsAny,
    own: WebAssembly.Memory,
    source: Int,
    target: Int,
    size: Int,
    stride: Int,
    rows: Int,
)

/** [size] bytes from [source] in Skiko's memory to [target] in this module's memory [own] (see [copyIntoSkiko]). */
@JsFun(
    "(skiko, own, source, target, size) => new Uint8Array(own.buffer, target, size)" +
        ".set(new Uint8Array(skiko._.memory.buffer, source, size))",
)
private external fun copyFromSkiko(
    skiko: JsAny,
    own: WebAssembly.Memory,
    source: Int,
    target: Int,
    size: Int,
)
