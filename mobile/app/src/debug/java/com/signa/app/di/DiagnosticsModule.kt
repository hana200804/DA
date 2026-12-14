package com.signa.app.di

import android.content.Context
import androidx.core.net.toUri
import android.os.Build
import com.signa.app.data.repository.DiagnosticsRepositoryImpl
import com.signa.app.domain.repository.DiagnosticsRepository
import com.signa.app.ui.drive.replay.VideoReplayError
import com.signa.app.ui.drive.replay.VideoReplayException
import com.signa.app.ui.drive.replay.VideoReplayRunner
import com.signa.app.vision.detector.ModelHashException
import com.signa.app.vision.replay.replayVideo
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.CancellationException

@Module
@InstallIn(ViewModelComponent::class)
internal abstract class DiagnosticsModule {
    @Binds abstract fun bindDiagnostics(implementation: DiagnosticsRepositoryImpl): DiagnosticsRepository

    companion object {
        @Provides fun provideReplay(@ApplicationContext context: Context): VideoReplayRunner = visionReplayRunner(context)
    }
}

internal fun visionReplayRunner(context: Context) = VideoReplayRunner { uri, trackerEnabled, onFrame ->
    if (Build.VERSION.SDK_INT < 28) throw VideoReplayException(VideoReplayError.OpenFailed)
    try {
        replayVideo(context, uri.toUri(), onFrame, trackerEnabled)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: ModelHashException) {
        throw VideoReplayException(VideoReplayError.ModelIntegrity, failure)
    } catch (failure: Exception) {
        throw VideoReplayException(VideoReplayError.OpenFailed, failure)
    } catch (failure: LinkageError) {
        throw VideoReplayException(VideoReplayError.Analysis, failure)
    }
}
