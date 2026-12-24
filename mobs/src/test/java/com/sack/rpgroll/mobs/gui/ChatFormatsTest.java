package com.sack.rpgroll.mobs.gui;

import com.sack.rpgroll.mobs.core.LootScope;
import com.sack.rpgroll.mobs.core.LootType;
import com.sack.rpgroll.mobs.core.MobAction;
import com.sack.rpgroll.mobs.core.MobLootEntry;
import com.sack.rpgroll.mobs.core.MobWeakness;
import com.sack.rpgroll.mobs.core.MobWeaknessType;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatFormatsTest {

    private static void rejects(Function<String, ?> parser, String... lines) {
        for (String line : lines) {
            assertThrows(IllegalArgumentException.class, () -> parser.apply(line), line);
        }
    }

    @Test
    void anIdIsAlsoAFileName() {
        assertEquals("troll_de_cueva", ChatFormats.id(" Troll de cueva "));
        rejects(ChatFormats::id, "", "../x", "a.b", "_oculta", "a/b");
        rejects(ChatFormats::text, "", "  ");
    }

    @Test
    void theBaseIsALivingBeingThatCanAppear() {
        assertEquals("WITHER_SKELETON", ChatFormats.entity(" wither_skeleton "));
        rejects(ChatFormats::entity, "trol", "ARROW", "PLAYER", "");
    }

    @Test
    void colors() {
        assertEquals("gold", ChatFormats.color("Gold"));
        assertEquals("#ff8800", ChatFormats.color("#FF8800"));
        rejects(ChatFormats::color, "dorado", "FF8800", "#FF88", "");
        assertNull(ChatFormats.orNull(ChatFormats::color).apply(""));
        rejects(ChatFormats.orNull(ChatFormats::color), "dorado");
    }

    @Test
    void pairs() {
        assertEquals(Map.entry("magic_damage", 15.0), ChatFormats.amount("Magic_Damage 15"));
        rejects(ChatFormats::amount, "magic_damage", "a b c", "a NaN", "a x", "a.b 1", "a Infinity");
        assertEquals(Map.entry("lema", "no pasarás jamás"), ChatFormats.entry("lema no pasarás jamás"));
        rejects(ChatFormats::entry, "lema", "a.b 1", "");
        assertEquals(new MobWeakness(MobWeaknessType.ELEMENT, "fire", 50), ChatFormats.weakness("element fire 50"));
        rejects(ChatFormats::weakness, "ELEMENT fire", "FUEGO fire 50", "ELEMENT fire mucho");
    }

    @Test
    void loot() {
        Function<String, MobLootEntry> parser = line -> ChatFormats.loot(line, "iron_sword"::equals);
        assertEquals(new MobLootEntry(LootType.ITEM, "iron_sword", 1, 2, 25, 0, LootScope.SHARED),
                parser.apply("item iron_sword 1 2 25 0 shared"));
        assertEquals(new MobLootEntry(LootType.MONEY, null, 10, 20, 100, 5, LootScope.PER_PLAYER),
                parser.apply("MONEY - 10 20 100 5 PER_PLAYER"));
        assertEquals("give {player} dirt 1", parser.apply("COMMAND give {player} dirt 1 1 1 100 0 SHARED").reference());
        rejects(parser, "ITEM iron_sword 1 2 25 0", "ITEM nada 1 1 25 0 SHARED", "ITEM iron_sword 3 2 25 0 SHARED",
                "ITEM iron_sword 0 2 25 0 SHARED", "ITEM iron_sword 1 1 0 0 SHARED",
                "ITEM iron_sword 1 1 101 0 SHARED", "ITEM iron_sword 1 1 25 -1 SHARED",
                "ITEM iron_sword 1 1 25 0 TODOS", "COMMAND - 1 1 100 0 SHARED", "");
    }

    @Test
    void actions() {
        Function<String, MobAction> parser = line -> ChatFormats.action(line, "MESSAGE"::equals);
        assertEquals(new MobAction("MESSAGE", Map.of("text", "te he visto", "range", "10")),
                parser.apply("message text=te he visto range=10"));
        assertEquals(new MobAction("MESSAGE", Map.of()), parser.apply("MESSAGE"));
        rejects(parser, "MENSAJE text=a", "MESSAGE hola", "MESSAGE =a", "");
    }

    @Test
    void aConditionThatWouldNeverBeMetIsNotAccepted() {
        assertEquals(List.of("mob.health < 50%", "night == true"),
                ChatFormats.conditions("mob.health < 50%; night == true;"));
        assertEquals(List.of(), ChatFormats.conditions(""));
        rejects(ChatFormats::conditions, "night", "mob.health menor 50%", "night == true; de día");
    }

    @Test
    void hoursAndPoints() {
        assertArrayEquals(new int[] {19, 6}, ChatFormats.hours("19 - 6"));
        rejects(ChatFormats::hours, "19", "19-24", "a-b", "-1-5");
        assertEquals("1, 64,-3.5", ChatFormats.point(" 1, 64,-3.5"));
        rejects(ChatFormats::point, "1,2", "1,2,3,4", "1,2,", "a,b,c", "1,2,NaN");
    }

    @Test
    void skins() {
        var skin = ChatFormats.skin("winter paper 100001 2.5", material -> true);
        assertEquals("winter", skin.id());
        assertEquals("PAPER", skin.reskin().material());
        assertEquals(100001, skin.reskin().customModelData());
        assertEquals(2.5, skin.weight());
        assertEquals(1, ChatFormats.skin("winter PAPER", material -> true).weight());
        rejects(line -> ChatFormats.skin(line, material -> true), "winter", "winter papel", "winter PAPER x",
                "winter PAPER 1 0", "winter PAPER 1 1 1");
        rejects(line -> ChatFormats.skin(line, material -> false), "winter WATER");
    }

    @Test
    void theStepHasNoTail() {
        assertEquals(0.3, ChatFormats.step(ChatFormats.step(0.1, 0.1), 0.1));
    }
}
