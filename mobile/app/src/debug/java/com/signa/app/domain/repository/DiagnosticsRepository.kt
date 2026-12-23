package com.signa.app.domain.repository

import com.signa.app.domain.model.diagnostics.MeasurementSummary
import com.signa.app.domain.model.location.DeviceLocation
import com.signa.app.domain.model.recognition.VisionFrame

data class DiagnosticResult(val summary: MeasurementSummary, val json: String)

interface DiagnosticsRepository {
    suspend fun deviceInformation(): String
    fun begin(warmupSeconds: Int)
    fun record(frame: VisionFrame, location: DeviceLocation?)
    fun snapshot(): MeasurementSummary
    suspend fun finish(metadata: Map<String, String> = emptyMap()): DiagnosticResult
    fun locationAgeSeconds(location: DeviceLocation): Double
    suspend fun export(document: String, content: String)
}
