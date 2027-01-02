package com.infodev.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class CpuThrottleSummary(
    val avgGips: Double = 0.0,
    val peakGips: Double = 0.0,
    val minGips: Double = 0.0,
    val throttlePercent: Int = 0,
    val avgRetentionPct: Int = 100,
    val minRetentionPct: Int = 100,
    val grade: String = "Chưa đo"
)

data class GpuBenchResult(
    val avgFps: Double = 0.0,
    val onePercentLowFps: Int = 0,
    val minFps: Int = 0,
    val maxFps: Int = 0,
    val stabilityPercent: Int = 100,
    val score: Int = 0,
    val startTempC: Double = 0.0,
    val peakTempC: Double = 0.0,
    val tempDeltaC: Double = 0.0,
    val totalFrames: Int = 0
)

data class StorageRamBenchResult(
    val seqWriteMbps: Double = 0.0,
    val seqReadMbps: Double = 0.0,
    val rand4kWriteMbps: Double = 0.0,
    val rand4kWriteIops: Int = 0,
    val rand4kReadMbps: Double = 0.0,
    val rand4kReadIops: Int = 0,
    val ramCopyGbps: Double = 0.0,
    val grade: String = "Chưa đo"
)

object DiagnosticsEngine {

    // --- Pure Testable Calculations ---

    fun computeThrottlingStats(
        gipsSamples: List<Double>,
        clockRetentionPct: List<Int>
    ): CpuThrottleSummary {
        val validGips = gipsSamples.filter { it > 0.0 && it.isFinite() }
        val avgGips = if (validGips.isNotEmpty()) validGips.average() else 0.0
        val peakGips = validGips.maxOrNull() ?: 0.0
        val minGips = validGips.minOrNull() ?: 0.0

        val throttlePct = if (peakGips > 0.0) {
            val tailWindow = if (validGips.size >= 4) {
                validGips.takeLast((validGips.size / 3).coerceAtLeast(2)).average()
            } else {
                minGips
            }
            val drop = ((peakGips - tailWindow) / peakGips) * 100.0
            drop.roundToInt().coerceIn(0, 100)
        } else 0

        val avgRet = if (clockRetentionPct.isNotEmpty()) {
            clockRetentionPct.average().roundToInt().coerceIn(0, 100)
        } else 100
        val minRet = clockRetentionPct.minOrNull()?.coerceIn(0, 100) ?: 100

        val grade = when {
            validGips.isEmpty() && clockRetentionPct.isEmpty() -> "Chưa đo"
            throttlePct <= 10 && avgRet >= 88 -> "Xuất sắc (Ổn định cao)"
            throttlePct <= 22 && avgRet >= 75 -> "Tốt (Ít tụt xung)"
            throttlePct <= 35 -> "Trung bình (Có hạ xung)"
            else -> "Throttle mạnh (Cần tản nhiệt)"
        }

        return CpuThrottleSummary(
            avgGips = avgGips,
            peakGips = peakGips,
            minGips = minGips,
            throttlePercent = throttlePct,
            avgRetentionPct = avgRet,
            minRetentionPct = minRet,
            grade = grade
        )
    }

    fun computeGpuBenchStats(
        frameTimesMs: List<Double>,
        startTempC: Double,
        peakTempC: Double
    ): GpuBenchResult {
        val valid = frameTimesMs.filter { it in 1.0..500.0 }
        if (valid.isEmpty()) {
            return GpuBenchResult(startTempC = startTempC, peakTempC = peakTempC, tempDeltaC = (peakTempC - startTempC).coerceAtLeast(0.0))
        }
        val avgFrameMs = valid.average()
        val avgFps = (1000.0 / avgFrameMs).coerceIn(1.0, 240.0)
        val sortedSlowestFirst = valid.sortedDescending()
        val lowCount = (sortedSlowestFirst.size * 0.01).roundToInt().coerceAtLeast(1)
        val onePctFrameMs = sortedSlowestFirst.take(lowCount).average()
        val onePctLowFps = (1000.0 / onePctFrameMs).roundToInt().coerceIn(1, 240)
        val minFps = (1000.0 / sortedSlowestFirst.first()).roundToInt().coerceIn(1, 240)
        val maxFps = (1000.0 / sortedSlowestFirst.last()).roundToInt().coerceIn(1, 240)
        val stabilityPct = ((onePctLowFps.toDouble() / avgFps) * 100.0).roundToInt().coerceIn(0, 100)
        val score = ((avgFps * 42.0) + (onePctLowFps * 18.0) + (stabilityPct * 6.0)).roundToInt().coerceAtLeast(0)
        val tempDelta = (peakTempC - startTempC).coerceAtLeast(0.0)

        return GpuBenchResult(
            avgFps = avgFps,
            onePercentLowFps = onePctLowFps,
            minFps = minFps,
            maxFps = maxFps,
            stabilityPercent = stabilityPct,
            score = score,
            startTempC = startTempC,
            peakTempC = peakTempC,
            tempDeltaC = tempDelta,
            totalFrames = valid.size
        )
    }

    fun gradeStorageBench(seqReadMbps: Double, rand4kReadIops: Int): String {
        return when {
            seqReadMbps >= 2400.0 || rand4kReadIops >= 45000 -> "UFS 4.0 / Flagship"
            seqReadMbps >= 1400.0 || rand4kReadIops >= 22000 -> "UFS 3.1 / Nhanh"
            seqReadMbps >= 650.0 || rand4kReadIops >= 8000 -> "UFS 2.2 / Khá"
            else -> "eMMC / Cơ bản"
        }
    }

    // --- Audio / Speaker / Cleaner / Haptics (#2) ---

    fun playStereoTone(channel: String, freqHz: Int = 660, durationMs: Int = 900) {
        val sampleRate = 44100
        val totalFrames = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(totalFrames * 2)
        val fadeFrames = (sampleRate * 0.015).toInt().coerceAtLeast(1)
        val playLeft = channel == "L" || channel == "BOTH"
        val playRight = channel == "R" || channel == "BOTH"
        val omega = (2.0 * PI * freqHz.coerceIn(80, 16000)) / sampleRate

        for (i in 0 until totalFrames) {
            val env = when {
                i < fadeFrames -> i.toDouble() / fadeFrames
                i > totalFrames - fadeFrames -> (totalFrames - i).toDouble() / fadeFrames
                else -> 1.0
            }
            val sample = (sin(omega * i) * env * 22000.0).toInt().coerceIn(-32767, 32767).toShort()
            pcm[i * 2] = if (playLeft) sample else 0
            pcm[i * 2 + 1] = if (playRight) sample else 0
        }

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
        }.getOrNull() ?: return

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 40L)
        } catch (_: Exception) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    fun runFrequencySweep(
        startHz: Int = 80,
        endHz: Int = 12000,
        durationMs: Int = 3500,
        onFreqUpdate: (Int) -> Unit,
        stopFlag: AtomicBoolean
    ) {
        val sampleRate = 44100
        val chunkFrames = 1024
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkFrames * 2)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf)
                .build()
        }.getOrNull() ?: return

        val totalFrames = (sampleRate * durationMs) / 1000
        val buf = ShortArray(chunkFrames)
        var frameIdx = 0
        var phase = 0.0
        val logRatio = kotlin.math.ln(endHz.coerceAtLeast(20).toDouble() / startHz.coerceAtLeast(20).toDouble())

        try {
            track.play()
            while (frameIdx < totalFrames && !stopFlag.get() && !Thread.currentThread().isInterrupted) {
                val n = minOf(chunkFrames, totalFrames - frameIdx)
                var curHz = startHz.toDouble()
                for (i in 0 until n) {
                    val progress = (frameIdx + i).toDouble() / totalFrames.coerceAtLeast(1)
                    curHz = startHz * kotlin.math.exp(logRatio * progress)
                    phase += (2.0 * PI * curHz) / sampleRate
                    if (phase > 2.0 * PI) phase -= 2.0 * PI
                    buf[i] = (sin(phase) * 20000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                track.write(buf, 0, n)
                onFreqUpdate(curHz.roundToInt())
                frameIdx += n
            }
        } catch (_: Exception) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    fun runSpeakerCleaner(
        durationMs: Int = 10000,
        onProgress: (Float) -> Unit,
        stopFlag: AtomicBoolean
    ) {
        val sampleRate = 44100
        val chunkFrames = 1024
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkFrames * 2)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf)
                .build()
        }.getOrNull() ?: return

        val totalFrames = (sampleRate * durationMs) / 1000
        val buf = ShortArray(chunkFrames)
        var frameIdx = 0
        var phase = 0.0

        try {
            track.play()
            while (frameIdx < totalFrames && !stopFlag.get() && !Thread.currentThread().isInterrupted) {
                val n = minOf(chunkFrames, totalFrames - frameIdx)
                for (i in 0 until n) {
                    val idx = frameIdx + i
                    val tSec = idx.toDouble() / sampleRate
                    // 165Hz acoustic pulse modulated gently between 155–175Hz for water/dust ejection
                    val modHz = 165.0 + 10.0 * sin(2.0 * PI * 2.2 * tSec)
                    phase += (2.0 * PI * modHz) / sampleRate
                    if (phase > 2.0 * PI) phase -= 2.0 * PI
                    val pulseEnv = 0.55 + 0.45 * sin(2.0 * PI * 3.5 * tSec)
                    buf[i] = (sin(phase) * pulseEnv * 30000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                track.write(buf, 0, n)
                frameIdx += n
                onProgress((frameIdx.toFloat() / totalFrames.coerceAtLeast(1)).coerceIn(0f, 1f))
            }
        } catch (_: Exception) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    fun triggerHapticPattern(context: Context, pattern: String) {
        runCatching {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (!vibrator.hasVibrator()) return@runCatching
            when (pattern) {
                "click" -> vibrator.vibrate(VibrationEffect.createOneShot(45, 180))
                "double" -> vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 65, 80, 65), intArrayOf(0, 220, 0, 255), -1))
                "heavy" -> vibrator.vibrate(VibrationEffect.createOneShot(320, 255))
                "ramp" -> vibrator.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0, 90, 90, 90, 90, 120),
                        intArrayOf(0, 60, 110, 165, 220, 255),
                        -1
                    )
                )
                else -> vibrator.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    class MicLevelMonitor(private val context: Context) {
        private var record: AudioRecord? = null
        private var worker: Thread? = null
        private val running = AtomicBoolean(false)

        @SuppressLint("MissingPermission")
        fun start(onLevel: (db: Double, level01: Float) -> Unit): Boolean {
            if (running.get()) return true
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                return false
            }
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val ar = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            }.getOrNull() ?: return false

            if (ar.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { ar.release() }
                return false
            }
            record = ar
            running.set(true)
            worker = Thread {
                val buf = ShortArray(1024)
                try {
                    ar.startRecording()
                    while (running.get() && !Thread.currentThread().isInterrupted) {
                        val read = ar.read(buf, 0, buf.size)
                        if (read > 0) {
                            var sumSq = 0.0
                            for (i in 0 until read) {
                                val s = buf[i].toDouble()
                                sumSq += s * s
                            }
                            val rms = sqrt(sumSq / read).coerceAtLeast(1.0)
                            val db = (20.0 * log10(rms / 32767.0) + 90.0).coerceIn(18.0, 96.0)
                            val norm = ((db - 22.0) / 68.0).toFloat().coerceIn(0f, 1f)
                            onLevel(db, norm)
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    runCatching { ar.stop() }
                    runCatching { ar.release() }
                }
            }.apply { start() }
            return true
        }

        fun stop() {
            running.set(false)
            worker?.interrupt()
            worker = null
            record?.let {
                runCatching { it.stop() }
                runCatching { it.release() }
            }
            record = null
        }
    }

    // --- Storage (Seq + Random 4K) & RAM Copy Bandwidth Benchmark (#5) ---

    fun runStorageAndRamBenchmark(
        context: Context,
        onStage: (String, Float) -> Unit,
        stopFlag: AtomicBoolean
    ): StorageRamBenchResult {
        val seqFile = File(context.cacheDir, "infodev_seq_bench.tmp")
        val rndFile = File(context.cacheDir, "infodev_4k_bench.tmp")
        val rng = Random(42L)
        try {
            // 1. Sequential Write (32 MB)
            onStage("Ghi tuần tự 32 MB...", 0.12f)
            val seqChunk = ByteArray(1024 * 1024)
            rng.nextBytes(seqChunk)
            val seqMb = 32
            val tWriteStart = System.nanoTime()
            FileOutputStream(seqFile).use { fos ->
                repeat(seqMb) {
                    if (stopFlag.get()) return StorageRamBenchResult()
                    fos.write(seqChunk)
                }
                fos.fd.sync()
            }
            val writeSec = ((System.nanoTime() - tWriteStart) / 1_000_000_000.0).coerceAtLeast(0.001)
            val seqWriteMbps = seqMb / writeSec

            // 2. Sequential Read (32 MB)
            onStage("Đọc tuần tự 32 MB...", 0.34f)
            val readBuf = ByteArray(256 * 1024)
            val tReadStart = System.nanoTime()
            var totalRead = 0L
            FileInputStream(seqFile).use { fis ->
                while (true) {
                    if (stopFlag.get()) return StorageRamBenchResult()
                    val n = fis.read(readBuf)
                    if (n <= 0) break
                    totalRead += n
                }
            }
            val readSec = ((System.nanoTime() - tReadStart) / 1_000_000_000.0).coerceAtLeast(0.001)
            val seqReadMbps = (totalRead / (1024.0 * 1024.0)) / readSec
            seqFile.delete()

            // 3. Random 4K Write (512 ops on 16 MB)
            onStage("Chuẩn bị tệp 4K (16 MB)...", 0.50f)
            val rndSizeMb = 16
            val totalBlocks = (rndSizeMb * 1024 * 1024) / 4096
            FileOutputStream(rndFile).use { fos ->
                repeat(rndSizeMb) {
                    if (stopFlag.get()) return StorageRamBenchResult()
                    fos.write(seqChunk)
                }
                fos.fd.sync()
            }

            onStage("Ghi ngẫu nhiên 4K (512 ops)...", 0.62f)
            val block = ByteArray(4096)
            rng.nextBytes(block)
            val wOps = 512
            val wOffsets = IntArray(wOps) { rng.nextInt(totalBlocks) }
            val tRwStart = System.nanoTime()
            RandomAccessFile(rndFile, "rws").use { raf ->
                for (i in 0 until wOps) {
                    if (stopFlag.get()) return StorageRamBenchResult()
                    raf.seek(wOffsets[i].toLong() * 4096L)
                    raf.write(block)
                }
            }
            val rwSec = ((System.nanoTime() - tRwStart) / 1_000_000_000.0).coerceAtLeast(0.001)
            val rand4kWriteIops = (wOps / rwSec).roundToInt()
            val rand4kWriteMbps = (wOps * 4.0 / 1024.0) / rwSec

            // 4. Random 4K Read (2048 ops on 16 MB)
            onStage("Đọc ngẫu nhiên 4K (2048 ops)...", 0.78f)
            val rOps = 2048
            val rOffsets = IntArray(rOps) { rng.nextInt(totalBlocks) }
            val tRrStart = System.nanoTime()
            RandomAccessFile(rndFile, "r").use { raf ->
                for (i in 0 until rOps) {
                    if (stopFlag.get()) return StorageRamBenchResult()
                    raf.seek(rOffsets[i].toLong() * 4096L)
                    raf.readFully(block)
                }
            }
            val rrSec = ((System.nanoTime() - tRrStart) / 1_000_000_000.0).coerceAtLeast(0.001)
            val rand4kReadIops = (rOps / rrSec).roundToInt()
            val rand4kReadMbps = (rOps * 4.0 / 1024.0) / rrSec
            rndFile.delete()

            // 5. RAM Copy Bandwidth (16 MB × 40 copies)
            onStage("Đo băng thông RAM (640 MB)...", 0.92f)
            val ramBufSize = 16 * 1024 * 1024
            val src = ByteArray(ramBufSize) { (it and 0x7F).toByte() }
            val dst = ByteArray(ramBufSize)
            val copies = 40
            val tRamStart = System.nanoTime()
            repeat(copies) {
                if (stopFlag.get()) return StorageRamBenchResult()
                System.arraycopy(src, 0, dst, 0, ramBufSize)
            }
            val ramSec = ((System.nanoTime() - tRamStart) / 1_000_000_000.0).coerceAtLeast(0.001)
            val ramCopyGbps = ((ramBufSize.toDouble() * copies) / (1024.0 * 1024.0 * 1024.0)) / ramSec

            onStage("Hoàn tất", 1f)
            return StorageRamBenchResult(
                seqWriteMbps = seqWriteMbps,
                seqReadMbps = seqReadMbps,
                rand4kWriteMbps = rand4kWriteMbps,
                rand4kWriteIops = rand4kWriteIops,
                rand4kReadMbps = rand4kReadMbps,
                rand4kReadIops = rand4kReadIops,
                ramCopyGbps = ramCopyGbps,
                grade = gradeStorageBench(seqReadMbps, rand4kReadIops)
            )
        } finally {
            runCatching { if (seqFile.exists()) seqFile.delete() }
            runCatching { if (rndFile.exists()) rndFile.delete() }
        }
    }

    // --- OpenGL ES 2.0 3D GPU Benchmark Renderer (#4) ---

    class GpuBenchmarkRenderer(
        private val onFrameMs: (Double) -> Unit
    ) : GLSurfaceView.Renderer {

        private val particleCount = 2400
        private var cubeProgram = 0
        private var particleProgram = 0

        private val mvpMatrix = FloatArray(16)
        private val projMatrix = FloatArray(16)
        private val viewMatrix = FloatArray(16)
        private val modelMatrix = FloatArray(16)
        private val tempMatrix = FloatArray(16)

        private var angle = 0f
        private var lastFrameNs = 0L

        private val cubeVertices: FloatBuffer
        private val cubeColors: FloatBuffer
        private val cubeNormals: FloatBuffer
        private val particlePositions: FloatBuffer
        private val particleColors: FloatBuffer

        init {
            val vData = floatArrayOf(
                // Front
                -1f, 1f, 1f, -1f, -1f, 1f, 1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f, 1f, 1f, 1f,
                // Right
                1f, 1f, 1f, 1f, -1f, 1f, 1f, 1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f,
                // Back
                1f, 1f, -1f, 1f, -1f, -1f, -1f, 1f, -1f, 1f, -1f, -1f, -1f, -1f, -1f, -1f, 1f, -1f,
                // Left
                -1f, 1f, -1f, -1f, -1f, -1f, -1f, 1f, 1f, -1f, -1f, -1f, -1f, -1f, 1f, -1f, 1f, 1f,
                // Top
                -1f, 1f, -1f, -1f, 1f, 1f, 1f, 1f, -1f, -1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, -1f,
                // Bottom
                1f, -1f, -1f, 1f, -1f, 1f, -1f, -1f, -1f, 1f, -1f, 1f, -1f, -1f, 1f, -1f, -1f, -1f
            )
            val facePalette = arrayOf(
                floatArrayOf(0.0f, 0.90f, 1.0f, 1f),
                floatArrayOf(0.06f, 0.73f, 0.51f, 1f),
                floatArrayOf(0.55f, 0.36f, 0.96f, 1f),
                floatArrayOf(0.96f, 0.25f, 0.37f, 1f),
                floatArrayOf(0.96f, 0.62f, 0.04f, 1f),
                floatArrayOf(0.22f, 0.74f, 0.97f, 1f)
            )
            val cData = FloatArray(36 * 4)
            for (f in 0 until 6) {
                val col = facePalette[f]
                for (v in 0 until 6) {
                    val base = (f * 6 + v) * 4
                    cData[base] = col[0]
                    cData[base + 1] = col[1]
                    cData[base + 2] = col[2]
                    cData[base + 3] = col[3]
                }
            }
            val faceNormals = arrayOf(
                floatArrayOf(0f, 0f, 1f),
                floatArrayOf(1f, 0f, 0f),
                floatArrayOf(0f, 0f, -1f),
                floatArrayOf(-1f, 0f, 0f),
                floatArrayOf(0f, 1f, 0f),
                floatArrayOf(0f, -1f, 0f)
            )
            val nData = FloatArray(36 * 3)
            for (f in 0 until 6) {
                val n = faceNormals[f]
                for (v in 0 until 6) {
                    val base = (f * 6 + v) * 3
                    nData[base] = n[0]
                    nData[base + 1] = n[1]
                    nData[base + 2] = n[2]
                }
            }

            cubeVertices = allocateBuffer(vData)
            cubeColors = allocateBuffer(cData)
            cubeNormals = allocateBuffer(nData)

            val rng = Random(1337L)
            val pPos = FloatArray(particleCount * 3)
            val pCol = FloatArray(particleCount * 4)
            for (i in 0 until particleCount) {
                val theta = rng.nextDouble() * 2.0 * PI
                val radius = 1.8 + rng.nextDouble() * 2.8
                val y = (rng.nextDouble() - 0.5) * 4.2
                pPos[i * 3] = (radius * kotlin.math.cos(theta)).toFloat()
                pPos[i * 3 + 1] = y.toFloat()
                pPos[i * 3 + 2] = (radius * sin(theta)).toFloat()
                val t = rng.nextFloat()
                pCol[i * 4] = if (t < 0.5f) 0.0f else 0.58f
                pCol[i * 4 + 1] = if (t < 0.5f) 0.90f else 0.35f
                pCol[i * 4 + 2] = if (t < 0.5f) 1.0f else 0.96f
                pCol[i * 4 + 3] = 0.85f
            }
            particlePositions = allocateBuffer(pPos)
            particleColors = allocateBuffer(pCol)
        }

        private fun allocateBuffer(data: FloatArray): FloatBuffer =
            ByteBuffer.allocateDirect(data.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply { put(data); position(0) }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0.03f, 0.05f, 0.09f, 1.0f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

            val cubeVs = """
                uniform mat4 uMVP;
                attribute vec4 aPos;
                attribute vec4 aColor;
                attribute vec3 aNormal;
                varying vec4 vColor;
                varying float vLight;
                void main() {
                    gl_Position = uMVP * aPos;
                    vec3 lightDir = normalize(vec3(0.45, 0.75, 0.90));
                    vLight = 0.38 + 0.62 * max(dot(normalize(aNormal), lightDir), 0.0);
                    vColor = aColor;
                }
            """.trimIndent()
            val cubeFs = """
                precision mediump float;
                varying vec4 vColor;
                varying float vLight;
                void main() {
                    gl_FragColor = vec4(vColor.rgb * vLight, vColor.a);
                }
            """.trimIndent()
            cubeProgram = linkProgram(cubeVs, cubeFs)

            val partVs = """
                uniform mat4 uMVP;
                attribute vec4 aPos;
                attribute vec4 aColor;
                varying vec4 vColor;
                void main() {
                    gl_Position = uMVP * aPos;
                    gl_PointSize = 4.5;
                    vColor = aColor;
                }
            """.trimIndent()
            val partFs = """
                precision mediump float;
                varying vec4 vColor;
                void main() {
                    vec2 d = gl_PointCoord - vec2(0.5);
                    if (dot(d, d) > 0.25) discard;
                    gl_FragColor = vColor;
                }
            """.trimIndent()
            particleProgram = linkProgram(partVs, partFs)

            Matrix.setLookAtM(viewMatrix, 0, 0f, 1.2f, 6.6f, 0f, 0f, 0f, 0f, 1f, 0f)
            lastFrameNs = System.nanoTime()
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            val h = height.coerceAtLeast(1)
            GLES20.glViewport(0, 0, width, h)
            val ratio = width.toFloat() / h.toFloat()
            Matrix.perspectiveM(projMatrix, 0, 48f, ratio, 1f, 40f)
        }

        override fun onDrawFrame(gl: GL10?) {
            val now = System.nanoTime()
            val dtMs = (now - lastFrameNs) / 1_000_000.0
            lastFrameNs = now
            if (dtMs in 1.0..500.0) onFrameMs(dtMs)

            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            angle = (angle + 1.35f) % 360f

            // Draw rotating lit cube
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.rotateM(modelMatrix, 0, angle, 0.7f, 1.0f, 0.35f)
            Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)

            GLES20.glUseProgram(cubeProgram)
            val cMvp = GLES20.glGetUniformLocation(cubeProgram, "uMVP")
            val cPos = GLES20.glGetAttribLocation(cubeProgram, "aPos")
            val cCol = GLES20.glGetAttribLocation(cubeProgram, "aColor")
            val cNor = GLES20.glGetAttribLocation(cubeProgram, "aNormal")

            GLES20.glUniformMatrix4fv(cMvp, 1, false, mvpMatrix, 0)
            GLES20.glEnableVertexAttribArray(cPos)
            GLES20.glVertexAttribPointer(cPos, 3, GLES20.GL_FLOAT, false, 0, cubeVertices)
            GLES20.glEnableVertexAttribArray(cCol)
            GLES20.glVertexAttribPointer(cCol, 4, GLES20.GL_FLOAT, false, 0, cubeColors)
            GLES20.glEnableVertexAttribArray(cNor)
            GLES20.glVertexAttribPointer(cNor, 3, GLES20.GL_FLOAT, false, 0, cubeNormals)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
            GLES20.glDisableVertexAttribArray(cPos)
            GLES20.glDisableVertexAttribArray(cCol)
            GLES20.glDisableVertexAttribArray(cNor)

            // Draw orbiting particle cloud
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.rotateM(modelMatrix, 0, -angle * 0.55f, 0f, 1f, 0.18f)
            Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
            Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)

            GLES20.glUseProgram(particleProgram)
            val pMvp = GLES20.glGetUniformLocation(particleProgram, "uMVP")
            val pPos = GLES20.glGetAttribLocation(particleProgram, "aPos")
            val pCol = GLES20.glGetAttribLocation(particleProgram, "aColor")

            GLES20.glUniformMatrix4fv(pMvp, 1, false, mvpMatrix, 0)
            GLES20.glEnableVertexAttribArray(pPos)
            GLES20.glVertexAttribPointer(pPos, 3, GLES20.GL_FLOAT, false, 0, particlePositions)
            GLES20.glEnableVertexAttribArray(pCol)
            GLES20.glVertexAttribPointer(pCol, 4, GLES20.GL_FLOAT, false, 0, particleColors)
            GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particleCount)
            GLES20.glDisableVertexAttribArray(pPos)
            GLES20.glDisableVertexAttribArray(pCol)
        }

        private fun compileShader(type: Int, src: String): Int {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, src)
            GLES20.glCompileShader(s)
            return s
        }

        private fun linkProgram(vs: String, fs: String): Int {
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, compileShader(GLES20.GL_VERTEX_SHADER, vs))
            GLES20.glAttachShader(p, compileShader(GLES20.GL_FRAGMENT_SHADER, fs))
            GLES20.glLinkProgram(p)
            return p
        }
    }
}
