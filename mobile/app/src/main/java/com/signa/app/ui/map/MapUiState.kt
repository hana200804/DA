package com.signa.app.ui.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.location.LocationProblem
import com.signa.app.domain.model.map.GeoPoint
import com.signa.app.domain.model.map.MapCluster
import com.signa.app.domain.model.map.MapViewport
import com.signa.app.domain.model.map.VisibleSigns
import com.signa.app.domain.model.sign.SignCatalog
import com.signa.app.domain.model.sign.SignCategory
import com.signa.app.domain.model.sign.SignType
import com.signa.app.domain.repository.MapFilterRepository
import com.signa.app.domain.repository.SignCatalogRepository
import com.signa.app.domain.repository.SignRepository
import com.signa.app.ui.signcatalog.CATALOG_MAP_ARGUMENT
import com.signa.app.ui.signcatalog.signDataCall
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MapLoadStatus { Loading, Ready, MissingKey, Failed }

data class MapCameraTarget(val point: GeoPoint, val requestId: Long)

data class MapUiState(
    val signs: List<SignMarkerUiState> = emptyList(),
    val selectedSignId: String? = null,
    val query: String = "",
    val speedFilter: Int? = null,
    val availableSpeedLimits: List<Int> = emptyList(),
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
    val mapStatus: MapLoadStatus = MapLoadStatus.Loading,
    val isLocating: Boolean = false,
    val userLocation: DeviceLocation? = null,
    val locationProblem: LocationProblem? = null,
    val cameraTarget: MapCameraTarget? = null,
    val retryMapId: Int = 0,
    val clusters: List<MapCluster> = emptyList(),
    val signStatuses: Map<String, String> = emptyMap(),
    val categories: List<SignCategory> = emptyList(),
    val activeCategories: Set<String> = emptySet(),
    val activeSignType: String? = null,
    /** Mọi loại biển trong danh mục, cho bảng lọc. */
    val signTypes: List<SignType> = emptyList(),
    /** Loại biển đang bị ẩn trong bảng lọc. */
    val hiddenTypes: Set<String> = emptySet(),
    /** Mở từ danh mục nhưng chưa có biển nào thuộc loại đó trên bản đồ. */
    val typeNotFound: Boolean = false,
    val viewportControls: Boolean = false
) {
    val selectedSign: SignMarkerUiState? get() = signs.firstOrNull { it.id == selectedSignId } ?: signs.firstOrNull()
    val positionedSigns: List<SignMarkerUiState> get() = signs.filter { it.position != null }
}

data class SignMarkerUiState(
    val id: String,
    val code: String,
    val name: String,
    val meaning: String,
    val locationName: String,
    val speedLimitKmh: Int? = null,
    val position: GeoPoint? = null,
    val iconUrl: String? = null
)

data class SignViewportUiState(
    val visible: VisibleSigns = VisibleSigns(),
    val selectedId: String? = null,
    val loading: Boolean = true,
    val hasError: Boolean = false
)
