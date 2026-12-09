package com.example.audio

import com.example.audio.PackAudioDsp.ToneEvent
import com.example.audio.PackAudioDsp.VoiceType
import kotlin.math.pow

/**
 * Presets for the 5 UI/game sound packs:
 * - CRYSTAL: Celesta bells & major-3rd chimes
 * - ARCADE: Band-limited 8-bit pulse/square & triangle bass
 * - WOOD: Rosewood kalimba & water-drop plips
 * - CYBER: Low-passed analog synths & sub-drops
 * - MINIMAL: Mechanical key thocks & electric piano chords
 */
internal object PackSoundPresets {

    private fun lowPassFor(pack: SoundPackPreset): Double = when (pack) {
        SoundPackPreset.CRYSTAL -> 4400.0
        SoundPackPreset.ARCADE -> 6200.0
        SoundPackPreset.WOOD -> 3600.0
        SoundPackPreset.CYBER -> 4600.0
        SoundPackPreset.MINIMAL -> 2900.0
    }

    private fun reverbFor(pack: SoundPackPreset, defaultWet: Double): Double = when (pack) {
        SoundPackPreset.ARCADE -> 0.0 // Dry authentic console chiptune
        else -> defaultWet
    }

    private fun primaryVoice(pack: SoundPackPreset): VoiceType = when (pack) {
        SoundPackPreset.CRYSTAL -> VoiceType.CELESTA_WARM
        SoundPackPreset.ARCADE -> VoiceType.CHIP_PULSE_25
        SoundPackPreset.WOOD -> VoiceType.MARIMBA_WOOD
        SoundPackPreset.CYBER -> VoiceType.CYBER_ANALOG
        SoundPackPreset.MINIMAL -> VoiceType.RHODES_VELVET
    }

    private fun semiRatio(semitones: Int): Double = 2.0.pow(semitones / 12.0)

    // Pack preview

    fun synthPackPreview(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        return when (pack) {
            SoundPackPreset.CRYSTAL -> PackAudioDsp.render(
                contentMs = 460,
                lowPassHz = lp,
                reverbWet = 0.16,
                targetPeak = 0.80
            ) { buf ->
                PackAudioDsp.mixWoodTick(buf, startMs = 0, freqHz = 620.0, durationMs = 18, gain = 0.35)
                PackAudioDsp.mixEvents(
                    buf,
                    listOf(
                        ToneEvent(369.99, 55, 340, VoiceType.RHODES_VELVET, gain = 0.28, attackMs = 8.0),
                        ToneEvent(739.99, 55, 130, VoiceType.CELESTA_WARM, gain = 0.65, malletBody = 0.45),
                        ToneEvent(932.33, 130, 260, VoiceType.CELESTA_WARM, gain = 0.78, malletBody = 0.50),
                        ToneEvent(1108.73, 210, 240, VoiceType.CELESTA_WARM, gain = 0.60, malletBody = 0.35)
                    )
                )
            }

            SoundPackPreset.ARCADE -> PackAudioDsp.renderEvents(
                contentMs = 420,
                lowPassHz = lp,
                reverbWet = 0.0,
                targetPeak = 0.78,
                events = listOf(
                    ToneEvent(523.25, 0, 34, VoiceType.CHIP_TRIANGLE, gain = 0.50, slideToHz = 783.99, attackMs = 2.0),
                    ToneEvent(987.77, 65, 58, VoiceType.CHIP_PULSE_25, gain = 0.72, attackMs = 2.0),
                    ToneEvent(1318.51, 125, 250, VoiceType.CHIP_PULSE_25, gain = 0.78, attackMs = 2.0),
                    ToneEvent(329.63, 125, 210, VoiceType.CHIP_TRIANGLE, gain = 0.42, attackMs = 3.0)
                )
            )

            SoundPackPreset.WOOD -> PackAudioDsp.render(
                contentMs = 460,
                lowPassHz = lp,
                reverbWet = 0.16,
                targetPeak = 0.80
            ) { buf ->
                PackAudioDsp.mixWoodTick(buf, startMs = 0, freqHz = 390.0, durationMs = 20, gain = 0.45)
                PackAudioDsp.mixSoftDrop(buf, startMs = 45, durationMs = 38, startHz = 340.0, endHz = 780.0, gain = 0.32)
                PackAudioDsp.mixEvents(
                    buf,
                    listOf(
                        ToneEvent(523.25, 80, 160, VoiceType.MARIMBA_WOOD, gain = 0.68, malletBody = 0.40),
                        ToneEvent(783.99, 150, 240, VoiceType.MARIMBA_WOOD, gain = 0.76, malletBody = 0.45),
                        ToneEvent(1046.50, 225, 220, VoiceType.MARIMBA_WOOD, gain = 0.62, malletBody = 0.35)
                    )
                )
            }

            SoundPackPreset.CYBER -> PackAudioDsp.renderEvents(
                contentMs = 450,
                lowPassHz = lp,
                reverbWet = 0.16,
                targetPeak = 0.80,
                events = listOf(
                    ToneEvent(880.0, 0, 26, VoiceType.PURE_SINE, gain = 0.42, slideToHz = 1240.0, attackMs = 2.0),
                    ToneEvent(115.0, 50, 140, VoiceType.PURE_SINE, gain = 0.56, slideToHz = 46.0, slideCurve = 0.6, attackMs = 2.5),
                    ToneEvent(440.0, 55, 310, VoiceType.CYBER_ANALOG, gain = 0.52, attackMs = 8.0),
                    ToneEvent(659.25, 95, 290, VoiceType.CYBER_ANALOG, gain = 0.58, attackMs = 8.0),
                    ToneEvent(880.0, 140, 260, VoiceType.CYBER_ANALOG, gain = 0.55, attackMs = 8.0)
                )
            )

            SoundPackPreset.MINIMAL -> PackAudioDsp.render(
                contentMs = 480,
                lowPassHz = lp,
                reverbWet = 0.16,
                targetPeak = 0.78
            ) { buf ->
                PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 0, pitchScale = 1.0, gain = 0.58)
                PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 58, pitchScale = 1.12, gain = 0.62)
                PackAudioDsp.mixEvents(
                    buf,
                    listOf(
                        ToneEvent(349.23, 105, 330, VoiceType.RHODES_VELVET, gain = 0.46, attackMs = 10.0),
                        ToneEvent(440.00, 120, 315, VoiceType.RHODES_VELVET, gain = 0.44, attackMs = 10.0),
                        ToneEvent(523.25, 135, 300, VoiceType.RHODES_VELVET, gain = 0.46, attackMs = 10.0),
                        ToneEvent(659.25, 150, 285, VoiceType.RHODES_VELVET, gain = 0.48, attackMs = 10.0)
                    )
                )
            }
        }
    }

    // Numpad / UI tap

    fun synthTap(pack: SoundPackPreset): ShortArray {
        return when (pack) {
            SoundPackPreset.CRYSTAL -> PackAudioDsp.render(
                contentMs = 26,
                lowPassHz = 3200.0,
                reverbWet = 0.0,
                reverbTailMs = 8,
                targetPeak = 0.30
            ) { buf ->
                // Soft felt-glass marimba tick
                PackAudioDsp.mixWoodTick(buf, startMs = 0, freqHz = 640.0, durationMs = 20, gain = 0.65)
            }

            SoundPackPreset.ARCADE -> PackAudioDsp.renderEvents(
                contentMs = 26,
                lowPassHz = 4800.0,
                reverbWet = 0.0,
                targetPeak = 0.28,
                events = listOf(
                    ToneEvent(587.33, 0, 22, VoiceType.CHIP_TRIANGLE, gain = 0.65, slideToHz = 783.99, attackMs = 1.5, decayRate = 4.5)
                )
            )

            SoundPackPreset.WOOD -> PackAudioDsp.render(
                contentMs = 28,
                lowPassHz = 2800.0,
                reverbWet = 0.0,
                reverbTailMs = 8,
                targetPeak = 0.32
            ) { buf ->
                // Crisp muted rosewood tap (not a wet cartoon pop!)
                PackAudioDsp.mixWoodTick(buf, startMs = 0, freqHz = 410.0, durationMs = 22, gain = 0.70)
            }

            SoundPackPreset.CYBER -> PackAudioDsp.renderEvents(
                contentMs = 24,
                lowPassHz = 3800.0,
                reverbWet = 0.0,
                targetPeak = 0.28,
                events = listOf(
                    ToneEvent(920.0, 0, 18, VoiceType.PURE_SINE, gain = 0.62, slideToHz = 640.0, attackMs = 1.5, decayRate = 4.2)
                )
            )

            SoundPackPreset.MINIMAL -> PackAudioDsp.render(
                contentMs = 28,
                lowPassHz = 2800.0,
                reverbWet = 0.0,
                reverbTailMs = 8,
                targetPeak = 0.34
            ) { buf ->
                // Creamy custom PBT mechanical keycap thock
                PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 0, pitchScale = 1.0, gain = 0.85)
            }
        }
    }

    // Lesson step & equip

    fun synthLessonStep(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.12)
        return when (pack) {
            SoundPackPreset.CRYSTAL -> PackAudioDsp.renderEvents(
                contentMs = 155,
                lowPassHz = lp,
                reverbWet = wet,
                targetPeak = 0.56,
                events = listOf(
                    ToneEvent(587.33, 0, 65, VoiceType.CELESTA_WARM, gain = 0.58, malletBody = 0.35),
                    ToneEvent(880.00, 48, 100, VoiceType.CELESTA_WARM, gain = 0.68, malletBody = 0.40)
                )
            )
            SoundPackPreset.ARCADE -> PackAudioDsp.renderEvents(
                contentMs = 130,
                lowPassHz = lp,
                reverbWet = 0.0,
                targetPeak = 0.54,
                events = listOf(
                    ToneEvent(523.25, 0, 44, VoiceType.CHIP_PULSE_25, gain = 0.58, attackMs = 2.0),
                    ToneEvent(783.99, 46, 74, VoiceType.CHIP_PULSE_25, gain = 0.64, attackMs = 2.0)
                )
            )
            SoundPackPreset.WOOD -> PackAudioDsp.render(
                contentMs = 150,
                lowPassHz = lp,
                reverbWet = wet,
                targetPeak = 0.56
            ) { buf ->
                PackAudioDsp.mixSoftDrop(buf, startMs = 0, durationMs = 30, startHz = 340.0, endHz = 680.0, gain = 0.30)
                PackAudioDsp.mixEvents(
                    buf,
                    listOf(ToneEvent(659.25, 24, 115, VoiceType.MARIMBA_WOOD, gain = 0.68, malletBody = 0.35))
                )
            }
            SoundPackPreset.CYBER -> PackAudioDsp.renderEvents(
                contentMs = 140,
                lowPassHz = lp,
                reverbWet = wet,
                targetPeak = 0.56,
                events = listOf(
                    ToneEvent(980.0, 0, 26, VoiceType.PURE_SINE, gain = 0.45, slideToHz = 1320.0, attackMs = 2.0),
                    ToneEvent(659.25, 22, 105, VoiceType.CYBER_ANALOG, gain = 0.58, attackMs = 6.0)
                )
            )
            SoundPackPreset.MINIMAL -> PackAudioDsp.render(
                contentMs = 160,
                lowPassHz = lp,
                reverbWet = wet,
                targetPeak = 0.54
            ) { buf ->
                PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 0, pitchScale = 1.1, gain = 0.55)
                PackAudioDsp.mixEvents(
                    buf,
                    listOf(
                        ToneEvent(392.00, 14, 130, VoiceType.RHODES_VELVET, gain = 0.48, attackMs = 7.0),
                        ToneEvent(493.88, 28, 120, VoiceType.RHODES_VELVET, gain = 0.44, attackMs = 7.0)
                    )
                )
            }
        }
    }

    fun synthEquip(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.12)
        val v = primaryVoice(pack)
        return PackAudioDsp.render(
            contentMs = 165,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.58
        ) { buf ->
            PackAudioDsp.mixWoodTick(buf, startMs = 0, freqHz = 520.0, durationMs = 16, gain = 0.40)
            PackAudioDsp.mixEvents(
                buf,
                listOf(
                    ToneEvent(523.25, 16, 65, v, gain = 0.56, attackMs = 3.0),
                    ToneEvent(783.99, 68, 92, v, gain = 0.66, attackMs = 3.0)
                )
            )
        }
    }

    // Correct answer + combo ladder (0..7)

    fun synthCorrect(pack: SoundPackPreset, comboIdx: Int): ShortArray {
        val clamped = comboIdx.coerceIn(0, 7)
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.15)
        // True ascending pentatonic scale steps (monotonically rising, warm sweet spot)
        val pentatonicSemis = intArrayOf(0, 2, 4, 5, 7, 9, 10, 12)
        val ratio = semiRatio(pentatonicSemis[clamped])

        return when (pack) {
            SoundPackPreset.CRYSTAL -> {
                // Ascending major-3rd chime from C5 to A5
                val crystalSemis = intArrayOf(0, 1, 2, 3, 4, 5, 7, 9)
                val base = 523.25 * semiRatio(crystalSemis[clamped])
                val third = base * semiRatio(4)
                val fifth = base * semiRatio(7)
                val events = mutableListOf(
                    ToneEvent(base * 0.5, 62, 230, VoiceType.RHODES_VELVET, gain = 0.28, attackMs = 7.0),
                    ToneEvent(base, 0, 110, VoiceType.CELESTA_WARM, gain = 0.66, malletBody = 0.45),
                    ToneEvent(third, 62, 220, VoiceType.CELESTA_WARM, gain = 0.78, malletBody = 0.50)
                )
                if (clamped >= 4) {
                    events.add(ToneEvent(fifth, 122, 200, VoiceType.CELESTA_WARM, gain = 0.58, malletBody = 0.35))
                }
                PackAudioDsp.renderEvents(
                    contentMs = 340,
                    lowPassHz = lp,
                    reverbWet = wet,
                    targetPeak = 0.72,
                    events = events
                )
            }

            SoundPackPreset.ARCADE -> {
                // Band-limited chiptune coin chime stepping up by combo
                val arcadeSemis = intArrayOf(0, 1, 2, 3, 4, 5, 7, 8)
                val n1 = 783.99 * semiRatio(arcadeSemis[clamped])
                val n2 = n1 * semiRatio(5)
                val events = mutableListOf(
                    ToneEvent(n1, 0, 52, VoiceType.CHIP_PULSE_25, gain = 0.72, attackMs = 2.0),
                    ToneEvent(n2, 52, 170, VoiceType.CHIP_PULSE_25, gain = 0.78, attackMs = 2.0),
                    ToneEvent(n2 * 0.25, 52, 140, VoiceType.CHIP_TRIANGLE, gain = 0.38, attackMs = 3.0)
                )
                if (clamped >= 4) {
                    events.add(ToneEvent(n2 * 1.25, 130, 110, VoiceType.CHIP_PULSE_25, gain = 0.55, attackMs = 2.0))
                }
                PackAudioDsp.renderEvents(
                    contentMs = 260,
                    lowPassHz = lp,
                    reverbWet = 0.0,
                    targetPeak = 0.72,
                    events = events
                )
            }

            SoundPackPreset.WOOD -> {
                // Gentle water-drop plip into warm rosewood Kalimba 5th
                val root = 440.0 * ratio
                val fifth = root * semiRatio(7)
                PackAudioDsp.render(
                    contentMs = 320,
                    lowPassHz = lp,
                    reverbWet = wet,
                    targetPeak = 0.72
                ) { buf ->
                    PackAudioDsp.mixSoftDrop(
                        buf,
                        startMs = 0,
                        durationMs = 32,
                        startHz = 320.0 * (1.0 + clamped * 0.03),
                        endHz = 740.0 * (1.0 + clamped * 0.03),
                        gain = 0.26
                    )
                    val events = mutableListOf(
                        ToneEvent(root, 20, 140, VoiceType.MARIMBA_WOOD, gain = 0.70, malletBody = 0.42),
                        ToneEvent(fifth, 80, 210, VoiceType.MARIMBA_WOOD, gain = 0.78, malletBody = 0.45)
                    )
                    if (clamped >= 4) {
                        events.add(ToneEvent(root * 2.0, 138, 175, VoiceType.MARIMBA_WOOD, gain = 0.56, malletBody = 0.30))
                    }
                    PackAudioDsp.mixEvents(buf, events)
                }
            }

            SoundPackPreset.CYBER -> {
                // Smooth telemetry lock + warm detuned analog fifth + clean sine sub-thump
                val root = 392.0 * ratio
                val fifth = root * semiRatio(7)
                val events = mutableListOf(
                    ToneEvent(980.0 + clamped * 65.0, 0, 22, VoiceType.PURE_SINE, gain = 0.36, slideToHz = 1380.0 + clamped * 70.0, attackMs = 1.5),
                    ToneEvent(115.0, 16, 110, VoiceType.PURE_SINE, gain = 0.48, slideToHz = 48.0, slideCurve = 0.6, attackMs = 2.0),
                    ToneEvent(root, 18, 185, VoiceType.CYBER_ANALOG, gain = 0.58, attackMs = 5.0),
                    ToneEvent(fifth, 56, 205, VoiceType.CYBER_ANALOG, gain = 0.64, attackMs = 5.0)
                )
                if (clamped >= 4) {
                    events.add(ToneEvent(root * 2.0, 102, 175, VoiceType.CYBER_ANALOG, gain = 0.48, attackMs = 5.0))
                }
                PackAudioDsp.renderEvents(
                    contentMs = 310,
                    lowPassHz = lp,
                    reverbWet = wet,
                    targetPeak = 0.72,
                    events = events
                )
            }

            SoundPackPreset.MINIMAL -> {
                // Creamy keycap thock + lush velvet Rhodes Maj7 chord climbing F-major scale
                val scaleFreqs = doubleArrayOf(349.23, 392.00, 440.00, 466.16, 523.25, 587.33, 659.25, 698.46)
                val r = scaleFreqs[clamped]
                PackAudioDsp.render(
                    contentMs = 340,
                    lowPassHz = lp,
                    reverbWet = wet,
                    targetPeak = 0.70
                ) { buf ->
                    PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 0, pitchScale = 0.96 + clamped * 0.03, gain = 0.56)
                    PackAudioDsp.mixEvents(
                        buf,
                        listOf(
                            ToneEvent(r, 16, 280, VoiceType.RHODES_VELVET, gain = 0.44, attackMs = 9.0),
                            ToneEvent(r * semiRatio(4), 30, 265, VoiceType.RHODES_VELVET, gain = 0.40, attackMs = 9.0),
                            ToneEvent(r * semiRatio(7), 44, 250, VoiceType.RHODES_VELVET, gain = 0.42, attackMs = 9.0),
                            ToneEvent(r * semiRatio(11), 58, 240, VoiceType.RHODES_VELVET, gain = 0.36, attackMs = 10.0)
                        )
                    )
                }
            }
        }
    }

    // Fever, tier up & streak milestone

    fun synthFever(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.18)
        return when (pack) {
            SoundPackPreset.CRYSTAL -> {
                val notes = doubleArrayOf(587.33, 739.99, 880.00, 1174.66)
                val events = notes.mapIndexed { i, hz ->
                    ToneEvent(hz, i * 58, 220, VoiceType.CELESTA_WARM, gain = 0.68, malletBody = 0.40)
                } + listOf(
                    ToneEvent(293.66, 0, 420, VoiceType.RHODES_VELVET, gain = 0.30, attackMs = 10.0),
                    ToneEvent(440.00, 110, 340, VoiceType.RHODES_VELVET, gain = 0.28, attackMs = 10.0)
                )
                PackAudioDsp.renderEvents(contentMs = 480, lowPassHz = lp, reverbWet = wet, targetPeak = 0.80, events = events)
            }

            SoundPackPreset.ARCADE -> {
                // Clean 1-Up style 6-note arpeggio (kept in warm mid-high octave, zero screech)
                val notes = doubleArrayOf(659.25, 783.99, 1318.51, 1046.50, 1174.66, 1567.98)
                val events = notes.mapIndexed { i, hz ->
                    ToneEvent(
                        freqHz = hz,
                        startMs = i * 64,
                        durationMs = if (i == 5) 200 else 58,
                        voice = VoiceType.CHIP_PULSE_25,
                        gain = 0.72,
                        attackMs = 2.0
                    )
                } + listOf(
                    ToneEvent(329.63, 0, 180, VoiceType.CHIP_TRIANGLE, gain = 0.36, attackMs = 3.0),
                    ToneEvent(523.25, 192, 260, VoiceType.CHIP_TRIANGLE, gain = 0.38, attackMs = 3.0)
                )
                PackAudioDsp.renderEvents(contentMs = 540, lowPassHz = lp, reverbWet = 0.0, targetPeak = 0.80, events = events)
            }

            SoundPackPreset.WOOD -> PackAudioDsp.render(
                contentMs = 500,
                lowPassHz = lp,
                reverbWet = wet,
                targetPeak = 0.80
            ) { buf ->
                PackAudioDsp.mixSoftDrop(buf, startMs = 0, durationMs = 34, startHz = 300.0, endHz = 760.0, gain = 0.30)
                PackAudioDsp.mixSoftDrop(buf, startMs = 115, durationMs = 34, startHz = 380.0, endHz = 920.0, gain = 0.30)
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51)
                PackAudioDsp.mixEvents(
                    buf,
                    notes.mapIndexed { i, hz ->
                        ToneEvent(hz, i * 60 + 18, 210, VoiceType.MARIMBA_WOOD, gain = 0.72, malletBody = 0.42)
                    }
                )
            }

            SoundPackPreset.CYBER -> PackAudioDsp.renderEvents(
                contentMs = 520,
                lowPassHz = lp,
                reverbWet = wet,
                targetPeak = 0.80,
                events = listOf(
                    ToneEvent(220.0, 0, 175, VoiceType.CYBER_ANALOG, gain = 0.54, slideToHz = 660.0, attackMs = 6.0),
                    ToneEvent(130.0, 165, 220, VoiceType.PURE_SINE, gain = 0.60, slideToHz = 44.0, slideCurve = 0.55, attackMs = 2.5),
                    ToneEvent(523.25, 170, 320, VoiceType.CYBER_ANALOG, gain = 0.56, attackMs = 6.0),
                    ToneEvent(783.99, 205, 290, VoiceType.CYBER_ANALOG, gain = 0.60, attackMs = 6.0),
                    ToneEvent(1046.50, 240, 260, VoiceType.CYBER_ANALOG, gain = 0.64, attackMs = 6.0)
                )
            )

            SoundPackPreset.MINIMAL -> PackAudioDsp.render(
                contentMs = 520,
                lowPassHz = lp,
                reverbWet = wet,
                targetPeak = 0.78
            ) { buf ->
                PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 0, pitchScale = 0.96, gain = 0.56)
                PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 62, pitchScale = 1.12, gain = 0.60)
                val chord = doubleArrayOf(349.23, 440.00, 523.25, 659.25, 783.99)
                PackAudioDsp.mixEvents(
                    buf,
                    chord.mapIndexed { i, hz ->
                        ToneEvent(hz, 85 + i * 32, 390 - i * 30, VoiceType.RHODES_VELVET, gain = 0.42, attackMs = 10.0)
                    }
                )
            }
        }
    }

    fun synthTierUp(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.16)
        val v = primaryVoice(pack)
        // Rising major triad + octave punch (distinct from Fever!)
        val notes = doubleArrayOf(440.0, 554.37, 659.25, 880.0)
        return PackAudioDsp.render(
            contentMs = 420,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.78
        ) { buf ->
            if (pack == SoundPackPreset.MINIMAL) {
                PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 0, pitchScale = 1.05, gain = 0.55)
            }
            if (pack == SoundPackPreset.CYBER) {
                PackAudioDsp.mixEvents(buf, listOf(ToneEvent(110.0, 195, 160, VoiceType.PURE_SINE, gain = 0.50, slideToHz = 48.0, attackMs = 2.0)))
            }
            PackAudioDsp.mixEvents(
                buf,
                notes.mapIndexed { i, hz ->
                    ToneEvent(
                        freqHz = hz,
                        startMs = i * 65,
                        durationMs = if (i == 3) 210 else 100,
                        voice = v,
                        gain = if (pack == SoundPackPreset.MINIMAL) 0.46 else 0.70,
                        attackMs = if (pack == SoundPackPreset.ARCADE) 2.0 else 5.0
                    )
                }
            )
        }
    }

    fun synthStreakMilestone(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.18)
        val v = primaryVoice(pack)
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1046.50)
        return PackAudioDsp.render(
            contentMs = 480,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.80
        ) { buf ->
            PackAudioDsp.mixEvents(
                buf,
                notes.mapIndexed { i, hz ->
                    ToneEvent(
                        freqHz = hz,
                        startMs = i * 56,
                        durationMs = if (i == 4) 240 else 110,
                        voice = v,
                        gain = if (pack == SoundPackPreset.MINIMAL) 0.44 else 0.68,
                        attackMs = if (pack == SoundPackPreset.ARCADE) 2.0 else 5.0
                    )
                }
            )
        }
    }

    // Wrong, retry & heart lost

    fun synthWrong(pack: SoundPackPreset): ShortArray {
        return when (pack) {
            SoundPackPreset.CRYSTAL -> PackAudioDsp.renderEvents(
                contentMs = 210,
                lowPassHz = 1600.0,
                reverbWet = 0.08,
                targetPeak = 0.54,
                events = listOf(
                    ToneEvent(293.66, 0, 82, VoiceType.MARIMBA_WOOD, gain = 0.64, malletBody = 0.30),
                    ToneEvent(220.00, 72, 125, VoiceType.MARIMBA_WOOD, gain = 0.68, malletBody = 0.30)
                )
            )
            SoundPackPreset.ARCADE -> PackAudioDsp.renderEvents(
                contentMs = 200,
                lowPassHz = 2800.0,
                reverbWet = 0.0,
                targetPeak = 0.54,
                events = listOf(
                    ToneEvent(329.63, 0, 72, VoiceType.CHIP_SQUARE_50, gain = 0.64, attackMs = 2.0),
                    ToneEvent(246.94, 74, 115, VoiceType.CHIP_SQUARE_50, gain = 0.68, attackMs = 2.0)
                )
            )
            SoundPackPreset.WOOD -> PackAudioDsp.render(
                contentMs = 200,
                lowPassHz = 1500.0,
                reverbWet = 0.08,
                targetPeak = 0.54
            ) { buf ->
                PackAudioDsp.mixWoodTick(buf, startMs = 0, freqHz = 260.0, durationMs = 45, gain = 0.55)
                PackAudioDsp.mixWoodTick(buf, startMs = 76, freqHz = 195.0, durationMs = 65, gain = 0.60)
            }
            SoundPackPreset.CYBER -> PackAudioDsp.renderEvents(
                contentMs = 200,
                lowPassHz = 1400.0,
                reverbWet = 0.08,
                targetPeak = 0.54,
                events = listOf(
                    ToneEvent(311.13, 0, 82, VoiceType.CYBER_ANALOG, gain = 0.58, slideToHz = 261.63, attackMs = 4.0),
                    ToneEvent(233.08, 76, 115, VoiceType.CYBER_ANALOG, gain = 0.62, slideToHz = 174.61, attackMs = 4.0)
                )
            )
            SoundPackPreset.MINIMAL -> PackAudioDsp.render(
                contentMs = 200,
                lowPassHz = 1300.0,
                reverbWet = 0.08,
                targetPeak = 0.52
            ) { buf ->
                PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 0, pitchScale = 0.78, gain = 0.50)
                PackAudioDsp.mixEvents(
                    buf,
                    listOf(
                        ToneEvent(196.00, 12, 165, VoiceType.RHODES_VELVET, gain = 0.48, slideToHz = 174.61, attackMs = 8.0),
                        ToneEvent(233.08, 20, 155, VoiceType.RHODES_VELVET, gain = 0.40, slideToHz = 207.65, attackMs = 8.0)
                    )
                )
            }
        }
    }

    fun synthRetrySoft(pack: SoundPackPreset): ShortArray {
        val v = primaryVoice(pack)
        return PackAudioDsp.renderEvents(
            contentMs = 140,
            lowPassHz = 2200.0,
            reverbWet = reverbFor(pack, 0.08),
            targetPeak = 0.46,
            events = listOf(
                ToneEvent(392.00, 0, 56, v, gain = 0.54, attackMs = 4.0),
                ToneEvent(349.23, 52, 80, v, gain = 0.56, attackMs = 4.0)
            )
        )
    }

    fun synthHeartLost(pack: SoundPackPreset): ShortArray {
        return when (pack) {
            SoundPackPreset.ARCADE -> PackAudioDsp.render(
                contentMs = 260,
                lowPassHz = 2600.0,
                reverbWet = 0.0,
                targetPeak = 0.64
            ) { buf ->
                PackAudioDsp.mixFilteredNoise(buf, startMs = 0, durationMs = 70, holdSamples = 6, gain = 0.35)
                PackAudioDsp.mixEvents(
                    buf,
                    listOf(
                        ToneEvent(293.66, 12, 95, VoiceType.CHIP_SQUARE_50, gain = 0.64, slideToHz = 196.0, attackMs = 2.0),
                        ToneEvent(196.00, 110, 135, VoiceType.CHIP_TRIANGLE, gain = 0.70, slideToHz = 110.0, attackMs = 2.0)
                    )
                )
            }
            else -> PackAudioDsp.renderEvents(
                contentMs = 250,
                lowPassHz = 1400.0,
                reverbWet = reverbFor(pack, 0.10),
                targetPeak = 0.62,
                events = listOf(
                    ToneEvent(165.0, 0, 180, VoiceType.PURE_SINE, gain = 0.62, slideToHz = 62.0, slideCurve = 0.55, attackMs = 2.0),
                    ToneEvent(261.63, 18, 95, primaryVoice(pack), gain = 0.54, attackMs = 4.0),
                    ToneEvent(196.00, 105, 130, primaryVoice(pack), gain = 0.58, attackMs = 4.0)
                )
            )
        }
    }

    // Countdown tick, duel point, pause & resume

    fun synthCountdownTick(pack: SoundPackPreset, urgent: Boolean): ShortArray {
        return when (pack) {
            SoundPackPreset.ARCADE -> PackAudioDsp.renderEvents(
                contentMs = if (urgent) 88 else 46,
                lowPassHz = 4400.0,
                reverbWet = 0.0,
                targetPeak = if (urgent) 0.52 else 0.34,
                events = if (urgent) {
                    listOf(
                        ToneEvent(783.99, 0, 32, VoiceType.CHIP_PULSE_25, gain = 0.62, attackMs = 1.5),
                        ToneEvent(1046.50, 38, 44, VoiceType.CHIP_PULSE_25, gain = 0.68, attackMs = 1.5)
                    )
                } else {
                    listOf(ToneEvent(659.25, 0, 34, VoiceType.CHIP_TRIANGLE, gain = 0.58, attackMs = 1.5))
                }
            )
            else -> PackAudioDsp.render(
                contentMs = if (urgent) 92 else 46,
                lowPassHz = 3000.0,
                reverbWet = 0.0,
                reverbTailMs = 10,
                targetPeak = if (urgent) 0.52 else 0.34
            ) { buf ->
                if (urgent) {
                    PackAudioDsp.mixWoodTick(buf, startMs = 0, freqHz = 760.0, durationMs = 22, gain = 0.60)
                    PackAudioDsp.mixWoodTick(buf, startMs = 40, freqHz = 1020.0, durationMs = 28, gain = 0.68)
                } else {
                    PackAudioDsp.mixWoodTick(buf, startMs = 0, freqHz = 620.0, durationMs = 22, gain = 0.56)
                }
            }
        }
    }

    fun synthDuelPoint(pack: SoundPackPreset, playerOne: Boolean): ShortArray {
        val transpose = if (playerOne) 1.0 else semiRatio(3)
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.14)
        val v = primaryVoice(pack)
        return PackAudioDsp.renderEvents(
            contentMs = 200,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.70,
            events = listOf(
                ToneEvent(587.33 * transpose, 0, 72, v, gain = 0.64, attackMs = 3.0),
                ToneEvent(880.00 * transpose, 56, 130, v, gain = 0.74, attackMs = 3.0)
            )
        )
    }

    fun synthPause(pack: SoundPackPreset): ShortArray {
        val v = primaryVoice(pack)
        return PackAudioDsp.renderEvents(
            contentMs = 165,
            lowPassHz = lowPassFor(pack) * 0.75,
            reverbWet = reverbFor(pack, 0.10),
            targetPeak = 0.52,
            events = listOf(
                ToneEvent(659.25, 0, 58, v, gain = 0.54, attackMs = 4.0),
                ToneEvent(493.88, 56, 98, v, gain = 0.56, attackMs = 4.0)
            )
        )
    }

    fun synthResume(pack: SoundPackPreset): ShortArray {
        val v = primaryVoice(pack)
        return PackAudioDsp.renderEvents(
            contentMs = 165,
            lowPassHz = lowPassFor(pack),
            reverbWet = reverbFor(pack, 0.10),
            targetPeak = 0.56,
            events = listOf(
                ToneEvent(493.88, 0, 58, v, gain = 0.54, attackMs = 4.0),
                ToneEvent(659.25, 56, 98, v, gain = 0.62, attackMs = 4.0)
            )
        )
    }

    // Sprint start & quest start

    fun synthSprintStart(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.15)
        return when (pack) {
            SoundPackPreset.ARCADE -> PackAudioDsp.renderEvents(
                contentMs = 340,
                lowPassHz = lp,
                reverbWet = 0.0,
                targetPeak = 0.78,
                events = listOf(
                    ToneEvent(523.25, 0, 54, VoiceType.CHIP_PULSE_25, gain = 0.66, attackMs = 2.0),
                    ToneEvent(523.25, 82, 54, VoiceType.CHIP_PULSE_25, gain = 0.66, attackMs = 2.0),
                    ToneEvent(1046.50, 164, 165, VoiceType.CHIP_PULSE_25, gain = 0.78, attackMs = 2.0),
                    ToneEvent(523.25, 164, 155, VoiceType.CHIP_TRIANGLE, gain = 0.40, attackMs = 2.0)
                )
            )
            else -> {
                val v = primaryVoice(pack)
                PackAudioDsp.renderEvents(
                    contentMs = 350,
                    lowPassHz = lp,
                    reverbWet = wet,
                    targetPeak = 0.76,
                    events = listOf(
                        ToneEvent(523.25, 0, 62, v, gain = 0.58, attackMs = 4.0),
                        ToneEvent(659.25, 68, 62, v, gain = 0.64, attackMs = 4.0),
                        ToneEvent(783.99, 136, 72, v, gain = 0.70, attackMs = 4.0),
                        ToneEvent(1046.50, 204, 140, v, gain = 0.76, attackMs = 4.0)
                    )
                )
            }
        }
    }

    fun synthQuestStart(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.18)
        val v = primaryVoice(pack)
        // Adventurous rising fifth -> major sixth -> octave!
        return PackAudioDsp.renderEvents(
            contentMs = 410,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.78,
            events = listOf(
                ToneEvent(392.00, 0, 85, v, gain = 0.58, attackMs = 5.0),
                ToneEvent(587.33, 80, 85, v, gain = 0.64, attackMs = 5.0),
                ToneEvent(659.25, 160, 85, v, gain = 0.68, attackMs = 5.0),
                ToneEvent(783.99, 240, 160, v, gain = 0.76, attackMs = 5.0),
                ToneEvent(392.00, 240, 160, VoiceType.RHODES_VELVET, gain = 0.30, attackMs = 8.0)
            )
        )
    }

    // Math Drop blast & matrix select

    fun synthBlockBlast(pack: SoundPackPreset, isGolden: Boolean): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.16)
        val gMult = if (isGolden) semiRatio(4) else 1.0
        val peak = if (isGolden) 0.80 else 0.74
        val dur = if (isGolden) 410 else 290

        return when (pack) {
            SoundPackPreset.ARCADE -> PackAudioDsp.render(
                contentMs = dur,
                lowPassHz = lp,
                reverbWet = 0.0,
                targetPeak = peak
            ) { buf ->
                PackAudioDsp.mixFilteredNoise(buf, startMs = 0, durationMs = 48, holdSamples = 4, gain = 0.34)
                val events = mutableListOf(
                    ToneEvent(783.99 * gMult, 14, 52, VoiceType.CHIP_PULSE_25, gain = 0.70, attackMs = 2.0),
                    ToneEvent(1046.50 * gMult, 66, 160, VoiceType.CHIP_PULSE_25, gain = 0.78, attackMs = 2.0)
                )
                if (isGolden) {
                    events.add(ToneEvent(1318.51 * gMult, 130, 75, VoiceType.CHIP_PULSE_25, gain = 0.72, attackMs = 2.0))
                    events.add(ToneEvent(1567.98 * gMult, 200, 180, VoiceType.CHIP_PULSE_25, gain = 0.78, attackMs = 2.0))
                }
                PackAudioDsp.mixEvents(buf, events)
            }

            SoundPackPreset.WOOD -> PackAudioDsp.render(
                contentMs = dur,
                lowPassHz = lp,
                reverbWet = wet,
                targetPeak = peak
            ) { buf ->
                PackAudioDsp.mixSoftDrop(buf, startMs = 0, durationMs = 34, startHz = 300.0, endHz = 820.0, gain = 0.36)
                if (isGolden) {
                    PackAudioDsp.mixSoftDrop(buf, startMs = 46, durationMs = 36, startHz = 400.0, endHz = 1040.0, gain = 0.36)
                }
                val events = mutableListOf(
                    ToneEvent(587.33 * gMult, 28, 145, VoiceType.MARIMBA_WOOD, gain = 0.70, malletBody = 0.45),
                    ToneEvent(880.00 * gMult, 84, 195, VoiceType.MARIMBA_WOOD, gain = 0.78, malletBody = 0.45)
                )
                if (isGolden) {
                    events.add(ToneEvent(1174.66 * gMult, 145, 220, VoiceType.MARIMBA_WOOD, gain = 0.72, malletBody = 0.40))
                }
                PackAudioDsp.mixEvents(buf, events)
            }

            else -> {
                val v = primaryVoice(pack)
                PackAudioDsp.render(
                    contentMs = dur,
                    lowPassHz = lp,
                    reverbWet = wet,
                    targetPeak = peak
                ) { buf ->
                    PackAudioDsp.mixEvents(
                        buf,
                        buildList {
                            add(ToneEvent(140.0, 0, 110, VoiceType.PURE_SINE, gain = 0.52, slideToHz = 46.0, slideCurve = 0.55, attackMs = 2.0))
                            add(ToneEvent(659.25 * gMult, 12, 95, v, gain = 0.64, attackMs = 4.0))
                            add(ToneEvent(987.77 * gMult, 62, 175, v, gain = 0.74, attackMs = 4.0))
                            if (isGolden) {
                                add(ToneEvent(1318.51 * gMult, 122, 230, v, gain = 0.70, attackMs = 4.0))
                            }
                        }
                    )
                }
            }
        }
    }

    fun synthMatrixSelect(pack: SoundPackPreset, step: Int): ShortArray {
        val idx = step.coerceIn(0, 4)
        val pentatonic = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 987.77)[idx]
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.12)
        val v = primaryVoice(pack)
        return PackAudioDsp.render(
            contentMs = 110,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.62
        ) { buf ->
            if (pack == SoundPackPreset.MINIMAL) {
                PackAudioDsp.mixMechanicalKeyThock(buf, startMs = 0, pitchScale = 0.92 + idx * 0.06, gain = 0.52)
            }
            PackAudioDsp.mixEvents(
                buf,
                listOf(ToneEvent(pentatonic, 8, 92, v, gain = 0.62, attackMs = 3.0))
            )
        }
    }

    // Coins, purchase, stars, chest, victory & unlock fanfare

    fun synthCoinSparkle(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.18)
        val v = primaryVoice(pack)
        return PackAudioDsp.renderEvents(
            contentMs = 350,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.76,
            events = listOf(
                ToneEvent(880.00, 0, 75, v, gain = 0.62, attackMs = 2.5),
                ToneEvent(1174.66, 56, 105, v, gain = 0.70, attackMs = 2.5),
                ToneEvent(1318.51, 118, 195, v, gain = 0.76, attackMs = 2.5)
            )
        )
    }

    fun synthPurchase(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.16)
        val v = primaryVoice(pack)
        // Warm cash-register "ka-ching" two-step + bright chord shimmer (distinct from coin sparkle)
        return PackAudioDsp.render(
            contentMs = 380,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.78
        ) { buf ->
            PackAudioDsp.mixWoodTick(buf, startMs = 0, freqHz = 720.0, durationMs = 20, gain = 0.45)
            PackAudioDsp.mixEvents(
                buf,
                listOf(
                    ToneEvent(783.99, 24, 90, v, gain = 0.62, attackMs = 3.0),
                    ToneEvent(1046.50, 90, 220, v, gain = 0.72, attackMs = 3.0),
                    ToneEvent(1318.51, 90, 220, v, gain = 0.54, attackMs = 3.0)
                )
            )
        }
    }

    fun synthStarEarned(pack: SoundPackPreset, starIndex: Int): ShortArray {
        val s = starIndex.coerceIn(1, 3)
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.16)
        val v = primaryVoice(pack)
        val events = when (s) {
            1 -> listOf(
                ToneEvent(659.25, 0, 175, v, gain = 0.68, attackMs = 3.0),
                ToneEvent(987.77, 45, 165, v, gain = 0.56, attackMs = 4.0)
            )
            2 -> listOf(
                ToneEvent(783.99, 0, 110, v, gain = 0.64, attackMs = 3.0),
                ToneEvent(987.77, 55, 175, v, gain = 0.72, attackMs = 3.0),
                ToneEvent(1174.66, 110, 165, v, gain = 0.58, attackMs = 4.0)
            )
            else -> listOf(
                ToneEvent(783.99, 0, 100, v, gain = 0.64, attackMs = 3.0),
                ToneEvent(1046.50, 52, 110, v, gain = 0.68, attackMs = 3.0),
                ToneEvent(1318.51, 105, 195, v, gain = 0.76, attackMs = 3.0),
                ToneEvent(523.25, 105, 195, VoiceType.RHODES_VELVET, gain = 0.30, attackMs = 8.0)
            )
        }
        return PackAudioDsp.renderEvents(
            contentMs = 330,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.74 + s * 0.02,
            events = events
        )
    }

    fun synthChestOpen(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.20)
        return when (pack) {
            SoundPackPreset.ARCADE -> {
                // 8-note chiptune discovery arpeggio in 25% pulse
                val arcadeSecretNotes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1174.66, 987.77, 1318.51, 1567.98)
                val events = arcadeSecretNotes.mapIndexed { i, hz ->
                    ToneEvent(
                        freqHz = hz,
                        startMs = i * 74,
                        durationMs = if (i == 7) 250 else 68,
                        voice = VoiceType.CHIP_PULSE_25,
                        gain = 0.74,
                        attackMs = 2.0
                    )
                }
                PackAudioDsp.renderEvents(contentMs = 820, lowPassHz = lp, reverbWet = 0.0, targetPeak = 0.82, events = events)
            }
            else -> {
                val v = primaryVoice(pack)
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1046.50, 1318.51)
                val events = notes.mapIndexed { i, hz ->
                    ToneEvent(hz, i * 64, 240, v, gain = if (pack == SoundPackPreset.MINIMAL) 0.44 else 0.68, attackMs = 5.0)
                } + listOf(
                    ToneEvent(261.63, 0, 560, VoiceType.RHODES_VELVET, gain = 0.28, attackMs = 12.0),
                    ToneEvent(392.00, 180, 420, VoiceType.RHODES_VELVET, gain = 0.26, attackMs = 12.0)
                )
                PackAudioDsp.renderEvents(contentMs = 660, lowPassHz = lp, reverbWet = wet, targetPeak = 0.82, events = events)
            }
        }
    }

    fun synthVictory(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.20)
        // Triumphant stage-clear cadence (distinct from Chest Open!)
        return when (pack) {
            SoundPackPreset.ARCADE -> PackAudioDsp.renderEvents(
                contentMs = 680,
                lowPassHz = lp,
                reverbWet = 0.0,
                targetPeak = 0.84,
                events = listOf(
                    ToneEvent(523.25, 0, 70, VoiceType.CHIP_PULSE_25, gain = 0.68, attackMs = 2.0),
                    ToneEvent(659.25, 78, 70, VoiceType.CHIP_PULSE_25, gain = 0.70, attackMs = 2.0),
                    ToneEvent(783.99, 156, 70, VoiceType.CHIP_PULSE_25, gain = 0.72, attackMs = 2.0),
                    ToneEvent(1046.50, 234, 135, VoiceType.CHIP_PULSE_25, gain = 0.78, attackMs = 2.0),
                    ToneEvent(783.99, 380, 72, VoiceType.CHIP_PULSE_25, gain = 0.70, attackMs = 2.0),
                    ToneEvent(1046.50, 460, 210, VoiceType.CHIP_PULSE_25, gain = 0.82, attackMs = 2.0),
                    ToneEvent(261.63, 234, 420, VoiceType.CHIP_TRIANGLE, gain = 0.36, attackMs = 3.0)
                )
            )
            else -> {
                val v = primaryVoice(pack)
                PackAudioDsp.renderEvents(
                    contentMs = 640,
                    lowPassHz = lp,
                    reverbWet = wet,
                    targetPeak = 0.84,
                    events = listOf(
                        ToneEvent(392.00, 0, 120, v, gain = 0.58, attackMs = 5.0),
                        ToneEvent(493.88, 75, 120, v, gain = 0.62, attackMs = 5.0),
                        ToneEvent(587.33, 150, 130, v, gain = 0.66, attackMs = 5.0),
                        ToneEvent(783.99, 230, 340, v, gain = 0.74, attackMs = 5.0),
                        ToneEvent(987.77, 290, 290, v, gain = 0.60, attackMs = 6.0),
                        ToneEvent(196.00, 230, 360, VoiceType.RHODES_VELVET, gain = 0.30, attackMs = 10.0)
                    )
                )
            }
        }
    }

    fun synthUnlockFanfare(pack: SoundPackPreset): ShortArray {
        val lp = lowPassFor(pack)
        val wet = reverbFor(pack, 0.22)
        val v = primaryVoice(pack)
        // Bright reward fanfare (E Major chord bloom — distinct from both Chest & Victory!)
        val notes = doubleArrayOf(659.25, 830.61, 987.77, 1318.51)
        return PackAudioDsp.render(
            contentMs = 620,
            lowPassHz = lp,
            reverbWet = wet,
            targetPeak = 0.84
        ) { buf ->
            if (pack == SoundPackPreset.CYBER) {
                PackAudioDsp.mixEvents(buf, listOf(ToneEvent(135.0, 195, 220, VoiceType.PURE_SINE, gain = 0.55, slideToHz = 45.0, attackMs = 2.0)))
            }
            PackAudioDsp.mixEvents(
                buf,
                notes.mapIndexed { i, hz ->
                    ToneEvent(
                        freqHz = hz,
                        startMs = i * 70,
                        durationMs = if (i == 3) 340 else 160,
                        voice = v,
                        gain = if (pack == SoundPackPreset.MINIMAL) 0.46 else 0.70,
                        attackMs = if (pack == SoundPackPreset.ARCADE) 2.0 else 5.0
                    )
                } + listOf(
                    ToneEvent(329.63, 210, 360, VoiceType.RHODES_VELVET, gain = 0.28, attackMs = 10.0)
                )
            )
        }
    }
}
