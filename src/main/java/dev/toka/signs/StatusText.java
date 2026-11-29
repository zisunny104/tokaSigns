package dev.toka.signs;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Fills the placeholders of the status sign lines. */
final class StatusText {
    record Values(double tps, double load, double up, double down, int online, int max, double ping, long memory, long memoryMax, long uptimeMillis) {}

    private StatusText() {}

    /** Always four lines; missing ones are blank, extra ones are ignored, unknown placeholders stay as written. */
    static String[] render(List<String> lines, Values v) {
        long minutes = v.uptimeMillis() / 60_000;
        var values = Map.of("{tps}", one(v.tps()), "{load}", one(v.load()), "{up}", one(v.up()), "{down}", one(v.down()),
                "{online}", String.valueOf(v.online()), "{max}", String.valueOf(v.max()), "{ping}", String.valueOf(Math.round(v.ping())),
                "{memory}", String.valueOf(v.memory() >> 20), "{memory-max}", String.valueOf(v.memoryMax() >> 20),
                "{uptime}", String.format(Locale.ROOT, "%d:%02d", minutes / 60, minutes % 60));
        String[] out = new String[4];
        for (int i = 0; i < out.length; i++) {
            String line = i < lines.size() ? lines.get(i) : "";
            for (var entry : values.entrySet()) line = line.replace(entry.getKey(), entry.getValue());
            out[i] = line;
        }
        return out;
    }

    private static String one(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
