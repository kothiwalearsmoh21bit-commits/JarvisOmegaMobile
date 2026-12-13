package com.brahma.omega

import com.brahma.omega.actions.LocalCommandParser
import org.junit.Assert.*
import org.junit.Test

class LocalCommandParserTest {
    @Test fun parsesExplicitOpenAppCommand() {
        assertEquals("YouTube", LocalCommandParser.parseOpenApp("open app YouTube"))
    }
    @Test fun acceptsPleasePrefixAndWhitespace() {
        assertEquals("Settings", LocalCommandParser.parseOpenApp(" Please open app   Settings  "))
    }
    @Test fun ignoresOrdinaryConversation() {
        assertNull(LocalCommandParser.parseOpenApp("Can you tell me how to open YouTube?"))
    }
    @Test fun ignoresOtherActionPhrases() {
        assertNull(LocalCommandParser.parseOpenApp("send a WhatsApp message"))
    }
    @Test fun rejectsEmptyOrOverlongTarget() {
        assertNull(LocalCommandParser.parseOpenApp("open app   "))
        assertNull(LocalCommandParser.parseOpenApp("open app " + "x".repeat(81)))
    }
}
