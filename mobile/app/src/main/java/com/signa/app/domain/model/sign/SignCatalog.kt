package com.signa.app.domain.model.sign

/** Danh mục loại biển, có sẵn ngoại tuyến và được làm mới từ backend. */
data class SignCatalog(
    val categories: List<SignCategory>,
    val types: List<SignType>,
    val labelMapVersion: Int? = null
)
