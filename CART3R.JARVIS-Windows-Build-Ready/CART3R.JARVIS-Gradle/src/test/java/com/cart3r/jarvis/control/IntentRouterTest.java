package com.cart3r.jarvis.control;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntentRouterTest {

    private final IntentRouter router = new IntentRouter();

    @Test
    void allowListedAppNeedsApproval() {
        Intent.Action intent = assertInstanceOf(Intent.Action.class, router.route("Open Notepad"));
        assertEquals(PcAction.Type.OPEN_APP, intent.action().type());
        assertEquals("notepad.exe", intent.action().target());
        assertTrue(intent.action().needsApproval());
    }

    @Test
    void timeIsReadOnlyAndNeedsNoApproval() {
        Intent.Action intent = assertInstanceOf(Intent.Action.class, router.route("what's the time"));
        assertEquals(PcAction.Type.TELL_TIME, intent.action().type());
        assertFalse(intent.action().needsApproval());
    }

    @Test
    void systemStatusIsReadOnlyAndNeedsNoApproval() {
        for (String phrase : new String[] {"system status", "How's the system", "give me a status report"}) {
            Intent.Action intent = assertInstanceOf(Intent.Action.class, router.route(phrase), phrase);
            assertEquals(PcAction.Type.SYSTEM_STATUS, intent.action().type());
            assertFalse(intent.action().needsApproval());
        }
    }

    @Test
    void spokenWebsiteBecomesHttpsUrl() {
        Intent.Action intent = assertInstanceOf(Intent.Action.class, router.route("open example dot com"));
        assertEquals(PcAction.Type.OPEN_URL, intent.action().type());
        assertEquals("https://example.com", intent.action().target());
        assertTrue(intent.action().needsApproval());
    }

    @Test
    void unknownAppsAndExecutableNamesAreRefused() {
        assertInstanceOf(Intent.Refused.class, router.route("open powershell"));
        assertInstanceOf(Intent.Refused.class, router.route("open notepad.exe"));
        assertInstanceOf(Intent.Refused.class, router.route("open payload.bat"));
    }

    @Test
    void ordinaryQuestionsGoToTheAi() {
        Intent.Chat intent = assertInstanceOf(Intent.Chat.class, router.route("Tell me a joke"));
        assertEquals("Tell me a joke", intent.text());
    }
}
