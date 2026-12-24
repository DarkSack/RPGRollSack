package com.sack.rpgroll.gui.admin;

import com.sack.rpgroll.api.stats.StatType;
import com.sack.rpgroll.gameplay.job.JobReward;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatFormatsTest {

    @Test
    void anUnknownAttributeIsRejectedInsteadOfLost() {
        assertEquals(Map.of(StatType.STRENGTH, 3, StatType.CONSTITUTION, -2),
                ChatFormats.attributes("STR=3, constitucion = -2"));
        assertEquals(Map.of(), ChatFormats.attributes(""));
        for (String line : List.of("fuerza=mucho", "STR=3,magia=2", "STR")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.attributes(line), line);
        }
    }

    @Test
    void listsHaveNoBlanks() {
        assertEquals(List.of("uno", "dos"), ChatFormats.list(" uno ;; dos;", ";"));
        assertEquals(List.of(), ChatFormats.list("", ","));
    }

    @Test
    void rewardsNeedATargetAndTwoValidNumbers() {
        assertEquals(Map.entry("DIAMOND_ORE", new JobReward(5.5, 20)), ChatFormats.reward("diamond_ore; 5.5 ;20"));
        for (String line : List.of("DIAMOND_ORE;5", ";5;20", "DIAMOND_ORE;-5;20", "DIAMOND_ORE;NaN;20",
                "DIAMOND_ORE;5;-1", "a.b;5;20", "DIAMOND_ORE;5;20;1")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.reward(line), line);
        }
    }

    @Test
    void partsAreExactlyTheOnesAsked() {
        assertArrayEquals(new String[] { "1", "2", "" }, ChatFormats.parts("1 , 2,", ",", 3));
        assertThrows(IllegalArgumentException.class, () -> ChatFormats.parts("1,2", ",", 3));
    }

    @Test
    void stepsHaveNoBinaryTail() {
        double value = 0;
        for (int i = 0; i < 3; i++) {
            value = ChatFormats.step(value, 0.1, 0);
        }
        assertEquals(0.3, value);
        assertEquals(0.1, ChatFormats.step(0.1, -0.1, 0.1));
    }

    @Test
    void anIdIsAlsoAFileName() {
        assertEquals("medio_elfo", ChatFormats.id(" Medio Elfo "));
        for (String line : List.of("../x", "_oculta", "a.b", "")) {
            assertThrows(IllegalArgumentException.class, () -> ChatFormats.id(line), line);
        }
    }
}
