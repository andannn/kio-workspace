package kio.auth.sdk

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AuthSdkTest {

    @Test
    fun parseValidSessionResponse() {
        val raw = "HTTP/1.1 200 OK\r\nContent-Type: application/x-www-form-urlencoded\r\n\r\nuserId=42&username=alice"
        assertEquals(AuthUser(42L, "alice"), parseSessionResponse(raw))
    }

    @Test
    fun parseUnauthorizedResponseReturnsNull() {
        val raw = "HTTP/1.1 401 Unauthorized\r\n\r\n"
        assertNull(parseSessionResponse(raw))
    }
}
