package dev.toka.signs;

import static org.junit.Assert.*;

import com.google.gson.JsonParser;
import dev.toka.storage.*;
import java.nio.file.*;
import org.junit.Test;

public class ConversionTest {
    private static String row(int id, int type) {
        return "{\"id\":" + id + ",\"x\":" + id + ",\"y\":64,\"z\":0,\"level\":\"w\",\"type\":" + type + ",\"code\":\"a\",\"info\":null,\"ticks\":-1}";
    }

    @Test public void numbersBecomeWordsOnce() throws Exception {
        for (Backend backend : Backend.values()) {
            var folder = Files.createTempDirectory("signs-convert-");
            var config = new StoreConfig(backend, folder.resolve("storage"), 1);
            try (var store = DocumentStore.open(config)) {
                store.save("registry", JsonParser.parseString("{\"schema\":1,\"records\":[" + row(1, 31) + "," + row(2, 100) + "," + row(3, 54) + "," + row(4, 77) + "]}").getAsJsonObject());
            }
            Files.writeString(folder.resolve("types.yml"), "# ids\ntrain: 100\n");
            assertEquals(3, Conversion.run(config, folder));
            assertEquals(-1, Conversion.run(config, folder));
            try (var signs = new SignRegistry(config)) {
                assertEquals("buy", signs.byId(1).orElseThrow().type());
                assertEquals("train", signs.byId(2).orElseThrow().type());
                assertTrue(signs.byId(3).isEmpty());
                assertEquals("type77", signs.byId(4).orElseThrow().type());
            }
            assertTrue(Files.readString(folder.resolve("before-conversion/registry.json")).contains("\"schema\":1"));
            assertTrue(Files.exists(folder.resolve("before-conversion/types.yml")));
            assertFalse(Files.exists(folder.resolve("types.yml")));
        }
    }
}
