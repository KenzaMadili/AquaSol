package com.aquasol.notification.farm;

import java.util.List;

/**
 * Donne les exploitations de l utilisateur connecte. Interface pour pouvoir la remplacer dans les tests
 * sans dependre du Farm Service (le Notification Service ne lit jamais la base du Farm Service).
 */
public interface FarmDirectory {

    /**
     * @param authorization l en-tete Authorization de l appelant ("Bearer ..."), transmis tel quel
     * @throws FarmServiceException si le Farm Service est injoignable ou repond en erreur
     */
    List<Long> farmIdsOf(String authorization);
}
