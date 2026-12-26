package com.lichsu.budget_tracker.ui.quickentry

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.repository.QuickEntryDraft
import com.lichsu.budget_tracker.ui.categories.shibaCategoryColors
import com.lichsu.budget_tracker.ui.components.ShibaSticker
import kotlinx.coroutines.launch

internal const val QUICK_ENTRY_TAG = "quick-entry"
private const val MAX_LENGTH = 200

/** Câu hiện dưới ô nhập. Là enum nên rememberSaveable giữ được khi xoay màn hình. */
private enum class QuickEntryStatus(@param:StringRes val message: Int, val isError: Boolean = false) {
    HINT(R.string.tv1_quick_hint),
    FILLED(R.string.tv1_quick_filled),
    NO_CATEGORY(R.string.tv1_quick_no_category),
    NO_AMOUNT(R.string.tv1_quick_no_amount, isError = true),
    NO_SPEECH(R.string.tv1_quick_no_speech, isError = true),
}

/**
 * F13: ô "Nhập nhanh" ở đầu form thêm giao dịch. Gõ hoặc nói một câu, [onFill] nhận bản nháp để điền các ô bên dưới;
 * người dùng xem lại rồi mới bấm Lưu.
 */
@Composable
fun QuickEntrySection(
    onFill: (QuickEntryDraft) -> Unit,
    viewModel: QuickEntryViewModel = hiltViewModel(),
) {
    var text by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf(QuickEntryStatus.HINT) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    fun fill(sentence: String) {
        if (sentence.isBlank()) return
        focusManager.clearFocus() // cất bàn phím để thấy các ô vừa được điền
        scope.launch {
            val draft = viewModel.interpret(sentence)
            onFill(draft)
            status = when {
                draft.amount == null -> QuickEntryStatus.NO_AMOUNT
                draft.categoryId == null -> QuickEntryStatus.NO_CATEGORY
                else -> QuickEntryStatus.FILLED
            }
        }
    }

    // Hộp thoại nhận giọng nói là Activity của máy (thường là ứng dụng Google): nó tự xin quyền micro,
    // app chỉ nhận lại chữ nên không cần khai báo RECORD_AUDIO.
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) { // null: người dùng đóng hộp thoại, không làm gì
            text = spoken.take(MAX_LENGTH)
            fill(text)
        }
    }
    val speechPrompt = stringResource(R.string.tv1_quick_hint)
    fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, speechPrompt)
        try {
            speech.launch(intent)
        } catch (_: ActivityNotFoundException) {
            status = QuickEntryStatus.NO_SPEECH
        }
    }

    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it.take(MAX_LENGTH)
            status = QuickEntryStatus.HINT
        },
        modifier = Modifier.fillMaxWidth().testTag(QUICK_ENTRY_TAG),
        label = { Text(stringResource(R.string.tv1_quick_title)) },
        leadingIcon = { ShibaSticker(R.drawable.shiba_quick_entry, Modifier.size(40.dp)) },
        // Ô trống thì nút là micro, có chữ thì là nút điền: mỗi lúc chỉ một việc có ích.
        trailingIcon = {
            if (text.isBlank()) {
                IconButton(onClick = ::listen) { Icon(Icons.Default.Mic, stringResource(R.string.tv1_quick_speak)) }
            } else {
                IconButton(onClick = { fill(text) }) {
                    Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.tv1_quick_fill))
                }
            }
        },
        supportingText = {
            // liveRegion: TalkBack tự đọc kết quả sau khi điền.
            Text(stringResource(status.message), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        },
        isError = status.isError,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { fill(text) }),
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = shibaCategoryColors().tint,
            unfocusedContainerColor = shibaCategoryColors().tint,
        ),
    )
}
