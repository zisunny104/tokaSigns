package dev.toka.signs;

import cn.nukkit.Player;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.element.ElementHeader;
import cn.nukkit.form.element.ElementInput;
import cn.nukkit.form.element.ElementToggle;
import cn.nukkit.form.response.FormResponseCustom;
import cn.nukkit.form.window.FormWindowCustom;
import cn.nukkit.form.window.FormWindowSimple;
import java.util.ArrayList;
import java.util.List;

/** The window for the scrolling boards: list, add, change, remove. */
final class BoardWindow {
    private static final int MAX_LINE = 256;

    private final Main main;
    private final ManageWindow windows;

    BoardWindow(Main main, ManageWindow windows) {
        this.main = main;
        this.windows = windows;
    }

    private static String t(String key, Object... args) { return Main.tr(key, args); }

    void list(Player player) {
        if (!Main.permits(player, "boards")) return;
        var window = new FormWindowSimple(t("ui.boards.title"), t("ui.boards.intro"));
        List<Runnable> actions = new ArrayList<>();
        window.addButton(new ElementButton(t("ui.boards.add")));
        actions.add(() -> edit(player, null));
        for (String name : main.boards().names()) {
            window.addButton(new ElementButton(name));
            actions.add(() -> edit(player, name));
        }
        window.addButton(new ElementButton(t("ui.manage.close")));
        actions.add(() -> {});
        windows.simple(player, window, actions);
    }

    private void edit(Player player, String name) {
        var old = main.boards().get(name);
        String title = old == null ? t("ui.boards.add") : name;
        var form = new FormWindowCustom(title);
        form.addElement(new ElementHeader(title));
        // Element positions: 1 name, 2-5 lines, 6 from, 7 to, 8 remove.
        form.addElement(new ElementInput(t("ui.boards.name"), "welcome", name == null ? "" : name));
        for (int i = 0; i < 4; i++)
            form.addElement(new ElementInput(t("ui.edit.line", i + 1), "", old == null || i >= old.lines().size() ? "" : old.lines().get(i)));
        form.addElement(new ElementInput(t("ui.boards.from"), "08:00", old == null ? "" : old.from()));
        form.addElement(new ElementInput(t("ui.boards.to"), "22:00", old == null ? "" : old.to()));
        if (old != null) form.addElement(new ElementToggle(t("ui.boards.remove"), false));
        windows.show(player, form, response -> {
            if (response instanceof FormResponseCustom answer) save(player, name, answer);
            list(player);
        });
    }

    private void save(Player player, String old, FormResponseCustom answer) {
        if (!Main.permits(player, "boards")) return;
        if (old != null && answer.getToggleResponse(8)) {
            main.boards().remove(old);
            player.sendMessage(t("msg.done"));
            return;
        }
        String name = text(answer, 1).trim(), from = text(answer, 6).trim(), to = text(answer, 7).trim();
        if (!Boards.validName(name)) { player.sendMessage(t("err.boardName")); return; }
        if (!Boards.validTime(from) || !Boards.validTime(to) || from.isEmpty() != to.isEmpty()) { player.sendMessage(t("err.boardTime")); return; }
        if (!name.equals(old) && main.boards().get(name) != null) { player.sendMessage(t("err.boardExists")); return; }
        List<String> lines = new ArrayList<>();
        for (int i = 2; i < 6; i++) {
            String line = text(answer, i);
            lines.add(line.length() > MAX_LINE ? line.substring(0, MAX_LINE) : line);
        }
        // A renamed board is added under the new name; signs still using the old one keep it.
        main.boards().put(name, new Boards.Board(lines, from, to));
        player.sendMessage(t("msg.done"));
    }

    private static String text(FormResponseCustom answer, int at) {
        String value = answer.getInputResponse(at);
        return value == null ? "" : value;
    }
}
