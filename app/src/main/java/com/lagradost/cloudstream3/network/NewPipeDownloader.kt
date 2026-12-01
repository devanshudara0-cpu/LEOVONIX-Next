package com.lagradost.cloudstream3.network

import com.lagradost.cloudstream3.USER_AGENT
import com.leovonix.app.data.Network
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

object NewPipeOkHttpDownloader : Downloader() {
    override fun execute(request: Request): Response {
        val builder = okhttp3.Request.Builder()
            .url(request.url())
            .header("User-Agent", USER_AGENT)

        request.headers().forEach { (key, values) ->
            builder.removeHeader(key)
            values.forEach { value -> builder.addHeader(key, value) }
        }

        val dataToSend = request.dataToSend()
        when (request.httpMethod()) {
            "GET", "HEAD" -> builder.method(request.httpMethod(), null)
            else -> builder.method(request.httpMethod(), (dataToSend ?: ByteArray(0)).toRequestBody())
        }

        Network.client.newCall(builder.build()).execute().use { resp ->
            if (resp.code == 429) {
                throw ReCaptchaException("reCaptcha Challenge requested", request.url())
            }
            val body = resp.body?.string().orEmpty()
            return Response(
                resp.code,
                resp.message,
                resp.headers.toMultimap(),
                body,
                resp.request.url.toString()
            )
        }
    }
}
