package app.anilovers.media.anime

import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.anilovers.connections.anilist.Anilist
import app.anilovers.connections.comments.Comment
import app.anilovers.connections.comments.CommentsAPI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Fase 1: komentar di bawah player (mode potret).
 *
 * Memakai CommentsAPI langsung supaya tidak bergantung pada MediaDetailsActivity.
 */
class PlayerCommentsView(context: Context) : FrameLayout(context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val adapter = CommentAdapter()
    private val listView = RecyclerView(context)
    private val statusView = TextView(context)
    private val input = EditText(context)
    private val sendButton = TextView(context)

    private var mediaId = -1
    private var loading = false

    init {
        val root = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        addView(root)

        root.addView(TextView(context).apply {
            text = "Komentar"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(16), dp(12), dp(16), dp(8))
        })

        listView.layoutManager = LinearLayoutManager(context)
        listView.adapter = adapter
        root.addView(listView, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        statusView.apply {
            text = "Memuat komentar…"
            textSize = 14f
            alpha = 0.7f
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        root.addView(statusView, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val inputRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(8), dp(12), dp(12))
            isVisible = Anilist.userid != null
        }
        input.apply {
            hint = "Tulis komentar…"
            textSize = 14f
            maxLines = 3
        }
        inputRow.addView(input, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        sendButton.apply {
            text = "Kirim"
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnClickListener { postComment() }
        }
        inputRow.addView(sendButton)
        root.addView(inputRow)
    }

    fun setup(anilistMediaId: Int) {
        if (anilistMediaId <= 0 || mediaId == anilistMediaId) return
        mediaId = anilistMediaId
        loadComments()
    }

    fun loadComments() {
        if (mediaId <= 0 || loading) return
        loading = true
        statusView.apply {
            text = "Memuat komentar…"
            isVisible = true
        }
        scope.launch {
            val comments = request(emptyList<Comment>()) {
                CommentsAPI.getCommentsForId(mediaId, page = 1, tag = null, sort = "newest")
                    ?.comments?.filter { it.deleted != true }
            }
            loading = false
            adapter.submit(comments)
            statusView.apply {
                text = "Belum ada komentar."
                isVisible = comments.isEmpty()
            }
            listView.isVisible = comments.isNotEmpty()
        }
    }

    private fun postComment() {
        val text = input.text?.toString()?.trim().orEmpty()
        if (text.isEmpty() || mediaId <= 0) return
        if (Anilist.userid == null) {
            Toast.makeText(context, "Login Anilist dulu untuk berkomentar", Toast.LENGTH_SHORT).show()
            return
        }
        input.setText("")
        sendButton.isEnabled = false
        scope.launch {
            val comment = request<Comment?>(null) { CommentsAPI.comment(mediaId, null, text, null) }
            sendButton.isEnabled = true
            if (comment == null) {
                Toast.makeText(context, "Komentar gagal dikirim", Toast.LENGTH_SHORT).show()
            } else {
                loadComments()
            }
        }
    }

    private suspend fun <T> request(fallback: T, call: suspend () -> T?): T =
        withContext(Dispatchers.IO) {
            try {
                call() ?: fallback
            } catch (_: Exception) {
                fallback
            }
        }

    fun release() {
        scope.cancel()
        listView.adapter = null
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private inner class CommentAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        private val items = mutableListOf<Comment>()

        @Suppress("NotifyDataSetChanged")
        fun submit(comments: List<Comment>) {
            items.clear()
            items.addAll(comments)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val row = TextView(parent.context).apply {
                textSize = 14f
                setPadding(dp(16), dp(8), dp(16), dp(8))
            }
            return object : RecyclerView.ViewHolder(row) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val comment = items.getOrNull(position) ?: return
            val header = "${comment.username} · ${comment.timestamp.replace("T", " ").take(16)}\n"
            val text = SpannableString(header + comment.content)
            text.setSpan(StyleSpan(Typeface.BOLD), 0, header.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            (holder.itemView as TextView).text = text
        }

        override fun getItemCount(): Int = items.size
    }
}
