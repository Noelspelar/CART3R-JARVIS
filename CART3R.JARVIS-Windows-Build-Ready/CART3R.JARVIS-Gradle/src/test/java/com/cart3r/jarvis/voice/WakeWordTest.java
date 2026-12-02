package com.cart3r.jarvis.voice;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WakeWordTest {

    @Test
    void bareWakePhraseGivesEmptyCommand() {
        assertEquals(Optional.of(""), WakeWord.extractCommand("hey jarvis"));
    }

    @Test
    void commandAfterWakePhraseIsReturned() {
        assertEquals(Optional.of("open notepad"), WakeWord.extractCommand("Hey, JARVIS open notepad"));
    }

    @Test
    void speechWithoutWakePhraseIsIgnored() {
        assertEquals(Optional.empty(), WakeWord.extractCommand("open notepad please"));
        assertEquals(Optional.empty(), WakeWord.extractCommand(null));
    }
}
