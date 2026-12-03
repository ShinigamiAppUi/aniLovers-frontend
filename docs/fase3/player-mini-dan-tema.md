# Fase 3 — mini player potret & gate bertema

Menyamakan layar tonton aniLovers dengan layar stream Wibuku, tanpa mematok warna.

## Pembanding Wibuku

Sumber: `res/layout/fragment_stream.xml` + `res/xml/fragment_stream_scene.xml`
(xapk APKPure v1.4.9/87).

- Video `stream_view` 16:9 di atas, daftar komentar `stream_detail` mengisi sisa layar.
- MotionLayout `stream_motion_layout`: swipe naik → constraint set `end`, video mengecil
  jadi bar **75dp** selebar 16:9 (±133dp) di kiri, lalu judul (`anime_title_min`),
  episode (`anime_episode_min`), tombol play/pause (`mini_play_pause`) dan tutup
  (`close_stream`) mengisi sisa bar. Transisi 400ms.
- Swipe turun di bar → constraint set `dismissed` (200ms), layar stream ditutup.

## Yang diterapkan di aniLovers

| Bagian | Implementasi |
|---|---|
| Video 16:9 + komentar | tetap seperti fase 1 (`player_stage` + `player_comments_container`) |
| Bar 75dp | `player_mini_bar` di `activity_mpv_player.xml` (judul, episode, play/pause, tutup) |
| Ciutkan | tombol `exo_minimize` di control bar (hanya muncul di potret saat panel komentar ada) |
| Bentangkan | tap pada bar mini |
| Tutup | tombol X, atau swipe turun di bar mini |
| Play/pause | tombol di bar mini, ikon mengikuti state pemutar |

Logika ada di `MpvPlayerActivity`: `setupMiniPlayer()`, `setMiniPlayerCollapsed()`,
`applyPlayerLayout()`, `updateMiniPlayerMeta()`, `updateMiniPlayerPlayState()`.

Catatan: Wibuku menciutkan lewat swipe naik di atas video. Di aniLovers area video
sudah dipakai gesture kecerahan/volume (`PlayerGestureManager`), jadi penciutan
dipindah ke tombol `exo_minimize` supaya tidak bentrok; swipe turun di bar mini
tetap dipakai untuk menutup, sama seperti `dismissed` Wibuku.

## Orientasi

Player sekarang selalu dibuka dalam potret (`SCREEN_ORIENTATION_SENSOR_PORTRAIT` saat
`onCreate`), seperti `MainActivity` Wibuku yang portrait terkunci. Tombol rotasi dan
preferensi rotasi yang sudah ada tetap berlaku setelah player terbuka.

## Warna ikut tema

Tidak ada warna aksen yang dipatok; semua memakai atribut tema Material3 sehingga
ikut tema/aksen yang dipilih pengguna:

- Ring countdown: track `?attr/colorSurfaceVariant`, sweep `?attr/colorSecondary` →
  `?attr/colorTertiary` (`countdown_ring.xml`).
- Kartu gate: `?attr/colorSurface`; teks `?attr/colorOnSurface` /
  `?attr/colorOnSurfaceVariant` (`bg_preplay_gate_card.xml`, `view_preplay_gate.xml`).
- Tombol Lewati: `?attr/colorSecondary` + ripple `?attr/colorControlHighlight`,
  teks `?attr/colorOnSecondary` (`bg_preplay_gate_button.xml`).
- Bar mini: `?attr/colorSurface`, teks `?attr/colorOnSurface` /
  `?attr/colorOnSurfaceVariant`.

## Batasan

- Belum ada animasi 400ms seperti MotionLayout Wibuku; posisi bar berubah langsung.
- `PrePlayGateConfig` (10 detik, skip 5 detik) masih konstanta; Wibuku memakai
  `house_ad_duration_seconds` / `house_ad_skip_after_seconds` dari server.
- Perubahan ini belum bisa dibangun di lingkungan audit (tidak ada Android SDK),
  jadi validasinya baru sebatas review statis.
