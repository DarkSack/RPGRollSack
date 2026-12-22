package com.sack.rpgroll.traders.command;

import com.sack.rpgroll.traders.arbitrage.ArbitrageAudit;
import com.sack.rpgroll.traders.arbitrage.Cycle;
import com.sack.rpgroll.traders.arbitrage.CycleText;
import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.gui.MenuIcons;
import com.sack.rpgroll.traders.gui.TradersServices;
import com.sack.rpgroll.traders.model.FactionDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.ReputationSettings;
import com.sack.rpgroll.traders.registry.TraderParser;
import com.sack.rpgroll.traders.reputation.Target;
import com.sack.rpgroll.traders.storage.JournalRow;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * {@code /rpgtraders}: {@code menu}, {@code reputation}, {@code contracts}, {@code history} y {@code catalog} para el jugador;
 * {@code open}, {@code board}, {@code spawn}, {@code despawn}, {@code restock}, {@code audit}, {@code setreputation},
 * {@code admin}, {@code create}, {@code edit}, {@code remove} y {@code reload} para admins. Lo de todos los días se hace desde el menú, no escribiendo.
 */
public final class TradersCommand implements CommandExecutor, TabCompleter {

    /** Abrir menús (aparte para probar el comando sin servidor). */
    public interface Menus {
        void shop(Player player, TraderDef trader);

        void hub(Player player);

        void reputation(Player player);

        void contracts(Player player);

        void board(Player player, BoardDef board);

        void history(Player player);

        /** La de otro, para un admin. */
        void history(Player player, UUID of);

        void catalog(Player player);

        void admin(Player player);

        void edit(Player player, String trader);
    }

    private static final List<String> PLAYER = List.of("menu", "reputation", "contracts", "history", "catalog");
    private static final List<String> ADMIN = List.of("open", "board", "spawn", "despawn", "restock", "audit",
            "setreputation", "event", "admin", "create", "edit", "remove", "reload");

    private static final double DESPAWN_RADIUS = 5;

    private final TradersServices s;
    private final Runnable reload;
    private final Menus menus;
    private final Function<String, Player> players;
    private final Function<String, UUID> known;
    private final Supplier<Collection<String>> playerNames;
    private final Supplier<Collection<String>> worldNames;

    /** @param known el id de quien haya entrado alguna vez; null si el servidor no lo conoce */
    public TradersCommand(TradersServices s, Runnable reload, Menus menus, Function<String, Player> players,
                          Function<String, UUID> known, Supplier<Collection<String>> playerNames,
                          Supplier<Collection<String>> worldNames) {
        this.s = s;
        this.reload = reload;
        this.menus = menus;
        this.players = players;
        this.known = known;
        this.playerNames = playerNames;
        this.worldNames = worldNames;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (ADMIN.contains(sub) && !sender.hasPermission(permission(sub))) {
            s.lang().send(sender, "general.no_permission");
            return true;
        }
        switch (sub) {
            case "menu" -> asPlayer(sender, menus::hub);
            case "reputation" -> asPlayer(sender, menus::reputation);
            case "contracts" -> asPlayer(sender, menus::contracts);
            case "history" -> asPlayer(sender, menus::history);
            case "catalog" -> asPlayer(sender, menus::catalog);
            case "open" -> trader(sender, args).ifPresent(t -> show(sender, args, p -> menus.shop(p, t)));
            case "board" -> board(sender, args).ifPresent(b -> show(sender, args, p -> menus.board(p, b)));
            case "spawn" -> spawn(sender, args);
            case "despawn" -> asPlayer(sender, this::despawn);
            case "restock" -> restock(sender, args);
            case "audit" -> audit(sender, args);
            case "setreputation" -> setReputation(sender, args);
            case "event" -> event(sender, args);
            case "admin" -> asPlayer(sender, menus::admin);
            case "create" -> create(sender, args);
            case "edit" -> any(sender, args).ifPresent(t -> asPlayer(sender, p -> menus.edit(p, t.id())));
            case "remove" -> any(sender, args).ifPresent(t -> s.editor().enable(t.id(), false).ifPresentOrElse(
                    e -> s.lang().send(sender, "editor.failed", "error", e),
                    () -> s.lang().send(sender, "editor.turned_off", "trader", t.displayName(), "id", t.id())));
            case "reload" -> {
                reload.run();
                s.lang().send(sender, "general.reloaded", "traders", s.registry().traders().size());
            }
            default -> {
                s.lang().send(sender, "usage.player");
                if (ADMIN.stream().anyMatch(a -> sender.hasPermission(permission(a)))) {
                    s.lang().send(sender, "usage.admin");
                }
            }
        }
        return true;
    }

    /** Quien puede poner comerciantes puede quitarlos, y todo el editor es un solo permiso. */
    private static String permission(String sub) {
        return "rpgtraders.admin." + switch (sub) {
            case "despawn" -> "spawn";
            case "admin", "create", "remove" -> "edit";
            default -> sub;
        };
    }

    private void asPlayer(CommandSender sender, Consumer<Player> action) {
        if (sender instanceof Player player) {
            action.accept(player);
        } else {
            s.lang().send(sender, "general.player_only");
        }
    }

    private Optional<TraderDef> trader(CommandSender sender, String id) {
        Optional<TraderDef> t = s.registry().trader(id.toLowerCase(Locale.ROOT));
        if (t.isEmpty()) {
            s.lang().send(sender, "general.unknown_trader", "trader", id);
        }
        return t;
    }

    private Optional<TraderDef> trader(CommandSender sender, String[] args) {
        if (args.length < 2) {
            s.lang().send(sender, "usage.admin");
            return Optional.empty();
        }
        return trader(sender, args[1]);
    }

    /** Como {@link #trader}, pero también los apagados. */
    private Optional<TraderDef> any(CommandSender sender, String[] args) {
        if (args.length < 2) {
            s.lang().send(sender, "usage.admin");
            return Optional.empty();
        }
        Optional<TraderDef> t = s.registry().any(args[1].toLowerCase(Locale.ROOT));
        if (t.isEmpty()) {
            s.lang().send(sender, "general.unknown_trader", "trader", args[1]);
        }
        return t;
    }

    private void create(CommandSender sender, String[] args) {
        if (args.length < 2) {
            s.lang().send(sender, "usage.admin");
            return;
        }
        String id = args[1].toLowerCase(Locale.ROOT);
        s.editor().createTrader(id).ifPresentOrElse(e -> s.lang().send(sender, "editor.failed", "error", e), () -> {
            s.lang().send(sender, "editor.created", "id", id);
            if (sender instanceof Player player) {
                menus.edit(player, id);
            }
        });
    }

    private Optional<BoardDef> board(CommandSender sender, String[] args) {
        if (args.length < 2) {
            s.lang().send(sender, "usage.admin");
            return Optional.empty();
        }
        Optional<BoardDef> board = Optional.ofNullable(
                s.contracts().settings().boards().get(args[1].toLowerCase(Locale.ROOT)));
        if (board.isEmpty()) {
            s.lang().send(sender, "general.unknown_board", "board", args[1]);
        }
        return board;
    }

    /** {@code open <comerciante> [jugador]} y {@code board <tablero> [jugador]}: los NPC los usan con {@code {player}}. */
    private void show(CommandSender sender, String[] args, Consumer<Player> menu) {
        if (args.length < 3) {
            asPlayer(sender, menu);
            return;
        }
        Player target = players.apply(args[2]);
        if (target == null) {
            s.lang().send(sender, "general.unknown_player", "player", args[2]);
        } else {
            menu.accept(target);
        }
    }

    /** {@code spawn <comerciante> [temp]}: donde está el admin y mirando como él. */
    private void spawn(CommandSender sender, String[] args) {
        if (args.length < 2) {
            s.lang().send(sender, "usage.admin");
            return;
        }
        boolean temp = args.length >= 3 && args[2].equalsIgnoreCase("temp");
        trader(sender, args[1]).ifPresent(t -> asPlayer(sender, p -> {
            boolean placed = (temp ? s.spawns().summon(t, p.getLocation()) : s.spawns().place(t, p.getLocation()))
                    .isPresent();
            s.lang().send(p, !placed ? "admin.spawn_failed" : temp ? "admin.spawned_temp" : "admin.spawned",
                    "trader", t.displayName());
        }));
    }

    private void despawn(Player player) {
        s.spawns().nearest(player.getLocation(), DESPAWN_RADIUS).ifPresentOrElse(i -> {
            s.spawns().despawn(i.id());
            s.lang().send(player, "admin.despawned", "trader",
                    s.registry().trader(i.traderId()).map(TraderDef::displayName).orElse(i.traderId()));
        }, () -> s.lang().send(player, "admin.despawn_none"));
    }

    private void restock(CommandSender sender, String[] args) {
        if (args.length < 2) {
            s.lang().send(sender, "usage.admin");
            return;
        }
        if (args[1].equalsIgnoreCase("all")) {
            s.registry().traders().forEach(s::restock);
            s.lang().send(sender, "admin.restocked_all");
            return;
        }
        trader(sender, args[1]).ifPresent(t -> {
            s.restock(t);
            s.lang().send(sender, "admin.restocked", "trader", t.displayName());
        });
    }

    /**
     * {@code event <mundo> <evento> [duración|stop]}. Es como un evento de RPGRoll-Seasons avisa de que empieza, con su
     * componente COMMAND, y vale para cualquier otro plugin.
     */
    private void event(CommandSender sender, String[] args) {
        if (args.length < 3) {
            s.lang().send(sender, "usage.admin");
            return;
        }
        String world = worldNames.get().stream().filter(args[1]::equalsIgnoreCase).findFirst().orElse(null);
        if (world == null) {
            s.lang().send(sender, "event.unknown_world", "world", args[1]);
            return;
        }
        String event = args[2].toLowerCase(Locale.ROOT);
        if (args.length > 3 && args[3].equalsIgnoreCase("stop")) {
            s.lang().send(sender, s.spawns().endEvent(world, event) ? "event.stopped" : "event.not_running", "event", event,
                    "world", world);
            return;
        }
        Duration time;
        try {
            time = args.length > 3 ? TraderParser.duration(args[3]) : s.spawns().defaultLifetime();
        } catch (IllegalArgumentException e) {
            s.lang().send(sender, "event.bad_duration", "error", e.getMessage());
            return;
        }
        int traders = s.spawns().event(world, event, time);
        s.lang().send(sender, "event.started", "event", event, "world", world, "time", MenuIcons.span(time), "traders",
                traders);
    }

    /** {@code audit tx <id>}: el estado de una fila del diario. {@code audit arbitrage}: vueltas con ganancia. */
    private void historyOf(Player viewer, String name) {
        Player online = players.apply(name);
        UUID id = online != null ? online.getUniqueId() : known.apply(name);
        if (id == null) {
            s.lang().send(viewer, "general.unknown_player", "player", name);
        } else {
            menus.history(viewer, id);
        }
    }

    private void audit(CommandSender sender, String[] args) {
        if (args.length == 2 && args[1].equalsIgnoreCase("arbitrage")) {
            s.lang().send(sender, "admin.arbitrage_running");
            s.audit().run(cycles -> showCycles(sender, cycles));
            return;
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("player")) {
            asPlayer(sender, viewer -> historyOf(viewer, args[2]));
            return;
        }
        if (args.length < 3 || !args[1].equalsIgnoreCase("tx")) {
            s.lang().send(sender, "usage.admin");
            return;
        }
        UUID tx;
        try {
            tx = UUID.fromString(args[2]);
        } catch (IllegalArgumentException e) {
            s.lang().send(sender, "admin.audit_bad_id", "tx", args[2]);
            return;
        }
        s.whenLoaded(s.store().journal(tx), sender, row -> showAudit(sender, tx, row));
    }

    /** {@code setreputation <jugador> <comerciante|facción> <puntos>}. */
    private void setReputation(CommandSender sender, String[] args) {
        if (args.length < 4) {
            s.lang().send(sender, "usage.admin");
            return;
        }
        Player player = players.apply(args[1]);
        if (player == null) {
            s.lang().send(sender, "general.unknown_player", "player", args[1]);
            return;
        }
        Optional<Target> target = s.reputation().target(args[2].toLowerCase(Locale.ROOT));
        if (target.isEmpty()) {
            s.lang().send(sender, "admin.unknown_target", "target", args[2]);
            return;
        }
        ReputationSettings settings = s.reputation().settings();
        double points = number(args[3]);
        if (!(points >= settings.min() && points <= settings.max())) {
            s.lang().send(sender, "admin.bad_points", "value", args[3], "min",
                    TradersServices.number(settings.min()), "max", TradersServices.number(settings.max()));
            return;
        }
        s.reputation().set(player.getUniqueId(), target.get(), points);
        s.lang().send(sender, "admin.reputation_set", "player", player.getName(), "target", s.name(target.get()),
                "points", TradersServices.number(points), "level", s.reputation().level(player.getUniqueId(), target.get()).name());
    }

    /** NaN si no es un número: no entra en ningún rango. */
    private static double number(String text) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    private void showCycles(CommandSender sender, List<Cycle> cycles) {
        if (cycles.isEmpty()) {
            s.lang().send(sender, "admin.arbitrage_none");
        }
        for (Cycle c : cycles.subList(0, Math.min(cycles.size(), ArbitrageAudit.SHOWN))) {
            s.lang().send(sender, "admin.arbitrage_cycle", "gain", CycleText.percent(c));
            CycleText.steps(c).forEach(step -> s.lang().send(sender, "admin.arbitrage_step", "step", step));
            c.laps().ifPresent(n -> s.lang().send(sender, "admin.arbitrage_laps", "laps", n));
        }
        if (cycles.size() > ArbitrageAudit.SHOWN) {
            s.lang().send(sender, "admin.arbitrage_more", "count", cycles.size() - ArbitrageAudit.SHOWN);
        }
        if (!s.audit().disabled().isEmpty()) {
            s.lang().send(sender, "admin.arbitrage_disabled", "trades",
                    String.join(", ", s.audit().disabled().stream().sorted().toList()));
        }
        s.lang().send(sender, "admin.arbitrage_note");
    }

    private void showAudit(CommandSender sender, UUID tx, Optional<JournalRow> row) {
        if (row.isEmpty()) {
            s.lang().send(sender, "admin.audit_not_found", "tx", tx);
            return;
        }
        JournalRow r = row.get();
        s.lang().send(sender, "admin.audit_line", "tx", r.tx(), "state", r.state(), "player", r.player(),
                "trader", r.trader(), "trade", r.trade(), "money", r.money(),
                "time", Instant.ofEpochMilli(r.updatedAt()));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            return filter(Stream.concat(PLAYER.stream(),
                    ADMIN.stream().filter(a -> sender.hasPermission(permission(a)))).toList(), args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (!ADMIN.contains(sub) || !sender.hasPermission(permission(sub))) {
            return List.of();
        }
        List<String> ids = s.registry().traders().stream().map(TraderDef::id).toList();
        if (args.length == 2 && (sub.equals("open") || sub.equals("spawn"))) {
            return filter(ids, args[1]);
        }
        if (args.length == 2 && (sub.equals("edit") || sub.equals("remove"))) {
            return filter(s.registry().all().stream().map(TraderDef::id).toList(), args[1]);
        }
        if (args.length == 2 && sub.equals("board")) {
            return filter(s.contracts().settings().boards().keySet().stream().sorted().toList(), args[1]);
        }
        if (sub.equals("setreputation")) {
            return switch (args.length) {
                case 2 -> filter(List.copyOf(playerNames.get()), args[1]);
                case 3 -> filter(Stream.concat(ids.stream(), s.registry().factions().stream().map(FactionDef::id))
                        .toList(), args[2]);
                case 4 -> filter(s.reputation().settings().levels().stream().filter(l -> !Double.isInfinite(l.from()))
                        .map(l -> String.valueOf(Math.round(l.from()))).toList(), args[3]);
                default -> List.of();
            };
        }
        if (sub.equals("event")) {
            return switch (args.length) {
                case 2 -> filter(List.copyOf(worldNames.get()), args[1]);
                case 3 -> filter(s.registry().traders().stream().filter(t -> t.spawn() != null && t.spawn().event() != null)
                        .map(t -> t.spawn().event()).distinct().toList(), args[2]);
                case 4 -> filter(List.of("20m", "stop"), args[3]);
                default -> List.of();
            };
        }
        if (args.length == 2 && sub.equals("restock")) {
            List<String> all = new ArrayList<>(ids);
            all.add("all");
            return filter(all, args[1]);
        }
        if (args.length == 2 && sub.equals("audit")) {
            return filter(List.of("arbitrage", "player", "tx"), args[1]);
        }
        if (args.length == 3 && sub.equals("spawn")) {
            return filter(List.of("temp"), args[2]);
        }
        if (args.length == 3 && (sub.equals("open") || sub.equals("board")
                || sub.equals("audit") && args[1].equalsIgnoreCase("player"))) {
            return filter(List.copyOf(playerNames.get()), args[2]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String typed) {
        String t = typed.toLowerCase(Locale.ROOT);
        return options.stream().filter(o -> o.toLowerCase(Locale.ROOT).startsWith(t)).toList();
    }
}
