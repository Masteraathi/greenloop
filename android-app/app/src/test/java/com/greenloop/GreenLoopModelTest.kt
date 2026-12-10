package com.greenloop

import com.greenloop.data.model.EventDto
import com.greenloop.data.model.PostDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class GreenLoopModelTest {
    @Test
    fun postDefaultsDoNotGrantVerifiedBadgeWithoutLinkedEvent() {
        val plainPost = PostDto(
            id = "p1",
            author_id = "u1",
            author_handle = "ravi",
            author_name = "Ravi",
            text = "Plain text post",
        )
        assertFalse(plainPost.verified_badge)
    }

    @Test
    fun eventDtoPreservesBackendCo2eWithoutLocalRecalculation() {
        val ev = EventDto(
            id = "e1",
            product_id = "prod1",
            action_type = "repair",
            status = "verified",
            verification_tier = 2,
            co2e_kg = 14.8,
            points_awarded = 38,
        )
        assertEquals(14.8, ev.co2e_kg, 0.0001)
        assertEquals(38, ev.points_awarded)
    }
}
