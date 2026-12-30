package com.veloce.browser.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncManagerTest {

    @Test
    fun `docIdFor produces stable 32-char hex ids`() {
        val a = CloudSyncManager.docIdFor("https://mozilla.org")
        val b = CloudSyncManager.docIdFor("https://mozilla.org")
        val c = CloudSyncManager.docIdFor("https://github.com")
        assertEquals(32, a.length)
        assertEquals(a, b)
        assertNotEquals(a, c)
    }

    @Test
    fun `isSyncableHttpUrl accepts only valid http and https urls`() {
        assertTrue(CloudSyncManager.isSyncableHttpUrl("https://es.wikipedia.org"))
        assertTrue(CloudSyncManager.isSyncableHttpUrl("http://example.com"))
        assertFalse(CloudSyncManager.isSyncableHttpUrl("veloce://home"))
        assertFalse(CloudSyncManager.isSyncableHttpUrl("about:blank"))
        assertFalse(CloudSyncManager.isSyncableHttpUrl("javascript:alert(1)"))
    }
}
