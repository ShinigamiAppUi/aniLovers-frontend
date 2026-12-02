#!/usr/bin/env python3
"""Fase 1 lanjutan: video 16:9 di potret dengan komentar mengisi sisa layar.

Hanya menyentuh file Kotlin; perubahan workflow (beta.yml) di-commit terpisah lewat
API karena GITHUB_TOKEN di runner tidak diizinkan mengubah file workflow.
"""
import pathlib
import sys

ACTIVITY = "app/src/main/java/app/anilovers/media/anime/MpvPlayerActivity.kt"

OLD_VISIBILITY = '''    private fun updateCommentsPanelVisibility() {
        val panel = commentsPanel ?: return
        val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        binding.playerCommentsContainer.isVisible = portrait && !isInPipMode()
        if (portrait) panel.loadComments()
    }
'''

NEW_VISIBILITY = '''    private fun updateCommentsPanelVisibility() {
        val panel = commentsPanel
        val portrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        val showComments = panel != null && portrait && !isInPipMode()
        binding.playerCommentsContainer.isVisible = showComments
        applyPlayerLayout(showComments)
        if (showComments) panel?.loadComments()
    }

    /**
     * Fase 1: di potret video dipatok 16:9 di atas dan komentar mengisi sisa layar
     * (mengikuti layar stream Wibuku). Di lanskap atau PiP video kembali penuh.
     */
    private fun applyPlayerLayout(showComments: Boolean) {
        val lp = binding.playerView.layoutParams as LinearLayout.LayoutParams
        if (showComments) {
            lp.height = (resources.displayMetrics.widthPixels * 9f / 16f).toInt()
            lp.weight = 0f
        } else {
            lp.height = 0
            lp.weight = 1f
        }
        binding.playerView.layoutParams = lp
    }
'''

p = pathlib.Path(ACTIVITY)
if not p.exists():
    sys.exit(f"missing file: {ACTIVITY}")

text = p.read_text(encoding="utf-8")
if "applyPlayerLayout" in text:
    print("sudah diterapkan, dilewati")
    sys.exit(0)

for old, new, expected in [
    (
        "import android.widget.TextView\n",
        "import android.widget.LinearLayout\nimport android.widget.TextView\n",
        1,
    ),
    (OLD_VISIBILITY, NEW_VISIBILITY, 1),
]:
    found = text.count(old)
    if found != expected:
        sys.exit(f"konteks tidak cocok ({found} != {expected}) untuk {old[:70]!r}")
    text = text.replace(old, new)

p.write_text(text, encoding="utf-8")
print("MpvPlayerActivity: video 16:9 diterapkan")
