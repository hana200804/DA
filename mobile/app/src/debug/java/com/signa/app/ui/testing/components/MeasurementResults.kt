package com.signa.app.ui.testing.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.signa.app.R
import com.signa.app.domain.model.diagnostics.MeasurementSummary

@Composable
internal fun MeasurementResults(summary: MeasurementSummary) {
    Text(stringResource(R.string.testing_summary, summary.frames, summary.elapsedSeconds, summary.fps))
    Text(stringResource(R.string.testing_counts, summary.rawDetections, summary.confirmedTracks))
    if (summary.runtime.isNotEmpty()) Text(stringResource(R.string.testing_runtime, summary.runtime))
    if (summary.frames == 0) Text(stringResource(R.string.testing_no_samples))
    val labels = listOf(R.string.testing_preprocess, R.string.testing_inference, R.string.testing_nms,
        R.string.testing_tracking, R.string.testing_total)
    summary.latency.forEachIndexed { index, latency ->
        Text(stringResource(R.string.testing_latency, stringResource(labels[index]), latency.p50Ms, latency.p95Ms))
    }
}
