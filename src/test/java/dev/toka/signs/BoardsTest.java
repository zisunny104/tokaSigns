package dev.toka.signs;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalTime;
import java.util.List;
import org.junit.Test;

public class BoardsTest {
    @Test public void hoursMayWrapOverMidnight() {
        var night = new Boards.Board(List.of(), "22:00", "6:00");
        assertTrue(night.shownAt(LocalTime.of(23, 0)));
        assertTrue(night.shownAt(LocalTime.of(5, 59)));
        assertFalse(night.shownAt(LocalTime.of(6, 0)));
        assertTrue(new Boards.Board(List.of(), "", "").shownAt(LocalTime.NOON));
        assertFalse(Boards.validName("a.b"));
        assertTrue(Boards.validName("公告_1"));
    }
}
