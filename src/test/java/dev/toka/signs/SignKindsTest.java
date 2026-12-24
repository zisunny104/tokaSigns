package dev.toka.signs;

import static org.junit.Assert.*;

import cn.nukkit.plugin.Plugin;
import java.lang.reflect.Proxy;
import java.util.List;
import org.junit.After;
import org.junit.Test;

public class SignKindsTest {
    private final Plugin train = plugin(), shop = plugin();

    private static Plugin plugin() {
        return (Plugin) Proxy.newProxyInstance(Plugin.class.getClassLoader(), new Class<?>[]{Plugin.class}, (p, m, a) -> null);
    }

    @After public void forget() { SignTypeSelector.forget(); }

    @Test public void theWordAndItsAliasesStandForTheType() {
        var kinds = new SignKinds();
        var kind = kinds.add(shop, "buy", "Buy", "", "b");
        assertEquals("buy", SignTypeSelector.word("B"));
        assertEquals("buy", SignTypeSelector.parse("BUY"));
        assertTrue(SignTypeSelector.types().contains("buy"));
        assertFalse(SignTypeSelector.types().contains("b"));
        assertEquals("buy", SignMaintenance.flashLayout(new SignRegistry.SignRecord(1, 0, 0, 0, "w", "buy", "glass", null, -1))[0]);
        assertEquals(List.of(kind), kinds.owned(shop));
        kinds.remove(kind);
        assertEquals(List.of(), kinds.all());
        assertEquals("buy", SignTypeSelector.word("buy"));
    }

    @Test public void wordsInUseAreRefused() {
        var kinds = new SignKinds();
        for (String word : new String[]{"status", "scroll", "all", "Train", "9", "x", "列車", null})
            assertThrows(IllegalArgumentException.class, () -> kinds.add(train, word, "x", ""));
        kinds.add(shop, "buy", "Buy", "", "b");
        assertThrows(IllegalArgumentException.class, () -> kinds.add(train, "train", "x", "", "b"));
        assertThrows(IllegalStateException.class, () -> kinds.add(train, "buy", "Other", ""));
        assertEquals("New", kinds.add(shop, "buy", "New", "", "b").name());
    }
}
