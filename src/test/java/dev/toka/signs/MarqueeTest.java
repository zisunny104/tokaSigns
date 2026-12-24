package dev.toka.signs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.Test;

public class MarqueeTest {
    @Test public void neighboursJoinInReadingOrder() {
        var left = new Marquee.Pos(0, 64, 0);
        var one = new Marquee.Pos(1, 64, 0);
        var members = Set.of(left, one, new Marquee.Pos(3, 64, 0));
        assertEquals(List.of(left, one), Marquee.row(one, 3, members::contains));
        assertEquals(List.of(one, left), Marquee.row(one, 2, members::contains));
        assertEquals(List.of(one), Marquee.row(one, 0, members::contains));
    }

    @Test public void shortTextStaysAndLongTextMoves() {
        assertEquals(Marquee.line("hi", 1, 0)[0], Marquee.line("hi", 1, 5)[0]);
        String text = "§aabcdefghijklmnopqrstuvwxyz0123456789";
        String[] first = Marquee.line(text, 2, 0), later = Marquee.line(text, 2, 1);
        assertEquals("§r§aabcdefghijklmno", first[0]);
        assertTrue(first[1].startsWith("§r§apqr"));
        assertNotEquals(first[0], later[0]);
        assertEquals("", Marquee.line("", 3, 7)[1].trim());
    }

    @org.junit.Test public void onlyLongLinesOfOneSignScroll() {
        assertEquals("§e3/20", Marquee.fit("§e3/20", 5));
        String name = "A very long server name indeed";
        assertNotEquals(Marquee.fit(name, 0), Marquee.fit(name, 1));
    }
}
