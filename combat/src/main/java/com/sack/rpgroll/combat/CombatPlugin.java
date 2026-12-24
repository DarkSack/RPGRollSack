package com.sack.rpgroll.combat;

import com.sack.rpgroll.combat.command.CombatCommand;
import com.sack.rpgroll.combat.config.CombatSettings;
import com.sack.rpgroll.combat.config.MovesetParser;
import com.sack.rpgroll.combat.config.WeaponParser;
import com.sack.rpgroll.combat.defense.DefenseService;
import com.sack.rpgroll.combat.engine.CombatEngine;
import com.sack.rpgroll.combat.gui.CombatMenus;
import com.sack.rpgroll.combat.gui.CombatText;
import com.sack.rpgroll.combat.gui.Menus;
import com.sack.rpgroll.combat.integration.CombatPlaceholders;
import com.sack.rpgroll.combat.listener.DefenseListener;
import com.sack.rpgroll.combat.listener.InputListener;
import com.sack.rpgroll.combat.listener.StrikeListener;
import com.sack.rpgroll.combat.mastery.MasterySettings;
import com.sack.rpgroll.combat.mastery.MasteryService;
import com.sack.rpgroll.combat.mastery.MasteryStore;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.combat.stamina.ExtrasStamina;
import com.sack.rpgroll.combat.stamina.InternalStamina;
import com.sack.rpgroll.combat.stamina.StaminaPort;
import com.sack.rpgroll.combat.weapon.WeaponCatalog;
import com.sack.rpgroll.combat.weapon.WeaponDef;
import com.sack.rpgroll.combat.weapon.WeaponItems;
import com.sack.rpgroll.combat.weapon.WeaponRecipes;
import com.sack.rpgroll.combat.weapon.WeaponResolver;
import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.command.BrigadierCommands;
import com.sack.rpgroll.common.content.ContentManager;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.common.resource.ResourceFile;
import com.sack.rpgroll.common.yaml.YamlLoader;
import com.sack.rpgroll.license.identity.LicenseIdentity;
import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.stream.Stream;

public final class CombatPlugin extends JavaPlugin {

    private final WeaponCatalog catalog = new WeaponCatalog();
    private YamlLoader yaml;
    private LangManager lang;
    private ContentManager<Moveset> families;
    private ContentManager<WeaponDef> weapons;
    private CombatEngine engine;
    private MasteryService mastery;
    private WeaponRecipes recipes;
    private boolean packServed; // SackResourcePack tiene los modelos y los fondos del jar

    @Override
    public void onEnable() {

        if (!LicenseGate.verify(this, LicenseIdentity.RESOURCE_ID, LicenseIdentity.PRODUCT_SLUG,
                LicenseIdentity.VERIFY_TOKEN)) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (!LibVersion.atLeast(this, "1.1.16")) {
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        ResourceCopier copier = new ResourceCopier(this);
        copier.copyFiles(Stream.of("config.yml", "combat.yml", "stamina.yml", "pvp.yml", "defense.yml", "mastery.yml")
                .map(f -> new ResourceFile(f, f, true)).toList());
        copier.copyDirectories(List.of("combos", "weapons"));

        yaml = new YamlLoader(this);
        lang = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        families = new ContentManager<>(this, yaml, "combos", "familia de armas", new MovesetParser()) {
        };
        weapons = new ContentManager<>(this, yaml, "weapons", "arma", new WeaponParser()) {
        };

        WeaponResolver resolver = new WeaponResolver(this, catalog);
        mastery = new MasteryService(this, lang, new MasteryStore(getDataFolder().toPath().resolve("mastery")),
                id -> families.get(id).map(Moveset::displayName).orElse(id));
        engine = new CombatEngine(this, resolver, lang, settings(), mastery);
        packServed = ModuleAssetSync.registerEmbeddedPack(this);
        if (packServed) {
            getLogger().info("✔ Modelos de las armas y fondos de los menús registrados en SackResourcePack "
                    + "(aplica con /srp publish).");
        }
        WeaponItems items = new WeaponItems(resolver, lang, () -> engine.settings().defense().guardEnabled(),
                packServed);
        recipes = new WeaponRecipes(this, catalog, resolver, items);
        reload();

        getServer().getPluginManager().registerEvents(new InputListener(engine), this);
        getServer().getPluginManager().registerEvents(new StrikeListener(engine::current, engine::hurt), this);
        // Después de StrikeListener: los dos van en LOWEST y la guardia tiene que ver el golpe ya escalado.
        getServer().getPluginManager().registerEvents(
                new DefenseListener(new DefenseService(this, engine, resolver, lang), items), this);
        getServer().getPluginManager().registerEvents(recipes, this);
        getServer().getScheduler().runTaskTimer(this, engine::tick, 1, 1);
        // Los que entraron antes (un /reload): sin cargar, empezarían de cero y lo pisarían al salir.
        getServer().getOnlinePlayers().forEach(mastery::load);
        getServer().getScheduler().runTaskTimer(this, () -> mastery.saveDirty(true), 6000, 6000);

        Menus menus = new Menus(families::getAll, catalog, resolver, items, mastery, lang, new CombatText(lang),
                engine::active);
        CombatCommand command = new CombatCommand(families::getAll, catalog, resolver, items, engine, lang, menus,
                this::reload);
        BrigadierCommands.register(this, "rpgcombat", "Combate de RPGRoll", List.of(), command, command,
                "rpgcombat.use");
        Things.give(this, "arma", command::giveable,
                id -> catalog.get(id).filter(w -> w.def().item() != null).map(items::create));

        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new CombatPlaceholders(this, engine, resolver, id -> families.get(id).isPresent()).register();
        }

        getLogger().info("✔ RPGRoll-Combat habilitado. " + families.count() + " familia(s) y " + weapons.count()
                + " arma(s).");
    }

    @Override
    public void onDisable() {
        if (mastery != null) {
            mastery.saveDirty(false);
        }
    }

    private CombatSettings settings() {
        return CombatSettings.from(yaml.loadConfig("config.yml"), yaml.loadConfig("combat.yml"),
                yaml.loadConfig("stamina.yml"), yaml.loadConfig("pvp.yml"), yaml.loadConfig("defense.yml"));
    }

    private void reload() {
        CombatSettings settings = settings();
        lang.reload(yaml.loadConfig("config.yml").getString("language", "es"));
        CombatMenus.register(yaml.loadConfig("config.yml").getString("menus.pack", "auto"), packServed);
        families.reload();
        weapons.reload();
        catalog.load(families.getAll(), weapons.getAll(), getLogger()::warning);
        mastery.configure(MasterySettings.from(yaml.loadConfig("mastery.yml")));
        engine.configure(settings, stamina(settings.stamina()));
        recipes.register();
    }

    private StaminaPort stamina(CombatSettings.Stamina settings) {

        // Primero el plugin: ExtrasStamina importa sus clases.
        boolean extras = switch (settings.source()) {
            case AUTO, EXTRAS -> getServer().getPluginManager().isPluginEnabled("RPGRoll-Extras")
                    && ExtrasStamina.available();
            case INTERNAL, NONE -> false;
        };
        if (extras) {
            getLogger().info("• Stamina: la de RPGRoll-Extras.");
            return new ExtrasStamina(settings, engine::now);
        }
        return switch (settings.source()) {
            case AUTO, INTERNAL -> {
                getLogger().info("• Stamina: la propia de Combat.");
                yield new InternalStamina(settings, engine::now, (player, left) -> player.sendActionBar(
                        lang.component("stamina.bar", "current", Math.round(left), "max", Math.round(settings.max()))));
            }
            case EXTRAS -> {
                getLogger().warning("✘ stamina.yml pide la de RPGRoll-Extras y no está: los ataques no gastan.");
                yield StaminaPort.NONE;
            }
            case NONE -> StaminaPort.NONE;
        };
    }
}
