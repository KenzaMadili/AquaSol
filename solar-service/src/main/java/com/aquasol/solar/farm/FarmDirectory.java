package com.aquasol.solar.farm;

import java.util.List;

/** Resolves the authenticated caller's farms through Farm Service. */
public interface FarmDirectory {
    List<Long> farmIdsOf(String authorization);
}
