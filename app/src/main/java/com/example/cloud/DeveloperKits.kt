package com.example.cloud

import com.example.data.model.GameCatalog

internal fun developerInventory(kits: List<*>, installed: Set<String>): Set<String> = buildSet {
    for (entry in kits) {
        val row = entry as Map<*, *>
        val id = row["id"] as String
        if (!id.startsWith("mascot_dev_") || id !in installed) continue
        val rate = (row["coinMultiplier"] as Number).toDouble()
        check(rate in 1.0..2.0)
        add(id)
        add("devrate:$id:$rate")
        for (item in row["includedItems"] as List<*>) {
            if (item is String && item in installed && GameCatalog.isDeveloperGear(item)) add(item)
        }
    }
}

internal fun managedDeveloperItem(id: String) =
    id.startsWith("devrate:") || id.startsWith("mascot_dev_") || GameCatalog.isDeveloperGear(id)

// Temporary preview inventory stays out of normal backup and manual tester grants.
internal const val FULL_PREVIEW = "dev_auto:full"
private const val AUTO_PREFIX = "dev_auto:"

internal fun permanentInventory(ids: Collection<String>): Set<String> {
    val automatic = ids.filter { it.startsWith(AUTO_PREFIX) }.map { it.removePrefix(AUTO_PREFIX) }.toSet()
    return ids.filterNot { it.startsWith(AUTO_PREFIX) || it in automatic }.toSet()
}

internal const val ALL_MASCOTS_CODE_GRANT = "dev_grant_all_mascots"

// Re-evaluate the installed catalog at startup and restore. Managed kits always
// come from the Worker, including kits added in later versions.
internal fun builtInCompanionInventory(): Set<String> {
    if (!com.example.BuildConfig.DEVELOPER_FEATURES) return emptySet()
    val builtIns = GameCatalog.mascots.map { it.id }.filterNot { it.startsWith("mascot_dev_") }.toSet()
    val gear = GameCatalog.rewards.filter { it.exclusiveMascotId in builtIns }.map { it.id }
    val markers = setOf("dev_grant_freya", GameCatalog.UNHIDE_LIMITED_2_MARKER,
        GameCatalog.UNHIDE_LIMITED_3_MARKER, GameCatalog.UNHIDE_LIMITED_4_MARKER,
        GameCatalog.UNHIDE_LIMITED_5_MARKER, GameCatalog.UNHIDE_LIMITED_6_MARKER)
    return builtIns + gear + markers
}

internal fun withDeveloperPreviews(owned: Set<String>, approved: Boolean): Set<String> {
    if (!com.example.BuildConfig.DEVELOPER_FEATURES) return owned - ALL_MASCOTS_CODE_GRANT
    if (ALL_MASCOTS_CODE_GRANT in owned) {
        val unlocked = owned + builtInCompanionInventory()
        return if (approved) unlocked + FULL_PREVIEW else unlocked
    }
    if (!approved) return owned
    val extras = builtInCompanionInventory() - owned
    return owned + extras + extras.map { AUTO_PREFIX + it } + FULL_PREVIEW
}
