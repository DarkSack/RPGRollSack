package com.sack.rpgroll.dungeons.listener;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.dungeons.core.DungeonDefinition;
import com.sack.rpgroll.dungeons.core.DungeonDifficulty;
import com.sack.rpgroll.dungeons.core.DungeonManager;
import com.sack.rpgroll.dungeons.core.DungeonModifierType;
import com.sack.rpgroll.dungeons.core.DungeonObjective;
import com.sack.rpgroll.dungeons.core.DungeonObjectiveType;
import com.sack.rpgroll.dungeons.core.DungeonPoint;
import com.sack.rpgroll.dungeons.core.DungeonRoom;
import com.sack.rpgroll.dungeons.core.DungeonRoomType;
import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.dungeons.engine.DungeonSession;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityTransformEvent.TransformReason;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Bloques y daño de quien está dentro de una corrida. */
class DungeonListenersTest {

    private final DungeonEngine engine = mock(DungeonEngine.class);
    private final DungeonManager manager = mock(DungeonManager.class);
    private final Player player = mock(Player.class);
    private final UUID id = UUID.randomUUID();
    private DungeonSession session;
    /** Lo que el listener deja para el tick siguiente. */
    private final List<Runnable> nextTick = new ArrayList<>();

    DungeonListenersTest() {
        when(player.getUniqueId()).thenReturn(id);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(engine.getDungeonManager()).thenReturn(manager);
        when(engine.findSessionByEntity(any())).thenReturn(Optional.empty());
        when(engine.outgoingDamageMultiplier(any())).thenReturn(1.0);
        inside(List.of());
    }

    private void inside(List<DungeonModifierType> modifiers, DungeonObjective... objectives) {
        DungeonRoom room = new DungeonRoom("r", DungeonRoomType.COMBAT, new DungeonPoint("world", 0, 64, 0, 0, 0),
                List.of(objectives), List.of(), null, Map.of());
        DungeonDefinition def = new DungeonDefinition("crypt", null, null, null, null, 1, 1, 1, 5, 0, true, null, null,
                null, List.of(room), null, null, null, null, null);
        session = new DungeonSession("crypt", new DungeonDifficulty("d", "", 1, 1, 1, modifiers), List.of(id));
        when(manager.get("crypt")).thenReturn(Optional.of(def));
        when(engine.findSessionByPlayer(id)).thenReturn(Optional.of(session));
    }

    private DungeonCombatListener listener() {
        return new DungeonCombatListener(engine, nextTick::add);
    }

    private PlayerDeathEvent death() {
        PlayerDeathEvent event = mock(PlayerDeathEvent.class);
        when(event.getPlayer()).thenReturn(player);
        return event;
    }

    private Block block(Material material) {
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(material);
        return block;
    }

    private boolean canBreak(Material material) {
        BlockBreakEvent event = new BlockBreakEvent(block(material), player);
        new DungeonProtectionListener(engine, () -> true).onBreak(event);
        return !event.isCancelled();
    }

    /** Un zombi ahogado pasaba a ser otra criatura: su muerte no contaba y la sala no acababa nunca. */
    @Test
    void aCreatureOfTheRunDoesNotTurnIntoAnother() {
        assertEquals(true, transformCancelled(true, TransformReason.DROWNED));
        assertEquals(false, transformCancelled(true, TransformReason.SPLIT));
        assertEquals(false, transformCancelled(false, TransformReason.DROWNED));
    }

    private boolean transformCancelled(boolean ofTheRun, TransformReason reason) {
        LivingEntity creature = mock(LivingEntity.class);
        UUID creatureId = UUID.randomUUID();
        when(creature.getUniqueId()).thenReturn(creatureId);
        when(engine.findSessionByEntity(creatureId)).thenReturn(ofTheRun ? Optional.of(session) : Optional.empty());
        EntityTransformEvent event = new EntityTransformEvent(creature, List.of(creature), reason);
        new DungeonMobDeathListener(engine).onTransform(event);
        return event.isCancelled();
    }

    // ============ Bloques ============

    @Test
    void theWallsCannotBeBroken() {
        assertEquals(false, canBreak(Material.STONE_BRICKS));
    }

    @Test
    void theBlocksOfADestroyObjectiveCanBeBroken() {
        inside(List.of(), new DungeonObjective(DungeonObjectiveType.DESTROY_BLOCK, "", 3,
                Map.of("material", "packed_ice")));
        assertEquals(true, canBreak(Material.PACKED_ICE));
        assertEquals(false, canBreak(Material.STONE_BRICKS));
    }

    @Test
    void theBlocksThatGiveTheItemToCollectCanBeBroken() {
        inside(List.of(), new DungeonObjective(DungeonObjectiveType.COLLECT_ITEM, "", 3, Map.of("material", "DIAMOND")));
        ItemStack diamond = mock(ItemStack.class);
        when(diamond.getType()).thenReturn(Material.DIAMOND);
        Block ore = block(Material.DIAMOND_ORE);
        when(ore.getDrops()).thenReturn(List.of(diamond));
        BlockBreakEvent event = new BlockBreakEvent(ore, player);
        new DungeonProtectionListener(engine, () -> true).onBreak(event);
        assertEquals(false, event.isCancelled());
        assertEquals(false, canBreak(Material.STONE_BRICKS));
    }

    @Test
    void outsideARunNothingIsProtected() {
        when(engine.findSessionByPlayer(id)).thenReturn(Optional.empty());
        assertEquals(true, canBreak(Material.STONE_BRICKS));
    }

    @Test
    void theDeadWaitingOutsideCanDigInTheirOwnHouse() {
        session.markDead(id);
        assertEquals(true, canBreak(Material.STONE_BRICKS));
    }

    @Test
    void creativeAndTheConfigSwitchSkipTheProtection() {
        BlockBreakEvent event = new BlockBreakEvent(block(Material.STONE_BRICKS), player);
        new DungeonProtectionListener(engine, () -> false).onBreak(event);
        assertEquals(false, event.isCancelled());

        when(player.getGameMode()).thenReturn(GameMode.CREATIVE);
        assertEquals(true, canBreak(Material.STONE_BRICKS));
    }

    @Test
    void aMachineOfTheirsKeepsWorkingFarAway() {
        MachineBreakEvent event = mock(MachineBreakEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getBlock()).thenReturn(mock(Block.class));
        new DungeonProtectionListener(engine, () -> true).onBreak(event);
        verify(event, never()).setCancelled(anyBoolean());
    }

    // ============ Daño ============

    @Test
    void doubleDamageTakenDoublesAnyDamage() {
        inside(List.of(DungeonModifierType.DOUBLE_DAMAGE_TAKEN));
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(player);
        when(event.getDamage()).thenReturn(4.0);
        listener().onAnyDamage(event);
        verify(event).setDamage(8.0);
    }

    /** Ya reapareció en su casa: las reglas de la mazmorra no le alcanzan. */
    @Test
    void theDeadAtHomeTakeNormalDamage() {
        inside(List.of(DungeonModifierType.DOUBLE_DAMAGE_TAKEN));
        session.markDead(id);
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(player);
        listener().onAnyDamage(event);
        verify(event, never()).setDamage(anyDouble());
    }

    @Test
    void dyingAgainAtHomeIsNotAnotherDeathInTheDungeon() {
        session.markDead(id);
        PlayerDeathEvent event = death();
        listener().onPlayerDeath(event);
        nextTick.forEach(Runnable::run);
        verify(event, never()).setKeepInventory(anyBoolean());
        verify(engine, never()).onPlayerDeath(any(), any(), any());
    }

    /**
     * Dentro del evento la muerte aún no ha acabado: si el motor reaparece y cura al grupo ahí, al cliente le llega
     * después la pantalla de muerte con el jugador ya vivo en el servidor, y «Reaparecer» no responde.
     */
    @Test
    void theDeathCountsOnTheNextTick() {
        PlayerDeathEvent event = death();

        listener().onPlayerDeath(event);

        verify(event).setKeepInventory(true);
        verify(engine, never()).onPlayerDeath(any(), any(), any());
        nextTick.forEach(Runnable::run);
        verify(engine).onPlayerDeath(eq(player), eq(session), any());
    }

    @Test
    void aRunThatEndedBeforeTheNextTickIsLeftAlone() {
        listener().onPlayerDeath(death());
        when(engine.findSessionByPlayer(id)).thenReturn(Optional.empty());

        nextTick.forEach(Runnable::run);

        verify(engine, never()).onPlayerDeath(any(), any(), any());
    }

    @Test
    void withoutTheModifierTheDamageIsTheSame() {
        EntityDamageEvent event = mock(EntityDamageEvent.class);
        when(event.getEntity()).thenReturn(player);
        listener().onAnyDamage(event);
        verify(event, never()).setDamage(anyDouble());
    }

    @Test
    void anArrowCarriesTheDifficultyOfWhoeverShotIt() {
        Skeleton skeleton = mock(Skeleton.class);
        UUID mob = UUID.randomUUID();
        when(skeleton.getUniqueId()).thenReturn(mob);
        when(engine.outgoingDamageMultiplier(mob)).thenReturn(1.5);
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(skeleton);
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(arrow);
        when(event.getEntity()).thenReturn(player);
        when(event.getDamage()).thenReturn(4.0);

        listener().onDamage(event);

        verify(event).setDamage(6.0);
    }

    @Test
    void anArcherAlsoContributes() {
        Skeleton target = mock(Skeleton.class);
        UUID mob = UUID.randomUUID();
        when(target.getUniqueId()).thenReturn(mob);
        when(engine.findSessionByEntity(mob)).thenReturn(Optional.of(session));
        Arrow arrow = mock(Arrow.class);
        when(arrow.getShooter()).thenReturn(player);
        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);
        when(event.getDamager()).thenReturn(arrow);
        when(event.getEntity()).thenReturn(target);
        when(event.getFinalDamage()).thenReturn(7.0);

        listener().onDamage(event);

        assertEquals(7.0, session.damageContribution().get(id));
    }
}
