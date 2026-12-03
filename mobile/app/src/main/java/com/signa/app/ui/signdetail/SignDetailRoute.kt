package com.signa.app.ui.signdetail

import androidx.compose.runtime.Composable
import com.signa.app.ui.signcatalog.CATALOG_TYPE_PREFIX
import com.signa.app.ui.signcatalog.SignCatalogTypeDetail

/** Navigation argument read by the catalog and live sign detail ViewModels. */
internal const val SIGN_ID_ARGUMENT = "signId"

@Composable
fun SignDetailRoute(
    onBack: () -> Unit,
    signId: String,
    onSignInRequired: () -> Unit = {},
    onShowOnMap: (String) -> Unit = {}
) {
    if (signId.startsWith(CATALOG_TYPE_PREFIX)) {
        SignCatalogTypeDetail(signId.removePrefix(CATALOG_TYPE_PREFIX), onBack, onShowOnMap)
    } else {
        SignDetailScreen(onBack, onSignInRequired)
    }
}
