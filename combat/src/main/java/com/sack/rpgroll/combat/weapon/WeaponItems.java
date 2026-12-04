package com.sack.rpgroll.combat.weapon;

import com.sack.rpgroll.combat.model.Moveset;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.util.ComponentUtils;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.SwingAnimation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Crea las armas propias de Combat. */
@SuppressWarnings("UnstableApiUsage")
public final class WeaponItems {

    /** Lo que ya tiene un jugador con la mano vacía: los modificadores suman sobre esto. */
    private static final double BASE_DAMAGE = 1;
    private static final double BASE_SPEED = 4;

    private final WeaponResolver resolver;
    private final LangManager lang;

    public WeaponItems(WeaponResolver resolver, LangManager lang) {
        this.resolver = resolver;
        this.lang = lang;
    }

    /** @throws IllegalArgumentException si el arma solo reconoce ítems de otros */
    public ItemStack create(Weapon weapon) {

        WeaponDef.Item def = weapon.def().item();
        if (def == null) {
            throw new IllegalArgumentException("el arma " + weapon.def().id() + " no tiene ítem propio");
        }

        ItemStack item = ItemStack.of(def.material());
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
            if (def.model() != null) {
                meta.setItemModel(NamespacedKey.fromString(def.model()));
            }
        });

        Moveset.Swing swing = weapon.family().swing();
        if (swing != null) {
            item.setData(DataComponentTypes.SWING_ANIMATION, SwingAnimation.swingAnimation()
                    .type(SwingAnimation.Animation.valueOf(swing.type().toUpperCase(Locale.ROOT)))
                    .duration(swing.duration()));
        }
        return item;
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
