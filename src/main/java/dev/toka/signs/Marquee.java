package dev.toka.signs;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Layout of the scrolling signs (scroll): signs side by side act as one wider board. */
final class Marquee {
    static final String TYPE = "scroll";
    /** Usable width of one sign line, in the pixels of the default font (estimated). */
    private static final int SIGN_PIXELS = 90;
    private static final int MAX_SIGNS = 16;
    private static final String GAP = "　　★　　";

    record Pos(int x, int y, int z) {}

    private record Glyph(String format, int code) {
        int width() {
            return code == ' ' ? 4 : code >= 0x2E80 ? 10 : 6;
        }
    }

    private Marquee() {}

    /**
     * The boards a sign belongs to, left to right as its reader sees them.
     *
     * @param facing 2 north, 3 south, 4 west, 5 east: the side the text faces; other values never join neighbours
     * @param same whether a position holds a sign of the same board and facing
     */
    static List<Pos> row(Pos start, int facing, Predicate<Pos> same) {
        int dx = facing == 2 ? -1 : facing == 3 ? 1 : 0;
        int dz = facing == 4 ? 1 : facing == 5 ? -1 : 0;
        List<Pos> row = new ArrayList<>(List.of(start));
        if (dx == 0 && dz == 0) return row;
        for (int i = 1; row.size() < MAX_SIGNS; i++) {
            Pos left = new Pos(start.x() - dx * i, start.y(), start.z() - dz * i);
            if (!same.test(left)) break;
            row.add(0, left);
        }
        for (int i = 1; row.size() < MAX_SIGNS; i++) {
            Pos right = new Pos(start.x() + dx * i, start.y(), start.z() + dz * i);
            if (!same.test(right)) break;
            row.add(right);
        }
        return row;
    }

    /** One line split over the signs. Text that fits is centred and still; longer text moves one character a step. */
    static String[] line(String text, int signs, long step) {
        List<Glyph> glyphs = parse(text);
        int total = signs * SIGN_PIXELS;
        int width = glyphs.stream().mapToInt(Glyph::width).sum();
        List<Glyph> tape = new ArrayList<>();
        boolean moving = width > total;
        if (moving) {
            glyphs.addAll(parse(GAP));
            int from = (int) Math.floorMod(step, (long) glyphs.size());
            // Enough glyphs to fill every sign even with the narrowest ones.
            for (int i = 0; i < total / 4 + signs; i++) tape.add(glyphs.get((from + i) % glyphs.size()));
        } else {
            for (int i = 0; i < (total - width) / 8; i++) tape.add(new Glyph("", ' '));
            tape.addAll(glyphs);
        }
        String[] out = new String[signs];
        int next = 0;
        for (int sign = 0; sign < signs; sign++) {
            StringBuilder part = new StringBuilder();
            int used = 0;
            String format = "";
            while (next < tape.size() && used + tape.get(next).width() <= SIGN_PIXELS) {
                Glyph glyph = tape.get(next++);
                if (!glyph.format().equals(format)) {
                    format = glyph.format();
                    part.append("§r").append(format);
                }
                part.appendCodePoint(glyph.code());
                used += glyph.width();
            }
            // Padded to the full width so the client, which centres each line, keeps the neighbours joined.
            if (width > 0) part.append(" ".repeat((SIGN_PIXELS - used) / 4));
            out[sign] = part.toString();
        }
        return out;
    }

    /** A line of one sign: left as it is when it fits, scrolling when it is too long. */
    static String fit(String text, long step) {
        boolean fits = parse(text).stream().mapToInt(Glyph::width).sum() <= SIGN_PIXELS;
        return fits ? text : line(text, 1, step)[0];
    }

    private static List<Glyph> parse(String text) {
        List<Glyph> glyphs = new ArrayList<>();
        String format = "";
        for (int i = 0; i < text.length(); ) {
            int code = text.codePointAt(i);
            i += Character.charCount(code);
            if (code == '§' && i < text.length()) {
                char style = Character.toLowerCase(text.charAt(i++));
                // A colour or reset replaces what was there; a style adds to it.
                format = style == 'r' ? "" : "klmno".indexOf(style) >= 0 ? format + "§" + style : "§" + style;
            } else {
                glyphs.add(new Glyph(format, code));
            }
        }
        return glyphs;
    }
}
