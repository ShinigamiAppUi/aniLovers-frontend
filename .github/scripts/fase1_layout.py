#!/usr/bin/env python3
"""Fase 1 lanjutan: video 16:9 di potret + perbaikan workflow build.

- MpvPlayerActivity: video dipatok 16:9 saat komentar tampil (potret), penuh di lanskap.
- beta.yml: izin actions: read (artifact download), JDK 21 sesuai jvmToolchain(21),
  log Gradle ditee dan error kompilasi diringkas jadi annotation.
"""
import pathlib
import sys

ACTIVITY = "app/src/main/java/app/anilovers/media/anime/MpvPlayerActivity.kt"
BETA = ".github/workflows/beta.yml"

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

OLD_GRADLE = '''      run: |
        if [ "$GITHUB_REPO_VAL" == "rebelonion/Dantotsu" ]; then
          ./gradlew assembleGoogleAlpha \\
            -Pandroid.injected.signing.store.file="$GITHUB_WORKSPACE/key.keystore" \\
            -Pandroid.injected.signing.store.password="$KEYSTORE_PASSWORD_VAL" \\
            -Pandroid.injected.signing.key.alias="$KEY_ALIAS_VAL" \\
            -Pandroid.injected.signing.key.password="$KEY_PASSWORD_VAL"
        else
          ./gradlew assembleGoogleAlpha
        fi
'''

NEW_GRADLE = '''      run: |
        set -o pipefail
        if [ "$GITHUB_REPO_VAL" == "rebelonion/Dantotsu" ]; then
          ./gradlew assembleGoogleAlpha \\
            -Pandroid.injected.signing.store.file="$GITHUB_WORKSPACE/key.keystore" \\
            -Pandroid.injected.signing.store.password="$KEYSTORE_PASSWORD_VAL" \\
            -Pandroid.injected.signing.key.alias="$KEY_ALIAS_VAL" \\
            -Pandroid.injected.signing.key.password="$KEY_PASSWORD_VAL" \\
            2>&1 | tee gradle-build.log
        else
          ./gradlew assembleGoogleAlpha 2>&1 | tee gradle-build.log
        fi
'''

ERROR_STEP = '''    - name: Ringkas error kompilasi
      if: failure() && env.SKIP_BUILD != 'true'
      shell: bash
      run: |
        [ -f gradle-build.log ] || exit 0
        grep -nE '^e: |^FAILURE:|What went wrong|^Caused by' gradle-build.log | head -80
        grep -E '^e: ' gradle-build.log | head -10 | while IFS= read -r line; do
          echo "::error title=Kotlin::${line}"
        done

'''


def patch(path: str, marker: str, edits):
    p = pathlib.Path(path)
    if not p.exists():
        sys.exit(f"missing file: {path}")
    text = p.read_text(encoding="utf-8")
    if marker in text:
        print(f"{path}: sudah diterapkan, dilewati")
        return
    for old, new, expected in edits:
        found = text.count(old)
        if found != expected:
            sys.exit(f"{path}: konteks tidak cocok ({found} != {expected}) untuk {old[:70]!r}")
        text = text.replace(old, new)
    p.write_text(text, encoding="utf-8")
    print(f"{path}: {len(edits)} perubahan diterapkan")


patch(
    ACTIVITY,
    "applyPlayerLayout",
    [
        (
            "import android.widget.TextView\n",
            "import android.widget.LinearLayout\nimport android.widget.TextView\n",
            1,
        ),
        (OLD_VISIBILITY, NEW_VISIBILITY, 1),
    ],
)

patch(
    BETA,
    "actions: read",
    [
        (
            "    permissions:\n      contents: write\n    env:\n",
            "    permissions:\n      contents: write\n      actions: read\n    env:\n",
            1,
        ),
        ("          java-version: 25\n", "          java-version: 21\n", 1),
        (
            "    - name: Build with Gradle\n      if: ${{ env.SKIP_BUILD != 'true' }}\n      env:\n",
            "    - name: Build with Gradle\n      if: ${{ env.SKIP_BUILD != 'true' }}\n"
            "      shell: bash\n      env:\n",
            1,
        ),
        (OLD_GRADLE, NEW_GRADLE, 1),
        ("    - name: Generate APK checksum\n", ERROR_STEP + "    - name: Generate APK checksum\n", 1),
    ],
)
