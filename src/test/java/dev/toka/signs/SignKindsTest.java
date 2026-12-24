package dev.toka.signs;

import static org.junit.Assert.*;

import cn.nukkit.plugin.Plugin;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class SignKindsTest {
    private final Plugin train = plugin(), shop = plugin();
    private Path file;

    private static Plugin plugin() {
        return (Plugin) Proxy.newProxyInstance(Plugin.class.getClassLoader(), new Class<?>[]{Plugin.class}, (p, m, a) -> null);
    }

    @Before public void folder() throws IOException { file = Files.createTempDirectory("sign-kinds").resolve("types.yml"); }

    @After public void forget() { SignTypeSelector.forget(); }

    @Test public void aKeywordKeepsItsTypeAcrossRestarts() throws IOException {
        var first = new SignKinds(file);
        assertEquals(100, first.add(shop, "stall", "Stall", "", Set.of()).type());
        assertEquals(101, first.add(train, "train", "Train", "", Set.of()).type());
        SignTypeSelector.forget();
        // The other order, and one plugin missing.
        var second = new SignKinds(file);
        assertEquals(101, second.add(train, "train", "Train", "", Set.of()).type());
        assertNull(second.get(100));
        assertEquals("stall", SignTypeSelector.NAMES.get(100));
    }

    @Test public void idsOfPlacedSignsAreNotGivenAway() throws IOException {
        assertEquals(102, new SignKinds(file).add(train, "train", "Train", "", Set.of(51, 100, 101)).type());
    }

    @Test public void theWordWorksWhereBuiltInOnesDo() throws IOException {
        var kinds = new SignKinds(file);
        var kind = kinds.add(train, "train", "Train", "", Set.of());
        int type = kind.type();
        assertEquals(Integer.valueOf(type), SignTypeSelector.parse("TRAIN"));
        assertEquals(Integer.valueOf(type), SignTypeSelector.parse(String.valueOf(type)));
        assertEquals(Integer.valueOf(type), SignTypeSelector.added("Train"));
        assertNull(SignTypeSelector.added("cart"));
        assertEquals("train", SignMaintenance.flashLayout(new SignRegistry.SignRecord(1, 0, 0, 0, "w", type, "a,b", null, -1))[0]);
        assertEquals(List.of(kind), kinds.owned(train));
        kinds.remove(kind);
        assertEquals(List.of(), kinds.all());
        assertEquals("train", SignTypeSelector.NAMES.get(type));
    }

    @Test public void wordsInUseAreRefused() throws IOException {
        var kinds = new SignKinds(file);
        for (String word : new String[]{"cart", "buy", "b", "all", "Train", "9", "列車", null})
            assertThrows(IllegalArgumentException.class, () -> kinds.add(train, word, "x", "", Set.of()));
        kinds.add(train, "train", "Train", "", Set.of());
        assertThrows(IllegalStateException.class, () -> kinds.add(shop, "train", "Other", "", Set.of()));
        assertEquals("New", kinds.add(train, "train", "New", "", Set.of()).name());
    }

    @Test public void aDamagedFileIsNotReplaced() throws IOException {
        Files.writeString(file, "train 100\n");
        assertThrows(IOException.class, () -> new SignKinds(file));
        assertEquals("train 100\n", Files.readString(file));
    }
}
