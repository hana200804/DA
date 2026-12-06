package com.signa.app.data.local.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "imported_queue")
data class ImportedQueueEntity(@PrimaryKey val name: String)
