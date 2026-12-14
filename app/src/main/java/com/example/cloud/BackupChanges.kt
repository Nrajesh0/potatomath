package com.example.cloud

// A refresh is not a new save. Keep the current version when a transaction
// reads exactly the same client-owned fields and has no dependent writes.
internal fun canReuseBackupVersion(
    saved: Map<String, Any>?,
    update: Map<String, Any>,
    hasDependentChanges: Boolean
): Boolean = !hasDependentChanges && saved != null && saved["syncVersion"] is Long &&
    saved["updatedAt"] != null && saved["deletingAccount"] != true &&
    ("backupSnapshotVersion" !in update || saved["backupSnapshotVersion"] == saved["syncVersion"]) &&
    update.all { (key, value) ->
        key == "updatedAt" || key == "syncVersion" || key == "backupSnapshotVersion" || saved[key] == value
    }
