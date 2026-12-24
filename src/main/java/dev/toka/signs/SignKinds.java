package dev.toka.signs;

import cn.nukkit.plugin.Plugin;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * The sign types other plugins add. Placed signs are registered under the type word, so they find their type again after a
 * restart; while the plugin is away they stay as they are and do nothing.
 */
final class SignKinds {
    private static final Pattern TYPE = Pattern.compile("[a-z][a-z0-9_]{1,15}");
    private static final Pattern ALIAS = Pattern.compile("[a-z][a-z0-9_]{0,15}");

    record Kind(Plugin owner, String type, String name, String guide) {}

    private final Map<String, Kind> kinds = new TreeMap<>();

    /** Adds a type, or gives one the same plugin added new texts. */
    Kind add(Plugin owner, String type, String name, String guide, String... aliases) {
        if (owner == null || name == null || name.isBlank() || guide == null) throw new IllegalArgumentException("owner, name and guide are needed");
        if (type == null || !TYPE.matcher(type).matches()) throw new IllegalArgumentException("Keyword not available: " + type);
        Kind now = kinds.get(type);
        if (now != null && now.owner() != owner) throw new IllegalStateException("Keyword already registered: " + type);
        var words = new ArrayList<>(List.of(aliases));
        words.add(type);
        for (String word : words) {
            if (word == null || !ALIAS.matcher(word).matches() || SignTypeSelector.builtIn(word)
                    || SignTypeSelector.word(word) != null && !SignTypeSelector.word(word).equals(type))
                throw new IllegalArgumentException("Keyword not available: " + word);
        }
        words.forEach(word -> SignTypeSelector.learn(word, type));
        Kind kind = new Kind(owner, type, name, guide);
        kinds.put(type, kind);
        return kind;
    }

    Kind get(String type) { return kinds.get(type); }

    List<Kind> all() { return List.copyOf(kinds.values()); }

    List<Kind> owned(Plugin owner) { return kinds.values().stream().filter(kind -> kind.owner() == owner).toList(); }

    /** The plugin is gone; its words stay known until the next start. */
    void remove(Kind kind) { kinds.remove(kind.type(), kind); }
}
