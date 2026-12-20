package com.sack.rpgroll.mobs.overhaul.behavior;

import com.sack.rpgroll.mobs.integration.ModelsIntegration;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantParser;
import com.sack.rpgroll.mobs.overhaul.variant.VariantRuntime;

import io.papermc.paper.event.player.PlayerNameEntityEvent;

import net.kyori.adventure.text.Component;

import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Armadillo;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Dolphin;
import org.bukkit.entity.Goat;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.MushroomCow;
import org.bukkit.entity.Panda;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sheep;
import org.bukkit.entity.Turtle;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityEnterLoveModeEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.entity.SheepDyeWoolEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerUnleashEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SuspiciousStewMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.PluginManager;
import org.bukkit.potion.PotionEffect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Con modelo, el clic lo recibe FMM y el juego no ordeña, ni esquila, ni cría, ni ata: lo hace ModelClicks. */
class ModelClicksTest {

    private static final String FMM = "com.magmaguy.freeminecraftmodels.api.ModeledEntityInteractEvent";

    private final VariantRuntime runtime = mock(VariantRuntime.class);
    private final Map<Material, ItemStack> made = new HashMap<>();
    /** Lo que sale en la mesa de trabajo con cada flor; con lo demás, nada. */
    private final Map<Material, ItemStack> stews = new HashMap<>();
    private final ModelClicks clicks = new ModelClicks(runtime, this::item, flower -> stews.get(flower.getType()));
    private final World world = mock(World.class);
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final PluginManager plugins = mock(PluginManager.class);
    private final List<Event> called = new ArrayList<>();
    private Class<? extends Event> forbidden;
    private ItemStack hand;
    private EquipmentSlot slot = EquipmentSlot.HAND;

    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<ModelsIntegration> models;

    @BeforeEach
    void setUp() {
        bukkit = mockStatic(Bukkit.class);
        models = mockStatic(ModelsIntegration.class);
        bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
        doAnswer(call -> {
            Event event = call.getArgument(0);
            called.add(event);
            if (event.getClass() == forbidden) {
                ((Cancellable) event).setCancelled(true);
            }
            return null;
        }).when(plugins).callEvent(any());
        when(player.getInventory()).thenReturn(inventory);
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(new Location(world, 1, 64, 0));
        when(inventory.addItem(any())).thenReturn(new HashMap<>());
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
        models.close();
    }

    private ItemStack item(Material type) {
        return made.computeIfAbsent(type, t -> {
            ItemStack item = mock(ItemStack.class);
            when(item.getType()).thenReturn(t);
            when(item.getAmount()).thenReturn(2);
            return item;
        });
    }

    private void holding(Material type, int amount) {
        hand = item(type);
        when(hand.getAmount()).thenReturn(amount);
    }

    private <T extends LivingEntity> T animal(Class<T> kind, String yaml) {
        T animal = mock(kind);
        when(animal.getWorld()).thenReturn(world);
        Location at = mock(Location.class);
        when(at.getBlock()).thenReturn(mock(Block.class));
        when(at.add(0, 0, 0)).thenReturn(at);
        when(animal.getLocation()).thenReturn(at);
        when(animal.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        when(animal.getEquipment()).thenReturn(mock(EntityEquipment.class));
        if (animal instanceof org.bukkit.entity.Ageable ageable) {
            when(ageable.isAdult()).thenReturn(true);
        }
        try {
            YamlConfiguration config = new YamlConfiguration();
            config.loadFromString("id: v\nentity: " + yaml);
            VariantDefinition variant = new VariantParser().parse(config);
            when(runtime.variantOf(animal)).thenReturn(Optional.of(variant));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return animal;
    }

    @SuppressWarnings("unchecked")
    private PlayerInteractEntityEvent click(LivingEntity animal, boolean onModel) {
        Class<? extends PlayerInteractEntityEvent> kind = PlayerInteractEntityEvent.class;
        if (onModel) {
            try {
                kind = (Class<? extends PlayerInteractEntityEvent>) Class.forName(FMM);
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(e);
            }
        }
        PlayerInteractEntityEvent event = mock(kind);
        assertEquals(onModel, event.getClass().getName().equals(FMM));
        when(event.getRightClicked()).thenReturn(animal);
        when(event.getPlayer()).thenReturn(player);
        when(event.getHand()).thenReturn(slot);
        when(inventory.getItemInMainHand()).thenReturn(hand);
        clicks.onClick(event);
        return event;
    }

    private void spent() {
        int left = hand.getAmount() - 1;
        verify(hand).setAmount(left);
    }

    private void notSpent() {
        verify(hand, never()).setAmount(anyInt());
    }

    // ============ Ordeñar y cuenco ============

    @Test
    void aBucketMilksTheCow() {
        holding(Material.BUCKET, 3);
        PlayerInteractEntityEvent event = click(animal(Cow.class, "COW"), true);
        spent();
        verify(inventory).addItem(item(Material.MILK_BUCKET));
        verify(event).setCancelled(true);
    }

    @Test
    void theLastBucketTurnsIntoMilkInTheHand() {
        holding(Material.BUCKET, 1);
        click(animal(Goat.class, "GOAT"), true);
        verify(inventory).setItemInMainHand(item(Material.MILK_BUCKET));
    }

    @Test
    void fullInventoryDropsTheMilk() {
        holding(Material.BUCKET, 3);
        HashMap<Integer, ItemStack> left = new HashMap<>(Map.of(0, item(Material.MILK_BUCKET)));
        when(inventory.addItem(any())).thenReturn(left);
        click(animal(Cow.class, "COW"), true);
        verify(world).dropItem(any(), eq(item(Material.MILK_BUCKET)));
    }

    @Test
    void aPluginCanStopTheMilk() {
        forbidden = PlayerBucketFillEvent.class;
        holding(Material.BUCKET, 3);
        PlayerInteractEntityEvent event = click(animal(Cow.class, "COW"), true);
        notSpent();
        verify(inventory, never()).addItem(any());
        verify(event).setCancelled(true);
    }

    @Test
    void calvesGiveNoMilk() {
        holding(Material.BUCKET, 3);
        Cow calf = animal(Cow.class, "COW");
        when(calf.isAdult()).thenReturn(false);
        click(calf, true);
        notSpent();
    }

    @Test
    void aBowlFillsWithStew() {
        holding(Material.BOWL, 2);
        click(animal(MushroomCow.class, "MOOSHROOM"), true);
        spent();
        verify(inventory).addItem(item(Material.MUSHROOM_STEW));
    }

    private static final PotionEffect EFFECT = mock(PotionEffect.class);

    private MushroomCow brown() {
        SuspiciousStewMeta meta = mock(SuspiciousStewMeta.class);
        when(meta.getCustomEffects()).thenReturn(List.of(EFFECT));
        ItemStack stew = mock(ItemStack.class);
        when(stew.getItemMeta()).thenReturn(meta);
        stews.put(Material.ALLIUM, stew);
        MushroomCow cow = animal(MushroomCow.class, "MOOSHROOM");
        when(cow.getVariant()).thenReturn(MushroomCow.Variant.BROWN);
        return cow;
    }

    @Test
    void aFlowerGivesABrownMooshroomItsEffect() {
        holding(Material.ALLIUM, 2);
        MushroomCow cow = brown();
        click(cow, true);
        verify(cow).addEffectToNextStew(EFFECT, true);
        spent();
    }

    @Test
    void theSecondFlowerIsNotWasted() {
        holding(Material.ALLIUM, 2);
        MushroomCow cow = brown();
        when(cow.hasEffectsForNextStew()).thenReturn(true);
        PlayerInteractEntityEvent event = click(cow, true);
        verify(cow, never()).addEffectToNextStew(any(PotionEffect.class), anyBoolean());
        notSpent();
        verify(event).setCancelled(true);
    }

    @Test
    void redMooshroomsCalvesAndOtherPlantsTakeNoFlower() {
        holding(Material.ALLIUM, 2);
        MushroomCow red = brown();
        when(red.getVariant()).thenReturn(MushroomCow.Variant.RED);
        click(red, true);
        MushroomCow calf = brown();
        when(calf.isAdult()).thenReturn(false);
        click(calf, true);
        notSpent();

        holding(Material.SUNFLOWER, 2);
        click(brown(), true);
        notSpent();
    }

    @Test
    void theNextBowlIsSuspiciousAndOnlyThatOne() {
        SuspiciousStewMeta meta = mock(SuspiciousStewMeta.class);
        when(item(Material.SUSPICIOUS_STEW).getItemMeta()).thenReturn(meta);
        holding(Material.BOWL, 2);
        MushroomCow cow = brown();
        when(cow.hasEffectsForNextStew()).thenReturn(true);
        when(cow.getEffectsForNextStew()).thenReturn(List.of(EFFECT));
        click(cow, true);
        verify(meta).addCustomEffect(EFFECT, true);
        verify(item(Material.SUSPICIOUS_STEW)).setItemMeta(meta);
        verify(inventory).addItem(item(Material.SUSPICIOUS_STEW));
        verify(cow).clearEffectsForNextStew();
        spent();
    }

    @Test
    void creativeSpendsNothing() {
        when(player.getGameMode()).thenReturn(GameMode.CREATIVE);
        holding(Material.BUCKET, 1);
        click(animal(Cow.class, "COW"), true);
        notSpent();
        verify(inventory, never()).setItemInMainHand(any());
        verify(inventory).addItem(item(Material.MILK_BUCKET));
    }

    // ============ Tijeras, tinte, cepillo, silla ============

    @Test
    void shearsShear() {
        holding(Material.SHEARS, 1);
        Sheep sheep = animal(Sheep.class, "SHEEP");
        when(sheep.readyToBeSheared()).thenReturn(true);
        click(sheep, true);
        verify(sheep).shear();
        verify(player).damageItemStack(EquipmentSlot.HAND, 1);

        forbidden = PlayerShearEntityEvent.class;
        Sheep fenced = animal(Sheep.class, "SHEEP");
        when(fenced.readyToBeSheared()).thenReturn(true);
        click(fenced, true);
        verify(fenced, never()).shear();
    }

    @Test
    void aShearedSheepCannotBeShearedAgain() {
        holding(Material.SHEARS, 1);
        Sheep sheep = animal(Sheep.class, "SHEEP");
        click(sheep, true);
        verify(sheep, never()).shear();
    }

    @Test
    void dyeColoursTheWool() {
        holding(Material.LIGHT_BLUE_DYE, 4);
        Sheep sheep = animal(Sheep.class, "SHEEP");
        when(sheep.getColor()).thenReturn(DyeColor.WHITE);
        click(sheep, true);
        verify(sheep).setColor(DyeColor.LIGHT_BLUE);
        spent();

        forbidden = SheepDyeWoolEvent.class;
        Sheep fenced = animal(Sheep.class, "SHEEP");
        click(fenced, true);
        verify(fenced, never()).setColor(any());
    }

    @Test
    void theSameDyeIsNotWasted() {
        holding(Material.RED_DYE, 4);
        Sheep sheep = animal(Sheep.class, "SHEEP");
        when(sheep.getColor()).thenReturn(DyeColor.RED);
        click(sheep, true);
        notSpent();
    }

    @Test
    void aSaddledPigKeepsItsModel() {
        holding(Material.SADDLE, 1);
        Pig pig = animal(Pig.class, "PIG");
        click(pig, true);
        verify(runtime, never()).release(pig);
        verify(pig).setSaddle(true);
        spent();
    }

    /** La del juego cae siempre al morir el cerdo y es la misma que se puso, con su nombre. */
    @Test
    void theSaddleIsNotLost() {
        holding(Material.SADDLE, 1);
        ItemStack named = mock(ItemStack.class);
        when(hand.asOne()).thenReturn(named);
        Pig pig = animal(Pig.class, "PIG");
        click(pig, true);
        InOrder order = inOrder(pig, pig.getEquipment());
        order.verify(pig).setSaddle(true);
        order.verify(pig.getEquipment()).setItem(EquipmentSlot.SADDLE, named);
        order.verify(pig.getEquipment()).setDropChance(EquipmentSlot.SADDLE, 2f);
    }

    private Pig saddled() {
        Pig pig = animal(Pig.class, "PIG");
        when(pig.hasSaddle()).thenReturn(true);
        ItemStack saddle = item(Material.SADDLE);
        when(pig.getEquipment().getItem(EquipmentSlot.SADDLE)).thenReturn(saddle);
        return pig;
    }

    @Test
    void aSaddledPigIsRidden() {
        holding(Material.CARROT_ON_A_STICK, 1);
        Pig pig = saddled();
        verify(click(pig, true)).setCancelled(true);
        verify(pig).addPassenger(player);
    }

    @Test
    void itIsNotRiddenWhenVanillaWouldNot() {
        holding(Material.AIR, 0);
        Pig bare = animal(Pig.class, "PIG");
        click(bare, true);
        verify(bare, never()).addPassenger(any());

        Pig busy = saddled();
        when(busy.getPassengers()).thenReturn(List.of(mock(Player.class)));
        click(busy, true);
        verify(busy, never()).addPassenger(any());

        holding(Material.CARROT, 2);
        Pig hungry = saddled();
        when(hungry.isBreedItem(hand)).thenReturn(true);
        when(hungry.canBreed()).thenReturn(true);
        click(hungry, true);
        verify(hungry, never()).addPassenger(any());
        verify(hungry).setLoveModeTicks(600);

        when(player.isSneaking()).thenReturn(true);
        holding(Material.AIR, 0);
        Pig sneaked = saddled();
        click(sneaked, true);
        verify(sneaked, never()).addPassenger(any());
    }

    @Test
    void shearsTakeTheSaddleOff() {
        holding(Material.SHEARS, 1);
        Pig pig = saddled();
        ItemStack named = mock(ItemStack.class);
        when(pig.getEquipment().getItem(EquipmentSlot.SADDLE)).thenReturn(named);
        click(pig, true);
        verify(pig).setSaddle(false);
        verify(world).dropItemNaturally(any(), eq(named));
        verify(player).damageItemStack(EquipmentSlot.HAND, 1);
        verify(pig, never()).addPassenger(any());

        forbidden = PlayerShearEntityEvent.class;
        Pig fenced = saddled();
        click(fenced, true);
        verify(fenced, never()).setSaddle(false);
    }

    @Test
    void whatVanillaDoesNotLeashIsNotLeashed() {
        holding(Material.LEAD, 2);
        for (LivingEntity animal : List.of(animal(Turtle.class, "TURTLE"), animal(Bat.class, "BAT"),
                animal(Panda.class, "PANDA"))) {
            click(animal, true);
            verify(animal, never()).setLeashHolder(any());
        }
        notSpent();
    }

    @Test
    void aSpectatorOnlyLooks() {
        when(player.getGameMode()).thenReturn(GameMode.SPECTATOR);
        holding(Material.SHEARS, 1);
        Sheep sheep = animal(Sheep.class, "SHEEP");
        when(sheep.readyToBeSheared()).thenReturn(true);
        click(sheep, true);
        verify(sheep, never()).shear();
    }

    @Test
    void aBrushGetsAScute() {
        holding(Material.BRUSH, 1);
        Armadillo armadillo = animal(Armadillo.class, "ARMADILLO");
        click(armadillo, true);
        verify(world).dropItemNaturally(any(), eq(item(Material.ARMADILLO_SCUTE)));
        verify(player).damageItemStack(EquipmentSlot.HAND, 16);
    }

    @Test
    void aFedDolphinLeadsToTreasure() {
        holding(Material.COD, 2);
        Dolphin dolphin = animal(Dolphin.class, "DOLPHIN");
        click(dolphin, true);
        verify(dolphin).setHasFish(true);
        spent();
    }

    // ============ Correa y etiqueta ============

    @Test
    void aLeadTiesIt() {
        holding(Material.LEAD, 2);
        Cow cow = animal(Cow.class, "COW");
        when(cow.setLeashHolder(player)).thenReturn(true);
        click(cow, true);
        verify(cow).setLeashHolder(player);
        spent();

        forbidden = PlayerLeashEntityEvent.class;
        Cow fenced = animal(Cow.class, "COW");
        click(fenced, true);
        verify(fenced, never()).setLeashHolder(any());
    }

    @Test
    void clickingAgainUnties() {
        holding(Material.AIR, 0);
        Cow cow = animal(Cow.class, "COW");
        when(cow.isLeashed()).thenReturn(true);
        when(cow.getLeashHolder()).thenReturn(player);
        click(cow, true);
        verify(cow).setLeashHolder(null);
        verify(world).dropItemNaturally(any(), eq(item(Material.LEAD)));
        assertTrue(called.get(0) instanceof PlayerUnleashEntityEvent);
    }

    @Test
    void someoneElsesLeadIsNotUntied() {
        holding(Material.AIR, 0);
        Cow cow = animal(Cow.class, "COW");
        when(cow.isLeashed()).thenReturn(true);
        when(cow.getLeashHolder()).thenReturn(mock(Player.class));
        click(cow, true);
        verify(cow, never()).setLeashHolder(any());
    }

    @Test
    void aNameTagNamesItAndItsModel() {
        holding(Material.NAME_TAG, 1);
        ItemMeta meta = mock(ItemMeta.class);
        when(hand.getItemMeta()).thenReturn(meta);
        Cow cow = animal(Cow.class, "COW");
        click(cow, true);
        notSpent();

        when(meta.displayName()).thenReturn(Component.text("Lola"));
        click(cow, true);
        verify(cow).customName(Component.text("Lola"));
        verify(cow).setRemoveWhenFarAway(false);
        models.verify(() -> ModelsIntegration.rename(cow, Component.text("Lola")));
        spent();

        forbidden = PlayerNameEntityEvent.class;
        Cow fenced = animal(Cow.class, "COW");
        click(fenced, true);
        verify(fenced, never()).customName(any());
    }

    // ============ Comida ============

    private Cow hungry(String yaml) {
        Cow cow = animal(Cow.class, yaml);
        when(cow.canBreed()).thenReturn(true);
        when(cow.isBreedItem(item(Material.WHEAT))).thenReturn(true);
        return cow;
    }

    @Test
    void itsFoodPutsItInLove() {
        holding(Material.WHEAT, 5);
        Cow cow = hungry("COW");
        click(cow, true);
        verify(cow).setLoveModeTicks(600);
        verify(cow).setBreedCause(player.getUniqueId());
        spent();

        forbidden = EntityEnterLoveModeEvent.class;
        Cow fenced = hungry("COW");
        click(fenced, true);
        verify(fenced, never()).setLoveModeTicks(anyInt());
    }

    @Test
    void aFedCowDoesNotEatTwice() {
        holding(Material.WHEAT, 5);
        Cow cow = hungry("COW");
        when(cow.isLoveMode()).thenReturn(true);
        click(cow, true);
        notSpent();
    }

    @Test
    void foodMakesACalfGrow() {
        holding(Material.WHEAT, 5);
        Cow calf = hungry("COW");
        when(calf.isAdult()).thenReturn(false);
        when(calf.getAge()).thenReturn(-24000);
        click(calf, true);
        verify(calf).setAge(-21600);
        verify(calf, never()).setLoveModeTicks(anyInt());
        spent();
    }

    @Test
    void ownFoodReplacesTheVanillaOne() {
        holding(Material.WHEAT, 5);
        Cow cow = hungry("COW\nfood: [APPLE]");
        click(cow, true);
        verify(cow, never()).setLoveModeTicks(anyInt());

        holding(Material.APPLE, 5);
        click(cow, true);
        verify(cow).setLoveModeTicks(600);
    }

    /** Sin FMM (o con el tope de modelos lleno) el animal se ve vanilla, pero come lo mismo. */
    @Test
    void ownFoodAlsoWorksWithoutAModel() {
        Cow cow = hungry("COW\nfood: [APPLE]");
        holding(Material.WHEAT, 5);
        verify(click(cow, false)).setCancelled(true);
        verify(cow, never()).setLoveModeTicks(anyInt());
        holding(Material.APPLE, 5);
        verify(click(cow, false)).setCancelled(true);
        verify(cow).setLoveModeTicks(600);
    }

    // ============ Cuándo no ============

    @Test
    void plainClicksAreLeftToTheGame() {
        holding(Material.BUCKET, 3);
        PlayerInteractEntityEvent event = click(animal(Cow.class, "COW"), false);
        notSpent();
        verify(event, never()).setCancelled(anyBoolean());
    }

    @Test
    void ranchedAnimalsAreLeftToRanching() {
        holding(Material.BUCKET, 3);
        Cow cow = animal(Cow.class, "COW");
        when(cow.getPersistentDataContainer().has(new NamespacedKey("rpgrollranching", "tracked"))).thenReturn(true);
        click(cow, true);
        notSpent();
    }

    @Test
    void hostilesAndStrangersAreIgnored() {
        holding(Material.NAME_TAG, 1);
        click(animal(org.bukkit.entity.Zombie.class, "ZOMBIE"), true);
        Cow stranger = animal(Cow.class, "COW");
        when(runtime.variantOf(stranger)).thenReturn(Optional.empty());
        click(stranger, true);
        assertEquals(List.of(), called);
    }

    /** Un plugin de terrenos que ya canceló el clic manda; y la mano secundaria repetiría cada acción. */
    @Test
    void aCancelledClickDoesNothing() throws Exception {
        EventHandler handler = ModelClicks.class.getMethod("onClick", PlayerInteractEntityEvent.class)
                .getAnnotation(EventHandler.class);
        assertEquals(EventPriority.HIGHEST, handler.priority());
        assertTrue(handler.ignoreCancelled());
    }

    @Test
    void offHandIsIgnored() {
        holding(Material.BUCKET, 3);
        slot = EquipmentSlot.OFF_HAND;
        click(animal(Cow.class, "COW"), true);
        notSpent();
    }

    // ============ Originales ============

    /** Da igual que el clic llegue por el modelo o por la criatura que lo lleva. */
    @Test
    void anOriginalIsNotItsBase() {
        for (Material held : List.of(Material.BUCKET, Material.WHEAT, Material.SADDLE, Material.SHEARS)) {
            for (boolean onModel : new boolean[] {true, false}) {
                holding(held, 3);
                Cow deer = animal(Cow.class, "COW\noriginal: true");
                when(deer.isBreedItem(hand)).thenReturn(true);
                PlayerInteractEntityEvent event = click(deer, onModel);
                notSpent();
                verify(event).setCancelled(true);
                verify(deer, never()).setPersistent(true);
            }
        }
        assertEquals(List.of(), called);
    }

    @Test
    void anOriginalCanBeLeashedAndStays() {
        for (boolean onModel : new boolean[] {true, false}) {
            holding(Material.LEAD, 3);
            Cow deer = animal(Cow.class, "COW\noriginal: true");
            when(deer.setLeashHolder(player)).then(call -> {
                when(deer.isLeashed()).thenReturn(true);
                return true;
            });
            PlayerInteractEntityEvent event = click(deer, onModel);
            verify(deer).setPersistent(true);
            verify(event).setCancelled(true);
        }
    }

    /** También con la última etiqueta: al gastarla, la mano queda vacía. */
    @Test
    void anOriginalCanBeNamedAndStays() {
        holding(Material.NAME_TAG, 1);
        doAnswer(call -> when(hand.getType()).thenReturn(Material.AIR)).when(hand).setAmount(0);
        org.bukkit.inventory.meta.ItemMeta meta = mock(org.bukkit.inventory.meta.ItemMeta.class);
        net.kyori.adventure.text.Component bambi = net.kyori.adventure.text.Component.text("Bambi");
        when(meta.displayName()).thenReturn(bambi);
        when(hand.getItemMeta()).thenReturn(meta);
        Cow deer = animal(Cow.class, "COW\noriginal: true");
        doAnswer(call -> {
            when(deer.customName()).thenReturn(bambi);
            return null;
        }).when(deer).customName(bambi);
        click(deer, true);
        verify(deer, org.mockito.Mockito.atLeastOnce()).customName(bambi);
        verify(deer).setPersistent(true);
    }

    /** Si un plugin de terrenos no deja atarla, no se queda en el mundo. */
    @Test
    void aForbiddenLeashDoesNotKeepIt() {
        forbidden = org.bukkit.event.entity.PlayerLeashEntityEvent.class;
        holding(Material.LEAD, 3);
        Cow deer = animal(Cow.class, "COW\noriginal: true");
        click(deer, true);
        verify(deer, never()).setPersistent(true);
    }
}
