package com.signa.app.domain.repository

import kotlinx.coroutines.flow.Flow

/** Bộ lọc nhóm biển trên bản đồ, lưu trên máy. */
interface MapFilterRepository {
    val categories: Flow<Set<String>>
    suspend fun toggle(code: String)
    suspend fun clear()
}
