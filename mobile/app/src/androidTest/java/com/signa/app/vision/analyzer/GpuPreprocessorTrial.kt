package com.signa.app.vision.analyzer

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES31
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Thử nghiệm riêng: không nằm trong đường xử lý camera/video của ứng dụng. */
internal class GpuPreprocessorTrial(private val size: Int) : AutoCloseable {
    private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private var context = EGL14.EGL_NO_CONTEXT
    private var surface = EGL14.EGL_NO_SURFACE
    private val ownerThread = Thread.currentThread()
    private val buffers = IntArray(2)
    private var program = 0
    private var source = ByteBuffer.allocateDirect(0)
    private val output = ByteBuffer.allocateDirect(size * size * 3 * 4).order(ByteOrder.nativeOrder())

    init {
        try {
            check(EGL14.eglInitialize(display, IntArray(2), 0, IntArray(2), 0))
            val configs = arrayOfNulls<EGLConfig>(1)
            check(EGL14.eglChooseConfig(display, intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE), 0, configs, 0, 1, IntArray(1), 0))
            val config = checkNotNull(configs[0])
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
            check(context != EGL14.EGL_NO_CONTEXT)
            surface = EGL14.eglCreatePbufferSurface(display, config,
                intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            check(surface != EGL14.EGL_NO_SURFACE)
            current {
                val shader = GLES31.glCreateShader(GLES31.GL_COMPUTE_SHADER)
                GLES31.glShaderSource(shader, SHADER)
                GLES31.glCompileShader(shader)
                val status = IntArray(1)
                GLES31.glGetShaderiv(shader, GLES31.GL_COMPILE_STATUS, status, 0)
                val compileLog = GLES31.glGetShaderInfoLog(shader)
                if (status[0] == 0) {
                    GLES31.glDeleteShader(shader)
                    error(compileLog)
                }
                program = GLES31.glCreateProgram()
                GLES31.glAttachShader(program, shader)
                GLES31.glLinkProgram(program)
                GLES31.glDeleteShader(shader)
                GLES31.glGetProgramiv(program, GLES31.GL_LINK_STATUS, status, 0)
                check(status[0] != 0) { GLES31.glGetProgramInfoLog(program) }
                GLES31.glGenBuffers(2, buffers, 0)
                GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, buffers[1])
                GLES31.glBufferData(GLES31.GL_SHADER_STORAGE_BUFFER, output.capacity(), null, GLES31.GL_DYNAMIC_READ)
                check(GLES31.glGetError() == GLES31.GL_NO_ERROR)
            }
        } catch (failure: Throwable) {
            close()
            throw failure
        }
    }

    fun prepare(pixels: IntArray, width: Int, height: Int): PreparedFrame = current {
        require(pixels.size >= width * height)
        val transform = Letterbox.fit(width, height, size)
        val inputBytes = width * height * 4
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, buffers[0])
        if (source.capacity() != inputBytes) {
            source = ByteBuffer.allocateDirect(inputBytes).order(ByteOrder.nativeOrder())
            GLES31.glBufferData(GLES31.GL_SHADER_STORAGE_BUFFER, inputBytes, null, GLES31.GL_DYNAMIC_DRAW)
        }
        source.asIntBuffer().put(pixels, 0, width * height)
        GLES31.glBufferSubData(GLES31.GL_SHADER_STORAGE_BUFFER, 0, inputBytes, source.rewind())
        GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER, 0, buffers[0])
        GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER, 1, buffers[1])
        GLES31.glUseProgram(program)
        GLES31.glUniform2i(GLES31.glGetUniformLocation(program, "sourceSize"), width, height)
        GLES31.glUniform2i(GLES31.glGetUniformLocation(program, "resizedSize"), transform.resizedWidth, transform.resizedHeight)
        GLES31.glUniform2i(GLES31.glGetUniformLocation(program, "padding"), transform.left, transform.top)
        GLES31.glUniform1i(GLES31.glGetUniformLocation(program, "size"), size)
        GLES31.glDispatchCompute((size + 15) / 16, (size + 15) / 16, 1)
        GLES31.glMemoryBarrier(GLES31.GL_SHADER_STORAGE_BARRIER_BIT or GLES31.GL_BUFFER_UPDATE_BARRIER_BIT)
        GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, buffers[1])
        val mapped = GLES31.glMapBufferRange(GLES31.GL_SHADER_STORAGE_BUFFER, 0,
            output.capacity(), GLES31.GL_MAP_READ_BIT) as? ByteBuffer
        checkNotNull(mapped) { "GPU tensor readback failed" }
        try {
            output.clear()
            output.put(mapped)
        } finally {
            check(GLES31.glUnmapBuffer(GLES31.GL_SHADER_STORAGE_BUFFER))
        }
        check(GLES31.glGetError() == GLES31.GL_NO_ERROR)
        output.rewind()
        PreparedFrame(output, transform)
    }

    private inline fun <T> current(block: () -> T): T {
        check(Thread.currentThread() === ownerThread) { "GPU preprocessing must run on its initialization thread" }
        val previousDisplay = EGL14.eglGetCurrentDisplay()
        val previousContext = EGL14.eglGetCurrentContext()
        val previousDraw = EGL14.eglGetCurrentSurface(EGL14.EGL_DRAW)
        val previousRead = EGL14.eglGetCurrentSurface(EGL14.EGL_READ)
        check(EGL14.eglMakeCurrent(display, surface, surface, context))
        return try {
            block()
        } finally {
            if (previousDisplay != EGL14.EGL_NO_DISPLAY) {
                check(EGL14.eglMakeCurrent(previousDisplay, previousDraw, previousRead, previousContext))
            } else {
                check(EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT))
            }
        }
    }

    override fun close() {
        check(Thread.currentThread() === ownerThread) { "GPU preprocessing must close on its initialization thread" }
        try {
            if (context != EGL14.EGL_NO_CONTEXT && surface != EGL14.EGL_NO_SURFACE) current {
                GLES31.glDeleteBuffers(2, buffers, 0)
                if (program != 0) GLES31.glDeleteProgram(program)
            }
        } catch (failure: RuntimeException) {
            Log.w("SignaPreprocess", "Không thể nhả tài nguyên GL bằng context hiện tại", failure)
        } finally {
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            surface = EGL14.EGL_NO_SURFACE
            context = EGL14.EGL_NO_CONTEXT
        }
        // Không terminate default display vì UI và GPU delegate có thể đang dùng nó.
    }

    private companion object {
        val SHADER = """
            #version 310 es
            precision highp float;
            precision highp int;
            layout(local_size_x=16, local_size_y=16) in;
            layout(std430, binding=0) readonly buffer InputPixels { uint pixels[]; };
            layout(std430, binding=1) writeonly buffer OutputTensor { float tensor[]; };
            uniform ivec2 sourceSize;
            uniform ivec2 resizedSize;
            uniform ivec2 padding;
            uniform int size;
            vec3 rgb(ivec2 point) {
                uint p = pixels[point.y * sourceSize.x + point.x];
                return vec3(float((p >> 16u) & 255u), float((p >> 8u) & 255u), float(p & 255u));
            }
            void main() {
                ivec2 target = ivec2(gl_GlobalInvocationID.xy);
                if (target.x >= size || target.y >= size) return;
                ivec2 inner = target - padding;
                vec3 result = vec3(114.0 / 255.0);
                if (all(greaterThanEqual(inner, ivec2(0))) && all(lessThan(inner, resizedSize))) {
                    vec2 source = clamp((vec2(inner) + vec2(0.5)) *
                        (vec2(sourceSize) / vec2(resizedSize)) - vec2(0.5),
                        vec2(0.0), vec2(sourceSize - 1));
                    ivec2 low = ivec2(source);
                    ivec2 high = min(low + 1, sourceSize - 1);
                    vec2 weight = source - vec2(low);
                    vec3 upper = rgb(low) * (1.0 - weight.x) + rgb(ivec2(high.x, low.y)) * weight.x;
                    vec3 lower = rgb(ivec2(low.x, high.y)) * (1.0 - weight.x) + rgb(high) * weight.x;
                    result = roundEven(upper * (1.0 - weight.y) + lower * weight.y) / 255.0;
                }
                int offset = (target.y * size + target.x) * 3;
                tensor[offset] = result.r;
                tensor[offset + 1] = result.g;
                tensor[offset + 2] = result.b;
            }
        """.trimIndent()
    }
}
