package com.signa.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.signa.app.R

@Composable
internal fun MainBottomBar(
    selected: MainDestination,
    onDestinationSelected: (MainDestination) -> Unit
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp, modifier = Modifier.heightIn(min = 72.dp)) {
        MainDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = selected == destination,
                onClick = { onDestinationSelected(destination) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                ),
                icon = { Icon(painterResource(destination.icon), contentDescription = null) },
                label = {
                    Text(
                        text = stringResource(destination.label),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                }
            )
        }
    }
}

internal enum class MainDestination(
    val route: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int
) {
    Map(AppRoutes.MAP, R.string.nav_map, R.drawable.ic_map),
    Drive(AppRoutes.DRIVE, R.string.nav_drive, R.drawable.ic_drive),
    Sign(AppRoutes.SIGN_LOOKUP, R.string.nav_sign, R.drawable.ic_sign),
    Settings(AppRoutes.SETTINGS, R.string.nav_settings, R.drawable.ic_settings),
    Account(AppRoutes.ACCOUNT, R.string.nav_account, R.drawable.ic_account);

    companion object {
        fun forRoute(route: String?): MainDestination? {
            return entries.firstOrNull { it.route == route }
        }
    }
}
