package com.jefz.yt.extractor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo

object YtRepository {
    fun init() = NewPipe.init(JefzDownloader())
    private val yt get() = ServiceList.YouTube

    suspend fun search(q: String): List<StreamInfoItem> = withContext(Dispatchers.IO) {
        val info = SearchInfo.getInfo(yt, yt.searchQHFactory.fromQuery(q, listOf("videos"), ""))
        info.relatedItems.filterIsInstance<StreamInfoItem>()
    }

    /** Hanya mengambil stream mentah -> iklan tidak pernah dimuat. */
    suspend fun streamUrl(videoUrl: String): String = withContext(Dispatchers.IO) {
        val info = StreamInfo.getInfo(yt, videoUrl)
        if (info.hlsUrl.isNotBlank()) info.hlsUrl
        else info.videoStreams.maxByOrNull { it.height }?.content
            ?: error("Stream tidak ditemukan")
    }
}
