package dev.toka.signs;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class ManageWindowTest {
    private static SignRegistry.SignRecord sign(int id, int x, String world, String type, String code) {
        return new SignRegistry.SignRecord(id, x, 64, 0, world, type, code, null, -1);
    }

    @Test public void nearestFirstThenFiltered() {
        var all = List.of(sign(1, 500, "a", "buy", "A1001"), sign(2, 5, "a", "sell", "A1001"), sign(3, 0, "b", "buy", "B2"));
        assertEquals(List.of(2, 1, 3), ids(ManageWindow.select(all, ManageWindow.Filter.ALL, "a", 0, 0)));
        assertEquals(List.of(1), ids(ManageWindow.select(all, new ManageWindow.Filter("buy", "a", ""), "a", 0, 0)));
        assertEquals(List.of(3), ids(ManageWindow.select(all, new ManageWindow.Filter("", "", "b2"), "a", 0, 0)));
        assertEquals(List.of(2), ids(ManageWindow.select(all, new ManageWindow.Filter("", "", "2"), "z", 0, 0)).stream().filter(i -> i == 2).toList());
    }

    private static List<Integer> ids(List<SignRegistry.SignRecord> found) {
        return found.stream().map(SignRegistry.SignRecord::id).toList();
    }
}
