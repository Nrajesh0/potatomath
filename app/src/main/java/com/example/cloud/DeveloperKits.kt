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
