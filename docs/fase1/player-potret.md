### Fase 1 — player potret

**Sudah ada di branch ini**

| File | Isi |
|---|---|
| `media/anime/StreamSelectorBottomSheet.kt` | bottom sheet "Kualitas & Server" + baris "Ganti server anime…" |
| `media/anime/PlayerCommentsView.kt` | panel komentar (list + kirim) memakai `CommentsAPI`, tanpa bergantung pada `MediaDetailsActivity` |
| `res/layout/activity_mpv_player.xml` | video (weight 1) + `player_comments_container` (weight 1, `gone`); overlay cast tetap di atas |

**Dua file besar belum disertakan di branch** (69 KB dan 86 KB — melebihi batas unggah isi-file-utuh lewat API). Patch lengkap `frontend-fase1.patch` sudah diverifikasi `git apply --check` dan dilampirkan di chat. Kalau perlu diterapkan manual, berikut ringkasannya.

#### 1. `media/MediaDetailsViewModel.kt`

Import tambahan:

```kotlin
import android.content.Intent
import app.anilovers.download.video.Helper
import app.anilovers.media.anime.MpvPlayerActivity
import kotlinx.coroutines.withContext
```

Di `onEpisodeClick(...)`, tepat setelah `media.selected = this.loadSelected(media)`:

```kotlin
if (launch == true && isDownload == false) {
    // Fase 1: tap episode langsung buka player, server dipilih otomatis
    launchBestEpisodeStream(media, episodes.first())
    return@post
}
```

Lalu tambahkan `launchBestEpisodeStream(media, epKey)` dan `resolveBestExtractor(ep, sourceIndex)`: load `loadEpisodeVideos(...)`, pilih extractor `isPreferred` (fallback extractor pertama yang punya video), pilih kualitas via `Helper.findBestVideoForDownload(videos, PrefManager.getPreferredDownloadResolutions(sourceName))`, simpan `selectedExtractor/selectedVideo`, lalu `MpvPlayerActivity.media = media; initialized = true; context.startActivity(...)`.

#### 2. `media/anime/MpvPlayerActivity.kt`

1. Field baru: `private var commentsPanel: PlayerCommentsView? = null`
2. `setupCommentsPanel()` dipanggil setelah `setupDisplayAndSettings()`
3. Dua baris `exoSource.setOnClickListener { sourceClick() }` → `exoSource.setOnClickListener { openStreamSelector() }`
4. `requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE` → `SCREEN_ORIENTATION_SENSOR_PORTRAIT`
5. Tambah `openStreamSelector()`, `switchStream(serverName, videoIndex)`, `setupCommentsPanel()`, `updateCommentsPanelVisibility()`, dan `override fun onConfigurationChanged(newConfig: Configuration)` (memanggil `updateCommentsPanelVisibility()`)
6. `updateCommentsPanelVisibility()` di `onResume()`; `commentsPanel?.release(); commentsPanel = null` di `onDestroy()` sebelum `super.onDestroy()`

Isi lengkap tiap fungsi ada di `frontend-fase1.patch` (hunk `MpvPlayerActivity.kt`).

#### Status verifikasi

- Patch lolos `git apply --check` terhadap file asli branch `main`.
- Belum dikompilasi dan belum dijalankan di perangkat (tidak ada JDK/Android SDK di lingkungan kerja).
