package com.sack.rpgroll.utilities.journal;

/** Decide qué hacer con una operación que quedó pendiente (p. ej. tras una caída). */
public interface JournalHandler {
    enum Outcome { APPLY, REVERT, RETRY_LATER }

    String kind();

    /** Corre en el hilo principal y puede mirar el mundo. {@code RETRY_LATER} si el mundo del payload no está cargado. */
    Outcome reconcile(JournalEntry e);
}
