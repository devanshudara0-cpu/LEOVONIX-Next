package com.leovonix.app.data

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

object QrHelper {
    /** Build a QR bitmap for [text] (Resume-Everywhere handoff). */
    fun generate(text: String, size: Int = 400): Bitmap? = runCatching {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    for (x in 0 until size) {
            for (y in 0 until size) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
        }
    }
        bmp
    }.getOrNull()

    const val PREFIX = "leovonix://resume"

    fun encode(mediaId: String, source: String, positionMs: Long): String =
        "$PREFIX?tid=$mediaId&src=$source&t=$positionMs"

    /** Parse a scanned payload -> (mediaId, source, positionMs) or null. */
    fun decode(text: String): Triple<String, String, Long>? {
        if (!text.startsWith(PREFIX)) return null
        val q = text.substringAfter('?')
        val params = q.split('&').mapNotNull {
            val kv = it.split('=', limit = 2)
            if (kv.size == 2) kv[0] to kv[1] else null
        }.toMap()
        val tid = params["tid"] ?: return null
        val src = params["src"] ?: ""
        val t = params["t"]?.toLongOrNull() ?: 0L
        return Triple(tid, src, t)
    }
}