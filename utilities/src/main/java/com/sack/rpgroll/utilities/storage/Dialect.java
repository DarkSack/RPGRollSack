package com.sack.rpgroll.utilities.storage;

/** Base de datos soportada. Solo cambian los tipos de las tablas y el «insertar si no existe». */
public enum Dialect {
    SQLITE("TEXT", "INSERT OR IGNORE", "INTEGER PRIMARY KEY AUTOINCREMENT", "BLOB"),
    // MEDIUMBLOB: el BLOB de MySQL se queda en 64 KB y una pila con mucho NBT no cabe.
    MYSQL("VARCHAR(64)", "INSERT IGNORE", "BIGINT PRIMARY KEY AUTO_INCREMENT", "MEDIUMBLOB");

    private final String shortText;
    private final String insertIgnore;
    private final String autoId;
    private final String blob;

    Dialect(String shortText, String insertIgnore, String autoId, String blob) {
        this.autoId = autoId;
        this.blob = blob;
        this.shortText = shortText;
        this.insertIgnore = insertIgnore;
    }

    /** Tipo de columna para textos que van en claves e índices (MySQL no indexa TEXT sin largo). */
    public String shortText() {
        return shortText;
    }

    public String insertIgnore() {
        return insertIgnore;
    }

    /** Columna numérica de clave primaria que se autonumera. */
    public String autoId() {
        return autoId;
    }

    /** Columna binaria para una pila serializada. */
    public String blob() {
        return blob;
    }
}
