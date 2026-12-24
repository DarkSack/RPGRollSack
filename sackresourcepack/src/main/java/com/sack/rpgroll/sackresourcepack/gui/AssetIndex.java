package com.sack.rpgroll.sackresourcepack.gui;

import org.bukkit.NamespacedKey;

import java.io.File;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipFile;

/**
 * Los assets del pack construido, leídos del índice del ZIP: con decenas de miles de archivos, recorrer {@code
 * build/merged/} congelaba el servidor, y a mitad de un build esa carpeta está a medias.
 */
final class AssetIndex {

    enum Type {
        ALL, ITEMS, MODELS, TEXTURES, SOUNDS, FONT, LANG, PARTICLES, OTHER
    }

    /** @param path ruta dentro de {@code assets/} */
    record Entry(String path, Type type, long size) {

        String fileName() {
            return path.substring(path.lastIndexOf('/') + 1);
        }

        /** El {@code item_model} que define este archivo ({@code <ns>/items/<ruta>.json}), o null. */
        NamespacedKey itemModel() {
            if (type != Type.ITEMS || !path.endsWith(".json")) {
                return null;
            }
            String[] parts = path.split("/", 3);
            return NamespacedKey.fromString(parts[0] + ":" + parts[2].substring(0, parts[2].length() - ".json".length()));
        }
    }

    private static final String ROOT = "assets/";

    private AssetIndex() {
    }

    /** Por ruta. Vacío si todavía no hay ZIP. */
    static List<Entry> read(File zip) {
        try (ZipFile file = new ZipFile(zip)) {
            return file.stream()
                    .filter(entry -> !entry.isDirectory() && entry.getName().startsWith(ROOT))
                    .map(entry -> entry(entry.getName().substring(ROOT.length()), entry.getSize()))
                    .sorted(Comparator.comparing(Entry::path, String.CASE_INSENSITIVE_ORDER))
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** El tipo es la carpeta que va tras el namespace: {@code ns/textures/models/armor/x.png} es una textura. */
    private static Entry entry(String path, long size) {
        String[] parts = path.split("/", 3);
        Type type = switch (parts.length < 2 ? "" : parts[1]) {
            case "items" -> Type.ITEMS;
            case "models" -> Type.MODELS;
            case "textures" -> Type.TEXTURES;
            case "sounds", "sounds.json" -> Type.SOUNDS;
            case "font" -> Type.FONT;
            case "lang" -> Type.LANG;
            case "particles" -> Type.PARTICLES;
            default -> Type.OTHER;
        };
        return new Entry(path, type, size);
    }
}
