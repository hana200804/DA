package com.signa.app.ui.navigation

import android.os.Build
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.signa.app.BuildConfig
import com.signa.app.R
import com.signa.app.ui.account.AccountRoute
import com.signa.app.ui.auth.AuthMode
import com.signa.app.ui.auth.AuthRoute
import com.signa.app.ui.drive.DriveIntroScreen
import com.signa.app.ui.drive.DriveRoute
import com.signa.app.ui.drive.replay.VideoReplayRoute
import com.signa.app.ui.map.MapRoute
import com.signa.app.ui.map.components.rememberVietMapSession
import com.signa.app.ui.account.report.ReportRoute
import com.signa.app.ui.settings.SettingsRoute
import com.signa.app.ui.sign.catalog.SignCatalogRoute
import com.signa.app.ui.sign.detail.SignDetailRoute
import com.signa.app.ui.account.submission.SubmissionRoute

/** Connects screens and navigation callbacks. Business operations belong in feature state owners. */
@Composable
internal fun MainNavHost(
    controller: NavHostController,
    onMessage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val mapSession = rememberVietMapSession()
    val openSign: (String) -> Unit = { id -> controller.navigate(AppRoutes.signDetail(id)) }
    val goBack: () -> Unit = { controller.popBackStack() }
    val onSignInRequired: () -> Unit = {
        controller.navigate(AppRoutes.AUTH) { launchSingleTop = true }
    }

    // Avoid blending native OpenGL map surfaces during tab changes.
    NavHost(controller, startDestination = AppRoutes.MAP, modifier = modifier,
        enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None }
    ) {
        composable(AppRoutes.MAP) {
            MapRoute(onOpenSign = openSign, mapSession = mapSession)
        }
        composable(AppRoutes.DRIVE) {
            DriveIntroScreen(
                onStart = { controller.navigate(AppRoutes.DRIVE_ACTIVE) { launchSingleTop = true } },
                onReplay = if (BuildConfig.DEBUG && Build.VERSION.SDK_INT >= 28) {
                    { controller.navigate(AppRoutes.VIDEO_REPLAY) { launchSingleTop = true } }
                } else null
            )
        }
        composable(AppRoutes.DRIVE_ACTIVE) {
            DriveRoute(onEnd = goBack)
        }
        if (BuildConfig.DEBUG && Build.VERSION.SDK_INT >= 28) {
            composable(AppRoutes.VIDEO_REPLAY) { VideoReplayRoute(onBack = goBack) }
        }
        composable(AppRoutes.SIGN_LOOKUP) {
            SignCatalogRoute(onAction = onSignInRequired,
                onShowOnMap = { code -> controller.navigate(AppRoutes.catalogMap(code)) })
        }
        composable(AppRoutes.SETTINGS) {
            SettingsRoute()
        }
        composable(AppRoutes.ACCOUNT) {
            AccountRoute(
                onContributions = { controller.navigate(AppRoutes.CONTRIBUTIONS) },
                onChangePassword = { controller.navigate(AppRoutes.CHANGE_PASSWORD) },
                onSignIn = onSignInRequired
            )
        }
        composable(AppRoutes.CONTRIBUTIONS) {
            Column(Modifier.fillMaxSize()) {
                TextButton(onClick = { controller.navigate(AppRoutes.MY_SIGN_REPORTS) }, Modifier.padding(start = 20.dp)) {
                    Text(stringResource(R.string.my_sign_reports))
                }
                SubmissionRoute(onBack = goBack, onOpenSign = openSign)
            }
        }
        composable(AppRoutes.CHANGE_PASSWORD) {
            AuthRoute(mode = AuthMode.ChangePassword, onBack = goBack, onPasswordChanged = {
                onMessage(R.string.auth_change_success_keep_session)
                goBack()
            })
        }
        composable(
            route = AppRoutes.SIGN_DETAIL,
            arguments = listOf(navArgument(SIGN_ID_ARGUMENT) { type = NavType.StringType })
        ) {
            SignDetailRoute(
                onBack = goBack,
                signId = requireNotNull(it.arguments?.getString(SIGN_ID_ARGUMENT)),
                onSignInRequired = onSignInRequired,
                onShowOnMap = { code -> controller.navigate(AppRoutes.catalogMap(code)) }
            )
        }
        composable(AppRoutes.CATALOG_MAP, arguments = listOf(navArgument(CATALOG_MAP_ARGUMENT) { type = NavType.StringType })) {
            MapRoute(onOpenSign = openSign, onBackFromType = goBack)
        }
        composable(AppRoutes.MY_SIGN_REPORTS) {
            ReportRoute(onBack = goBack, onSignInRequired = onSignInRequired, onOpenSign = openSign)
        }
        authDestinations(controller, onMessage)
    }
}
