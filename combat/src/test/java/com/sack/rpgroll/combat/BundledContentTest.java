package com.sack.rpgroll.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.combat.config.MovesetParser;
import com.sack.rpgroll.combat.config.WeaponParser;
import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.combat.model.OnHit;
import com.sack.rpgroll.combat.weapon.WeaponCatalog;
import com.sack.rpgroll.combat.weapon.WeaponDef;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** El contenido de fábrica carga entero y es coherente. */
class BundledContentTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Set<String> FAMILIES = Set.of("short_sword", "longsword", "greatsword", "dagger", "katana",
            "rapier", "saber", "spear", "halberd", "scythe", "sickle", "mace", "warhammer", "battle_axe", "gauntlets",
            "claws", "staff", "whip", "light_shield", "heavy_shield",
            "long_bow", "short_bow", "heavy_crossbow", "chakram", "arcane_staff");

    private static List<Path> files(Path folder) throws Exception {
        try (Stream<Path> walk = Files.walk(folder)) {
            return walk.filter(p -> p.toString().endsWith(".yml")).sorted().toList();
        }
    }

    private static YamlConfiguration yaml(Path file) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString(Files.readString(file));
        return config;
    }

    private static List<Moveset> families() throws Exception {
        List<Moveset> out = new ArrayList<>();
        for (Path p : files(RESOURCES.resolve("combos"))) {
            out.add(new MovesetParser().parse(yaml(p)));
        }
        return out;
    }

    private static List<WeaponDef> weapons() throws Exception {
        List<WeaponDef> out = new ArrayList<>();
        for (Path p : files(RESOURCES.resolve("weapons"))) {
            out.add(new WeaponParser().parse(yaml(p)));
        }
        return out;
    }

    private static List<AttackDef> attacks(Moveset m) {
        return Stream.of(m.light(), m.dual(), m.special().values()).flatMap(java.util.Collection::stream).toList();
    }

    @Test
    void everyMeleeFamilyIsThereWithAComboAndAHeavyAttack() throws Exception {
        Map<String, Moveset> byId = families().stream().collect(Collectors.toMap(Moveset::id, m -> m));
        assertEquals(new TreeSet<>(FAMILIES), new TreeSet<>(byId.keySet()));
        byId.values().forEach(m -> {
            if (m.ranged() != null) {
                return;
            }
            assertTrue(m.light().size() >= 2, m.id() + " necesita un combo");
            assertTrue(m.special().size() >= 2, m.id() + " necesita ataques especiales");
        });
        assertTrue(byId.get("dagger").dual().size() >= 2);
        assertTrue(byId.get("battle_axe").dual().size() >= 2);
        for (String bow : List.of("long_bow", "short_bow", "heavy_crossbow")) {
            assertTrue(byId.get(bow).ranged() != null && byId.get(bow).light().isEmpty(), bow);
        }
        assertTrue(byId.get("chakram").special().containsKey(AttackKind.THROW));
    }

    @Test
    void noTwoFamiliesFightTheSame() throws Exception {
        Set<String> seen = new TreeSet<>();
        for (Moveset m : families()) {
            if (m.light().isEmpty()) {
                continue;
            }
            assertTrue(seen.add(m.light().stream().map(AttackDef::shape).toList().toString() + m.light().stream()
                    .map(a -> a.windup() + "/" + a.recovery()).toList()), m.id() + " repite los movimientos de otra");
        }
    }

    @Test
    void everyWeaponLoadsWithoutWarningsAndEveryFamilyHasItsOwnItem() throws Exception {
        List<String> warnings = new ArrayList<>();
        WeaponCatalog catalog = new WeaponCatalog();
        catalog.load(families(), weapons(), warnings::add);
        assertEquals(List.of(), warnings);
        Set<String> withItem = catalog.all().stream().filter(w -> w.def().item() != null)
                .map(w -> w.family().id()).collect(Collectors.toCollection(TreeSet::new));
        // El báculo pelea con los catalizadores de RPGRoll-Magic: sin Magic no sería más que un bastón.
        Set<String> expected = new TreeSet<>(FAMILIES);
        expected.remove("arcane_staff");
        assertEquals(expected, withItem);
    }

    /** Daño por segundo a un solo objetivo con el combo entero: la espada de hierro vanilla da 9,6. */
    @Test
    void ironWeaponsDealComparableDamage() throws Exception {
        Map<String, Moveset> byId = families().stream().collect(Collectors.toMap(Moveset::id, m -> m));
        List<String> off = new ArrayList<>();
        for (WeaponDef w : weapons()) {
            // Las especiales van un escalón por encima: las limita specialWeaponsAreModestlyStronger.
            if (w.item() == null || !w.attacks().isEmpty()) {
                continue;
            }
            Moveset family = byId.get(w.family());
            if (family.light().isEmpty()) {
                continue;
            }
            for (List<AttackDef> combo : List.of(family.light(), family.combo(true))) {
                double damage = combo.stream().mapToDouble(a -> a.damage() * a.hits()).sum();
                int ticks = combo.stream()
                        .mapToInt(a -> a.windup() + (a.hits() - 1) * a.hitInterval() + a.recovery()).sum();
                double dps = w.item().damage() * damage * 20 / ticks;
                // Los escudos pegan menos: su gracia es la guardia.
                boolean shield = family.id().endsWith("_shield");
                if (shield ? dps < 4.5 || dps > 7.5 : dps < 7 || dps > 12) {
                    off.add(w.id() + " hace " + Math.round(dps * 10) / 10.0);
                }
            }
        }
        assertEquals(List.of(), off);
    }

    /** Daño por tick de lo que sigue, a un objetivo y por la espalda: el multiplicador sobre el daño del arma. */
    private static double pace(List<AttackDef> attacks, double charge, int extraTicks) {
        double damage = attacks.stream().mapToDouble(a -> a.damage() * a.hits() * a.backstab()).sum() * charge;
        return damage / (extraTicks + attacks.stream()
                .mapToInt(a -> a.windup() + (a.hits() - 1) * a.hitInterval() + a.recovery()).sum());
    }

    /**
     * Cargar el pesado y usar la técnica tienen que merecer la pena: quien carga pierde como mucho un 30 % del daño por
     * segundo del combo (a cambio rompe guardias) y la técnica, con su recarga, lo supera en un 20 %. Un escudo es para
     * defender: a su técnica le basta con igualarlo. La del báculo, además, lanza un hechizo.
     */
    @Test
    void chargingAndTechniquesAreWorthIt() throws Exception {
        WeaponCatalog catalog = new WeaponCatalog();
        catalog.load(families(), weapons(), w -> { });
        List<String> off = new ArrayList<>();
        for (Moveset m : Stream.concat(families().stream(), catalog.all().stream().map(w -> w.family())).toList()) {
            if (m.light().isEmpty()) {
                continue;
            }
            double combo = pace(m.light(), 1, 0);
            AttackDef heavy = m.special().get(AttackKind.HEAVY);
            double charged = pace(List.of(heavy), heavy.chargeAt(heavy.chargeTicks()), heavy.chargeTicks()) / combo;
            if (heavy.chargeTicks() > 0 && (charged < 0.7 || charged > 1)) {
                off.add(m.id() + ": el pesado cargado rinde " + charged);
            }
            AttackDef technique = m.special().get(AttackKind.TECHNIQUE);
            double worth = pace(List.of(technique), 1, 0) / combo;
            if (technique.spell() == null && worth < (m.id().endsWith("_shield") ? 1 : 1.2)) {
                off.add(m.id() + ": la técnica rinde " + worth);
            }
        }
        assertEquals(List.of(), off);
    }

    /**
     * Bloquean las de dos manos y los escudos. Una de una mano con guardia se quedaría el clic derecho y no dejaría
     * comer ni poner antorchas con la otra mano. El clic derecho de los arcos tensa y el del báculo es de Magic.
     */
    @Test
    void onlyTwoHandedFamiliesAndShieldsGuard() throws Exception {
        for (Moveset m : families()) {
            boolean rightClickTaken = m.ranged() != null || m.id().equals("arcane_staff");
            assertEquals((m.twoHanded() || m.id().endsWith("_shield")) && !rightClickTaken, m.guard() != null,
                    m.id());
        }
    }

    @Test
    void heavyAttacksPressTheGuardHarder() throws Exception {
        for (Moveset m : families()) {
            if (m.ranged() != null) {
                continue;
            }
            assertTrue(m.special().get(AttackKind.HEAVY).guardDamage() >= 2, m.id());
        }
    }

    /** Cada familia tiene técnica, y pide maestría y recarga: si no, sería un ataque más sin coste. */
    @Test
    void everyFamilyHasATechniqueBehindMasteryAndACooldown() throws Exception {
        for (Moveset m : families()) {
            AttackDef technique = m.special().get(AttackKind.TECHNIQUE);
            assertTrue(technique != null && technique.mastery() > 0 && technique.cooldown() >= 200, m.id());
        }
    }

    /** Las armas especiales: técnica o contraataque propios y, como mucho, un 25 % más de daño que la de hierro. */
    @Test
    void specialWeaponsAreModestlyStronger() throws Exception {
        Map<String, WeaponDef> iron = weapons().stream().filter(w -> w.id().startsWith("iron_"))
                .collect(Collectors.toMap(WeaponDef::family, w -> w));
        List<WeaponDef> special = weapons().stream().filter(w -> !w.attacks().isEmpty()).toList();
        assertEquals(10, special.size());
        for (WeaponDef w : special) {
            double ratio = w.item().damage() / iron.get(w.family()).item().damage();
            assertTrue(ratio >= 1 && ratio <= 1.25, w.id() + " pega " + ratio + " veces la de hierro");
            w.attacks().values().forEach(a -> assertTrue(a.launch() <= 0.15 && a.heal() <= 0.3, w.id()));
        }
    }

    /** Los hace tools/combat/armas.py: un arma nueva sin modelo saldría como un cubo morado. */
    @Test
    void everyOwnWeaponHasItsModelInTheJar() throws Exception {
        Path pack = RESOURCES.resolve("resourcepack/assets/rpgroll_combat");
        assertTrue(Files.exists(RESOURCES.resolve("resourcepack/pack.yml")));
        Set<String> own = new TreeSet<>();
        for (WeaponDef w : weapons()) {
            if (w.item() == null) {
                continue;
            }
            own.add(w.id() + ".json");
            assertEquals("rpgroll_combat:" + w.id(), w.item().model());
            Matcher models = Pattern.compile("rpgroll_combat:item/(\\w+)")
                    .matcher(Files.readString(pack.resolve("items/" + w.id() + ".json")));
            assertTrue(models.find(), w.id());
            do {
                String model = Files.readString(pack.resolve("models/item/" + models.group(1) + ".json"));
                Matcher parent = Pattern.compile("\"(?:0|parent)\":\"rpgroll_combat:item/(\\w+)\"").matcher(model);
                assertTrue(parent.find() && Files.exists(pack.resolve("textures/item/" + parent.group(1) + ".png")),
                        models.group(1));
            } while (models.find());
        }
        try (Stream<Path> items = Files.list(pack.resolve("items"))) {
            assertEquals(own, items.filter(Files::isRegularFile).map(p -> p.getFileName().toString())
                    .collect(Collectors.toCollection(TreeSet::new)));
        }
    }

    /** El arco se dibuja tenso cuando dispara con toda su potencia, no a los 20 ticks del arco del juego. */
    @Test
    void theBowsAreDrawnAtThePaceOfTheirFamily() throws Exception {
        Map<String, Moveset> byId = families().stream().collect(Collectors.toMap(Moveset::id, m -> m));
        for (WeaponDef w : weapons()) {
            if (w.item() == null || w.item().material() != Material.BOW) {
                continue;
            }
            Matcher scale = Pattern.compile("\"scale\":([\\d.]+)").matcher(Files.readString(
                    RESOURCES.resolve("resourcepack/assets/rpgroll_combat/items/" + w.id() + ".json")));
            assertTrue(scale.find(), w.id());
            assertEquals(1.0 / byId.get(w.family()).ranged().drawTicks(), Double.parseDouble(scale.group(1)), 1e-4, w.id());
        }
    }

    /** Las de hierro salen de la mesa de crafteo; las especiales, de mejorar en la de herrería la de su familia. */
    @Test
    void everyOwnWeaponCanBeMadeAndNoTwoShareARecipe() throws Exception {
        Map<String, WeaponDef> byId = weapons().stream().collect(Collectors.toMap(WeaponDef::id, w -> w));
        Set<String> shapes = new TreeSet<>();
        for (WeaponDef w : byId.values()) {
            if (w.item() == null) {
                continue;
            }
            boolean special = !w.attacks().isEmpty();
            assertEquals(special, w.item().craft() == null, w.id());
            assertEquals(special, w.item().forge() != null, w.id());
            if (special) {
                assertEquals(w.family(), byId.get(w.item().forge().base()).family(), w.id());
                assertTrue(shapes.add(w.item().forge().toString()), w.id());
                continue;
            }
            // El juego también acepta la receta del revés.
            String shape = grid(w.item().craft(), false);
            String mirrored = grid(w.item().craft(), true);
            assertTrue(shapes.add(shape) && (shape.equals(mirrored) || shapes.add(mirrored)), w.id());
        }
    }

    private static String grid(WeaponDef.Craft craft, boolean mirrored) {
        return craft.shape().stream().map(row -> mirrored ? new StringBuilder(row).reverse().toString() : row)
                .map(row -> row.chars().mapToObj(c -> String.valueOf(craft.keys().get((char) c)))
                        .collect(Collectors.joining(",")))
                .collect(Collectors.joining("/"));
    }

    /** La maza conserva el golpe en caída del juego: tiene que costar su núcleo pesado. */
    @Test
    void theMaceCostsAHeavyCore() throws Exception {
        for (WeaponDef w : weapons()) {
            if (w.item() != null && w.item().material() == Material.MACE && w.item().craft() != null) {
                assertTrue(w.item().craft().keys().containsValue(Material.HEAVY_CORE), w.id());
            }
        }
    }

    /** Se suma al empujón vanilla (0,4 en el suelo): con 0,45 el martillo subía al golpeado unos 4 bloques. */
    @Test
    void nothingLaunchesHigherThanTwoBlocks() throws Exception {
        List<String> high = new ArrayList<>();
        for (Moveset m : families()) {
            attacks(m).stream().filter(a -> a.launch() > 0.15).forEach(a -> high.add(m.id() + "/" + a.id()));
        }
        assertEquals(List.of(), high);
    }

    @Test
    void statesComeFromTheEffectsModule() throws Exception {
        Set<String> effects = files(Path.of("../effects/src/main/resources/effects")).stream()
                .map(p -> p.getFileName().toString().replace(".yml", "")).collect(Collectors.toSet());
        for (Moveset m : families()) {
            for (AttackDef a : attacks(m)) {
                for (OnHit hit : a.onHit()) {
                    assertTrue(hit.effect() == null || effects.contains(hit.effect()), m.id() + ": " + hit);
                }
            }
        }
        for (WeaponDef w : weapons()) {
            w.attacks().values().stream().flatMap(a -> a.onHit().stream())
                    .forEach(hit -> assertTrue(hit.effect() == null || effects.contains(hit.effect()), w.id()));
        }
    }

    /** Los catalizadores de Magic que nombramos existen. */
    @Test
    void magicCatalystsExist() throws Exception {
        Set<String> catalysts = new TreeSet<>();
        for (Path p : files(Path.of("../magic/src/main/resources/catalysts"))) {
            catalysts.add(yaml(p).getString("id"));
        }
        List<String> missing = new ArrayList<>();
        for (WeaponDef w : weapons()) {
            w.catalysts().stream().filter(c -> !catalysts.contains(c)).forEach(c -> missing.add(w.id() + ": " + c));
        }
        assertEquals(List.of(), missing);
        assertTrue(weapons().stream().anyMatch(w -> !w.catalysts().isEmpty()));
    }

    /** Los ids de Items que nombramos existen en los packs: si uno se renombra, el arma perdería su familia. */
    @Test
    void itemsIdsExist() throws Exception {
        Set<String> ids = new TreeSet<>();
        List<Path> roots = new ArrayList<>(List.of(Path.of("../items/src/main/resources/packs")));
        try (Stream<Path> packs = Files.list(Path.of("../packs"))) {
            packs.map(p -> p.resolve("RPGRoll-Items/packs")).filter(Files::isDirectory).forEach(roots::add);
        }
        for (Path root : roots) {
            for (Path p : files(root)) {
                ids.add(String.valueOf(yaml(p).getString("id")));
            }
        }
        for (WeaponDef w : weapons()) {
            assertTrue(ids.containsAll(w.items()), w.id() + " → " + w.items());
        }
    }
}
