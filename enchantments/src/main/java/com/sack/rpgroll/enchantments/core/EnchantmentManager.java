package com.sack.rpgroll.enchantments.core;

import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.yaml.YamlLoader;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Carga los encantamientos desde plugins/RPGRoll-Enchantments/enchantments/*.yml
 * usando el framework genérico de contenido de :common (mismo patrón que
 * CrateManager/NpcManager), y además permite registrar encantamientos
 * directamente por código — la filosofía del addon es que TODO pueda
 * definirse por YAML, pero un plugin externo también pueda sumar los suyos
 * llamando a {@link #register(CustomEnchantment)} sin tocar archivos.
 */
public class EnchantmentManager extends ContentManager<CustomEnchantment> {

    private final Map<String, CustomEnchantment> apiEnchantments = new LinkedHashMap<>();
    private final EnchantmentDefinitionWriter writer;
    private final File folder;
    private final java.util.logging.Logger logger;
    private Set<Trigger> usedTriggers = Set.of();
    private Map<String, List<Ability>> abilities = Map.of();

    public EnchantmentManager(JavaPlugin enchantmentsPlugin) {
        super(owningPlugin(), new YamlLoader(enchantmentsPlugin), "enchantments", "encantamiento",
                new EnchantmentParser());
        this.folder = new File(enchantmentsPlugin.getDataFolder(), "enchantments");
        this.logger = enchantmentsPlugin.getLogger();
        this.writer = new EnchantmentDefinitionWriter(folder, logger);
    }

    /**
     * Carga los archivos y avisa en consola de lo que traen mal escrito, y anota qué triggers usa
     * alguno: los demás eventos del juego ni miran el equipo del jugador.
     */
    @Override
    public void initialize() {

        super.initialize();

        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml") && !name.startsWith("_"));

        for (File file : files == null ? new File[0] : files) {
            for (String problem : EnchantmentParser.problems(
                    org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file))) {
                logger.warning("⚠ enchantments/" + file.getName() + " · " + problem);
            }
        }

        indexTriggers();
    }

    private void indexTriggers() {

        Set<Trigger> found = EnumSet.noneOf(Trigger.class);
        Map<String, List<Ability>> byId = new java.util.HashMap<>();

        for (CustomEnchantment enchantment : getAll()) {
            List<Ability> all = get(enchantment.id()).orElse(enchantment).allAbilities();
            byId.put(enchantment.id(), all);
            all.forEach(ability -> found.addAll(ability.triggers()));
        }

        usedTriggers = found;
        abilities = byId;
    }

    /** Las habilidades de un encantamiento, ya montadas: se consultan en cada golpe y cada paso. */
    public List<Ability> abilities(String id) {
        return abilities.getOrDefault(id, List.of());
    }

    /** Si algún encantamiento cargado o registrado reacciona a ese evento. */
    public boolean uses(Trigger trigger) {
        return usedTriggers.contains(trigger);
    }

    /** Persiste el encantamiento a disco y recarga todo el registro para reflejar el cambio de inmediato. */
    public void save(CustomEnchantment enchantment) {
        writer.save(enchantment);
        reload();
    }

    /**
     * Registra un encantamiento definido en código. A diferencia del
     * contenido leído de YAML, sobrevive a {@link #reload()} — no se pierde
     * al recargar los archivos de disco.
     */
    public void register(CustomEnchantment enchantment) {
        apiEnchantments.put(enchantment.id(), enchantment);
        indexTriggers();
    }

    @Override
    public Optional<CustomEnchantment> get(String id) {

        Optional<CustomEnchantment> fromApi = Optional.ofNullable(apiEnchantments.get(id));
        return fromApi.isPresent() ? fromApi : super.get(id);
    }

    @Override
    public boolean exists(String id) {
        return apiEnchantments.containsKey(id) || super.exists(id);
    }

    @Override
    public Collection<CustomEnchantment> getAll() {

        List<CustomEnchantment> combined = new ArrayList<>(super.getAll());

        for (CustomEnchantment enchantment : apiEnchantments.values()) {
            if (!super.exists(enchantment.id())) {
                combined.add(enchantment);
            }
        }

        return combined;
    }

    @Override
    public int count() {
        return getAll().size();
    }

    /** El propio módulo: la carga se anuncia con su nombre y no hace falta el core. */
    private static JavaPlugin owningPlugin() {
        return JavaPlugin.getProvidingPlugin(EnchantmentManager.class);
    }

}
