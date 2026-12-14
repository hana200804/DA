package com.signa.app.di

import android.content.Context
import android.net.Uri
import android.os.Build
import com.signa.app.domain.vision.PhotoProcessor
import com.signa.app.ui.drive.replay.VideoReplayError
import com.signa.app.ui.drive.replay.VideoReplayException
import com.signa.app.ui.drive.replay.VideoReplayRunner
import com.signa.app.vision.detector.ModelHashException
import com.signa.app.vision.photo.PhotoProcessorImpl
import com.signa.app.vision.replay.replayVideo
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException

@Module
@InstallIn(SingletonComponent::class)
internal abstract class VisionModule {
    @Binds
    abstract fun bindPhotoProcessor(processor: PhotoProcessorImpl): PhotoProcessor

    companion object {
        @Provides
        fun provideVideoReplayRunner(@ApplicationContext context: Context): VideoReplayRunner = visionReplayRunner(context)
    }
}

/** Nối màn phát lại với `vision/replay`, đổi lỗi của vision thành lý do màn hình hiểu được. */
internal fun visionReplayRunner(context: Context) = VideoReplayRunner { uri, onFrame ->
    if (Build.VERSION.SDK_INT < 28) throw VideoReplayException(VideoReplayError.OpenFailed)
    try {
        replayVideo(context, Uri.parse(uri), onFrame)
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
