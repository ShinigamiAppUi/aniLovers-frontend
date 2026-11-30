package app.anilovers.media.manga

import app.anilovers.media.MediaDetailsViewModel
import app.anilovers.media.SourceAdapter
import app.anilovers.media.SourceSearchDialogFragment
import app.anilovers.parsers.ShowResponse
import kotlinx.coroutines.CoroutineScope

class MangaSourceAdapter(
    sources: List<ShowResponse>,
    val model: MediaDetailsViewModel,
    val i: Int,
    val id: Int,
    fragment: SourceSearchDialogFragment,
    scope: CoroutineScope
) : SourceAdapter(sources, fragment, scope) {
    override suspend fun onItemClick(source: ShowResponse) {
        model.overrideMangaChapters(i, source, id)
    }
}