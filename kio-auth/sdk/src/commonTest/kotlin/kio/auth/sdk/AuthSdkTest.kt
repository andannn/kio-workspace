package kio.auth.sdk

import io.ktor.http.Headers
import io.ktor.http.HttpMethod
import kio.async.AsyncRawSource
import kio.async.buffered
import kio.async.emptyAsyncRawSource
import kio.async.inMemoryAsyncBuffer
import kio.http.client.HttpClientConnection
import kio.http.client.HttpClientResponse
import kotlinx.io.Buffer
import kotlinx.io.writeString
import kotlinx.serialization.SerializationException
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class AuthSdkTest {

    @Test
    fun returnsUserWhenSessionIsValid() = runSuspend {
        val client = AuthClient {
            fakeConnection { uri ->
                when (uri.substringAfter("id=")) {
                    "no-nick" -> response(200, """{"userId":42,"username":"alice"}""")
                    else -> response(200, """{"userId":42,"username":"alice","nickname":"Alice"}""")
                }
            }
        }

        assertEquals(AuthUser(42L, "alice"), client.getSessionUser("no-nick"))
        assertEquals(AuthUser(42L, "alice", "Alice"), client.getSessionUser("with-nick"))
    }

    @Test
    fun returnsNullWhenUnauthorizedOrBlank() = runSuspend {
        val client = AuthClient {
            fakeConnection { response(401) }
        }

        assertNull(client.getSessionUser(""))
        assertNull(client.getSessionUser("invalid"))
    }

    @Test
    fun throwsWhenOkBodyIsInvalidJson() = runSuspend {
        val client = AuthClient {
            fakeConnection { response(200, "not-json") }
        }

        assertFailsWith<SerializationException> {
            client.getSessionUser("s1")
        }
    }

    private fun fakeConnection(onGet: (uri: String) -> HttpClientResponse) = object : HttpClientConnection {
        private var usable = true

        override fun isUsable(): Boolean = usable

        override suspend fun request(
            method: HttpMethod,
            uri: String,
            headers: Headers,
            body: AsyncRawSource?,
            contentLength: Long?,
        ): HttpClientResponse = onGet(uri)

        override suspend fun close() {
            usable = false
        }
    }

    private fun response(status: Int, body: String = ""): HttpClientResponse {
        val source = if (body.isEmpty()) {
            emptyAsyncRawSource().buffered()
        } else {
            (Buffer().apply { writeString(body) }.inMemoryAsyncBuffer() as AsyncRawSource).buffered()
        }
        return HttpClientResponse(status = status, statusText = "", headers = Headers.Empty, body = source)
    }

    private fun runSuspend(block: suspend () -> Unit) {
        var result: Result<Unit>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        result!!.getOrThrow()
    }
}
