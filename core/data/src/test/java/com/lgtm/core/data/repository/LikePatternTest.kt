package com.lgtm.core.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class LikePatternTest {
    @Test
    fun wrapsPlainText() {
        assertEquals("%Bandung%", likePattern("Bandung"))
    }

    @Test
    fun escapesWildcards() {
        assertEquals("%100^%^_done^%%", likePattern("100%_done%"))
    }

    @Test
    fun escapesTheEscapeCharacter() {
        assertEquals("%a^^b%", likePattern("a^b"))
    }
}
