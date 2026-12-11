package com.wks.caseengine.cpp.serviceimpl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.wks.caseengine.cpp.service.CPPCarryForwardService;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.repository.PlantsRepository;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class CPPCarryForwardServiceImpl implements CPPCarryForwardService {

    @Autowired
    private PlantsRepository plantsRepository;

    @Autowired
    @Qualifier("db1JdbcTemplate")
    private JdbcTemplate db1JdbcTemplate;

    @Override
    public boolean ensureYearData(List<UUID> cppPlantIds, String aopYear) {
        List<Plants> plants = resolveCppPlants(cppPlantIds, aopYear);
        if (plants.isEmpty()) {
            return false;
        }

        boolean anySuccess = false;
        for (Plants plant : plants) {
            try {
                // SP ends with a summary SELECT, so consume its result set.
                List<Map<String, Object>> summary = db1JdbcTemplate.queryForList(
                        "EXEC dbo.CPP_CarryForwardNormsData " +
                        "@VerticalId = ?, @SiteId = ?, @AOPYear = ?",
                        plant.getVerticalFKId(),
                        plant.getSiteFkId(),
                        aopYear);
                log.info("Carry-forward summary for site={}, vertical={}, aopYear={}: {}",
                        plant.getSiteFkId(), plant.getVerticalFKId(), aopYear, summary);
                anySuccess = true;
            } catch (Exception e) {
                // SP throws when no CPP plants/headers/source data exist —
                // never break the GET because of carry-forward.
                log.warn("Carry-forward failed for site={}, vertical={}, aopYear={}: {}",
                        plant.getSiteFkId(), plant.getVerticalFKId(), aopYear, e.getMessage());
            }
        }

        return anySuccess;
    }

    @Override
    public boolean ensureHeatRateYearData(UUID siteId, UUID verticalId, String aopYear) {
        if (siteId == null || verticalId == null || aopYear == null || aopYear.isBlank()) {
            return false;
        }

        try {
            // Heat-rate carry-forward for GT/STG/HRSG/AUXBOILER/CCPP assets.
            // SP ends with a summary SELECT, so consume its result set.
            List<Map<String, Object>> summary = db1JdbcTemplate.queryForList(
                    "EXEC dbo.CPP_CarryForwardHeatRateData " +
                    "@VerticalId = ?, @SiteId = ?, @AOPYear = ?",
                    verticalId,
                    siteId,
                    aopYear);
            log.info("Heat-rate carry-forward summary for site={}, vertical={}, aopYear={}: {}",
                    siteId, verticalId, aopYear, summary);
            return true;
        } catch (Exception e) {
            // SP throws when no CPP plants/assets/source data exist —
            // never break the GET because of carry-forward.
            log.warn("Heat-rate carry-forward failed for site={}, vertical={}, aopYear={}: {}",
                    siteId, verticalId, aopYear, e.getMessage());
            return false;
        }
    }

    @Override
    public boolean ensureProcessDemandYearData(UUID siteId, UUID verticalId, String aopYear) {
        if (siteId == null || verticalId == null || aopYear == null || aopYear.isBlank()) {
            return false;
        }

        try {
            // Process-demand carry-forward for all CPP plants under the
            // site/vertical. SP ends with a summary SELECT, so consume
            // its result set.
            List<Map<String, Object>> summary = db1JdbcTemplate.queryForList(
                    "EXEC dbo.CPP_CarryForwardProcessDemand " +
                    "@VerticalId = ?, @SiteId = ?, @AOPYear = ?",
                    verticalId,
                    siteId,
                    aopYear);
            log.info("Process-demand carry-forward summary for site={}, vertical={}, aopYear={}: {}",
                    siteId, verticalId, aopYear, summary);
            return true;
        } catch (Exception e) {
            // Never break the GET because of carry-forward.
            log.warn("Process-demand carry-forward failed for site={}, vertical={}, aopYear={}: {}",
                    siteId, verticalId, aopYear, e.getMessage());
            return false;
        }
    }

    /**
     * Resolves the distinct (Site, Vertical) CPP plants from the given IDs.
     * CPP plants are Plants rows whose SourceName is NULL; they carry
     * Site_FK_Id / Vertical_FK_Id directly. One entry per distinct pair.
     */
    private List<Plants> resolveCppPlants(List<UUID> cppPlantIds, String aopYear) {
        if (cppPlantIds == null || cppPlantIds.isEmpty() || aopYear == null || aopYear.isBlank()) {
            return List.of();
        }

        List<Plants> plants = plantsRepository.findAllById(cppPlantIds);

        Set<String> seen = new HashSet<>();
        List<Plants> result = new ArrayList<>();
        for (Plants plant : plants) {
            if (plant == null || plant.getSiteFkId() == null || plant.getVerticalFKId() == null) {
                continue;
            }
            // Only true CPP plants participate in carry-forward.
            if (plant.getSourceName() != null && !plant.getSourceName().isBlank()) {
                continue;
            }

            String key = plant.getSiteFkId() + "|" + plant.getVerticalFKId();
            if (seen.add(key)) {
                result.add(plant);
            }
        }
        return result;
    }
}
