package com.lichsu.budget_tracker.data.backup

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** docs/sample_backup.json là dữ liệu thử bàn giao: phải luôn khôi phục được bằng bản app hiện tại. */
class SampleBackupTest {
    @Test fun sampleFileInDocsIsValid() {
        // Gradle chạy unit test với thư mục làm việc là app/.
        val text = File("../docs/sample_backup.json").readText()
        val result = BackupManager.decodeAndValidate(text)
        assertTrue("$result", result is BackupDecodeResult.Valid)
        // Đúng từng chữ như app tự ghi ra, không phải tệp gõ tay khác kiểu.
        assertEquals(BackupManager.encode((result as BackupDecodeResult.Valid).file), text.replace("\r\n", "\n"))
    }
}
