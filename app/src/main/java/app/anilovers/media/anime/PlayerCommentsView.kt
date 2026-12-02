package app.anilovers.media.anime

import android.content.Context
import android.graphics.Typeface
import android.view.View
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
    private val emptyView = TextView(context)
    private val progressView = TextView(context)
    private val input = EditText(context)
    private val sendButton = TextView(context)

    private var mediaId = -1
    private var loading = false

    init {
        val density = resources.displayMetrics.density

        fun dp(value: Int) = (value * density).toInt()

        setBackgroundColor(resolveColorAttr(com.google.android.material.R.attr.colorSurface))

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        addView(root, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        root.addView(TextView(context).apply {
            text = "Komentar"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(16), dp(12), dp(16), dp(8))
        })

        listView.layoutManager = LinearLayoutManager(context)
        listView.adapter = adapter
        listView.setPadding(0, 0, 0, dp(8))
        listView.clipToPadding = false
        root.addView(listView, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        emptyView.text = "Belum ada komentar."
        emptyView.textSize = 14f
        emptyView.alpha = 0.7f
        emptyView.setPadding(dp(16), dp(16), dp(16), dp(16))
        root.addView(
            emptyView,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        )

        progressView.text = "Memuat komentar…"
        progressView.textSize = 14f
        progressView.alpha = 0.7f
        progressView.setPadding(dp(16), dp(8), dp(16), dp(8))
        root.addView(
            progressView,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        )

        val inputRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(8), dp(12), dp(12))
            isVisible = Anilist.userid != null
        }
        input.setHint("Tulis komentar…")
        input.textSize = 14f
        input.maxLines = 3
        inputRow.addView(
            input,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )

        sendButton.text = "Kirim"
        sendButton.textSize = 14f
        sendButton.setTypeface(sendButton.typeface, Typeface.BOLD)
        sendButton.setPadding(dp(16), dp(12), dp(16), dp(12))
        sendButton.setOnClickListener { postComment() }
        inputRow.addView(sendButton)

        root.addView(
            inputRow,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )
    }

    fun setup(anilistMediaId: Int) {
        if (anilistMediaId <= 0 || mediaId == anilistMediaId) return
        mediaId = anilistMediaId
        adapter.submit(emptyList())
        loadComments()
    }

    fun loadComments() {
        if (mediaId <= 0 || loading) return
        loading = true
        progressView.isVisible = true
        emptyView.isVisible = false
        scope.launch {
            val response = withContext(Dispatchers.IO) {
                try {
                    CommentsAPI.getCommentsForId(mediaId, page = 1, tag = null, sort = "newest")
                } catch (e: Exception) {
                    null
                }
            }
            loading = false
            progressView.isVisible = false
            val comments = response?.comments?.filter { it.deleted != true }.orEmpty()
            adapter.submit(comments)
            emptyView.isVisible = comments.isEmpty()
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
            val comment = withContext(Dispatchers.IO) {
                try {
                    CommentsAPI.comment(mediaId, null, text, null)
                } catch (e: Exception) {
                    null
                }
            }
            sendButton.isEnabled = true
            if (comment == null) {
                Toast.makeText(context, "Komentar gagal dikirim", Toast.LENGTH_SHORT).show()
            } else {
                loadComments()
            }
        }
    }

    fun release() {
        scope.cancel()
        listView.adapter = null
    }

    private fun resolveColorAttr(attr: Int): Int {
        val typedArray = context.obtainStyledAttributes(intArrayOf(attr))
        val color = typedArray.getColor(0, 0)
        typedArray.recycle()
        return color
    }

    private inner class CommentAdapter : RecyclerView.Adapter<CommentAdapter.Holder>() {
        private val items = mutableListOf<Comment>()

        @Suppress("NotifyDataSetChanged")
        fun submit(comments: List<Comment>) {
            items.clear()
            items.addAll(comments)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val ctx = parent.context
            val density = resources.displayMetrics.density

            fun dp(value: Int) = (value * density).toInt()

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(8), dp(16), dp(8))
            }
            val author = TextView(ctx).apply {
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
            }
            val meta = TextView(ctx).apply {
                textSize = 11f
                alpha = 0.6f
            }
            val body = TextView(ctx).apply {
                textSize = 14f
                setPadding(0, dp(2), 0, 0)
            }
            row.addView(author)
            row.addView(meta)
            row.addView(body)
            return Holder(row, author, meta, body)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val comment = items.getOrNull(position) ?: return
            holder.author.text = comment.username
            holder.meta.text = comment.timestamp.replace("T", " ").take(16)
            holder.body.text = comment.content
        }

        override fun getItemCount(): Int = items.size

        inner class Holder(
            itemView: View,
            val author: TextView,
            val meta: TextView,
            val body: TextView
        ) : RecyclerView.ViewHolder(itemView)
    }
}
