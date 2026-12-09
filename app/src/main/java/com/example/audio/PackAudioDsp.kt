package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * PolyBLEP oscillator and biquad/FDN DSP helpers for the UI/game sound packs.
 */
internal object PackAudioDsp {
    const val SAMPLE_RATE = 44100

    enum class VoiceType {
        CELESTA_WARM,   // Warm felt-mallet celesta / marimba-bell
        MARIMBA_WOOD,   // Rosewood marimba / kalimba partials
        CHIP_PULSE_25,  // Band-limited PolyBLEP 25% pulse wave
        CHIP_SQUARE_50, // Band-limited PolyBLEP 50% square + triangle sub
        CHIP_TRIANGLE,  // Retro triangle bass/blip
        CYBER_ANALOG,   // Dual-detuned band-limited saw/tri blend
        RHODES_VELVET,  // Electric piano with soft 2nd harmonic
        PURE_SINE       // Clean sub-bass / pure sine chime
    }

    data class ToneEvent(
        val freqHz: Double,
        val startMs: Int,
        val durationMs: Int,
        val voice: VoiceType,
        val gain: Double = 0.70,
        val slideToHz: Double = freqHz,
        val slideCurve: Double = 1.0,
        val attackMs: Double = 4.0,
        val decayRate: Double = -1.0, // < 0 uses voice default
        val malletBody: Double = 0.0  // Warm low-mid felt/wood thump (no harsh high spike)
    )

    fun render(
        contentMs: Int,
        lowPassHz: Double,
        reverbWet: Double = 0.0,
        reverbTailMs: Int = if (reverbWet > 0.01) 140 else 12,
        targetPeak: Double = 0.75,
        builder: (buf: DoubleArray) -> Unit
    ): ShortArray {
        val totalMs = (contentMs + reverbTailMs).coerceAtLeast(24)
        val totalSamples = ((SAMPLE_RATE.toLong() * totalMs) / 1000L).toInt().coerceAtLeast(64)
        val buf = DoubleArray(totalSamples)
        builder(buf)
        if (reverbWet > 0.005) {
            applyDampedRoomReverb(buf, wet = reverbWet.coerceIn(0.0, 0.45))
        }
        if (lowPassHz in 400.0..18000.0) {
            applyLowPassBiquad(buf, cutoffHz = lowPassHz, q = 0.707)
        }
        applyDcBlocker(buf)
        applyEndFadeOut(buf, fadeMs = 14)
        return masterToPcm(buf, targetPeak = targetPeak.coerceIn(0.15, 0.90))
    }

    fun renderEvents(
        contentMs: Int,
        events: List<ToneEvent>,
        lowPassHz: Double,
        reverbWet: Double = 0.0,
        targetPeak: Double = 0.75
    ): ShortArray = render(
        contentMs = contentMs,
        lowPassHz = lowPassHz,
        reverbWet = reverbWet,
        targetPeak = targetPeak
    ) { buf ->
        mixEvents(buf, events)
    }

    fun mixEvents(buf: DoubleArray, events: List<ToneEvent>) {
        // Gentle polyphony normalization so chords never overload
        for (ev in events) {
            val startIdx = ((SAMPLE_RATE.toLong() * ev.startMs) / 1000L).toInt().coerceAtLeast(0)
            val durSamples = ((SAMPLE_RATE.toLong() * ev.durationMs) / 1000L).toInt().coerceAtLeast(16)
            if (startIdx >= buf.size) continue
            val endIdx = (startIdx + durSamples).coerceAtMost(buf.size)
            val attackSamples = ((ev.attackMs / 1000.0) * SAMPLE_RATE).coerceAtLeast(10.0)
            val releaseSamples = (SAMPLE_RATE * 0.014).coerceAtLeast(24.0)

            var phase01 = 0.0
            var detuneA01 = 0.0
            var detuneB01 = 0.0

            val defaultDecay = when (ev.voice) {
                VoiceType.CELESTA_WARM -> 4.6
                VoiceType.MARIMBA_WOOD -> 5.8
                VoiceType.CHIP_PULSE_25, VoiceType.CHIP_SQUARE_50 -> 2.4
                VoiceType.CHIP_TRIANGLE -> 3.0
                VoiceType.CYBER_ANALOG -> 3.2
                VoiceType.RHODES_VELVET -> 3.0
                VoiceType.PURE_SINE -> 3.8
            }
            val decay = if (ev.decayRate >= 0.0) ev.decayRate else defaultDecay

            for (i in startIdx until endIdx) {
                val localIdx = i - startIdx
                val progress = localIdx.toDouble() / durSamples.toDouble()
                val tSec = localIdx.toDouble() / SAMPLE_RATE.toDouble()

                val shapedSlide = if (ev.slideCurve == 1.0) progress else progress.pow(ev.slideCurve)
                val curHz = (ev.freqHz + (ev.slideToHz - ev.freqHz) * shapedSlide).coerceIn(28.0, 14000.0)
                val dt = curHz / SAMPLE_RATE.toDouble()
                phase01 = (phase01 + dt) % 1.0
                val phaseRad = phase01 * 2.0 * PI

                // Smooth cosine attack + exponential body decay + 14ms release tail
                val attFrac = (localIdx / attackSamples).coerceIn(0.0, 1.0)
                val attackEnv = 0.5 - 0.5 * cos(PI * attFrac)
                val relFrac = ((endIdx - i) / releaseSamples).coerceIn(0.0, 1.0)
                val releaseEnv = 0.5 - 0.5 * cos(PI * relFrac)
                val env = attackEnv * releaseEnv * exp(-decay * progress)

                val wave = when (ev.voice) {
                    VoiceType.CELESTA_WARM -> {
                        // Warm felt-mallet celesta: pure fundamental + soft octave + tiny woody 3rd
                        val h2 = exp(-8.5 * progress) * 0.20 * sin(phaseRad * 2.0)
                        val h3 = exp(-16.0 * progress) * 0.06 * sin(phaseRad * 3.0)
                        sin(phaseRad) * 0.82 + h2 + h3
                    }

                    VoiceType.MARIMBA_WOOD -> {
                        // Authentic rosewood marimba/kalimba: resonant fundamental + brief harmonic overtone
                        val h2 = exp(-12.0 * progress) * 0.16 * sin(phaseRad * 2.0)
                        val h4 = exp(-26.0 * progress) * 0.05 * sin(phaseRad * 4.0)
                        sin(phaseRad) * 0.86 + h2 + h4
                    }

                    VoiceType.CHIP_PULSE_25 -> {
                        oscPulse(phase01, dt, duty = 0.25) * 0.72
                    }

                    VoiceType.CHIP_SQUARE_50 -> {
                        val sq = oscPulse(phase01, dt, duty = 0.50) * 0.56
                        val subPhase = (phase01 * 0.5)
                        val tri = oscTri(subPhase) * 0.28
                        sq + tri
                    }

                    VoiceType.CHIP_TRIANGLE -> {
                        val raw = oscTri(phase01)
                        // 4-bit stepped quantization without harsh aliasing
                        (round(raw * 12.0) / 12.0) * 0.88
                    }

                    VoiceType.CYBER_ANALOG -> {
                        // Detuned analog poly-synth (±4.5 cents) with triangle core
                        detuneA01 = (detuneA01 + dt * 1.0026) % 1.0
                        detuneB01 = (detuneB01 + dt * 0.9974) % 1.0
                        val core = sin(phaseRad) * 0.45
                        val sawA = oscSaw(detuneA01, dt * 1.0026) * 0.24
                        val sawB = oscSaw(detuneB01, dt * 0.9974) * 0.24
                        val brightness = exp(-4.5 * progress) * 0.75 + 0.25
                        core + (sawA + sawB) * brightness
                    }

                    VoiceType.RHODES_VELVET -> {
                        val h2 = exp(-6.5 * progress) * 0.18 * sin(phaseRad * 2.0)
                        val tine = exp(-22.0 * progress) * 0.08 * sin(phaseRad * 3.0)
                        sin(phaseRad) * 0.84 + h2 + tine
                    }

                    VoiceType.PURE_SINE -> {
                        sin(phaseRad) * 0.92
                    }
                }

                // Optional soft warm felt/wood mallet knock (centered around 1.2x-1.6x, never 5 kHz screech)
                var mallet = 0.0
                if (ev.malletBody > 0.01 && tSec < 0.0065) {
                    val mEnv = exp(-tSec * 650.0)
                    val knockHz = (curHz * 1.45).coerceIn(220.0, 1450.0)
                    mallet = sin(2.0 * PI * knockHz * tSec) * mEnv * ev.malletBody * 0.28
                }

                buf[i] += (wave * env + mallet) * ev.gain
            }
        }
    }

    /**
     * Subtle, clean water-drop plip (upward or gentle downward sine with smooth cosine envelope).
     */
    fun mixSoftDrop(
        buf: DoubleArray,
        startMs: Int,
        durationMs: Int,
        startHz: Double,
        endHz: Double,
        gain: Double
    ) {
        val startIdx = ((SAMPLE_RATE.toLong() * startMs) / 1000L).toInt().coerceAtLeast(0)
        val durSamples = ((SAMPLE_RATE.toLong() * durationMs) / 1000L).toInt().coerceAtLeast(20)
        if (startIdx >= buf.size) return
        val endIdx = (startIdx + durSamples).coerceAtMost(buf.size)

        var phaseRad = 0.0
        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val p = local.toDouble() / durSamples.toDouble()
            val curve = if (endHz > startHz) p.pow(1.45) else 1.0 - (1.0 - p).pow(1.6)
            val hz = startHz + (endHz - startHz) * curve
            phaseRad += (2.0 * PI * hz) / SAMPLE_RATE.toDouble()

            val window = sin(PI * p).pow(1.1)
            val decay = exp(-1.8 * p)
            buf[i] += sin(phaseRad) * window * decay * gain
        }
    }

    /** Tactile keycap switch thock (18ms housing resonance + subtle stem snap). */
    fun mixMechanicalKeyThock(
        buf: DoubleArray,
        startMs: Int,
        pitchScale: Double = 1.0,
        gain: Double = 0.65
    ) {
        val startIdx = ((SAMPLE_RATE.toLong() * startMs) / 1000L).toInt().coerceAtLeast(0)
        val durSamples = ((SAMPLE_RATE.toLong() * 24) / 1000L).toInt()
        if (startIdx >= buf.size) return
        val endIdx = (startIdx + durSamples).coerceAtMost(buf.size)

        var phaseBody = 0.0
        var phaseStem = 0.0
        var rng = 0x29A4B7C1
        var bpPrev1 = 0.0
        var bpPrev2 = 0.0

        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val p = local.toDouble() / durSamples.toDouble()
            val tSec = local.toDouble() / SAMPLE_RATE.toDouble()

            // Damped PBT housing resonance (210 Hz -> 95 Hz) + crisp stem transient (780 Hz -> 320 Hz)
            val fBody = (215.0 - 120.0 * p.pow(0.55)) * pitchScale
            val fStem = (780.0 - 460.0 * p.pow(0.4)) * pitchScale
            phaseBody += (2.0 * PI * fBody) / SAMPLE_RATE.toDouble()
            phaseStem += (2.0 * PI * fStem) / SAMPLE_RATE.toDouble()

            // Subtle tactile leaf micro-click (band-limited noise)
            rng = rng xor (rng shl 13)
            rng = rng xor (rng ushr 17)
            rng = rng xor (rng shl 5)
            val white = (rng and 0x7FFF).toDouble() / 16384.0 - 1.0
            val band = white - bpPrev1 * 0.65
            bpPrev1 = white
            bpPrev2 = bpPrev2 * 0.55 + band * 0.45

            val envBody = sin(PI * p).pow(0.6) * exp(-tSec * 165.0)
            val envStem = exp(-tSec * 420.0)
            val envClick = exp(-tSec * 980.0)

            val sample = (sin(phaseBody) * 0.68 * envBody) +
                (sin(phaseStem) * 0.24 * envStem) +
                (bpPrev2 * 0.20 * envClick)
            buf[i] += sample * gain
        }
    }

    /** Filtered percussive woodblock / glass micro-tap. */
    fun mixWoodTick(
        buf: DoubleArray,
        startMs: Int,
        freqHz: Double,
        durationMs: Int = 22,
        gain: Double = 0.55
    ) {
        val startIdx = ((SAMPLE_RATE.toLong() * startMs) / 1000L).toInt().coerceAtLeast(0)
        val durSamples = ((SAMPLE_RATE.toLong() * durationMs) / 1000L).toInt().coerceAtLeast(16)
        if (startIdx >= buf.size) return
        val endIdx = (startIdx + durSamples).coerceAtMost(buf.size)

        var phase = 0.0
        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val p = local.toDouble() / durSamples.toDouble()
            val tSec = local.toDouble() / SAMPLE_RATE.toDouble()
            val curHz = freqHz * (1.0 - 0.14 * p)
            phase += (2.0 * PI * curHz) / SAMPLE_RATE.toDouble()

            val env = sin(PI * p).pow(0.55) * exp(-tSec * 190.0)
            val sample = sin(phase) * 0.85 + sin(phase * 2.0) * 0.15 * exp(-tSec * 380.0)
            buf[i] += sample * env * gain
        }
    }

    /**
     * Soft low-passed retro noise burst (for 8-bit block shatter / heart lost).
     */
    fun mixFilteredNoise(
        buf: DoubleArray,
        startMs: Int,
        durationMs: Int,
        holdSamples: Int = 4,
        gain: Double = 0.35
    ) {
        val startIdx = ((SAMPLE_RATE.toLong() * startMs) / 1000L).toInt().coerceAtLeast(0)
        val durSamples = ((SAMPLE_RATE.toLong() * durationMs) / 1000L).toInt().coerceAtLeast(16)
        if (startIdx >= buf.size) return
        val endIdx = (startIdx + durSamples).coerceAtMost(buf.size)

        var lfsr = 0x5A31
        var held = 0.0
        var lp = 0.0
        val step = holdSamples.coerceAtLeast(1)

        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val p = local.toDouble() / durSamples.toDouble()
            if (local % step == 0) {
                val bit = (lfsr xor (lfsr shr 1)) and 1
                lfsr = (lfsr shr 1) or (bit shl 14)
                held = if ((lfsr and 1) == 1) 0.7 else -0.7
            }
            lp = lp * 0.72 + held * 0.28
            val env = sin(PI * p).pow(0.5) * (1.0 - p).pow(1.6)
            buf[i] += lp * env * gain
        }
    }

    // Band-limited oscillators

    private fun polyBlep(t: Double, dt: Double): Double {
        return when {
            t < dt -> {
                val x = t / dt
                x + x - x * x - 1.0
            }
            t > 1.0 - dt -> {
                val x = (t - 1.0) / dt
                x * x + x + x + 1.0
            }
            else -> 0.0
        }
    }

    private fun oscPulse(phase01: Double, dt: Double, duty: Double): Double {
        val bipolar = if (phase01 < duty) 1.0 else -1.0
        val shifted = (phase01 + 1.0 - duty) % 1.0
        val bandLimited = bipolar + polyBlep(phase01, dt) - polyBlep(shifted, dt)
        val dcOffset = 2.0 * duty - 1.0
        return (bandLimited - dcOffset) * 0.65
    }

    private fun oscSaw(phase01: Double, dt: Double): Double {
        return (2.0 * phase01 - 1.0) - polyBlep(phase01, dt)
    }

    private fun oscTri(phase01: Double): Double {
        return 1.0 - 4.0 * abs(round(phase01 - 0.25) - (phase01 - 0.25))
    }

    // 4-channel Householder FDN reverb & mastering filters

    private fun applyDampedRoomReverb(buf: DoubleArray, wet: Double) {
        // Prime-length short room delays (~13ms, 19ms, 27ms, 35ms)
        val lengths = intArrayOf(607, 853, 1193, 1543)
        val d0 = DoubleArray(lengths[0])
        val d1 = DoubleArray(lengths[1])
        val d2 = DoubleArray(lengths[2])
        val d3 = DoubleArray(lengths[3])
        val delays = arrayOf(d0, d1, d2, d3)
        val idx = IntArray(4)
        val lpState = DoubleArray(4)

        val feedback = 0.42
        val damp = 0.45 // Low-pass damping inside loop kills metallic high-freq ringing
        val dryGain = 1.0 - wet * 0.22

        for (i in buf.indices) {
            val x = buf[i]
            val r0 = d0[idx[0]]
            val r1 = d1[idx[1]]
            val r2 = d2[idx[2]]
            val r3 = d3[idx[3]]

            // Householder orthogonal mixing matrix: H*r = r - 0.5 * sum(r)
            val halfSum = 0.5 * (r0 + r1 + r2 + r3)
            val m0 = r0 - halfSum
            val m1 = r1 - halfSum
            val m2 = r2 - halfSum
            val m3 = r3 - halfSum
            val mixed = doubleArrayOf(m0, m1, m2, m3)

            for (ch in 0 until 4) {
                val nextIn = x * 0.35 + mixed[ch] * feedback
                lpState[ch] = lpState[ch] + damp * (nextIn - lpState[ch])
                delays[ch][idx[ch]] = lpState[ch]
                idx[ch] = (idx[ch] + 1) % lengths[ch]
            }

            val wetSample = (r0 + r1 + r2 + r3) * 0.32
            buf[i] = x * dryGain + wetSample * wet
        }
    }

    private fun applyLowPassBiquad(buf: DoubleArray, cutoffHz: Double, q: Double) {
        val w0 = 2.0 * PI * cutoffHz / SAMPLE_RATE.toDouble()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        val b0 = ((1.0 - cosW0) * 0.5) / a0
        val b1 = (1.0 - cosW0) / a0
        val b2 = b0
        val a1 = (-2.0 * cosW0) / a0
        val a2 = (1.0 - alpha) / a0

        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0

        for (i in buf.indices) {
            val x0 = buf[i]
            val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
            buf[i] = y0
        }
    }

    private fun applyDcBlocker(buf: DoubleArray) {
        var xPrev = 0.0
        var yPrev = 0.0
        val r = 0.996
        for (i in buf.indices) {
            val x = buf[i]
            val y = x - xPrev + r * yPrev
            xPrev = x
            yPrev = y
            buf[i] = y
        }
    }

    private fun applyEndFadeOut(buf: DoubleArray, fadeMs: Int) {
        val fadeSamples = ((SAMPLE_RATE.toLong() * fadeMs) / 1000L).toInt().coerceAtMost(buf.size / 2)
        if (fadeSamples <= 1) return
        val start = buf.size - fadeSamples
        for (k in 0 until fadeSamples) {
            val frac = k.toDouble() / (fadeSamples - 1).toDouble()
            val gain = 0.5 * (1.0 + cos(PI * frac))
            buf[start + k] *= gain
        }
    }

    private fun masterToPcm(buf: DoubleArray, targetPeak: Double): ShortArray {
        var peak = 0.0
        for (v in buf) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val scale = if (peak > 1e-6) {
            // Bring quiet single notes gently toward targetPeak without clipping chords
            (targetPeak / peak).coerceAtMost(1.85)
        } else {
            1.0
        }

        val out = ShortArray(buf.size)
        for (i in buf.indices) {
            val s = buf[i] * scale
            val ax = abs(s)
            // Soft-knee limiter above 0.84
            val limited = if (ax <= 0.84) {
                s
            } else {
                val sign = if (s >= 0.0) 1.0 else -1.0
                sign * (0.84 + 0.14 * tanh((ax - 0.84) / 0.14))
            }
            out[i] = (limited * 32000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}
