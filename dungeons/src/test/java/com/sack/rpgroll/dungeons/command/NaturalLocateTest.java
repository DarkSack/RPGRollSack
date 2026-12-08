package com.sack.rpgroll.dungeons.command;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NaturalLocateTest {

    /** Minecraft da la ruina a y=0 (no sabe su altura): el clic lleva a esa x/z sin cambiar de altura, como /locate. */
    @Test
    void teleportKeepsTheHeightLikeVanillaLocate() {
        assertEquals("/tp 304 ~ 688", DungeonAdminCommand.locateTeleport(new Location(null, 304, 0, 688)));
    }
}
