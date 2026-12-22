package com.sack.rpgroll.cooking.model;

/** Calor que hay bajo una estación o que pide una receta, de menos a más. */
public enum Heat {
    NONE, LOW, MEDIUM, HIGH;

    public boolean reaches(Heat wanted) {
        return compareTo(wanted) >= 0;
    }
}
