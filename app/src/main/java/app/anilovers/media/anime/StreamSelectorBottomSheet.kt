package app.anilovers.media.anime

import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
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
 * Fase 1: pilihan kualitas dari dalam player.
 *
 * Mengikuti bottom sheet "Kualitas" di aplikasi Wibuku: judul, lalu baris kualitas
 * (judul + deskripsi singkat, yang aktif bertanda centang). Server dipilih otomatis
 * saat episode dibuka; "Ganti server anime" membuka dialog sumber lama.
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
        val density = resources.displayMetrics.density

        fun dp(value: Int) = (value * density).toInt()

        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }

        content.addView(TextView(ctx).apply {
            text = "Kualitas"
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
        })

        content.addView(TextView(ctx).apply {
            text = "Pilih kualitas video. Bisa diganti kapan saja tanpa keluar dari player."
            textSize = 12f
            alpha = 0.7f
            setPadding(0, dp(4), 0, dp(8))
        })

        val servers = videoExtractors.filter { it.videos.isNotEmpty() }
        if (servers.isEmpty()) {
            content.addView(option(ctx, "Belum ada server untuk episode ini", null, false, null))
        }

        servers.forEach { extractor ->
            val serverName = extractor.server.name
            val isActiveServer = serverName.equals(currentServer, ignoreCase = true)

            content.addView(TextView(ctx).apply {
                text = if (isActiveServer) "Server: $serverName · aktif" else "Server: $serverName"
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                alpha = if (isActiveServer) 1f else 0.7f
                setPadding(0, dp(14), 0, dp(2))
            })

            extractor.videos.forEachIndexed { index, video ->
                val active = isActiveServer && index == currentVideo
                content.addView(
                    option(ctx, qualityTitle(video), qualityHint(video), active) {
                        onStreamSelected?.invoke(serverName, index)
                        dismissAllowingStateLoss()
                    }
                )
            }
        }

        content.addView(TextView(ctx).apply {
            text = "Ganti server anime…"
            textSize = 14f
            setPadding(dp(4), dp(18), dp(4), dp(8))
            isClickable = true
            setOnClickListener {
                dismissAllowingStateLoss()
                onOpenServerSelector?.invoke()
            }
        })

        return ScrollView(ctx).apply { addView(content) }
    }

    private fun option(
        ctx: Context,
        title: String,
        subtitle: String?,
        active: Boolean,
        onClick: (() -> Unit)?
    ): View {
        val density = resources.displayMetrics.density

        fun dp(value: Int) = (value * density).toInt()

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(12), dp(4), dp(12))
            isClickable = onClick != null
            if (onClick != null) setOnClickListener { onClick.invoke() }
        }

        row.addView(TextView(ctx).apply {
            text = if (active) "✓" else "•"
            textSize = 16f
            setPadding(0, 0, dp(12), 0)
            alpha = if (active) 1f else 0.6f
        })

        val column = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        column.addView(TextView(ctx).apply {
            text = title
            textSize = 15f
            setTypeface(typeface, if (active) Typeface.BOLD else Typeface.NORMAL)
        })
        subtitle?.let { hint ->
            column.addView(TextView(ctx).apply {
                text = hint
                textSize = 12f
                alpha = 0.65f
                setPadding(0, dp(2), 0, 0)
            })
        }
        row.addView(
            column,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        return row
    }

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
