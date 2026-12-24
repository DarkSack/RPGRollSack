package com.sack.rpgroll.combat.weapon;

import com.sack.rpgroll.combat.model.Guard;
import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.util.ComponentUtils;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.BlocksAttacks;
import io.papermc.paper.datacomponent.item.SwingAnimation;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemType;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Crea las armas propias de Combat. */
@SuppressWarnings("UnstableApiUsage")
public final class WeaponItems {

    /** El de los modelos que viajan en el jar (tools/combat/armas.py). */
    public static final String NAMESPACE = "rpgroll_combat";

    /** Lo que ya tiene un jugador con la mano vacía: los modificadores suman sobre esto. */
    private static final double BASE_DAMAGE = 1;
    private static final double BASE_SPEED = 4;

    private final WeaponResolver resolver;
    private final LangManager lang;
    private final BooleanSupplier guardEnabled;
    private final boolean packServed;

    /**
     * @param guardEnabled si la guardia está activada en {@code defense.yml}
     * @param packServed   si SackResourcePack sirve los modelos del jar; si no, las armas se ven como su material
     */
    public WeaponItems(WeaponResolver resolver, LangManager lang, BooleanSupplier guardEnabled, boolean packServed) {
        this.resolver = resolver;
        this.lang = lang;
        this.guardEnabled = guardEnabled;
        this.packServed = packServed;
    }

    /** @throws IllegalArgumentException si el arma solo reconoce ítems de otros */
    public ItemStack create(Weapon weapon) {
        WeaponDef.Item def = weapon.def().item();
        if (def == null) {
            throw new IllegalArgumentException("el arma " + weapon.def().id() + " no tiene ítem propio");
        }
        return dress(ItemStack.of(def.material()), weapon);
    }

    /** Da {@code amount} armas; las que no quepan caen a sus pies. */
    public void give(Player player, Weapon weapon, int amount) {
        for (int i = 0; i < amount; i++) {
            player.getInventory().addItem(create(weapon)).values()
                    .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        }
    }

    /** El arma {@code base} hecha {@code weapon}: conserva los encantamientos, el desgaste y el nombre que le pusieron. */
    public ItemStack upgrade(ItemStack base, Weapon weapon) {
        // asOne: la mesa gasta una y devolvería la pila entera.
        return dress(base.asOne().withType(weapon.def().item().material()), weapon);
    }

    private ItemStack dress(ItemStack item, Weapon weapon) {

        WeaponDef.Item def = weapon.def().item();
        item.editMeta(meta -> {
            meta.itemName(ComponentUtils.parse(weapon.def().displayName()));
            meta.getPersistentDataContainer().set(resolver.mark(), PersistentDataType.STRING, weapon.def().id());
            meta.removeAttributeModifier(Attribute.ATTACK_DAMAGE);
            meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
            // Con las claves vanilla el tooltip enseña el total y no «+6».
            meta.addAttributeModifier(Attribute.ATTACK_DAMAGE,
                    modifier("base_attack_damage", def.damage() - BASE_DAMAGE));
            meta.addAttributeModifier(Attribute.ATTACK_SPEED,
                    modifier("base_attack_speed", def.speed() - BASE_SPEED));
            meta.lore(lore(weapon));
        });

        Moveset.Swing swing = weapon.family().swing();
        if (swing != null && SwingComponent.type() != null) {
            item.setData(SwingComponent.type(), SwingAnimation.swingAnimation()
                    .type(SwingAnimation.Animation.valueOf(swing.type().toUpperCase(Locale.ROOT)))
                    .duration(swing.duration()));
        }
        // Una pepita de hierro hecha chakram no se apila: cada una lleva su propio vuelo y recarga.
        item.setData(DataComponentTypes.MAX_STACK_SIZE, 1);
        model(item, weapon);
        guard(item, weapon);
        return item;
    }

    /**
     * Pone al día la guardia y el modelo de un arma propia hecha antes (otra versión, otra config, sin el pack).
     *
     * @return si la cambió
     */
    public boolean sync(ItemStack item) {
        if (item == null || item.isEmpty() || !resolver.isOwn(item)) {
            return false;
        }
        Weapon weapon = resolver.find(item).orElse(null);
        if (weapon == null || weapon.def().item() == null) {
            return false;
        }
        BlocksAttacks before = item.getData(DataComponentTypes.BLOCKS_ATTACKS);
        Key look = item.getData(DataComponentTypes.ITEM_MODEL);
        model(item, weapon);
        guard(item, weapon);
        return !Objects.equals(before, item.getData(DataComponentTypes.BLOCKS_ATTACKS))
                || !Objects.equals(look, item.getData(DataComponentTypes.ITEM_MODEL));
    }

    /** Solo cambia el aspecto del material y los nuestros: otro plugin pudo ponerle el suyo. */
    private void model(ItemStack item, Weapon weapon) {
        Key now = item.getData(DataComponentTypes.ITEM_MODEL);
        if (now != null && !now.namespace().equals(NAMESPACE) && !now.equals(item.getType().getKey())) {
            return;
        }
        Key model = shown(weapon.def().item().model(), packServed);
        if (model == null) {
            item.resetData(DataComponentTypes.ITEM_MODEL);
        } else {
            item.setData(DataComponentTypes.ITEM_MODEL, model);
        }
    }

    /** El modelo que se puede enseñar, o null: uno nuestro sin el pack sería un cubo morado. */
    static Key shown(String model, boolean packServed) {
        Key key = model == null ? null : NamespacedKey.fromString(model);
        return key == null || key.namespace().equals(NAMESPACE) && !packServed ? null : key;
    }

    /**
     * Con guardia, el clic derecho levanta el ítem. Un escudo para como siempre; un arma lleva el componente sin
     * reducciones, así vanilla no para nada y la parte que para la pone Combat.
     */
    private void guard(ItemStack item, Weapon weapon) {

        Guard guard = guardEnabled.getAsBoolean() ? weapon.family().guard() : null;
        ItemType type = item.getType().asItemType();
        BlocksAttacks shield = type == null ? null : type.getDefaultData(DataComponentTypes.BLOCKS_ATTACKS);
        if (guard == null) {
            item.resetData(DataComponentTypes.BLOCKS_ATTACKS);
            return;
        }
        BlocksAttacks.Builder builder = BlocksAttacks.blocksAttacks()
                .blockDelaySeconds(guard.raiseTicks() / 20f)
                .disableCooldownScale((float) guard.axeDisable());
        if (shield != null) {
            builder.damageReductions(shield.damageReductions()).itemDamage(shield.itemDamage());
            if (shield.bypassedBy() != null) {
                builder.bypassedBy(shield.bypassedBy());
            }
            if (shield.blockSound() != null) {
                builder.blockSound(shield.blockSound());
            }
            if (shield.disableSound() != null) {
                builder.disableSound(shield.disableSound());
            }
        } else {
            builder.damageReductions(List.of());
        }
        item.setData(DataComponentTypes.BLOCKS_ATTACKS, builder.build());
    }

    private List<Component> lore(Weapon weapon) {
        List<Component> lore = new ArrayList<>();
        weapon.def().item().lore().forEach(line -> lore.add(plain(ComponentUtils.parse(line))));
        lore.add(plain(lang.component("item.family", "family", weapon.family().displayName())));
        if (weapon.family().twoHanded()) {
            lore.add(plain(lang.component("item.two_handed")));
        }
        return lore;
    }

    private static Component plain(Component line) {
        return line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static AttributeModifier modifier(String key, double amount) {
        return new AttributeModifier(NamespacedKey.minecraft(key), amount, AttributeModifier.Operation.ADD_NUMBER,
                EquipmentSlotGroup.MAINHAND);
    }
}
