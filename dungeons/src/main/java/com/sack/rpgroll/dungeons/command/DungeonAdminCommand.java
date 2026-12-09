package com.sack.rpgroll.dungeons.command;

import com.sack.rpgroll.util.ComponentUtils;
import com.sack.rpgroll.common.command.Senders;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.dungeons.access.DungeonNpcs;
import com.sack.rpgroll.dungeons.access.Portal;
import com.sack.rpgroll.dungeons.access.PortalStore;
import com.sack.rpgroll.dungeons.access.PortalWand;
import com.sack.rpgroll.dungeons.instance.InstanceManager;
import com.sack.rpgroll.dungeons.instance.Plot;
import com.sack.rpgroll.dungeons.instance.TemplateCapture;
import com.sack.rpgroll.dungeons.instance.TemplateStore;
import com.sack.rpgroll.dungeons.core.DungeonBounds;
import com.sack.rpgroll.dungeons.core.DungeonCheckpointPolicy;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.dungeons.core.DungeonManager;
import com.sack.rpgroll.dungeons.core.DungeonPoint;
import com.sack.rpgroll.dungeons.core.DungeonReviveConfig;
import com.sack.rpgroll.dungeons.core.DungeonValidator;
import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.dungeons.gui.DungeonBrowserGUI;
import com.sack.rpgroll.dungeons.gui.StructureLibraryGUI;
import com.sack.rpgroll.dungeons.gui.editor.DungeonEditorHubGUI;
import com.sack.rpgroll.dungeons.gui.editor.DungeonEditorSession;
import com.sack.rpgroll.dungeons.structure.StructureDefinition;
import com.sack.rpgroll.dungeons.structure.StructureImportService;
import com.sack.rpgroll.dungeons.structure.StructureLibrary;
import com.sack.rpgroll.dungeons.structure.StructurePasteEngine;
import com.sack.rpgroll.dungeons.structure.StructureSourceType;
import com.sack.rpgroll.util.TabCompleteUtil;

import com.sack.rpgroll.dungeons.natural.NaturalDefinition;
import com.sack.rpgroll.dungeons.natural.NaturalService;
import com.sack.rpgroll.dungeons.natural.NaturalStatus;
import com.sack.rpgroll.dungeons.natural.datapack.DatapackContent;
import com.sack.rpgroll.dungeons.natural.site.SiteStore;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.generator.structure.Structure;
import org.bukkit.util.StructureSearchResult;
import org.bukkit.block.structure.Mirror;
import org.bukkit.block.structure.StructureRotation;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntSupplier;

/** /dungeonadmin create|reload|validate|forcestop|browser|editor|structure|natural|instance|portal|npc */
public class DungeonAdminCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS =
            List.of("create", "reload", "validate", "forcestop", "browser", "editor", "structure", "natural",
                    "instance", "portal", "npc");
    private static final List<String> PORTAL_SUBCOMMANDS = List.of("wand", "set", "remove", "list");
    private static final List<String> NPC_SUBCOMMANDS = List.of("create", "remove");
    private static final List<String> INSTANCE_SUBCOMMANDS = List.of("capture", "list", "reset");
    private static final List<String> STRUCTURE_SUBCOMMANDS =
            List.of("list", "info", "paste", "import", "importschem", "browser");
    private static final List<String> NATURAL_SUBCOMMANDS = List.of("list", "locate");
    /** Radio de búsqueda de {@code natural locate}, en chunks. */
    private static final int LOCATE_RADIUS = 100;

    private static final String PERMISSION = "rpgrolldungeons.admin.*";

    private final DungeonManager dungeonManager;
    private final DungeonEngine engine;
    private final ChatPromptManager chatPromptManager;
    private final Plugin plugin;
    private final StructureLibrary structureLibrary;
    private final StructurePasteEngine structurePasteEngine;
    private final StructureImportService structureImportService;
    private final NaturalService naturalService;
    private final SiteStore siteStore;
    /** Relee las ruinas naturales y devuelve cuántas hay. */
    private final IntSupplier reloadNaturals;
    private final LangManager lang;
    /** Nulos sin mazmorras instanciadas. */
    private InstanceManager instances;
    private TemplateStore templates;
    private PortalStore portals;
    private PortalWand wand;

    public DungeonAdminCommand(DungeonManager dungeonManager, DungeonEngine engine,
            ChatPromptManager chatPromptManager, Plugin plugin, StructureLibrary structureLibrary,
            StructurePasteEngine structurePasteEngine, StructureImportService structureImportService,
            NaturalService naturalService, SiteStore siteStore, IntSupplier reloadNaturals) {
        this.reloadNaturals = reloadNaturals;
        this.naturalService = naturalService;
        this.siteStore = siteStore;
        this.dungeonManager = dungeonManager;
        this.engine = engine;
        this.chatPromptManager = chatPromptManager;
        this.plugin = plugin;
        this.structureLibrary = structureLibrary;
        this.structurePasteEngine = structurePasteEngine;
        this.structureImportService = structureImportService;
        this.lang = chatPromptManager.lang();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {

        if (!sender.hasPermission(PERMISSION)) {
            lang.send(sender, "command.dungeonadmin.no_permission");
            return true;
        }

        if (args.length < 1) {
            sendUsage(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "create" -> handleCreate(sender, args);
            case "reload" -> handleReload(sender);
            case "validate" -> handleValidate(sender, args);
            case "forcestop" -> handleForceStop(sender, args);
            case "browser" -> handleBrowser(sender);
            case "editor" -> handleEditor(sender, args);
            case "structure" -> handleStructure(sender, args);
            case "natural" -> handleNatural(sender, args);
            case "instance" -> handleInstance(sender, args);
            case "portal" -> handlePortal(sender, args);
            case "npc" -> handleNpc(sender, args);
            default -> sendUsage(sender);
        }

        return true;
    }

    public void useInstances(InstanceManager instances, TemplateStore templates) {
        this.instances = instances;
        this.templates = templates;
    }

    public void useAccess(PortalStore portals, PortalWand wand) {
        this.portals = portals;
        this.wand = wand;
    }

    // ============ portal wand|set|remove|list, npc create|remove ============

    private void handlePortal(CommandSender sender, String[] args) {

        String sub = args.length < 2 ? "" : args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> {
                if (portals.list().isEmpty()) {
                    lang.send(sender, "command.dungeonadmin.portal.list_empty");
                }
                portals.list().forEach(p -> lang.send(sender, "command.dungeonadmin.portal.list_entry", "id", p.id(),
                        "dungeon", p.dungeonId(), "world", p.world(), "min", p.minX() + " " + p.minY() + " " + p.minZ(),
                        "max", p.maxX() + " " + p.maxY() + " " + p.maxZ()));
            }
            case "remove" -> {
                if (args.length < 3) {
                    lang.send(sender, "command.dungeonadmin.portal.usage");
                } else {
                    lang.send(sender, portals.remove(args[2]) ? "command.dungeonadmin.portal.removed"
                            : "command.dungeonadmin.portal.not_found", "id", args[2]);
                }
            }
            case "wand", "set" -> {
                if (!(Senders.asPlayer(sender) instanceof Player player)) {
                    lang.send(sender, "command.dungeonadmin.portal.players_only");
                    return;
                }
                if (sub.equals("wand")) {
                    wand.give(player);
                    lang.send(player, "command.dungeonadmin.portal.wand");
                    return;
                }
                if (args.length < 4) {
                    lang.send(player, "command.dungeonadmin.portal.usage");
                    return;
                }
                if (dungeonManager.get(args[3]).isEmpty()) {
                    lang.send(player, "command.dungeonadmin.not_found", "id", args[3]);
                    return;
                }
                int[][] corners = wand.selection(player).orElse(null);
                if (corners == null) {
                    lang.send(player, "command.dungeonadmin.portal.no_selection");
                    return;
                }
                portals.add(new Portal(args[2], args[3], player.getWorld().getName(), corners[0][0], corners[0][1],
                        corners[0][2], corners[1][0], corners[1][1], corners[1][2]));
                lang.send(player, "command.dungeonadmin.portal.set", "id", args[2], "dungeon", args[3]);
            }
            default -> lang.send(sender, "command.dungeonadmin.portal.usage");
        }
    }

    private void handleNpc(CommandSender sender, String[] args) {

        if (!(Senders.asPlayer(sender) instanceof Player player)) {
            lang.send(sender, "command.dungeonadmin.portal.players_only");
            return;
        }
        String sub = args.length < 2 ? "" : args[1].toLowerCase(Locale.ROOT);
        if (sub.equals("create") && args.length >= 3) {
            DungeonDefinition definition = dungeonManager.get(args[2]).orElse(null);
            if (definition == null) {
                lang.send(player, "command.dungeonadmin.not_found", "id", args[2]);
                return;
            }
            DungeonNpcs.create(player.getLocation(), definition);
            lang.send(player, "command.dungeonadmin.npc.created", "id", definition.id());
        } else if (sub.equals("remove")) {
            DungeonNpcs.nearest(player.getLocation(), 4).ifPresentOrElse(npc -> {
                npc.remove();
                lang.send(player, "command.dungeonadmin.npc.removed");
            }, () -> lang.send(player, "command.dungeonadmin.npc.none_near"));
        } else {
            lang.send(player, "command.dungeonadmin.npc.usage");
        }
    }

    // ============ instance capture|list|reset ============

    private void handleInstance(CommandSender sender, String[] args) {

        String sub = args.length < 2 ? "" : args[1].toLowerCase(Locale.ROOT);
        if (sub.equals("capture")) {
            handleInstanceCapture(sender, args);
            return;
        }
        if (!sub.equals("list") && !sub.equals("reset")) {
            lang.send(sender, "command.dungeonadmin.instance.usage");
            return;
        }
        if (instances == null) {
            lang.send(sender, "command.dungeonadmin.instance.unavailable");
            return;
        }
        if (sub.equals("list")) {
            handleInstanceList(sender);
        } else if (args.length < 3) {
            lang.send(sender, "command.dungeonadmin.instance.reset_usage");
        } else {
            lang.send(sender, "command.dungeonadmin.instance.reset_ok", "count", instances.reset(args[2]));
        }
    }

    /** Sin {@code confirm} solo avisa: capturar una región grande traba el servidor un momento. */
    private void handleInstanceCapture(CommandSender sender, String[] args) {

        if (args.length < 3) {
            lang.send(sender, "command.dungeonadmin.instance.usage");
            return;
        }
        DungeonDefinition definition = dungeonManager.get(args[2]).orElse(null);
        if (definition == null) {
            lang.send(sender, "command.dungeonadmin.not_found", "id", args[2]);
            return;
        }
        if (definition.bounds().isEmpty()) {
            lang.send(sender, "command.dungeonadmin.instance.capture_no_bounds", "id", definition.id());
            return;
        }

        String name = definition.instance() != null ? definition.instance().template() : definition.id() + ".nbt";
        java.nio.file.Path file = templates == null
                ? plugin.getDataFolder().toPath().resolve("instances").resolve("templates").resolve(name)
                : templates.file(name);
        if (file == null) {
            lang.send(sender, "command.dungeonadmin.instance.capture_failed", "id", definition.id(), "error", name);
            return;
        }
        int[] size = definition.bounds().blockSize();
        long blocks = (long) size[0] * size[1] * size[2];

        if (args.length < 4 || !args[3].equalsIgnoreCase("confirm")) {
            lang.send(sender, "command.dungeonadmin.instance.capture_warn", "id", definition.id(), "blocks", blocks,
                    "file", name);
            return;
        }
        try {
            long ms = TemplateCapture.capture(definition.bounds(), file.toFile());
            lang.send(sender, "command.dungeonadmin.instance.capture_ok", "file", name, "ms", ms);
        } catch (java.io.IOException | RuntimeException e) {
            lang.send(sender, "command.dungeonadmin.instance.capture_failed", "id", definition.id(), "error",
                    String.valueOf(e.getMessage()));
        }
    }

    private void handleInstanceList(CommandSender sender) {

        List<Plot> plots = instances.plots();
        if (plots.isEmpty()) {
            lang.send(sender, "command.dungeonadmin.instance.list_empty");
            return;
        }
        for (Plot plot : plots) {
            var session = plot.sessionId() == null ? java.util.Optional.<com.sack.rpgroll.dungeons.engine.DungeonSession>empty()
                    : engine.session(plot.sessionId());
            String leader = session.map(s -> s.leaderId()).map(Bukkit::getOfflinePlayer)
                    .map(p -> p.getName() == null ? p.getUniqueId().toString() : p.getName()).orElse("-");
            String room = session.map(s -> String.valueOf(s.currentRoomIndex() + 1)).orElse("-");
            lang.send(sender, "command.dungeonadmin.instance.list_entry", "index", plot.index(), "dungeon",
                    plot.dungeonId(), "state", plot.state().name().toLowerCase(Locale.ROOT), "leader", leader,
                    "room", room);
        }
    }

    private void sendUsage(CommandSender sender) {
        lang.send(sender, "command.dungeonadmin.usage");
    }

    private void handleCreate(CommandSender sender, String[] args) {

        if (args.length < 2) {
            lang.send(sender, "command.dungeonadmin.create.usage");
            return;
        }

        String id = args[1].toLowerCase(Locale.ROOT);

        if (dungeonManager.exists(id)) {
            lang.send(sender, "command.dungeonadmin.create.id_taken");
            return;
        }

        DungeonDefinition definition = new DungeonDefinition(id, "misc", id, "STONE_BRICKS", "", 1, 15, 1, 5, 0,
                true, List.of(), new DungeonPoint("world", 0, 64, 0, 0, 0), DungeonBounds.none(), List.of(),
                List.of(DungeonDifficulty.defaultNormal()), DungeonCheckpointPolicy.defaultPolicy(),
                DungeonReviveConfig.none(), List.of(), java.util.Map.of());

        dungeonManager.register(definition);
        lang.send(sender, "command.dungeonadmin.create.ok", "id", id);

        if (Senders.asPlayer(sender) instanceof Player player) {
            new DungeonEditorHubGUI(player,
                    new DungeonEditorSession(definition, dungeonManager, chatPromptManager, plugin)).open();
        }
    }

    private void handleReload(CommandSender sender) {
        plugin.reloadConfig();
        dungeonManager.reload();
        structureLibrary.reload();
        int naturals = reloadNaturals.getAsInt();
        lang.reload(plugin.getConfig().getString("language", "es"));
        lang.send(sender, "command.dungeonadmin.reload.ok", "dungeons", dungeonManager.count(),
                "structures", structureLibrary.count(), "naturals", naturals);
    }

    /** Sin id revisa todas las mazmorras y ruinas naturales; con id, la mazmorra o la natural con ese id. */
    private void handleValidate(CommandSender sender, String[] args) {

        Map<String, List<DungeonValidator.Problem>> targets = new LinkedHashMap<>();
        dungeonManager.getAll().stream()
                .filter(d -> args.length < 2 || d.id().equals(args[1]))
                .sorted((a, b) -> a.id().compareToIgnoreCase(b.id()))
                .forEach(d -> targets.put(d.id(), engine.getValidator().validate(d)));
        naturalService.all().stream()
                .filter(n -> args.length < 2 || n.id().equals(args[1]))
                .sorted((a, b) -> a.id().compareToIgnoreCase(b.id()))
                .forEach(n -> targets.put(n.id(), naturalProblems(n)));

        if (args.length >= 2 && targets.isEmpty()) {
            lang.send(sender, "command.dungeonadmin.not_found", "id", args[1]);
            return;
        }

        int clean = 0;

        for (Map.Entry<String, List<DungeonValidator.Problem>> target : targets.entrySet()) {

            List<DungeonValidator.Problem> problems = target.getValue();
            if (problems.isEmpty()) {
                clean++;
                continue;
            }

            lang.send(sender, "command.dungeonadmin.validate.header", "id", target.getKey(), "count", problems.size());
            problems.forEach(problem -> sender.sendMessage(lang
                    .component(problem.blocking() ? "command.dungeonadmin.validate.blocking"
                            : "command.dungeonadmin.validate.warning")
                    .append(lang.component("validate." + problem.key(), problem.args()))));
        }

        lang.send(sender, "command.dungeonadmin.validate.summary", "clean", clean, "count", targets.size());
    }

    private List<DungeonValidator.Problem> naturalProblems(NaturalDefinition natural) {
        List<DungeonValidator.Problem> problems = new ArrayList<>(naturalService.validator().validate(natural));
        if (naturalService.status(natural.id()) == NaturalStatus.PENDING_RESTART) {
            problems.add(new DungeonValidator.Problem(false, "natural-pending-restart"));
        }
        return problems;
    }

    private void handleNatural(CommandSender sender, String[] args) {
        String sub = args.length < 2 ? "" : args[1].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> handleNaturalList(sender);
            case "locate" -> handleNaturalLocate(sender, args);
            default -> lang.send(sender, "command.dungeonadmin.natural.usage");
        }
    }

    private void handleNaturalList(CommandSender sender) {
        List<NaturalDefinition> naturals = naturalService.all().stream()
                .sorted((a, b) -> a.id().compareToIgnoreCase(b.id())).toList();
        lang.send(sender, "command.dungeonadmin.natural.list.header", "count", naturals.size());
        for (NaturalDefinition n : naturals) {
            String status = lang.raw(switch (naturalService.status(n.id())) {
                case ACTIVE -> "command.dungeonadmin.natural.status.active";
                case PENDING_RESTART -> "command.dungeonadmin.natural.status.pending_restart";
                case DISABLED -> "command.dungeonadmin.natural.status.disabled";
            });
            lang.send(sender, "command.dungeonadmin.natural.list.entry", "id", n.id(), "status", status,
                    "biomes", String.join(", ", n.biomes()), "spacing", n.spacing(), "separation", n.separation(),
                    "cleared", siteStore.clearedCount(n.id()));
        }
    }

    private void handleNaturalLocate(CommandSender sender, String[] args) {
        if (!(Senders.asPlayer(sender) instanceof Player player)) {
            lang.send(sender, "command.dungeonadmin.natural.players_only");
            return;
        }
        if (args.length < 3) {
            lang.send(sender, "command.dungeonadmin.natural.usage");
            return;
        }
        String id = args[2];
        if (naturalService.all().stream().noneMatch(n -> n.id().equals(id))) {
            lang.send(sender, "command.dungeonadmin.natural.not_found", "id", id);
            return;
        }
        NamespacedKey key = NamespacedKey.fromString(DatapackContent.NAMESPACE + ":" + id);
        Structure structure = key == null ? null : Registry.STRUCTURE.get(key);
        if (structure == null) {
            lang.send(sender, "command.dungeonadmin.natural.locate.pending");
            return;
        }
        StructureSearchResult found = player.getWorld().locateNearestStructure(player.getLocation(), structure,
                LOCATE_RADIUS, false);
        if (found == null) {
            lang.send(sender, "command.dungeonadmin.natural.locate.none", "id", id);
            return;
        }
        Location at = found.getLocation();
        sender.sendMessage(lang.component("command.dungeonadmin.natural.locate.ok", "id", id, "x", at.getBlockX(),
                "y", "~", "z", at.getBlockZ())
                .clickEvent(ClickEvent.runCommand(locateTeleport(at))));
    }

    /** Minecraft da la ruina a y=0 (no sabe su altura): el clic va a su x/z sin cambiar de altura, como /locate. */
    static String locateTeleport(Location at) {
        return "/tp " + at.getBlockX() + " ~ " + at.getBlockZ();
    }

    private void handleForceStop(CommandSender sender, String[] args) {

        if (args.length < 2) {
            lang.send(sender, "command.dungeonadmin.forcestop.usage");
            return;
        }

        DungeonDefinition definition = dungeonManager.get(args[1]).orElse(null);
        if (definition == null) {
            lang.send(sender, "command.dungeonadmin.not_found", "id", args[1]);
            return;
        }

        var sessions = engine.sessionsOf(definition.id());
        if (sessions.isEmpty()) {
            lang.send(sender, "command.dungeonadmin.forcestop.no_run");
            return;
        }

        sessions.forEach(session -> engine.abandon(session, definition));
        lang.send(sender, "command.dungeonadmin.forcestop.ok");
    }

    private void handleBrowser(CommandSender sender) {

        if (!(Senders.asPlayer(sender) instanceof Player player)) {
            lang.send(sender, "command.dungeonadmin.portal.players_only");
            return;
        }

        new DungeonBrowserGUI(player, dungeonManager, chatPromptManager, plugin).open();
    }

    private void handleEditor(CommandSender sender, String[] args) {

        if (!(Senders.asPlayer(sender) instanceof Player player)) {
            lang.send(sender, "command.dungeonadmin.portal.players_only");
            return;
        }

        if (args.length < 2) {
            lang.send(sender, "command.dungeonadmin.editor.usage");
            return;
        }

        DungeonDefinition definition = dungeonManager.get(args[1]).orElse(null);
        if (definition == null) {
            lang.send(sender, "command.dungeonadmin.not_found", "id", args[1]);
            return;
        }

        new DungeonEditorHubGUI(player, new DungeonEditorSession(definition, dungeonManager, chatPromptManager,
                plugin)).open();
    }

    // ============ estructuras (biblioteca) ============

    private void handleStructure(CommandSender sender, String[] args) {

        if (args.length < 2) {
            sendStructureUsage(sender);
            return;
        }

        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "list" -> handleStructureList(sender);
            case "info" -> handleStructureInfo(sender, args);
            case "paste" -> handleStructurePaste(sender, args);
            case "import" -> handleStructureImport(sender, args);
            case "importschem" -> handleStructureImportSchem(sender, args);
            case "browser" -> handleStructureBrowser(sender);
            default -> sendStructureUsage(sender);
        }
    }

    private void sendStructureUsage(CommandSender sender) {
        lang.send(sender, "command.dungeonadmin.structure.usage");
    }

    private void handleStructureList(CommandSender sender) {

        lang.send(sender, "command.dungeonadmin.structure.list.header", "count", structureLibrary.count());

        for (StructureDefinition def : structureLibrary.getAll()) {
            lang.send(sender, "command.dungeonadmin.structure.list.entry", "id", def.id(),
                    "source", def.sourceType().name(), "name", def.displayName());
        }
    }

    private void handleStructureInfo(CommandSender sender, String[] args) {

        if (args.length < 3) {
            lang.send(sender, "command.dungeonadmin.structure.info.usage");
            return;
        }

        StructureDefinition def = structureLibrary.get(args[2]).orElse(null);
        if (def == null) {
            lang.send(sender, "command.dungeonadmin.structure.not_found", "id", args[2]);
            return;
        }

        String size = switch (def.sourceType()) {
            case NATIVE -> {
                var vector = structurePasteEngine.nativeSize(def.id());
                yield vector != null
                        ? vector.getBlockX() + "x" + vector.getBlockY() + "x" + vector.getBlockZ()
                        : lang.raw("command.dungeonadmin.structure.info.unreadable_nbt");
            }
            case SCHEMATIC -> {
                var vector = structurePasteEngine.schematicSize(def.id());
                yield vector != null
                        ? vector.getBlockX() + "x" + vector.getBlockY() + "x" + vector.getBlockZ()
                        : lang.raw("command.dungeonadmin.structure.info.unreadable_nbt");
            }
            case CUSTOM -> def.width() + "x" + def.height() + "x" + def.depth();
        };

        sender.sendMessage(ComponentUtils.parseWithDefault(def.displayName() + " (" + def.id() + ")", NamedTextColor.GOLD));
        lang.send(sender, "command.dungeonadmin.structure.info.source", "source", def.sourceType());
        lang.send(sender, "command.dungeonadmin.structure.info.size", "size", size);
        sender.sendMessage(ComponentUtils.parseWithDefault(def.description(), NamedTextColor.GRAY));
    }

    private void handleStructurePaste(CommandSender sender, String[] args) {

        if (args.length < 3) {
            lang.send(sender, "command.dungeonadmin.structure.paste.usage");
            return;
        }

        StructureDefinition def = structureLibrary.get(args[2]).orElse(null);
        if (def == null) {
            lang.send(sender, "command.dungeonadmin.structure.not_found", "id", args[2]);
            return;
        }

        Location origin;
        int nextArg = 3;

        if (args.length >= 7) {

            World world = Bukkit.getWorld(args[3]);
            if (world == null) {
                lang.send(sender, "command.dungeonadmin.structure.paste.world_not_found", "world", args[3]);
                return;
            }

            try {
                double x = Double.parseDouble(args[4]);
                double y = Double.parseDouble(args[5]);
                double z = Double.parseDouble(args[6]);
                origin = new Location(world, x, y, z);
                nextArg = 7;
            } catch (NumberFormatException e) {
                lang.send(sender, "command.dungeonadmin.structure.paste.invalid_coords");
                return;
            }

        } else if (Senders.asPlayer(sender) instanceof Player player) {
            origin = player.getLocation();
        } else {
            lang.send(sender, "command.dungeonadmin.structure.paste.console_needs_coords");
            return;
        }

        StructureRotation rotation = StructureRotation.NONE;

        if (args.length > nextArg) {
            try {
                rotation = StructureRotation.valueOf(args[nextArg].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                lang.send(sender, "command.dungeonadmin.structure.paste.invalid_rotation");
                return;
            }
        }

        boolean placed = structurePasteEngine.place(def, origin, rotation, Mirror.NONE);
        lang.send(sender, placed ? "command.dungeonadmin.structure.paste.ok"
                : "command.dungeonadmin.structure.paste.failed", "id", def.id());
    }

    private void handleStructureImport(CommandSender sender, String[] args) {

        if (args.length < 4) {
            lang.send(sender, "command.dungeonadmin.structure.import.usage");
            lang.send(sender, "command.dungeonadmin.structure.import.usage_hint");
            return;
        }

        String vanillaName = args[2];
        String newId = args[3].toLowerCase(Locale.ROOT);
        String displayName = args.length > 4 ? String.join(" ", List.of(args).subList(4, args.length)) : newId;
        Player requestedBy = Senders.asPlayer(sender) instanceof Player player ? player : null;

        StructureImportService.Result result =
                structureImportService.importFromVanilla(vanillaName, newId, displayName, requestedBy);

        switch (result) {
            case OK -> lang.send(sender, "command.dungeonadmin.structure.import.ok", "id", newId);
            case ID_TAKEN -> lang.send(sender, "command.dungeonadmin.structure.import.id_taken");
            case VANILLA_NOT_FOUND -> lang.send(sender, "command.dungeonadmin.structure.import.vanilla_not_found",
                    "name", vanillaName);
            case IO_ERROR -> lang.send(sender, "command.dungeonadmin.structure.import.io_error");
        }
    }

    private void handleStructureImportSchem(CommandSender sender, String[] args) {

        if (args.length < 4) {
            lang.send(sender, "command.dungeonadmin.structure.importschem.usage");
            lang.send(sender, "command.dungeonadmin.structure.importschem.usage_hint");
            return;
        }

        String fileName = args[2];
        String newId = args[3].toLowerCase(Locale.ROOT);
        String displayName = args.length > 4 ? String.join(" ", List.of(args).subList(4, args.length)) : newId;
        Player requestedBy = Senders.asPlayer(sender) instanceof Player player ? player : null;

        // La comprobación tiene que estar acá, no dentro del servicio: aquel
        // método referencia tipos de WorldEdit, y la JVM los carga al
        // verificarlo — antes de que su propio if llegue a ejecutarse. Sin
        // WorldEdit instalado eso reventaba con NoClassDefFoundError en vez de
        // dar el mensaje. Se consulta por Bukkit para no tocar sus clases.
        if (!Bukkit.getPluginManager().isPluginEnabled("WorldEdit")) {
            lang.send(sender, "command.dungeonadmin.structure.importschem.worldedit_missing");
            return;
        }

        StructureImportService.Result result =
                structureImportService.importFromSchematic(fileName, newId, displayName, requestedBy);

        switch (result) {
            case OK -> lang.send(sender, "command.dungeonadmin.structure.importschem.ok", "id", newId);
            case ID_TAKEN -> lang.send(sender, "command.dungeonadmin.structure.importschem.id_taken");
            case WORLDEDIT_MISSING -> lang.send(sender, "command.dungeonadmin.structure.importschem.worldedit_missing");
            case FILE_NOT_FOUND -> lang.send(sender, "command.dungeonadmin.structure.importschem.file_not_found",
                    "file", fileName);
            case IO_ERROR -> lang.send(sender, "command.dungeonadmin.structure.importschem.io_error");
            case VANILLA_NOT_FOUND -> throw new IllegalStateException("importFromSchematic never returns VANILLA_NOT_FOUND");
        }
    }

    private void handleStructureBrowser(CommandSender sender) {

        if (!(Senders.asPlayer(sender) instanceof Player player)) {
            lang.send(sender, "command.dungeonadmin.structure.browser.players_only");
            return;
        }

        new StructureLibraryGUI(player, structureLibrary, structurePasteEngine, lang).open();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {

        if (args.length == 1) {
            return TabCompleteUtil.filter(args[0], SUBCOMMANDS);
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (args.length == 2 && sub.equals("validate")) {
            List<String> ids = new ArrayList<>(dungeonManager.getAll().stream().map(DungeonDefinition::id).toList());
            naturalService.all().forEach(n -> ids.add(n.id()));
            return TabCompleteUtil.filter(args[1], ids);
        }

        if (args.length == 2 && List.of("forcestop", "editor").contains(sub)) {
            return TabCompleteUtil.filter(args[1],
                    dungeonManager.getAll().stream().map(DungeonDefinition::id).toList());
        }

        if (sub.equals("natural")) {
            if (args.length == 2) {
                return TabCompleteUtil.filter(args[1], NATURAL_SUBCOMMANDS);
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("locate")) {
                return TabCompleteUtil.filter(args[2], naturalService.all().stream().map(NaturalDefinition::id).toList());
            }
            return List.of();
        }

        if (sub.equals("structure")) {
            return structureTabComplete(sender, args);
        }

        if (sub.equals("portal")) {
            if (args.length == 2) {
                return TabCompleteUtil.filter(args[1], PORTAL_SUBCOMMANDS);
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("remove")) {
                return TabCompleteUtil.filter(args[2], portals.list().stream().map(Portal::id).toList());
            }
            if (args.length == 4 && args[1].equalsIgnoreCase("set")) {
                return TabCompleteUtil.filter(args[3],
                        dungeonManager.getAll().stream().map(DungeonDefinition::id).toList());
            }
            return List.of();
        }

        if (sub.equals("npc")) {
            if (args.length == 2) {
                return TabCompleteUtil.filter(args[1], NPC_SUBCOMMANDS);
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("create")) {
                return TabCompleteUtil.filter(args[2],
                        dungeonManager.getAll().stream().map(DungeonDefinition::id).toList());
            }
            return List.of();
        }

        if (sub.equals("instance")) {
            if (args.length == 2) {
                return TabCompleteUtil.filter(args[1], INSTANCE_SUBCOMMANDS);
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("capture")) {
                return TabCompleteUtil.filter(args[2],
                        dungeonManager.getAll().stream().map(DungeonDefinition::id).toList());
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("reset")) {
                List<String> targets = new ArrayList<>(List.of("all"));
                dungeonManager.getAll().stream().filter(DungeonDefinition::instanced)
                        .forEach(d -> targets.add(d.id()));
                return TabCompleteUtil.filter(args[2], targets);
            }
            if (args.length == 4 && args[1].equalsIgnoreCase("capture")) {
                return TabCompleteUtil.filter(args[3], List.of("confirm"));
            }
        }

        return List.of();
    }

    /** structure paste <id> [mundo x y z] [rotacion]: coordenadas de donde mira quien escribe. */
    private List<String> pasteTabComplete(CommandSender sender, String[] args) {
        List<String> rotations = java.util.Arrays.stream(org.bukkit.block.structure.StructureRotation.values())
                .map(r -> r.name().toLowerCase(Locale.ROOT)).toList();
        if (args.length == 4) {
            List<String> options = new java.util.ArrayList<>(Bukkit.getWorlds().stream().map(World::getName).toList());
            options.addAll(rotations);
            return TabCompleteUtil.filter(args[3], options);
        }
        if (args.length >= 5 && args.length <= 7 && Senders.asPlayer(sender) instanceof Player player) {
            var block = player.getLocation().getBlock();
            int[] xyz = { block.getX(), block.getY(), block.getZ() };
            return TabCompleteUtil.filter(args[args.length - 1], List.of(String.valueOf(xyz[args.length - 5])));
        }
        if (args.length == 8) {
            return TabCompleteUtil.filter(args[7], rotations);
        }
        return List.of();
    }

    private List<String> structureTabComplete(CommandSender sender, String[] args) {

        if (args.length == 2) {
            return TabCompleteUtil.filter(args[1], STRUCTURE_SUBCOMMANDS);
        }

        String structureSub = args[1].toLowerCase(Locale.ROOT);

        if (args.length == 3 && List.of("info", "paste").contains(structureSub)) {
            return TabCompleteUtil.filter(args[2],
                    structureLibrary.getAll().stream().map(StructureDefinition::id).toList());
        }

        if (args.length == 3 && structureSub.equals("importschem")) {
            return TabCompleteUtil.filter(args[2], availableSchematicNames());
        }

        if (structureSub.equals("paste")) {
            return pasteTabComplete(sender, args);
        }

        return List.of();
    }

    /** Nombres (sin extensión) de los .schem en la carpeta schematics/ de WorldEdit, si está instalado. */
    private List<String> availableSchematicNames() {

        Plugin worldEdit = Bukkit.getPluginManager().getPlugin("WorldEdit");

        if (worldEdit == null) {
            return List.of();
        }

        java.io.File folder = new java.io.File(worldEdit.getDataFolder(), "schematics");
        String[] files = folder.list((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".schem"));

        if (files == null) {
            return List.of();
        }

        return java.util.Arrays.stream(files).map(name -> name.substring(0, name.length() - ".schem".length())).toList();
    }

}
