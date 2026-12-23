package com.sack.rpgroll.mobs.overhaul.command;

import com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnRule;
import com.sack.rpgroll.common.command.Senders;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.Overhaul;
import com.sack.rpgroll.mobs.overhaul.spawn.ConditionMatcher;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnContext;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnContextFactory;
import com.sack.rpgroll.mobs.overhaul.behavior.YamlTrait;
import com.sack.rpgroll.mobs.overhaul.difficulty.DifficultyService;
import com.sack.rpgroll.mobs.overhaul.elite.EliteDefinition;
import com.sack.rpgroll.mobs.overhaul.elite.EliteNames;
import com.sack.rpgroll.mobs.overhaul.variant.StatPlan;
import com.sack.rpgroll.mobs.overhaul.variant.VariantApplier;
import com.sack.rpgroll.mobs.overhaul.variant.VariantConditions;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.rarity.MobRarities;
import com.sack.rpgroll.util.TabCompleteUtil;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Subcomandos del overhaul dentro de {@code /mobadmin} (fases 2-3):
 * {@code variants [familia]}, {@code spawn <variante> [jugador]},
 * {@code overhaul validate|rules|here|elites|elite|set|event} y {@code perf}.
 */
public final class OverhaulCommand {

    private static final List<String> OVERHAUL_SUBCOMMANDS = List.of("validate", "rules", "here", "elites", "elite",
            "set", "event");
    private static final int LOOK_BLOCKS = 20;
    private static final List<String> SETTABLE_STATS = List.of("health", "damage", "armor", "knockback_resistance",
            "follow_range", "scale", "movement_multiplier", "explosion_radius", "block_damage");

    /** En {@code elite}: que no lleve ninguno. */
    private static final String NONE = "none";

    private final Overhaul overhaul;
    private final LangManager lang;
    private final EliteNames names;
    private final java.util.function.Supplier<List<String>> bosses;
    private final java.util.function.LongSupplier waitingForMagic;

    /**
     * @param bosses          los problemas de jefes y altares
     * @param waitingForMagic cuántos ataques no salen porque falta RPGRoll-Magic
     */
    public OverhaulCommand(Overhaul overhaul, LangManager lang, java.util.function.Supplier<List<String>> bosses,
            java.util.function.LongSupplier waitingForMagic) {
        this.waitingForMagic = waitingForMagic;
        this.bosses = bosses;
        this.overhaul = overhaul;
        this.lang = lang;
        this.names = new EliteNames(lang);
    }

    // ============ variants ============

    public void variants(CommandSender sender, String[] args) {

        String family = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : null;
        List<VariantDefinition> list = overhaul.variants().getAll().stream()
                .filter(v -> family == null || family.equals(v.family()))
                .sorted(Comparator.comparing(VariantDefinition::family).thenComparing(VariantDefinition::id))
                .toList();

        if (list.isEmpty()) {
            lang.send(sender, "overhaul.cmd.variants_empty");
            return;
        }

        lang.send(sender, "overhaul.cmd.variants_header", "count", list.size());
        for (VariantDefinition v : list) {
            lang.send(sender, "overhaul.cmd.variants_entry", "id", v.id(), "entity", v.entityType(),
                    "family", v.family(), "chance", percent(chance(v, overhaul.extraSpawns().getAll())),
                    "rarity", v.bestiaryRarity());
        }
    }

    // ============ spawn ============

    /** {@code /mobadmin spawn <variante>}: true si el id era de una variante (aunque fallara la invocación). */
    public boolean spawn(CommandSender sender, String id, Player target) {

        Optional<VariantDefinition> variant = overhaul.variants().get(id);
        if (variant.isEmpty()) {
            return false;
        }

        EntityType type = Registry.ENTITY_TYPE.get(NamespacedKey.minecraft(variant.get().entityType()
                .toLowerCase(Locale.ROOT)));

        if (type == null) {
            lang.send(sender, "command.spawn_failed");
            return true;
        }

        overhaul.spawns().spawnVariant(variant.get(), type, target.getLocation()).ifPresentOrElse(
                entity -> lang.send(sender, "overhaul.cmd.spawn_success", "name",
                        overhaul.hooks().displayName(variant.get())),
                () -> lang.send(sender, whyNot(variant.get()), "id", id));
        return true;
    }

    public Collection<String> variantIds() {
        return overhaul.variants().getAll().stream().map(VariantDefinition::id).sorted().toList();
    }

    // ============ overhaul ============

    public void overhaul(CommandSender sender, String[] args) {

        if (args.length < 2) {
            lang.send(sender, "overhaul.cmd.usage");
            return;
        }

        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "validate" -> validate(sender);
            case "rules" -> rules(sender, args);
            case "here" -> here(sender);
            case "elites" -> elites(sender);
            case "elite" -> elite(sender, args);
            case "set" -> set(sender, args);
            case "event" -> event(sender, args);
            default -> lang.send(sender, "overhaul.cmd.usage");
        }
    }

    private void validate(CommandSender sender) {

        long waiting = waitingForMagic.getAsLong();
        if (waiting > 0) {
            lang.send(sender, "overhaul.cmd.validate_magic", "count", waiting);
        }

        Set<String> behaviorIds = ids(overhaul.behaviors().getAll().stream().map(b -> b.id()));
        Set<String> lootIds = ids(overhaul.lootTables().getAll().stream().map(t -> t.id()));
        Set<String> actions = overhaul.actions().types();
        List<String> serverTypes = Registry.ENTITY_TYPE.stream()
                .filter(EntityType::isAlive)
                .map(type -> type.getKey().getKey().toUpperCase(Locale.ROOT))
                .toList();

        List<String> problems = new ArrayList<>(OverhaulValidator.validate(overhaul.variants().written(), behaviorIds,
                lootIds, actions, overhaul.traits().ids(), overhaul.catalog().get(), serverTypes,
                overhaul.caps().settings().maxExplosionRadius()));
        problems.addAll(OverhaulValidator.validateBehaviors(overhaul.behaviors().getAll(), actions));
        problems.addAll(OverhaulValidator.validateTraits(overhaul.traits().definitions(),
                effect -> YamlTrait.effect(effect) != null, tag -> YamlTrait.tag(tag) != null));
        problems.addAll(OverhaulValidator.validateHides(overhaul.variants().getAll(), overhaul.traits()::hide,
                tag -> YamlTrait.tag(tag) != null, block -> YamlTrait.block(block) != null));

        problems.addAll(OverhaulValidator.validateReferences(overhaul.variants().written(),
                SpawnContextFactory::biomeExists, VariantApplier::attributeExists));

        problems.addAll(OverhaulValidator.validateSounds(overhaul.variants().written(), sound -> {
            NamespacedKey key = NamespacedKey.fromString(sound);
            return key != null && Registry.SOUNDS.get(key) != null;
        }));
        problems.addAll(OverhaulValidator.validateOriginals(overhaul.variants().written(),
                ids(overhaul.extraSpawns().getAll().stream().map(rule -> rule.variant()))));
        problems.addAll(OverhaulValidator.validateElites(overhaul.elites().getAll(), overhaul.eliteRules().get(),
                ids(overhaul.rarities().tiers().stream().map(MobRarities.Tier::id)), overhaul.behaviors().getAll(),
                overhaul.traits().ids(), lootIds, VariantApplier::attributeExists));
        problems.addAll(OverhaulValidator.validateDifficulty(overhaul.difficulty().settings(),
                overhaul.contextTags().allRegionIds()));

        for (var rule : overhaul.extraSpawns().getAll()) {
            for (String biome : rule.biomes()) {
                if (!SpawnContextFactory.biomeExists(biome)) {
                    problems.add("regla " + rule.id() + ": el bioma '" + biome + "' no existe en este servidor");
                }
            }
            if (!overhaul.variants().exists(rule.variant())) {
                problems.add("regla " + rule.id() + ": la variante '" + rule.variant() + "' no existe");
            }
        }

        problems.addAll(bosses.get());

        if (problems.isEmpty()) {
            lang.send(sender, "overhaul.cmd.validate_ok", "variants", overhaul.variants().count(),
                    "behaviors", behaviorIds.size(), "loot", lootIds.size());
            return;
        }

        lang.send(sender, "overhaul.cmd.validate_header", "count", problems.size());
        problems.forEach(problem -> lang.send(sender, "overhaul.cmd.validate_entry", "problem", problem));
    }

    private void rules(CommandSender sender, String[] args) {

        if (args.length < 3) {
            lang.send(sender, "overhaul.cmd.rules_usage");
            return;
        }

        Optional<VariantDefinition> found = overhaul.variants().get(args[2]);
        if (found.isEmpty()) {
            lang.send(sender, "command.not_found", "id", args[2]);
            return;
        }

        VariantDefinition v = found.get();
        lang.send(sender, "overhaul.cmd.rules_header", "id", v.id());
        line(sender, "entity", v.entityType() + " (" + v.family() + ")");
        line(sender, "replacement_chance", percent(chance(v, overhaul.extraSpawns().getAll())));
        line(sender, "reasons", v.spawn().reasons().toString());
        describe(v.conditions()).forEach((key, value) -> line(sender, key, value));
        line(sender, "abilities", v.abilities().toString());
        line(sender, "traits", v.traits().toString());
        line(sender, "loot-table", String.valueOf(v.lootTable()));
    }

    private void here(CommandSender sender) {

        if (!(Senders.asPlayer(sender) instanceof Player player)) {
            lang.send(sender, "overhaul.cmd.player_only");
            return;
        }

        Location at = player.getLocation();
        boolean header = false;

        Collection<ExtraSpawnRule> rules = overhaul.extraSpawns().getAll();
        Map<String, List<VariantDefinition>> byType = overhaul.variants().getAll().stream()
                .collect(Collectors.groupingBy(VariantDefinition::entityType));

        for (Map.Entry<String, List<VariantDefinition>> entry : byType.entrySet()) {

            SpawnContext ctx = overhaul.contexts().of(entry.getKey(), "NATURAL", at);
            if (!header) {
                lang.send(sender, "overhaul.cmd.here_header", "biome", ctx.biome(), "y", ctx.y());
                header = true;
            }

            for (VariantDefinition v : entry.getValue()) {
                boolean noRule = v.original() && rules.stream().noneMatch(rule -> rule.variant().equals(v.id())
                        && rule.matches(ctx.world(), ctx.environment(), ctx.biome()));
                (noRule ? Optional.of("spawn-rules") : ConditionMatcher.firstFailure(v.conditions(), ctx))
                        .ifPresentOrElse(
                        reason -> lang.send(sender, "overhaul.cmd.here_fail", "id", v.id(), "reason", reason),
                        () -> lang.send(sender, "overhaul.cmd.here_could", "id", v.id(),
                                "chance", percent(chance(v, rules))));
            }
        }

        if (!header) {
            lang.send(sender, "overhaul.cmd.variants_empty");
        }

        if (overhaul.difficulty().enabled()) {
            DifficultyService.Breakdown d = overhaul.difficulty().at(at);
            lang.send(sender, "overhaul.cmd.here_difficulty", "factor", decimal(d.factor()), "place", decimal(d.place()),
                    "region", decimal(d.region()), "group", decimal(d.group()), "players", d.players());
        } else {
            lang.send(sender, "overhaul.cmd.here_difficulty_off");
        }
    }

    // ============ Élites ============

    private void elites(CommandSender sender) {
        lang.send(sender, "overhaul.cmd.elites_header", "count", overhaul.elites().count());
        overhaul.elites().getAll().stream().sorted(Comparator.comparing(EliteDefinition::id)).forEach(elite -> {
            List<String> not = new ArrayList<>(elite.excludeEntities().stream().sorted().toList());
            if (elite.noModel()) {
                not.add("no-model");
            }
            lang.send(sender, "overhaul.cmd.elites_entry", "id", elite.id(), "name", names.name(elite), "weight",
                    decimal(elite.weight()), "not", not.isEmpty() ? "—" : String.join(", ", not));
        });
    }

    /** A la criatura mirada, justo los que se piden: sin sorteo y aunque no quepan. */
    private void elite(CommandSender sender, String[] args) {

        if (!(Senders.asPlayer(sender) instanceof Player player)) {
            lang.send(sender, "overhaul.cmd.player_only");
            return;
        }
        if (args.length < 3) {
            lang.send(sender, "overhaul.cmd.elite_usage");
            return;
        }
        if (!overhaul.eliteRuntime().enabled()) {
            lang.send(sender, "overhaul.cmd.elite_off");
            return;
        }
        if (!(player.getTargetEntity(LOOK_BLOCKS) instanceof LivingEntity entity) || entity instanceof Player) {
            lang.send(sender, "overhaul.cmd.elite_no_target", "blocks", LOOK_BLOCKS);
            return;
        }

        List<EliteDefinition> chosen = new ArrayList<>();
        for (String id : eliteIds(args)) {
            Optional<EliteDefinition> elite = overhaul.elites().get(id);
            if (elite.isEmpty()) {
                lang.send(sender, "overhaul.cmd.elite_unknown", "id", id);
                return;
            }
            chosen.add(elite.get());
        }

        overhaul.eliteRuntime().set(entity, List.of());
        boolean fits = overhaul.eliteApplier().fits(entity, chosen, overhaul.eliteRules().get().limits());
        overhaul.eliteRuntime().set(entity, chosen);
        if (chosen.isEmpty()) {
            lang.send(sender, "overhaul.cmd.elite_cleared");
            return;
        }
        lang.send(sender, "overhaul.cmd.elite_done", "names",
                chosen.stream().map(names::name).collect(Collectors.joining("&7, ")));
        if (!fits) {
            lang.send(sender, "overhaul.cmd.elite_no_fit");
        }
    }

    /** Separados por espacios o comas; {@code none}, ninguno. */
    static List<String> eliteIds(String[] args) {
        return Arrays.stream(args).skip(2).flatMap(arg -> Arrays.stream(arg.toLowerCase(Locale.ROOT).split(",")))
                .filter(id -> !id.isBlank() && !id.equals(NONE)).distinct().toList();
    }

    private void set(CommandSender sender, String[] args) {

        if (args.length < 5) {
            lang.send(sender, "overhaul.cmd.set_usage");
            return;
        }

        String id = args[2];
        String stat = args[3].toLowerCase(Locale.ROOT);
        double value;
        try {
            value = Double.parseDouble(args[4]);
            if (!Double.isFinite(value)) {
                throw new NumberFormatException(args[4]);
            }
        } catch (NumberFormatException e) {
            lang.send(sender, "overhaul.cmd.set_bad_value", "value", args[4]);
            return;
        }

        if (!StatPlan.EXPLOSION.contains(stat) && !VariantApplier.attributeExists(
                StatPlan.attribute(stat.endsWith("_multiplier") ? stat.substring(0, stat.length() - 11) : stat)) || !overhaul.variants().exists(id)) {
            lang.send(sender, "overhaul.cmd.set_usage");
            return;
        }

        File file = fileOf(id);
        if (file == null) {
            lang.send(sender, "overhaul.cmd.set_no_file", "id", id);
            return;
        }

        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            yaml.set("stats." + stat, value);
            yaml.save(file);
        } catch (IOException e) {
            lang.send(sender, "overhaul.cmd.set_no_file", "id", id);
            return;
        }

        overhaul.variants().reload();
        overhaul.traits().clearCache();
        overhaul.runtime().rescan();
        lang.send(sender, "overhaul.cmd.set_done", "id", id, "stat", stat, "value", args[4]);
    }

    /** Archivo de {@code variants/} cuyo {@code id} es el pedido (el nombre de archivo puede no coincidir). */
    private File fileOf(String id) {

        Path root = overhaul.plugin().getDataFolder().toPath().resolve("variants");
        if (!Files.isDirectory(root)) {
            return null;
        }

        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(p -> p.toString().endsWith(".yml"))
                    .filter(p -> id.equals(YamlConfiguration.loadConfiguration(p.toFile()).getString("id")))
                    .map(Path::toFile)
                    .findFirst()
                    .orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    private void event(CommandSender sender, String[] args) {

        if (args.length < 4) {
            lang.send(sender, "overhaul.cmd.event_usage");
            return;
        }

        String world = Senders.asPlayer(sender) instanceof Player player ? player.getWorld().getName()
                : (args.length >= 5 ? args[4] : null);
        if (world == null) {
            lang.send(sender, "overhaul.cmd.event_usage");
            return;
        }

        String eventId = args[3].toLowerCase(Locale.ROOT);
        switch (args[2].toLowerCase(Locale.ROOT)) {
            case "start" -> {
                overhaul.contextTags().start(world, eventId);
                lang.send(sender, "overhaul.cmd.event_started", "id", eventId, "world", world);
            }
            case "stop" -> {
                overhaul.contextTags().stop(world, eventId);
                lang.send(sender, "overhaul.cmd.event_stopped", "id", eventId, "world", world);
            }
            default -> lang.send(sender, "overhaul.cmd.event_usage");
        }
    }

    // ============ perf ============

    public void perf(CommandSender sender) {

        lang.send(sender, "overhaul.cmd.perf_header");
        Map<String, Integer> families = overhaul.caps().countsByFamily();
        if (families.isEmpty()) {
            lang.send(sender, "overhaul.cmd.perf_family", "family", "-", "count", 0);
        }
        families.forEach((family, count) -> lang.send(sender, "overhaul.cmd.perf_family", "family", family,
                "count", count));
        lang.send(sender, "overhaul.cmd.perf_ticker", "ms", String.format(Locale.ROOT, "%.3f",
                overhaul.ticker().averageMillis()));
        lang.send(sender, "overhaul.cmd.perf_caps", "tracked", overhaul.caps().tracked(),
                "rejected", overhaul.caps().rejected(), "applied", overhaul.spawns().applied());
    }

    // ============ Autocompletado ============

    public List<String> tabComplete(String[] args) {

        if (args.length == 2) {
            return TabCompleteUtil.filter(args[1], OVERHAUL_SUBCOMMANDS);
        }

        String sub = args[1].toLowerCase(Locale.ROOT);
        if (args.length == 3) {
            return switch (sub) {
                case "rules", "set" -> TabCompleteUtil.filter(args[2], List.copyOf(variantIds()));
                case "elite" -> TabCompleteUtil.filter(args[2], eliteOptions());
                case "event" -> TabCompleteUtil.filter(args[2], List.of("start", "stop"));
                default -> List.of();
            };
        }

        if (sub.equals("elite")) {
            return TabCompleteUtil.filter(args[args.length - 1], eliteOptions());
        }

        if (args.length == 4 && sub.equals("set")) {
            return TabCompleteUtil.filter(args[3], SETTABLE_STATS);
        }

        return List.of();
    }

    private List<String> eliteOptions() {
        return Stream.concat(overhaul.elites().getAll().stream().map(EliteDefinition::id).sorted(), Stream.of(NONE))
                .toList();
    }

    public List<String> families() {
        return overhaul.variants().getAll().stream().map(VariantDefinition::family).distinct().sorted().toList();
    }

    // ============ Ayudantes ============

    private void line(CommandSender sender, String key, String value) {
        lang.send(sender, "overhaul.cmd.rules_line", "key", key, "value", value);
    }

    /** Por qué no se pudo invocar: una original, casi siempre porque falta su modelo. */
    static String whyNot(VariantDefinition v) {
        return v.original() && !ModelsIntegration.canShow(v.model().modelEngineId())
                ? "overhaul.cmd.spawn_needs_model" : "command.spawn_failed";
    }

    /** Lo que sale al listar: una original no sustituye a nadie, su probabilidad está en sus reglas. */
    static double chance(VariantDefinition v, Collection<ExtraSpawnRule> rules) {
        return !v.original() ? v.spawn().replacementChance() : rules.stream()
                .filter(rule -> rule.enabled() && rule.variant().equals(v.id()))
                .mapToDouble(ExtraSpawnRule::chance).max().orElse(0);
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String percent(double chance) {
        return String.format(Locale.ROOT, "%.1f%%", chance * 100);
    }

    private static Set<String> ids(Stream<String> stream) {
        return stream.collect(Collectors.toSet());
    }

    /** Condiciones con valor distinto del «sin condición», en orden del registro. */
    static Map<String, String> describe(VariantConditions conditions) {

        Map<String, String> result = new java.util.LinkedHashMap<>();
        VariantConditions none = VariantConditions.none();

        for (RecordComponent component : VariantConditions.class.getRecordComponents()) {
            try {
                Object value = component.getAccessor().invoke(conditions);
                if (!java.util.Objects.equals(value, component.getAccessor().invoke(none))) {
                    result.put(component.getName(), value.toString());
                }
            } catch (ReflectiveOperationException e) {
                // Componente inaccesible: se omite.
            }
        }

        return result;
    }

}
