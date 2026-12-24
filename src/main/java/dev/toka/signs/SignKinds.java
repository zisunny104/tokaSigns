package dev.toka.signs;

import cn.nukkit.plugin.Plugin;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * The sign kinds other plugins add. A keyword gets a type ID once and keeps it in types.yml for good, so signs already
 * placed find their kind again after a restart; while the plugin is away they stay as they are and do nothing.
 */
final class SignKinds {
    /** Built-in types have the IDs below. */
    static final int FIRST = 100;
    private static final Pattern KEYWORD = Pattern.compile("[a-z][a-z0-9_]{1,15}");

    record Kind(Plugin owner, int type, String keyword, String name, String guide) {}

    private final Path file;
    private final Map<String, Integer> ids = new TreeMap<>();
    private final Map<Integer, Kind> kinds = new TreeMap<>();

    SignKinds(Path file) throws IOException {
        this.file = file;
        if (Files.exists(file)) {
            for (String line : Files.readAllLines(file)) {
                if (line.isBlank() || line.startsWith("#")) continue;
                String[] part = line.split(":");
                String keyword = part[0].strip();
                if (part.length != 2 || !KEYWORD.matcher(keyword).matches() || !part[1].strip().matches("\\d{1,9}"))
                    throw new IOException("types.yml: " + line);
                int type = Integer.parseInt(part[1].strip());
                if (type < FIRST || ids.containsValue(type) || ids.putIfAbsent(keyword, type) != null) throw new IOException("types.yml: " + line);
            }
        }
        ids.forEach(SignTypeSelector::learn);
    }

    /**
     * Adds a kind, or gives one the same plugin added new texts.
     *
     * @param taken type IDs that placed signs already have, never given to a new keyword
     */
    Kind add(Plugin owner, String keyword, String name, String guide, Set<Integer> taken) {
        if (owner == null || name == null || name.isBlank() || guide == null) throw new IllegalArgumentException("owner, name and guide are needed");
        if (keyword == null || !KEYWORD.matcher(keyword).matches() || SignTypeSelector.builtIn(keyword))
            throw new IllegalArgumentException("Keyword not available: " + keyword);
        Integer type = ids.get(keyword);
        if (type == null) type = allocate(keyword, taken);
        Kind now = kinds.get(type);
        if (now != null && now.owner() != owner) throw new IllegalStateException("Keyword already registered: " + keyword);
        Kind kind = new Kind(owner, type, keyword, name, guide);
        kinds.put(type, kind);
        return kind;
    }

    private int allocate(String keyword, Set<Integer> taken) {
        int type = FIRST;
        while (ids.containsValue(type) || taken.contains(type)) type++;
        var next = new TreeMap<>(ids);
        next.put(keyword, type);
        var text = new StringBuilder("# Type IDs of the sign kinds other plugins added. Do not change them: placed signs refer to them.\n");
        next.forEach((word, id) -> text.append(word).append(": ").append(id).append('\n'));
        try {
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(temp, text);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException error) {
            // An ID that is not written down could mean another kind after a restart.
            throw new IllegalStateException("Cannot save types.yml", error);
        }
        ids.put(keyword, type);
        SignTypeSelector.learn(keyword, type);
        return type;
    }

    Kind get(int type) { return kinds.get(type); }

    List<Kind> all() { return List.copyOf(kinds.values()); }

    List<Kind> owned(Plugin owner) { return kinds.values().stream().filter(kind -> kind.owner() == owner).toList(); }

    /** The plugin is gone; the keyword keeps its ID. */
    void remove(Kind kind) { kinds.remove(kind.type(), kind); }
}
