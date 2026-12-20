package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.contract.BoardDef;
import com.sack.rpgroll.traders.contract.ContractDef;
import com.sack.rpgroll.traders.contract.ContractService.Active;
import com.sack.rpgroll.traders.contract.ContractService.BoardOffer;
import com.sack.rpgroll.traders.contract.ContractService.Need;
import com.sack.rpgroll.traders.contract.ContractService.Status;
import com.sack.rpgroll.traders.contract.Reward;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.util.ComponentUtils;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Cómo se cuenta un encargo en los menús: qué pide, qué da, cuánto queda y qué le falta al jugador. */
final class ContractIcons {

    private ContractIcons() {
    }

    /** Uno del tablero; en gris si no se puede aceptar, y con brillo si ya lo tiene. */
    static ItemStack offer(TradersServices s, BoardOffer offer) {
        ContractDef contract = offer.offer().contract();
        List<Component> lore = terms(s, contract);
        lore.add(s.lang().component("board.until", "time", MenuIcons.until(offer.offer().until())));
        switch (offer.status()) {
            case AVAILABLE -> lore.add(s.lang().component("board.click"));
            case ACTIVE -> lore.add(s.lang().component("board.active"));
            case BUSY -> lore.add(s.lang().component("board.busy"));
            case DONE -> lore.add(s.lang().component("board.done"));
            case COOLDOWN -> lore.add(s.lang().component("board.cooldown", "time", MenuIcons.until(offer.readyAt())));
            case UNAVAILABLE -> lore.add(s.lang().component("shop.broken"));
            case LOCKED -> offer.missing().forEach(need -> lore.add(need(s, need)));
        }
        ItemStack icon = icon(contract, open(offer) ? contract.icon() : Material.GRAY_DYE, lore);
        return offer.status() == Status.ACTIVE ? MenuIcons.glow(icon) : icon;
    }

    /** ¿Hay algo que hacer con él? */
    static boolean open(BoardOffer offer) {
        return offer.status() == Status.AVAILABLE || offer.status() == Status.ACTIVE;
    }

    /** Uno ya aceptado, con {@code last} debajo si no es null. */
    static ItemStack active(TradersServices s, Active active, Component last) {
        ContractDef contract = active.contract();
        List<Component> lore = terms(s, contract);
        lore.add(s.lang().component("contract.progress", "have", active.progress(), "amount", contract.goal().amount()));
        lore.add(s.lang().component("contract.deadline", "time",
                MenuIcons.until(Instant.ofEpochMilli(active.row().deadline()))));
        if (contract.delivery()) {
            lore.add(s.lang().component("contract.deliver_at", "board", board(s, active.row().board())));
        }
        if (last != null) {
            lore.add(last);
        }
        return icon(contract, contract.icon(), lore);
    }

    private static ItemStack icon(ContractDef contract, Material material, List<Component> lore) {
        return MenuIcons.icon(material, ComponentUtils.parse(contract.title()), lore);
    }

    /** El nombre del tablero con sus colores; el id si ya no existe. */
    static String board(TradersServices s, String id) {
        BoardDef board = s.contracts().settings().boards().get(id);
        return board == null ? id : board.name();
    }

    private static List<Component> terms(TradersServices s, ContractDef contract) {
        Reward reward = contract.reward();
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("contract.task", "type", contract.type(), "name", contract.name()));
        lore.add(s.lang().component("contract.reward"));
        if (reward.money() > 0) {
            lore.add(s.lang().component("shop.price_get", "price",
                    s.currency().get().format(reward.currency(), reward.money())));
        }
        for (ItemStackDef i : reward.items()) {
            lore.add(s.lang().component("shop.line", "amount", i.amount(), "item", MenuIcons.name(s, i.ref())));
        }
        lore.addAll(points(s, reward.reputation()));
        lore.add(s.lang().component("contract.duration", "time", duration(contract.duration())));
        return lore;
    }

    /** Una línea por comerciante o facción, con los puntos que suben o bajan. */
    static List<Component> points(TradersServices s, Map<String, Double> points) {
        List<Component> out = new ArrayList<>();
        new TreeMap<>(points).forEach((id, n) -> s.reputation().target(id).ifPresent(target ->
                out.add(s.lang().component("contract.points", "points",
                        (n > 0 ? "&a+" : "&c") + TradersServices.number(n), "target", s.name(target)))));
        return out;
    }

    private static Component need(TradersServices s, Need need) {
        return need.target() == null ? s.lang().component("shop.needs_permission")
                : MenuIcons.level(s, need.target(), need.level());
    }

    /** «24 h», «7 d» o «1 h 30 min»: igual en los tres idiomas. */
    static String duration(Duration d) {
        StringBuilder out = new StringBuilder();
        long days = d.toHours() >= 48 ? d.toDays() : 0;
        Duration rest = d.minusDays(days);
        if (days > 0) {
            out.append(days).append(" d ");
        }
        if (rest.toHours() > 0) {
            out.append(rest.toHours()).append(" h ");
        }
        if (rest.toMinutesPart() > 0 || out.isEmpty()) {
            out.append(rest.toMinutesPart()).append(" min");
        }
        return out.toString().trim();
    }
}
