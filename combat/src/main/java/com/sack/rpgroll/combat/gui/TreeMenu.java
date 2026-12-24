package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.mastery.Bonus;
import com.sack.rpgroll.combat.mastery.MasteryNode;
import com.sack.rpgroll.combat.mastery.MasteryProfile;
import com.sack.rpgroll.combat.mastery.MasteryService;
import com.sack.rpgroll.combat.mastery.MasterySettings;
import com.sack.rpgroll.combat.mastery.MasteryTree;
import com.sack.rpgroll.combat.model.Moveset;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** El árbol de maestría de una familia: clic en un nodo para subirlo. Reiniciar pide dos clics. */
final class TreeMenu extends CombatMenu {

    static final String ID = "tree";
    static final int SIZE = 54;
    static final int POINTS_SLOT = 0;
    static final int ICON_SLOT = 4;
    static final int BONUSES_SLOT = 8;
    static final int RESET_SLOT = 45;
    static final int BACK_SLOT = 53;
    private static final long CONFIRM_AFTER_MS = 500;

    /** Los nodos y las ramas que tienen dibujo propio (tools/combat/menus.py). */
    static final Set<String> DRAWN_NODES = Set.of("edge", "ferocity", "berserk", "bulwark", "timing", "fortress",
            "endurance", "evasion", "focus", "flow");
    static final Set<String> DRAWN_BRANCHES = Set.of("offense", "defense", "mobility");

    private final String family;
    private TreeLayout layout = new TreeLayout(Map.of(), Map.of());
    /** Cuándo pidió reiniciar, o 0. Un doble clic no vale como confirmación. */
    private long asked;

    TreeMenu(Menus menus, Player player, String family) {
        super(menus, player, ID, SIZE, text(menus.lang().raw("gui.tree.title", "family",
                menus.family(family).map(Moveset::displayName).orElse(family))));
        this.family = family;
    }

    /** El dibujo de un nodo: el suyo o, si lo añadió el servidor, el del primer bono que da. */
    static String art(MasteryNode node) {
        if (DRAWN_NODES.contains(node.id())) {
            return node.id();
        }
        for (Bonus bonus : Bonus.values()) {
            if (node.perRank().containsKey(bonus)) {
                return switch (bonus) {
                    case DAMAGE -> "edge";
                    case STAMINA -> "endurance";
                    case GUARD -> "bulwark";
                    case PARRY -> "timing";
                    case DODGE -> "evasion";
                    case TECHNIQUE -> "focus";
                };
            }
        }
        return "flow";
    }

    @Override
    void paint() {

        back(BACK_SLOT);
        MasteryService mastery = menus.mastery();
        MasterySettings settings = mastery.settings();
        Moveset moves = menus.family(family).orElse(null);
        if (!settings.enabled() || moves == null) { // lo quitó un reload con el menú abierto
            layout = new TreeLayout(Map.of(), Map.of());
            return;
        }
        int level = mastery.level(player, family);
        int free = mastery.freePoints(player, family);
        double next = settings.curve().toNext(level);
        piece(POINTS_SLOT, Material.NETHER_STAR, "points", free, lang.raw("gui.tree.points", "points", free),
                lines(lang.raw("gui.tree.points_lore")));
        show(ICON_SLOT, menus.icon(moves), "&6" + moves.displayName(), lines(menus.level(player, family),
                level >= settings.curve().maxLevel() ? "" : lang.raw("gui.tree.xp", "xp",
                        Math.round(mastery.xp(player, family) - settings.curve().total(level)), "next", Math.round(next))));
        button(BONUSES_SLOT, Material.PAPER, lang.raw("gui.tree.bonuses"), bonuses());
        button(RESET_SLOT, Material.CLOCK, lang.raw(asked > 0 ? "gui.tree.reset_confirm" : "gui.tree.reset"),
                lines(lang.raw("gui.tree.reset_lore")));

        MasteryProfile profile = mastery.profiles(player).get(family);
        Map<String, Integer> ranks = profile == null ? Map.of() : profile.ranks();
        layout = TreeLayout.of(settings.tree());
        layout.branches().forEach((slot, branch) -> piece(slot, Material.WHITE_BANNER,
                "branch_" + (DRAWN_BRANCHES.contains(branch) ? branch : "offense"), 1,
                "&e" + menus.text().named("mastery.branch_name", branch), List.of()));
        layout.nodes().forEach((slot, node) -> node(slot, node, ranks, free));
    }

    private void node(int slot, MasteryNode node, Map<String, Integer> ranks, int free) {

        int rank = ranks.getOrDefault(node.id(), 0);
        MasteryTree.Check check = menus.mastery().settings().tree().check(ranks, node.id(), free);
        boolean full = rank >= node.maxRank();
        boolean started = rank > 0; // el juego no pinta un «1»: sin su propio marco parecería sin comprar
        boolean open = check == MasteryTree.Check.OK;
        List<Component> lore = new ArrayList<>(lines(
                lang.raw("gui.tree.rank", "rank", rank, "max", node.maxRank()),
                lang.raw("gui.tree.per_rank", "bonus", menus.text().bonuses(node)),
                node.capstone() ? lang.raw("gui.tree.capstone") : ""));
        if (!full) {
            lore.addAll(lines(lang.raw("gui.tree.cost", "cost", node.cost()), check == MasteryTree.Check.OK
                    ? lang.raw("gui.tree.learn") : needs(node, check)));
        }
        piece(slot, full ? Material.YELLOW_DYE : started ? Material.LIME_DYE : open ? Material.ORANGE_DYE
                        : Material.GRAY_DYE,
                "node_" + art(node) + (full ? "_max" : started ? "_started" : open ? "_open" : "_locked"), rank,
                (full ? "&6" : started ? "&a" : open ? "&e" : "&8")
                        + menus.text().named("mastery.node_name", node.id()), lore);
    }

    /** Por qué no se puede, con el nombre de lo que falta. */
    private String needs(MasteryNode node, MasteryTree.Check check) {
        return switch (check) {
            case MISSING_PARENT -> lang.raw("gui.tree.needs", "nodes", String.join(", ", node.requires().stream()
                    .map(id -> menus.text().named("mastery.node_name", id)).toList()));
            case BRANCH_POINTS -> lang.raw("gui.tree.needs_branch", "points", node.branchPoints(), "branch",
                    menus.text().named("mastery.branch_name", node.branch()));
            default -> menus.text().check(check, node.id());
        };
    }

    private List<Component> bonuses() {
        List<Component> out = new ArrayList<>();
        for (Bonus bonus : Bonus.values()) {
            double value = menus.mastery().bonus(player, family, bonus);
            if (value > 0) {
                out.add(text("&7" + menus.text().bonus(bonus, value)));
            }
        }
        return out.isEmpty() ? lines(lang.raw("gui.tree.no_bonuses")) : out;
    }

    @Override
    void click(int slot, InventoryClickEvent event) {

        long now = System.currentTimeMillis();
        boolean confirming = asked > 0 && slot == RESET_SLOT;
        if (confirming && now - asked < CONFIRM_AFTER_MS) {
            return;
        }
        asked = 0;
        MasteryNode node = layout.nodes().get(slot);
        if (slot == BACK_SLOT) {
            menus.family(player, family);
        } else if (!menus.mastery().settings().enabled()) {
            build();
        } else if (confirming) {
            boolean done = menus.text().reset(menus.mastery(), player, family, familyName());
            sound(done ? Sound.BLOCK_GRINDSTONE_USE : Sound.ENTITY_VILLAGER_NO, 1);
            build();
        } else if (slot == RESET_SLOT) {
            asked = now;
            build();
        } else if (node != null) {
            MasteryTree.Check check = menus.mastery().learn(player, family, node.id());
            if (check == MasteryTree.Check.OK) {
                sound(Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.2f);
            } else {
                sound(Sound.ENTITY_VILLAGER_NO, 1);
            }
            build();
        } else {
            build();
        }
    }

    private String familyName() {
        return menus.family(family).map(Moveset::displayName).orElse(family);
    }
}
