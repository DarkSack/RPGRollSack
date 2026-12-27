package com.sack.rpgroll.utilities.index;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Los nombres del juego en español y portugués, bajados una vez de Mojang para la versión del servidor: el servidor solo
 * trae los ingleses.
 */
public final class GameNames {
    private static final Gson GSON = new Gson();
    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    /** El archivo del juego de cada idioma del jugador. */
    private static final Map<String, String> FILES = Map.of("es", "es_es", "pt", "pt_br");

    private final String manifest;
    private final String resources;
    private final Consumer<String> log;
    private volatile Map<String, Map<String, String>> names = Map.of();

    public GameNames(Consumer<String> log) {
        this("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json", "https://resources.download.minecraft.net", log);
    }

    GameNames(String manifest, String resources, Consumer<String> log) {
        this.manifest = manifest;
        this.resources = resources;
        this.log = log;
    }

    /** Por lo que se encuentra: el puesto en el yunque, el que le dio un plugin, el de su idioma, el inglés y el id. */
    public String text(ItemStack s, Locale who) {
        StringBuilder out = new StringBuilder();
        ItemMeta meta = s.getItemMeta();
        if (meta != null && meta.hasDisplayName()) out.append(plain(meta.displayName())).append(' ');
        if (meta != null && meta.hasItemName()) out.append(plain(meta.itemName())).append(' ');
        String local = names.getOrDefault(who.getLanguage(), Map.of()).get(s.translationKey());
        if (local != null) out.append(local).append(' ');
        return out.append(plain(Component.translatable(s.translationKey()))).append(' ').append(s.getType().name().toLowerCase(Locale.ROOT)).toString();
    }

    private static String plain(Component c) {
        return PlainTextComponentSerializer.plainText().serialize(c);
    }

    /** Lee los guardados y, si faltan y se puede, los baja. No para a nadie: hasta que acabe se busca en inglés. */
    public CompletableFuture<Void> load(Path folder, String version, boolean download) {
        return CompletableFuture.runAsync(() -> {
            plain(Component.translatable("item.minecraft.iron_ingot")); // el primero prepara el traductor: decenas de ms, mejor aquí
            Map<String, Map<String, String>> all = new HashMap<>();
            FILES.forEach((lang, file) -> {
                Map<String, String> saved = read(folder.resolve(name(version, file)));
                if (saved != null) all.put(lang, saved);
            });
            names = Map.copyOf(all);
            if (!download || all.size() == FILES.size()) return;
            try {
                names = Map.copyOf(download(folder, version));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException | RuntimeException e) {
                log.accept("No se pudieron bajar de Mojang los nombres en español y portugués (" + e + "): se busca por el nombre en inglés y"
                        + " se reintenta en el próximo arranque.");
            }
        });
    }

    private static String name(String version, String file) {
        return version + "-" + file + ".json";
    }

    private static Map<String, String> read(Path file) {
        if (!Files.isRegularFile(file)) return null;
        try {
            return strings(GSON.fromJson(Files.readString(file), JsonObject.class));
        } catch (IOException | JsonParseException | IllegalStateException | NullPointerException broken) {
            return null; // se vuelve a bajar
        }
    }

    /** Solo los de bloques y objetos. */
    private static Map<String, String> strings(JsonObject json) {
        Map<String, String> out = new HashMap<>();
        for (Map.Entry<String, JsonElement> e : json.entrySet()) {
            if (e.getKey().startsWith("block.") || e.getKey().startsWith("item.")) out.put(e.getKey(), e.getValue().getAsString());
        }
        return out;
    }

    private Map<String, Map<String, String>> download(Path folder, String version) throws IOException, InterruptedException {
        try (HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()) {
            JsonObject release = null;
            for (JsonElement v : GSON.fromJson(text(get(http, manifest, null)), JsonObject.class).getAsJsonArray("versions")) {
                if (v.getAsJsonObject().get("id").getAsString().equals(version)) release = v.getAsJsonObject();
            }
            if (release == null) throw new IOException("Mojang no conoce la versión " + version);
            JsonObject assets = json(http, release).getAsJsonObject("assetIndex");
            JsonObject objects = json(http, assets).getAsJsonObject("objects");
            Map<String, Map<String, String>> out = new HashMap<>();
            for (Map.Entry<String, String> e : FILES.entrySet()) {
                String hash = objects.getAsJsonObject("minecraft/lang/" + e.getValue() + ".json").get("hash").getAsString();
                byte[] body = get(http, resources + "/" + hash.substring(0, 2) + "/" + hash, hash);
                out.put(e.getKey(), strings(GSON.fromJson(text(body), JsonObject.class)));
            }
            Files.createDirectories(folder);
            for (Map.Entry<String, String> e : FILES.entrySet()) {
                Path temp = folder.resolve(name(version, e.getValue()) + ".tmp");
                Files.writeString(temp, GSON.toJson(out.get(e.getKey())));
                Files.move(temp, folder.resolve(name(version, e.getValue())), StandardCopyOption.REPLACE_EXISTING);
            }
            return out;
        }
    }

    private static JsonObject json(HttpClient http, JsonObject link) throws IOException, InterruptedException {
        return GSON.fromJson(text(get(http, link.get("url").getAsString(), link.get("sha1").getAsString())), JsonObject.class);
    }

    private static String text(byte[] b) {
        return new String(b, StandardCharsets.UTF_8);
    }

    /** @param sha1 el que tiene que tener, o null */
    private static byte[] get(HttpClient http, String url, String sha1) throws IOException, InterruptedException {
        HttpResponse<byte[]> r = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(TIMEOUT).build(), HttpResponse.BodyHandlers.ofByteArray());
        if (r.statusCode() != 200) throw new IOException("respuesta " + r.statusCode() + " de " + url);
        try {
            if (sha1 != null && !HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(r.body())).equals(sha1)) {
                throw new IOException("no coincide el sha1 de " + url);
            }
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        return r.body();
    }
}
