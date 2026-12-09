package com.example

import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun soundPacks_areDistinctAndSwitchCleanly() {
    val packs = com.example.audio.SoundPackPreset.entries
    assertEquals(5, packs.size)
    assertEquals(5, packs.map { it.id }.toSet().size)
    assertEquals(5, packs.map { it.label }.toSet().size)

    com.example.audio.SoundEffectEngine.setSoundPack("arcade")
    assertEquals(com.example.audio.SoundPackPreset.ARCADE, com.example.audio.SoundEffectEngine.currentPack)
    com.example.audio.SoundEffectEngine.setSoundPack("wood")
    assertEquals(com.example.audio.SoundPackPreset.WOOD, com.example.audio.SoundEffectEngine.currentPack)
    com.example.audio.SoundEffectEngine.setSoundPack("crystal")
    assertEquals(com.example.audio.SoundPackPreset.CRYSTAL, com.example.audio.SoundEffectEngine.currentPack)
  }

  @Test
  fun soundPackPresets_produceClickFreeBalancedDistinctWaveforms() {
    val previews = mutableSetOf<List<Short>>()
    for (pack in com.example.audio.SoundPackPreset.entries) {
      val clips = buildList<Pair<String, ShortArray>> {
        add("preview" to com.example.audio.PackSoundPresets.synthPackPreview(pack))
        add("tap" to com.example.audio.PackSoundPresets.synthTap(pack))
        add("lesson_step" to com.example.audio.PackSoundPresets.synthLessonStep(pack))
        add("equip" to com.example.audio.PackSoundPresets.synthEquip(pack))
        for (i in 0..7) {
          add("correct_$i" to com.example.audio.PackSoundPresets.synthCorrect(pack, i))
        }
        add("fever" to com.example.audio.PackSoundPresets.synthFever(pack))
        add("tier_up" to com.example.audio.PackSoundPresets.synthTierUp(pack))
        add("streak_milestone" to com.example.audio.PackSoundPresets.synthStreakMilestone(pack))
        add("wrong" to com.example.audio.PackSoundPresets.synthWrong(pack))
        add("retry_soft" to com.example.audio.PackSoundPresets.synthRetrySoft(pack))
        add("heart_lost" to com.example.audio.PackSoundPresets.synthHeartLost(pack))
        add("tick_normal" to com.example.audio.PackSoundPresets.synthCountdownTick(pack, false))
        add("tick_urgent" to com.example.audio.PackSoundPresets.synthCountdownTick(pack, true))
        add("duel_p1" to com.example.audio.PackSoundPresets.synthDuelPoint(pack, true))
        add("duel_p2" to com.example.audio.PackSoundPresets.synthDuelPoint(pack, false))
        add("pause" to com.example.audio.PackSoundPresets.synthPause(pack))
        add("resume" to com.example.audio.PackSoundPresets.synthResume(pack))
        add("sprint_start" to com.example.audio.PackSoundPresets.synthSprintStart(pack))
        add("quest_start" to com.example.audio.PackSoundPresets.synthQuestStart(pack))
        add("block_blast" to com.example.audio.PackSoundPresets.synthBlockBlast(pack, false))
        add("block_golden" to com.example.audio.PackSoundPresets.synthBlockBlast(pack, true))
        for (s in 0..4) {
          add("matrix_$s" to com.example.audio.PackSoundPresets.synthMatrixSelect(pack, s))
        }
        add("coin_sparkle" to com.example.audio.PackSoundPresets.synthCoinSparkle(pack))
        add("purchase" to com.example.audio.PackSoundPresets.synthPurchase(pack))
        for (star in 1..3) {
          add("star_$star" to com.example.audio.PackSoundPresets.synthStarEarned(pack, star))
        }
        add("chest_open" to com.example.audio.PackSoundPresets.synthChestOpen(pack))
        add("victory" to com.example.audio.PackSoundPresets.synthVictory(pack))
        add("unlock_fanfare" to com.example.audio.PackSoundPresets.synthUnlockFanfare(pack))
      }

      assertEquals(41, clips.size)
      for ((name, pcm) in clips) {
        assertTrue("${pack.id}/$name should be non-empty", pcm.size > 500)
        val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("${pack.id}/$name silent (peak=$peak)", peak > 1500)
        assertTrue("${pack.id}/$name clipped (peak=$peak)", peak <= 32500)
        val tail = kotlin.math.abs(pcm.last().toInt())
        assertTrue("${pack.id}/$name click at tail ($tail)", tail < 30)
        if (name == "tap") {
          assertTrue("${pack.id} tap too loud ($peak)", peak <= 13000)
        }
      }

      previews.add(clips.first { it.first == "preview" }.second.take(2000))
    }
    assertEquals(5, previews.size)
  }
}
