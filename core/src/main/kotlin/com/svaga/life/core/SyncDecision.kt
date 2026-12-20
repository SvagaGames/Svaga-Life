package com.svaga.life.core

enum class SyncDecision { KEEP_LOCAL, UPLOAD_NEW, ADOPT_REMOTE, CONFLICT }

/** Only empty cloud or identical saves can advance automatically; XP is not a merge strategy. */
fun syncDecision(local: GameState, remote: GameState?): SyncDecision = when {
    remote == null -> if (local.hero == null) SyncDecision.KEEP_LOCAL else SyncDecision.UPLOAD_NEW
    local == remote -> SyncDecision.KEEP_LOCAL
    local == GameState() && remote.hero != null -> SyncDecision.ADOPT_REMOTE
    else -> SyncDecision.CONFLICT
}
