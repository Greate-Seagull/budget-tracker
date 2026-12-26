package com.lichsu.budget_tracker.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.lichsu.budget_tracker.ui.categories.shibaCategoryColors
import com.lichsu.budget_tracker.ui.components.ShibaPanelShape
import com.lichsu.budget_tracker.ui.components.ShibaTeal
import kotlin.math.roundToInt

@Composable
fun FloatingBottomBar(
    destinations: List<Destination>,
    active: Destination,
    onSelect: (Destination) -> Unit,
    modifier: Modifier = Modifier,
    tabPosition: () -> Float = { destinations.indexOf(active).toFloat() },
) {
    if (destinations.isEmpty()) return

    val colors = shibaCategoryColors()
    val inactiveLabel = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelMedium.copy(
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
    val tabShape = RoundedCornerShape(15.dp)
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .clip(ShibaPanelShape).background(colors.idleTab)
            .selectableGroup().padding(4.dp),
    ) {
        val tabWidth = maxWidth / destinations.size
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier.offset {
                    val position = tabPosition().coerceIn(0f, destinations.lastIndex.toFloat())
                    IntOffset((tabWidth.toPx() * position).roundToInt(), 0)
                }.width(tabWidth).fillMaxHeight()
                    .background(ShibaTeal, tabShape)
                    .testTag("bottom-tab-indicator"),
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            destinations.forEachIndexed { index, destination ->
                Box(
                    Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                        .clip(tabShape)
                        .selectable(selected = destination == active, onClick = { onSelect(destination) }, role = Role.Tab)
                        .padding(horizontal = 3.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        stringResource(destination.title),
                        style = labelStyle,
                        color = { if (tabPosition().roundToInt() == index) Color.White else inactiveLabel },
                    )
                }
            }
        }
    }
}
