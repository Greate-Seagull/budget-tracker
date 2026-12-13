package com.lichsu.budget_tracker.data.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.IOException
import java.io.OutputStream
import timber.log.Timber

/**
 * Ghi vào [uri] mà CreateDocument vừa tạo (F07, F08). Trả về false nếu không ghi được.
 * Gọi trên Dispatchers.IO để không chặn luồng giao diện.
 */
internal fun Context.writeDocument(uri: Uri, write: (OutputStream) -> Unit): Boolean {
    fun failed(e: Exception): Boolean {
        Timber.e(e, "Không ghi được tệp")
        // Xóa tệp rỗng hoặc ghi dở để người dùng không tưởng là đã xong; xóa không được thì thôi.
        runCatching { DocumentsContract.deleteDocument(contentResolver, uri) }
        return false
    }
    return try {
        // "wt" = ghi và cắt bỏ nội dung cũ; chỉ "w" thì một số trình cung cấp tệp để lại phần đuôi cũ.
        val stream = contentResolver.openOutputStream(uri, "wt") ?: throw IOException("Không mở được $uri")
        stream.use(write)
        true
    } catch (e: IOException) {
        failed(e)
    } catch (e: SecurityException) {
        failed(e) // mất quyền ghi vào uri (ví dụ thẻ nhớ bị rút)
    }
}
