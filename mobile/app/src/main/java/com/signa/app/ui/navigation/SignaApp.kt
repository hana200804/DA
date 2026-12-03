package com.signa.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch

@Composable
fun SignaApp(viewModel: SignaAppViewModel = hiltViewModel()) {
    val access by viewModel.access.collectAsStateWithLifecycle()
    SignaAppContent(access, viewModel::requestSignIn)
}

@Composable
internal fun SignaAppContent(
    access: SignaAppUiState,
    onSignInRequired: () -> Unit
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val onMessage: (Int) -> Unit = { message ->
        scope.launch { snackbar.showSnackbar(resources.getString(message)) }
    }
    when (access) {
        SignaAppUiState.Loading -> Scaffold { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        SignaAppUiState.SignedOut -> {
            val controller = rememberNavController()
            Scaffold(containerColor = MaterialTheme.colorScheme.surface, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
                AuthNavHost(controller, onMessage, Modifier.padding(padding))
            }
        }
        SignaAppUiState.Authenticated -> MainApp(snackbar, onMessage, onSignInRequired)
    }
}

@Composable
private fun MainApp(
    snackbar: SnackbarHostState,
    onMessage: (Int) -> Unit,
    onSignInRequired: () -> Unit
) {
    val controller = rememberNavController()
    val entry by controller.currentBackStackEntryAsState()
    val selected = MainDestination.forRoute(entry?.destination?.route)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (selected != null) {
                MainBottomBar(
                    selected = selected,
                    onDestinationSelected = { destination ->
                        if (selected != destination) controller.navigate(destination.route) {
                            popUpTo(controller.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { padding ->
        MainNavHost(
            controller = controller,
            onMessage = onMessage,
            onSignInRequired = onSignInRequired,
            modifier = Modifier.padding(padding)
        )
    }
}
