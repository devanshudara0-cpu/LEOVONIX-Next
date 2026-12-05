package com.leovonix.app.data

import android.content.Context
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File

object ClipHelper {
    /** Cut [startMs..startMs+durationMs] from [url], burn LEOVONIX watermark, return output file. */
    fun clip(context: Context, url: String, startMs: Long, durationMs: Long, title: String): File? {
        val safeTitle = title.replace(Regex("[^a-zA-Z0-9.-]"), "_").trim('_').ifBlank { "clip" }
        val out = File(context.getExternalFilesDir(null), "${safeTitle}_${System.currentTimeMillis() % 10000}.mp4")
        val start = startMs / 1000.0
        val dur = durationMs / 1000.0
        val args = listOf(
            "-y",
            "-ss", start.toString(),
            "-i", url,
            "-t", dur.toString(),
            "-vf", "drawtext=text='LEOVONIX':fontcolor=white@0.5:fontsize=24:x=10:y=10",
            "-c:a", "copy",
            "-c:v", "libx264",
            "-preset", "ultrafast",
            out.absolutePath
        )
        return runCatching {
            val session = FFmpegKit.executeWithArguments(args.toTypedArray())
            if (ReturnCode.isSuccess(session.returnCode)) out else null
        }.getOrNull()
    }
}