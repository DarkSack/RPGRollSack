package com.sack.rpgroll.structures.command;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.structures.StructuresPlugin;
import com.sack.rpgroll.structures.catalog.Problem;
import com.sack.rpgroll.structures.catalog.StructureDefinition;
import com.sack.rpgroll.structures.catalog.StructureLoader;
import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.common.structure.BlockSources;
import com.sack.rpgroll.common.structure.SourceBlock;
import com.sack.rpgroll.structures.config.WorkbenchSettings;
import com.sack.rpgroll.structures.editor.Exporter;
import com.sack.rpgroll.structures.editor.MaterialEstimator;
import com.sack.rpgroll.structures.editor.SelectionSource;
import com.sack.rpgroll.structures.editor.StructureWriter;
import com.sack.rpgroll.structures.gui.admin.AdminEditMenu;
import com.sack.rpgroll.structures.gui.admin.AdminListMenu;
import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import com.sack.rpgroll.structures.integration.Integrations;
import com.sack.rpgroll.structures.project.Project;
import com.sack.rpgroll.structures.workbench.WorkbenchStamp;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.structure.Structure;
import org.bukkit.structure.StructureManager;
import org.bukkit.util.BlockVector;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.regex.Pattern;
import java.util.zip.ZipException;

/**
 * {@code /structuresadmin give <jugador> <nivel> [cantidad]}, {@code reload}, {@code validate}, {@code integrations},
 * {@code debug <id-de-obra | jugador>}, {@code delete <id-de-construcción>} y el editor: {@code create <id>},
 * {@code import <archivo>}, {@code export <id>}, {@code publish <id>} y {@code edit [id]} (menús).
 */
public final class StructuresAdminCommand implements CommandExecutor, TabCompleter {

    public static final String PERM_GIVE = "rpgrollstructures.admin.give";
    public static final String PERM_RELOAD = "rpgrollstructures.admin.reload";
    public static final String PERM_VALIDATE = "rpgrollstructures.admin.validate";
    public static final String PERM_ADMIN = "rpgrollstructures.admin";
    public static final String PERM_CREATE = "rpgrollstructures.admin.create";

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]+");

    private static final List<String> TIERS = List.of("constructor", "ingeniero", "arquitecto");

    private final StructuresPlugin plugin;

    public StructuresAdminCommand(StructuresPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        LangManager lang = plugin.lang();
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "give" -> give(sender, lang, Arrays.copyOfRange(args, 1, args.length));
            case "reload" -> reload(sender, lang);
            case "validate" -> validate(sender, lang);
            case "integrations" -> integrations(sender, lang);
            case "debug" -> debug(sender, lang, args.length > 1 ? args[1] : null);
            case "delete" -> delete(sender, lang, args.length > 1 ? args[1] : null);
            case "create", "import", "export", "publish", "edit" -> editor(sender, lang, sub, args.length > 1 ? args[1] : null);
            default -> lang.send(sender, "admin.usage");
        }
        return true;
    }

    private void give(CommandSender sender, LangManager lang, String[] args) {
        if (!sender.hasPermission(PERM_GIVE)) {
            lang.send(sender, "admin.no_permission");
            return;
        }
        GiveArgs.Result parsed = GiveArgs.parse(args);
        if (!parsed.ok()) {
            lang.send(sender, parsed.error());
            return;
        }
        GiveArgs g = parsed.args();
        Player target = Bukkit.getPlayerExact(g.player());
        if (target == null) {
            lang.send(sender, "admin.give.offline", "player", g.player());
            return;
        }
        String tier = g.tier().name().toLowerCase(Locale.ROOT);
        plugin.issuer().issue(g.tier(), g.amount()).whenComplete((stamps, err) -> {
            if (err != null) {
                plugin.getLogger().log(Level.SEVERE, "No se pudieron emitir las mesas", err);
                lang.send(sender, "admin.give.error");
                return;
            }
            // La base pudo tardar: si el jugador se fue (o volvió a entrar con otro objeto), no se le da a un fantasma.
            Player now = Bukkit.getPlayer(target.getUniqueId());
            if (now == null) {
                lang.send(sender, "admin.give.offline", "player", g.player());
                return;
            }
            for (WorkbenchStamp stamp : stamps) {
                ItemStack item = plugin.itemFor(stamp);
                Map<Integer, ItemStack> rest = now.getInventory().addItem(item);
                rest.values().forEach(r -> now.getWorld().dropItemNaturally(now.getLocation(), r));
            }
            lang.send(sender, "admin.give.done", "amount", g.amount(), "tier", tier, "player", now.getName());
        });
    }

    private void reload(CommandSender sender, LangManager lang) {
        if (!sender.hasPermission(PERM_RELOAD)) {
            lang.send(sender, "admin.no_permission");
            return;
        }
        Consumer<String> done = key -> plugin.lang().send(sender, key);
        try {
            plugin.reloadAll();
            done.accept("admin.reload.done");
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Fallo al recargar", e);
            done.accept("admin.reload.error");
        }
    }

    /** Una línea por integración: ✔ activa o ✘ con su motivo. */
    private void integrations(CommandSender sender, LangManager lang) {
        if (!sender.hasPermission(PERM_ADMIN)) {
            lang.send(sender, "admin.no_permission");
            return;
        }
        for (Integrations.Status st : plugin.integrations().report()) {
            lang.send(sender, "integrations.line", "mark", st.active() ? "✔" : "✘", "plugin", st.hook().plugin(),
                    "reason", st.reasonKey() == null ? "" : lang.raw(st.reasonKey()));
        }
    }

    /**
     * Estado de una obra (por id) o de las obras activas de un jugador (conectado, o desconectado si el servidor lo
     * recuerda): estado, cursor/total, colocados, saltados, motivo, mesa, mundo y origen.
     */
    private void debug(CommandSender sender, LangManager lang, String target) {
        if (!sender.hasPermission(PERM_ADMIN)) {
            lang.send(sender, "admin.no_permission");
            return;
        }
        if (target == null) {
            lang.send(sender, "admin.debug.usage");
            return;
        }
        List<Project> found;
        UUID id = parseUuid(target);
        if (id != null) {
            found = plugin.projects().byId(id).map(List::of).orElse(List.of());
        } else {
            Player online = Bukkit.getPlayerExact(target);
            UUID owner = online != null ? online.getUniqueId()
                    : Optional.ofNullable(Bukkit.getOfflinePlayerIfCached(target)).map(OfflinePlayer::getUniqueId)
                            .orElse(null);
            found = owner == null ? List.of() : plugin.projects().ofPlayer(owner);
        }
        if (found.isEmpty()) {
            lang.send(sender, "admin.debug.none", "target", target);
            return;
        }
        for (Project p : found) {
            lang.send(sender, "admin.debug.header", "id", p.id(), "structure", p.structure(), "state",
                    p.state().name());
            lang.send(sender, "admin.debug.progress", "cursor", p.cursor(), "total", p.total(), "placed", p.placed(),
                    "skipped", p.skipped());
            lang.send(sender, "admin.debug.reason", "reason", p.error() == null ? "-" : p.error());
            lang.send(sender, "admin.debug.where", "bench", p.bench(), "world", p.world(), "x", p.x(), "y", p.y(),
                    "z", p.z());
        }
    }

    /** Borra el registro de una construcción terminada y llama al {@code onRemoved} de su módulo; los bloques quedan. */
    private void delete(CommandSender sender, LangManager lang, String target) {
        if (!sender.hasPermission(PERM_ADMIN)) {
            lang.send(sender, "admin.no_permission");
            return;
        }
        UUID id = target == null ? null : parseUuid(target);
        if (id == null) {
            lang.send(sender, "admin.delete.usage");
            return;
        }
        // El futuro se completa en el hilo principal.
        plugin.modules().remove(id).whenComplete((ok, err) -> {
            if (err != null) {
                plugin.getLogger().log(Level.SEVERE, "No se pudo borrar la construcción " + id, err);
                lang.send(sender, "admin.delete.error");
            } else {
                lang.send(sender, ok ? "admin.delete.done" : "admin.delete.none", "id", id);
            }
        });
    }

    /** Editor: {@code create}, {@code import}, {@code export}, {@code publish} y {@code edit}; en el hilo principal. */
    private void editor(CommandSender sender, LangManager lang, String sub, String arg) {
        if (!sender.hasPermission(PERM_CREATE)) {
            lang.send(sender, "admin.no_permission");
            return;
        }
        if (sub.equals("edit")) {
            edit(sender, lang, arg);
            return;
        }
        if (arg == null) {
            lang.send(sender, "admin." + sub + ".usage");
            return;
        }
        try {
            switch (sub) {
                case "create" -> create(sender, lang, arg.toLowerCase(Locale.ROOT));
                case "import" -> importFile(sender, lang, arg);
                case "export" -> export(sender, lang, arg.toLowerCase(Locale.ROOT));
                default -> publish(plugin, sender, arg.toLowerCase(Locale.ROOT));
            }
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Falló /structuresadmin " + sub + " " + arg, e);
            lang.send(sender, "admin.editor.error");
        }
    }

    /** Toma la selección de WorldEdit; tamaño y mundo se comprueban antes de leer ningún bloque. */
    private void create(CommandSender sender, LangManager lang, String id) throws IOException {
        if (!(sender instanceof Player p)) {
            lang.send(sender, "admin.create.players-only");
            return;
        }
        File schem = new File(folder("schematics"), id + ".nbt");
        if (!free(sender, lang, id, schem)) {
            return;
        }
        SelectionSource.Result r = SelectionSource.of(p);
        if (r.reason() != null) {
            lang.send(sender, r.reason());
            return;
        }
        SelectionSource.Selection sel = r.selection();
        String why = SelectionSource.refusal(sel, p.getWorld().getName(), sizes());
        if (why != null) {
            WorkbenchSettings.Size max = sizes().get(WorkbenchTier.ARQUITECTO);
            lang.send(sender, why, "size", sizeText(sel.size()), "max", sizeText(max));
            return;
        }
        StructureManager manager = Bukkit.getStructureManager();
        Structure structure = manager.createStructure();
        // Con el tamaño explícito (esquinas incluidas): fill(esquina, esquina) deja fuera la última fila.
        structure.fill(new Location(p.getWorld(), sel.minX(), sel.minY(), sel.minZ()),
                new BlockVector(sel.size().width(), sel.size().height(), sel.size().length()), false);
        schem.getParentFile().mkdirs();
        manager.saveStructure(schem, structure);
        writeDraft(sender, lang, id, schem, () -> BlockSources.read(schem));
    }

    /** Un zip de export, o un .nbt/.schem suelto que pasa a ser borrador (id = nombre del archivo). */
    private void importFile(CommandSender sender, LangManager lang, String name) throws IOException {
        File dir = folder("import");
        File f = new File(dir, name);
        if (!f.getCanonicalPath().startsWith(dir.getCanonicalPath() + File.separator) || !f.isFile()) {
            lang.send(sender, "admin.import.missing", "file", name);
            return;
        }
        String lower = f.getName().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".zip")) {
            String id;
            try {
                id = Exporter.importZip(f, folder("structures"), folder("schematics"));
            } catch (IllegalStateException | IllegalArgumentException | ZipException e) {
                lang.send(sender, "admin.import.refused", "reason", String.valueOf(e.getMessage()));
                return;
            }
            // Copiada no es cargada: con una categoría que este servidor no tiene, el catálogo la deja fuera.
            StructureLoader.LoadResult r = plugin.loadCatalog();
            if (r.valid().stream().anyMatch(d -> d.id().equals(id))
                    || reportProblems(lang, sender, r, id, "admin.import.problems")) {
                lang.send(sender, "admin.import.done", "id", id);
            }
            return;
        }
        int dot = lower.lastIndexOf('.');
        String ext = dot < 0 ? "" : lower.substring(dot);
        if (!ext.equals(".nbt") && !ext.equals(".schem") && !ext.equals(".schematic")) {
            lang.send(sender, "admin.import.refused", "reason", lang.raw("admin.import.format"));
            return;
        }
        String id = lower.substring(0, dot);
        File schem = new File(folder("schematics"), id + ext);
        if (!free(sender, lang, id, schem)) {
            return;
        }
        BlockSource src;
        try {
            src = BlockSources.read(f); // un .schem necesita WorldEdit o FAWE: sin ellos, el motivo lo dice
        } catch (IOException | RuntimeException e) {
            lang.send(sender, "admin.import.refused", "reason", String.valueOf(e.getMessage()));
            return;
        }
        WorkbenchSettings.Size size = new WorkbenchSettings.Size(src.width(), src.height(), src.length());
        if (StructureWriter.tierFor(size, sizes()).isEmpty()) {
            lang.send(sender, "admin.create.too-big", "size", sizeText(size),
                    "max", sizeText(sizes().get(WorkbenchTier.ARQUITECTO)));
            return;
        }
        schem.getParentFile().mkdirs();
        Files.copy(f.toPath(), schem.toPath());
        writeDraft(sender, lang, id, schem, () -> src);
    }

    private void export(CommandSender sender, LangManager lang, String id) throws IOException {
        File out = new File(folder("exports"), id + ".zip");
        try {
            Exporter.export(folder("structures"), folder("schematics"), id, out);
        } catch (IllegalArgumentException e) {
            lang.send(sender, "admin.export.missing", "reason", e.getMessage());
            return;
        }
        lang.send(sender, "admin.export.done", "id", id, "file", "exports/" + out.getName());
    }

    /** Sin id abre la lista del editor; con id, el editor de structures/<id>.yml (aunque hoy no cargue). */
    private void edit(CommandSender sender, LangManager lang, String arg) {
        if (!(sender instanceof Player p)) {
            lang.send(sender, "admin.edit.players-only");
            return;
        }
        if (arg == null) {
            new AdminListMenu(p, plugin, 0).open();
            return;
        }
        String id = arg.toLowerCase(Locale.ROOT);
        if (!ID.matcher(id).matches() || !new File(folder("structures"), id + ".yml").isFile()) {
            lang.send(sender, "admin.publish.unknown", "id", id);
            return;
        }
        new AdminEditMenu(p, plugin, id).open();
    }

    /** Valida con todo el catálogo; con problemas en su archivo los lista y no publica. También el botón Publicar. */
    public static void publish(StructuresPlugin plugin, CommandSender sender, String id) throws IOException {
        LangManager lang = plugin.lang();
        StructureLoader.LoadResult r = plugin.scanCatalog();
        if (!reportProblems(lang, sender, r, id, "admin.publish.problems")) {
            return;
        }
        if (r.valid().stream().noneMatch(d -> d.id().equals(id))) {
            lang.send(sender, "admin.publish.unknown", "id", id);
            return;
        }
        StructureWriter.publish(new File(plugin.getDataFolder(), "structures/" + id + ".yml"));
        plugin.loadCatalog();
        lang.send(sender, "admin.publish.done", "id", id);
    }

    /** Lista los problemas de {@code <id>.yml} en {@code r} tras {@code headerKey}; true si no tiene ninguno. */
    public static boolean reportProblems(LangManager lang, CommandSender sender, StructureLoader.LoadResult r,
                                         String id, String headerKey) {
        List<Problem> mine = r.problems().stream().filter(p -> p.file().equals(id + ".yml")).toList();
        if (mine.isEmpty()) {
            return true;
        }
        lang.send(sender, headerKey, "id", id, "problems", mine.size());
        for (Problem p : mine) {
            lang.send(sender, "admin.validate.problem", "file", p.file(), "key", p.key(), "reason", p.reason());
        }
        return false;
    }

    interface Blocks {
        BlockSource read() throws IOException;
    }

    /**
     * Escribe structures/<id>.yml como borrador y recarga; si falla o no tiene ningún bloque (todo aire), quita el
     * esquemático recién puesto.
     */
    void writeDraft(CommandSender sender, LangManager lang, String id, File schem, Blocks blocks)
            throws IOException {
        LinkedHashMap<String, Integer> mats;
        WorkbenchTier tier;
        String category;
        try {
            BlockSource src = blocks.read();
            mats = MaterialEstimator.estimate(src.blocks().stream().map(SourceBlock::data).toList());
            if (mats.isEmpty()) { // todo aire: el cargador rechazaría el borrador
                Files.deleteIfExists(schem.toPath());
                lang.send(sender, "admin.create.empty", "id", id);
                return;
            }
            WorkbenchSettings.Size size = new WorkbenchSettings.Size(src.width(), src.height(), src.length());
            tier = StructureWriter.tierFor(size, sizes()).orElseThrow();
            category = plugin.categories().categories().getFirst().id();
            StructureWriter.draft(id, schem.getName(), mats, tier.level(), category)
                    .save(new File(folder("structures"), id + ".yml"));
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(schem.toPath());
            throw e;
        }
        plugin.loadCatalog();
        lang.send(sender, "admin.create.done", "id", id, "tier", tier.level(), "materials", mats.size(),
                "category", category);
    }

    /** El id es válido y ni su YAML ni {@code schem} existen (no se pisa nada). */
    private boolean free(CommandSender sender, LangManager lang, String id, File schem) {
        if (!ID.matcher(id).matches()) {
            lang.send(sender, "admin.editor.bad-id", "id", id);
            return false;
        }
        if (new File(folder("structures"), id + ".yml").exists() || schem.exists()) {
            lang.send(sender, "admin.editor.exists", "id", id);
            return false;
        }
        return true;
    }

    private File folder(String name) {
        File f = new File(plugin.getDataFolder(), name);
        f.mkdirs();
        return f;
    }

    private Map<WorkbenchTier, WorkbenchSettings.Size> sizes() {
        Map<WorkbenchTier, WorkbenchSettings.Size> out = new EnumMap<>(WorkbenchTier.class);
        plugin.workbench().tiers().forEach((t, ts) -> out.put(t, ts.maxSize()));
        return out;
    }

    private static String sizeText(WorkbenchSettings.Size s) {
        return s.width() + "×" + s.height() + "×" + s.length();
    }

    private static UUID parseUuid(String s) {
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Vuelve a leer structures/ sin cambiar el catálogo en uso y lista cada problema con archivo, clave y motivo. */
    private void validate(CommandSender sender, LangManager lang) {
        if (!sender.hasPermission(PERM_VALIDATE)) {
            lang.send(sender, "admin.no_permission");
            return;
        }
        StructureLoader.LoadResult r;
        try {
            r = plugin.scanCatalog();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Fallo al validar las estructuras", e);
            lang.send(sender, "admin.validate.error");
            return;
        }
        if (r.problems().isEmpty()) {
            lang.send(sender, "admin.validate.ok", "valid", r.valid().size());
            return;
        }
        lang.send(sender, "admin.validate.header", "valid", r.valid().size(), "problems", r.problems().size());
        for (Problem p : r.problems()) {
            lang.send(sender, "admin.validate.problem", "file", p.file(), "key", p.key(), "reason", p.reason());
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean give = sender.hasPermission(PERM_GIVE);
        if (args.length == 1) {
            List<String> subs = new ArrayList<>();
            if (give) {
                subs.add("give");
            }
            if (sender.hasPermission(PERM_RELOAD)) {
                subs.add("reload");
            }
            if (sender.hasPermission(PERM_VALIDATE)) {
                subs.add("validate");
            }
            if (sender.hasPermission(PERM_ADMIN)) {
                subs.add("integrations");
                subs.add("debug");
                subs.add("delete");
            }
            if (sender.hasPermission(PERM_CREATE)) {
                subs.addAll(List.of("create", "import", "export", "publish", "edit"));
            }
            return subs;
        }
        if (args.length == 2 && sender.hasPermission(PERM_CREATE)) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("export") || sub.equals("publish") || sub.equals("edit")) {
                return plugin.structures().all().stream().filter(d -> !sub.equals("publish") || d.draft())
                        .map(StructureDefinition::id).toList();
            }
            if (sub.equals("import")) {
                String[] names = new File(plugin.getDataFolder(), "import").list((d, n) -> n.matches("(?i).+\\.(zip|nbt|schem|schematic)"));
                return names == null ? List.of() : List.of(names);
            }
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("debug") && sender.hasPermission(PERM_ADMIN)) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        if (give && args.length >= 2 && args[0].equalsIgnoreCase("give")) {
            if (args.length == 2) {
                return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
            }
            if (args.length == 3) {
                return TIERS;
            }
            if (args.length == 4) {
                return List.of("1", "8", "64");
            }
        }
        return List.of();
    }
}
