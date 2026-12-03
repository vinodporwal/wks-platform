package com.wks.caseengine.cpp.serviceimpl;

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
        if (cppPlantIds == null || cppPlantIds.isEmpty() || aopYear == null || aopYear.isBlank()) {
            return false;
        }

        // CPP plants are Plants rows whose SourceName is NULL; they carry
        // Site_FK_Id / Vertical_FK_Id directly.
        List<Plants> plants = plantsRepository.findAllById(cppPlantIds);

        Set<String> seen = new HashSet<>();
        boolean anySuccess = false;

        for (Plants plant : plants) {
            if (plant == null || plant.getSiteFkId() == null || plant.getVerticalFKId() == null) {
                continue;
            }
            // Only true CPP plants participate in carry-forward.
            if (plant.getSourceName() != null && !plant.getSourceName().isBlank()) {
                continue;
            }

            String key = plant.getSiteFkId() + "|" + plant.getVerticalFKId();
            if (!seen.add(key)) {
                continue;
            }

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
                log.info("Carry-forward executed for site={}, vertical={}, aopYear={}",
                        plant.getSiteFkId(), plant.getVerticalFKId(), aopYear);
            } catch (Exception e) {
                // SP throws when no CPP plants/headers/source data exist —
                // never break the GET because of carry-forward.
                log.warn("Carry-forward failed for site={}, vertical={}, aopYear={}: {}",
                        plant.getSiteFkId(), plant.getVerticalFKId(), aopYear, e.getMessage());
            }
        }

        return anySuccess;
    }
}
