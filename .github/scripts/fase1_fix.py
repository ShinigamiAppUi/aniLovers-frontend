#!/usr/bin/env python3
"""Fase 1 follow-up: perbaiki import getEpisodeKey dan flag startActivity di ViewModel."""
import pathlib
import sys

VIEW_MODEL = "app/src/main/java/app/anilovers/media/MediaDetailsViewModel.kt"
MARKER = "import app.anilovers.media.anime.getEpisodeKey"

p = pathlib.Path(VIEW_MODEL)
if not p.exists():
    sys.exit(f"missing file: {VIEW_MODEL}")

text = p.read_text(encoding="utf-8")
if MARKER in text:
    print("sudah diterapkan, dilewati")
    sys.exit(0)

edits = [
    (
        "import app.anilovers.media.anime.getEpisode\n",
        "import app.anilovers.media.anime.getEpisode\nimport app.anilovers.media.anime.getEpisodeKey\n",
        1,
    ),
    (
        "context.startActivity(Intent(context, MpvPlayerActivity::class.java))\n",
        "context.startActivity(\n"
        "                            Intent(context, MpvPlayerActivity::class.java)\n"
        "                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)\n"
        "                        )\n",
        1,
    ),
]

for old, new, expected in edits:
    found = text.count(old)
    if found != expected:
        sys.exit(f"konteks tidak cocok ({found} != {expected}) untuk {old[:70]!r}")
    text = text.replace(old, new)

p.write_text(text, encoding="utf-8")
print("ViewModel: 2 perbaikan diterapkan")
