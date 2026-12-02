package dev.toka.signs;

import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;
import java.io.File;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** The scrolling boards, kept in boards.yml so the window can change them without rewriting config.yml. */
final class Boards {
    private static final Pattern NAME = Pattern.compile("[\\p{IsHan}A-Za-z0-9_-]{1,16}");
    private static final Pattern TIME = Pattern.compile("([01]?\\d|2[0-3]):[0-5]\\d");

    /** from and to are HH:mm of the server clock; both empty means always shown. */
    record Board(List<String> lines, String from, String to) {
        boolean shownAt(LocalTime now) {
            if (!validTime(from) || !validTime(to) || from.isEmpty() || to.isEmpty()) return true;
            LocalTime start = parse(from), end = parse(to);
            if (start.equals(end)) return true;
            return start.isBefore(end) ? !now.isBefore(start) && now.isBefore(end) : !now.isBefore(start) || now.isBefore(end);
        }

        private static LocalTime parse(String time) {
            String[] part = time.split(":");
            return LocalTime.of(Integer.parseInt(part[0]), Integer.parseInt(part[1]));
        }
    }

    static boolean validName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    static boolean validTime(String time) {
        return time.isEmpty() || TIME.matcher(time).matches();
    }

    private final File file;

    /** The file's modification time as this object last read or wrote it; a hand edit makes it differ. */
    private long stamp;

    boolean changedOnDisk() {
        return file.exists() && file.lastModified() != stamp;
    }

    private void touched() {
        stamp = file.exists() ? file.lastModified() : 0;
    }
    private final Map<String, Board> boards = new LinkedHashMap<>();

    Boards(File file) {
        this.file = file;
        load();
    }

    void load() {
        boards.clear();
        touched();
        if (!file.exists()) {
            put("welcome", new Board(List.of("§6⦋公告⦌", "{broadcast}", "", ""), "", ""));
            return;
        }
        Config config = new Config(file, Config.YAML);
        for (String name : config.getKeys(false)) {
            if (!validName(name)) continue;
            ConfigSection section = config.getSection(name);
            boards.put(name, new Board(section.getStringList("lines"), section.getString("from", ""), section.getString("to", "")));
        }
    }

    List<String> names() {
        return new ArrayList<>(boards.keySet());
    }

    Board get(String name) {
        return name == null ? null : boards.get(name);
    }

    void put(String name, Board board) {
        boards.put(name, board);
        save();
    }

    void remove(String name) {
        if (boards.remove(name) != null) save();
    }

    private void save() {
        Config config = new Config(file, Config.YAML);
        var all = new LinkedHashMap<String, Object>();
        boards.forEach((name, board) -> {
            var one = new LinkedHashMap<String, Object>();
            one.put("lines", board.lines());
            one.put("from", board.from());
            one.put("to", board.to());
            all.put(name, one);
        });
        config.setAll(all);
        config.save();
        touched();
    }
}
