package com.example.ui.screens

import com.example.data.model.GameCatalog

internal data class CompanionTitle(val level: Int, val name: String)

private fun titles(first: String, second: String, third: String) =
    listOf(CompanionTitle(1, first), CompanionTitle(4, second), CompanionTitle(8, third))

internal fun companionTitles(id: String): List<CompanionTitle> = when (id) {
    "mascot_pip" -> titles("Trail Scout", "Shortcut Artist", "Summit Guide")
    "mascot_mochi" -> titles("Cloud Hopper", "Rain Dancer", "Rainbow Weaver")
    "mascot_kibo" -> titles("Ink Keeper", "Moon Scholar", "Midnight Sage")
    "mascot_astro" -> titles("Pearl Diver", "Reef Explorer", "Tide Whisperer")
    "mascot_bloop" -> titles("Pixel Pilot", "Combo Master", "Arcade Legend")
    GameCatalog.FROST_QUEEN_MASCOT_ID -> titles("Snow Scout", "Aurora Rider", "Queen of the North")
    GameCatalog.CINDERELLA_MASCOT_ID -> titles("Starlight Dancer", "Keeper of Midnight", "Empress of Stars")
    GameCatalog.AURELIA_MASCOT_ID -> titles("Sun Seeker", "Lantern Bearer", "Queen of Solstice")
    GameCatalog.WUKONG_MASCOT_ID -> titles("Cloud Rider", "Mountain King", "Heaven Breaker")
    GameCatalog.REI_MASCOT_ID -> titles("Star Drifter", "Gravity Weaver", "Beyond the Horizon")
    GameCatalog.VESPA_MASCOT_ID -> titles("Circuit Rookie", "Slipstream Star", "Queen of Speed")
    GameCatalog.RIO_MASCOT_ID -> titles("Boardwalk Rookie", "Neon Skater", "Skyline Legend")
    GameCatalog.AKARI_MASCOT_ID -> titles("Wish Catcher", "Lantern Guide", "Guardian of Spring")
    else -> emptyList()
}
