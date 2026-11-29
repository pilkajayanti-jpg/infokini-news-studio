package id.infokini.news.v2

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorialAiClientValidationTest {
    @Test fun acceptsOnlyHttpsBackendEndpoints() {
        assertTrue(isSecureEditorialBackendUrl("https://infokini.example.workers.dev"))
        assertFalse(isSecureEditorialBackendUrl("http://infokini.example.workers.dev"))
        assertFalse(isSecureEditorialBackendUrl("file:///tmp/backend"))
        assertFalse(isSecureEditorialBackendUrl("not a URL"))
    }
}
