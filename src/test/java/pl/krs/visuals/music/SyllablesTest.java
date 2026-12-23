package pl.krs.visuals.music;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pl.krs.visuals.music.Syllables.Tongue;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SyllablesTest {
    @Test
    void cutsPolishWords() {
        assertEquals(List.of("ma", "ma"), Syllables.split("mama", Tongue.POLISH));
        assertEquals(1, Syllables.split("nie", Tongue.POLISH).size(), "i before a vowel only softens");
        assertEquals(1, Syllables.split("kot", Tongue.POLISH).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"szczęście", "wiolonczela", "Hej!", "(yeah)", "auto", "123", "źdźbło"})
    void losesNoLetters(String word) {
        for (Tongue t : Tongue.values()) assertEquals(word, String.join("", Syllables.split(word, t)));
    }

    @Test
    void knowsSpelledWords() {
        assertTrue(Syllables.spelled("M-A-T-A", false));
        assertTrue(Syllables.spelled("CK", false));
        assertFalse(Syllables.spelled("nie", false));
        assertFalse(Syllables.spelled("NATO", false), "read as a word");
        assertEquals(List.of("M", "A", "T", "A"), Syllables.letters("M-A-T-A"));
    }
}
