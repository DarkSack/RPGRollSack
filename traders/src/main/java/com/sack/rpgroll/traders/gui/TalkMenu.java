package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.model.TalkDef;
import com.sack.rpgroll.traders.model.TraderVisit;
import com.sack.rpgroll.util.ComponentUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Preguntas a un comerciante; la respuesta sale en su icono. */
final class TalkMenu extends InventoryGUI {

    static final String ID = "talk";
    static final int SPEAKER = 4;
    static final int FIRST = 10;
    static final int BACK = 22;

    private final TradersServices s;
    private final TraderVisit visit;
    private final List<TalkDef> talk;
    private List<Component> answer = List.of();

    TalkMenu(Player player, TradersServices s, TraderVisit visit) {
        super(player, TradersMenus.skin().title(ID, MenuIcons.title(s, "shop.title", visit.trader())), 27);
        this.s = s;
        this.visit = visit;
        this.talk = visit.trader().talk();
    }

    @Override
    public void build() {
        clear();
        setItem(SPEAKER, MenuIcons.trader(s, visit.trader(), answer));
        for (int i = 0; i < talk.size(); i++) {
            setItem(FIRST + i, MenuIcons.icon(Material.PAPER, ComponentUtils.parse(talk.get(i).ask()),
                    List.of(s.lang().component("talk.click"))));
        }
        setItem(BACK, TradersMenus.skin().button(
                MenuIcons.icon(Material.ARROW, s.lang().component("hub.back"), List.of())));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        int topic = event.getRawSlot() - FIRST;
        if (topic >= 0 && topic < talk.size()) {
            List<String> say = talk.get(topic).say();
            answer = say.get(ThreadLocalRandom.current().nextInt(say.size())).replace("{player}", player.getName())
                    .lines().map(ComponentUtils::parse).toList();
            build();
        } else if (event.getRawSlot() == BACK) {
            if (s.reputation().closed(player.getUniqueId(), visit.trader())) {
                close();
            } else {
                new ShopMenu(player, s, visit, 0).open();
            }
        }
    }
}
