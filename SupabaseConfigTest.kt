package com.example

import com.example.data.supabase.SupabaseConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SupabaseConfigTest {

    private fun fakeJwt(role: String): String {
        val header = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"alg":"HS256","typ":"JWT"}""".toByteArray())
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("""{"role":"$role","iss":"supabase"}""".toByteArray())
        return "$header.$payload.signature"
    }

    @Test
    fun `rejects placeholder and non-https urls`() {
        assertFalse(SupabaseConfig.isConfigured("OPTIONAL_SUPABASE_URL", "OPTIONAL_SUPABASE_ANON_KEY"))
        assertFalse(SupabaseConfig.isConfigured("http://example.supabase.co", fakeJwt("anon")))
        assertEquals("", SupabaseConfig.realtimeWebSocketUrl("http://example.supabase.co"))
    }

    @Test
    fun `blocks privileged service_role keys on frontend`() {
        val serviceRoleJwt = fakeJwt("service_role")
        assertTrue(SupabaseConfig.isServiceRoleKey(serviceRoleJwt))
        assertTrue(SupabaseConfig.isServiceRoleKey("sb_secret_example123"))
        assertFalse(SupabaseConfig.isConfigured("https://demo.supabase.co", serviceRoleJwt))
        assertFalse(SupabaseConfig.isConfigured("https://demo.supabase.co", "sb_secret_example123"))
    }

    @Test
    fun `accepts https url with publishable anon key`() {
        val anonJwt = fakeJwt("anon")
        assertFalse(SupabaseConfig.isServiceRoleKey(anonJwt))
        assertTrue(SupabaseConfig.isConfigured("https://demo.supabase.co/", anonJwt))
        assertEquals(
            "wss://demo.supabase.co/realtime/v1/websocket",
            SupabaseConfig.realtimeWebSocketUrl("https://demo.supabase.co/")
        )
    }
}
