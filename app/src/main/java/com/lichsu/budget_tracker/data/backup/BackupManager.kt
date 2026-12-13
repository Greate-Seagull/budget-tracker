package com.lichsu.budget_tracker.data.backup

import com.lichsu.budget_tracker.data.local.DEFAULT_CATEGORY_NAME
import com.lichsu.budget_tracker.data.local.entity.budgets.BudgetEntity
import com.lichsu.budget_tracker.data.local.entity.transactions.TransactionType
import com.lichsu.budget_tracker.domain.AmountValidator
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import kotlinx.serialization.json.Json

sealed interface BackupDecodeResult {
    data class Valid(val file: BackupFile) : BackupDecodeResult

    /** [reason] chỉ để ghi log; người dùng luôn thấy một câu "Tệp sao lưu không hợp lệ" (SPEC F08). */
    data class Invalid(val reason: String) : BackupDecodeResult
}

/**
 * Đổi dữ liệu sang JSON và ngược lại (F08), kiểm toàn bộ nội dung trước khi cho khôi phục.
 * Không import android.* để test bằng JUnit trên JVM; phần mở tệp và ghi Room nằm ở [BackupRepository].
 *
 * Luật kiểm chỉ chặn những gì app không bao giờ tự tạo ra. Chặt hơn thế thì tệp do chính app sao lưu
 * có thể bị từ chối đúng lúc người dùng cần khôi phục.
 */
object BackupManager {
    const val VERSION = 1

    // Người dùng có thể chọn nhầm một video vài GB; đọc hết vào bộ nhớ là app bị tắt vì OutOfMemoryError.
    // 20 MB chứa được khoảng 90.000 giao dịch.
    const val MAX_FILE_BYTES = 20 * 1024 * 1024

    private val json = Json {
        prettyPrint = true // người dùng mở tệp ra đọc được
        encodeDefaults = true // ghi cả recurringRules rỗng, để tệp luôn đủ bốn phần
    }

    fun encode(file: BackupFile): String = json.encodeToString(file)

    /** Đọc tối đa [maxBytes] byte rồi kiểm. Không đóng [input]: nơi mở luồng tự đóng. */
    fun decode(input: InputStream, maxBytes: Int = MAX_FILE_BYTES): BackupDecodeResult {
        val content = ByteArrayOutputStream()
        val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(chunk)
            if (count < 0) break
            if (content.size() + count > maxBytes) return BackupDecodeResult.Invalid("Tệp lớn hơn $maxBytes byte")
            content.write(chunk, 0, count)
        }
        return decodeAndValidate(content.toByteArray().decodeToString())
    }

    fun decodeAndValidate(text: String): BackupDecodeResult = try {
        // Notepad có thể chèn BOM vào đầu tệp khi người dùng mở ra rồi lưu lại.
        val file = json.decodeFromString<BackupFile>(text.removePrefix("\uFEFF"))
        validate(file)
        BackupDecodeResult.Valid(file)
    } catch (e: IllegalArgumentException) {
        // Gồm cả SerializationException (không phải JSON, thiếu trường, sai kiểu) và require() trong validate.
        BackupDecodeResult.Invalid(e.message.orEmpty())
    } catch (e: DateTimeParseException) {
        BackupDecodeResult.Invalid(e.message.orEmpty())
    }

    /** Dừng ở lỗi đầu tiên bằng cách ném ngoại lệ; [decodeAndValidate] đổi thành [BackupDecodeResult.Invalid]. */
    private fun validate(file: BackupFile) {
        require(file.version == VERSION) { "version ${file.version}, app chỉ đọc được $VERSION" }

        requireIds("danh mục", file.categories.map { it.id })
        requireIds("giao dịch", file.transactions.map { it.id })
        requireIds("giao dịch lặp", file.recurringRules.map { it.id })
        requireUnique("hạn mức", file.budgets.map { it.categoryId })

        val categories = file.categories.associateBy { it.id }
        file.categories.forEach { require(it.name.isNotBlank()) { "Tên danh mục ${it.id} để trống" } }
        // CategoryRepository.delete cần đúng một "Khác" mỗi loại để có chỗ chuyển giao dịch.
        TransactionType.entries.forEach { type ->
            val count = file.categories.count { it.type == type && it.isDefault }
            require(count == 1) { "Loại $type có $count danh mục mặc định, cần đúng 1" }
        }

        file.transactions.forEach {
            requireAmount(it.amount)
            require(it.categoryId in categories) { "Giao dịch ${it.id} trỏ tới danh mục ${it.categoryId} không có" }
            LocalDate.parse(it.date) // chỉ nhận yyyy-MM-dd và ngày có thật
        }
        file.budgets.forEach {
            require(it.limitAmount > 0) { "Hạn mức ${it.limitAmount} phải lớn hơn 0" }
            require(it.categoryId == BudgetEntity.TOTAL_CATEGORY_ID || categories[it.categoryId]?.type == TransactionType.EXPENSE) {
                "Hạn mức trỏ tới ${it.categoryId}, không phải danh mục chi"
            }
        }
        file.recurringRules.forEach {
            requireAmount(it.amount)
            require(it.categoryId in categories) { "Giao dịch lặp ${it.id} trỏ tới danh mục ${it.categoryId} không có" }
            require(it.dayOfMonth in 1..31) { "Ngày ${it.dayOfMonth} trong giao dịch lặp ${it.id}" }
            it.lastGeneratedMonth?.let(YearMonth::parse)
        }
    }

    /**
     * Bảo đảm mỗi loại có một danh mục mặc định trong tệp sao lưu. Cần vì DB bị xóa-tạo lại khi nâng phiên bản
     * (fallbackToDestructiveMigration) không có sẵn danh mục nào; thiếu bước này thì tệp sao lưu từ máy đó
     * sẽ bị chính [validate] từ chối. Ưu tiên danh mục tên "Khác" người dùng tự tạo, không có mới thêm.
     */
    fun withDefaultCategories(categories: List<CategoryBackup>): List<CategoryBackup> =
        TransactionType.entries.fold(categories) { list, type ->
            val sameType = list.filter { it.type == type }
            val handMade = sameType.firstOrNull { it.name == DEFAULT_CATEGORY_NAME }
            when {
                sameType.any { it.isDefault } -> list
                handMade != null -> list.map { if (it == handMade) it.copy(isDefault = true) else it }
                else -> list + CategoryBackup(
                    id = (list.maxOfOrNull { it.id } ?: 0) + 1,
                    name = DEFAULT_CATEGORY_NAME,
                    type = type,
                    colorHex = "#67718A",
                    iconKey = "other",
                    isDefault = true,
                )
            }
        }

    private fun requireAmount(amount: Long) =
        require(amount in 1..AmountValidator.MAX_AMOUNT) { "Số tiền $amount ngoài khoảng cho phép" }

    // id phải > 0: Room coi 0 là "chưa có id" và tự sinh id mới, làm giao dịch lệch khỏi danh mục của nó.
    private fun requireIds(table: String, ids: List<Long>) {
        require(ids.all { it > 0 }) { "Bảng $table có id không dương" }
        requireUnique(table, ids)
    }

    private fun requireUnique(table: String, ids: List<Long>) =
        require(ids.size == ids.toSet().size) { "Bảng $table có id trùng" }
}

