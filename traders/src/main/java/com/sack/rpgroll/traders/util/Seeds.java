package com.sack.rpgroll.traders.util;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Un número que parece al azar pero es siempre el mismo para el mismo texto, también tras reiniciar. */
public final class Seeds {

    private Seeds() {
    }

    public static long of(String text) {
        try {
            return ByteBuffer.wrap(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)))
                    .getLong();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // todo Java trae SHA-256
        }
    }
}
