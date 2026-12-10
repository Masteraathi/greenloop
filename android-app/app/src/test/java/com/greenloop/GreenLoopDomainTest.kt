package com.greenloop

import com.greenloop.camera.ExifStripper
import com.greenloop.data.GreenLoopDataSnapshot
import com.greenloop.data.remote.SupabaseRealtimeClient
import com.greenloop.domain.ActionType
import com.greenloop.domain.AiDiagnosisResult
import com.greenloop.domain.ConsumerProfile
import com.greenloop.domain.ProfileVisibility
import com.greenloop.security.SecurityGuard
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GreenLoopDomainTest {

    @Test
    fun sha256HexIsDeterministicAnd64Chars() {
        val hash1 = ExifStripper.sha256Hex("greenloop-proof-a".toByteArray())
        val hash2 = ExifStripper.sha256Hex("greenloop-proof-a".toByteArray())
        val hash3 = ExifStripper.sha256Hex("greenloop-proof-b".toByteArray())

        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
        assertNotEquals(hash1, hash3)
    }

    @Test
    fun actionBasePointsMatchSpecV3() {
        assertEquals(50, ActionType.REPAIR.basePoints)
        assertEquals(20, ActionType.RETURN.basePoints)
        assertEquals(10, ActionType.COLD_WASH.basePoints)
        assertEquals(5, ActionType.SLOW_DELIVERY.basePoints)
    }

    @Test
    fun consumerSnapshotStartsSanitizedWithoutPredata() {
        val snap = GreenLoopDataSnapshot()
        assertFalse(snap.isAuthenticated)
        assertFalse(snap.isRealtimeLive)
        assertEquals("", snap.profile.userId)
        assertEquals("", snap.profile.handle)
        assertEquals(ProfileVisibility.PRIVATE, snap.profile.visibility)
        assertEquals(0, snap.profile.verifiedCount)
        assertEquals(0.0, snap.profile.totalCo2eKg, 0.0001)
        assertEquals(0, snap.pointsBalance)
        assertTrue(snap.products.isEmpty())
        assertTrue(snap.events.isEmpty())
        assertTrue(snap.posts.isEmpty())
        assertTrue(snap.rewardHistory.isEmpty())
        assertTrue(snap.rewardOffers.isEmpty())
        assertTrue(snap.connections.isEmpty())
        assertTrue(snap.leaderboard.isEmpty())
        assertTrue(snap.notifications.isEmpty())
        assertTrue(snap.recentProofHashes.isEmpty())
    }

    @Test
    fun realtimeWebSocketUrlAndJoinFrameAreValid() {
        val wsUrl = SupabaseRealtimeClient.buildWebSocketUrl("https://fjhahpnwmfdvhgdmqlbi.supabase.co/", "anon-key-123")
        assertEquals(
            "wss://fjhahpnwmfdvhgdmqlbi.supabase.co/realtime/v1/websocket?apikey=anon-key-123&vsn=1.0.0",
            wsUrl
        )

        val join = SupabaseRealtimeClient.buildJoinFrame("realtime:consumer-live-u1", "jwt-abc", "u1", "1")
        assertTrue(join.contains("\"event\":\"phx_join\""))
        assertTrue(join.contains("\"table\":\"posts\""))
        assertTrue(join.contains("\"filter\":\"user_id=eq.u1\""))
        assertTrue(join.contains("\"access_token\":\"jwt-abc\""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun securityGuardRejectsFilterInjectionUuid() {
        SecurityGuard.requireUuid("11111111-1111-4111-8111-111111111111&select=*", "user")
    }

    @Test(expected = IllegalArgumentException::class)
    fun securityGuardRejectsDisallowedTable() {
        SecurityGuard.requireSafeTable("auth.users")
    }

    @Test
    fun securityGuardAllowsValidUuidAndSanitizesControlChars() {
        val valid = SecurityGuard.requireUuid("11111111-1111-4111-8111-111111111111")
        assertEquals("11111111-1111-4111-8111-111111111111", valid)
        assertEquals("products", SecurityGuard.requireSafeTable("products"))
        assertEquals("product_care_guides", SecurityGuard.requireSafeTable("product_care_guides"))
        assertEquals("Eco Member", SecurityGuard.sanitizeText("  Eco\u0000 Member\u0007 ", 50))
    }

    @Test
    fun aiDiagnosisResultDeserializesProperDisposalPayload() {
        val raw = """
            {
              "source": "brand-knowledge-ai",
              "error_code": "BAT-SWL",
              "diagnosis": "Swollen Lithium-Ion Battery Pack",
              "severity": "critical_dispose",
              "recommended_action": "proper_dispose",
              "safety_warning": "Do not puncture battery.",
              "repair_steps": [{"step":1,"title":"Unplug AC","detail":"Power off immediately."}],
              "disposal_steps": [{"step":1,"title":"Tape terminals","detail":"Deliver to R2 recycler."}]
            }
        """.trimIndent()
        val parsed = Json { ignoreUnknownKeys = true }.decodeFromString<AiDiagnosisResult>(raw)
        assertEquals("BAT-SWL", parsed.errorCode)
        assertEquals("proper_dispose", parsed.recommendedAction)
        assertEquals(1, parsed.disposalSteps.size)
    }

    @Test
    fun profileHandleEnforces14DayCooldown() {
        val now = 1_800_000_000_000L
        val fiveDaysAgo = now - (5L * 24L * 60L * 60L * 1000L)
        val fifteenDaysAgo = now - (15L * 24L * 60L * 60L * 1000L)

        val locked = ConsumerProfile.empty().copy(handleCustomized = true, handleUpdatedAtEpochMs = fiveDaysAgo)
        assertFalse(locked.canEditHandle(now))
        assertEquals(9, locked.daysUntilHandleEditable(now))

        val unlocked = ConsumerProfile.empty().copy(handleCustomized = true, handleUpdatedAtEpochMs = fifteenDaysAgo)
        assertTrue(unlocked.canEditHandle(now))
        assertEquals(0, unlocked.daysUntilHandleEditable(now))

        val newSignup = ConsumerProfile.empty().copy(handleCustomized = false, handleUpdatedAtEpochMs = now)
        assertTrue(newSignup.canEditHandle(now))
    }

    @Test
    fun authSessionBundleAndStartupAuthStateExposeExpectedStates() {
        val bundle = com.greenloop.data.remote.AuthSessionBundle(
            accessToken = "access-jwt",
            refreshToken = "refresh-tok",
            userId = "user-123"
        )
        assertEquals("access-jwt", bundle.accessToken)
        assertEquals("refresh-tok", bundle.refreshToken)
        assertEquals("user-123", bundle.userId)

        assertEquals(3, com.greenloop.viewmodel.StartupAuthState.values().size)
        assertTrue(com.greenloop.viewmodel.StartupAuthState.values().contains(com.greenloop.viewmodel.StartupAuthState.CHECKING))
        assertTrue(com.greenloop.viewmodel.StartupAuthState.values().contains(com.greenloop.viewmodel.StartupAuthState.AUTHENTICATED))
        assertTrue(com.greenloop.viewmodel.StartupAuthState.values().contains(com.greenloop.viewmodel.StartupAuthState.UNAUTHENTICATED))
    }
}
