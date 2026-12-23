package pl.krs.visuals.music;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WordTimesTest {
    private static String song(String head) {
        return head + "<tt xmlns:ttm='urn:x'><body dur='0:20'><div>"
                + "<p begin='1' end='3'><span begin='1.0' end='1.5'>klocek</span> <span begin='2.0' end='3.0'>spada</span></p>"
                + "<p begin='4' end='6'><span begin='4.0' end='5.0'>dru</span><span begin='5.0' end='6.0'>gi</span></p>"
                + "<p begin='7' end='8'><span begin='7' end='8'>trzeci</span></p></div></body></tt>";
    }

    @Test
    void readsWordsWithTimes() throws Exception {
        List<Lyrics.Line> l = WordTimes.read(song(""), 20).stream().filter(x -> !x.text().isEmpty()).toList();
        assertEquals(List.of("klocek spada", "drugi", "trzeci"), l.stream().map(Lyrics.Line::text).toList());
        assertEquals(1.0, l.getFirst().time(), 1e-9);
        assertArrayEquals(new double[]{0, 1, 2}, l.getFirst().words(), 1e-9);
    }

    @Test
    void refusesAnotherLengthOfTheSong() throws Exception { assertTrue(WordTimes.read(song(""), 5).isEmpty()); }

    @Test
    void neverOpensOutsideEntities() {
        assertThrows(Exception.class, () -> WordTimes.read(song("<!DOCTYPE tt [<!ENTITY x SYSTEM 'file:///etc/passwd'>]>"), 20));
    }
}
