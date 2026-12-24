package com.sack.rpgroll.mobs.overhaul;

import com.sack.rpgroll.mobs.overhaul.elite.EliteRules;
import com.sack.rpgroll.mobs.overhaul.elite.EliteParser;
import com.sack.rpgroll.mobs.overhaul.elite.EliteDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.Forbid;
import com.sack.rpgroll.mobs.overhaul.spawn.SpawnPlace;
import com.sack.rpgroll.mobs.attack.AttackDefinition;
import com.sack.rpgroll.mobs.core.MobDefinition;
import com.sack.rpgroll.mobs.core.MobParser;
import com.sack.rpgroll.mobs.encounter.EncounterDefinition;
import com.sack.rpgroll.mobs.encounter.EncounterParser;
import com.sack.rpgroll.mobs.integration.ModelFolder;
import com.sack.rpgroll.mobs.overhaul.command.BossValidator;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobSkill;
import com.sack.rpgroll.mobs.core.MobTrigger;
import com.sack.rpgroll.mobs.overhaul.action.OverhaulActions;
import com.sack.rpgroll.mobs.overhaul.action.SpellAction;
import com.sack.rpgroll.mobs.overhaul.behavior.BehaviorDefinition;
import com.sack.rpgroll.mobs.overhaul.behavior.BehaviorParser;
import com.sack.rpgroll.mobs.overhaul.behavior.TraitDefinition;
import com.sack.rpgroll.mobs.overhaul.behavior.TraitParser;
import com.sack.rpgroll.mobs.overhaul.command.OverhaulValidator;
import com.sack.rpgroll.mobs.overhaul.loot.LootTable;
import com.sack.rpgroll.mobs.overhaul.loot.LootTableParser;
import com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnRule;
import com.sack.rpgroll.mobs.overhaul.spawn.ExtraSpawnRuleParser;
import com.sack.rpgroll.mobs.overhaul.variant.HideSettings;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;
import com.sack.rpgroll.mobs.registry.ActionRegistry;
import com.sack.rpgroll.mobs.registry.BuiltinMobActions;

import com.google.gson.JsonParser;

import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El contenido que trae el jar se carga con los lectores reales y es coherente. */
class BundledContentTest {

    private static final Path RESOURCES = Path.of("src/main/resources");

    private static final List<VariantDefinition> VARIANTS = new ArrayList<>();
    private static final Map<String, BehaviorDefinition> BEHAVIORS = new HashMap<>();
    private static final Map<String, LootTable> LOOT = new HashMap<>();
    private static final Map<String, TraitDefinition> TRAITS = new HashMap<>();
    private static final List<ExtraSpawnRule> RULES = new ArrayList<>();

    @BeforeAll
    static void load() throws Exception {
        for (YamlConfiguration yaml : yamls("variants")) {
            VARIANTS.add(new VariantParser().parse(yaml));
        }
        for (YamlConfiguration yaml : yamls("behaviors")) {
            BehaviorDefinition behavior = new BehaviorParser().parse(yaml);
            BEHAVIORS.put(behavior.id(), behavior);
        }
        for (YamlConfiguration yaml : yamls("loot-tables")) {
            LootTable table = new LootTableParser().parse(yaml);
            LOOT.put(table.id(), table);
        }
        for (YamlConfiguration yaml : yamls("traits")) {
            TraitDefinition trait = new TraitParser().parse(yaml);
            TRAITS.put(trait.id(), trait);
        }
        for (YamlConfiguration yaml : yamls("spawn-rules")) {
            RULES.add(new ExtraSpawnRuleParser().parse(yaml));
        }
    }

    private static List<YamlConfiguration> yamls(String folder) throws IOException {
        List<YamlConfiguration> result = new ArrayList<>();
        try (Stream<Path> files = Files.walk(RESOURCES.resolve(folder))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".yml"))
                    .filter(p -> !p.getFileName().toString().startsWith("_")).toList()) {
                YamlConfiguration yaml = new YamlConfiguration();
                try {
                    yaml.loadFromString(Files.readString(file));
                } catch (Exception e) {
                    throw new IllegalStateException(file + ": " + e.getMessage(), e);
                }
                result.add(yaml);
            }
        }
        return result;
    }

    @Test
    void everyFamilyIsComplete() {
        Map<String, Long> families = VARIANTS.stream()
                .collect(Collectors.groupingBy(VariantDefinition::family, Collectors.counting()));
        assertEquals(Map.ofEntries(Map.entry("creeper", 15L), Map.entry("zombie", 10L), Map.entry("skeleton", 10L),
                Map.entry("spider", 6L), Map.entry("drowned", 3L), Map.entry("witch", 2L), Map.entry("enderman", 3L),
                Map.entry("blaze", 2L), Map.entry("ghast", 2L), Map.entry("slime", 2L), Map.entry("magma_cube", 1L),
                Map.entry("phantom", 2L), Map.entry("guardian", 1L), Map.entry("shulker", 1L), Map.entry("warden", 1L),
                Map.entry("illager", 3L), Map.entry("piglin", 2L), Map.entry("hoglin", 1L), Map.entry("cow", 2L),
                Map.entry("sheep", 2L), Map.entry("chicken", 2L), Map.entry("pig", 2L), Map.entry("goat", 1L),
                Map.entry("rabbit", 2L), Map.entry("mooshroom", 1L), Map.entry("polar_bear", 1L), Map.entry("turtle", 1L),
                Map.entry("frog", 1L), Map.entry("bat", 1L), Map.entry("squid", 1L), Map.entry("glow_squid", 1L),
                Map.entry("dolphin", 1L), Map.entry("armadillo", 1L), Map.entry("fox", 1L), Map.entry("deer", 1L), Map.entry("crocodile", 1L),
                Map.entry("owl", 1L),
                Map.entry("boar", 1L), Map.entry("raccoon", 1L), Map.entry("crow", 1L), Map.entry("eagle", 1L),
                Map.entry("bear", 1L), Map.entry("puma", 1L), Map.entry("snake", 1L), Map.entry("scorpion", 1L),
                Map.entry("shark", 1L), Map.entry("jellyfish", 1L), Map.entry("crab", 1L), Map.entry("butterfly", 1L),
                Map.entry("firefly", 1L), Map.entry("beetle", 1L), Map.entry("moss_stag", 1L), Map.entry("ember_lizard", 1L),
                Map.entry("void_moth", 1L)), families);
        assertEquals(VARIANTS.size(), VARIANTS.stream().map(VariantDefinition::id).distinct().count());
    }

    /** Si un hostil contara como animal, perdería sus habilidades al actualizar. */
    @Test
    void noHostileOfTheJarCountsAsFauna() {
        Set<String> animals = Set.of("cow", "sheep", "chicken", "pig", "goat", "rabbit", "mooshroom", "polar_bear", "turtle",
                "frog", "bat", "squid", "glow_squid", "dolphin", "armadillo", "fox");
        assertEquals(animals, VARIANTS.stream().filter(VariantDefinition::fauna).map(VariantDefinition::family)
                .collect(Collectors.toSet()));
    }

    /** Los stats y las habilidades de los animales vienen apagados: lo del jar no puede prometer lo que no hará. */
    @Test
    void faunaDoesNotPromiseMechanicsItDoesNotHave() throws Exception {
        for (YamlConfiguration yaml : yamls("variants")) {
            if (new VariantParser().parse(yaml).fauna()) {
                for (String key : List.of("stats", "resistances", "weaknesses", "abilities", "skills", "traits", "hide",
                        "food")) {
                    assertTrue(!yaml.contains(key), yaml.getString("id") + " trae " + key);
                }
                assertTrue(!yaml.getBoolean("replace-vanilla-loot"), yaml.getString("id") + " quita la carne");
            }
        }
    }

    /** Sin bioma saldría en medio mundo; las de cueva dependen de la altura y de lo que tengan al lado. */
    @Test
    void everyLandAnimalHasItsBiome() {
        for (VariantDefinition v : VARIANTS) {
            if (v.fauna()) {
                assertEquals(Set.of("geode_bat", "lantern_squid").contains(v.id()), v.conditions().biomes().isEmpty(), v.id());
            }
        }
    }

    @Test
    void armadilloModelsCanRollUp() throws Exception {
        for (VariantDefinition v : VARIANTS) {
            if (v.entityType().equals("ARMADILLO")) {
                assertTrue(animations(v).contains(v.rules().animation("rolled")), v.id() + " no se enrolla");
            }
        }
    }

    /** FreeMinecraftModels orienta los huesos {@code h_} con la mirada: colgado, la cabeza se quedaba derecha. */
    @Test
    void hangingBatsTurnTheirHeadToo() throws Exception {
        for (VariantDefinition v : VARIANTS) {
            if (v.entityType().equals("BAT")) {
                String model = Files.readString(RESOURCES.resolve("models/" + v.model().modelEngineId() + ".bbmodel"));
                assertFalse(model.contains("\"name\": \"h_") || model.contains("\"name\":\"h_"), v.id());
            }
        }
    }

    /** Una geoda cabe en una zona del sorteo por manada: cuatro de cada cinco no tendrían nunca su animal. */
    @Test
    void animalsTiedToABlockRollOneByOne() {
        for (VariantDefinition v : VARIANTS) {
            if (v.fauna() && !v.conditions().nearbyBlocks().isEmpty()) {
                assertFalse(v.spawn().herd(), v.id() + " se sortea por zona");
            }
        }
    }

    @Test
    void sheepModelsCanBeSheared() throws Exception {
        for (VariantDefinition v : VARIANTS) {
            if (v.entityType().equals("SHEEP")) {
                assertTrue(animations(v).contains(v.rules().animation("sheared")), v.id() + " no pierde la lana");
            }
        }
    }

    /** Lo que de verdad usa el plugin: el rasgo con lo que cambie la variante. */
    private static HideSettings hide(VariantDefinition v) {
        HideSettings base = v.traits().stream().map(trait -> TRAITS.get(trait).hide()).filter(Objects::nonNull)
                .findFirst().orElse(null);
        return v.rules().hide() == null ? base
                : HideSettings.from(v.rules().hide(), base == null ? HideSettings.LEGACY : base, v.id());
    }

    @Test
    void ambushersCanActuallyHide() {
        List<VariantDefinition> ambushers = VARIANTS.stream().filter(v -> v.traits().contains("ambush")).toList();
        assertEquals(30, ambushers.size());
        for (VariantDefinition v : ambushers) {
            HideSettings hide = hide(v);
            assertTrue(hide.needsModel() && v.model().modelEngineId() != null, v.id() + " no tiene modelo");
            assertTrue(!hide.disguise().isEmpty(), v.id() + " no tiene disfraz");
            assertTrue(hide.particle() != null && hide.particleCount() > 0 && hide.particleEverySeconds() > 0
                    && hide.particleDistance() > 0, v.id() + " no deja ninguna pista");
            assertTrue(hide.reveal() != null && hide.returnAfter() > 0, v.id());
            assertTrue(v.skills().stream().anyMatch(s -> s.trigger() == MobTrigger.REVEAL), v.id() + " sale en silencio");
        }
        assertEquals(List.of(), OverhaulValidator.validateHides(VARIANTS, BundledContentTest::hide, tag -> true,
                block -> Material.matchMaterial(block.replaceAll("\\[.*", "")) != null));
        assertEquals(List.of(), OverhaulValidator.validateTraits(TRAITS.values(), effect -> true, tag -> true));
    }

    /** Un sonido o partícula mal escritos solo se notan al lanzarse la habilidad. */
    @Test
    void soundsAndParticlesExist() throws Exception {
        List<MobSkill> skills = new ArrayList<>();
        BEHAVIORS.values().forEach(b -> skills.addAll(b.skills()));
        VARIANTS.forEach(v -> skills.addAll(v.skills()));
        for (MobSkill skill : skills) {
            for (MobAction action : skill.actions()) {
                if (action.type().equals("SOUND")) {
                    org.bukkit.Sound.class.getField(action.param("sound", ""));
                } else if (action.type().equals("PARTICLE")) {
                    Class<?> data = Particle.valueOf(action.param("particle", "")).getDataType();
                    assertTrue(data == Void.class || data == BlockData.class
                            && Material.matchMaterial(action.param("particle-block", "")) != null, skill.id());
                }
            }
        }
    }

    @Test
    void abilitiesExist() {
        for (VariantDefinition v : VARIANTS) {
            for (String ability : v.abilities()) {
                assertTrue(BEHAVIORS.containsKey(ability), v.id() + " cita la habilidad inexistente " + ability);
            }
        }
    }

    @Test
    void lootTablesExist() {
        for (VariantDefinition v : VARIANTS) {
            assertTrue(v.lootTable() != null && LOOT.containsKey(v.lootTable()), v.id() + " sin tabla de botín");
        }
    }

    @Test
    void everyActionIsRegistered() {
        ActionRegistry registry = new ActionRegistry(null);
        BuiltinMobActions.registerAll(registry, null, null);
        OverhaulActions.registerAll(registry, null);
        SpellAction.register(registry, () -> SpellAction.Spells.NONE, mob -> null);
        Set<String> types = registry.types();

        List<MobSkill> skills = new ArrayList<>();
        BEHAVIORS.values().forEach(b -> skills.addAll(b.skills()));
        VARIANTS.forEach(v -> skills.addAll(v.skills()));

        for (MobSkill skill : skills) {
            assertTrue(skill.trigger() != null, skill.id() + " sin trigger válido");
            for (MobAction action : skill.actions()) {
                assertTrue(types.contains(action.type()), skill.id() + " usa la acción desconocida " + action.type());
            }
        }
    }

    @Test
    void traitsAreKnown() {
        for (VariantDefinition v : VARIANTS) {
            for (String trait : v.traits()) {
                assertTrue(TRAITS.containsKey(trait), v.id() + " cita el rasgo inexistente " + trait);
            }
        }
    }

    @Test
    void namesInEveryLanguage() throws Exception {
        for (String locale : List.of("es", "en", "pt_BR")) {
            YamlConfiguration lang = new YamlConfiguration();
            lang.loadFromString(Files.readString(RESOURCES.resolve("lang/" + locale + ".yml")));
            for (VariantDefinition v : VARIANTS) {
                assertTrue(lang.isString("overhaul.variant." + v.id() + ".name"), locale + ": falta name de " + v.id());
                assertTrue(lang.isString("overhaul.variant." + v.id() + ".hint"), locale + ": falta hint de " + v.id());
            }
            for (LootTable table : LOOT.values()) {
                table.fallbacks().keySet().forEach(ref -> assertTrue(
                        lang.isString("overhaul.material." + ref + ".name"), locale + ": falta material " + ref));
            }
        }
    }

    @Test
    void noPercentChances() {
        for (VariantDefinition v : VARIANTS) {
            assertTrue(v.warnings().isEmpty(), v.id() + ": " + v.warnings());
            assertTrue(v.spawn().replacementChance() <= 1);
        }
    }

    @Test
    void extraRulesPointToVariants() {
        Set<String> ids = new HashSet<>();
        VARIANTS.forEach(v -> ids.add(v.id()));
        assertEquals(4, RULES.stream().filter(rule -> rule.place() == null).count());
        for (ExtraSpawnRule rule : RULES) {
            assertTrue(ids.contains(rule.variant()), rule.id() + " cita la variante inexistente " + rule.variant());
        }
        assertTrue(RULES.stream().anyMatch(r -> r.id().equals("mushroom_fields_creeper") && !r.enabled()));
    }

    @Test
    void particlesAndMaterialsExist() {
        assertEquals(List.of(), OverhaulValidator.validateReferences(
                VARIANTS, biome -> true, attribute -> true));
    }

    private static Set<String> animations(VariantDefinition v) throws IOException {
        Path model = RESOURCES.resolve("models/" + v.model().modelEngineId() + ".bbmodel");
        assertTrue(Files.isRegularFile(model), v.id() + " sin modelo: " + model);
        Set<String> names = new HashSet<>();
        JsonParser.parseString(Files.readString(model)).getAsJsonObject().getAsJsonArray("animations")
                .forEach(a -> names.add(a.getAsJsonObject().get("name").getAsString()));
        return names;
    }

    /** Cada variante del jar trae su modelo, con las animaciones que pide el plugin. */
    @Test
    void modelsHaveTheirAnimations() throws Exception {
        for (VariantDefinition v : VARIANTS) {
            Set<String> names = animations(v);
            Set<String> wanted = new HashSet<>(Set.of("idle", "walk", "death"));
            wanted.add(v.rules().animation(v.entityType().equals("CREEPER") ? "fuse" : "attack"));
            HideSettings hide = hide(v);
            if (hide != null && hide.animation() != null) {
                wanted.add(hide.animation());
            }
            if (hide != null && hide.reveal() != null && hide.reveal().animation() != null) {
                wanted.add(hide.reveal().animation());
            }
            assertTrue(names.containsAll(wanted), v.id() + " pide " + wanted + " y su modelo trae " + names);
        }
    }

    /** Sin {@code wool-bones} el tinte no se vería; y un hueso mal escrito no avisa. */
    @Test
    void sheepModelsTakeTheDye() throws Exception {
        for (VariantDefinition v : VARIANTS) {
            if (v.entityType().equals("SHEEP")) {
                String model = Files.readString(RESOURCES.resolve("models/" + v.model().modelEngineId() + ".bbmodel"));
                assertTrue(!v.rules().woolBones().isEmpty() && v.rules().woolBones().stream()
                        .allMatch(bone -> model.contains("\"name\": \"" + bone + "\"")), v.id());
            }
        }
    }

    /** Los ojos de la araña vanilla brillan aunque sea invisible: la cabeza del modelo tiene que tapar la suya entera. */
    @Test
    void spiderHeadsCoverTheVanillaEyes() throws Exception {
        for (VariantDefinition v : VARIANTS) {
            if (!v.entityType().endsWith("SPIDER")) {
                continue;
            }
            Path model = RESOURCES.resolve("models/" + v.model().modelEngineId() + ".bbmodel");
            boolean covered = false;
            for (var element : JsonParser.parseString(Files.readString(model)).getAsJsonObject().getAsJsonArray("elements")) {
                var from = element.getAsJsonObject().getAsJsonArray("from");
                var to = element.getAsJsonObject().getAsJsonArray("to");
                covered |= element.getAsJsonObject().get("name").getAsString().startsWith("skull")
                        && from.get(0).getAsDouble() < -4 && to.get(0).getAsDouble() > 4
                        && from.get(1).getAsDouble() < 5 && to.get(1).getAsDouble() > 13
                        && from.get(2).getAsDouble() < -11 && to.get(2).getAsDouble() > -3;
            }
            assertTrue(covered, v.id() + " enseña los ojos de la araña vanilla");
        }
    }

    /** Las plantillas comentadas se leen tal cual y citan cosas que existen. */
    @Test
    void templatesWork() throws Exception {
        List<String> entities = new ArrayList<>();
        for (Path file : List.of(RESOURCES.resolve("variants/_plantilla_zombi.yml"),
                RESOURCES.resolve("variants/_plantilla_esqueleto.yml"),
                RESOURCES.resolve("variants/_plantilla_camuflado.yml"),
                RESOURCES.resolve("variants/_plantilla_animal.yml"),
                RESOURCES.resolve("variants/_plantilla_original.yml"))) {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(Files.readString(file));
            VariantDefinition v = new VariantParser().parse(yaml);
            entities.add(v.entityType());
            assertEquals(List.of(), v.warnings());
            assertTrue(TRAITS.keySet().containsAll(v.traits()), v.id() + ": " + v.traits());
            assertTrue(BEHAVIORS.keySet().containsAll(v.abilities()), v.id() + ": " + v.abilities());
        }
        assertEquals(List.of("ZOMBIE", "SKELETON", "HUSK", "COW", "GOAT"), entities);
    }

    // ============ Originales ============

    private static List<VariantDefinition> originals() {
        return VARIANTS.stream().filter(VariantDefinition::original).toList();
    }

    /** Cada una, con su modelo y su regla: sin ellos no saldría nunca. Y ninguna a destiempo o en un tejado. */
    @Test
    void everyOriginalIsComplete() {
        assertEquals(Set.of("deer", "boar", "raccoon", "owl", "crow", "eagle", "bear",
                "puma", "snake", "scorpion", "crocodile", "shark", "jellyfish", "crab",
                "butterfly", "firefly", "beetle", "moss_stag", "ember_lizard", "void_moth"), originals().stream().map(VariantDefinition::id)
                .collect(Collectors.toSet()));
        assertEquals(List.of(), OverhaulValidator.validateOriginals(VARIANTS,
                RULES.stream().map(ExtraSpawnRule::variant).collect(Collectors.toSet())));
        for (VariantDefinition v : originals()) {
            assertTrue(v.replaceVanillaLoot(), v.id() + " suelta el botín de su base");
            assertTrue(v.rules().sounds() != null, v.id() + " suena como su base");
            List<ExtraSpawnRule> rules = RULES.stream().filter(rule -> rule.variant().equals(v.id())).toList();
            assertEquals(1, rules.size(), v.id());
            ExtraSpawnRule rule = rules.getFirst();
            assertTrue(rule.place() != null && rule.enabled() && !rule.biomes().isEmpty()
                    && rule.minPlayerDistance() >= 24, v.id());
            assertTrue(rule.place() != SpawnPlace.SURFACE || !v.conditions().nearbyBlocks().isEmpty(),
                    v.id() + " puede nacer en un tejado");
        }
    }

    /** Lo que su base haría sola y a ellas las delataría: arder al sol, meterse en la piedra o acabar siendo otra cosa. */
    @Test
    void noneBurnsHidesOrTransforms() {
        for (VariantDefinition v : originals()) {
            Set<Forbid> forbid = v.rules().forbid();
            if (v.entityType().equals("DROWNED")) {
                assertTrue(forbid.contains(Forbid.BURN_IN_DAY), v.id() + " arde de día");
                assertEquals(0.0, v.stats().get("spawn_reinforcements"), v.id() + " llama a ahogados al golpearlo");
            }
            if (Set.of("DROWNED", "PIG").contains(v.entityType())) {
                assertTrue(forbid.contains(Forbid.TRANSFORM), v.id() + " se convierte en otra cosa");
            }
            if (v.entityType().equals("DOLPHIN")) {
                assertEquals(Set.of("random_swimming"), v.rules().lastGoals(), v.id() + " pasea en vez de morder");
            }
            if (v.entityType().equals("SILVERFISH")) {
                assertTrue(v.rules().removeGoals().containsAll(
                        Set.of("silverfish_merge_with_stone", "silverfish_wake_up_friends")), v.id() + " es una lepisma");
            }
        }
    }

    @Test
    void theirSoundsExist() throws Exception {
        Set<String> known = new HashSet<>();
        for (var field : org.bukkit.Sound.class.getFields()) {
            known.add(field.getName());
        }
        assertEquals(List.of(), OverhaulValidator.validateSounds(VARIANTS,
                sound -> known.contains(sound.replace('.', '_').toUpperCase(java.util.Locale.ROOT))));
        for (TraitDefinition trait : TRAITS.values()) {
            assertTrue(trait.alarm() == null || known.contains(
                    trait.alarm().sound().replace('.', '_').toUpperCase(java.util.Locale.ROOT)), trait.id());
        }
    }

    // ============ Élites ============

    private static List<EliteDefinition> elites() throws IOException {
        return yamls("elites").stream().map(new EliteParser()::parse).toList();
    }

    @Test
    void everyEliteNamesWhatExists() throws IOException {
        EliteRules rules = EliteRules.from(YamlConfiguration.loadConfiguration(
                RESOURCES.resolve("elites/_rules.yml").toFile()));
        Set<String> rarities = YamlConfiguration.loadConfiguration(RESOURCES.resolve("config.yml").toFile())
                .getConfigurationSection("rarities.tiers").getKeys(false);
        assertFalse(elites().isEmpty());
        assertEquals(List.of(), OverhaulValidator.validateElites(elites(), rules, rarities, BEHAVIORS.values(),
                TRAITS.keySet(), LOOT.keySet(), BundledContentTest::attribute));
    }

    @Test
    void theSixteenAreThere() throws IOException {
        assertEquals(Set.of("swift", "armored", "regenerating", "berserker", "vampiric", "fiery", "glacial", "venomous",
                "volatile", "spectral", "summoner", "protector", "blinking", "giant", "corrupted", "arcane"),
                elites().stream().map(EliteDefinition::id).collect(Collectors.toSet()));
    }

    /** Un efecto mal escrito no hace nada y no avisa. */
    @Test
    void eliteEffectsExist() throws Exception {
        for (EliteDefinition elite : elites()) {
            for (String ability : elite.behavior().abilities()) {
                for (MobSkill skill : BEHAVIORS.get(ability).skills()) {
                    for (MobAction action : skill.actions()) {
                        if (!action.param("effect", "").isEmpty()) {
                            org.bukkit.potion.PotionEffectType.class.getField(action.param("effect", ""));
                        }
                    }
                }
            }
        }
    }

    private static boolean attribute(String name) {
        try {
            org.bukkit.attribute.Attribute.class.getField(name);
            return true;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }

    @Test
    void everyEliteHasItsNameInThreeLanguages() throws IOException {
        for (String locale : List.of("es", "en", "pt_BR")) {
            YamlConfiguration lang = YamlConfiguration.loadConfiguration(
                    RESOURCES.resolve("lang/" + locale + ".yml").toFile());
            for (EliteDefinition elite : elites()) {
                assertTrue(lang.isString("overhaul.elite." + elite.id() + ".name"), locale + ": falta " + elite.id());
            }
        }
    }

    /** Nada mata sin avisar: lo que hace daño alrededor dibuja antes su círculo. */
    @Test
    void eliteAreaDamageWarnsFirst() throws IOException {
        for (EliteDefinition elite : elites()) {
            for (String ability : elite.behavior().abilities()) {
                for (MobSkill skill : BEHAVIORS.get(ability).skills()) {
                    for (MobAction action : skill.actions()) {
                        assertFalse(action.type().equals("EXPLOSION"), elite.id());
                        assertTrue(!action.type().equals("BLAST")
                                || Integer.parseInt(action.param("fuse-ticks", "30")) >= 20, elite.id());
                    }
                }
            }
        }
    }

    private static List<MobDefinition> mobs() throws IOException {
        return yamls("mobs").stream().map(new MobParser()::parse).toList();
    }

    /** Los hechizos que vienen con RPGRoll-Magic, leídos de su YAML. */
    private static SpellAction.Spells magic() throws IOException {
        Map<String, SpellAction.Reach> reaches = new HashMap<>();
        try (Stream<Path> files = Files.list(Path.of("../magic/src/main/resources/spells"))) {
            for (Path file : files.toList()) {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
                double radius = 0;
                double width = 0;
                for (Map<?, ?> component : yaml.getMapList("components")) {
                    switch (component.get("type").toString()) {
                        case "DAMAGE_AREA" -> radius = Math.max(radius, ((Number) component.get("radius")).doubleValue());
                        case "PROJECTILE" -> width = Math.max(width, ((Number) component.get("hit-radius")).doubleValue());
                        default -> {
                        }
                    }
                }
                reaches.put(yaml.getString("id"), new SpellAction.Reach(radius, width, Set.of()));
            }
        }
        return new SpellAction.Spells() {
            @Override
            public boolean has(String id) {
                return reaches.containsKey(id);
            }

            @Override
            public SpellAction.Reach reach(String id) {
                return reaches.get(id);
            }

            @Override
            public void cast(String id, org.bukkit.entity.LivingEntity caster, org.bukkit.Location aim, boolean fromAim,
                    double power, java.util.function.Predicate<org.bukkit.entity.Player> victims,
                    java.util.function.BiConsumer<org.bukkit.entity.Player, Double> damage) {
            }
        };
    }

    @Test
    void everyAltarIsThere() throws IOException {
        assertEquals(Set.of("forest_guardian", "crypt_king", "infernal_lord", "glacial_titan", "arachnid_queen",
                "spectral_knight", "stone_colossus", "void_devourer", "abyssal_serpent", "elemental_dragon",
                "ancient_mimic", "celestial_guardian", "crystal_golem", "corrupted_beast"),
                yamls("encounters").stream().map(yaml -> yaml.getString("id")).collect(java.util.stream.Collectors.toSet()));
    }

    /** Lo que invoca un ataque se va antes de que se junten más de seis. */
    @Test
    void noBossFillsItsArena() throws IOException {
        for (YamlConfiguration yaml : yamls("mobs/bosses")) {
            var list = yaml.getConfigurationSection("attacks.list");
            for (String id : list == null ? Set.<String>of() : list.getKeys(false)) {
                for (String when : List.of("start", "hit", "end")) {
                    for (Map<?, ?> action : list.getMapList(id + "." + when)) {
                        if ("SUMMON".equals(action.get("type"))) {
                            double wait = Double.parseDouble(list.getString(id + ".cooldown").replace("s", ""));
                            double waves = Math.ceil(((Number) action.get("seconds")).doubleValue() / wait);
                            assertTrue(((Number) action.get("amount")).intValue() * waves <= 6, yaml.getString("id") + "." + id);
                        }
                    }
                }
            }
        }
    }

    @Test
    void theBundledBossesAreClean() throws IOException {
        List<EncounterDefinition> altars = yamls("encounters").stream().map(new EncounterParser()::parse).toList();
        assertFalse(altars.isEmpty());
        ActionRegistry registry = new ActionRegistry(null);
        BuiltinMobActions.registerAll(registry, null, null);
        OverhaulActions.registerAll(registry, null);
        SpellAction.register(registry, () -> SpellAction.Spells.NONE, mob -> null);
        List.of("BURROW", "GRAB", "DIVE", "FLY").forEach(type -> registry.register(type, (action, context) -> { }));
        assertEquals(List.of(), BossValidator.validate(mobs(), altars, new BossValidator.Known(registry.types(),
                model -> ModelFolder.animations(RESOURCES.resolve("models"), model), biome -> true,
                block -> Material.matchMaterial(block) != null, item -> Material.matchMaterial(item) != null, Set.of(),
                magic())));
        for (EncounterDefinition altar : altars) {
            assertTrue(Material.matchMaterial(altar.icon()) != null, altar.id() + ": " + altar.icon());
        }
    }

    /** El gesto y el golpe acaban a la vez: la animación dura el aviso y un poco más para volver. */
    @Test
    void bossAnimationsLastAsLongAsTheirWarning() throws IOException {
        int checked = 0;
        for (MobDefinition mob : mobs()) {
            for (AttackDefinition attack : mob.attacks().list()) {
                if (attack.animation() == null) {
                    continue; // con el aspecto del juego: solo avisa la marca del suelo
                }
                double seconds = 0;
                for (var animation : JsonParser.parseString(Files.readString(RESOURCES.resolve(
                        "models/" + mob.model().modelEngineId() + ".bbmodel"))).getAsJsonObject().getAsJsonArray("animations")) {
                    if (animation.getAsJsonObject().get("name").getAsString().equals(attack.animation())) {
                        seconds = animation.getAsJsonObject().get("length").getAsDouble();
                    }
                }
                assertEquals(attack.warnTicks() / 20.0 + 0.35, seconds, 0.03, mob.id() + ": " + attack.id());
                checked++;
            }
        }
        assertTrue(checked > 0);
    }

    /** Un perfil mal escrito no avisa hasta que alguien mira la consola: la criatura pelearía como cualquiera. */
    @Test
    void everyAiProfileExistsAndCanBeUsed() throws Exception {
        java.nio.file.Path root = java.nio.file.Path.of("src/main/resources");
        java.util.Set<String> profiles = new java.util.HashSet<>();
        try (var files = java.nio.file.Files.list(root.resolve("ai"))) {
            files.map(file -> file.getFileName().toString().replace(".yml", "")).forEach(profiles::add);
        }
        java.util.List<String> bosses = new java.util.ArrayList<>();
        int written = 0;
        for (String folder : java.util.List.of("variants", "elites", "mobs")) {
            try (var files = java.nio.file.Files.walk(root.resolve(folder))) {
                for (java.nio.file.Path file : files.filter(f -> f.toString().endsWith(".yml")
                        && !f.getFileName().toString().startsWith("_")).toList()) {
                    var yaml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file.toFile());
                    String profile = yaml.getString("ai-profile", yaml.getString("ai.profile"));
                    if (file.getParent().getFileName().toString().equals("bosses")) {
                        assertNotNull(profile, file + " no dice cómo pelea");
                        bosses.add(profile);
                    }
                    if (profile == null) {
                        continue;
                    }
                    written++;
                    assertTrue(profiles.contains(profile), file + ": " + profile);
                    String type = yaml.getString("entity", yaml.getString("base-entity-type"));
                    if (type != null) {
                        assertNotEquals(com.sack.rpgroll.mobs.ai.AiRules.Control.NONE,
                                com.sack.rpgroll.mobs.ai.AiRules.control(org.bukkit.entity.EntityType.valueOf(type),
                                        folder.equals("mobs")), file + ": " + type + " no lo usaría");
                    }
                }
            }
        }
        assertEquals(yamls("mobs/bosses").size(), bosses.size());
        assertTrue(new java.util.HashSet<>(bosses).size() >= 7, "cada jefe a su manera: " + bosses);
        assertTrue(written >= 30, "solo " + written);
    }

}
