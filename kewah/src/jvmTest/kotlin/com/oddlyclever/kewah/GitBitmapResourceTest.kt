package com.oddlyclever.kewah

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertNotNull

/** The git fixture file in the test resources and the copy embedded in [GitBitmapFixture] are the same bytes. */
class GitBitmapResourceTest {
    @Test
    fun resourceMatchesTheEmbeddedBytes() {
        val resource = assertNotNull(javaClass.getResourceAsStream("/git/pack.bitmap"), "fixture resource").use {
            it.readBytes()
        }
        assertContentEquals(resource, GitBitmapFixture.bytes)
    }
}
