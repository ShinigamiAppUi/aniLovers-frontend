package app.anilovers.media.anime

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
 * Fase 1: pilihan kualitas & server dari dalam player.
 *
 * Server dipilih otomatis saat episode dibuka, dan sheet ini yang dipakai untuk
 * menggantinya tanpa keluar dari player. "Ganti server anime" membuka dialog
 * sumber lama agar user tetap bisa pindah source/situs.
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
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }

        content.addView(TextView(ctx).apply {
            text = "Kualitas & Server"
            textSize = 18f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(4))
        })

        currentServer?.let { active ->
            content.addView(TextView(ctx).apply {
                text = "Aktif: $active"
                textSize = 12f
                alpha = 0.7f
                setPadding(0, 0, 0, dp(12))
            })
        }

        val servers = videoExtractors.filter { it.videos.isNotEmpty() }
        if (servers.isEmpty()) {
            content.addView(TextView(ctx).apply {
                text = "Belum ada server untuk episode ini."
                textSize = 14f
                setPadding(0, dp(8), 0, dp(8))
            })
        } else {
            servers.forEach { extractor ->
                val serverName = extractor.server.name
                val isActiveServer = serverName.equals(currentServer, ignoreCase = true)

                content.addView(TextView(ctx).apply {
                    text = if (isActiveServer) "● $serverName" else "○ $serverName"
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding(0, dp(12), 0, dp(4))
                })

                extractor.videos.forEachIndexed { index, video ->
                    val isActive = isActiveServer && index == currentVideo
                    content.addView(TextView(ctx).apply {
                        text = (if (isActive) "✓ " else "    ") + videoLabel(video)
                        textSize = 15f
                        setPadding(dp(8), dp(10), dp(8), dp(10))
                        isClickable = true
                        setOnClickListener {
                            onStreamSelected?.invoke(serverName, index)
                            dismissAllowingStateLoss()
                        }
                    })
                }
            }
        }

        content.addView(TextView(ctx).apply {
            text = "Ganti server anime…"
            textSize = 14f
            setPadding(dp(8), dp(16), dp(8), dp(8))
            isClickable = true
            setOnClickListener {
                dismissAllowingStateLoss()
                onOpenServerSelector?.invoke()
            }
        })

        return ScrollView(ctx).apply { addView(content) }
    }

    private fun videoLabel(video: Video): String {
        val quality = video.quality
        val note = video.extraNote
        return when {
            quality != null && !note.isNullOrBlank() -> "${quality}p · $note"
            quality != null -> "${quality}p"
            !note.isNullOrBlank() -> note
            else -> "Stream"
        }
    }
}
