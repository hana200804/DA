package com.signa.app.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Nhóm biển đang lọc trên bản đồ, giữ lại sau khi mở lại ứng dụng. */
class MapFilterDataStore @Inject constructor(private val store: DataStore<Preferences>) {
    val categories: Flow<Set<String>> = store.data.map { it[CATEGORIES].orEmpty() }.catch {
        if (it is IOException) emit(emptySet()) else throw it
    }

    suspend fun toggle(code: String) {
        store.edit { preferences ->
            val current = preferences[CATEGORIES].orEmpty()
            preferences[CATEGORIES] = if (code in current) current - code else current + code
        }
    }

    /** Loại biển người dùng bỏ chọn trong bảng lọc; rỗng nghĩa là hiện mọi loại. */
    val hiddenTypes: Flow<Set<String>> = store.data.map { it[HIDDEN_TYPES].orEmpty() }.catch {
        if (it is IOException) emit(emptySet()) else throw it
    }

    suspend fun setHiddenTypes(codes: Set<String>) {
        store.edit { if (codes.isEmpty()) it.remove(HIDDEN_TYPES) else it[HIDDEN_TYPES] = codes }
    }

    suspend fun clear() {
        store.edit { it.remove(CATEGORIES) }
    }

    private companion object {
        val CATEGORIES = stringSetPreferencesKey("map_sign_categories")
        val HIDDEN_TYPES = stringSetPreferencesKey("map_hidden_sign_types")
    }
}
