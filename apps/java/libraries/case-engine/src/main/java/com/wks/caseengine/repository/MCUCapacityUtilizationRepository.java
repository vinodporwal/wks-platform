package com.wks.caseengine.repository;

import com.wks.caseengine.entity.MCUCapacityUtilization;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;
import java.util.Optional;

@Repository
public interface MCUCapacityUtilizationRepository
        extends JpaRepository<MCUCapacityUtilization, UUID> {

    List<MCUCapacityUtilization> findByAopYearAndSiteId(String aopYear, UUID siteFkId);

    Optional<MCUCapacityUtilization> findByPlantIdAndSiteIdAndAopYear(UUID plantId, UUID siteId, String aopYear);
}
