package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.ItemMatcher;
import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.Catalog;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Un mundo simulado de un chunk con su reloj, y el servicio de estaciones montado encima. */
public final class World {

    public final Map<NamespacedKey, byte[]> saved = new HashMap<>();
    public final List<ItemStack> dropped = new ArrayList<>();
    public final Chunk chunk = mock(Chunk.class, org.mockito.Mockito.withSettings().stubOnly());
    public final org.bukkit.World world = mock(org.bukkit.World.class);
    public final StationDisplays displays = mock(StationDisplays.class);
    public ContentRegistry content = Catalog.get();
    public long time = 1000;
    public Heat heat = Heat.HIGH;
    public boolean protectedLand;
    public Kitchen.Items items = Live::create;
    public Hand hand = Hand.NONE;
    /** Las recetas que nadie sabe. */
    public final Set<String> unknown = new java.util.HashSet<>();
    /** «quién receta experiencia», por tanda acabada. */
    public final List<String> finished = new ArrayList<>();
    public final Cooks cooks = new Cooks() {
        @Override
        public boolean knows(Player player, com.sack.rpgroll.cooking.model.Recipe recipe) {
            return !unknown.contains(recipe.id());
        }

        @Override
        public QualityMath.Skill skill(Player player, com.sack.rpgroll.cooking.model.Recipe recipe) {
            return QualityMath.Skill.NONE;
        }

        @Override
        public Hand hand(Player player, com.sack.rpgroll.cooking.model.Recipe recipe) {
            return hand;
        }

        @Override
        public void finished(UUID by, com.sack.rpgroll.cooking.model.Recipe recipe, ItemStack made, Hand hand) {
            finished.add(by.getLeastSignificantBits() + " " + recipe.id() + " " + hand.xp());
        }
    };
    /** Los de verdad, si los hay. */
    public Cooks chefs;
    public StationRepository repository;
    public StationService service;
    public ChainService chains;
    /** Los pedidos en cadena que acabaron, y cómo. */
    public final List<String> ended = new ArrayList<>();

    public World() {
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(chunk.getPersistentDataContainer()).thenReturn(pdc);
        when(chunk.getWorld()).thenReturn(world);
        when(pdc.getKeys()).thenAnswer(i -> Set.copyOf(saved.keySet()));
        when(pdc.get(any(), any())).thenAnswer(i -> saved.get(i.<NamespacedKey>getArgument(0)));
        doAnswer(i -> saved.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(), any(PersistentDataType.class), any());
        doAnswer(i -> saved.remove(i.<NamespacedKey>getArgument(0))).when(pdc).remove(any());
        when(world.getUID()).thenReturn(new UUID(8, 8));
        when(world.getGameTime()).thenAnswer(i -> time);
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.dropItemNaturally(any(), any())).thenAnswer(i -> {
            dropped.add(i.getArgument(1));
            return null;
        });
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(i ->
                blocks.computeIfAbsent(List.of(i.getArgument(0), i.getArgument(1), i.getArgument(2)), this::makeBlock));
        restart();
    }

    private final Map<List<Object>, Block> blocks = new HashMap<>();

    private Block makeBlock(List<Object> at) {
        int x = (Integer) at.get(0);
        int y = (Integer) at.get(1);
        int z = (Integer) at.get(2);
        Block block = mock(Block.class, org.mockito.Mockito.withSettings().stubOnly()); // sin apuntar cada llamada: son millones
        Material[] type = {Material.AIR};
        when(block.getType()).thenAnswer(i -> type[0]);
        doAnswer(i -> type[0] = i.getArgument(0)).when(block).setType(any());
        when(block.getX()).thenReturn(x);
        when(block.getY()).thenReturn(y);
        when(block.getZ()).thenReturn(z);
        when(block.getWorld()).thenReturn(world);
        when(block.getChunk()).thenReturn(chunk);
        when(block.getLocation()).thenAnswer(i -> new Location(world, x, y, z));
        when(block.getRelative(any(BlockFace.class))).thenAnswer(i -> {
            BlockFace face = i.getArgument(0);
            return world.getBlockAt(x + face.getModX(), y + face.getModY(), z + face.getModZ());
        });
        return block;
    }

    public Block block(int x, int y, int z) {
        return world.getBlockAt(x, y, z);
    }

    /** Como apagar y encender: solo queda lo que estaba escrito en el chunk. */
    public void restart() {
        repository = new StationRepository(new StationCodec<>(this::write, this::read));
        service = new StationService(() -> new Kitchen(content, new Effort(content), new com.sack.rpgroll.cooking.nutrition.NutrientTable(content, new Effort(content)),
                new ItemMatcher(Set.of(), ref -> Optional.empty(), item -> false), items, below -> heat,
                Map.of(Material.COAL, 1600)), repository, displays, (player, block) -> !protectedLand, chefs == null ? cooks : chefs);
        chains = new ChainService(service, repository, chefs == null ? cooks : chefs, (chain, end) -> ended.add(chain.recipe() + " " + end));
        service.load(chunk);
    }

    public byte[] write(List<ItemStack> items) {
        StringBuilder out = new StringBuilder();
        for (ItemStack item : items) {
            out.append(item == null ? "-" : Live.ref(item) + "*" + item.getAmount()).append(';');
        }
        return out.toString().getBytes();
    }

    public List<ItemStack> read(byte[] bytes) {
        List<ItemStack> out = new ArrayList<>();
        for (String part : new String(bytes).split(";")) {
            if (part.isEmpty()) {
                continue;
            }
            String[] x = part.split("\\*");
            out.add(part.equals("-") ? null : Live.stack(ItemRef.parse(x[0]), Integer.parseInt(x[1])));
        }
        return out;
    }

    private int players = 7;

    public Player player(PlayerInventory inventory) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(new UUID(0, players++));
        when(player.hasPermission(anyString())).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenAnswer(i -> new Location(world, 0.5, 64, 2.5, 180, 0));
        return player;
    }

    public Station place(StationKind kind) {
        return service.place(player(Live.inventory()), block(0, 64, 0), kind);
    }

    /** Pasan esos ticks con el mundo cargado. */
    public void run(int ticks) {
        for (int i = 0; i < ticks; i += StationService.PERIOD) {
            time += StationService.PERIOD;
            service.tick();
            if (time % ChainService.PERIOD == 0) {
                chains.tick();
            }
        }
    }
}
