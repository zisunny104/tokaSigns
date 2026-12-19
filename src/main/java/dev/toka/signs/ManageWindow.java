package dev.toka.signs;

import cn.nukkit.Player;
import cn.nukkit.blockentity.BlockEntitySign;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerFormRespondedEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.element.ElementDropdown;
import cn.nukkit.form.element.ElementHeader;
import cn.nukkit.form.element.ElementInput;
import cn.nukkit.form.response.FormResponseCustom;
import cn.nukkit.form.response.FormResponseSimple;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowCustom;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.level.Location;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;

/** The window for managing function signs: list, search, go there, change the code, redraw. It removes nothing. */
final class ManageWindow implements Listener {
    private static final int PER_PAGE = 20;

    /** What the list shows; type 0 and an empty world mean all. */
    record Filter(int type, String world, String query) {
        static final Filter ALL = new Filter(0, "", "");
    }

    private record Open(FormWindow window, Consumer<Object> answer) {}

    private final Main main;
    private final SignEvents events;
    private final Map<UUID, Open> open = new HashMap<>();

    final BoardWindow boardWindow;
    final GuideWindow guideWindow;

    ManageWindow(Main main, SignEvents events) {
        this.main = main;
        this.boardWindow = new BoardWindow(main, this);
        this.guideWindow = new GuideWindow(main, this);
        this.events = events;
    }

    private static String t(String key, Object... args) { return Main.tr(key, args); }

    private static String typeName(int type) {
        String word = SignTypeSelector.NAMES.get(type);
        return word == null ? String.valueOf(type) : word;
    }

    /** Matching records, those of the given world first and the nearest of them first, then by id. */
    static List<SignRegistry.SignRecord> select(Collection<SignRegistry.SignRecord> all, Filter filter, String here, int x, int z) {
        String query = filter.query().toLowerCase(Locale.ROOT);
        return all.stream()
                .filter(r -> filter.type() == 0 || r.type() == filter.type())
                .filter(r -> filter.world().isEmpty() || r.world().equals(filter.world()))
                .filter(r -> query.isEmpty() || String.valueOf(r.id()).equals(query)
                        || r.code() != null && r.code().toLowerCase(Locale.ROOT).contains(query)
                        || r.world().toLowerCase(Locale.ROOT).contains(query))
                .sorted(Comparator.<SignRegistry.SignRecord>comparingInt(r -> r.world().equals(here) ? 0 : 1)
                        .thenComparingLong(r -> r.world().equals(here) ? (long) (r.x() - x) * (r.x() - x) + (long) (r.z() - z) * (r.z() - z) : 0)
                        .thenComparingInt(SignRegistry.SignRecord::id))
                .toList();
    }

    void list(Player player, Filter filter, int page) {
        if (!Main.permits(player, "manage")) return;
        var found = select(Main.getRegistry().records(), filter, player.getLevel().getFolderName(), player.getFloorX(), player.getFloorZ());
        int pages = Math.max(1, (found.size() + PER_PAGE - 1) / PER_PAGE), at = Math.max(0, Math.min(page, pages - 1));
        var window = new FormWindowSimple(t("ui.manage.title", at + 1, pages), t("ui.manage.count", found.size()));
        List<Runnable> actions = new ArrayList<>();
        button(window, actions, t("ui.manage.search"), () -> search(player, filter));
        if (Main.permits(player, "boards")) button(window, actions, t("ui.boards.title"), () -> boardWindow.list(player));
        if (!filter.equals(Filter.ALL)) button(window, actions, t("ui.manage.all"), () -> list(player, Filter.ALL, 0));
        for (var r : found.subList(at * PER_PAGE, Math.min(found.size(), (at + 1) * PER_PAGE)))
            button(window, actions, t("ui.manage.entry", r.id(), typeName(r.type()), r.code() == null ? "" : r.code(), r.world()),
                    () -> detail(player, r.id(), filter, at));
        if (at > 0) button(window, actions, t("ui.manage.prev"), () -> list(player, filter, at - 1));
        if (at < pages - 1) button(window, actions, t("ui.manage.next"), () -> list(player, filter, at + 1));
        button(window, actions, t("ui.manage.close"), () -> {});
        simple(player, window, actions);
    }

    private void search(Player player, Filter filter) {
        var types = new ArrayList<Integer>(List.of(0));
        var worlds = new ArrayList<String>(List.of(""));
        var seenTypes = new TreeSet<Integer>();
        var seenWorlds = new TreeSet<String>();
        for (var r : Main.getRegistry().records()) {
            seenTypes.add(r.type());
            seenWorlds.add(r.world());
        }
        types.addAll(seenTypes);
        worlds.addAll(seenWorlds);
        var form = new FormWindowCustom(t("ui.manage.searchTitle"));
        form.addElement(new ElementHeader(t("ui.manage.searchTitle")));
        form.addElement(new ElementDropdown(t("ui.set.type"), types.stream().map(n -> n == 0 ? t("ui.manage.any") : typeName(n)).toList(),
                Math.max(0, types.indexOf(filter.type()))));
        form.addElement(new ElementDropdown(t("ui.manage.world"), worlds.stream().map(w -> w.isEmpty() ? t("ui.manage.any") : w).toList(),
                Math.max(0, worlds.indexOf(filter.world()))));
        form.addElement(new ElementInput(t("ui.manage.query"), t("ui.manage.queryHint"), filter.query()));
        show(player, form, response -> {
            if (!(response instanceof FormResponseCustom answer)) { list(player, filter, 0); return; }
            String query = answer.getInputResponse(3);
            list(player, new Filter(types.get(answer.getDropdownResponse(1).getElementID()),
                    worlds.get(answer.getDropdownResponse(2).getElementID()), query == null ? "" : query.trim()), 0);
        });
    }

    private void detail(Player player, int id, Filter filter, int page) {
        var r = Main.getRegistry().byId(id).orElse(null);
        if (r == null) { list(player, filter, page); return; }
        var window = new FormWindowSimple(t("ui.manage.sign", id),
                t("ui.manage.info", typeName(r.type()) + " (" + r.type() + ")", r.code() == null ? "" : r.code(), r.world(), r.x() + ", " + r.y() + ", " + r.z()));
        List<Runnable> actions = new ArrayList<>();
        button(window, actions, t("ui.manage.go"), () -> go(player, id));
        if (Main.permits(player, "edit") && main.canDefine(player, r.type()))
            button(window, actions, t("ui.manage.code"), () -> edit(player, id, filter, page));
        if (Main.permits(player, "refresh")) button(window, actions, t("ui.manage.redraw"), () -> redraw(player, id));
        button(window, actions, t("ui.manage.back"), () -> list(player, filter, page));
        simple(player, window, actions);
    }

    private void go(Player player, int id) {
        var r = Main.getRegistry().byId(id).orElse(null);
        if (r == null || !Main.permits(player, "manage")) return;
        var level = main.getServer().getLevelByName(r.world());
        if (level == null) { player.sendMessage(t("err.worldNotLoaded", r.world())); return; }
        player.teleport(new Location(r.x() + 0.5, r.y(), r.z() + 0.5, player.getYaw(), player.getPitch(), level));
    }

    private void redraw(Player player, int id) {
        try {
            player.sendMessage(t("msg.jobQueued", Main.startMaintenance("refresh", id, player, Main.permits(player, "force"))));
        } catch (IllegalArgumentException | IllegalStateException error) {
            player.sendMessage(t("msg.reply", error.getMessage()));
        }
    }

    private void edit(Player player, int id, Filter filter, int page) {
        var r = Main.getRegistry().byId(id).orElse(null);
        if (r == null) { list(player, filter, page); return; }
        var form = new FormWindowCustom(t("ui.manage.sign", id));
        form.addElement(new ElementHeader(t("ui.manage.sign", id)));
        form.addElement(new ElementInput(t("ui.edit.code"), "", r.code() == null ? "" : r.code()));
        show(player, form, response -> {
            if (response instanceof FormResponseCustom answer) apply(player, r, answer.getInputResponse(1));
            detail(player, id, filter, page);
        });
    }

    /** Changes the code of a sign from a distance, through the same checks as editing it by hand. */
    private void apply(Player player, SignRegistry.SignRecord seen, String code) {
        if (!main.ownsEvents() || !Main.permits(player, "edit")) return;
        if (code == null || code.isBlank() && seen.type() != 33 && seen.type() != 41) { player.sendMessage(t("err.input.needCode")); return; }
        if (!seen.equals(Main.getRegistry().byId(seen.id()).orElse(null))) { player.sendMessage(t("err.signChanged")); return; }
        var level = main.getServer().getLevelByName(seen.world());
        if (level == null) { player.sendMessage(t("err.worldNotLoaded", seen.world())); return; }
        int chunkX = seen.x() >> 4, chunkZ = seen.z() >> 4;
        boolean loaded = level.isChunkLoaded(chunkX, chunkZ);
        if (!loaded && !level.loadChunk(chunkX, chunkZ, false)) { player.sendMessage(t("err.signDataNotReady")); return; }
        try {
            var block = level.getBlock(seen.x(), seen.y(), seen.z());
            if (!(level.getBlockEntity(block) instanceof BlockEntitySign sign)) { player.sendMessage(t("err.signDataNotReady")); return; }
            events.applyDefinition(player, block, sign, seen.type(), code.trim());
        } catch (Exception | LinkageError error) {
            main.getLogger().warning(t("log.setupFailed", error.getClass().getSimpleName()));
        } finally {
            if (!loaded) level.unloadChunkRequest(chunkX, chunkZ, true);
        }
    }

    private static void button(FormWindowSimple window, List<Runnable> actions, String text, Runnable action) {
        window.addButton(new ElementButton(text));
        actions.add(action);
    }

    void simple(Player player, FormWindowSimple window, List<Runnable> actions) {
        show(player, window, response -> {
            if (response instanceof FormResponseSimple answer && answer.getClickedButtonId() < actions.size())
                actions.get(answer.getClickedButtonId()).run();
        });
    }

    void show(Player player, FormWindow window, Consumer<Object> answer) {
        if (player.showFormWindow(window) < 0) return;
        open.put(player.getUniqueId(), new Open(window, answer));
    }

    @EventHandler public void answered(PlayerFormRespondedEvent event) {
        var player = event.getPlayer();
        Open waiting = open.get(player.getUniqueId());
        if (waiting == null || event.getWindow() != waiting.window()) return;
        open.remove(player.getUniqueId());
        if (!event.wasClosed()) waiting.answer().accept(event.getResponse());
    }

    @EventHandler public void quit(PlayerQuitEvent event) { open.remove(event.getPlayer().getUniqueId()); }
}
