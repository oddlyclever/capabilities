package com.oddlyclever.media.image

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pins how a location becomes a local path on the targets that open files themselves, Linux and Windows: a path is
 * kept as it is, a `file://` URI loses its scheme and its percent-escapes, and a Windows drive loses the URI's slash.
 */
class LocalPathTest {

    @Test
    fun aPathIsKeptAsItIs() {
        assertEquals("/data/photos/photo 1.jpg", localPathOf("/data/photos/photo 1.jpg"))
        assertEquals("C:\\photos\\a.jpg", localPathOf("C:\\photos\\a.jpg"))
    }

    @Test
    fun aFileUriBecomesItsPath() {
        assertEquals("/data/photos/photo 1.jpg", localPathOf("file:///data/photos/photo%201.jpg"))
        assertEquals("/data/photos/b.jpg", localPathOf("file:/data/photos/b.jpg"))
        assertEquals("/data/photos/b.jpg", localPathOf("file://localhost/data/photos/b.jpg"))
    }

    @Test
    fun aWindowsDriveLosesTheUrisSlash() {
        assertEquals("C:/photos/a.jpg", localPathOf("file:///C:/photos/a.jpg"))
    }

    @Test
    fun escapesDecodeAsUtf8() {
        assertEquals("/tmp/café.jpg", localPathOf("file:///tmp/caf%C3%A9.jpg"))
        assertEquals("/tmp/100%.jpg", localPathOf("file:///tmp/100%.jpg"), "a lone percent sign is kept")
    }
}
