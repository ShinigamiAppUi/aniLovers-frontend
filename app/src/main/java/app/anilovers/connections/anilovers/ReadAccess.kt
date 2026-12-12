package app.anilovers.connections.anilovers

import androidx.annotation.StringRes
import app.anilovers.R

/**
 * Sebab isi satu chapter manga gagal dimuat.
 *
 * Endpoint `GET v1/chapters/:chapterId` dijaga sesi backend (401 "Token sesi wajib
 * dikirim") dan memotong satu Key Member per chapter (403 saat Key habis). Keduanya
 * dulu berakhir sebagai daftar gambar kosong tanpa penjelasan, jadi pembaca hanya
 * melihat halaman putih. Pesan untuk tiap sebab disimpan di sini supaya lapisan UI
 * tinggal menampilkannya.
 */
enum class ReadAccessReason(@StringRes val messageRes: Int) {
    NEED_LOGIN(R.string.backend_read_need_login),
    NEED_KEY(R.string.backend_read_need_key),
    UNKNOWN(R.string.backend_read_failed);

    companion object {
        /** Kode HTTP dari backend menjadi sebab yang bisa ditampilkan. */
        fun of(status: Int): ReadAccessReason = when (status) {
            401 -> NEED_LOGIN
            403 -> NEED_KEY
            else -> UNKNOWN
        }
    }
}

/**
 * Sebab kegagalan baca chapter terakhir. Parser manga mengisinya saat permintaan
 * chapter gagal, lalu pembaca manga membacanya setelah daftar gambar kosong.
 */
object ReadAccess {
    @Volatile
    var lastFailure: ReadAccessReason? = null

    /** Dipanggil sebelum memuat chapter baru, supaya sebab lama tidak terbawa. */
    fun clear() {
        lastFailure = null
    }

    fun fail(reason: ReadAccessReason) {
        lastFailure = reason
    }
}
