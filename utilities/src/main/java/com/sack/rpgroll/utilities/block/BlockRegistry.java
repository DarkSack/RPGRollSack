package com.sack.rpgroll.utilities.block;

import java.util.function.Predicate;
import com.sack.rpgroll.utilities.api.ExpansionTexts;
import com.sack.rpgroll.utilities.recipe.RecipeLoader.SourceReader;
import com.sack.rpgroll.utilities.recipe.RecipesConfig.Problem;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntToLongFunction;
import java.util.logging.Logger;

/**
 * Los bloques de las carpetas {@code blocks/} de todos los plugins. Lo que existe se decide al arrancar; con
 * {@code /rpgu reload} cambian nombres, aspecto y recetas, y lo demás se avisa para el reinicio. Un archivo roto conserva
 * su última versión buena. Solo hilo principal, menos {@link #look}.
 */
public final class BlockRegistry {
    private static final String PACK = "resourcepack/assets/rpgroll_utilities/";

    /** Lo que deja una recarga: ids con cambios que piden reiniciar y con el aspecto cambiado. */
    public record Reload(List<String> restartPending, Set<String> lookChanged) {}

    /** Una lectura de la carpeta de un plugin, sin aplicar. {@code broken}: ids cuyo archivo no se pudo usar ahora. */
    private record Read(Map<String, BlockDef> defs, Map<String, String> paths, Set<String> broken, List<Problem> problems,
                        double energy, double time) {}

    private static final class Owner {
        private final Plugin plugin;
        private final File folder;
        private final JarResources jar;
        private final Set<String> required;
        private final Map<String, BlockDef.Restart> boot = new HashMap<>();
        private final Set<String> active = new HashSet<>();
        private final Map<String, String> paths = new HashMap<>();

        private Owner(Plugin plugin, File folder, JarResources jar, Set<String> required) {
            this.plugin = plugin;
            this.folder = folder;
            this.jar = jar;
            this.required = Set.copyOf(required);
        }
    }

    private final Logger log;
    private final IntToLongFunction energy;
    private final Predicate<String> installed;
    private final Map<Plugin, Owner> owners = new LinkedHashMap<>();
    private final Map<String, Owner> claimed = new HashMap<>();
    private final Map<String, BlockDef> defs = new HashMap<>();
    private final Map<String, YamlConfiguration> sections = new HashMap<>();
    private final Set<String> broken = new HashSet<>();
    private final Map<Plugin, List<Problem>> problems = new LinkedHashMap<>();
    private volatile Map<String, BlockLook> looks = Map.of();
    private volatile String locale = "es";

    /** @param energy el búfer de un nivel */
    public BlockRegistry(Logger log, IntToLongFunction energy) {
        this(log, energy, plugin -> false);
    }

    /** @param installed si un plugin está instalado, aunque aún no se haya activado: para {@code disable-with} */
    public BlockRegistry(Logger log, IntToLongFunction energy, Predicate<String> installed) {
        this.log = log;
        this.energy = energy;
        this.installed = installed;
    }

    /**
     * Copia los bloques de serie que falten, lee la carpeta y devuelve los bloques activos, en orden de ruta. Los que
     * repiten un id de otro plugin se omiten con {@code duplicate}.
     *
     * @param config la sección {@code blocks} del config.yml del plugin, o null
     */
    public List<BlockDef> register(Plugin plugin, File folder, JarResources jar, ConfigurationSection config) {
        return register(plugin, folder, jar, config, Set.of());
    }

    /**
     * Como el anterior; un id de {@code required} cuyo archivo falta, está roto o apagado se lee del jar y se registra
     * igual, con el problema {@code required}. La base lo usa para las tres mesas: sin ellas no se fabrica nada.
     */
    public List<BlockDef> register(Plugin plugin, File folder, JarResources jar, ConfigurationSection config,
                                   Set<String> required) {
        Owner o = new Owner(plugin, folder, jar, required);
        owners.put(plugin, o);
        try {
            BlockFolder.syncDefaults(folder, jar, new StockFiles(folder.toPath().toAbsolutePath().getParent(), jar, plugin.getName(), log));
        } catch (IOException e) {
            log.warning(plugin.getName() + "/blocks: no se pudieron copiar los bloques de serie: " + e.getMessage());
        }
        Read r = read(o, config, true);
        List<BlockDef> out = new ArrayList<>();
        Map<String, BlockLook> l = new HashMap<>(looks);
        for (BlockDef d : r.defs().values()) {
            o.boot.put(d.id(), d.restart());
            if (!d.enabled()) continue;
            o.active.add(d.id());
            claimed.put(d.id(), o);
            l.put(d.id(), look(o, d));
            out.add(d);
        }
        looks = Map.copyOf(l);
        apply(o, r);
        return out;
    }

    /** Vuelve a leer todas las carpetas y aplica lo que se puede aplicar en marcha. */
    public Reload reload() {
        Set<String> pending = new TreeSet<>();
        Set<String> changed = new HashSet<>();
        Map<String, BlockLook> l = new HashMap<>(looks);
        for (Owner o : owners.values()) {
            o.plugin.reloadConfig();
            Read r = read(o, config(o), true);
            for (var e : o.boot.entrySet()) {
                BlockDef now = r.defs().get(e.getKey());
                if (now == null && r.broken().contains(e.getKey())) continue; // roto: es un problema, no un reinicio
                if (now == null ? e.getValue().enabled() : !now.restart().equals(e.getValue())) pending.add(e.getKey());
            }
            r.defs().values().stream().filter(d -> !o.boot.containsKey(d.id()) && d.enabled()).forEach(d -> pending.add(d.id()));
            for (String id : o.active) {
                BlockDef d = r.defs().get(id);
                if (d == null) continue;
                BlockLook look = look(o, d);
                if (!look.equals(l.put(id, look))) changed.add(id);
            }
            apply(o, r);
        }
        looks = Map.copyOf(l);
        return new Reload(List.copyOf(pending), Set.copyOf(changed));
    }

    /** Los problemas de las carpetas tal como están ahora, sin aplicar nada. */
    public List<Problem> check() {
        List<Problem> out = new ArrayList<>();
        for (Owner o : owners.values()) {
            out.addAll(read(o, config(o), false).problems());
        }
        return List.copyOf(out);
    }

    /** Los de la última lectura. */
    public List<Problem> problems() {
        return problems.values().stream().flatMap(List::stream).toList();
    }

    /** Las recetas del bloque en su última versión buena; lanza si su archivo está roto ahora o nunca se leyó. */
    public SourceReader recipes(String id) {
        return () -> {
            YamlConfiguration s = sections.get(id);
            if (s == null || broken.contains(id)) {
                throw new InvalidConfigurationException("el archivo del bloque '" + id + "' no es válido ahora");
            }
            return s;
        };
    }

    /** El archivo del bloque como sale en los avisos ({@code <Plugin>/blocks/<ruta>}). */
    public String file(String id) {
        Owner o = claimed.get(id);
        String p = o == null ? null : o.paths.get(id);
        return p == null ? "blocks/" + id + ".yml" : p;
    }

    /** Sin bloqueo: se lee desde los menús y los displays. */
    public Optional<BlockLook> look(String id) {
        return Optional.ofNullable(looks.get(id));
    }

    /** Los nombres de los archivos: {@code device.<id>.name} en el idioma de la base, si el archivo lo trae. */
    public ExpansionTexts texts() {
        return new ExpansionTexts() {
            @Override public String raw(String key, Object... placeholderPairs) {
                if (!key.startsWith("device.") || !key.endsWith(".name")) return key;
                BlockDef d = defs.get(key.substring(7, key.length() - 5));
                String name = d == null ? null : d.names().get(locale);
                return name == null ? key : name;
            }
            @Override public void reload(String l) {
                locale = l;
            }
        };
    }

    public void remove(Plugin plugin) {
        Owner o = owners.remove(plugin);
        if (o == null) return;
        problems.remove(plugin);
        Map<String, BlockLook> l = new HashMap<>(looks);
        for (String id : o.active) {
            claimed.remove(id);
            defs.remove(id);
            sections.remove(id);
            broken.remove(id);
            l.remove(id);
        }
        looks = Map.copyOf(l);
    }

    /** Guarda las versiones buenas de los bloques activos y los problemas, y los deja en el log. */
    private void apply(Owner o, Read r) {
        for (String id : o.active) {
            BlockDef d = r.defs().get(id);
            if (d != null) {
                defs.put(id, d);
                sections.put(id, BlockFile.recipeSection(d, r.energy(), r.time()));
                broken.remove(id);
            } else if (r.broken().contains(id)) {
                broken.add(id);
            }
        }
        o.paths.putAll(r.paths());
        problems.put(o.plugin, r.problems());
        r.problems().forEach(p -> log.warning(p.reason().equals("required")
                ? p.file() + ": '" + p.recipe() + "' falta, está roto o apagado; se usa el del jar."
                : p.file() + ": el bloque '" + p.recipe() + "' se omite (" + p.reason() + ")."));
    }

    private static ConfigurationSection config(Owner o) {
        return o.plugin.getConfig() == null ? null : o.plugin.getConfig().getConfigurationSection("blocks");
    }

    private double multiplier(Owner o, ConfigurationSection c, String key, boolean warn) {
        return BlockFile.multiplier(c == null ? null : c.get(key), raw -> {
            if (warn) log.warning(o.plugin.getName() + "/config.yml: blocks." + key + " '" + raw
                    + "' no es un número mayor que 0; se usa 1.0.");
        });
    }

    /** @param warn avisa en el log de los multiplicadores no válidos (no en {@link #check()}) */
    private Read read(Owner o, ConfigurationSection config, boolean warn) {
        BlockFolder.Scan scan = BlockFolder.scan(o.folder);
        String prefix = o.plugin.getName() + "/blocks/";
        List<Problem> problems = new ArrayList<>();
        scan.problems().forEach(p -> problems.add(new Problem(prefix + p.file(), p.recipe(), p.reason())));
        double energyBy = multiplier(o, config, "energy-multiplier", warn);
        double timeBy = multiplier(o, config, "time-multiplier", warn);
        Map<String, BlockDef> found = new LinkedHashMap<>();
        Map<String, String> paths = new HashMap<>();
        Set<String> bad = new HashSet<>();
        for (BlockFolder.Found f : scan.files()) {
            Owner other = claimed.get(f.id());
            if (other != null && other != o) {
                problems.add(new Problem(prefix + f.path(), f.id(), "duplicate"));
                continue;
            }
            YamlConfiguration y = new YamlConfiguration();
            try {
                y.load(f.file()); // loadConfiguration se tragaría el error
            } catch (IOException | InvalidConfigurationException | RuntimeException e) {
                problems.add(new Problem(prefix + f.path(), f.id(), "yaml"));
                bad.add(f.id());
                continue;
            }
            paths.put(f.id(), prefix + f.path());
            if (o.jar.has("blocks/" + f.id() + ".yml")) BlockFile.fillFromStock(y, jarFile(o, f.id()));
            BlockFile.Result r = BlockFile.parse(f.id(), y, energy);
            if (warn) r.unknownMaterials().forEach(m -> log.warning(prefix + f.path() + ": el material '" + m
                    + "' no existe en esta versión de Minecraft; se ignora."));
            if (r.def() == null) {
                problems.add(new Problem(prefix + f.path(), f.id(), r.reason()));
                bad.add(f.id());
            } else {
                BlockDef d = r.def().scaled(energyBy, timeBy, energy.applyAsLong(r.def().tier()));
                String rival = d.enabled() ? d.disableWith().stream().filter(installed).findFirst().orElse(null) : null;
                if (rival != null && warn) log.info(prefix + f.path() + ": apagado porque está instalado " + rival + " (disable-with).");
                found.put(f.id(), rival == null ? d : d.off());
            }
        }
        for (String id : new TreeSet<>(o.required)) {
            BlockDef d = found.get(id);
            BlockDef stock = stock(o, id);
            if (stock == null || d != null && d.enabled() && d.type().equals(stock.type())) continue; // otro type no sería la mesa
            found.put(id, stock);
            bad.remove(id);
            paths.put(id, prefix + id + ".yml");
            problems.add(new Problem(prefix + id + ".yml", id, "required"));
        }
        return new Read(found, paths, bad, List.copyOf(problems), energyBy, timeBy);
    }

    /** El archivo de serie del jar; null si no está o no vale (un jar así es un fallo de empaquetado). */
    private BlockDef stock(Owner o, String id) {
        YamlConfiguration y = jarFile(o, id);
        if (y == null) return null;
        BlockFile.Result r = BlockFile.parse(id, y, energy);
        if (r.def() == null) log.severe(o.plugin.getName() + ": blocks/" + id + ".yml del jar no vale (" + r.reason() + ").");
        return r.def();
    }

    /** {@code blocks/<id>.yml} del jar; null, con el error en el log, si no se puede leer. */
    private YamlConfiguration jarFile(Owner o, String id) {
        YamlConfiguration y = new YamlConfiguration();
        try (var in = o.jar.open("blocks/" + id + ".yml")) {
            y.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            return y;
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            log.severe(o.plugin.getName() + ": no se pudo leer blocks/" + id + ".yml del jar: " + e.getMessage());
            return null;
        }
    }

    private static BlockLook look(Owner o, BlockDef d) {
        String id = d.id();
        BlockLook generic = BlockLook.generic(d.type(), d.tier(), d.tanks().stream().anyMatch(t -> t.capacity() > 0));
        String model = Objects.requireNonNullElseGet(d.model(), () -> o.jar.has(PACK + "items/" + id + ".json")
                ? "rpgroll_utilities:" + id : generic.model());
        // El conjunto montado: sin él, una máquina de varios bloques enseña sus piezas
        String whole = d.body() == null ? null : Objects.requireNonNullElseGet(d.yaml().getString("model_whole"),
                () -> o.jar.has(PACK + "items/" + id + "_whole.json") ? "rpgroll_utilities:" + id + "_whole" : "");
        String big = whole == null || whole.isEmpty() ? null : whole;
        String receive = !d.type().equals("link") ? null : d.yaml().getString("model_receive",
                d.model() == null && o.jar.has(PACK + "items/" + id + "_receive.json") ? "rpgroll_utilities:" + id + "_receive" : null);
        String on = Objects.requireNonNullElseGet(d.modelOn(), () -> o.jar.has(PACK + "items/" + id + "_on.json")
                ? "rpgroll_utilities:" + id + "_on" : big != null ? big : generic.modelOn());
        String menu = Objects.requireNonNullElseGet(d.menu(), () -> o.jar.has(PACK + "font/menus/machine_" + id + ".json")
                ? "machine_" + id : generic.menu());
        return new BlockLook(model, on, menu, receive == null ? big : receive);
    }
}
