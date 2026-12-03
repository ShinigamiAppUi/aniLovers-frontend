package app.anilovers.media.anime

import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.anilovers.parsers.Video
import app.anilovers.parsers.VideoExtractor
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * Fase 1: sheet "Kualitas" di dalam player (gaya Wibuku).
 *
 * Server terbaik dipilih otomatis saat episode dibuka; sheet ini hanya untuk
 * mengganti kualitas/server tanpa keluar dari player.
 */
class StreamSelectorBottomSheet : BottomSheetDialogFragment() {

    var videoExtractors: List<VideoExtractor> = emptyList()
    var currentServer: String? = null
    var currentVideo: Int = 0
    var onStreamSelected: ((serverName: String, videoIndex: Int) -> Unit)? = null
    var onOpenServerSelector: (() -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }

        content.addView(text(ctx, "Kualitas", 18f, bold = true))

        val subtitle = text(
            ctx,
            "Pilih kualitas video. Bisa diganti kapan saja tanpa keluar dari player.",
            12f
        )
        subtitle.setPadding(0, dp(4), 0, dp(8))
        content.addView(subtitle)

        val servers = videoExtractors.filter { it.videos.isNotEmpty() }
        if (servers.isEmpty()) {
            content.addView(text(ctx, "Belum ada server untuk episode ini", 14f))
        }

        servers.forEach { extractor ->
            val serverName = extractor.server.name
            val activeServer = serverName.equals(currentServer, ignoreCase = true)

            val header = text(ctx, "Server: $serverName", 12f, bold = activeServer)
            header.setPadding(0, dp(14), 0, dp(2))
            content.addView(header)

            extractor.videos.forEachIndexed { index, video ->
                val active = activeServer && index == currentVideo
                content.addView(
                    qualityRow(ctx, video, active) {
                        onStreamSelected?.invoke(serverName, index)
                        dismissAllowingStateLoss()
                    }
                )
            }
        }

        val changeServer = text(ctx, "Ganti server anime…", 14f)
        changeServer.setPadding(dp(4), dp(18), dp(4), dp(8))
        changeServer.setOnClickListener {
            dismissAllowingStateLoss()
            onOpenServerSelector?.invoke()
        }
        content.addView(changeServer)

        return ScrollView(ctx).apply { addView(content) }
    }

    private fun qualityRow(ctx: Context, video: Video, active: Boolean, onClick: () -> Unit): View {
        val title = (if (active) "✓ " else "• ") + qualityTitle(video)
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(12), dp(4), dp(12))
            setOnClickListener { onClick() }
        }
        column.addView(text(ctx, title, 15f, bold = active))
        qualityHint(video)?.let { hint ->
            val hintView = text(ctx, hint, 12f)
            hintView.setPadding(0, dp(2), 0, 0)
            column.addView(hintView)
        }
        return column
    }

    private fun text(ctx: Context, value: String, size: Float, bold: Boolean = false): TextView =
        TextView(ctx).apply {
            text = value
            textSize = size
            alpha = if (bold) 1f else 0.7f
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun qualityTitle(video: Video): String {
        val quality = video.quality
        val note = video.extraNote
        return when {
            quality != null -> "Kualitas ${quality}P"
            !note.isNullOrBlank() -> note
            else -> "Stream"
        }
    }

    private fun qualityHint(video: Video): String? {
        val quality = video.quality ?: return video.extraNote
        val note = video.extraNote
        val base = when {
            quality >= 1080 -> "Kualitas tertinggi, butuh internet cepat"
            quality >= 720 -> "Kualitas sedang, streaming lumayan cepat"
            quality >= 480 -> "Kualitas rendah, hemat kuota"
            else -> "Streaming ringan"
        }
        return if (note.isNullOrBlank()) base else "$base · $note"
    }
}
