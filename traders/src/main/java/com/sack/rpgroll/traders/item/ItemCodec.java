package com.sack.rpgroll.traders.item;

import org.bukkit.inventory.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.function.Function;

/** Pilas a bytes para el diario y el buzón: cada pila en Base64, una por línea. */
public final class ItemCodec {

    private final Function<ItemStack, byte[]> serialize;
    private final Function<byte[], ItemStack> deserialize;

    public ItemCodec() {
        this(ItemStack::serializeAsBytes, ItemStack::deserializeBytes);
    }

    public ItemCodec(Function<ItemStack, byte[]> serialize, Function<byte[], ItemStack> deserialize) {
        this.serialize = serialize;
        this.deserialize = deserialize;
    }

    public byte[] encode(List<ItemStack> stacks) {
        StringBuilder sb = new StringBuilder();
        for (ItemStack s : stacks) {
            if (!sb.isEmpty()) {
                sb.append('\n');
            }
            sb.append(Base64.getEncoder().encodeToString(serialize.apply(s)));
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public List<ItemStack> decode(byte[] bytes) {
        List<ItemStack> out = new ArrayList<>();
        if (bytes == null || bytes.length == 0) {
            return out;
        }
        for (String line : new String(bytes, StandardCharsets.UTF_8).split("\n")) {
            if (!line.isBlank()) {
                out.add(deserialize.apply(Base64.getDecoder().decode(line)));
            }
        }
        return out;
    }
}
