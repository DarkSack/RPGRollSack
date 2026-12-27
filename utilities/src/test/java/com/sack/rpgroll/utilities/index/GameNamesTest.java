package com.sack.rpgroll.utilities.index;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GameNamesTest {
    private static final Gson GSON = new Gson();
    @TempDir Path dir;
    private HttpServer server;
    private String url;
    private final Map<String, byte[]> files = new HashMap<>();
    private final List<String> asked = Collections.synchronizedList(new ArrayList<>());
    private final List<String> logged = Collections.synchronizedList(new ArrayList<>());

    @BeforeEach void serve() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", e -> {
            asked.add(e.getRequestURI().getPath());
            byte[] body = files.get(e.getRequestURI().getPath());
            e.sendResponseHeaders(body == null ? 404 : 200, body == null ? -1 : body.length);
            if (body != null) e.getResponseBody().write(body);
            e.close();
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
        String es = asset(Map.of("item.minecraft.iron_ingot", "Lingote de hierro", "block.minecraft.stone", "Piedra", "gui.done", "Hecho"));
        String pt = asset(Map.of("item.minecraft.iron_ingot", "Barra de ferro"));
        String index = put("/index.json", Map.of("objects", Map.of("minecraft/lang/es_es.json", Map.of("hash", es),
                "minecraft/lang/pt_br.json", Map.of("hash", pt))));
        String version = put("/26.1.2.json", Map.of("assetIndex", Map.of("url", url + "/index.json", "sha1", index)));
        put("/manifest.json", Map.of("versions", List.of(Map.of("id", "26.1.1", "url", url + "/no", "sha1", ""),
                Map.of("id", "26.1.2", "url", url + "/26.1.2.json", "sha1", version))));
    }

    @AfterEach void stop() { server.stop(0); }

    private static String sha1(byte[] b) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(b)); }

    private String put(String path, Object json) throws Exception {
        byte[] b = GSON.toJson(json).getBytes(StandardCharsets.UTF_8);
        files.put(path, b);
        return sha1(b);
    }

    private String asset(Object json) throws Exception {
        byte[] b = GSON.toJson(json).getBytes(StandardCharsets.UTF_8);
        files.put("/" + sha1(b).substring(0, 2) + "/" + sha1(b), b);
        return sha1(b);
    }

    private GameNames names() { return new GameNames(url + "/manifest.json", url, logged::add); }

    private GameNames loaded(boolean download) {
        GameNames n = names();
        n.load(dir, "26.1.2", download).join();
        return n;
    }

    private static ItemStack iron(String named) {
        ItemStack s = mock(ItemStack.class);
        when(s.getType()).thenReturn(Material.IRON_INGOT);
        when(s.translationKey()).thenReturn("item.minecraft.iron_ingot");
        ItemMeta m = mock(ItemMeta.class);
        when(m.hasDisplayName()).thenReturn(named != null);
        when(m.displayName()).thenReturn(named == null ? null : Component.text(named));
        when(s.getItemMeta()).thenReturn(m);
        return s;
    }

    @Test void theNameInTheLanguageOfWhoSearches() {
        GameNames n = loaded(true);
        for (Locale who : List.of(Locale.of("es", "MX"), Locale.of("es", "ES"), Locale.of("es"))) {
            assertTrue(n.text(iron(null), who).startsWith("Lingote de hierro "), who.toString());
        }
        assertTrue(n.text(iron(null), Locale.of("pt", "BR")).startsWith("Barra de ferro "));
        assertFalse(n.text(iron(null), Locale.ENGLISH).contains("hierro"));
        assertTrue(n.text(iron(null), Locale.ENGLISH).contains("iron_ingot"));
        String renamed = n.text(iron("Tesoro"), Locale.of("es", "MX"));
        assertTrue(renamed.startsWith("Tesoro ") && renamed.contains("Lingote de hierro"), renamed);
        assertEquals(List.of(), logged);
    }

    @Test void itIsAskedForOnlyOnceAndKeepsOnlyWhatIsNeeded() throws Exception {
        loaded(true);
        assertEquals(5, asked.size());
        asked.clear();
        assertTrue(loaded(true).text(iron(null), Locale.of("es")).contains("Lingote de hierro"));
        assertTrue(loaded(false).text(iron(null), Locale.of("es")).contains("Lingote de hierro"), "ya guardado, vale también sin bajar");
        assertEquals(List.of(), asked);
        String all = "";
        try (var saved = Files.list(dir)) {
            for (Path p : saved.toList()) all += Files.readString(p);
        }
        assertTrue(all.contains("Piedra"));
        assertFalse(all.contains("Hecho"));
    }

    @Test void withoutThemItIsTheEnglishOne() throws Exception {
        assertEquals("", english(false));
        assertEquals(List.of(), asked);
        assertEquals(List.of(), logged, "apagado no es un fallo");
        files.replaceAll((path, b) -> path.length() > 40 ? "{\"item.minecraft.iron_ingot\":\"Falso\"}".getBytes(StandardCharsets.UTF_8) : b);
        assertEquals("", english(true), "un archivo que no es el que dice Mojang no se usa");
        assertEquals(1, logged.size());
        try (var saved = Files.list(dir)) {
            assertEquals(0, saved.count());
        }
        server.stop(0);
        assertEquals("", english(true));
        assertEquals(2, logged.size());
    }

    /** Lo que se guardó a medias o se tocó a mano se vuelve a bajar. */
    @Test void aBrokenFileIsAskedForAgain() throws Exception {
        loaded(true);
        try (var saved = Files.list(dir)) {
            for (Path p : saved.toList()) Files.writeString(p, "{");
        }
        assertTrue(loaded(true).text(iron(null), Locale.of("es")).contains("Lingote de hierro"));
    }

    private String english(boolean download) {
        String s = loaded(download).text(iron(null), Locale.of("es"));
        assertTrue(s.contains("iron_ingot"));
        return s.contains("Lingote") || s.contains("Falso") ? s : "";
    }
}
