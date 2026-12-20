package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Studio-grade Radix-2 Cooley-Tukey FFT analyzer (default 2048-point with 4-term Blackman-Harris
 * window, -92 dB sidelobe rejection) featuring:
 * - True single-pass complex-packed stereo power spectrum (x = L + j·R -> exact (|L|^2 + |R|^2)/2)
 *   so out-of-phase stereo mixes and hard-panned instruments never cancel out
 * - Exact coherent-gain amplitude calibration (0 dBFS full-scale sine wave reads 0 dBFS)
 * - Logarithmic ISO-aligned frequency bands (24 Hz – 18 kHz) with parabolic peak interpolation
 *   for razor-sharp sub-bass / kick separation and accurate high-frequency energy
 * - Calibrated dBFS dynamic window (-66 dB .. -2 dB) with gentle slow loudness makeup
 * - Zero per-frame heap allocations on the audio thread
 */
class RealTimeFft(
    private val fftSize: Int = 2048,
    val bandCount: Int = 32
) {
    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val magBuf = FloatArray(fftSize / 2)

    // 4-term Blackman-Harris window (-92 dB sidelobes, virtually zero bass->mid spectral leakage)
    private val window = FloatArray(fftSize) { i ->
        val phase = 2.0 * PI * i / (fftSize - 1)
        (0.35875 -
            0.48829 * cos(phase) +
            0.14128 * cos(2.0 * phase) -
            0.01168 * cos(3.0 * phase)).toFloat()
    }
    private val bitReverse = IntArray(fftSize)
    private val smoothedBands = FloatArray(bandCount)
    private val peakHoldBands = FloatArray(bandCount)

    // Precomputed stage twiddle step factors (zero trig calls per frame)
    private val stageCount: Int
    private val stageCos: FloatArray
    private val stageSin: FloatArray

    // Precomputed logarithmic band bin bounds, exact center bins, & gentle pink-noise tilt
    private var cachedSampleRate: Int = -1
    private val bandBinStart = IntArray(bandCount)
    private val bandBinEnd = IntArray(bandCount)
    private val bandCenterBin = FloatArray(bandCount)
    private val bandFreqStart = FloatArray(bandCount)
    private val bandFreqEnd = FloatArray(bandCount)
    private val bandTilt = FloatArray(bandCount) { band ->
        val t = band.toFloat() / (bandCount - 1).coerceAtLeast(1)
        // Subtle natural pink-noise balance (+0 dB sub -> +4.8 dB air) without exaggerating highs
        1.0f + t * 0.56f + t * t * 0.18f
    }
    private val invLn10 = (1.0 / ln(10.0)).toFloat()
    // Exact coherent gain compensation for 4-term Blackman-Harris (a0 = 0.35875)
    private val invNorm = (2.0 / (fftSize * 0.35875)).toFloat()

    // Gentle slow auto-makeup so quiet acoustic masters remain expressive without warping tones
    private var agcPeakDb = -14f

    init {
        require(fftSize >= 64 && (fftSize and (fftSize - 1)) == 0) {
            "fftSize must be a power of 2 >= 64, got $fftSize"
        }
        var bits = 0
        var n = fftSize
        while (n > 1) {
            bits++
            n = n shr 1
        }
        stageCount = bits
        stageCos = FloatArray(bits)
        stageSin = FloatArray(bits)

        for (s in 0 until bits) {
            val len = 1 shl (s + 1)
            val angleStep = -2.0 * PI / len
            stageCos[s] = cos(angleStep).toFloat()
            stageSin[s] = sin(angleStep).toFloat()
        }

        for (i in 0 until fftSize) {
            var rev = 0
            var x = i
            for (b in 0 until bits) {
                rev = (rev shl 1) or (x and 1)
                x = x shr 1
            }
            bitReverse[i] = rev
        }
    }

    private fun ensureBinTable(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceAtLeast(8000)
        if (sr == cachedSampleRate) return
        cachedSampleRate = sr

        val nyquist = sr / 2.0
        val minFreq = 24.0
        val maxFreq = min(18000.0, nyquist * 0.94)
        val ratio = maxFreq / minFreq
        val halfFft = fftSize / 2

        for (band in 0 until bandCount) {
            val f0 = minFreq * ratio.pow(band.toDouble() / bandCount)
            val f1 = minFreq * ratio.pow((band + 1).toDouble() / bandCount)
            val fCenter = sqrt(f0 * f1)
            bandFreqStart[band] = f0.toFloat()
            bandFreqEnd[band] = f1.toFloat()
            val exactCenter = ((fCenter / nyquist) * halfFft).toFloat().coerceIn(0.75f, (halfFft - 2).toFloat())
            val start = ((f0 / nyquist) * halfFft).toInt().coerceIn(1, halfFft - 1)
            val end = ((f1 / nyquist) * halfFft).toInt().coerceIn(start, halfFft - 1)
            bandBinStart[band] = start
            bandBinEnd[band] = end
            bandCenterBin[band] = exactCenter
        }
    }

    /** Returns the [lowHz, highHz] range mapped to [band] for a given [sampleRateHz]. */
    fun bandFrequencyRange(band: Int, sampleRateHz: Int): Pair<Float, Float> {
        ensureBinTable(sampleRateHz)
        val safe = band.coerceIn(0, bandCount - 1)
        return bandFreqStart[safe] to bandFreqEnd[safe]
    }

    /**
     * Zero-allocation stereo power-spectrum FFT analysis using Hermitian real-pair packing
     * (z = L + j·R). Captures both in-phase mono energy and out-of-phase wide stereo content
     * in a single Radix-2 FFT pass.
     */
    fun analyzeFastStereo(
        leftSamples: FloatArray,
        rightSamples: FloatArray,
        sampleRateHz: Int,
        sensitivity: Float = 1.0f,
        outBands: FloatArray,
        outPeaks: FloatArray,
        applyPerceptualTilt: Boolean = true
    ): Float {
        ensureBinTable(sampleRateHz)

        val count = min(fftSize, min(leftSamples.size, rightSamples.size))
        for (i in 0 until fftSize) {
            val w = window[i]
            val l = if (i < count) leftSamples[i] * w else 0f
            val r = if (i < count) rightSamples[i] * w else 0f
            val rev = bitReverse[i]
            real[rev] = l
            imag[rev] = r
        }

        runRadix2Fft()

        // Exact Hermitian separation: 0.25 * (|Z[k]|^2 + |Z[N-k]|^2) == 0.5 * (|L[k]|^2 + |R[k]|^2)
        val halfFft = fftSize / 2
        magBuf[0] = 0f // Exclude DC bin
        for (bin in 1 until halfFft) {
            val mir = fftSize - bin
            val re1 = real[bin]
            val im1 = imag[bin]
            val re2 = real[mir]
            val im2 = imag[mir]
            val pwr = 0.25f * (re1 * re1 + im1 * im1 + re2 * re2 + im2 * im2)
            magBuf[bin] = sqrt(pwr) * invNorm
        }

        return extractBands(
            sensitivity = sensitivity,
            outBands = outBands,
            outPeaks = outPeaks,
            applyPerceptualTilt = applyPerceptualTilt
        )
    }

    /**
     * Zero-allocation mono fast FFT analysis writing directly into [outBands] and [outPeaks].
     */
    fun analyzeFast(
        monoSamples: FloatArray,
        sampleRateHz: Int,
        sensitivity: Float = 1.0f,
        outBands: FloatArray,
        outPeaks: FloatArray,
        applyPerceptualTilt: Boolean = true
    ): Float {
        ensureBinTable(sampleRateHz)

        val count = min(fftSize, monoSamples.size)
        for (i in 0 until fftSize) {
            val s = if (i < count) monoSamples[i] * window[i] else 0f
            val rev = bitReverse[i]
            real[rev] = s
            imag[rev] = 0f
        }

        runRadix2Fft()

        val halfFft = fftSize / 2
        magBuf[0] = 0f // Exclude DC bin
        for (bin in 1 until halfFft) {
            val re = real[bin]
            val im = imag[bin]
            magBuf[bin] = sqrt(re * re + im * im) * invNorm
        }

        return extractBands(
            sensitivity = sensitivity,
            outBands = outBands,
            outPeaks = outPeaks,
            applyPerceptualTilt = applyPerceptualTilt
        )
    }

    private fun runRadix2Fft() {
        for (stage in 0 until stageCount) {
            val len = 1 shl (stage + 1)
            val halfLen = len shr 1
            val wStepRe = stageCos[stage]
            val wStepIm = stageSin[stage]

            var start = 0
            while (start < fftSize) {
                var wRe = 1f
                var wIm = 0f
                for (j in 0 until halfLen) {
                    val idx1 = start + j
                    val idx2 = idx1 + halfLen
                    val r2 = real[idx2]
                    val i2 = imag[idx2]
                    val tRe = wRe * r2 - wIm * i2
                    val tIm = wRe * i2 + wIm * r2

                    real[idx2] = real[idx1] - tRe
                    imag[idx2] = imag[idx1] - tIm
                    real[idx1] += tRe
                    imag[idx1] += tIm

                    val nextWRe = wRe * wStepRe - wIm * wStepIm
                    wIm = wRe * wStepIm + wIm * wStepRe
                    wRe = nextWRe
                }
                start += len
            }
        }
    }

    private fun extractBands(
        sensitivity: Float,
        outBands: FloatArray,
        outPeaks: FloatArray,
        applyPerceptualTilt: Boolean
    ): Float {
        val halfFft = fftSize / 2
        var framePeakDb = -72f
        val sens = sensitivity.coerceIn(0.6f, 1.5f)
        val outLen = min(bandCount, min(outBands.size, outPeaks.size))
        var bassAccum = 0f

        // Gentle adaptive makeup (0..+6 dB) only for quiet masters; preserves true tonal balance
        val agcBoostDb = if (applyPerceptualTilt) (-10f - agcPeakDb).coerceIn(0f, 6f) else 0f

        for (band in 0 until bandCount) {
            val binStart = bandBinStart[band]
            val binEnd = bandBinEnd[band]

            val bandMag = if (binEnd <= binStart) {
                // Sub-bass / bass narrow band: triangular interpolation between adjacent real bins
                val exact = bandCenterBin[band]
                val lo = exact.toInt().coerceIn(1, halfFft - 2)
                val frac = (exact - lo).coerceIn(0f, 1f)
                val mLo = magBuf[lo]
                val mHi = magBuf[lo + 1]
                // Quadratic bias slightly favors genuine bin peaks over flat slopes
                val linear = mLo + (mHi - mLo) * frac
                val peakNear = if (exact < 1.25f) {
                    mLo
                } else {
                    max(mLo, mHi) * (1f - 0.5f * kotlin.math.abs(frac - 0.5f))
                }
                // Guard against off-center leakage into very low sub-bands
                val distFromLo = kotlin.math.abs(exact - lo)
                val distFromHi = kotlin.math.abs(exact - (lo + 1))
                val minDist = min(distFromLo, distFromHi)
                if (minDist > 0.35f) linear else max(linear, peakNear * 0.86f)
            } else {
                // Multi-bin mid/high band: blend peak magnitude + RMS energy for crisp transients
                var maxMag = 0f
                var maxBin = binStart
                var sumSq = 0f
                for (bin in binStart..binEnd) {
                    val m = magBuf[bin]
                    if (m > maxMag) {
                        maxMag = m
                        maxBin = bin
                    }
                    sumSq += m * m
                }
                // Parabolic interpolation around peak bin reduces scalloping loss between FFT bins
                val interpPeak = if (maxBin in (binStart + 1) until (halfFft - 1) && maxMag > 1e-5f) {
                    val a = magBuf[maxBin - 1]
                    val b = maxMag
                    val c = magBuf[maxBin + 1]
                    val denom = a - 2f * b + c
                    if (denom < -1e-6f) {
                        val delta = (0.5f * (a - c) / denom).coerceIn(-0.5f, 0.5f)
                        max(b, b - 0.25f * (a - c) * delta)
                    } else b
                } else maxMag
                val rmsMag = sqrt(sumSq / (binEnd - binStart + 1))
                interpPeak * 0.78f + rmsMag * 0.22f
            }

            val tilt = if (applyPerceptualTilt) bandTilt[band] else 1.0f
            val tilted = bandMag * tilt + 1e-6f
            val db = 20f * ln(tilted) * invLn10
            if (db > framePeakDb) framePeakDb = db

            // Calibrated 64 dB studio RTA window (-66 dBFS floor .. -2 dBFS ceiling)
            val normalized = ((db + agcBoostDb + 66f) * (1f / 64f)).coerceIn(0f, 1f)

            val prev = smoothedBands[band]
            // Ultra-fast attack (96% snap on transients) + musical exponential decay
            val next = if (normalized > prev) {
                prev * 0.04f + normalized * 0.96f
            } else {
                prev * 0.62f + normalized * 0.38f
            }
            smoothedBands[band] = next

            val prevPeak = peakHoldBands[band]
            peakHoldBands[band] = if (next >= prevPeak) {
                next
            } else {
                max(0f, prevPeak - 0.012f)
            }

            if (band < 6) {
                bassAccum += next
            }
            if (band < outLen) {
                outBands[band] = (next * sens).coerceIn(0f, 1f)
                outPeaks[band] = (peakHoldBands[band] * sens).coerceIn(0f, 1f)
            }
        }

        if (applyPerceptualTilt && framePeakDb > -52f) {
            val alpha = if (framePeakDb > agcPeakDb) 0.16f else 0.012f
            agcPeakDb = (agcPeakDb + (framePeakDb - agcPeakDb) * alpha).coerceIn(-28f, -3f)
        }

        return (bassAccum / 6f).coerceIn(0f, 1f)
    }

    fun analyze(
        monoSamples: FloatArray,
        sampleRateHz: Int
    ): Triple<List<Float>, List<Float>, Float> {
        val tempBands = FloatArray(bandCount)
        val tempPeaks = FloatArray(bandCount)
        val bassEnergy = analyzeFast(
            monoSamples = monoSamples,
            sampleRateHz = sampleRateHz,
            sensitivity = 1.0f,
            outBands = tempBands,
            outPeaks = tempPeaks
        )
        val bandsSnapshot = ArrayList<Float>(bandCount)
        val peaksSnapshot = ArrayList<Float>(bandCount)
        for (i in 0 until bandCount) {
            bandsSnapshot.add(tempBands[i])
            peaksSnapshot.add(tempPeaks[i])
        }
        return Triple(bandsSnapshot, peaksSnapshot, bassEnergy)
    }

    fun decayToIdle(): Triple<List<Float>, List<Float>, Float> {
        var maxVal = 0f
        val bandsSnapshot = ArrayList<Float>(bandCount)
        val peaksSnapshot = ArrayList<Float>(bandCount)
        for (i in 0 until bandCount) {
            val b = max(0f, smoothedBands[i] * 0.84f - 0.005f)
            val p = max(0f, peakHoldBands[i] - 0.02f)
            smoothedBands[i] = b
            peakHoldBands[i] = p
            bandsSnapshot.add(b)
            peaksSnapshot.add(p)
            if (b > maxVal) maxVal = b
        }
        return Triple(bandsSnapshot, peaksSnapshot, maxVal * 0.5f)
    }
}
