package com.signa.app.ui.map.directions

import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.location.LocationProblem
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapDestination
import com.signa.app.domain.model.map.MapServiceProblem
import com.signa.app.domain.model.map.PlaceSuggestion
import com.signa.app.domain.model.map.RoadRoute
import com.signa.app.ui.map.MapCameraTarget

enum class MapSearchMode { ADDRESSES, SIGNS }

/** Trạng thái màn bản đồ: khám phá, thẻ thông tin địa điểm, xem tuyến. Xem `mobile/MAP_SETUP.md`. */
enum class MapPanel { EXPLORE, PLACE_INFO, ROUTE_PREVIEW }

/** Ô địa chỉ đang được nhập; gợi ý chọn được gán cho ô này. */
enum class RouteField { ORIGIN, DESTINATION }

data class DirectionsUiState(
    val searchMode: MapSearchMode = MapSearchMode.ADDRESSES,
    val panel: MapPanel = MapPanel.EXPLORE,
    val activeField: RouteField = RouteField.DESTINATION,
    /** Chữ trong ô điểm đến. */
    val query: String = "",
    /** Chữ trong ô điểm đầu; rỗng nghĩa là dùng vị trí của bạn. */
    val originQuery: String = "",
    val suggestions: List<PlaceSuggestion> = emptyList(),
    val resultsVisible: Boolean = false,
    val isSearching: Boolean = false,
    val isResolving: Boolean = false,
    val placeProblem: MapServiceProblem? = null,
    val lastRequestedPlace: PlaceSuggestion? = null,
    val destination: MapDestination? = null,
    /** Điểm đầu đã chọn; null nghĩa là dùng vị trí hiện tại của thiết bị. */
    val origin: MapDestination? = null,
    /** Đang chờ người dùng chạm lên bản đồ để chọn điểm đầu. */
    val pickingOrigin: Boolean = false,
    val originFix: DeviceLocation? = null,
    val locationProblem: LocationProblem? = null,
    val route: RoadRoute? = null,
    val isRouting: Boolean = false,
    val routeProblem: MapServiceProblem? = null,
    /** Tăng mỗi khi điểm đầu hoặc điểm đến đổi; giao diện xin quyền vị trí (nếu cần) rồi tính tuyến. */
    val routeRequest: Long = 0,
    val cameraTarget: MapCameraTarget? = null,
    val fitRouteRequest: Long = 0
)

data class DirectionsActions(
    val onMode: (MapSearchMode) -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onOriginQuery: (String) -> Unit = {},
    val onActiveField: (RouteField) -> Unit = {},
    val onSelectPlace: (PlaceSuggestion) -> Unit = {},
    val onRetryPlace: () -> Unit = {},
    val onClear: () -> Unit = {},
    val onPlanRoute: () -> Unit = {},
    val onOriginCurrentLocation: () -> Unit = {},
    val onPickOriginOnMap: () -> Unit = {},
    /** Nút "Đường đi" trên thẻ địa điểm. */
    val onOpenRoute: () -> Unit = {},
    /** Quay lại một bước: Xem tuyến → Thông tin → Khám phá. */
    val onBack: () -> Unit = {},
    /** Đóng hẳn tuyến và địa điểm, về Khám phá. */
    val onClose: () -> Unit = {},
    val onSwap: () -> Unit = {},
    val onFitRoute: () -> Unit = {},
    /** Chạm ra ngoài ô nhập: đóng danh sách gợi ý. */
    val onHideResults: () -> Unit = {}
)

data class MapViewportInsets(val top: Int = 0, val bottom: Int = 0)

internal fun GeoPoint.label(): String = String.format(java.util.Locale.ROOT, "%.5f, %.5f", latitude, longitude)
