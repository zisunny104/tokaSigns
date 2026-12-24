package dev.toka.signs;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import dev.toka.storage.DocumentStore;
import dev.toka.storage.StoreConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * The one-off change of the registry from numbered types (schema 1) to type words (schema 2). The old registry and
 * types.yml are kept under before-conversion/. Remove this class once every server has started once with it.
 */
final class Conversion {
    private static final Map<Integer, String> NUMBERS = Map.ofEntries(Map.entry(10, "tpr"), Map.entry(11, "tpp"), Map.entry(12, "tpl"),
            Map.entry(13, "tps"), Map.entry(21, "pay"), Map.entry(31, "buy"), Map.entry(32, "sell"), Map.entry(33, "item"),
            Map.entry(41, "status"), Map.entry(42, "scroll"), Map.entry(51, "cart"), Map.entry(61, "household"));

    /** The lift signs of the plugin the server no longer has (lemonElevator); their records go. */
    private static final int LIFT = 54;

    private Conversion() {}

    /** @return how many signs were converted, or -1 when there is nothing to convert */
    static int run(StoreConfig config, Path folder) throws IOException {
        try (DocumentStore store = DocumentStore.open(config)) {
            var found = store.load("registry");
            if (found.isEmpty() || found.get().get("schema").getAsInt() != 1) return -1;
            Path kept = Files.createDirectories(folder.resolve("before-conversion"));
            Files.writeString(kept.resolve("registry.json"), new GsonBuilder().create().toJson(found.get()), StandardCharsets.UTF_8);
            var numbers = new HashMap<>(NUMBERS);
            Path types = folder.resolve("types.yml");
            if (Files.exists(types)) {
                for (String line : Files.readAllLines(types)) {
                    String[] part = line.split(":");
                    if (!line.startsWith("#") && part.length == 2) numbers.put(Integer.parseInt(part[1].strip()), part[0].strip());
                }
            }
            JsonObject next = convert(found.get(), numbers);
            store.save("registry", next);
            if (!store.load("registry").orElseThrow().equals(next)) throw new IOException("Registry readback mismatch");
            if (Files.exists(types)) Files.move(types, kept.resolve("types.yml"));
            return next.getAsJsonArray("records").size();
        }
    }

    static JsonObject convert(JsonObject old, Map<Integer, String> numbers) {
        JsonObject next = old.deepCopy();
        next.addProperty("schema", 2);
        var records = next.getAsJsonArray("records");
        for (int i = records.size() - 1; i >= 0; i--)
            if (records.get(i).getAsJsonObject().get("type").getAsBigDecimal().intValueExact() == LIFT) records.remove(i);
        for (var element : records) {
            var row = element.getAsJsonObject();
            int number = row.get("type").getAsBigDecimal().intValueExact();
            // A number nothing is known about stays recognisable.
            row.addProperty("type", numbers.getOrDefault(number, "type" + number));
        }
        return next;
    }
}
