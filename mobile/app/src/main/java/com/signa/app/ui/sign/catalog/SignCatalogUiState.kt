package com.signa.app.ui.sign.catalog

import com.signa.app.domain.model.sign.SignCategory
import com.signa.app.domain.model.sign.SignType

data class SignCatalogUiState(
    /** Nhóm biển theo thứ tự hiển thị. */
    val categories: List<SignCategory> = emptyList(),
    /** Loại biển đã lọc theo từ khoá và nhóm. */
    val types: List<SignType> = emptyList(),
    val query: String = "",
    /** Nhóm đang chọn; null là tất cả. */
    val group: String? = null,
    /** Đã có danh mục (đóng gói sẵn hoặc đã tải) để hiển thị. */
    val hasCatalog: Boolean = false,
    val loading: Boolean = true,
    val failed: Boolean = false,
    /** Loại biển đang xem ở trang chi tiết loại biển. */
    val detailType: SignType? = null,
    val detailCategoryName: String? = null
) {
    fun categoryName(code: String): String? = categories.firstOrNull { it.code == code }?.name
}
