package app.tarodive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoReplyTest {
    @Test fun fixedMessage() {
        assertEquals(AutoReplyRequest("أحمد", "تابع"), AutoReplyCommand.parse("عندما يرد أحمد أرسل له تابع"))
        assertEquals(AutoReplyRequest("Ahmed", "continue"), AutoReplyCommand.parse("When Ahmed replies, send him continue"))
    }

    @Test fun modelWritesTheReplies() {
        assertEquals(AutoReplyRequest("أحمد", null), AutoReplyCommand.parse("عندما يرد علي أحمد تكلم معه بنفسك"))
        assertEquals(AutoReplyRequest("سارة", null), AutoReplyCommand.parse("رد على سارة بنفسك"))
        assertEquals(AutoReplyRequest("Sara Ali", null), AutoReplyCommand.parse("reply to Sara Ali yourself"))
        assertTrue(AutoReplyCommand.isPronoun(AutoReplyCommand.parse("عندما يرد على هذا الشخص تكلم معه بنفسك")!!.name))
    }

    @Test fun ordinaryRequestsAreNotTaken() {
        assertNull(AutoReplyCommand.parse("أرسل لأحمد تابع"))
        assertNull(AutoReplyCommand.parse("reply to Ahmed that I am late"))
    }

    @Test fun nameMatchesWholeWordsOnly() {
        assertTrue(AutoReplyCommand.matches("احمد", "أحمد علي"))
        assertFalse(AutoReplyCommand.matches("علي", "عليان"))
    }
}
