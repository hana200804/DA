# Mẫu code Signa Android

Thay `Xxx` / `xxx` bằng tên thật. Mẫu dựng từ những chỗ trong repo đã làm đúng: `ui/settings` (màn hình), `ui/auth` (sự kiện một lần), `SignRepositoryImpl` (apiCall + đổi lỗi), `SignDetailViewModelTest` (test với fake).

## Mục lục

1. Domain: model, lỗi, interface
2. Data: DTO, API, mapper, repository, bind Hilt
3. Dispatcher inject
4. UI: UiState, ViewModel, Event, Route, Screen
5. Điều hướng
6. Test: fake, ViewModel test
7. Room: thêm bảng hoặc cột

---

## 1. Domain

```kotlin
// domain/model/xxx/Xxx.kt — chỉ Kotlin, không annotation thư viện
package com.signa.app.domain.model.xxx

data class Xxx(
    val id: String,
    val signTypeCode: String,      // tên theo docs/07-api.md
    val position: GeoPoint?,       // cột NULL trong docs/06 → nullable
    val status: XxxStatus          // chuỗi trạng thái app cần rẽ nhánh → enum
)

enum class XxxStatus { PENDING, ACCEPTED, REJECTED }
```

```kotlin
// domain/model/xxx/XxxError.kt — lỗi nghiệp vụ mà màn hình cần phân biệt
enum class XxxError { NOT_FOUND, FORBIDDEN, CONFLICT }

class XxxException(val error: XxxError, cause: Throwable? = null) : Exception(error.name, cause)
```

```kotlin
// domain/repository/XxxRepository.kt
interface XxxRepository {
    fun observe(): Flow<List<Xxx>>
    suspend fun load(id: String): Xxx
    suspend fun save(item: Xxx)
}
```

## 2. Data

```kotlin
// data/remote/signa/dto/XxxDto.kt — khớp đúng JSON
@Serializable
data class XxxDto(
    val id: String,
    val signTypeCode: String,
    val location: LocationDto? = null,
    val status: String
)
```

```kotlin
// data/remote/signa/api/XxxApi.kt — đường dẫn tương đối với API_BASE_URL (.../api/v1/)
interface XxxApi {
    @GET("xxx/{id}")
    suspend fun detail(@Path("id") id: String): XxxDto
}
```

```kotlin
// data/mapper/XxxMapper.kt
internal fun XxxDto.toDomain() = Xxx(
    id = id,
    signTypeCode = signTypeCode,
    position = location?.let { GeoPoint(it.lat, it.lng) },
    status = XxxStatus.valueOf(status)
)
```

```kotlin
// data/repository/XxxRepositoryImpl.kt
@Singleton
class XxxRepositoryImpl @Inject constructor(
    private val api: XxxApi,
    private val json: Json,
    @param:IoDispatcher private val io: CoroutineDispatcher
) : XxxRepository {

    override suspend fun load(id: String): Xxx = xxxErrors {
        apiCall(json) { api.detail(id) }.toDomain()     // luôn bọc apiCall
    }

    // Đọc asset/file: trong hàm suspend, trên dispatcher inject — không trong @Provides
    private suspend fun readBundled(context: Context): String = withContext(io) {
        context.assets.open("xxx.json").bufferedReader().use { it.readText() }
    }
    // ...
}

/** Đổi mã HTTP mà màn hình cần hiểu sang lỗi domain; lỗi khác ném nguyên. */
private suspend fun <T> xxxErrors(block: suspend () -> T): T = try {
    block()
} catch (failure: ApiException) {
    val error = when (failure.status) {
        404 -> XxxError.NOT_FOUND
        403 -> XxxError.FORBIDDEN
        409 -> XxxError.CONFLICT
        else -> throw failure
    }
    throw XxxException(error, failure)
}
```

```kotlin
// di/RepositoryModule.kt — chỉ repository
@Binds @Singleton abstract fun bindXxx(implementation: XxxRepositoryImpl): XxxRepository

// di/NetworkModule.kt — Api mới
@Provides @Singleton fun provideXxxApi(retrofit: Retrofit): XxxApi = retrofit.create()
```

Xem `NetworkModule` hiện có để lấy đúng tên Retrofit/qualifier đang dùng trước khi thêm.

## 3. Dispatcher inject

Nếu `di/CoroutineModule.kt` chưa có qualifier, thêm một lần rồi dùng ở mọi nơi:

```kotlin
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class IoDispatcher
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class DefaultDispatcher

@Provides @IoDispatcher fun provideIo(): CoroutineDispatcher = Dispatchers.IO
@Provides @DefaultDispatcher fun provideDefault(): CoroutineDispatcher = Dispatchers.Default
```

Test truyền `StandardTestDispatcher()` vào constructor.

## 4. UI

```kotlin
// ui/<tab>/xxx/XxxUiState.kt — dữ liệu thuần, đã sẵn để vẽ
data class XxxUiState(
    val items: List<Xxx> = emptyList(),      // đã lọc/sắp xếp trong ViewModel
    val query: String = "",
    val isLoading: Boolean = false,
    val error: XxxScreenError? = null
)

enum class XxxScreenError { Load, Save, NotFound, Forbidden }
```

```kotlin
// ui/<tab>/xxx/XxxEvent.kt — chỉ khi có sự kiện một lần
internal sealed interface XxxEvent {
    data class OpenSign(val id: String) : XxxEvent
    data object Saved : XxxEvent
}
```

```kotlin
// ui/<tab>/xxx/XxxViewModel.kt
@HiltViewModel
class XxxViewModel @Inject constructor(
    private val repository: XxxRepository,
    @param:DefaultDispatcher private val compute: CoroutineDispatcher
) : ViewModel() {
    private val mutableState = MutableStateFlow(XxxUiState(isLoading = true))
    val state: StateFlow<XxxUiState> = mutableState.asStateFlow()

    private val eventChannel = Channel<XxxEvent>(Channel.BUFFERED)
    internal val events = eventChannel.receiveAsFlow()

    private var all: List<Xxx> = emptyList()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            mutableState.update { it.copy(isLoading = true, error = null) }
            try {
                all = repository.observe().first()
                publish()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: XxxException) {
                mutableState.update { it.copy(isLoading = false, error = failure.error.toScreenError()) }
            } catch (_: IOException) {
                mutableState.update { it.copy(isLoading = false, error = XxxScreenError.Load) }
            }
        }
    }

    fun setQuery(value: String) {
        mutableState.update { it.copy(query = value) }
        viewModelScope.launch { publish() }
    }

    fun open(id: String) {
        viewModelScope.launch { eventChannel.send(XxxEvent.OpenSign(id)) }
    }

    // Logic lọc ở đây, không ở Route/Screen
    private suspend fun publish() {
        val query = state.value.query.trim()
        val visible = withContext(compute) {
            all.filter { query.isEmpty() || it.signTypeCode.contains(query, ignoreCase = true) }
        }
        mutableState.update { it.copy(items = visible, isLoading = false) }
    }

    private fun XxxError.toScreenError() = when (this) {
        XxxError.NOT_FOUND -> XxxScreenError.NotFound
        XxxError.FORBIDDEN -> XxxScreenError.Forbidden
        XxxError.CONFLICT -> XxxScreenError.Save
    }
}
```

```kotlin
// ui/<tab>/xxx/XxxRoute.kt — nối ViewModel, quyền, điều hướng; không tính toán
@Composable
fun XxxRoute(
    onOpenSign: (String) -> Unit,
    viewModel: XxxViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is XxxEvent.OpenSign -> onOpenSign(event.id)
                XxxEvent.Saved -> Unit
            }
        }
    }
    XxxScreen(
        state = state,
        onQueryChange = viewModel::setQuery,
        onOpen = viewModel::open,
        onRetry = viewModel::refresh
    )
}
```

```kotlin
// ui/<tab>/xxx/XxxScreen.kt — chỉ vẽ; preview/snapshot gọi trực tiếp hàm này
@Composable
fun XxxScreen(
    state: XxxUiState,
    onQueryChange: (String) -> Unit,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit = {}
) {
    SignaPage(stringResource(R.string.xxx_title)) {
        if (state.isLoading) CircularProgressIndicator()
        state.error?.let { error ->
            Text(stringResource(error.messageRes), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
        state.items.forEach { item ->
            TextButton(onClick = { onOpen(item.id) }) { Text(item.signTypeCode) }
        }
    }
}

private val XxxScreenError.messageRes: Int
    get() = when (this) {
        XxxScreenError.Load -> R.string.xxx_load_error
        XxxScreenError.Save -> R.string.xxx_save_error
        XxxScreenError.NotFound -> R.string.xxx_not_found
        XxxScreenError.Forbidden -> R.string.xxx_forbidden
    }
```

```xml
<!-- res/values/strings.xml -->
<string name="xxx_title">…</string>
<string name="xxx_load_error">Không tải được dữ liệu.</string>
```

```kotlin
// src/debug/java/com/signa/app/preview/PreviewSample.kt — thêm UiState mẫu
// src/debug/java/com/signa/app/preview/ScreenPreview.kt
@Preview @Composable private fun XxxPreview() = SignaTheme {
    XxxScreen(PreviewSample.xxx, onQueryChange = {}, onOpen = {})
}
```

## 5. Điều hướng

```kotlin
// ui/navigation/AppRoutes.kt
const val XXX = "xxx"
fun xxxDetail(id: String) = "xxx/${Uri.encode(id)}"

// ui/navigation/MainNavHost.kt
composable(AppRoutes.XXX) {
    XxxRoute(onOpenSign = openSign)
}
```

Màn hình không nhận `NavController`; chỉ nhận lambda.

## 6. Test

```kotlin
// src/test/java/com/signa/app/fake/FakeXxxRepository.kt
class FakeXxxRepository(initial: List<Xxx> = emptyList()) : XxxRepository {
    private val items = MutableStateFlow(initial)
    var failure: Throwable? = null          // đặt để giả lập lỗi
    val saved = mutableListOf<Xxx>()        // ghi lại lời gọi để test kiểm tra

    override fun observe(): Flow<List<Xxx>> = items
    override suspend fun load(id: String): Xxx {
        failure?.let { throw it }
        return items.value.first { it.id == id }
    }
    override suspend fun save(item: Xxx) {
        failure?.let { throw it }
        saved += item
    }
}
```

```kotlin
// src/test/java/com/signa/app/ui/<tab>/xxx/XxxViewModelTest.kt
@OptIn(ExperimentalCoroutinesApi::class)
class XxxViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeXxxRepository(listOf(sample("P.127_50"), sample("W.201a")))
    private lateinit var model: XxxViewModel

    @Before fun prepare() {
        Dispatchers.setMain(dispatcher)
        model = XxxViewModel(repository, dispatcher)
    }

    @After fun cleanUp() {
        model.viewModelScope.cancel()
        Dispatchers.resetMain()
    }

    @Test fun queryFiltersItemsInViewModel() = runTest(dispatcher) {
        advanceUntilIdle()
        model.setQuery("P.127")
        advanceUntilIdle()
        assertEquals(listOf("P.127_50"), model.state.value.items.map { it.signTypeCode })
    }

    @Test fun forbiddenBecomesScreenError() = runTest(dispatcher) {
        repository.failure = XxxException(XxxError.FORBIDDEN)
        model.refresh()
        advanceUntilIdle()
        assertEquals(XxxScreenError.Forbidden, model.state.value.error)
    }
}
```

Repository gọi backend: test bằng `MockWebServer` trong `src/test/.../data/repository/`, phản hồi mẫu đặt ở `src/test/resources/`. Xem `SignRepositoryImplTest`.

## 7. Room: thêm bảng hoặc cột

1. Sửa/thêm `@Entity` trong `data/local/database/entity/`, DAO trong `dao/`.
2. `SignaDatabase`: thêm entity vào `entities`, tăng `version`.
3. `DatabaseMigration.kt`: `val MIGRATION_N_N1 = object : Migration(N, N + 1) { override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("…") } }`.
4. `DatabaseModule`: `.addMigrations(…, MIGRATION_N_N1)`.
5. Build để KSP sinh `app/schemas/…/SignaDatabase/<N+1>.json`, commit file đó.
6. Thêm ca vào `androidTest/.../DatabaseMigrationTest.kt`.
