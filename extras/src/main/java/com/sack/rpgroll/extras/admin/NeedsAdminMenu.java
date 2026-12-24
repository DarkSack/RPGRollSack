package com.sack.rpgroll.extras.admin;

import com.sack.rpgroll.extras.ExtrasMenus;
import com.sack.rpgroll.extras.stat.StatDefinition;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Menú de admin de las necesidades (sed, fatiga, estrés, oxígeno...): ajustes globales que se
 * guardan en los YAML y recargan, y control de cada jugador conectado.
 */
public final class NeedsAdminMenu extends InventoryGUI {

    /** Cada vista es un menú aparte: el fondo va en el título, que no cambia con el menú abierto. */
    enum View {
        HOME("necesidades", "title"), STAT("necesidad", "title_stat"), AFK("ausentes", "title_afk"),
        WORLDS("mundos", "title_worlds"), PLAYERS("jugadores", "title_players"), PLAYER("jugador", "title_player");

        final String id;
        private final String title;

        View(String id, String title) {
            this.id = id;
            this.title = title;
        }
    }

    static final int SIZE = 54;
    static final int BACK = 45;
    static final int CLOSE = 53;
    static final int LIST_FIRST = 9;
    static final int LIST_LAST = 44;
    static final int PREVIOUS_SLOT = 48;
    static final int NEXT_SLOT = 50;
    // shortcut: 5 necesidades por jugador (una por fila); con más, paginar.
    static final int PLAYER_ROWS = 5;
    static final int[] HOME_STATS = {19, 20, 21, 22, 23, 24, 25};

    private final NeedsAdmin admin;
    private final View view;
    private final String statId;
    private final UUID target;
    /** Lo que hay en la lista, por orden: si alguien entra con el menú abierto, el clic sigue siendo de quien se ve. */
    private List<UUID> listed = List.of();
    private int page;

    public NeedsAdminMenu(Player player, NeedsAdmin admin) {
        this(player, admin, View.HOME, null, null);
    }

    private NeedsAdminMenu(Player player, NeedsAdmin admin, View view, String statId, UUID target) {
        super(player, ExtrasMenus.title(view.id, title(admin, view, statId, target)), SIZE);
        this.admin = admin;
        this.view = view;
        this.statId = statId;
        this.target = target;
    }

    private static Component title(NeedsAdmin admin, View view, String statId, UUID target) {
        Player who = target == null ? null : Bukkit.getPlayer(target);
        return admin.lang().component("admin_menu." + view.title, "name", statId == null ? "" : statName(admin, statId),
                "player", who == null ? "?" : who.getName());
    }

    // ------------------------------------------------------------------ dibujo

    private Component text(String key, Object... pairs) {
        return admin.lang().component("admin_menu." + key, pairs).decoration(TextDecoration.ITALIC, false);
    }

    private ItemStack item(Material material, Component name, Component... lore) {
        return new ItemBuilder(material).setName(name)
                .setLore(java.util.Arrays.stream(lore).map(c -> c.decoration(TextDecoration.ITALIC, false)).toList())
                .build();
    }

    private String statName(String id) {
        return statName(admin, id);
    }

    private static String statName(NeedsAdmin admin, String id) {
        String key = "admin_menu.names." + id;
        String found = admin.lang().raw(key);
        return found.equals(key) ? id : found;
    }

    private static Material statIcon(String id) {
        return switch (id) {
            case "thirst" -> Material.POTION;
            case "fatigue" -> Material.RED_BED;
            case "stress" -> Material.WITHER_ROSE;
            case "oxygen" -> Material.HEART_OF_THE_SEA;
            case "stamina" -> Material.FEATHER;
            default -> Material.PAPER;
        };
    }

    /** Interruptor: con fondo, una palanca. */
    private ItemStack toggle(boolean on, Component name) {
        return ExtrasMenus.drawn(item(on ? Material.LIME_DYE : Material.GRAY_DYE, name, onOff(on), text("click_toggle")),
                on ? "on" : "off");
    }

    private Component onOff(boolean on) {
        return text(on ? "state_on" : "state_off");
    }

    private static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    private List<StatDefinition> stats() {
        return admin.stats().getAll().stream().sorted(java.util.Comparator.comparing(StatDefinition::id)).toList();
    }

    @Override
    public void build() {
        clear();
        if (view != View.HOME) {
            setItem(BACK, ExtrasMenus.button(item(Material.ARROW, text("back"))));
        }
        setItem(CLOSE, ExtrasMenus.button(item(Material.BARRIER, text("close"))));
        switch (view) {
            case HOME -> buildHome();
            case STAT -> buildStat();
            case AFK -> buildAfk();
            case WORLDS -> buildWorlds();
            case PLAYERS -> buildPlayers();
            case PLAYER -> buildPlayer();
        }
    }

    private void buildHome() {
        setItem(4, item(Material.BOOK, text("title"), text("home_hint")));
        List<StatDefinition> stats = stats();
        for (int i = 0; i < stats.size() && i < HOME_STATS.length; i++) {
            StatDefinition stat = stats.get(i);
            setItem(HOME_STATS[i], item(statIcon(stat.id()), text("stat_name", "name", statName(stat.id())),
                    text("state", "state", admin.lang().raw(stat.enabled() ? "admin_menu.state_on" : "admin_menu.state_off")),
                    text("speed_line", "speed", number(admin.engine().speed(stat.id()))),
                    text("max_line", "max", number(stat.max())),
                    text("click_adjust")));
        }
        boolean temperature = admin.temperatureEnabled();
        setItem(29, item(temperature ? Material.MAGMA_CREAM : Material.SNOWBALL, text("temperature"),
                text("state", "state", admin.lang().raw(temperature ? "admin_menu.state_on" : "admin_menu.state_off")),
                text("click_toggle")));
        setItem(31, item(Material.CLOCK, text("afk"), text("click_adjust")));
        setItem(33, item(Material.GRASS_BLOCK, text("worlds"), text("worlds_hint")));
        setItem(40, item(Material.PLAYER_HEAD, text("players"),
                text("players_hint", "count", Bukkit.getOnlinePlayers().size())));
    }

    private StatDefinition stat() {
        return statId == null ? null : admin.stats().get(statId).orElse(null);
    }

    private void buildStat() {
        StatDefinition stat = stat();
        if (stat == null) {
            return;
        }
        setItem(4, item(statIcon(stat.id()), text("stat_name", "name", statName(stat.id())),
                text("max_line", "max", number(stat.max())), text("start_line", "start", number(stat.start()))));
        setItem(20, toggle(stat.enabled(), text("enabled")));
        setItem(22, item(Material.SUGAR, text("speed"),
                text("speed_line", "speed", number(admin.engine().speed(stat.id()))), text("speed_hint")));
        setItem(24, item(stat.resetOnDeath() ? Material.TOTEM_OF_UNDYING : Material.SKELETON_SKULL,
                text("reset_on_death"), onOff(stat.resetOnDeath()), text("click_toggle")));
    }

    private void buildAfk() {
        var config = admin.plugin().getConfig();
        boolean pause = config.getBoolean("afk.pause-stats", true);
        int seconds = config.getInt("afk.idle-seconds", 300);
        setItem(4, item(Material.CLOCK, text("afk"), text("afk_hint")));
        setItem(20, toggle(pause, text("afk_pause")));
        setItem(23, ExtrasMenus.drawn(item(Material.RED_STAINED_GLASS_PANE, text("minus_minute")), ExtrasMenus.MINUS));
        ItemStack time = item(Material.CLOCK, text("afk_time", "minutes", number(Math.round(seconds / 6.0) / 10.0)));
        time.setAmount(Math.max(1, Math.min(64, seconds / 60)));
        setItem(24, time);
        setItem(25, ExtrasMenus.drawn(item(Material.LIME_STAINED_GLASS_PANE, text("plus_minute")), ExtrasMenus.PLUS));
    }

    private List<String> offWorlds() {
        return admin.plugin().getConfig().getStringList("stats-disabled-worlds");
    }

    private void buildWorlds() {
        setItem(4, item(Material.GRASS_BLOCK, text("worlds"), text("worlds_hint")));
        List<String> off = offWorlds();
        listed = Bukkit.getWorlds().stream().map(World::getUID).toList();
        int slot = LIST_FIRST;
        for (UUID id : pageOf(listed)) {
            World world = Bukkit.getWorld(id);
            Material icon = switch (world.getEnvironment()) {
                case NETHER -> Material.NETHERRACK;
                case THE_END -> Material.END_STONE;
                default -> Material.GRASS_BLOCK;
            };
            boolean needs = !off.contains(world.getName());
            setItem(slot++, item(needs ? icon : Material.BARRIER, text("world_name", "world", world.getName()),
                    text(needs ? "world_on" : "world_off"), text("click_toggle")));
        }
    }

    /** Los de esta página, con sus flechas. */
    private List<UUID> pageOf(List<UUID> all) {
        int perPage = LIST_LAST - LIST_FIRST + 1;
        int pages = Math.max(1, (all.size() + perPage - 1) / perPage);
        page = Math.min(page, pages - 1);
        if (page > 0) {
            setItem(PREVIOUS_SLOT, arrow("previous", ExtrasMenus.PREVIOUS, pages));
        }
        if (page + 1 < pages) {
            setItem(NEXT_SLOT, arrow("next", ExtrasMenus.NEXT, pages));
        }
        return all.subList(page * perPage, Math.min(all.size(), (page + 1) * perPage));
    }

    private ItemStack arrow(String key, String model, int pages) {
        return ExtrasMenus.drawn(item(Material.ARROW, admin.lang().component("page." + key),
                admin.lang().component("page.current", "page", page + 1, "pages", pages)), model);
    }

    private ItemStack head(Player who, Component name, Component... lore) {
        ItemStack head = item(Material.PLAYER_HEAD, name, lore);
        if (head.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(who);
            head.setItemMeta(meta);
        }
        return head;
    }

    private List<Player> online() {
        return Bukkit.getOnlinePlayers().stream().map(p -> (Player) p)
                .sorted(java.util.Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private void buildPlayers() {
        setItem(4, item(Material.PLAYER_HEAD, text("players"),
                text("players_hint", "count", Bukkit.getOnlinePlayers().size())));
        listed = online().stream().map(Player::getUniqueId).toList();
        int slot = LIST_FIRST;
        for (UUID id : pageOf(listed)) {
            Player online = Bukkit.getPlayer(id);
            setItem(slot++, head(online, text("player_name", "player", online.getName()), text("click_adjust")));
        }
    }

    private Player targetPlayer() {
        return target == null ? null : Bukkit.getPlayer(target);
    }

    private void buildPlayer() {
        Player who = targetPlayer();
        if (who == null) {
            return;
        }
        List<StatDefinition> stats = stats();
        for (int r = 0; r < stats.size() && r < PLAYER_ROWS; r++) {
            StatDefinition stat = stats.get(r);
            int row = r * 9;
            double value = admin.engine().get(who, stat.id());
            setItem(row, item(statIcon(stat.id()), text("stat_name", "name", statName(stat.id())),
                    text("value_line", "value", number(Math.round(value * 10) / 10.0), "max", number(stat.max()))));
            setItem(row + 2, ExtrasMenus.drawn(item(Material.RED_STAINED_GLASS_PANE, text("minus_ten")), ExtrasMenus.MINUS));
            setItem(row + 3, ExtrasMenus.drawn(item(Material.LIME_STAINED_GLASS_PANE, text("plus_ten")), ExtrasMenus.PLUS));
            setItem(row + 5, item(Material.HONEY_BOTTLE, text("fill")));
            setItem(row + 6, item(Material.GLASS_BOTTLE, text("empty")));
        }
        List<String> conditions = admin.runtime().activeConditions(who);
        for (int r = 0; r < conditions.size() && r < PLAYER_ROWS; r++) {
            setItem(r * 9 + 8, item(Material.FERMENTED_SPIDER_EYE,
                    text("condition_name", "condition", conditions.get(r)), text("condition_hint")));
        }
        setItem(47, head(who, text("player_name", "player", who.getName()),
                text("temperature_line", "value", number(Math.round(admin.temperature().bodyTemperature(who) * 10) / 10.0))));
        setItem(49, item(Material.GOLDEN_APPLE, text("cure_all"), text("cure_all_hint")));
        boolean immune = admin.engine().isImmune(who);
        setItem(51, item(immune ? Material.TOTEM_OF_UNDYING : Material.SHIELD, text("immune"), onOff(immune),
                text("immune_hint")));
    }

    // ------------------------------------------------------------------ clics

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (slot == CLOSE) {
            close();
            return;
        }
        if (slot == BACK && view != View.HOME) {
            click();
            go(view == View.PLAYER ? View.PLAYERS : View.HOME, null, null);
            return;
        }
        boolean changed = switch (view) {
            case HOME -> clickHome(slot);
            case STAT -> clickStat(slot);
            case AFK -> clickAfk(slot);
            case WORLDS -> clickWorld(slot);
            case PLAYERS -> clickPlayers(slot);
            case PLAYER -> clickPlayer(slot);
        };
        if (!changed) {
            return;
        }
        click();
        if (view == View.STAT && stat() == null) { // al guardar se recarga, y su archivo pudo desaparecer
            go(View.HOME, null, null);
        } else {
            build();
        }
    }

    /** Abre otra vista. Devuelve false: ya está pintada y ha sonado. */
    private boolean open(View next, String stat, UUID who) {
        click();
        go(next, stat, who);
        return false;
    }

    private void go(View next, String stat, UUID who) {
        new NeedsAdminMenu(player, admin, next, stat, who).open();
    }

    private void click() {
        player.playSound(player, Sound.UI_BUTTON_CLICK, 0.5f, 1.4f);
    }

    private boolean clickHome(int slot) {
        List<StatDefinition> stats = stats();
        for (int i = 0; i < HOME_STATS.length; i++) {
            if (HOME_STATS[i] == slot && i < stats.size()) {
                return open(View.STAT, stats.get(i).id(), null);
            }
        }
        return switch (slot) {
            case 29 -> admin.save(player, admin.temperatureFile(), "enabled", !admin.temperatureEnabled());
            case 31 -> open(View.AFK, null, null);
            case 33 -> open(View.WORLDS, null, null);
            case 40 -> open(View.PLAYERS, null, null);
            default -> false;
        };
    }

    private boolean clickStat(int slot) {
        StatDefinition stat = stat();
        if (stat == null) {
            return open(View.HOME, null, null);
        }
        return switch (slot) {
            case 20 -> admin.save(player, admin.statFile(stat.id()), "enabled", !stat.enabled());
            case 22 -> admin.save(player, admin.configFile(), "needs-speed." + stat.id(),
                    NeedsSettings.nextSpeed(admin.engine().speed(stat.id())));
            case 24 -> admin.save(player, admin.statFile(stat.id()), "reset-on-death", !stat.resetOnDeath());
            default -> false;
        };
    }

    private boolean clickAfk(int slot) {
        var config = admin.plugin().getConfig();
        int seconds = config.getInt("afk.idle-seconds", 300);
        return switch (slot) {
            case 20 -> admin.save(player, admin.configFile(), "afk.pause-stats", !config.getBoolean("afk.pause-stats", true));
            case 23 -> admin.save(player, admin.configFile(), "afk.idle-seconds", NeedsSettings.idleStep(seconds, -60));
            case 25 -> admin.save(player, admin.configFile(), "afk.idle-seconds", NeedsSettings.idleStep(seconds, 60));
            default -> false;
        };
    }

    /** Quien está en la casilla, o null. Las flechas cambian de página. */
    private UUID listedAt(int slot) {
        int index = page * (LIST_LAST - LIST_FIRST + 1) + slot - LIST_FIRST;
        return slot < LIST_FIRST || slot > LIST_LAST || index >= listed.size() ? null : listed.get(index);
    }

    private boolean turnPage(int slot) {
        int step = slot == PREVIOUS_SLOT ? -1 : slot == NEXT_SLOT ? 1 : 0;
        if (step == 0 || inventory.getItem(slot) == null) {
            return false;
        }
        page += step;
        return true;
    }

    private boolean clickWorld(int slot) {
        UUID id = listedAt(slot);
        World world = id == null ? null : Bukkit.getWorld(id);
        if (world == null) {
            return turnPage(slot);
        }
        return admin.save(player, admin.configFile(), "stats-disabled-worlds",
                NeedsSettings.toggle(offWorlds(), world.getName()));
    }

    private boolean clickPlayers(int slot) {
        UUID id = listedAt(slot);
        if (id == null) {
            return turnPage(slot);
        }
        // Se fue con el menú abierto: la lista se vuelve a pintar sin él.
        return Bukkit.getPlayer(id) == null || open(View.PLAYER, null, id);
    }

    private boolean clickPlayer(int slot) {
        Player who = targetPlayer();
        if (who == null) {
            return open(View.PLAYERS, null, null);
        }
        switch (slot) {
            case 49 -> {
                admin.cure(who);
                return true;
            }
            case 51 -> {
                admin.engine().setImmune(who, !admin.engine().isImmune(who));
                admin.engine().save(who);
                return true;
            }
            default -> {
            }
        }
        int row = slot / 9;
        int col = slot % 9;
        if (row >= PLAYER_ROWS) {
            return false;
        }
        if (col == 8) {
            List<String> conditions = new ArrayList<>(admin.runtime().activeConditions(who));
            if (row < conditions.size()) {
                admin.runtime().remove(who, conditions.get(row));
                return true;
            }
            return false;
        }
        List<StatDefinition> stats = stats();
        if (row >= stats.size()) {
            return false;
        }
        StatDefinition stat = stats.get(row);
        switch (col) {
            case 2 -> admin.engine().adjust(who, stat.id(), -10);
            case 3 -> admin.engine().adjust(who, stat.id(), 10);
            case 5 -> admin.engine().set(who, stat.id(), stat.max());
            case 6 -> admin.engine().set(who, stat.id(), 0);
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        event.setCancelled(true);
    }
}
