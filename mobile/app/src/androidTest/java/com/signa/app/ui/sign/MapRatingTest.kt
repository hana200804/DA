package com.signa.app.ui.sign

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.signa.app.R
import com.signa.app.domain.model.sign.SignDetail
import com.signa.app.domain.model.sign.SignRating
import com.signa.app.ui.map.MapScreen
import com.signa.app.ui.map.MapUiState
import com.signa.app.ui.map.SignMarkerUiState
import com.signa.app.ui.sign.detail.SignDetailUiState
import com.signa.app.ui.theme.SignaTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MapRatingTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun mapPopupOffersBothRatingsAndReporting() {
        val marker = SignMarkerUiState("s1", "P.127_50", "50 km/h", "", "")
        val detail = SignDetail(
            marker.id, marker.code, "PROHIBITORY", null, status = "APPROVED", confidence = .92,
            confirmCount = 18, denyCount = 2, updatedAt = "2026-12-14T10:00:00Z"
        )
        val ratings = mutableListOf<SignRating>()
        var reportedId: String? = null
        compose.setContent {
            SignaTheme {
                MapScreen(
                    state = MapUiState(signs = listOf(marker)),
                    onQueryChange = {},
                    onOpenSign = { reportedId = it },
                    detailSignId = marker.id,
                    feedbackState = SignDetailUiState(detail = detail, signedIn = true, loading = false),
                    onRate = { ratings.add(it) }
                )
            }
        }

        fun button(id: Int) = compose.onNodeWithText(compose.activity.getString(id))
        button(R.string.live_sign_confirm).performScrollTo().performClick()
        button(R.string.live_sign_deny).performScrollTo().performClick()
        button(R.string.report_sign).performClick()
        compose.runOnIdle {
            assertEquals(listOf(SignRating.CONFIRM, SignRating.DENY), ratings)
            assertEquals(marker.id, reportedId)
        }
    }
}
