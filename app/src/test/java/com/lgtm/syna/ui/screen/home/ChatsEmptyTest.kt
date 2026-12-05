package com.lgtm.syna.ui.screen.home

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatsEmptyTest {

    @Test
    fun zeroContactsIsFirstRunEvenWhenTheFilterWouldMatchNothing() {
        assertEquals(ChatsEmpty.FirstRun, chatsEmpty(friendCount = 0, visibleCount = 0))
    }

    @Test
    fun contactsWithNoFilterMatchesUseTheFilteredState() {
        assertEquals(ChatsEmpty.Filtered, chatsEmpty(friendCount = 3, visibleCount = 0))
    }

    @Test
    fun visibleContactsUseNoEmptyState() {
        assertEquals(ChatsEmpty.None, chatsEmpty(friendCount = 3, visibleCount = 2))
    }
}
