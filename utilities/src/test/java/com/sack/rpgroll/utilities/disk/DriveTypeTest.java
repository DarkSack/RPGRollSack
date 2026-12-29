package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DriveTypeTest {
    private final FakeStacks stacks = new FakeStacks();
    private final DiskFixture f = new DiskFixture(stacks, d -> { });
    private final DriveType type = f.type;

    private Device drive(String... disks) { return f.drive(new BlockPos("w", 0, 64, 0), UUID.randomUUID(), disks); }
    private ItemStack of(String kind, int n) { return stacks.of(kind, n); }
    private long in(Device d, int slot) { return type.disk(d, slot).map(Disk::used).orElse(-1L); }

    @Test void aBlankDiskGetsItsNumberWithTheFirstItem() {
        Device d = drive("disk_1k");
        assertEquals(64, type.insert(d, of("STONE", 64), true));
        assertTrue(f.items.ticket(d.inventory.get(0)).isEmpty(), "simular no gasta un número");
        assertTrue(f.touched.isEmpty());
        assertEquals(64, type.insert(d, of("STONE", 64), false));
        assertEquals(f.items.ticket(d.inventory.get(0)).orElseThrow().id(), type.disk(d, 0).orElseThrow().id());
        assertEquals(java.util.List.of(d), f.touched);
        assertEquals(Map.of("STONE", 64L), f.all(d));
        assertEquals(0, type.insert(drive(), of("STONE", 1), false), "sin discos no guarda");
    }

    @Test void firstTheDiskThatHasItThenOneInUseThenABlankOne() {
        Device d = drive("disk_64", "disk_1k", "disk_1k");
        type.insert(d, of("DIRT", 1), false);            // al 0: 9 bytes
        type.disk(d, 0).orElseThrow().add(of("SAND", 1), 1_000, false); // el 0, lleno: 8 + 47
        assertEquals(64, in(d, 0));
        type.insert(d, of("STONE", 1), false);           // al 1
        type.insert(d, of("GRAVEL", 1), false);          // también al 1, el empezado
        assertEquals(18, in(d, 1));
        assertEquals(-1, in(d, 2));
        assertEquals(7, type.insert(d, of("DIRT", 7), false), "lo que quedaba de su byte");
        assertEquals(5, type.insert(d, of("DIRT", 5), false), "y lo demás, al siguiente con sitio");
        assertEquals(8, type.disk(d, 0).orElseThrow().amount(0));
        assertEquals(13, type.count(d, of("DIRT", 1)));
        assertTrue(type.holds(d, of("DIRT", 1)));
        assertFalse(type.holds(d, of("DIRT#name", 1)));
    }

    @Test void whatDoesNotFitInADiskStaysOut() {
        Device d = drive("disk_1k");
        assertEquals(0, type.insert(d, of("SHULKER_BOX#full", 1), false));
        assertEquals(1, type.insert(d, of("SHULKER_BOX", 1), false));
    }

    @Test void itsFilterOnlyStopsWhatComesIn() {
        Device d = drive("disk_1k");
        type.insert(d, of("DIRT", 5), false);
        RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false, m -> stacks.of(m.name(), 1), stacks);
        Filter.mark(d, 0, of("STONE", 1), items, stacks);
        assertEquals(0, type.insert(d, of("DIRT", 1), false));
        assertEquals(1, type.insert(d, of("STONE", 1), false));
        assertEquals(5, type.take(d, 0, 64));
        Filter.toggle(d);
        assertEquals(0, type.insert(d, of("STONE", 1), false));
        assertEquals(1, type.insert(d, of("DIRT", 1), false));
    }

    @Test void itsSlotsAreTheLinesOfItsDisks() {
        Device d = drive(null, null, "disk_1k");
        type.insert(d, of("STONE", 10), false);
        assertEquals(504, type.slots(d));
        assertEquals("STONE", stacks.kind(type.item(d, 2 * Disk.LINES)));
        assertEquals(10, type.amount(d, 2 * Disk.LINES));
        assertEquals(4, type.take(d, 2 * Disk.LINES, 4));
        assertEquals(6, type.take(d, 2 * Disk.LINES, 40));
        assertEquals(0, type.take(d, 2 * Disk.LINES, 1));
    }

    @Test void energyByDiskAndTime() {
        Device d = drive("disk_1k", "disk_1k", "disk_1k");
        long before = EnergySpec.stored(d);
        type.tick(d, 20);
        assertEquals((8 + 2 * 3) * 20, before - EnergySpec.stored(d));
    }

    @Test void withoutEnergyItIsAsIfEmpty() {
        Device d = drive("disk_1k");
        type.insert(d, of("STONE", 10), false);
        EnergySpec.setStored(d, 5);
        long version = type.version(d);
        type.tick(d, 20);
        assertEquals(DeviceState.NO_ENERGY, d.state());
        assertFalse(type.works(d));
        assertEquals(Map.of(), f.all(d));
        assertEquals(0, type.insert(d, of("STONE", 1), false));
        assertEquals(0, type.take(d, 0, 1));
        assertEquals(0, type.count(d, of("STONE", 1)));
        assertNotEquals(version, type.version(d));
        f.charge(d);
        type.tick(d, 20);
        assertEquals(Map.of("STONE", 10L), f.all(d));
        assertEquals(version, type.version(d), "lo de antes, igual");
    }

    @Test void theVersionChangesOnlyWithItsContent() {
        Device d = drive("disk_1k", "disk_1k");
        long a = type.version(d);
        type.insert(d, of("STONE", 5), true);
        assertEquals(a, type.version(d));
        type.insert(d, of("STONE", 5), false);
        long b = type.version(d);
        assertNotEquals(a, b);
        type.take(d, 0, 1);
        assertNotEquals(b, type.version(d));
    }

    @Test void pouringADiskIntoTheOthers() {
        Device d = drive("disk_64", "disk_1k");
        type.insert(d, of("STONE", 100), false);
        type.insert(d, of("DIRT", 9), false);
        Map<String, Long> all = f.all(d);
        assertEquals(100 + 9, type.pour(d, 0));
        assertEquals(all, f.all(d));
        assertTrue(type.disk(d, 0).isEmpty());
        assertTrue(f.items.ticket(d.inventory.get(0)).isEmpty(), "vacío, pierde su número");
        assertEquals("disk_64", type.kind(d, 0));
        assertEquals(0, type.pour(d, 0));
    }

    @Test void pouringWhatFitsAndNoMore() {
        Device d = drive("disk_1k", "disk_64");
        type.insert(d, of("STONE", 1_000), false);       // 8 + 125
        assertEquals((64 - 8) * 8, type.pour(d, 0));
        assertEquals(1_000 - 448, type.disk(d, 0).orElseThrow().amount(0));
        assertEquals(Map.of("STONE", 1_000L), f.all(d));
        assertEquals(0, type.pour(d, 0));
    }

    @Test void aTypeThatIsNoLongerThereKeepsItsContent() {
        Device d = drive("disk_1k");
        type.insert(d, of("STONE", 10), false);
        f.bytes.put("disk_1k", 4L);
        assertEquals(0, type.insert(d, of("STONE", 1), false));
        assertEquals(10, type.take(d, 0, 10));
    }

    /** En su frente, cada disco sin su número ni su llave; y no se redibuja por lo que entra y sale. */
    @Test void itsFrontShowsTheDisksAndNothingMore() {
        Device d = drive("disk_1k", null, "disk_16k");
        type.insert(d, of("STONE", 5), false);
        assertTrue(f.items.ticket(d.inventory.get(0)).isPresent());
        assertEquals("PAPER#disk_1k", stacks.kind(type.shown(d, 0)));
        assertTrue(stacks.empty(type.shown(d, 1)));
        assertEquals("PAPER#disk_16k", stacks.kind(type.shown(d, 2)));
        assertEquals(DriveType.DISKS, type.panels(d));
        assertEquals(-1, type.number(d, 0));
        assertEquals(java.util.List.of(), f.seen);
        type.set(d, 1, f.disk("disk_1k"));
        assertEquals(java.util.List.of(d), f.seen);
    }
}
