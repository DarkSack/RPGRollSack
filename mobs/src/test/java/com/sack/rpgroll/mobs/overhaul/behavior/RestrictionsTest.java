package com.sack.rpgroll.mobs.overhaul.behavior;

import com.destroystokyo.paper.event.entity.EntityZapEvent;
import com.sack.rpgroll.mobs.overhaul.variant.Forbid;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.Pig;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Spider;
import org.bukkit.entity.Zombie;
import org.bukkit.event.Cancellable;
import org.bukkit.event.entity.EntityBreakDoorEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTeleportEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.EntityTransformEvent.TransformReason;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Cada valor de {@code forbid:} corta lo suyo y nada más. */
class RestrictionsTest {

    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final VariantDefinition variant = mock(VariantDefinition.class);
    private final Set<Forbid> forbid = EnumSet.noneOf(Forbid.class);
    private boolean aligning;
    private final Restrictions restrictions = new Restrictions(runtime, v -> forbid, () -> aligning);

    RestrictionsTest() {
        when(runtime.variantOf(any())).thenReturn(Optional.of(variant));
    }

    /** Con todo prohibido menos {@code what} no se corta; con solo {@code what}, sí. */
    private void onlyCutBy(Forbid what, java.util.function.Supplier<Cancellable> event) {
        forbid.clear();
        assertFalse(event.get().isCancelled(), "sin prohibir nada");
        forbid.addAll(EnumSet.complementOf(EnumSet.of(what)));
        assertFalse(event.get().isCancelled(), "prohibido lo demás");
        forbid.clear();
        forbid.add(what);
        assertTrue(event.get().isCancelled(), "prohibido " + what);
    }

    @Test
    void pickingUpItems() {
        onlyCutBy(Forbid.PICK_UP_ITEMS, () -> {
            EntityPickupItemEvent event = new EntityPickupItemEvent(mock(Zombie.class), mock(Item.class), 0);
            restrictions.onPickup(event);
            return event;
        });
    }

    @Test
    void pickingUpBlocks() {
        onlyCutBy(Forbid.PICK_UP_BLOCKS, () -> changeBlock(mock(Enderman.class), Material.AIR));
    }

    /** Dejar el bloque que ya llevaba, o la oveja comiendo hierba, no es llevarse un bloque. */
    @Test
    void placingABlockOrGrazingIsNotPickingUp() {
        forbid.add(Forbid.PICK_UP_BLOCKS);
        assertFalse(changeBlock(mock(Enderman.class), Material.DIRT).isCancelled());
        assertFalse(changeBlock(mock(Sheep.class), Material.AIR).isCancelled());
    }

    private EntityChangeBlockEvent changeBlock(Entity entity, Material to) {
        BlockData data = mock(BlockData.class);
        when(data.getMaterial()).thenReturn(to);
        EntityChangeBlockEvent event = new EntityChangeBlockEvent(entity, mock(Block.class), data);
        restrictions.onChangeBlock(event);
        return event;
    }

    @Test
    void breakingDoors() {
        onlyCutBy(Forbid.BREAK_DOORS, () -> {
            EntityBreakDoorEvent event = new EntityBreakDoorEvent(mock(Zombie.class), mock(Block.class),
                    mock(BlockData.class));
            restrictions.onBreakDoor(event);
            return event;
        });
    }

    @Test
    void burningInTheSun() {
        onlyCutBy(Forbid.BURN_IN_DAY, () -> {
            EntityCombustEvent event = new EntityCombustEvent(mock(Zombie.class), 8f);
            restrictions.onCombust(event);
            return event;
        });
    }

    /** Una espada con Aspecto ígneo sigue prendiéndola. */
    @Test
    void aFlamingSwordStillBurnsIt() {
        forbid.add(Forbid.BURN_IN_DAY);
        EntityCombustEvent event = new EntityCombustByEntityEvent(mock(Player.class), mock(Zombie.class), 4f);
        restrictions.onCombust(event);
        assertFalse(event.isCancelled());
    }

    @Test
    void transforming() {
        onlyCutBy(Forbid.TRANSFORM, () -> transform(TransformReason.DROWNED));
    }

    /** El rayo sobre un cerdo o un aldeano avisa por otro evento, con su propia lista de oyentes. */
    @Test
    void lightningDoesNotTransformItEither() {
        onlyCutBy(Forbid.TRANSFORM, () -> {
            EntityZapEvent event = new EntityZapEvent(mock(Pig.class), mock(LightningStrike.class),
                    mock(PigZombie.class));
            restrictions.onZap(event);
            return event;
        });
    }

    /** Un slime que se divide no se convierte en otra criatura. */
    @Test
    void splittingIsNotTransforming() {
        forbid.add(Forbid.TRANSFORM);
        assertFalse(transform(TransformReason.SPLIT).isCancelled());
    }

    private EntityTransformEvent transform(TransformReason reason) {
        EntityTransformEvent event = new EntityTransformEvent(mock(Zombie.class), List.of(mock(Zombie.class)), reason);
        restrictions.onTransform(event);
        return event;
    }

    @Test
    void teleporting() {
        onlyCutBy(Forbid.TELEPORT, this::teleport);
    }

    @Test
    void aligningIsNotATeleport() {
        forbid.add(Forbid.TELEPORT);
        aligning = true;
        assertFalse(teleport().isCancelled());
    }

    private EntityTeleportEvent teleport() {
        EntityTeleportEvent event = new EntityTeleportEvent(mock(Enderman.class), mock(Location.class),
                mock(Location.class));
        restrictions.onTeleport(event);
        return event;
    }

    @Test
    void targetingNonPlayers() {
        onlyCutBy(Forbid.TARGET_NON_PLAYERS, () -> target(mock(LivingEntity.class)));
        assertFalse(target(mock(Player.class)).isCancelled());
        assertFalse(target(null).isCancelled());
    }

    private EntityTargetEvent target(LivingEntity target) {
        EntityTargetEvent event = new EntityTargetEvent(mock(Zombie.class), target,
                EntityTargetEvent.TargetReason.CLOSEST_ENTITY);
        restrictions.onTarget(event);
        return event;
    }

    @Test
    void aVanillaMobIsFree() {
        forbid.addAll(EnumSet.allOf(Forbid.class));
        when(runtime.variantOf(any())).thenReturn(Optional.empty());
        assertFalse(teleport().isCancelled());
    }

    @Test
    void aBabyStaysVanilla() {
        Zombie baby = mock(Zombie.class);
        when(baby.getPassengers()).thenReturn(List.of());
        assertFalse(Restrictions.fits(baby, Set.of(Forbid.BABY)));
        assertTrue(Restrictions.fits(baby, Set.of(Forbid.RIDER)));
        when(baby.isAdult()).thenReturn(true);
        assertTrue(Restrictions.fits(baby, Set.of(Forbid.BABY)));
    }

    @Test
    void aRiderAndItsMountStayVanilla() {
        Skeleton rider = mock(Skeleton.class);
        Spider mount = mock(Spider.class);
        when(rider.getPassengers()).thenReturn(List.of());
        when(rider.isInsideVehicle()).thenReturn(true);
        when(mount.getPassengers()).thenReturn(List.of(rider));
        assertFalse(Restrictions.fits(rider, Set.of(Forbid.RIDER)));
        assertFalse(Restrictions.fits(mount, Set.of(Forbid.RIDER)));
        assertTrue(Restrictions.fits(mount, Set.of(Forbid.BABY)));
        assertEquals(1, mount.getPassengers().size());
    }
}
