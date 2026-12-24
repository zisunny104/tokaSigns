package dev.toka.signs;

import cn.nukkit.Player;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.window.FormWindowSimple;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** The in-game guide and status of the signs: everyone may open it, and each page shows only what the reader may do. */
final class GuideWindow {
    private final Main main;
    private final ManageWindow windows;

    GuideWindow(Main main, ManageWindow windows) {
        this.main = main;
        this.windows = windows;
    }

    private static String t(String key, Object... args) { return Main.tr(key, args); }

    /** The guide pages this player gets, in order. */
    static List<String> sections(java.util.function.Predicate<String> may, boolean mayDefine) {
        var sections = new ArrayList<>(List.of("use"));
        if (may.test("edit") || may.test("copy") || may.test("paste")) sections.add("text");
        if (may.test("set") && mayDefine) sections.add("create");
        if (may.test("boards") || may.test("type.42")) sections.add("marquee");
        if (may.test("manage")) sections.add("manage");
        if (may.test("check") || may.test("refresh") || may.test("repair")) sections.add("maintain");
        return sections;
    }

    private List<Integer> definable(Player player) {
        return SignTypeSelector.NAMES.keySet().stream().filter(type -> main.canDefine(player, type)).toList();
    }

    void open(Player player) {
        if (!Main.permits(player, "guide")) return;
        var window = new FormWindowSimple(t("ui.guide.title"), t("ui.guide.intro"));
        List<Runnable> actions = new ArrayList<>();
        add(window, actions, t("ui.guide.status"), () -> status(player));
        for (String section : sections(operation -> Main.permits(player, operation), !definable(player).isEmpty()))
            add(window, actions, t("ui.guide." + section + ".label"), () -> page(player, section));
        // Anyone may ride, so the page shows to everyone while tokaTrain provides the sign.
        if (main.hasDefinition(51)) add(window, actions, t("ui.guide.cart.label"), () -> page(player, "cart"));
        for (var kind : main.kinds().all())
            if (main.hasDefinition(kind.type())) add(window, actions, kind.name(), () -> show(player, kind.name(), kind.guide()));
        if (Main.permits(player, "manage")) add(window, actions, t("ui.guide.openManage"), () -> windows.list(player, ManageWindow.Filter.ALL, 0));
        if (Main.permits(player, "boards")) add(window, actions, t("ui.boards.title"), () -> windows.boardWindow.list(player));
        add(window, actions, t("ui.manage.close"), () -> {});
        windows.simple(player, window, actions);
    }

    private void page(Player player, String section) {
        String body = t("ui.guide." + section + ".body");
        if (section.equals("create"))
            body += "\n\n" + t("ui.guide.create.types", definable(player).stream().map(SignTypeSelector.NAMES::get).collect(Collectors.joining(", ")));
        show(player, t("ui.guide." + section + ".label"), body);
    }

    private void status(Player player) {
        var ready = SignTypeSelector.NAMES.keySet().stream()
                .map(type -> t(main.hasDefinition(type) ? "ui.guide.ready" : "ui.guide.notReady", title(type)))
                .collect(Collectors.joining("\n"));
        String body = t("ui.guide.statusBody", Main.getRegistry().records().size(), ready);
        if (Main.permits(player, "status")) body += "\n\n" + main.statusReport();
        show(player, t("ui.guide.status"), body);
    }

    private String title(int type) {
        var kind = main.kinds().get(type);
        if (kind != null) return kind.name();
        String word = SignTypeSelector.NAMES.get(type);
        // Added by a plugin that is not there now: only its word is known.
        return SignTypeSelector.added(word) != null ? word : t("ui.guide.type." + word);
    }

    private void show(Player player, String title, String body) {
        var window = new FormWindowSimple(title, body);
        List<Runnable> actions = new ArrayList<>();
        add(window, actions, t("ui.manage.back"), () -> open(player));
        windows.simple(player, window, actions);
    }

    private static void add(FormWindowSimple window, List<Runnable> actions, String text, Runnable action) {
        window.addButton(new ElementButton(text));
        actions.add(action);
    }
}
