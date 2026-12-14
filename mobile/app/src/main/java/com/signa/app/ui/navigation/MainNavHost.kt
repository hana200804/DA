package com.signa.app.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.navArgument
import com.signa.app.R
import com.signa.app.ui.account.AccountRoute
import com.signa.app.ui.account.components.ContributionsLayout
import com.signa.app.ui.auth.AuthMode
import com.signa.app.ui.auth.AuthRoute
import com.signa.app.ui.drive.DriveIntroScreen
import com.signa.app.ui.drive.DriveRoute
import com.signa.app.ui.map.MapRoute
import com.signa.app.ui.map.components.rememberVietMapSession
import com.signa.app.ui.account.report.ReportRoute
import com.signa.app.ui.account.report.SignReportDialogRoute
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
    val report: (String) -> Unit = { id -> controller.navigate(AppRoutes.signReport(id)) { launchSingleTop = true } }
    val goBack: () -> Unit = { controller.popBackStack() }

    // Avoid blending native OpenGL map surfaces during tab changes.
    NavHost(controller, startDestination = AppRoutes.MAP, modifier = modifier,
        enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None }
    ) {
        composable(AppRoutes.MAP) {
            MapRoute(onOpenSign = report, mapSession = mapSession)
        }
        composable(AppRoutes.DRIVE) {
            DriveIntroScreen(
                onStart = { controller.navigate(AppRoutes.DRIVE_ACTIVE) { launchSingleTop = true } }
            )
        }
        composable(AppRoutes.DRIVE_ACTIVE) {
            DriveRoute(onEnd = goBack)
        }
        developerDestinations(controller)
        composable(AppRoutes.SIGN_LOOKUP) {
            SignCatalogRoute(onShowOnMap = { code -> controller.navigate(AppRoutes.catalogMap(code)) })
        }
        composable(AppRoutes.SETTINGS) {
            SettingsRoute(developerTools = { DeveloperToolsEntry(controller) })
        }
        composable(AppRoutes.ACCOUNT) {
            AccountRoute(
                onContributions = { controller.navigate(AppRoutes.CONTRIBUTIONS) },
                onChangePassword = { controller.navigate(AppRoutes.CHANGE_PASSWORD) }
            )
        }
        composable(AppRoutes.CONTRIBUTIONS) {
            var reports by rememberSaveable { mutableStateOf(false) }
            val tabState = rememberSaveableStateHolder()
            ContributionsLayout(reports, { reports = it }, goBack) {
                tabState.SaveableStateProvider(reports) {
                    if (reports) ReportRoute()
                    else SubmissionRoute()
                }
            }
        }
        dialog(
            route = AppRoutes.SIGN_REPORT,
            arguments = listOf(navArgument(SIGN_ID_ARGUMENT) { type = NavType.StringType }),
            dialogProperties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
        ) {
            SignReportDialogRoute(onClose = goBack, onSent = {
                goBack()
                onMessage(R.string.sign_report_sent)
            })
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
            val id = requireNotNull(it.arguments?.getString(SIGN_ID_ARGUMENT))
            SignDetailRoute(
                onBack = goBack,
                signId = id,
                onReport = { report(id) },
                onShowOnMap = { code -> controller.navigate(AppRoutes.catalogMap(code)) }
            )
        }
        composable(AppRoutes.CATALOG_MAP, arguments = listOf(navArgument(CATALOG_MAP_ARGUMENT) { type = NavType.StringType })) {
            MapRoute(onOpenSign = report, onBackFromType = goBack)
        }
        composable(AppRoutes.MY_SIGN_REPORTS) {
            ReportRoute(onBack = goBack)
        }
    }
}
