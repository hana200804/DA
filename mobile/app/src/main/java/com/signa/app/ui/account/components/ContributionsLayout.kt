
package com.signa.app.ui.account.components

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
internal fun ContributionsLayout(reports: Boolean, onTab: (Boolean) -> Unit, onBack: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Surface(color = colors.surface) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedIconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                    Column {
                        Text(stringResource(R.string.contribution_account), style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant)
                        Text(stringResource(R.string.my_contributions), style = MaterialTheme.typography.headlineSmall)
                    }
                }
                Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceVariant) {
                    Row(Modifier.fillMaxWidth().selectableGroup().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(R.string.submission_tab, R.string.report_sign).forEachIndexed { i, label ->
                            val active = (i == 1) == reports
                            Surface(Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                                color = if (active) colors.surface else colors.surfaceVariant,
                                contentColor = if (active) colors.primary else colors.onSurfaceVariant) {
                                Box(Modifier.selectable(active, role = Role.Tab) { onTab(i == 1) }.heightIn(min = 44.dp)
                                    .padding(horizontal = 5.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
                                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge,
                                        textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant)
        Surface(Modifier.weight(1f).fillMaxWidth(), color = colors.background) { content() }
    }
}
