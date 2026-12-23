package app.musicapp.source

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException

private const val BROWSER = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:153.0) Gecko/20100101 Firefox/153.0"

/** Sends the requests of NewPipeExtractor. */
internal class NewPipeHttp(private val http: OkHttpClient) : Downloader() {
    override fun execute(request: Request): Response {
        val builder = okhttp3.Request.Builder()
            .url(request.url())
            .method(request.httpMethod(), request.dataToSend()?.toRequestBody())
            .header("User-Agent", BROWSER)

        for ((name, values) in request.headers()) {
            builder.removeHeader(name)
            values.forEach { builder.addHeader(name, it) }
        }

        http.newCall(builder.build()).execute().use { answer ->
            if (answer.code == 403 || answer.code == 429) {
                throw ReCaptchaException("HTTP ${answer.code}", request.url())
            }

            return Response(
                answer.code,
                answer.message,
                answer.headers.toMultimap(),
                answer.body.string(),
                answer.request.url.toString(),
            )
        }
    }
}
