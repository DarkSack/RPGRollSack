package com.sack.rpgroll.utilities.command;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkIndex;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.DeviceService;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.registry.UtilitiesRegistry;
import com.sack.rpgroll.utilities.scheduler.UtilitiesScheduler;
import com.sack.rpgroll.utilities.storage.Backups;
import com.sack.rpgroll.utilities.storage.Database;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.stream.Stream;

/**
 * Subcomandos de administración de {@code /rpgu}. Cada uno mira {@code rpgutilities.admin}; lo destructivo pide
 * {@code confirm}. La base se consulta fuera del hilo principal y la respuesta (y todo lo que toca el mundo) vuelve a él.
 */
public final class RpguAdminCommands {
    public static final String PERM = "rpgutilities.admin";
    public static final List<String> SUBS = List.of("admin", "reload", "give", "inspect", "debug", "performance",
            "modules", "integrations", "validate", "backup", "restore", "machine", "audit");

    /** Lo que solo el plugin sabe hacer. */
    public interface Host {
        /** Config, idioma, performance, security y menús; no storage.yml. */
        void reload();

        /** Alterna el registro detallado; devuelve si quedó activo. */
        boolean toggleDebug();

        /** Expansión -> versión y tipos que aportó. */
        Map<String, String> modules();

        /** Soft-depend -> presente. */
        Map<String, Boolean> integrations();

        /** Problemas encontrados en las configuraciones, ya redactados; vacío si todo está bien. */
        List<String> validate();

        /** Abre el menú principal de Utilities (que lista la sección de administración). */
        default void openAdminMenu(Player p) { }
    }

    private final LangManager lang;
    private final Path dataFolder;
    private final Database db;
    private final DeviceRepository repo;
    private final ChunkIndex index;
    private final DeviceService devices;
    private final AuditLog audit;
    private final UtilitiesItems items;
    private final UtilitiesRegistry registry;
    private final UtilitiesScheduler scheduler;
    private final Executor main;
    private final Host host;

    public RpguAdminCommands(LangManager lang, Path dataFolder, Database db, DeviceRepository repo, ChunkIndex index,
            DeviceService devices, AuditLog audit, UtilitiesItems items, UtilitiesRegistry registry,
            UtilitiesScheduler scheduler, Executor main, Host host) {
        this.lang = lang;
        this.dataFolder = dataFolder;
        this.db = db;
        this.repo = repo;
        this.index = index;
        this.devices = devices;
        this.audit = audit;
        this.items = items;
        this.registry = registry;
        this.scheduler = scheduler;
        this.main = main;
        this.host = host;
    }

    /** @param args lo que sigue al subcomando */
    public void handle(CommandSender s, String sub, String[] args) {
        if (!s.hasPermission(PERM)) {
            lang.send(s, "rpgu.no_permission");
            return;
        }
        switch (sub) {
            case "admin" -> admin(s);
            case "reload" -> reload(s);
            case "give" -> give(s, args);
            case "inspect" -> inspect(s);
            case "debug" -> lang.send(s, host.toggleDebug() ? "rpgu.debug.on" : "rpgu.debug.off");
            case "performance" -> performance(s);
            case "modules" -> modules(s);
            case "integrations" -> integrations(s);
            case "validate" -> validate(s);
            case "backup" -> backup(s);
            case "restore" -> restore(s, args);
            case "machine" -> machine(s, args);
            case "audit" -> audit(s, args);
            default -> lang.send(s, "rpgu.usage");
        }
    }

    public List<String> complete(String[] args) {
        String sub = args[0].toLowerCase(Locale.ROOT);
        String cur = args[args.length - 1];
        List<String> out = new ArrayList<>();
        switch (sub) {
            case "give" -> {
                if (args.length == 2) {
                    Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                } else if (args.length == 3) {
                    out.addAll(registry.ids());
                } else if (args.length == 4) {
                    out.addAll(List.of("1", "16", "64"));
                }
            }
            case "restore" -> {
                if (args.length == 2) {
                    out.addAll(backupNames());
                } else if (args.length == 3) {
                    out.add("confirm");
                }
            }
            case "machine" -> {
                if (args.length == 2) {
                    out.addAll(List.of("list", "remove", "recover"));
                } else if (args.length == 3 && args[1].equalsIgnoreCase("list")) {
                    Bukkit.getOnlinePlayers().forEach(p -> out.add(p.getName()));
                } else if (args.length == 4 && args[1].equalsIgnoreCase("remove")) {
                    out.add("confirm");
                }
            }
            default -> { }
        }
        return out.stream().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(cur.toLowerCase(Locale.ROOT))).toList();
    }

    private void admin(CommandSender s) {
        if (s instanceof Player p) {
            host.openAdminMenu(p);
        } else {
            lang.send(s, "rpgu.player_only");
        }
    }

    private void reload(CommandSender s) {
        try {
            host.reload();
            lang.send(s, "rpgu.reload.done");
        } catch (RuntimeException e) {
            lang.send(s, "rpgu.reload.error", "error", String.valueOf(e.getMessage()));
        }
    }

    private void give(CommandSender s, String[] a) {
        if (a.length < 2) {
            lang.send(s, "rpgu.usage_give");
            return;
        }
        Player target = Bukkit.getPlayerExact(a[0]);
        if (target == null) {
            lang.send(s, "rpgu.player_offline", "player", a[0]);
            return;
        }
        Optional<DeviceType> type = registry.get(a[1].toLowerCase(Locale.ROOT));
        if (type.isEmpty()) {
            lang.send(s, "rpgu.unknown_type", "type", a[1]);
            return;
        }
        int amount = 1;
        if (a.length > 2) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(a[2])));
            } catch (NumberFormatException e) {
                lang.send(s, "rpgu.usage_give");
                return;
            }
        }
        give(target, items.create(type.get(), amount));
        audit.record(s.getName(), "device.admin.give", type.get().id(), target.getName() + " x" + amount);
        lang.send(s, "rpgu.give.done", "amount", amount, "type", UtilitiesItems.typeName(lang, type.get().id()),
                "player", target.getName());
    }

    /** Al inventario; lo que no cabe, a los pies. Hilo principal. */
    private static void give(Player p, ItemStack item) {
        p.getInventory().addItem(item).values().forEach(left -> p.getWorld().dropItemNaturally(p.getLocation(), left));
    }

    private void inspect(CommandSender s) {
        if (!(s instanceof Player p)) {
            lang.send(s, "rpgu.player_only");
            return;
        }
        Block b = p.getTargetBlockExact(6);
        Optional<Device> d = b == null ? Optional.empty() : index.at(BlockPos.of(b));
        if (d.isEmpty()) {
            lang.send(s, "rpgu.inspect.none");
            return;
        }
        Device x = d.get();
        lang.send(s, "rpgu.inspect.head", "id", x.id, "type", UtilitiesItems.typeName(lang, x.type.id()));
        lang.send(s, "rpgu.inspect.owner", "owner", x.owner);
        lang.send(s, "rpgu.inspect.state", "state", lang.raw("state." + x.state.name()), "busy",
                lang.raw(x.busy ? "rpgu.inspect.busy_yes" : "rpgu.inspect.busy_no"));
        lang.send(s, "rpgu.inspect.data", "data", String.valueOf(x.data));
    }

    private void performance(CommandSender s) {
        var st = scheduler.stats();
        lang.send(s, "rpgu.performance", "active", st.active(), "sleeping", st.sleeping(),
                "micros", st.lastTickNanos() / 1000, "over", st.ticksOverBudget(), "level", scheduler.level().name());
    }

    private void modules(CommandSender s) {
        Map<String, String> m = host.modules();
        if (m.isEmpty()) {
            lang.send(s, "rpgu.modules.none");
        }
        m.forEach((name, info) -> lang.send(s, "rpgu.modules.line", "name", name, "info", info));
    }

    private void integrations(CommandSender s) {
        host.integrations().forEach((name, present) -> lang.send(s,
                present ? "rpgu.integrations.present" : "rpgu.integrations.absent", "name", name));
    }

    private void validate(CommandSender s) {
        List<String> problems = host.validate();
        if (problems.isEmpty()) {
            lang.send(s, "rpgu.validate.ok", "types", registry.ids().size());
        }
        problems.forEach(p -> lang.send(s, "rpgu.validate.problem", "problem", p));
    }

    private void backup(CommandSender s) {
        Backups.backup(db, dataFolder.resolve("backups"), dataFolder, lang.raw("backup.mysql"))
                .whenComplete((path, ex) -> main.execute(() -> {
                    if (ex != null) {
                        Throwable c = ex.getCause() == null ? ex : ex.getCause();
                        lang.send(s, "rpgu.backup.failed", "error", String.valueOf(c.getMessage()));
                        return;
                    }
                    audit.record(s.getName(), "backup", path.getFileName().toString(), "");
                    lang.send(s, "rpgu.backup.done", "name", path.getFileName().toString().replace(".db", ""));
                }));
    }

    private List<String> backupNames() {
        Path dir = dataFolder.resolve("backups");
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> f = Files.list(dir)) {
            return f.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".db"))
                    .map(n -> n.substring(0, n.length() - 3)).filter(Backups::validName).sorted().toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    private void restore(CommandSender s, String[] a) {
        if (a.length == 0) {
            lang.send(s, "rpgu.usage_restore");
            return;
        }
        if (!Backups.restorable(db, dataFolder)) { // solo sustituye <datos>/data.db de SQLite
            lang.send(s, "rpgu.restore.unsupported");
            return;
        }
        if (!backupNames().contains(a[0])) {
            lang.send(s, "rpgu.restore.unknown", "name", a[0]);
            return;
        }
        if (a.length < 2 || !a[1].equalsIgnoreCase("confirm")) {
            lang.send(s, "rpgu.restore.confirm", "name", a[0]);
            return;
        }
        Backups.scheduleRestore(dataFolder, a[0]);
        audit.record(s.getName(), "restore.scheduled", a[0], "");
        lang.send(s, "rpgu.restore.scheduled", "name", a[0]);
    }

    private void machine(CommandSender s, String[] a) {
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        String[] rest = Arrays.copyOfRange(a, Math.min(1, a.length), a.length);
        switch (sub) {
            case "list" -> list(s, rest);
            case "remove" -> remove(s, rest);
            case "recover" -> recover(s, rest);
            default -> lang.send(s, "rpgu.usage_machine");
        }
    }

    private void list(CommandSender s, String[] a) {
        if (a.length == 0) {
            lang.send(s, "rpgu.usage_machine");
            return;
        }
        OfflinePlayer p = Bukkit.getOfflinePlayerIfCached(a[0]);
        if (p == null) {
            lang.send(s, "rpgu.player_unknown", "player", a[0]);
            return;
        }
        repo.byOwner(p.getUniqueId()).whenComplete((rows, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            lang.send(s, "rpgu.machine.list_head", "player", a[0], "count", rows.size());
            rows.forEach(r -> lang.send(s, "rpgu.machine.list_line", "line", RpguCommand.line(lang, r, true)));
        }));
    }

    private static UUID parseId(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void remove(CommandSender s, String[] a) {
        UUID id = a.length == 0 ? null : parseId(a[0]);
        if (id == null) {
            lang.send(s, "rpgu.usage_machine");
            return;
        }
        if (a.length < 2 || !a[1].equalsIgnoreCase("confirm")) {
            lang.send(s, "rpgu.machine.remove_confirm", "id", id);
            return;
        }
        repo.loadById(id).whenComplete((row, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            if (row.isEmpty()) {
                lang.send(s, "rpgu.machine.not_found", "id", id);
                return;
            }
            if (index.byId(id).map(d -> d.busy).orElse(false)) {
                lang.send(s, "rpgu.machine.busy");
                return;
            }
            DeviceRow r = row.get();
            devices.remove(id, r.pos(), r.owner(), registry.get(r.type()).orElse(null))
                    .whenComplete((v, ex2) -> main.execute(() -> {
                        if (ex2 != null) {
                            lang.send(s, "rpgu.db_error");
                            return;
                        }
                        audit.record(s.getName(), "device.admin.remove", id.toString(), r.type() + " " + r.owner());
                        lang.send(s, "rpgu.machine.removed", "id", id);
                    }));
        }));
    }

    private void recover(CommandSender s, String[] a) {
        UUID id = a.length == 0 ? null : parseId(a[0]);
        if (id == null || !(s instanceof Player admin)) {
            lang.send(s, id == null ? "rpgu.usage_machine" : "rpgu.player_only");
            return;
        }
        repo.loadById(id).whenComplete((row, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            if (row.isEmpty()) {
                lang.send(s, "rpgu.machine.not_found", "id", id);
                return;
            }
            DeviceRow r = row.get();
            Optional<DeviceType> type = registry.get(r.type());
            if (type.isEmpty()) {
                lang.send(s, "rpgu.unknown_type", "type", r.type());
                return;
            }
            if (r.pos() == null) { // forma de ítem: el ítem se perdió; solo uno de los dos podrá colocarse
                finishRecover(admin, type.get(), r);
            } else if (r.broken()) {
                recoverPlaced(admin, type.get(), r);
            } else {
                // Colocada y sin marca de rota: solo si en su posición no está el portador (fila obsoleta).
                devices.isStale(id, r.pos(), type.get()).thenAccept(stale -> {
                    if (stale) {
                        recoverPlaced(admin, type.get(), r);
                    } else {
                        lang.send(s, "rpgu.machine.not_recoverable", "id", id);
                    }
                });
            }
        }));
    }

    /** La fila pasa a forma de ítem ANTES de dar nada: si cae aquí, la carga del chunk la reclama. */
    private void recoverPlaced(Player admin, DeviceType type, DeviceRow r) {
        repo.recoverToItemForm(r).whenComplete((ok, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(admin, "rpgu.db_error");
                return;
            }
            if (!ok) { // se movió mientras tanto: no se da nada
                lang.send(admin, "rpgu.machine.not_recoverable", "id", r.id());
                return;
            }
            devices.evict(r.id(), r.pos(), r.owner(), type);
            finishRecover(admin, type, r);
        }));
    }

    private void finishRecover(Player admin, DeviceType type, DeviceRow r) {
        give(admin, items.createBound(type, r.id()));
        audit.record(admin.getName(), "device.admin.recover", r.id().toString(), r.type() + " " + r.owner());
        lang.send(admin, "rpgu.machine.recovered", "id", r.id());
    }

    private void audit(CommandSender s, String[] a) {
        int n = 10;
        if (a.length > 0) {
            try {
                n = Math.max(1, Math.min(50, Integer.parseInt(a[0])));
            } catch (NumberFormatException e) {
                lang.send(s, "rpgu.usage_audit");
                return;
            }
        }
        audit.last(n).whenComplete((lines, ex) -> main.execute(() -> {
            if (ex != null) {
                lang.send(s, "rpgu.db_error");
                return;
            }
            if (lines.isEmpty()) {
                lang.send(s, "rpgu.audit.empty");
            }
            lines.forEach(l -> lang.send(s, "rpgu.audit.line", "line", l));
        }));
    }
}
