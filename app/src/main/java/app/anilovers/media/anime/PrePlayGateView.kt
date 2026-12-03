package app.anilovers.media.anime

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.isVisible
import app.anilovers.R

/**
 * Fase 2: nilai gate countdown.
 *
 * Untuk sekarang masih konstanta. Saat config backend siap, ganti isi object ini
 * dengan nilai dari sumber remote (mis. PrefManager/RemoteConfig) tanpa menyentuh
 * [PrePlayGateView].
 */
object PrePlayGateConfig {

    /** Durasi total default (detik). Wibuku house ad default = 90 detik. */
    const val DEFAULT_TOTAL_SECONDS = 90

    /** Tombol "Lewati" default aktif setelah N detik ini. */
    const val DEFAULT_SKIP_AFTER_SECONDS = 5

    /** Durasi total yang bisa di-override dari config backend (fallback default). */
    @Volatile var totalSeconds: Int = DEFAULT_TOTAL_SECONDS

    /** Skip-after yang bisa di-override dari config backend (fallback default). */
    @Volatile var skipAfterSeconds: Int = DEFAULT_SKIP_AFTER_SECONDS
}

/**
 * Layar pra-putar (gate) di atas player: ring progress + angka countdown, lalu
 * tombol "Lewati" yang muncul setelah [PrePlayGateConfig.SKIP_AFTER_SECONDS].
 *
 * Tampilan mengikuti dialog countdown Wibuku (ring 120dp, angka besar di tengah,
 * tombol pil kecil di bawah).
 */
class PrePlayGateView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val progressBar: ProgressBar
    private val countdownText: TextView
    private val skipButton: TextView

    private var animator: ValueAnimator? = null
    private var onFinished: (() -> Unit)? = null
    private var finished = false

    init {
        LayoutInflater.from(context).inflate(R.layout.view_preplay_gate, this, true)
        progressBar = findViewById(R.id.gate_progress)
        countdownText = findViewById(R.id.gate_countdown)
        skipButton = findViewById(R.id.gate_skip)
        skipButton.setOnClickListener { finish() }
    }

    /**
     * Mulai countdown. [onFinished] dipanggil tepat sekali, baik karena habis
     * maupun karena tombol "Lewati" ditekan.
     */
    fun start(
        totalSeconds: Int = PrePlayGateConfig.totalSeconds,
        skipAfterSeconds: Int = PrePlayGateConfig.skipAfterSeconds,
        onFinished: () -> Unit
    ) {
        val total = totalSeconds.coerceAtLeast(1)
        val skipAfter = skipAfterSeconds.coerceIn(0, total)
        this.onFinished = onFinished
        finished = false
        isVisible = true
        progressBar.progress = 0
        countdownText.text = total.toString()
        setSkipState(unlockIn = skipAfter, ready = skipAfter <= 0)

        animator?.cancel()
        animator = ValueAnimator.ofInt(0, 1000).apply {
            duration = total * 1000L
            interpolator = LinearInterpolator()
            addUpdateListener { valueAnimator ->
                val fraction = (valueAnimator.animatedValue as Int) / 1000f
                val elapsed = (fraction * total).toInt()
                progressBar.progress = (fraction * 100).toInt()
                countdownText.text = (total - elapsed).coerceAtLeast(0).toString()
                val unlockIn = skipAfter - elapsed
                setSkipState(unlockIn = unlockIn, ready = unlockIn <= 0)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) = finish()
            })
            start()
        }
    }

    private fun setSkipState(unlockIn: Int, ready: Boolean) {
        skipButton.isEnabled = ready
        skipButton.alpha = if (ready) 1f else 0.5f
        skipButton.text = if (ready) {
            context.getString(R.string.preplay_gate_skip)
        } else {
            context.getString(R.string.preplay_gate_skip_in, unlockIn)
        }
    }

    private fun finish() {
        if (finished) return
        finished = true
        animator?.cancel()
        animator = null
        isVisible = false
        onFinished?.invoke()
        onFinished = null
    }

    /** Batalkan countdown tanpa memanggil onFinished (pemanggil yang mengatur kelanjutan). */
    fun cancel() {
        if (finished) {
            animator?.cancel()
            animator = null
            isVisible = false
            return
        }
        finished = true
        animator?.cancel()
        animator = null
        isVisible = false
        onFinished = null
    }

    override fun onDetachedFromWindow() {
        if (!finished) {
            finished = true
            animator?.cancel()
            animator = null
            isVisible = false
            val cb = onFinished
            onFinished = null
            cb?.invoke()
        } else {
            animator?.cancel()
            animator = null
        }
        super.onDetachedFromWindow()
    }
}
