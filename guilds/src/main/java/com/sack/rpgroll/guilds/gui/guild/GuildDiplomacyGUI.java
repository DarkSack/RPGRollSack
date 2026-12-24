package com.sack.rpgroll.guilds.gui.guild;

import com.sack.rpgroll.guilds.gui.GuildMenus;
import com.sack.rpgroll.util.ComponentUtils;

import com.sack.rpgroll.guilds.gui.PaginatedGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.guilds.guild.Guild;
import com.sack.rpgroll.guilds.guild.GuildManager;
import com.sack.rpgroll.guilds.GuildsAPI;
import com.sack.rpgroll.guilds.guild.diplomacy.DiplomacyStatus;
import com.sack.rpgroll.guilds.guild.diplomacy.GuildDiplomacyManager;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

public class GuildDiplomacyGUI extends PaginatedGUI {

    public static final String BACKGROUND = "gremio_diplomacia";

    public static final int SIZE = 54;
    public static final int CONTENT_SLOTS = 45;
    public static final int PREV_SLOT = 45;
    public static final int NEXT_SLOT = 52;
    public static final int BACK_SLOT = 53;

    private final Guild guild;
    private final GuildManager guildManager;
    private final GuildDiplomacyManager diplomacyManager;
    private final Runnable onBack;
    private final List<Guild> others;

    public GuildDiplomacyGUI(Player player, Guild guild, GuildManager guildManager,
            GuildDiplomacyManager diplomacyManager, Runnable onBack) {
        super(player, GuildMenus.title(BACKGROUND, GuildsAPI.getLangManager().component("guild.diplomacy.title",
                "name", guild.name())), SIZE,
                CONTENT_SLOTS);
        this.guild = guild;
        this.guildManager = guildManager;
        this.diplomacyManager = diplomacyManager;
        this.onBack = onBack;
        this.others = guildManager.getAll().stream().filter(g -> !g.id().equals(guild.id())).toList();
    }

    private static com.sack.rpgroll.common.lang.LangManager lang() {
        return GuildsAPI.getLangManager();
    }

    @Override
    protected int totalItemCount() {
        return others.size();
    }

    @Override
    protected void renderItem(int contentSlot, int absoluteIndex) {

        Guild other = others.get(absoluteIndex);
        DiplomacyStatus status = diplomacyManager.relation(guild.id(), other.id());

        setItem(contentSlot, new ItemBuilder(other.icon())
                .setName(Component.text(other.name() + " — " + status, statusColor(status)))
                .setLore(ComponentUtils.parseWithDefault(lang().raw("guild.diplomacy.level", "level", other.level()), NamedTextColor.GRAY),
                        ComponentUtils.parseWithDefault(lang().raw("guild.diplomacy.click_change"), NamedTextColor.YELLOW))
                .build());
    }

    private NamedTextColor statusColor(DiplomacyStatus status) {
        return switch (status) {
            case ALLIED -> NamedTextColor.GREEN;
            case PEACE -> NamedTextColor.AQUA;
            case NEUTRAL -> NamedTextColor.GRAY;
            case CONFLICT -> NamedTextColor.GOLD;
            case WAR -> NamedTextColor.RED;
        };
    }

    @Override
    protected void renderExtras() {

        setItem(BACK_SLOT, GuildMenus.button(ItemBuilder.createCancelButton(lang().raw("common.back"))));

        setItem(PREV_SLOT, hasPreviousPage()
                ? GuildMenus.drawn(new ItemBuilder(Material.ARROW)
                        .setName(ComponentUtils.parseWithDefault(lang().raw("common.previous_page"),
                                NamedTextColor.YELLOW)).build(), "previous")
                : GuildMenus.filler());
        setItem(NEXT_SLOT, hasNextPage()
                ? GuildMenus.drawn(new ItemBuilder(Material.ARROW)
                        .setName(ComponentUtils.parseWithDefault(lang().raw("common.next_page"),
                                NamedTextColor.YELLOW)).build(), "next")
                : GuildMenus.filler());
    }

    @Override
    protected void onItemClick(InventoryClickEvent event, int absoluteIndex) {

        if (!guild.roleOf(player.getUniqueId()).canManageSettings()) {
            lang().send(player, "guild.diplomacy.no_permission");
            return;
        }

        Guild other = others.get(absoluteIndex);
        DiplomacyStatus current = diplomacyManager.relation(guild.id(), other.id());
        DiplomacyStatus[] values = DiplomacyStatus.values();
        DiplomacyStatus next = values[(current.ordinal() + 1) % values.length];

        diplomacyManager.setRelation(guild.id(), other.id(), next);
        build();
    }

    @Override
    protected void onExtraClick(InventoryClickEvent event) {

        int slot = event.getSlot();

        if (slot == PREV_SLOT) {
            previousPage();
        } else if (slot == NEXT_SLOT) {
            nextPage();
        } else if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!GuildMenus.leftGuild(player, guild)) {
            super.handleClick(event);
        }
    }

}
