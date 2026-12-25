package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import org.bukkit.Chunk;
import io.papermc.paper.datacomponent.DataComponentType;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.UUID;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DeviceDisplaysTest {
    private static ItemDisplay display(World w, UUID id, double x) {
        ItemDisplay e = mock(ItemDisplay.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.get(any(), any(PersistentDataType.class))).thenReturn(id.toString());
        when(e.getPersistentDataContainer()).thenReturn(pdc);
        when(e.getLocation()).thenReturn(new Location(w, x + 0.5, 64.5, 3.5));
        return e;
    }

    @Test void removeOnlyTouchesTheDisplayAtThatPosition() {
        World w = mock(World.class);
        Chunk chunk = mock(Chunk.class);
        when(w.getChunkAt(0, 0)).thenReturn(chunk);
        UUID id = UUID.randomUUID();
        ItemDisplay atP = display(w, id, 5), atQ = display(w, id, 6);
        when(chunk.getEntities()).thenReturn(new Entity[]{atP, atQ});
        Device p = new Device(id, mock(DeviceType.class), new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "TRUSTED",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));

        new DeviceDisplays(n -> w).remove(p);

        verify(atP).remove();
        verify(atQ, never()).remove();
    }

    /** Un chunk descargado antes de redibujar (o de una versión sin F2) trae el modelo viejo. */
    @Test void loadingAChunkRefreshesOnlyTypesWithStateModels() {
        World w = mock(World.class);
        Chunk chunk = mock(Chunk.class);
        when(w.getChunkAt(0, 0)).thenReturn(chunk);
        UUID genId = UUID.randomUUID(), cableId = UUID.randomUUID();
        ItemDisplay gen = display(w, genId, 5), cable = display(w, cableId, 6);
        when(gen.getItemStack()).thenReturn(mock(ItemStack.class));
        when(chunk.getEntities()).thenReturn(new Entity[]{gen, cable});
        DeviceType withStates = mock(DeviceType.class);
        when(withStates.model(DeviceState.ON)).thenReturn("rpgroll_utilities:gen_on");
        ItemStack fresh = mock(ItemStack.class);
        DeviceDisplays displays = new DeviceDisplays(n -> w) {
            @Override ItemStack item(Device x) { return fresh; }
        };

        displays.ensureOne(new Device(genId, withStates, new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "TRUSTED",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null)));
        displays.ensureOne(new Device(cableId, mock(DeviceType.class), new BlockPos("w", 6, 64, 3), UUID.randomUUID(),
                "TRUSTED", DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null)));

        verify(gen).setItemStack(fresh);
        verify(cable, never()).setItemStack(any());
    }

    @SuppressWarnings("unchecked")
    @Test void updateKeepsTheCableArms() {
        World w = mock(World.class);
        Chunk chunk = mock(Chunk.class);
        when(w.getChunkAt(0, 0)).thenReturn(chunk);
        UUID id = UUID.randomUUID();
        ItemDisplay shown = display(w, id, 5);
        ItemStack old = mock(ItemStack.class);
        when(shown.getItemStack()).thenReturn(old);
        when(chunk.getEntities()).thenReturn(new Entity[]{shown});
        Device d = new Device(id, mock(DeviceType.class), new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "TRUSTED",
                DeviceState.ON, new HashMap<>(), new DeviceInventory(0, null));
        ItemStack fresh = mock(ItemStack.class);

        new DeviceDisplays(n -> w) {
            @Override ItemStack item(Device x) { return fresh; } // sin servidor no hay ItemStack de verdad
        }.update(d);

        var filter = org.mockito.ArgumentCaptor.forClass(Predicate.class);
        verify(fresh).copyDataFrom(eq(old), filter.capture());
        verify(shown).setItemStack(fresh);
        DataComponentType cmd = mock(DataComponentType.class), other = mock(DataComponentType.class);
        when(cmd.getKey()).thenReturn(NamespacedKey.minecraft("custom_model_data"));
        when(other.getKey()).thenReturn(NamespacedKey.minecraft("item_model"));
        assertTrue(filter.getValue().test(cmd));
        assertFalse(filter.getValue().test(other)); // el modelo sí cambia con el estado
    }

    @Test void displayUsesTheItemModel() {
        DeviceType t = org.mockito.Mockito.mock(DeviceType.class);
        org.mockito.Mockito.when(t.itemModel()).thenReturn("pack:thing");
        org.mockito.Mockito.when(t.model(DeviceState.PROCESSING)).thenReturn("pack:thing_on");
        org.mockito.Mockito.when(t.model(DeviceState.ON)).thenReturn("cable_x");
        assertEquals("pack:thing", DeviceDisplays.modelKey(t, DeviceState.OFF));
        assertEquals("pack:thing_on", DeviceDisplays.modelKey(t, DeviceState.PROCESSING));
        assertEquals("rpgroll_utilities:cable_x", DeviceDisplays.modelKey(t, DeviceState.ON)); // sin namespace: el nuestro
        DeviceType plain = new DeviceType() {
            @Override public String id() { return "gen_coal"; }
            @Override public int tier() { return 1; }
        };
        assertEquals("rpgroll_utilities:gen_coal", plain.itemModel());
    }

    /** El modelo mira a su cara de trabajo: al ponerlo, al cargar su chunk y al girarlo. */
    @Test void theModelTurnsToItsFront() {
        World w = mock(World.class);
        Chunk chunk = mock(Chunk.class);
        when(w.getChunkAt(0, 0)).thenReturn(chunk);
        UUID id = UUID.randomUUID();
        ItemDisplay shown = display(w, id, 5);
        when(shown.getItemStack()).thenReturn(mock(ItemStack.class));
        when(chunk.getEntities()).thenReturn(new Entity[]{shown});
        ItemStack fresh = mock(ItemStack.class);
        DeviceDisplays displays = new DeviceDisplays(n -> w) {
            @Override ItemStack item(Device x) { return fresh; }
        };
        var type = mock(com.sack.rpgroll.utilities.machine.WorkMachine.class);
        when(type.model(DeviceState.PROCESSING)).thenReturn("x:on");
        Device d = new Device(id, type, new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "TRUSTED", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(0, null));
        displays.update(d);
        verify(shown, never()).setRotation(org.mockito.ArgumentMatchers.anyFloat(), org.mockito.ArgumentMatchers.anyFloat());
        when(type.front()).thenReturn(true);
        d.data("front", "3");
        displays.ensureOne(d);
        verify(shown).setRotation(270, 0);
        d.data("front", "4");
        displays.update(d);
        verify(shown).setRotation(0, 90);
        when(w.spawn(any(), eq(ItemDisplay.class), any(java.util.function.Consumer.class))).thenAnswer(i -> {
            i.<java.util.function.Consumer<ItemDisplay>>getArgument(2).accept(shown);
            return shown;
        });
        d.data("front", "5");
        displays.spawn(d);
        verify(shown).setRotation(0, -90);
    }

    /** Dentro de un portador opaco no hay luz: el modelo saldría negro. */
    @Test void aModelInsideATargetHasItsOwnLight() {
        World w = mock(World.class);
        ItemDisplay shown = display(w, UUID.randomUUID(), 5);
        when(w.spawn(any(), eq(ItemDisplay.class), any(java.util.function.Consumer.class))).thenAnswer(i -> {
            i.<java.util.function.Consumer<ItemDisplay>>getArgument(2).accept(shown);
            return shown;
        });
        ItemStack fresh = mock(ItemStack.class);
        DeviceDisplays displays = new DeviceDisplays(n -> w) {
            @Override ItemStack item(Device x) { return fresh; }
        };
        DeviceType type = mock(DeviceType.class);
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "TRUSTED",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        when(type.carrier()).thenReturn(org.bukkit.Material.WAXED_COPPER_GRATE);
        displays.spawn(d);
        verify(shown, never()).setBrightness(any());
        when(type.carrier()).thenReturn(org.bukkit.Material.TARGET);
        displays.spawn(d);
        verify(shown).setBrightness(new org.bukkit.entity.Display.Brightness(0, 15));
    }

    // ---- máquinas de varios bloques (4E) ----

    private static com.sack.rpgroll.utilities.machine.MachineType big(java.util.List<java.util.List<String>> layers, String whole) {
        return new com.sack.rpgroll.utilities.machine.MachineType(new com.sack.rpgroll.utilities.api.MachineSpec("big", 3, 1, false),
                com.sack.rpgroll.utilities.energy.EnergyConfig.DEFAULTS, () -> null, () -> null, d -> { },
                () -> new com.sack.rpgroll.utilities.block.BlockLook("x:loose", "x:on", "m", whole), () -> null, () -> null, false,
                new com.sack.rpgroll.utilities.multiblock.Body(com.sack.rpgroll.utilities.multiblock.Pattern.parse(layers,
                        java.util.Map.of('#', "frame")), 1, true));
    }

    private static final java.util.List<java.util.List<String>> TOWER = java.util.List.of(java.util.List.of("#C#", "###", "###"),
            java.util.List.of("###", "###", "###"), java.util.List.of("###", "###", "###"), java.util.List.of("###", "###", "###"),
            java.util.List.of("###", "###", "###"));

    private static Device controller(DeviceType t) {
        return new Device(UUID.randomUUID(), t, new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "TRUSTED", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(18, null));
    }

    @Test void theModelIsBigOnlyWhenWhole() {
        Device d = controller(big(TOWER, "x:whole"));
        assertEquals("x:loose", DeviceDisplays.modelKey(d));
        d.state = DeviceState.PROCESSING; // de un estado que se quedó a medias
        assertEquals("x:loose", DeviceDisplays.modelKey(d));
        d.data("whole", "1");
        assertEquals("x:on", DeviceDisplays.modelKey(d));
        d.state = DeviceState.NO_ENERGY;
        assertEquals("x:whole", DeviceDisplays.modelKey(d));
        Device plain = controller(big(TOWER, null)); // sin arte del conjunto trabaja como una de un bloque
        plain.data("whole", "1");
        assertEquals("x:loose", DeviceDisplays.modelKey(plain));
        plain.state = DeviceState.PROCESSING;
        assertEquals("x:on", DeviceDisplays.modelKey(plain));
    }

    /** La medida mayor llena los tres bloques del modelo, y su centro es el del conjunto. */
    @Test void theBigModelCoversTheWholeBody() {
        Device d = controller(big(TOWER, "x:whole"));
        var small = DeviceDisplays.shape(d);
        assertEquals(1.002f, small.getScale().x, 1e-6);
        assertEquals(new org.joml.Vector3f(), small.getTranslation());
        d.data("whole", "1");
        var tower = DeviceDisplays.shape(d);
        assertEquals(1.002f * 5 / 3, tower.getScale().y, 1e-6);
        assertEquals(new org.joml.Vector3f(0, 2, 1), tower.getTranslation()); // la entidad mira hacia el fondo
        Device side = controller(big(java.util.List.of(java.util.List.of("C##")), "x:whole"));
        side.data("whole", "1");
        assertEquals(new org.joml.Vector3f(-1, 0, 0), DeviceDisplays.shape(side).getTranslation()); // la derecha de quien mira el frente
    }

    @Test void anAssembledPieceHasNoDisplay() {
        World w = mock(World.class);
        Chunk chunk = mock(Chunk.class);
        when(w.getChunkAt(0, 0)).thenReturn(chunk);
        UUID id = UUID.randomUUID();
        ItemDisplay shown = display(w, id, 5);
        when(chunk.getEntities()).thenReturn(new Entity[]{shown});
        DeviceDisplays displays = new DeviceDisplays(n -> w) {
            @Override ItemStack item(Device x) { return mock(ItemStack.class); }
        };
        Device piece = new Device(id, mock(DeviceType.class), new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "TRUSTED",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        piece.data("of", "5,64,2");
        displays.ensureOne(piece);
        verify(shown).remove();
        when(chunk.getEntities()).thenReturn(new Entity[0]);
        displays.ensureOne(piece);
        verify(w, never()).spawn(any(), eq(ItemDisplay.class), any(java.util.function.Consumer.class));
        piece.data("of", null);
        displays.ensureOne(piece);
        verify(w).spawn(any(), eq(ItemDisplay.class), any(java.util.function.Consumer.class));
    }
}
