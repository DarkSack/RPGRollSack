package com.sack.rpgroll.guilds.gui.guild;

import com.sack.rpgroll.guilds.gui.GuildMenus;
import com.sack.rpgroll.util.ComponentUtils;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.guilds.GuildsAPI;
import com.sack.rpgroll.guilds.guild.Guild;
import com.sack.rpgroll.guilds.guild.achievement.GuildAchievementDefinition;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

public class GuildAchievementsGUI extends InventoryGUI {

    public static final String BACKGROUND = "gremio_logros";

    public static final int SIZE = 27;
    public static final int BACK_SLOT = 26;

    private final Guild guild;
    private final Runnable onBack;

    public GuildAchievementsGUI(Player player, Guild guild, Runnable onBack) {
        super(player, GuildMenus.title(BACKGROUND, GuildsAPI.getLangManager().component("guild.achievements.title",
                "name", guild.name())), SIZE);
        this.guild = guild;
        this.onBack = onBack;
    }

    private static com.sack.rpgroll.common.lang.LangManager lang() {
        return GuildsAPI.getLangManager();
    }

    @Override
    public void build() {

        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, GuildMenus.filler());
        }

        var definitions = GuildAchievementDefinition.ALL;

        for (int i = 0; i < definitions.size() && i < 18; i++) {

            GuildAchievementDefinition definition = definitions.get(i);
            boolean unlocked = guild.unlockedAchievements().contains(definition.id());

            setItem(i, new ItemBuilder(unlocked ? Material.GOLD_INGOT : Material.GRAY_DYE)
                    .setName(ComponentUtils.parseWithDefault(definition.displayName(), unlocked ? NamedTextColor.GOLD
                            : NamedTextColor.DARK_GRAY))
                    .setLore(ComponentUtils.parseWithDefault(definition.description(), NamedTextColor.GRAY),
                            ComponentUtils.parseWithDefault(lang().raw(unlocked ? "guild.achievements.unlocked"
                                    : "guild.achievements.locked"),
                                    unlocked ? NamedTextColor.GREEN : NamedTextColor.RED))
                    .build());
        }

        setItem(BACK_SLOT, GuildMenus.button(ItemBuilder.createCancelButton(lang().raw("common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);

        if (GuildMenus.leftGuild(player, guild)) {
            return;
        }

        if (event.getSlot() == BACK_SLOT) {
            onBack.run();
        }
    }

}
