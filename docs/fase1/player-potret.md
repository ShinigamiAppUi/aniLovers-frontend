# Fase 1 — player potret

PR ini sudah lengkap. Isi branch:

| File | Isi |
|---|---|
| `media/MediaDetailsViewModel.kt` | tap episode (bukan download) tidak lagi membuka `SelectorDialogFragment`; `launchBestEpisodeStream()` memilih server `isPreferred` (fallback server pertama yang punya video) + kualitas terbaik lalu membuka player |
| `media/anime/MpvPlayerActivity.kt` | orientasi default potret, `exo_source` membuka sheet kualitas/server di dalam player, `switchStream()` mempertahankan posisi tonton, panel komentar dipasang/dilepas sesuai orientasi |
| `media/anime/StreamSelectorBottomSheet.kt` | sheet "Kualitas & Server" + baris "Ganti server anime…" |
| `media/anime/PlayerCommentsView.kt` | panel komentar di bawah player memakai `CommentsAPI` |
| `res/layout/activity_mpv_player.xml` | video (weight 1) + `player_comments_container` (weight 1, `gone` default), overlay cast tetap di atas |

## Catatan

- Dua file besar (69 KB dan 86 KB) tidak bisa diunggah utuh lewat API, jadi wiring-nya diterapkan lewat workflow sementara pada commit `2cdca31` (exact-match ber-assert, hasilnya identik dengan patch lokal yang sudah diverifikasi `git apply --check`). Workflow tersebut sudah dihapus lagi dari branch.
- Belum dikompilasi di mesin lokal (tidak ada JDK/Android SDK); verifikasi akhir lewat CI.
