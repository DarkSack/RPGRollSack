package com.sack.rpgroll.utilities.journal;

import com.google.gson.Gson;
import com.sack.rpgroll.utilities.device.BlockPos;

import java.util.UUID;

/** Payload del diario para romper un dispositivo. */
public record BreakPayload(UUID deviceId, BlockPos pos, String type, UUID owner) {
    private static final Gson GSON = new Gson();

    public String toJson() {
        return GSON.toJson(this);
    }

    public static BreakPayload fromJson(String json) {
        return GSON.fromJson(json, BreakPayload.class);
    }
}
