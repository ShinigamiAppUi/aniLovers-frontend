# Fase 2 — gate countdown pra-putar

Layar pra-putar sebelum video diputar: ring progress + angka countdown, lalu tombol
"Lewati" yang aktif setelah N detik.

## Hasil audit APK Wibuku (pembanding)

Paket `wibuku.app.wibuku` v1.4.9 (87), sumber `audit/xapk/wibuku.app.wibuku.apk`.
Gate mereka berupa **dialog countdown iklan**:

- `res/layout/dialog_countdown.xml` — kartu di tengah (lebar 400dp, padding 16dp),
  `ProgressBar` **120dp** (`max=100`, `indeterminate=false`,
  `progressDrawable=countdown_progress`), `TickerView` **48sp** di tengah ring,
  judul **20sp**, deskripsi **14sp**, tombol `TextView` **12sp bold** berlatar rounded
  + foreground ripple.
- `res/drawable/countdown_progress.xml` — `layer-list`: track ring `thicknessRatio=16`,
  progress ring `thicknessRatio=12` di dalam `<rotate fromDegrees=270 toDegrees=270>`,
  `gradient type=sweep` (ungu → `#FFEB3B`), `useLevel=true`.
- String: `"Iklan selesai dalam %1$ds"`, `"Lewati dalam %1$ds"`, `"Lewati"`,
  `"Harap Tunggu"`, `"Mohon Tunggu"`; id `ad_skip_button`, `ad_skip_text`.

Pola UX: progress ring + angka besar + judul/deskripsi, tombol minta tunggu
("Lewati dalam Xs", nonaktif) lalu berubah "Lewati" setelah N detik.

## Yang diterapkan di aniLovers

| Wibuku | aniLovers |
|---|---|
| `dialog_countdown.xml` (kartu 400dp) | `res/layout/view_preplay_gate.xml` (kartu 320dp, padding 16dp) |
| `countdown_progress.xml` (ring + sweep) | `res/drawable/countdown_ring.xml` (pola sama) |
| `TickerView` 48sp | `TextView` 48sp bold |
| `Lewati dalam %1$ds` → `Lewati` | `gate_skip`, teks + enable sama |
| Dialog | Overlay `PrePlayGateView` di `activity_mpv_player.xml` |

## Konfigurasi

Di `PrePlayGateConfig` (`PrePlayGateView.kt`):

- `TOTAL_SECONDS = 10` — durasi gate.
- `SKIP_AFTER_SECONDS = 5` — N, tombol "Lewati" aktif setelah N detik.

Keduanya konstanta dulu; saat config backend siap tinggal ganti isi object itu tanpa
menyentuh view/activity.

## Perilaku

1. Activity selesai menyiapkan player → `setupPrePlayGate()` memanggil `start()`.
2. Ring terisi linear 0→100 selama `TOTAL_SECONDS`; angka di tengah ikut turun.
3. Sebelum N detik tombol "Lewati dalam Xs" nonaktif; setelahnya "Lewati" bisa ditekan.
4. Gate selesai (habis atau ditekan) → `playerManager.play()`, gate disembunyikan.

## Catatan

- Animasi `ValueAnimator`, dibatalkan saat view lepas dari window.
- Belum ada hitung ulang saat rotasi (gate hanya muncul di `onCreate`).
- Pause menunggu `playerManager` siap; kalau belum siap, gate tetap menutup layar
  tetapi audio bisa ikut sebentar. Perlu pengetatan di iterasi berikutnya.
