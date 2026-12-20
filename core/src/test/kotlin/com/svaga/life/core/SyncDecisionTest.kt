package com.svaga.life.core
import kotlin.test.Test
import kotlin.test.assertEquals

class SyncDecisionTest {
    @Test fun emptyAndIdenticalSavesStayLocal() {
        val empty = GameState()
        assertEquals(SyncDecision.KEEP_LOCAL, syncDecision(empty, null))
        assertEquals(SyncDecision.KEEP_LOCAL, syncDecision(empty, empty))
    }
    @Test fun twoDifferentHeroesAreNotAutomaticallyOverwritten() {
        val a = GameState(hero = Hero("A", createdDay = java.time.LocalDate.of(2026, 12, 1)))
        val b = a.copy(granted = setOf("cloud-progress"))
        assertEquals(SyncDecision.UPLOAD_NEW, syncDecision(a, null))
        assertEquals(SyncDecision.ADOPT_REMOTE, syncDecision(GameState(), b))
        assertEquals(SyncDecision.CONFLICT, syncDecision(a, b))
        assertEquals(SyncDecision.KEEP_LOCAL, syncDecision(b, b))
    }
    @Test fun distinctNonHeroStateIsNotDiscarded() {
        val local = GameState(granted = setOf("local-progress"))
        val remote = GameState(granted = setOf("remote-progress"))
        assertEquals(SyncDecision.CONFLICT, syncDecision(local, remote))
    }
}
