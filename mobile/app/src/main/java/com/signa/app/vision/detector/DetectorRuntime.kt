package com.signa.app.vision.detector

import android.util.Log
import java.nio.ByteBuffer
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate

internal enum class DetectorAcceleration { CPU, GPU, AUTO }

/** Tạo, chạy và đóng trên cùng một luồng; AUTO có thể chuyển về CPU khi GPU lỗi. */
internal class DetectorRuntime private constructor(
    private val bytes: ByteBuffer,
    private val acceleration: DetectorAcceleration,
    var interpreter: Interpreter,
    private var gpu: GpuDelegate?
) : AutoCloseable {
    private val ownerThread = Thread.currentThread()
    val backend: String get() = if (gpu == null) "CPU XNNPACK" else "GPU"

    fun run(input: ByteBuffer, output: ByteBuffer) {
        check(gpu == null || Thread.currentThread() === ownerThread) {
            "GPU inference must run on its initialization thread"
        }
        try {
            interpreter.run(input.rewind(), output.rewind())
        } catch (failure: RuntimeException) {
            fallback(failure, input, output)
        } catch (failure: LinkageError) {
            fallback(failure, input, output)
        }
    }

    private fun fallback(failure: Throwable, input: ByteBuffer, output: ByteBuffer) {
        if (gpu == null || acceleration != DetectorAcceleration.AUTO) throw failure
        Log.w(TAG, "GPU lỗi khi suy luận, chuyển về CPU XNNPACK", failure)
        close()
        interpreter = cpu(bytes)
        interpreter.run(input.rewind(), output.rewind())
    }

    override fun close() {
        try {
            interpreter.close()
        } finally {
            gpu?.close()
            gpu = null
        }
    }

    companion object {
        private const val TAG = "SignaRuntime"

        fun create(bytes: ByteBuffer, acceleration: DetectorAcceleration): DetectorRuntime {
            if (acceleration == DetectorAcceleration.CPU) {
                return DetectorRuntime(bytes, acceleration, cpu(bytes), null)
            }
            var delegate: GpuDelegate? = null
            try {
                val options = CompatibilityList().use { compatibility ->
                    if (acceleration == DetectorAcceleration.AUTO && !compatibility.isDelegateSupportedOnThisDevice) {
                        Log.i(TAG, "Thiết bị ngoài danh sách GPU hỗ trợ, dùng CPU XNNPACK")
                        return DetectorRuntime(bytes, acceleration, cpu(bytes), null)
                    }
                    compatibility.bestOptionsForThisDevice
                }
                delegate = GpuDelegate(options)
                val interpreter = Interpreter(bytes.asReadOnlyBuffer(), Interpreter.Options()
                    .setUseXNNPACK(false).setNumThreads(SignDetector.THREADS).addDelegate(delegate))
                Log.i(TAG, "Đã nạp model với GPU delegate")
                return DetectorRuntime(bytes, acceleration, interpreter, delegate)
            } catch (failure: RuntimeException) {
                delegate?.close()
                if (acceleration == DetectorAcceleration.GPU) throw failure
                Log.w(TAG, "Không khởi tạo được GPU, dùng CPU XNNPACK", failure)
            } catch (failure: LinkageError) {
                delegate?.close()
                if (acceleration == DetectorAcceleration.GPU) throw failure
                Log.w(TAG, "Không nạp được thư viện GPU, dùng CPU XNNPACK", failure)
            }
            return DetectorRuntime(bytes, acceleration, cpu(bytes), null)
        }

        private fun cpu(bytes: ByteBuffer) = Interpreter(bytes.asReadOnlyBuffer(),
            Interpreter.Options().setUseXNNPACK(true).setNumThreads(SignDetector.THREADS))
    }
}
