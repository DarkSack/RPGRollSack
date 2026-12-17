package com.sack.rpgroll.npcs.listener;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.npcs.core.NpcActionExecutor;
import com.sack.rpgroll.npcs.core.NpcDefinition;
import com.sack.rpgroll.npcs.core.NpcManager;
import com.sack.rpgroll.npcs.core.NpcSpawnManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;
import java.util.UUID;

/** RPGRoll-Quests no está en el classpath de estas pruebas, igual que en un servidor que no lo tiene. */
class NpcEntityListenerTest {

    @Test
    void clickingAnNpcWithoutQuestsRunsItsActions() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("com.sack.rpgroll.quests.api.NpcTalkEvent"));

        NpcManager npcs = mock(NpcManager.class);
        NpcSpawnManager spawns = mock(NpcSpawnManager.class);
        NpcActionExecutor actions = mock(NpcActionExecutor.class);
        Player player = mock(Player.class);
        Entity entity = mock(Entity.class);
        NpcDefinition npc = new NpcDefinition("goblin", "Goblin", null, null, null, "world", 0, 64, 0, 0, 0, null);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(spawns.npcIdOf(any())).thenReturn(Optional.of("goblin"));
        when(npcs.get("goblin")).thenReturn(Optional.of(npc));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
            new NpcEntityListener(npcs, spawns, actions)
                    .onInteract(new PlayerInteractEntityEvent(player, entity, EquipmentSlot.HAND));
        }

        verify(actions).execute(player, npc);
    }
}
