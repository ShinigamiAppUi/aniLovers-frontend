#!/usr/bin/env python3
"""Fase 1 wiring: player potret + pilih kualitas/server di dalam player.

File MediaDetailsViewModel.kt dan MpvPlayerActivity.kt terlalu besar untuk diunggah
utuh lewat API, jadi perubahan kecilnya diterapkan langsung di runner GitHub Actions
dengan exact string replacement yang ber-assert (gagal keras kalau konteksnya tidak
cocok, supaya tidak pernah menghasilkan kode setengah jadi).
"""
import pathlib
import sys

VIEW_MODEL = "app/src/main/java/app/anilovers/media/MediaDetailsViewModel.kt"
ACTIVITY = "app/src/main/java/app/anilovers/media/anime/MpvPlayerActivity.kt"


def apply(path: str, marker: str, edits):
    p = pathlib.Path(path)
    if not p.exists():
        sys.exit(f"missing file: {path}")
    text = p.read_text(encoding="utf-8")
    if marker in text:
        print(f"{path}: sudah diterapkan, dilewati")
        return False
    for old, new, expected in edits:
        found = text.count(old)
        if found != expected:
            sys.exit(
                f"{path}: konteks tidak cocok ({found} != {expected}) untuk {old[:70]!r}"
            )
        text = text.replace(old, new)
    p.write_text(text, encoding="utf-8")
    print(f"{path}: {len(edits)} perubahan diterapkan")
    return True


VIEW_MODEL_FUNCS = '''    /**
     * Fase 1: tap episode langsung membuka player (mode potret) dengan server terbaik.
     * Kualitas/server tetap bisa diganti dari dalam player.
     */
    private fun launchBestEpisodeStream(media: Media, epKey: String) {
        val context = currContext() ?: return
        val ep = media.anime?.episodes?.getEpisode(epKey) ?: return
        val selectedKey = media.anime?.episodes?.getEpisodeKey(epKey) ?: epKey
        media.anime?.selectedEpisode = selectedKey
        Handler(Looper.getMainLooper()).post {
            MainScope().launch(Dispatchers.IO) {
                try {
                    val sourceIndex = media.selected?.sourceIndex ?: 0
                    val extractor = resolveBestExtractor(ep, sourceIndex)
                    val bestVideo = extractor?.let { best ->
                        val sourceName = watchSources?.get(sourceIndex)?.name
                        Helper.findBestVideoForDownload(
                            best.videos,
                            PrefManager.getPreferredDownloadResolutions(sourceName)
                        ) ?: best.videos.firstOrNull()
                    }
                    if (extractor == null || bestVideo == null) {
                        withContext(Dispatchers.Main) {
                            snackString(context.getString(R.string.stream_selection_empty))
                        }
                        return@launch
                    }
                    ep.selectedExtractor = extractor.server.name
                    ep.selectedVideo = extractor.videos.indexOf(bestVideo).coerceAtLeast(0)
                    media.anime?.episodes?.get(selectedKey)?.let { stored ->
                        stored.selectedExtractor = ep.selectedExtractor
                        stored.selectedVideo = ep.selectedVideo
                    }
                    withContext(Dispatchers.Main) {
                        MpvPlayerActivity.media = media
                        MpvPlayerActivity.initialized = true
                        context.startActivity(Intent(context, MpvPlayerActivity::class.java))
                    }
                } catch (e: Exception) {
                    Logger.log(e)
                }
            }
        }
    }

    private suspend fun resolveBestExtractor(ep: Episode, sourceIndex: Int): VideoExtractor? {
        if (!ep.allStreams || ep.extractors.isNullOrEmpty()) {
            loadEpisodeVideos(ep, sourceIndex, post = false)
        }
        return ep.extractors?.firstOrNull { it.isPreferred && it.videos.isNotEmpty() }
            ?: ep.extractors?.firstOrNull { it.videos.isNotEmpty() }
    }

'''

ACTIVITY_FUNCS = '''    private fun openStreamSelector() {
        if (!this::episode.isInitialized || supportFragmentManager.isStateSaved) return
        val extractors = episode.extractors.orEmpty().filter { it.videos.isNotEmpty() }
        if (extractors.isEmpty()) {
            toast("Belum ada server untuk episode ini")
            sourceClick()
            return
        }
        if (playerManager.isInitialized) playerManager.pause()
        StreamSelectorBottomSheet().apply {
            videoExtractors = extractors
            currentServer = episode.selectedExtractor
            currentVideo = episode.selectedVideo
            onStreamSelected = { serverName, videoIndex -> switchStream(serverName, videoIndex) }
            onOpenServerSelector = { sourceClick() }
        }.show(supportFragmentManager, "streams")
    }

    /** Ganti kualitas/server tanpa keluar dari player; posisi tonton dipertahankan. */
    fun switchStream(serverName: String, videoIndex: Int) {
        if (!this::episode.isInitialized) return
        val shouldResume = !playerManager.isInitialized || playerManager.mpvView.playWhenReady
        val resumePosition = if (playerManager.isInitialized) {
            playerManager.mpvView.currentPosition.value
        } else {
            playbackPosition
        }
        playbackPosition = resumePosition
        targetStartPosition = resumePosition
        episode.selectedExtractor = serverName
        episode.selectedVideo = videoIndex
        val epKey = episodes.getEpisodeKey(episode.number) ?: episode.number
        media.anime?.episodes?.get(epKey)?.let { stored ->
            stored.selectedExtractor = serverName
            stored.selectedVideo = videoIndex
        }
        if (playerManager.isInitialized) releasePlayer()
        initPlayer()
        if (shouldResume) playerManager.play()
    }

    private fun setupCommentsPanel() {
        if (PrefManager.getVal<Int>(PrefName.CommentsEnabled) != 1) return
        if (media.id <= 0) return
        val panel = PlayerCommentsView(this)
        binding.playerCommentsContainer.addView(
            panel,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        panel.setup(media.id)
        commentsPanel = panel
        updateCommentsPanelVisibility()
    }

    private fun updateCommentsPanelVisibility() {
        val panel = commentsPanel ?: return
        val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        binding.playerCommentsContainer.isVisible = portrait && !isInPipMode()
        if (portrait) panel.loadComments()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateCommentsPanelVisibility()
    }

'''

view_model_edits = [
    (
        "import android.os.Handler\n",
        "import android.content.Intent\nimport android.os.Handler\n",
        1,
    ),
    (
        "import app.anilovers.parsers.AnimeSources\n",
        "import app.anilovers.download.video.Helper\n"
        "import app.anilovers.media.anime.MpvPlayerActivity\n"
        "import app.anilovers.parsers.AnimeSources\n",
        1,
    ),
    (
        "import kotlinx.coroutines.supervisorScope\n",
        "import kotlinx.coroutines.supervisorScope\nimport kotlinx.coroutines.withContext\n",
        1,
    ),
    (
        """                media.selected = this.loadSelected(media)
                val selector =
""",
        """                media.selected = this.loadSelected(media)
                if (launch == true && isDownload == false) {
                    // Fase 1: tap episode langsung buka player, server dipilih otomatis
                    launchBestEpisodeStream(media, episodes.first())
                    return@post
                }
                val selector =
""",
        1,
    ),
    (
        "\n    //Manga\n    var mangaReadSources",
        "\n" + VIEW_MODEL_FUNCS + "    //Manga\n    var mangaReadSources",
        1,
    ),
]

activity_edits = [
    (
        "    private var isTogetherStreamMode = false\n",
        "    private var isTogetherStreamMode = false\n"
        "    private var commentsPanel: PlayerCommentsView? = null\n",
        1,
    ),
    (
        "            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE\n",
        "            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT\n",
        1,
    ),
    (
        "        exoSource.setOnClickListener { sourceClick() }\n",
        "        exoSource.setOnClickListener { openStreamSelector() }\n",
        2,
    ),
    (
        "        setupDisplayAndSettings()\n",
        "        setupDisplayAndSettings()\n        setupCommentsPanel()\n",
        1,
    ),
    (
        "    private fun sourceClick() {\n",
        ACTIVITY_FUNCS + "    private fun sourceClick() {\n",
        1,
    ),
    (
        """    override fun onResume() {
        super.onResume()
        orientationListener?.enable()
        hideSystemBarsExtendView()
""",
        """    override fun onResume() {
        super.onResume()
        orientationListener?.enable()
        hideSystemBarsExtendView()
        updateCommentsPanelVisibility()
""",
        1,
    ),
    (
        """            pipReceiver = null
        }
        super.onDestroy()
""",
        """            pipReceiver = null
        }
        commentsPanel?.release()
        commentsPanel = null
        super.onDestroy()
""",
        1,
    ),
]

changed = False
changed |= apply(VIEW_MODEL, "launchBestEpisodeStream", view_model_edits)
changed |= apply(ACTIVITY, "openStreamSelector", activity_edits)
print("changed" if changed else "no-op")
