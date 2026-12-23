package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.util.ComponentUtils;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.seasons.core.ClimateProfile;
import com.sack.rpgroll.seasons.core.DurationUnit;
import com.sack.rpgroll.seasons.core.Season;
import com.sack.rpgroll.seasons.core.SeasonManager;
import com.sack.rpgroll.seasons.core.WorldEventManager;

import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SeasonBrowserGUI extends InventoryGUI {

    static final String ID = "seasons";
    static final int SIZE = 45;
    static final int LIST_SLOTS = 36;
    static final int NEW_SLOT = 40;
    static final int BACK_SLOT = 44;

    private final SeasonManager seasonManager;
    private final WorldEventManager worldEventManager;
    private final ChatPromptManager chatPromptManager;
    private final Runnable onBack;
    private List<Season> seasons = List.of();

    public SeasonBrowserGUI(Player player, SeasonManager seasonManager, WorldEventManager worldEventManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, SeasonsMenus.title(ID, chatPromptManager.lang().component("gui.season_browser.title")), SIZE);
        this.seasonManager = seasonManager;
        this.worldEventManager = worldEventManager;
        this.chatPromptManager = chatPromptManager;
        this.onBack = onBack;
    }

    @Override
    public void build() {

        seasons = List.copyOf(seasonManager.getAll());
        clear();

        for (int slot = 0; slot < SIZE; slot++) {
            setItem(slot, SeasonsMenus.filler());
        }

        LangManager lang = chatPromptManager.lang();

        for (int i = 0; i < seasons.size() && i < LIST_SLOTS; i++) {

            Season season = seasons.get(i);
            NamedTextColor color = parseColor(season.color());

            setItem(i, new ItemBuilder(parseMaterial(season.icon()))
                    .setName(ComponentUtils.parseWithDefault(season.displayName(), color))
                    .setLore(lang.component("gui.common.id_label", "id", season.id()),
                            lang.component("gui.season_browser.duration_label", "amount", season.durationAmount(),
                                    "unit", season.durationUnit()),
                            lang.component("gui.common.click_edit"))
                    .build());
        }

        setItem(NEW_SLOT, SeasonsMenus.button(new ItemBuilder(Material.EMERALD)
                .setName(lang.component("gui.season_browser.new"))
                .build()));

        setItem(BACK_SLOT, SeasonsMenus.button(ItemBuilder.createCancelButton(lang.raw("gui.common.back"))));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {

        event.setCancelled(true);
        int slot = event.getSlot();

        if (slot < seasons.size() && slot < LIST_SLOTS) {
            new SeasonEditorHubGUI(player, seasons.get(slot), seasonManager, worldEventManager, chatPromptManager,
                    this::open).open();
            return;
        }

        if (slot == NEW_SLOT) {
            promptNew();
            return;
        }

        if (slot == BACK_SLOT) {
            onBack.run();
        }
    }

    private void promptNew() {
        LangManager lang = chatPromptManager.lang();
        chatPromptManager.prompt(player, lang.raw("gui.season_browser.prompt_new_id"),
                value -> ChatFormats.read(player, lang, value, ChatFormats::id, this::create));
    }

    private void create(String id) {
        if (seasonManager.exists(id)) {
            chatPromptManager.lang().send(player, "gui.season_browser.already_exists");
            return;
        }

        Season season = new Season(id, id, "SUNFLOWER", "WHITE", "", 7, DurationUnit.MINECRAFT_DAYS,
                ClimateProfile.temperate(), List.of(), Map.of(), Set.of(), List.of(), null, List.of(), 0.0,
                Set.of());

        seasonManager.save(season);
    }

    static Material parseMaterial(String raw) {
        Material material = ChatFormats.itemOrNull(raw);
        return material == null ? Material.SUNFLOWER : material;
    }

    static NamedTextColor parseColor(String raw) {
        NamedTextColor color = NamedTextColor.NAMES.value(raw.trim().toLowerCase(Locale.ROOT));
        return color != null ? color : NamedTextColor.WHITE;
    }

}
