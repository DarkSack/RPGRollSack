package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.combat.mastery.Bonus;
import com.sack.rpgroll.combat.mastery.MasteryNode;
import com.sack.rpgroll.combat.mastery.MasteryService;
import com.sack.rpgroll.combat.mastery.MasteryTree;
import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.Guard;
import com.sack.rpgroll.combat.model.Ranged;
import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Las frases que comparten el chat y los menús. */
public record CombatText(LangManager lang) {

    /** Cómo se hace cada cosa, en el orden de los controles: claves {@code moves.<id>.name}, {@code how} y {@code what}. */
    public enum Move {
        COMBO, DUAL, HEAVY, SPRINT, JUMP, PLUNGE, THROW, GUARD, PARRY, DODGE, COUNTER, TECHNIQUE, RANGED, MAGIC;

        String key(String part) {
            return "moves." + name().toLowerCase(Locale.ROOT) + "." + part;
        }
    }

    public String name(Move move) {
        return lang.raw(move.key("name"));
    }

    public String how(Move move) {
        return lang.raw(move.key("how"));
    }

    public String what(Move move) {
        return lang.raw(move.key("what"));
    }

    public String attack(AttackDef attack) {
        return lang.raw("family.attack", "damage", Math.round(attack.damage() * attack.hits() * 100),
                "reach", Math.round(attack.shape().bound() * 10) / 10.0, "stamina", attack.stamina());
    }

    public String guard(Guard guard) {
        return lang.raw("family.guard", "reduction", Math.round(guard.reduction() * 100), "angle",
                Math.round(guard.angle()), "parry", guard.parryWindow(), "stamina", guard.stamina());
    }

    public String ranged(Ranged ranged) {
        return lang.raw("family.ranged", "draw", ranged.drawTicks(), "damage", ranged.damage(), "velocity",
                ranged.velocity(), "pierce", ranged.pierce(), "stamina", ranged.stamina());
    }

    /** Por qué no se puede subir un nodo. */
    public String check(MasteryTree.Check check, String node) {
        return lang.raw("mastery.check." + check.name().toLowerCase(Locale.ROOT), "id", node);
    }

    /** Reinicia el árbol y se lo cuenta al jugador. */
    public boolean reset(MasteryService mastery, Player player, String family, String familyName) {
        MasteryService.Reset result = mastery.reset(player, family, false);
        switch (result) {
            case OK -> lang.send(player, "mastery.reset_done", "family", familyName,
                    "points", mastery.freePoints(player, family));
            case DISABLED -> lang.send(player, "mastery.reset_disabled");
            case NOTHING -> lang.send(player, "mastery.reset_nothing");
            case COOLDOWN -> lang.send(player, "mastery.reset_cooldown", "hours",
                    Math.ceil(mastery.resetWait(player, family) / 360_000.0) / 10);
        }
        return result == MasteryService.Reset.OK;
    }

    /** El nombre de un nodo o una rama; los que añada un servidor sin traducción salen con su id. */
    public String named(String group, String id) {
        String key = group + "." + id;
        String name = lang.raw(key);
        return name.equals(key) ? id : name;
    }

    String bonuses(MasteryNode node) {
        return Stream.of(Bonus.values()).filter(node.perRank()::containsKey)
                .map(b -> bonus(b, node.perRank().get(b))).collect(Collectors.joining(", "));
    }

    String bonus(Bonus bonus, double value) {
        return lang.raw("mastery.bonus." + bonus.name().toLowerCase(Locale.ROOT), "value",
                bonus == Bonus.PARRY ? String.valueOf(Math.round(value)) : percent(value));
    }

    static String percent(double fraction) {
        double p = Math.round(fraction * 1000) / 10.0;
        return p == Math.rint(p) ? String.valueOf((long) p) : String.valueOf(p);
    }
}
