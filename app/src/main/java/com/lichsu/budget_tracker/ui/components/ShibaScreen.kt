package com.lichsu.budget_tracker.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.R
import com.lichsu.budget_tracker.ui.categories.shibaCategoryColors
import java.time.YearMonth

internal val ShibaTeal = Color(0xFF006B68)
internal val ShibaPanelShape = RoundedCornerShape(20.dp)

@Composable
internal fun ShibaScreenTitle(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.shiba_back))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        actions()
    }
}

@Composable
internal fun ShibaPanel(
    modifier: Modifier = Modifier,
    color: Color = shibaCategoryColors().card,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier = modifier, color = color, contentColor = MaterialTheme.colorScheme.onSurface, shape = ShibaPanelShape) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
internal fun ShibaPrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ShibaTeal, contentColor = Color.White),
    ) {
        ShibaSticker(R.drawable.shiba_category_neutral, Modifier.size(34.dp).padding(end = 4.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun ShibaSticker(@DrawableRes drawable: Int, modifier: Modifier) {
    Image(painterResource(drawable), contentDescription = null, modifier = modifier)
}

@Composable
internal fun ShibaIllustrationRow(
    @DrawableRes drawable: Int,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
        ShibaSticker(drawable, Modifier.size(84.dp))
    }
}

@Composable
internal fun ShibaSectionTitle(label: String) {
    Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}

@Composable
internal fun ShibaStatus(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = shibaCategoryColors()
    Surface(onClick = onClick, color = if (active) colors.tint else colors.idleTab, shape = RoundedCornerShape(24.dp)) {
        Text(
            label,
            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (active) colors.accent else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun shibaMonthLabel(month: YearMonth) = stringResource(R.string.shiba_month, month.monthValue, month.year)

@Composable
internal fun ShibaMonthSwitcher(month: YearMonth, onShift: (Long) -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = shibaCategoryColors().idleTab, shape = ShibaPanelShape) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onShift(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.tv3_prev))
            }
            Text(shibaMonthLabel(month), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = { onShift(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.tv3_next))
            }
        }
    }
}
