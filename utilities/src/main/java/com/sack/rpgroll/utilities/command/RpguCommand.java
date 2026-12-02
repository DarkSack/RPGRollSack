package com.sack.rpgroll.utilities.command;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.TrustRepository;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * {@code /rpgu}: lo del jugador (ayuda, menú, estado, confianza) y, detrás del permiso, la administración. Los
 * subcomandos de cada fase (investigación, energía, redes...) los añade su fase: hasta entonces no se ofrecen.
 */
public final class RpguCommand implements CommandExecutor, TabCompleter {
    static final List<String> PLAYER_SUBS = List.of("help", "menu", "recipes", "status", "machines", "trust", "untrust");

    private final LangManager lang;
    private final DeviceRepository repo;
    private final TrustRepository trust;
    private final Executor main;
    private final Consumer<Player> menu;
    private final BiConsumer<Player, String> recipes;
    private final RpguAdminCommands admin;

    public RpguCommand(LangManager lang, DeviceRepository repo, TrustRepository trust, Executor main,
            Consumer<Player> menu, BiConsumer<Player, String> recipes, RpguAdminCommands admin) {
        this.lang = lang;
        this.repo = repo;
        this.trust = trust;
        this.main = main;
        this.menu = menu;
        this.recipes = recipes;
        this.admin = admin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        String[] rest = Arrays.copyOfRange(args, Math.min(1, args.length), args.length);
        switch (sub) {
            case "help" -> help(sender);
            case "menu" -> {
                if (sender instanceof Player p) {
                    menu.accept(p);
                } else {
                    lang.send(sender, "rpgu.player_only");
                }
            }
            case "recipes" -> {
                if (sender instanceof Player p) {
                    recipes.accept(p, String.join(" ", rest));
                } else {
                    lang.send(sender, "rpgu.player_only");
                }
            }
            case "status", "machines" -> status(sender);
            case "trust" -> trust(sender, rest, true);
            case "untrust" -> trust(sender, rest, false);
            default -> {
                if (RpguAdminCommands.SUBS.contains(sub)) {
                    admin.handle(sender, sub, rest);
                } else {
                    lang.send(sender, "rpgu.usage");
                }
            }
        }
        return true;
    }

    private void help(CommandSender s) {
        lang.send(s, "rpgu.help.player");
        if (s.hasPermission(RpguAdminCommands.PERM)) {
            lang.send(s, "rpgu.help.admin");
        }
    }

    /** Una línea con tipo, posición y estado (y, para un admin, el id). Textos de idioma. */
    static String line(LangManager lang, DeviceRow r, boolean withId) {
        String where = r.pos() == null ? lang.raw("rpgu.row.item_form")
                : lang.raw("rpgu.row.pos", "world", r.pos().world(), "x", r.pos().x(), "y", r.pos().y(), "z", r.pos().z());
        String state = r.broken() ? lang.raw("rpgu.row.broken") : lang.raw("state." + r.state().name());
        return lang.raw("rpgu.row.line", "type", UtilitiesItems.typeName(lang, r.type()), "pos", where, "state", state,
                "id", withId ? r.id().toString() : "");
    }

    private void status(CommandSender s) {
        if (!(s instanceof Player p)) {
            lang.send(s, "rpgu.player_only");
            return;
        }
        repo.byOwner(p.getUniqueId()).whenComplete((rows, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(p, "rpgu.db_error");
                return;
            }
            lang.send(p, "rpgu.status.head", "count", rows.size());
            rows.forEach(r -> lang.send(p, "rpgu.status.line", "line", line(lang, r, false)));
        }));
    }

    private void trust(CommandSender s, String[] a, boolean add) {
        if (!(s instanceof Player p)) {
            lang.send(s, "rpgu.player_only");
            return;
        }
        if (a.length == 0) {
            lang.send(s, "rpgu.usage_trust");
            return;
        }
        OfflinePlayer other = Bukkit.getOfflinePlayerIfCached(a[0]);
        if (other == null) {
            lang.send(s, "rpgu.player_unknown", "player", a[0]);
            return;
        }
        if (other.getUniqueId().equals(p.getUniqueId())) {
            lang.send(s, "rpgu.trust.self");
            return;
        }
        var done = add ? trust.trust(p.getUniqueId(), other.getUniqueId()) : trust.untrust(p.getUniqueId(), other.getUniqueId());
        done.whenComplete((v, ex) -> main.execute(() -> lang.send(p,
                ex != null ? "rpgu.db_error" : add ? "rpgu.trust.added" : "rpgu.trust.removed", "player", a[0])));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean isAdmin = sender.hasPermission(RpguAdminCommands.PERM);
        String cur = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if (args.length <= 1) {
            out.addAll(PLAYER_SUBS);
            if (isAdmin) {
                out.addAll(RpguAdminCommands.SUBS);
            }
        } else if (RpguAdminCommands.SUBS.contains(args[0].toLowerCase(Locale.ROOT)) && isAdmin) {
            return admin.complete(args);
        } else if (args[0].equalsIgnoreCase("trust") || args[0].equalsIgnoreCase("untrust")) {
            Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
        }
        return out.stream().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(cur)).toList();
    }
}
