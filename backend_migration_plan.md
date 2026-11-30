# Daftar Pekerjaan: Migrasi Extension ke Backend (AniLovers Frontend + Backend)

## 1. AniLovers Backend — Endpoint Publik (Public API)
### 1.1 Tambah endpoint GET /v1/public/sources (bukan admin)
- Diperlukan untuk frontend ambil daftar source aktif
- Harus dikonfigurasi tanpa auth gate (seperti metadata endpoint)
- Return: List source {name, base_url, content_type, is_active}

### 1.2 Tambah endpoint GET /v1/public/anime/search
- Query: `?q=keyword`
- Return: List SearchResult (anime)

### 1.3 Tambah endpoint GET /v1/public/anime/:id/episodes
- Return: List Episode (pakai metadata DB yang sudah ada)

### 1.4 Tambah endpoint GET /v1/public/stream/resolve
- Parameter: source_id, episode_id
- Return: Stream URL kandidat
- Harus integrate dengan `internal/scraper/race.go` untuk pemenang race

## 2. AniLovers Backend — Source Management API (sudah ada tapi perlu expose)
### 2.1 Ekstrak handler source yang sudah ada ke route publik
- `ListAnimeSources` sekarang bisa dipakai tanpa admin gate
- Atau buat wrapper baru `ListPublicAnimeSources`

### 2.2 Pastikan source sudah ada di DB (anime_sources table)
- Dari sebelumnya (admin sudah bisa create source)
- Cek data source di DB, minimal ada yang sudah terdaftar

## 3. AniLovers Frontend — Parsing dari Backend (replacing Tachiyomi Extension)
### 3.1 Ganti AnimeSources.init()
- Sekarang ambil dari `GET https://<host>/v1/public/sources`
- Map ke format yang diprediksi oleh `BaseParser`/`WatchSources`
- Simpan ke StateFlow/local cache

### 3.2 Buat BackendAnimeParser (implementasi BaseParser)
- override `loadEpisodes()` -> panggil `GET /v1/public/anime/:id/episodes`
- override `search()` -> panggil `GET /v1/public/anime/search?q=...`
- override `loadVideoServers()` -> pakai `GET /v1/public/stream/resolve`

### 3.3 Hilangkan dependency Tachiyomi Extension
- Hapus/modifikasi `createParsersFromExtensions()` di AnimeSources.kt
- Remove import `eu.kanade.tachiyomi.extension.*`
- Remove DynamicAnimeParser implisit dari ekstensi

### 3.4 Implementasikan system race di frontend
- Saat fetch episode, jalankan Race dengan semua source aktif
- Gunakan `internal/scraper/race.go` pattern (parallel fetch, ambil hasil pertama)
- Timeout per request sesuai konfigurasi

### 3.5 Modifikasi UI Source Management
- Replace ExtensionsActivity dengan Source Management dari Backend
- Add/remove source via API call ke `/v1/public/sources`
- Urutan source (pinned) bisa disimpan di SharedPreferences atau API

## 4. Testing & QA
### 4.1 Test endpoint publik manually (curl/postman)
- Cek /v1/public/sources return data
- Cek search dan episodes

### 4.2 Test race di frontend
- Multi source aktif -> pastikan hanya satu yang menang
- Test fallback kalau source satu mati

### 4.3 Test UI flow
- Browse anime dari backend
- Play episode pakai source yang menang race
- Settings source enable/disable

## 5. Documentation
### 5.1 Update README di kedua repo
- AniLovers Backend: tambah bagian API publik
- AniLovers Frontend: gambar arsitektur baru (backend -> parser -> race)

### 5.2 Catatan penting
- Race system sudah ada di `internal/scraper/race.go` — gunakan patternnya
- Provider system sudah ada di `internal/domain/stream/scrape.go` — ResolveScrape pake race
- Pastikan base_url di source DB sudah benar sebelum diuji