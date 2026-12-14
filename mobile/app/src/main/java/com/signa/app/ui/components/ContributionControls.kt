
package com.signa.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.signa.app.R

@Composable
internal fun ContributionFilters(labels: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        labels.forEachIndexed { index, label ->
            val active = index == selected
            Surface(
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium,
                color = if (active) colors.primaryContainer else colors.surface,
                border = if (active) null else BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Box(
                    Modifier.selectable(active, role = Role.RadioButton) { onSelect(index) }
                        .heightIn(min = 44.dp).padding(horizontal = 3.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(label), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
internal fun ContributionCard(
    title: String, code: String, date: String, status: String, onClick: () -> Unit,
    reason: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            SignTypeIcon(code, null, null, size = 40.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.contribution_card_meta, code, signDate(date)),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                reason?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                Surface(shape = MaterialTheme.shapes.small, color = colors.secondaryContainer) {
                    Text(status, Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
        }
    }
}
