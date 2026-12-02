package com.cart3r.jarvis.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GreetingTest {

    @Test
    void greetingFollowsTheTimeOfDay() {
        assertEquals("Good morning, sir. All systems are online.", Greeting.forHour(8, "sir"));
        assertEquals("Good afternoon, sir. All systems are online.", Greeting.forHour(14, "sir"));
        assertEquals("Good evening, sir. All systems are online.", Greeting.forHour(22, "sir"));
        assertEquals("Good evening, ma'am. All systems are online.", Greeting.forHour(3, "ma'am"));
    }
}
