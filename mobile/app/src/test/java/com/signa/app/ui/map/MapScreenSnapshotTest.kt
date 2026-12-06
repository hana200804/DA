package com.signa.app.ui.map

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapDestination
import com.signa.app.domain.model.map.RoadRoute
import com.signa.app.domain.model.map.RoutingOptions
import com.signa.app.domain.model.map.RoutingVehicle
import com.signa.app.ui.map.directions.DirectionsUiState
import com.signa.app.ui.map.directions.MapPanel
import com.signa.app.ui.map.directions.MapSearchMode
import com.signa.app.ui.map.components.SignFilterContent
import com.signa.app.domain.model.sign.SignCategory
import com.signa.app.domain.model.sign.SignType
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.signa.app.ui.theme.SignaTheme
import org.junit.Rule
import org.junit.Test

/** Ảnh xem trước màn bản đồ (nền là hình minh hoạ, không phải VietMap). Ghi ảnh: `recordPaparazziDebug`. */
class MapScreenSnapshotTest {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, theme = "android:Theme.Material.Light.NoActionBar")

    private val here = GeoPoint(20.9420, 105.7480)
    private val map = MapUiState(mapStatus = MapLoadStatus.Ready, viewportControls = true,
        userLocation = DeviceLocation(here, 8f, 0, false))
    private val phenikaa = MapDestination("p", "Đại Học Phenikaa", "Phường Yên Nghĩa, Hà Đông, Hà Nội", GeoPoint(20.9628, 105.7469))
    private val route = RoadRoute(here, phenikaa.point, listOf(here, phenikaa.point), 2400.0, 8 * 60_000L, RoutingOptions(RoutingVehicle.CAR))

    private fun shot(name: String, directions: DirectionsUiState, state: MapUiState = map) = paparazzi.snapshot(name) {
        SignaTheme(darkTheme = false) { MapScreen(state, {}, {}, directions = directions) }
    }

    @Test fun banDau() = shot("1-ban-dau", DirectionsUiState())

    @Test fun dangLayViTri() = shot("2-dang-lay-vi-tri", DirectionsUiState(), map.copy(userLocation = null, isLocating = true))

    @Test fun thongTinDiaDiem() = shot("3-thong-tin-dia-diem", DirectionsUiState(
        panel = MapPanel.PLACE_INFO, query = phenikaa.name, destination = phenikaa))

    private val types = listOf("P.101" to "Đường cấm", "P.102" to "Cấm đi ngược chiều", "P.103a" to "Cấm xe ô tô",
        "P.103b" to "Cấm ô tô rẽ phải", "P.104" to "Cấm mô tô", "P.106a" to "Cấm ô tô tải", "P.107" to "Cấm ô tô khách",
        "P.108" to "Cấm xe kéo rơ-moóc", "P.110a" to "Cấm xe đạp", "P.127" to "Tốc độ tối đa cho phép")
        .mapIndexed { i, (code, name) -> SignType(code, "PROHIBITORY", name, "Biển báo $name", if (code == "P.127") 50 else null, recognizable = true) }
    private val filterState = map.copy(signTypes = types, hiddenTypes = setOf("P.104", "P.107"),
        categories = listOf(SignCategory("PROHIBITORY", "Biển cấm", sortOrder = 1), SignCategory("MANDATORY", "Biển hiệu lệnh", sortOrder = 2)))

    @Test fun locBienBao() = paparazzi.snapshot("5-loc-bien-bao") {
        SignaTheme(darkTheme = false) { Surface { SignFilterContent(filterState, { _, _ -> }, {}, Modifier.fillMaxSize()) } }
    }

    @Test fun chiTietBien() {
        val sign = SignMarkerUiState("s1", "R.302a", "Phải đi vòng sang bên phải", "Biển báo phải đi vòng sang bên phải", "20.94200, 105.74800", position = here)
        paparazzi.snapshot("6-chi-tiet-bien") {
            SignaTheme(darkTheme = false) {
                MapScreen(map.copy(signs = listOf(sign), selectedSignId = "s1"), {}, {}, detailSignId = "s1",
                    directions = DirectionsUiState(searchMode = MapSearchMode.SIGNS))
            }
        }
    }

    @Test fun chiTietBienTraCuu() = paparazzi.snapshot("7-chi-tiet-tra-cuu") {
        SignaTheme(darkTheme = false) {
            com.signa.app.ui.components.SignTypeDetailDialog("P.127", "Tốc độ tối đa cho phép",
                "Báo tốc độ tối đa cho phép các xe cơ giới chạy, trừ xe ưu tiên theo quy định.", null, 50, "Biển cấm",
                onDismiss = {}, actionLabel = "Xem trên bản đồ", onAction = {})
        }
    }

    @Test fun duongDi() = shot("4-duong-di", DirectionsUiState(
        panel = MapPanel.ROUTE_PREVIEW, query = phenikaa.name, destination = phenikaa, route = route))
}
