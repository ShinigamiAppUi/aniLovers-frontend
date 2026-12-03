# Fase 1 — player potret

Tap episode membuka player potret; kualitas dan komentar ada di dalam player, tanpa dialog kualitas di depan.

| File | Isi |
|---|---|
| `media/MediaDetailsViewModel.kt` | tap episode (bukan download) tidak lagi membuka `SelectorDialogFragment`; `launchBestEpisodeStream()` memilih server `isPreferred` (fallback server pertama yang punya video) + kualitas terbaik lalu membuka player |
| `media/anime/MpvPlayerActivity.kt` | orientasi default potret; di potret video dipatok 16:9 di atas dan panel komentar mengisi sisa layar, di lanskap/PiP video kembali penuh; `exo_source` membuka sheet kualitas; `switchStream()` mempertahankan posisi tonton |
| `media/anime/StreamSelectorBottomSheet.kt` | sheet "Kualitas" dengan baris kualitas + deskripsi singkat, tanda centang untuk yang aktif, dan baris "Ganti server anime…" |
| `media/anime/PlayerCommentsView.kt` | panel komentar di bawah player memakai `CommentsAPI` |
| `res/layout/activity_mpv_player.xml` | video (`player_stage`) + `player_comments_container`, overlay cast tetap di atas; mini player 75dp ada di fase 3 (`docs/fase3/player-mini-dan-tema.md`) |
| `app/google-services.json` | client `app.anilovers`, `app.anilovers.beta`, `com.anilovers.app` supaya flavor google bisa dibangun |

## Catatan

- Dua file besar tidak bisa diunggah utuh lewat API, jadi wiring-nya diterapkan lewat workflow runner sementara (exact-match ber-assert). Workflow tersebut sudah dihapus lagi dari branch.
- `beta.yml`: langkah artifact download diberi izin `actions: read`, build memakai JDK 21 (sesuai `jvmToolchain(21)`), dan langkah "Ringkas error kompilasi" menampilkan ekor log Gradle sebagai annotation.
