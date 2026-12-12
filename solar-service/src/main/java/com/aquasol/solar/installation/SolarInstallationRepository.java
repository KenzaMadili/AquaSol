package com.aquasol.solar.installation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Collection;

public interface SolarInstallationRepository extends JpaRepository<SolarInstallation, String> {
    List<SolarInstallation> findAllByOrderByFirstSeenAtAscInstallationIdAsc();
    List<SolarInstallation> findByFarmIdInOrderByFirstSeenAtAscInstallationIdAsc(Collection<Long> farmIds);
}
