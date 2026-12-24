package com.sack.rpgroll.enchantments;

import com.sack.rpgroll.licensing.LibVersion;
import com.sack.rpgroll.licensing.LicenseGate;
import com.sack.rpgroll.license.identity.LicenseIdentity;

import com.sack.rpgroll.common.assets.ModuleAssetSync;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.enchantments.gui.EnchantMenus;
import com.sack.rpgroll.enchantments.gui.MenuPrompts;
import com.sack.rpgroll.common.resource.DirectoryCreator;
import com.sack.rpgroll.common.resource.ResourceCopier;
import com.sack.rpgroll.enchantments.command.EnchantAdminCommand;
import com.sack.rpgroll.enchantments.condition.ConditionEvaluator;
import com.sack.rpgroll.enchantments.core.EnchantmentManager;
import com.sack.rpgroll.enchantments.effect.EnchantEffectExecutor;
import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.enchantments.integration.EnchantmentsPlaceholders;
import com.sack.rpgroll.enchantments.item.EnchantmentItem;
import com.sack.rpgroll.enchantments.listener.AnvilEnchantListener;
import com.sack.rpgroll.enchantments.listener.EnchantmentTriggerListener;

import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class EnchantmentsPlugin extends JavaPlugin {

    private static final List<String> DIRECTORIES = List.of("enchantments");

    private EnchantmentManager enchantmentManager;
    private EnchantmentItem enchantmentItem;
    private LangManager langManager;
    private boolean menusServed; // SackResourcePack tiene los fondos del jar
    private EnchantEffectExecutor effectExecutor;
    private com.sack.rpgroll.enchantments.station.Infuser infuser;
    private com.sack.rpgroll.enchantments.station.Disenchanter disenchanter;
    private com.sack.rpgroll.enchantments.station.SuperEnchanter superEnchanter;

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

        saveDefaultConfig();
        menusServed = ModuleAssetSync.registerEmbeddedPack(this);
        if (menusServed) {
            getLogger().info("✔ Menús registrados en SackResourcePack (aplica con /srp publish).");
        }
        registerMenus();

        new DirectoryCreator(this).create(DIRECTORIES);
        new ResourceCopier(this).copyDirectories(DIRECTORIES);

        langManager = new LangManager(this, List.of("es", "en", "pt_BR"), "es");
        langManager.reload(getConfig().getString("language", "es"));

        enchantmentManager = new EnchantmentManager(this);
        enchantmentManager.initialize();

        enchantmentItem = new EnchantmentItem(this, enchantmentManager);

        infuser = new com.sack.rpgroll.enchantments.station.Infuser(this, langManager, enchantmentItem);
        superEnchanter = new com.sack.rpgroll.enchantments.station.SuperEnchanter(this, langManager, enchantmentManager, enchantmentItem);
        getServer().getPluginManager().registerEvents(infuser, this);
        getServer().getPluginManager().registerEvents(superEnchanter, this);
        disenchanter = new com.sack.rpgroll.enchantments.station.Disenchanter(langManager, enchantmentManager,
                enchantmentItem);
        getServer().getPluginManager().registerEvents(disenchanter, this);
        reloadStations();

        ConditionEvaluator conditionEvaluator = new ConditionEvaluator();
        effectExecutor = new EnchantEffectExecutor(this, conditionEvaluator);

        var triggers = new EnchantmentTriggerListener(enchantmentManager, enchantmentItem, conditionEvaluator,
                effectExecutor);
        getServer().getPluginManager().registerEvents(triggers, this);
        getServer().getPluginManager().registerEvents(effectExecutor.combat(), this);
        getServer().getScheduler().runTaskTimer(this, triggers::tickPassive, 20L, 20L);

        getServer().getPluginManager().registerEvents(effectExecutor.autoSmelt(), this);

        getServer().getPluginManager().registerEvents(new AnvilEnchantListener(enchantmentManager, enchantmentItem), this);

        ChatPromptManager chatPromptManager = new MenuPrompts(this, langManager);
        getServer().getPluginManager().registerEvents(chatPromptManager, this);

        var enchantAdminCommand = new EnchantAdminCommand(this, enchantmentManager, enchantmentItem,
                    chatPromptManager);

        // Registrado por Brigadier para que `execute as` entregue al jugador real.
        com.sack.rpgroll.common.command.BrigadierCommands.register(this, "renchant",
                "Gestiona encantamientos personalizados", "rpgrollenchantments.admin.*", enchantAdminCommand);

        registerPlaceholders();

        // /dar libro:<encantamiento>_<nivel> y /dar estacion:<id> (comando de la Lib).
        com.sack.rpgroll.common.quick.Things.give(this, "libro", () -> enchantmentManager.getAll().stream()
                .flatMap(e -> java.util.stream.IntStream.rangeClosed(1, e.maxLevel()).mapToObj(l -> e.id() + "_" + l))
                .toList(), id -> {
                    int cut = id.lastIndexOf('_');
                    int level = cut > 0 && id.substring(cut + 1).matches("[0-9]{1,3}") ? Integer.parseInt(id.substring(cut + 1)) : -1;
                    return level < 1 ? java.util.Optional.empty() : enchantmentManager.get(id.substring(0, cut))
                            .filter(e -> level <= e.maxLevel()).map(e -> enchantmentItem.createBook(e, level));
                });
        com.sack.rpgroll.common.quick.Things.give(this, "estacion", () -> java.util.List.of("infusor", "super_encantador"),
                id -> java.util.Optional.ofNullable(switch (id) {
                    case "infusor" -> infuser == null ? null : infuser.item();
                    case "super_encantador" -> superEnchanter == null ? null : superEnchanter.item();
                    default -> null;
                }));

        getLogger().info("✔ RPGRoll-Enchantments habilitado. "
                + enchantmentManager.count() + " encantamiento(s) cargados.");
    }

    /** Los fondos de los menús de administrador según {@code menus.pack}; /renchant reload los vuelve a leer. */
    public void registerMenus() {
        EnchantMenus.register(getConfig().getString("menus.pack"), menusServed);
    }

    private void registerPlaceholders() {

        if (!getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }

        new EnchantmentsPlaceholders(this, enchantmentItem).register();
        getLogger().info("✔ Placeholders registrados en PlaceholderAPI (%rpgrollenchantments_...%)");
    }

    /** Lee de nuevo {@code infuser} y {@code super-enchanter} de config.yml (también con /renchant reload). */
    public void reloadStations() {
        infuser.configure(getConfig().getConfigurationSection("infuser"));
        superEnchanter.configure(getConfig().getConfigurationSection("super-enchanter"));
        disenchanter.configure(getConfig().getConfigurationSection("disenchanter"));
    }

    @Override
    public void onDisable() {
        if (infuser != null) {
            infuser.shutdown();
            superEnchanter.shutdown();
        }
        if (effectExecutor != null) {
            effectExecutor.attributes().shutdown();
            effectExecutor.combat().shutdown();
        }
    }

    public com.sack.rpgroll.enchantments.station.Infuser getInfuser() {
        return infuser;
    }

    public com.sack.rpgroll.enchantments.station.SuperEnchanter getSuperEnchanter() {
        return superEnchanter;
    }

    /** API pública: otros plugins/addons pueden registrar sus propios encantamientos por código. */
    public EnchantmentManager getEnchantmentManager() {
        return enchantmentManager;
    }

    public EnchantmentItem getEnchantmentItem() {
        return enchantmentItem;
    }

    public LangManager getLangManager() {
        return langManager;
    }

}
