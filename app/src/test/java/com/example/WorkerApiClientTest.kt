package com.example

import com.example.cloud.WorkerApiClient
import com.example.cloud.WorkerApiException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkerApiClientTest {
    private fun parse(body: String, status: Int = 200) =
        WorkerApiClient.parseSuccessOrThrow(WorkerApiClient.HttpResult(status, body))

    @Test
    fun invalidSuccessCannotBeMistakenForACloudSave() {
        for (body in listOf("", "<html>", "{}", """{"result":null}""", """{"error":{},"result":{}}""")) {
            assertThrows(WorkerApiException::class.java) { parse(body) }
        }
        assertEquals(true, parse("""{"result":{"deleted":true}}""")["deleted"])
        assertEquals("unavailable", assertThrows(WorkerApiException::class.java) { parse("", 503) }.code)
        assertEquals("permission-denied", assertThrows(WorkerApiException::class.java) { parse("", 403) }.code)
        assertEquals("unauthenticated", assertThrows(WorkerApiException::class.java) { parse("", 401) }.code)
    }

    @Test
    fun responseLimitAppliesToBytes() {
        assertThrows(WorkerApiException::class.java) {
            WorkerApiClient.readResponse(ByteArray(512 * 1024 + 1).inputStream())
        }
        assertEquals("×", WorkerApiClient.readResponse("×".byteInputStream()))
    }
}
