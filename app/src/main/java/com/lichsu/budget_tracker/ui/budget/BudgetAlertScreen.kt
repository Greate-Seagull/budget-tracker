package com.lichsu.budget_tracker.ui.budget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.data.local.dao.BudgetUsage
import com.lichsu.budget_tracker.data.repository.BudgetAlertLevel
import com.lichsu.budget_tracker.data.repository.BudgetAlertSettings
import com.lichsu.budget_tracker.domain.BudgetChecker
import com.lichsu.budget_tracker.domain.BudgetStatus
import com.lichsu.budget_tracker.ui.categories.shibaCategoryColors
import com.lichsu.budget_tracker.ui.components.ShibaIllustrationRow
import com.lichsu.budget_tracker.ui.components.ShibaPanel
import com.lichsu.budget_tracker.ui.components.ShibaPrimaryButton
import com.lichsu.budget_tracker.ui.components.ShibaScreenTitle
import com.lichsu.budget_tracker.ui.components.ShibaStatus
import com.lichsu.budget_tracker.ui.components.shibaMonthLabel
import com.lichsu.budget_tracker.util.MoneyFormat
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.YearMonth
import kotlin.math.abs

@Composable
internal fun BudgetAlertScreen(
    month: YearMonth,
    usage: BudgetUsage?,
    loaded: Boolean,
    alerts: BudgetAlertSettings,
    onToggle: suspend (BudgetAlertLevel) -> Unit,
    onOpenLimits: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var saveFailed by remember { mutableStateOf(false) }

    fun toggle(level: BudgetAlertLevel) {
        scope.launch {
            saveFailed = false
            try {
                onToggle(level)
            } catch (_: IOException) {
                saveFailed = true
            }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShibaScreenTitle(
                stringResource(R.string.shiba_budget_alert),
                stringResource(R.string.shiba_path, stringResource(R.string.tv3_budget), shibaMonthLabel(month)),
            )
            when {
                !loaded -> CircularProgressIndicator()
                usage == null -> ShibaPanel(color = shibaCategoryColors().tint) {
                    ShibaIllustrationRow(R.drawable.shiba_tab_budget) {
                        Text(stringResource(R.string.tv3_no_total_limit), style = MaterialTheme.typography.titleMedium)
                    }
                }
                else -> BudgetAlertProgress(usage)
            }
            BudgetAlertRow(
                stringResource(R.string.shiba_budget_warning_80), stringResource(R.string.shiba_budget_approaching),
                alerts.enabled(BudgetAlertLevel.WARNING), { toggle(BudgetAlertLevel.WARNING) },
            )
            BudgetAlertRow(
                stringResource(R.string.shiba_budget_warning_100), stringResource(R.string.shiba_budget_reached),
                alerts.enabled(BudgetAlertLevel.LIMIT), { toggle(BudgetAlertLevel.LIMIT) },
            )
            if (saveFailed) Text(stringResource(R.string.tv3_save_failed), color = MaterialTheme.colorScheme.error)
        }
        ShibaPrimaryButton(stringResource(R.string.shiba_view_budgets), onOpenLimits, Modifier.padding(bottom = 6.dp))
    }
}

@Composable
private fun BudgetAlertRow(title: String, detail: String, enabled: Boolean, toggle: () -> Unit) {
    ShibaPanel {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ShibaStatus(stringResource(if (enabled) R.string.shiba_enabled else R.string.shiba_disabled), enabled, toggle)
        }
    }
}

@Composable
private fun BudgetAlertProgress(usage: BudgetUsage) {
    val scheme = MaterialTheme.colorScheme
    val palette = shibaCategoryColors()
    val light = scheme.background.luminance() > 0.5f
    val status = BudgetChecker.check(usage.spent, usage.limitAmount)
    val container = when (status) {
        BudgetStatus.NORMAL -> palette.tint
        BudgetStatus.WARNING -> if (light) Color(0xFFFFEFDA) else Color(0xFF483516)
        BudgetStatus.EXCEEDED -> scheme.errorContainer
    }
    val accent = when (status) {
        BudgetStatus.NORMAL -> palette.accent
        BudgetStatus.WARNING -> if (light) Color(0xFF805000) else Color(0xFFFFCE80)
        BudgetStatus.EXCEEDED -> scheme.onErrorContainer
    }
    val barColor = if (status == BudgetStatus.WARNING && light) Color(0xFFB47724) else accent
    val ratio = usage.spent.toDouble() / usage.limitAmount
    val remaining = usage.limitAmount - usage.spent

    ShibaPanel(color = container) {
        ShibaIllustrationRow(R.drawable.shiba_tab_budget) {
            Text(stringResource(R.string.shiba_budget_used, MoneyFormat.percent(ratio)), color = accent, style = MaterialTheme.typography.titleLarge)
            Text("${MoneyFormat.vnd(usage.spent)} / ${MoneyFormat.vnd(usage.limitAmount)}", style = MaterialTheme.typography.titleMedium)
        }
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0.0, 1.0).toFloat() },
            modifier = Modifier.fillMaxWidth().height(10.dp),
            color = barColor,
            trackColor = palette.outline,
        )
        Text(
            stringResource(if (remaining >= 0) R.string.shiba_budget_remaining else R.string.shiba_budget_over, MoneyFormat.vnd(abs(remaining))),
            style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold,
        )
    }
}
