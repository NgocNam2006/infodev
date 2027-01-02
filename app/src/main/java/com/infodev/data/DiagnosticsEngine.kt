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

    val GPU_LOAD_MULTIPLIERS = listOf(10, 30, 60, 100, 150, 200, 250, 300, 350, 400, 450, 500)

    data class GpuLoadSpec(
        val multiplier: Int,
        val itersPerPass: Int,
        val raymarchPasses: Int,
        val use3OctaveFbm: Boolean,
        val knotCount: Int,
        val particleCount: Int,
        val particlePasses: Int
    ) {
        val totalRaymarchSteps: Int get() = itersPerPass * raymarchPasses
        val totalTriangles: Int get() = knotCount * 11_200
        val totalParticles: Int get() = particleCount * particlePasses
    }

    fun gpuLoadSpecFor(multiplier: Int): GpuLoadSpec = when (multiplier) {
        10 -> GpuLoadSpec(10, 24, 1, false, 3, 32_000, 1)
        30 -> GpuLoadSpec(30, 48, 1, false, 4, 48_000, 1)
        60 -> GpuLoadSpec(60, 80, 1, true, 6, 64_000, 1)
        100 -> GpuLoadSpec(100, 64, 2, true, 8, 64_000, 2)
        150 -> GpuLoadSpec(150, 64, 3, true, 10, 64_000, 2)
        200 -> GpuLoadSpec(200, 64, 4, true, 12, 64_000, 2)
        250 -> GpuLoadSpec(250, 64, 5, true, 14, 64_000, 3)
        300 -> GpuLoadSpec(300, 64, 6, true, 16, 64_000, 3)
        350 -> GpuLoadSpec(350, 64, 7, true, 18, 64_000, 3)
        400 -> GpuLoadSpec(400, 64, 8, true, 20, 64_000, 4)
        450 -> GpuLoadSpec(450, 64, 9, true, 22, 64_000, 4)
        500 -> GpuLoadSpec(500, 64, 10, true, 24, 64_000, 4)
        else -> GpuLoadSpec(30, 48, 1, false, 4, 48_000, 1)
    }

    fun computeGpuBenchStats(
        frameTimesMs: List<Double>,
        startTempC: Double,
        peakTempC: Double
    ): GpuBenchResult {
        val valid = frameTimesMs.filter { it in 1.0..3000.0 }
        if (valid.isEmpty()) {
            return GpuBenchResult(startTempC = startTempC, peakTempC = peakTempC, tempDeltaC = (peakTempC - startTempC).coerceAtLeast(0.0))
        }
        val avgFrameMs = valid.average()
        val avgFps = (1000.0 / avgFrameMs).coerceIn(0.3, 240.0)
        val sortedSlowestFirst = valid.sortedDescending()
        val lowCount = (sortedSlowestFirst.size * 0.01).roundToInt().coerceAtLeast(1)
        val onePctFrameMs = sortedSlowestFirst.take(lowCount).average()
        val onePctLowFps = (1000.0 / onePctFrameMs).roundToInt().coerceIn(0, 240)
        val minFps = (1000.0 / sortedSlowestFirst.first()).roundToInt().coerceIn(0, 240)
        val maxFps = (1000.0 / sortedSlowestFirst.last()).roundToInt().coerceIn(0, 240)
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

    // --- OpenGL ES 2.0 Flagship Heavy 3D GPU Benchmark Renderer (10×–500× Multi-Pass) ---

    class GpuBenchmarkRenderer(
        private val loadMultiplier: Int = 30,
        private val onFrameMs: (Double) -> Unit
    ) : GLSurfaceView.Renderer {

        private val spec = gpuLoadSpecFor(loadMultiplier)
        private val particleCount = spec.particleCount
        private val knotU = 200
        private val knotV = 28
        private val knotVertexCount = knotU * knotV * 6

        private var plasmaProgram = 0
        private var knotProgram = 0
        private var particleProgram = 0

        private val mvpMatrix = FloatArray(16)
        private val projMatrix = FloatArray(16)
        private val viewMatrix = FloatArray(16)
        private val modelMatrix = FloatArray(16)
        private val tempMatrix = FloatArray(16)

        private var angle = 0f
        private var timeSec = 0f
        private var aspect = 1f
        private var lastFrameNs = 0L

        private val quadVertices: FloatBuffer
        private val knotVertices: FloatBuffer
        private val knotNormals: FloatBuffer
        private val particlePositions: FloatBuffer
        private val particleColors: FloatBuffer

        init {
            // Pass 1: full-screen quad for volumetric 3D Gyroid + Fractal Fold + FBM raymarch shader
            quadVertices = allocateBuffer(
                floatArrayOf(
                    -1f, -1f, 1f, -1f, -1f, 1f,
                    -1f, 1f, 1f, -1f, 1f, 1f
                )
            )

            // Pass 2: ultra-subdivided procedural (p=3, q=2) 3D Torus Knot (11,200 tris per knot)
            val vOut = FloatArray(knotVertexCount * 3)
            val nOut = FloatArray(knotVertexCount * 3)
            val tubeR = 0.23f
            fun knotCenter(u: Double): FloatArray {
                val p = 3.0
                val q = 2.0
                val r = kotlin.math.cos(q * u) + 2.0
                return floatArrayOf(
                    (r * kotlin.math.cos(p * u)).toFloat() * 0.62f,
                    (r * sin(p * u)).toFloat() * 0.62f,
                    (-sin(q * u)).toFloat() * 0.62f
                )
            }
            fun knotFrameVertex(ui: Int, vi: Int): Pair<FloatArray, FloatArray> {
                val u = (ui % knotU).toDouble() / knotU * (2.0 * PI)
                val uNext = u + 0.008
                val c = knotCenter(u)
                val cN = knotCenter(uNext)
                var tx = cN[0] - c[0]; var ty = cN[1] - c[1]; var tz = cN[2] - c[2]
                val tLen = sqrt((tx * tx + ty * ty + tz * tz).toDouble()).toFloat().coerceAtLeast(1e-5f)
                tx /= tLen; ty /= tLen; tz /= tLen

                val upX = 0f; val upY = 0f; val upZ = 1f
                var bx = ty * upZ - tz * upY
                var by = tz * upX - tx * upZ
                var bz = tx * upY - ty * upX
                var bLen = sqrt((bx * bx + by * by + bz * bz).toDouble()).toFloat()
                if (bLen < 1e-3f) {
                    bx = 1f; by = 0f; bz = 0f; bLen = 1f
                }
                bx /= bLen; by /= bLen; bz /= bLen
                val nx0 = by * tz - bz * ty
                val ny0 = bz * tx - bx * tz
                val nz0 = bx * ty - by * tx

                val v = (vi % knotV).toDouble() / knotV * (2.0 * PI)
                val cv = kotlin.math.cos(v).toFloat()
                val sv = sin(v).toFloat()
                val nrm = floatArrayOf(
                    nx0 * cv + bx * sv,
                    ny0 * cv + by * sv,
                    nz0 * cv + bz * sv
                )
                val pos = floatArrayOf(
                    c[0] + tubeR * nrm[0],
                    c[1] + tubeR * nrm[1],
                    c[2] + tubeR * nrm[2]
                )
                return pos to nrm
            }

            var ptr = 0
            fun writeVert(pair: Pair<FloatArray, FloatArray>) {
                vOut[ptr] = pair.first[0]; vOut[ptr + 1] = pair.first[1]; vOut[ptr + 2] = pair.first[2]
                nOut[ptr] = pair.second[0]; nOut[ptr + 1] = pair.second[1]; nOut[ptr + 2] = pair.second[2]
                ptr += 3
            }

            for (u in 0 until knotU) {
                for (v in 0 until knotV) {
                    val p00 = knotFrameVertex(u, v)
                    val p10 = knotFrameVertex(u + 1, v)
                    val p11 = knotFrameVertex(u + 1, v + 1)
                    val p01 = knotFrameVertex(u, v + 1)
                    writeVert(p00); writeVert(p10); writeVert(p11)
                    writeVert(p00); writeVert(p11); writeVert(p01)
                }
            }
            knotVertices = allocateBuffer(vOut)
            knotNormals = allocateBuffer(nOut)

            // Pass 3: 32k / 48k / 64k additive glowing orbiting particles
            val rng = Random(2027L)
            val pPos = FloatArray(particleCount * 3)
            val pCol = FloatArray(particleCount * 4)
            for (i in 0 until particleCount) {
                val theta = rng.nextDouble() * 2.0 * PI
                val phi = (rng.nextDouble() - 0.5) * PI
                val radius = 1.55 + rng.nextDouble() * 3.25
                val cosPhi = kotlin.math.cos(phi)
                pPos[i * 3] = (radius * cosPhi * kotlin.math.cos(theta)).toFloat()
                pPos[i * 3 + 1] = (radius * sin(phi)).toFloat() * 0.90f
                pPos[i * 3 + 2] = (radius * cosPhi * sin(theta)).toFloat()
                val t = rng.nextFloat()
                when {
                    t < 0.34f -> { pCol[i * 4] = 0.0f; pCol[i * 4 + 1] = 0.94f; pCol[i * 4 + 2] = 1.0f }
                    t < 0.67f -> { pCol[i * 4] = 1.0f; pCol[i * 4 + 1] = 0.16f; pCol[i * 4 + 2] = 0.52f }
                    else -> { pCol[i * 4] = 0.68f; pCol[i * 4 + 1] = 0.36f; pCol[i * 4 + 2] = 1.0f }
                }
                pCol[i * 4 + 3] = 0.42f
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
            GLES20.glClearColor(0.02f, 0.03f, 0.07f, 1.0f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)

            // Multi-pass Volumetric 3D Gyroid + Fractal Fold + FBM Raymarch Shader (24 -> 640 total steps/pixel)
            val iters = spec.itersPerPass
            val stepLenStr = when {
                spec.multiplier >= 100 -> "0.105"
                spec.multiplier >= 60 -> "0.095"
                spec.multiplier >= 30 -> "0.135"
                else -> "0.19"
            }
            val gainStr = when {
                spec.multiplier >= 100 -> "0.044"
                spec.multiplier >= 60 -> "0.038"
                spec.multiplier >= 30 -> "0.056"
                else -> "0.088"
            }
            val plasmaVs = """
                attribute vec2 aPos;
                varying vec2 vUv;
                void main() {
                    vUv = aPos;
                    gl_Position = vec4(aPos, 0.0, 1.0);
                }
            """.trimIndent()
            val plasmaFs = """
                #ifdef GL_FRAGMENT_PRECISION_HIGH
                precision highp float;
                #else
                precision mediump float;
                #endif
                varying vec2 vUv;
                uniform float uTime;
                uniform float uAspect;
                uniform float uLayerOffset;
                uniform float uWeight;
                float hash(vec3 p) {
                    p = fract(p * 0.3183099 + vec3(0.1, 0.2, 0.3));
                    p *= 17.0;
                    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
                }
                float noise(vec3 x) {
                    vec3 i = floor(x);
                    vec3 f = fract(x);
                    f = f * f * (3.0 - 2.0 * f);
                    return mix(
                        mix(mix(hash(i + vec3(0,0,0)), hash(i + vec3(1,0,0)), f.x),
                            mix(hash(i + vec3(0,1,0)), hash(i + vec3(1,1,0)), f.x), f.y),
                        mix(mix(hash(i + vec3(0,0,1)), hash(i + vec3(1,0,1)), f.x),
                            mix(hash(i + vec3(0,1,1)), hash(i + vec3(1,1,1)), f.x), f.y), f.z
                    );
                }
                float gyroid(vec3 p) {
                    return dot(sin(p), cos(p.yzx));
                }
                void main() {
                    vec2 uv = vec2(vUv.x * uAspect, vUv.y);
                    vec3 ro = vec3(sin(uTime * 0.25 + uLayerOffset) * 0.6, cos(uTime * 0.19 - uLayerOffset) * 0.4, uTime * 0.42 + uLayerOffset);
                    vec3 rd = normalize(vec3(uv, 1.32));
                    vec3 acc = vec3(0.0);
                    float d = uLayerOffset * 0.22;
                    float stepLen = $stepLenStr;
                    for (int i = 0; i < $iters; i++) {
                        vec3 p = ro + rd * (0.35 + d);
                        vec3 q = abs(fract(p * 0.48) - 0.5) * 4.2;
                        float g = abs(gyroid(q + uTime * 0.18 + uLayerOffset));
                        float fbm = noise(p * 1.55) + 0.5 * noise(p * 3.2 - uTime * 0.22);
                        ${if (spec.use3OctaveFbm) "fbm += 0.25 * noise(p * 6.4 + uTime * 0.35 + uLayerOffset);" else ""}
                        float caustic = exp(-g * 3.6);
                        float density = max(0.0, fbm - 0.58) * 0.85 + caustic * 0.42;
                        vec3 tint = mix(
                            vec3(0.03, 0.46, 0.72),
                            vec3(0.84, 0.10, 0.46),
                            sin(d * 2.1 + g + uTime * 0.55 + uLayerOffset) * 0.5 + 0.5
                        );
                        acc += tint * density * $gainStr;
                        d += stepLen;
                    }
                    vec3 tone = acc / (vec3(1.0) + acc * 0.65);
                    gl_FragColor = vec4((vec3(0.02, 0.03, 0.07) + tone) * uWeight, 1.0);
                }
            """.trimIndent()
            plasmaProgram = linkProgram(plasmaVs, plasmaFs)

            // 4-light orbiting procedural bump-mapped Blinn-Phong + chromatic Fresnel shader
            val knotVs = """
                uniform mat4 uMVP;
                uniform mat4 uModel;
                attribute vec4 aPos;
                attribute vec3 aNormal;
                varying vec3 vNormal;
                varying vec3 vWorldPos;
                void main() {
                    vec4 wp = uModel * aPos;
                    vWorldPos = wp.xyz;
                    vNormal = normalize(mat3(uModel) * aNormal);
                    gl_Position = uMVP * aPos;
                }
            """.trimIndent()
            val knotFs = """
                #ifdef GL_FRAGMENT_PRECISION_HIGH
                precision highp float;
                #else
                precision mediump float;
                #endif
                varying vec3 vNormal;
                varying vec3 vWorldPos;
                uniform vec3 uBaseColor;
                uniform vec3 uRimColor;
                uniform float uTime;
                void main() {
                    vec3 N0 = normalize(vNormal);
                    // Procedural 3D micro-bump perturbation for heavy ALU fragment cost
                    vec3 bump = vec3(
                        sin(vWorldPos.x * 28.0 + uTime * 2.6) * cos(vWorldPos.y * 24.0),
                        cos(vWorldPos.y * 28.0 - uTime * 2.1) * sin(vWorldPos.z * 24.0),
                        sin(vWorldPos.z * 28.0 + uTime * 1.9) * cos(vWorldPos.x * 24.0)
                    ) * 0.18;
                    vec3 N = normalize(N0 + bump);
                    vec3 V = normalize(vec3(0.0, 0.4, 5.4) - vWorldPos);

                    vec3 L1 = normalize(vec3(sin(uTime * 0.9) * 1.1, 0.85, cos(uTime * 0.9) * 1.1));
                    vec3 L2 = normalize(vec3(-cos(uTime * 0.7) * 1.1, -0.55, sin(uTime * 0.7) * 1.1));
                    vec3 L3 = normalize(vec3(0.2, sin(uTime * 1.3) * 1.2, 0.9));
                    vec3 L4 = normalize(vec3(-0.8, 0.4, -0.7));

                    float d1 = max(dot(N, L1), 0.0);
                    float d2 = max(dot(N, L2), 0.0);
                    float d3 = max(dot(N, L3), 0.0);
                    float d4 = max(dot(N, L4), 0.0);

                    float s1 = pow(max(dot(N, normalize(L1 + V)), 0.0), 56.0);
                    float s2 = pow(max(dot(N, normalize(L2 + V)), 0.0), 42.0);
                    float s3 = pow(max(dot(N, normalize(L3 + V)), 0.0), 34.0);
                    float s4 = pow(max(dot(N, normalize(L4 + V)), 0.0), 28.0);

                    float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.6);
                    vec3 chromRim = vec3(
                        fresnel * (0.9 + 0.1 * sin(uTime * 2.0)),
                        fresnel * (0.7 + 0.3 * sin(uTime * 2.0 + 2.1)),
                        fresnel * (0.85 + 0.15 * sin(uTime * 2.0 + 4.2))
                    ) * uRimColor * 1.25;

                    float band = 0.78 + 0.22 * sin(vWorldPos.x * 18.0 + vWorldPos.y * 18.0 - uTime * 3.2);
                    vec3 diff = uBaseColor * band * (0.14 + 0.52 * d1 + 0.34 * d2 + 0.26 * d3 + 0.18 * d4);
                    vec3 spec = vec3(0.0, 0.95, 1.0) * (s1 * 0.72)
                        + vec3(1.0, 0.24, 0.62) * (s2 * 0.62)
                        + vec3(1.0, 1.0, 1.0) * (s3 * 0.50 + s4 * 0.35);
                    gl_FragColor = vec4(diff + spec + chromRim, 1.0);
                }
            """.trimIndent()
            knotProgram = linkProgram(knotVs, knotFs)

            // Glowing additive particle shader
            val partVs = """
                uniform mat4 uMVP;
                attribute vec4 aPos;
                attribute vec4 aColor;
                varying vec4 vColor;
                void main() {
                    gl_Position = uMVP * aPos;
                    gl_PointSize = 3.8;
                    vColor = aColor;
                }
            """.trimIndent()
            val partFs = """
                precision mediump float;
                varying vec4 vColor;
                void main() {
                    vec2 d = gl_PointCoord - vec2(0.5);
                    float r2 = dot(d, d);
                    if (r2 > 0.25) discard;
                    float glow = (0.25 - r2) * 4.0;
                    gl_FragColor = vec4(vColor.rgb, vColor.a * glow);
                }
            """.trimIndent()
            particleProgram = linkProgram(partVs, partFs)

            Matrix.setLookAtM(viewMatrix, 0, 0f, 0.35f, 5.4f, 0f, 0f, 0f, 0f, 1f, 0f)
            lastFrameNs = System.nanoTime()
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            val h = height.coerceAtLeast(1)
            GLES20.glViewport(0, 0, width, h)
            aspect = width.toFloat() / h.toFloat()
            Matrix.perspectiveM(projMatrix, 0, 50f, aspect, 0.8f, 45f)
        }

        override fun onDrawFrame(gl: GL10?) {
            val now = System.nanoTime()
            val dtMs = (now - lastFrameNs) / 1_000_000.0
            lastFrameNs = now
            if (dtMs in 1.0..3000.0) onFrameMs(dtMs)

            angle = (angle + 1.05f) % 360f
            timeSec += 0.016f

            // Pass 1: Multi-Pass Volumetric Gyroid + Fractal FBM Plasma background
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glUseProgram(plasmaProgram)
            val plPos = GLES20.glGetAttribLocation(plasmaProgram, "aPos")
            val plTime = GLES20.glGetUniformLocation(plasmaProgram, "uTime")
            val plAspect = GLES20.glGetUniformLocation(plasmaProgram, "uAspect")
            val plOffset = GLES20.glGetUniformLocation(plasmaProgram, "uLayerOffset")
            val plWeight = GLES20.glGetUniformLocation(plasmaProgram, "uWeight")
            GLES20.glUniform1f(plTime, timeSec)
            GLES20.glUniform1f(plAspect, aspect)
            val passWeight = 1.0f / spec.raymarchPasses.coerceAtLeast(1)
            GLES20.glUniform1f(plWeight, passWeight)
            GLES20.glEnableVertexAttribArray(plPos)
            GLES20.glVertexAttribPointer(plPos, 2, GLES20.GL_FLOAT, false, 0, quadVertices)
            for (pass in 0 until spec.raymarchPasses) {
                if (pass == 0) {
                    GLES20.glDisable(GLES20.GL_BLEND)
                } else {
                    GLES20.glEnable(GLES20.GL_BLEND)
                    GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE)
                }
                GLES20.glUniform1f(plOffset, pass * 0.37f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDisableVertexAttribArray(plPos)

            // Pass 2: Dynamic 3..24 Nested High-Poly Torus Knots (33.6k -> 268.8k tris)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glUseProgram(knotProgram)
            val kMvp = GLES20.glGetUniformLocation(knotProgram, "uMVP")
            val kMod = GLES20.glGetUniformLocation(knotProgram, "uModel")
            val kBase = GLES20.glGetUniformLocation(knotProgram, "uBaseColor")
            val kRim = GLES20.glGetUniformLocation(knotProgram, "uRimColor")
            val kTime = GLES20.glGetUniformLocation(knotProgram, "uTime")
            val kPos = GLES20.glGetAttribLocation(knotProgram, "aPos")
            val kNor = GLES20.glGetAttribLocation(knotProgram, "aNormal")

            GLES20.glUniform1f(kTime, timeSec)
            GLES20.glEnableVertexAttribArray(kPos)
            GLES20.glVertexAttribPointer(kPos, 3, GLES20.GL_FLOAT, false, 0, knotVertices)
            GLES20.glEnableVertexAttribArray(kNor)
            GLES20.glVertexAttribPointer(kNor, 3, GLES20.GL_FLOAT, false, 0, knotNormals)

            val palette = arrayOf(
                floatArrayOf(0.06f, 0.62f, 0.88f) to floatArrayOf(0.0f, 0.95f, 1.0f),
                floatArrayOf(0.86f, 0.14f, 0.45f) to floatArrayOf(1.0f, 0.42f, 0.74f),
                floatArrayOf(0.42f, 0.20f, 0.82f) to floatArrayOf(0.76f, 0.52f, 1.0f),
                floatArrayOf(0.10f, 0.82f, 0.56f) to floatArrayOf(0.25f, 1.0f, 0.72f),
                floatArrayOf(0.96f, 0.56f, 0.08f) to floatArrayOf(1.0f, 0.82f, 0.25f),
                floatArrayOf(0.92f, 0.16f, 0.28f) to floatArrayOf(1.0f, 0.45f, 0.55f)
            )
            for (idx in 0 until spec.knotCount) {
                val scale = when (idx) {
                    0 -> 0.92f
                    1 -> 0.60f
                    2 -> 1.24f
                    3 -> 0.38f
                    4 -> 1.48f
                    5 -> 0.78f
                    else -> 0.44f + ((idx % 6) * 0.22f)
                }
                val speed = (if (idx % 2 == 0) 1f else -1f) * (0.45f + (idx % 5) * 0.36f)
                val ax = kotlin.math.cos(idx * 1.13).toFloat()
                val ay = kotlin.math.sin(idx * 0.87).toFloat()
                val (base, rim) = palette[idx % palette.size]
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.rotateM(modelMatrix, 0, angle * speed + idx * 29f, ax, ay, 0.35f)
                Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
                Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
                Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)
                GLES20.glUniformMatrix4fv(kMvp, 1, false, mvpMatrix, 0)
                GLES20.glUniformMatrix4fv(kMod, 1, false, modelMatrix, 0)
                GLES20.glUniform3fv(kBase, 1, base, 0)
                GLES20.glUniform3fv(kRim, 1, rim, 0)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, knotVertexCount)
            }

            GLES20.glDisableVertexAttribArray(kPos)
            GLES20.glDisableVertexAttribArray(kNor)

            // Pass 3: Multi-Shell Additive Glowing Particles (32k -> 256k total particles)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            GLES20.glDepthMask(false)
            GLES20.glUseProgram(particleProgram)
            val pMvp = GLES20.glGetUniformLocation(particleProgram, "uMVP")
            val pPos = GLES20.glGetAttribLocation(particleProgram, "aPos")
            val pCol = GLES20.glGetAttribLocation(particleProgram, "aColor")
            GLES20.glEnableVertexAttribArray(pPos)
            GLES20.glVertexAttribPointer(pPos, 3, GLES20.GL_FLOAT, false, 0, particlePositions)
            GLES20.glEnableVertexAttribArray(pCol)
            GLES20.glVertexAttribPointer(pCol, 4, GLES20.GL_FLOAT, false, 0, particleColors)
            for (pPass in 0 until spec.particlePasses) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.rotateM(modelMatrix, 0, -angle * (0.45f + pPass * 0.22f) + pPass * 47f, 0.15f + pPass * 0.12f, 1f, 0.12f)
                Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
                Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)
                GLES20.glUniformMatrix4fv(pMvp, 1, false, mvpMatrix, 0)
                GLES20.glDrawArrays(GLES20.GL_POINTS, 0, particleCount)
            }
            GLES20.glDisableVertexAttribArray(pPos)
            GLES20.glDisableVertexAttribArray(pCol)
            GLES20.glDepthMask(true)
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
