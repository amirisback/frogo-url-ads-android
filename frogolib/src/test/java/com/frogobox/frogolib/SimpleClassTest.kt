package com.frogobox.frogolib

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class SimpleClassTest {

    @Test
    fun testSimpleClassTag() {
        assertNotNull(SimpleClass.TAG)
        assertEquals("SimpleClass", SimpleClass.TAG)
    }
}
