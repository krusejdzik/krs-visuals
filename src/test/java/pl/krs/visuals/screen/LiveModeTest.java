package pl.krs.visuals.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveModeTest {
    @Test
    void commandsWithAPasswordAreKnown() {
        for (String s : new String[]{"/login abc", "/LOGIN abc", "/login\tpróba", "/register a a", "/reg a", "/l abc", "/authme:login abc", " /login abc"}) assertTrue(LiveMode.secret(s), s);
        for (String s : new String[]{"/login", "/msg Ala login", "login abc", "/list", "/tp 1 2 3", ""}) assertFalse(LiveMode.secret(s), s);
    }

    @Test
    void onlyThePasswordTurnsIntoDots() {
        assertEquals("/login ••••••", LiveMode.dots("/login abc123", "/login abc123", 0));
        assertEquals("/register •••• ••••", LiveMode.dots("/register qwer qwer", "/register qwer qwer", 0));
        // the field shows a piece of a long text
        assertEquals("in ••", LiveMode.dots("/login abc123", "in ab", 4));
        assertEquals("•••", LiveMode.dots("/login abc123", "123", 10));
    }

    @Test
    void anAnswerThatRepeatsThePasswordIsNoticed() {
        char[] sent = "test456   tajne123".toCharArray();
        assertTrue(LiveMode.repeats("...gin tajne123<--[TUTAJ]", sent));
        assertTrue(LiveMode.repeats("Złe hasło: tajne123", sent));
        assertTrue(LiveMode.repeats("test456!", sent));
        assertFalse(LiveMode.repeats("Zalogowano pomyślnie", sent));
    }
}
