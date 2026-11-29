package dev.toka.signs;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Set;
import org.junit.Test;

public class GuideWindowTest {
    @Test public void pagesFollowPermissions() {
        assertEquals(List.of("use"), GuideWindow.sections(operation -> false, false));
        assertEquals(List.of("use", "create", "marquee"), GuideWindow.sections(Set.of("set", "boards")::contains, true));
        assertEquals(List.of("use", "text", "manage"), GuideWindow.sections(Set.of("copy", "set", "manage")::contains, false));
    }
}
