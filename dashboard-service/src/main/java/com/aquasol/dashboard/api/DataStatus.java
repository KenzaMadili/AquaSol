package com.aquasol.dashboard.api;

/** Etat d une section du tableau de bord : jamais de valeur inventee quand une donnee manque. */
public enum DataStatus {
    /** Donnee recue et recente. */
    AVAILABLE,
    /** Donnee recue mais plus ancienne que le seuil de fraicheur : a afficher avec sa date (asOf). */
    STALE,
    /** Une partie de la section est disponible, mais au moins un indicateur n'a pas pu etre charge. */
    PARTIAL,
    /** Le service repond mais n a encore aucune donnee. */
    NO_DATA,
    /** Service en panne, trop lent, absent ou non configure. */
    UNAVAILABLE
}
