package com.wks.caseengine.cpp.serviceimpl;

import com.wks.caseengine.dto.JMDOperationalHoursRequestDTO;
import com.wks.caseengine.cpp.dto.CPPAssetOperationalHoursProjection;
import com.wks.caseengine.cpp.dto.CPPAssetOperationalHoursResponseDto;
import com.wks.caseengine.cpp.entity.CPPAssetOperationalHours;
import com.wks.caseengine.cpp.entity.CPPImportPower;
import com.wks.caseengine.cpp.entity.CPPPowerSourceOperationHours;
import com.wks.caseengine.cpp.entity.CPPSteamAssetsOperationalHours;
import com.wks.caseengine.cpp.entity.CppSteamGenerationAsset;
import com.wks.caseengine.cpp.repository.CPPAssetOperationalHoursRepository;
import com.wks.caseengine.cpp.repository.CPPImportPowerRepository;
import com.wks.caseengine.cpp.repository.CPPPowerSourceOperationHoursRepository;
import com.wks.caseengine.cpp.repository.CPPSteamAssetsOperationalHoursRepository;
import com.wks.caseengine.cpp.repository.CppSteamGenerationAssetRepository;
import com.wks.caseengine.cpp.service.JMDAssetsService;
import com.wks.caseengine.cpp.utility.ExcelStyles;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.SiteRepository;
import org.springframework.web.multipart.MultipartFile;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class JMDAssetsServiceImpl implements JMDAssetsService {

    private static final Logger logger = LoggerFactory.getLogger(JMDAssetsServiceImpl.class);

    @Autowired
    private CPPAssetOperationalHoursRepository repository;

    @Autowired
    private CPPSteamAssetsOperationalHoursRepository steamRepository;

    @Autowired
    private CPPPowerSourceOperationHoursRepository importRepository;

    @Autowired
    private CPPImportPowerRepository importPowerRepository;

    @Autowired
    private CppSteamGenerationAssetRepository cppSteamGenerationAssetRepository;

    @Autowired
    private SiteRepository siteRepository;

    @Autowired
    private PlantsRepository plantsRepository;


    @Override
    public AOPMessageVM getOperationalHoursForPlants(
            List<UUID> plantIds,
            String financialYear) {

        logger.info("[GET Service] Fetching operational hours for plantIds: {}, financialYear: {}", plantIds, financialYear);
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        
        try {
            logger.debug("[GET Service] Executing repository queries...");
            List<CPPAssetOperationalHoursProjection> projections =
                    repository.findOperationalHoursByPlantsAndYear(plantIds, financialYear);
            List<CPPAssetOperationalHoursProjection> importProjections =
                    importRepository.findImportOperationalHoursByPlantsAndYear(plantIds, financialYear);
            logger.info("[GET Service] Query returned {} power/steam records, {} import records", projections.size(), importProjections.size());

            // Per-plant coverage — carry-forward only fills missing plants/categories,
            // never duplicates rows a plant already has for the requested year
            Set<UUID> plantsWithPower = projections.stream()
                    .filter(p -> "Power".equals(p.getAssetCategory()))
                    .map(CPPAssetOperationalHoursProjection::getPlantFkId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Set<UUID> plantsWithSteam = projections.stream()
                    .filter(p -> "Steam".equals(p.getAssetCategory()))
                    .map(CPPAssetOperationalHoursProjection::getPlantFkId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Set<UUID> plantsWithImport = importProjections.stream()
                    .map(CPPAssetOperationalHoursProjection::getPlantFkId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());

            // ── TIER 2: CARRY-FORWARD – clone from previous FY for missing plants/categories ──
            if (plantIds.stream().anyMatch(p -> !plantsWithPower.contains(p)
                    || !plantsWithSteam.contains(p) || !plantsWithImport.contains(p))) {
                logger.info("[GET Service] Missing records for {}. Attempting carry-forward from previous financial year.", financialYear);
                String previousYear = derivePreviousFinancialYear(financialYear);

                if (previousYear != null) {
                    logger.info("[GET Service] Looking for carry-forward source in financialYear: {}", previousYear);

                    for (UUID plantId : plantIds) {
                        if (!plantsWithPower.contains(plantId)) {
                            carryForwardPowerOpHours(plantId, previousYear, financialYear);
                        }
                        if (!plantsWithSteam.contains(plantId)) {
                            carryForwardSteamOpHours(plantId, previousYear, financialYear);
                        }
                        if (!plantsWithImport.contains(plantId)) {
                            carryForwardImportOpHours(plantId, previousYear, financialYear);
                        }
                    }

                    // Re-query after carry-forward attempt
                    projections = repository.findOperationalHoursByPlantsAndYear(plantIds, financialYear);
                    importProjections = importRepository.findImportOperationalHoursByPlantsAndYear(plantIds, financialYear);
                    logger.info("[GET Service] After carry-forward, re-query returned {} power/steam records, {} import records for {}", projections.size(), importProjections.size(), financialYear);
                } else {
                    logger.warn("[GET Service] Could not derive previous financial year from '{}'. Skipping carry-forward.", financialYear);
                }
            }

            // ── TIER 3: ZERO-SEED – plants still missing a category → seed from asset tables ──
            // (projections/importProjections were re-queried after carry-forward)
            Set<UUID> coveredPower = projections.stream()
                    .filter(p -> "Power".equals(p.getAssetCategory()))
                    .map(CPPAssetOperationalHoursProjection::getPlantFkId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Set<UUID> coveredSteam = projections.stream()
                    .filter(p -> "Steam".equals(p.getAssetCategory()))
                    .map(CPPAssetOperationalHoursProjection::getPlantFkId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            Set<UUID> coveredImport = importProjections.stream()
                    .map(CPPAssetOperationalHoursProjection::getPlantFkId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            List<UUID> missingPowerPlants = plantIds.stream().filter(p -> !coveredPower.contains(p)).collect(Collectors.toList());
            List<UUID> missingSteamPlants = plantIds.stream().filter(p -> !coveredSteam.contains(p)).collect(Collectors.toList());
            List<UUID> missingImportPlants = plantIds.stream().filter(p -> !coveredImport.contains(p)).collect(Collectors.toList());

            if (!missingPowerPlants.isEmpty() || !missingSteamPlants.isEmpty() || !missingImportPlants.isEmpty()) {
                logger.info("[GET Service] No carry-forward data for some plants/categories. Seeding zero operational hours for {}.", financialYear);

                List<CPPAssetOperationalHoursProjection> assetProjections = repository.findAllAssetsForPlants(plantIds);
                List<CPPAssetOperationalHoursProjection> importAssetProjections = importRepository.findAllImportAssetsForPlants(plantIds, financialYear);
                logger.info("[GET Service] Found {} power/steam assets, {} import assets to zero-seed.", assetProjections.size(), importAssetProjections.size());

                {
                    List<CPPAssetOperationalHours>          powerSeeds = new ArrayList<>();
                    List<CPPSteamAssetsOperationalHours>    steamSeeds = new ArrayList<>();

                    for (CPPAssetOperationalHoursProjection asset : assetProjections) {
                        if ("Power".equals(asset.getAssetCategory())
                                && missingPowerPlants.contains(asset.getPlantFkId())) {
                            CPPAssetOperationalHours seed = new CPPAssetOperationalHours();
                            seed.setId(UUID.randomUUID());
                            seed.setAssetFkId(asset.getAssetFkId());
                            seed.setApr(0.0);  seed.setMay(0.0);  seed.setJun(0.0);
                            seed.setJul(0.0);  seed.setAug(0.0);  seed.setSep(0.0);
                            seed.setOct(0.0);  seed.setNov(0.0);  seed.setDec(0.0);
                            seed.setJan(0.0);  seed.setFeb(0.0);  seed.setMar(0.0);
                            seed.setAopYear(financialYear);
                            seed.setRemarks(null);
                            seed.setSiteFkId(asset.getSiteFkId());
                            seed.setVerticalFkId(asset.getVerticalFkId());
                            seed.setPlantFkId(asset.getPlantFkId());
                            seed.setCreatedDate(LocalDateTime.now());
                            seed.setModifiedDate(LocalDateTime.now());
                            powerSeeds.add(seed);
                        } else if ("Steam".equals(asset.getAssetCategory())
                                && missingSteamPlants.contains(asset.getPlantFkId())) {
                            CPPSteamAssetsOperationalHours seed = new CPPSteamAssetsOperationalHours();
                            seed.setId(UUID.randomUUID());
                            seed.setSteamAssetFkId(asset.getAssetFkId());
                            seed.setApr(0.0);  seed.setMay(0.0);  seed.setJun(0.0);
                            seed.setJul(0.0);  seed.setAug(0.0);  seed.setSep(0.0);
                            seed.setOct(0.0);  seed.setNov(0.0);  seed.setDec(0.0);
                            seed.setJan(0.0);  seed.setFeb(0.0);  seed.setMar(0.0);
                            seed.setAopYear(financialYear);
                            seed.setRemarks(null);
                            seed.setSiteFkId(asset.getSiteFkId());
                            seed.setVerticalFkId(asset.getVerticalFkId());
                            seed.setPlantFkId(asset.getPlantFkId());
                            seed.setCreatedDate(LocalDateTime.now());
                            seed.setUpdatedDate(LocalDateTime.now());
                            steamSeeds.add(seed);
                        }
                    }

                    if (!powerSeeds.isEmpty()) {
                        repository.saveAll(powerSeeds);
                        logger.info("[GET Service] Inserted {} zero-seeded power records for {}.", powerSeeds.size(), financialYear);
                    }
                    if (!steamSeeds.isEmpty()) {
                        steamRepository.saveAll(steamSeeds);
                        logger.info("[GET Service] Inserted {} zero-seeded steam records for {}.", steamSeeds.size(), financialYear);
                    }

                    // Zero-seed Import power source operational hours — skip sources
                    // that already have a row for this year (unique per source+year)
                    Set<UUID> existingImportOpHours = importRepository
                            .findByPlantFkIdInAndAopYear(plantIds, financialYear)
                            .stream()
                            .map(CPPPowerSourceOperationHours::getAssetFkId)
                            .filter(Objects::nonNull)
                            .collect(Collectors.toSet());

                    List<CPPPowerSourceOperationHours> importSeeds = new ArrayList<>();
                    for (CPPAssetOperationalHoursProjection asset : importAssetProjections) {
                        if (!missingImportPlants.contains(asset.getPlantFkId())) {
                            continue;
                        }
                        if (!existingImportOpHours.add(asset.getAssetFkId())) {
                            continue;
                        }
                        CPPPowerSourceOperationHours seed = new CPPPowerSourceOperationHours();
                        seed.setId(UUID.randomUUID());
                        seed.setAssetFkId(asset.getAssetFkId());
                        seed.setApr(0.0);  seed.setMay(0.0);  seed.setJun(0.0);
                        seed.setJul(0.0);  seed.setAug(0.0);  seed.setSep(0.0);
                        seed.setOct(0.0);  seed.setNov(0.0);  seed.setDec(0.0);
                        seed.setJan(0.0);  seed.setFeb(0.0);  seed.setMar(0.0);
                        seed.setAopYear(financialYear);
                        seed.setRemarks(null);
                        seed.setSiteFkId(asset.getSiteFkId());
                        seed.setVerticalFkId(asset.getVerticalFkId());
                        seed.setPlantFkId(asset.getPlantFkId());
                        seed.setCreatedDate(LocalDateTime.now());
                        seed.setModifiedDate(LocalDateTime.now());
                        importSeeds.add(seed);
                    }
                    if (!importSeeds.isEmpty()) {
                        importRepository.saveAll(importSeeds);
                        logger.info("[GET Service] Inserted {} zero-seeded import records for {}.", importSeeds.size(), financialYear);
                    }

                    // Final re-query to return the seeded data with real IDs
                    projections = repository.findOperationalHoursByPlantsAndYear(plantIds, financialYear);
                    importProjections = importRepository.findImportOperationalHoursByPlantsAndYear(plantIds, financialYear);
                    logger.info("[GET Service] After zero-seed, re-query returned {} power/steam records, {} import records for {}.", projections.size(), importProjections.size(), financialYear);
                }
            }

            // Merge power/steam and import projections
            List<CPPAssetOperationalHoursProjection> allProjections = new ArrayList<>();
            allProjections.addAll(projections);
            allProjections.addAll(importProjections);

            List<CPPAssetOperationalHoursResponseDto> allResults = allProjections.stream()
                    .map(this::mapToDto)
                    .collect(Collectors.toList());

            // Separate power and steam assets
            List<CPPAssetOperationalHoursResponseDto> powerOperationalHours = allResults.stream()
                    .filter(dto -> "Power".equals(dto.getAssetCategory()))
                    .collect(Collectors.toList());
            logger.info("[GET Service] Filtered {} power assets", powerOperationalHours.size());

            List<CPPAssetOperationalHoursResponseDto> steamOperationalHours = allResults.stream()
                    .filter(dto -> "Steam".equals(dto.getAssetCategory()))
                    .collect(Collectors.toList());
            logger.info("[GET Service] Filtered {} steam assets", steamOperationalHours.size());

            List<CPPAssetOperationalHoursResponseDto> importOperationalHours = allResults.stream()
                    .filter(dto -> "Import".equals(dto.getAssetCategory()))
                    .collect(Collectors.toList());
            logger.info("[GET Service] Filtered {} import assets", importOperationalHours.size());

            Map<String, Object> data = new HashMap<>();
            data.put("PowerOperationalHours", powerOperationalHours);
            data.put("SteamOperationalHours", steamOperationalHours);
            data.put("ImportOperationalHours", importOperationalHours);

            aopMessageVM.setCode(200);
            aopMessageVM.setMessage("Data fetched successfully");
            aopMessageVM.setData(data);
            logger.info("[GET Service] Successfully fetched operational hours data");
        } catch (Exception e) {
            logger.error("[GET Service] Error fetching operational hours: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to fetch data: " + e.getMessage());
            aopMessageVM.setData(null);
        }

        return aopMessageVM;
    }

    /**
     * Derives the previous financial year string.
     * Expected format: "YYYY-YY" (e.g. "2026-27" → "2025-26", "2025-26" → "2024-25").
     * Returns null if the format is unrecognised.
     */
    private String derivePreviousFinancialYear(String financialYear) {
        try {
            // Format: "2026-27"
            String[] parts = financialYear.split("-");
            if (parts.length != 2) return null;
            int startYear = Integer.parseInt(parts[0]);
            int prevStart = startYear - 1;
            int prevEnd = prevStart + 1;
            // Build suffix as last 2 digits
            String prevEndSuffix = String.format("%02d", prevEnd % 100);
            return prevStart + "-" + prevEndSuffix;
        } catch (Exception e) {
            logger.warn("[GET Service] Could not parse financial year '{}': {}", financialYear, e.getMessage());
            return null;
        }
    }

    /** Clones previous-FY power asset operational hours into the target FY for one plant. */
    private void carryForwardPowerOpHours(UUID plantId, String previousYear, String financialYear) {
        List<CPPAssetOperationalHours> prevPowerRecords = repository.findByPlantFkIdAndAopYear(plantId, previousYear);
        if (prevPowerRecords.isEmpty()) return;

        logger.info("[GET Service] Carrying forward {} power records for plantId: {} from {}", prevPowerRecords.size(), plantId, previousYear);
        List<CPPAssetOperationalHours> clones = new ArrayList<>();
        for (CPPAssetOperationalHours src : prevPowerRecords) {
            CPPAssetOperationalHours clone = new CPPAssetOperationalHours();
            clone.setId(UUID.randomUUID());
            clone.setAssetFkId(src.getAssetFkId());
            clone.setApr(src.getApr());
            clone.setMay(src.getMay());
            clone.setJun(src.getJun());
            clone.setJul(src.getJul());
            clone.setAug(src.getAug());
            clone.setSep(src.getSep());
            clone.setOct(src.getOct());
            clone.setNov(src.getNov());
            clone.setDec(src.getDec());
            clone.setJan(src.getJan());
            clone.setFeb(src.getFeb());
            clone.setMar(src.getMar());
            clone.setAopYear(financialYear);
            clone.setRemarks(src.getRemarks());
            clone.setSiteFkId(src.getSiteFkId());
            clone.setVerticalFkId(src.getVerticalFkId());
            clone.setPlantFkId(src.getPlantFkId());
            clone.setCreatedDate(LocalDateTime.now());
            clone.setModifiedDate(LocalDateTime.now());
            clones.add(clone);
        }
        repository.saveAll(clones);
        logger.info("[GET Service] Saved {} carry-forward power records for plantId: {}", clones.size(), plantId);
    }

    /** Clones previous-FY steam asset operational hours into the target FY for one plant. */
    private void carryForwardSteamOpHours(UUID plantId, String previousYear, String financialYear) {
        List<CPPSteamAssetsOperationalHours> prevSteamRecords = steamRepository.findByPlantFkIdAndAopYear(plantId, previousYear);
        if (prevSteamRecords.isEmpty()) return;

        logger.info("[GET Service] Carrying forward {} steam records for plantId: {} from {}", prevSteamRecords.size(), plantId, previousYear);
        List<CPPSteamAssetsOperationalHours> steamClones = new ArrayList<>();
        for (CPPSteamAssetsOperationalHours src : prevSteamRecords) {
            CPPSteamAssetsOperationalHours clone = new CPPSteamAssetsOperationalHours();
            clone.setId(UUID.randomUUID());
            clone.setSteamAssetFkId(src.getSteamAssetFkId());
            clone.setApr(src.getApr());
            clone.setMay(src.getMay());
            clone.setJun(src.getJun());
            clone.setJul(src.getJul());
            clone.setAug(src.getAug());
            clone.setSep(src.getSep());
            clone.setOct(src.getOct());
            clone.setNov(src.getNov());
            clone.setDec(src.getDec());
            clone.setJan(src.getJan());
            clone.setFeb(src.getFeb());
            clone.setMar(src.getMar());
            clone.setAopYear(financialYear);
            clone.setRemarks(src.getRemarks());
            clone.setSiteFkId(src.getSiteFkId());
            clone.setVerticalFkId(src.getVerticalFkId());
            clone.setPlantFkId(src.getPlantFkId());
            clone.setCreatedDate(LocalDateTime.now());
            clone.setUpdatedDate(LocalDateTime.now());
            steamClones.add(clone);
        }
        steamRepository.saveAll(steamClones);
        logger.info("[GET Service] Saved {} carry-forward steam records for plantId: {}", steamClones.size(), plantId);
    }

    /**
     * Clones previous-FY import op-hours into the target FY for one plant, re-pointing
     * each row at the same-year CPPImportPower source (matched by cppPlantFkId +
     * normParameterFkId). Op-hours join on (PowerSource_FK_Id, AOPYear), so a row is
     * only carried forward when its source exists in the target year — orphan FKs are
     * never created.
     */
    private void carryForwardImportOpHours(UUID plantId, String previousYear, String financialYear) {
        List<CPPPowerSourceOperationHours> prevImportRecords =
                importRepository.findByPlantFkIdAndAopYear(plantId, previousYear);
        if (prevImportRecords.isEmpty()) return;

        logger.info("[GET Service] Carrying forward {} import records for plantId: {} from {}", prevImportRecords.size(), plantId, previousYear);

        Map<UUID, CPPImportPower> prevSourceById = importPowerRepository
                .findByCppPlantFkIdInAndAopYear(List.of(plantId), previousYear)
                .stream()
                .collect(Collectors.toMap(CPPImportPower::getId, s -> s, (a, b) -> a));

        // Carried-forward (or manually added) target-year sources keyed by (cppPlantFkId, normParameterFkId)
        Map<String, CPPImportPower> targetSourceByKey = importPowerRepository
                .findByCppPlantFkIdInAndAopYear(List.of(plantId), financialYear)
                .stream()
                .collect(Collectors.toMap(
                        s -> s.getCppPlantFkId() + "|" + s.getNormParameterFkId(),
                        s -> s, (a, b) -> a));

        // (PowerSource_FK_Id, AOPYear) must stay unique
        Set<UUID> existingOpHourTargets = importRepository
                .findByPlantFkIdAndAopYear(plantId, financialYear)
                .stream()
                .map(CPPPowerSourceOperationHours::getAssetFkId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<CPPPowerSourceOperationHours> importClones = new ArrayList<>();
        for (CPPPowerSourceOperationHours src : prevImportRecords) {
            CPPImportPower prevSource = prevSourceById.get(src.getAssetFkId());
            if (prevSource == null) {
                logger.warn("[GET Service] Skipping orphan import op-hour {} - no CPPImportPower source for PowerSource_FK_Id {}",
                        src.getId(), src.getAssetFkId());
                continue;
            }

            String key = prevSource.getCppPlantFkId() + "|" + prevSource.getNormParameterFkId();
            CPPImportPower target = targetSourceByKey.get(key);
            if (target == null) {
                // Source was not carried forward into this year — its op-hours are not either
                logger.info("[GET Service] Skipping import op-hour {} - source {} has no {} record",
                        src.getId(), src.getAssetFkId(), financialYear);
                continue;
            }

            if (!existingOpHourTargets.add(target.getId())) {
                continue; // op-hours already exist for this source+year
            }

            CPPPowerSourceOperationHours clone = new CPPPowerSourceOperationHours();
            clone.setId(UUID.randomUUID());
            clone.setAssetFkId(target.getId());
            clone.setApr(src.getApr());
            clone.setMay(src.getMay());
            clone.setJun(src.getJun());
            clone.setJul(src.getJul());
            clone.setAug(src.getAug());
            clone.setSep(src.getSep());
            clone.setOct(src.getOct());
            clone.setNov(src.getNov());
            clone.setDec(src.getDec());
            clone.setJan(src.getJan());
            clone.setFeb(src.getFeb());
            clone.setMar(src.getMar());
            clone.setAopYear(financialYear);
            clone.setRemarks(src.getRemarks());
            clone.setSiteFkId(src.getSiteFkId());
            clone.setVerticalFkId(src.getVerticalFkId());
            clone.setPlantFkId(src.getPlantFkId());
            clone.setCreatedDate(LocalDateTime.now());
            clone.setModifiedDate(LocalDateTime.now());
            importClones.add(clone);
        }
        if (!importClones.isEmpty()) {
            importRepository.saveAll(importClones);
        }
        logger.info("[GET Service] Saved {} carry-forward import records for plantId: {}", importClones.size(), plantId);
    }

    /**
     * Returns true when the given site is HMD. On HMD, HRSG operational hours are
     * maintained independently of their linked GT (no GT→HRSG sync, HRSG rows are
     * editable). All other sites keep the one-way GT→HRSG synchronization.
     */
    private boolean isHmdSite(UUID siteFkId) {
        if (siteFkId == null) {
            return false;
        }
        try {
            return siteRepository.findById(siteFkId)
                    .map(site -> "HMD".equalsIgnoreCase(site.getName()))
                    .orElse(false);
        } catch (Exception e) {
            logger.warn("[HMD Check] Could not resolve site {}: {}", siteFkId, e.getMessage());
            return false;
        }
    }

    /**
     * Same as {@link #isHmdSite(UUID)} but falls back to resolving the site via
     * the plant when siteFkId is not populated on the row.
     */
    private boolean isHmdSiteOrPlant(UUID siteFkId, UUID plantFkId) {
        if (siteFkId == null && plantFkId != null) {
            try {
                siteFkId = plantsRepository.findById(plantFkId)
                        .map(Plants::getSiteFkId)
                        .orElse(null);
            } catch (Exception e) {
                logger.warn("[HMD Check] Could not resolve plant {}: {}", plantFkId, e.getMessage());
            }
        }
        return isHmdSite(siteFkId);
    }

    private CPPAssetOperationalHoursResponseDto mapToDto(CPPAssetOperationalHoursProjection projection) {
        CPPAssetOperationalHoursResponseDto dto = new CPPAssetOperationalHoursResponseDto();

        dto.setId(projection.getId());
        dto.setAssetFkId(projection.getAssetFkId());
        dto.setUtilityDistributed(projection.getUtilityDistributed());
        dto.setDistributedSapCode(projection.getDistributedSapCode());
        dto.setUtilityGenerated(projection.getUtilityGenerated());
        dto.setGeneratedUtilityCode(projection.getGeneratedUtilityCode());

        dto.setApr(projection.getApr());
        dto.setMay(projection.getMay());
        dto.setJun(projection.getJun());
        dto.setJul(projection.getJul());
        dto.setAug(projection.getAug());
        dto.setSep(projection.getSep());
        dto.setOct(projection.getOct());
        dto.setNov(projection.getNov());
        dto.setDec(projection.getDec());
        dto.setJan(projection.getJan());
        dto.setFeb(projection.getFeb());
        dto.setMar(projection.getMar());

        dto.setAopYear(projection.getAopYear());
        dto.setRemarks(projection.getRemarks());

        dto.setAssetCategory(projection.getAssetCategory());
        dto.setSiteFkId(projection.getSiteFkId());
        dto.setVerticalFkId(projection.getVerticalFkId());
        dto.setPlantFkId(projection.getPlantFkId());

        dto.setCreatedDate(projection.getCreatedDate());
        dto.setModifiedDate(projection.getModifiedDate());

        dto.setAssetName(projection.getAssetName());
        dto.setPlantName(projection.getPlantName());
        dto.setAssetType(projection.getAssetType());

        dto.setLinkedPowerAssetFkId(projection.getLinkedPowerAssetFkId());
        dto.setLinkedSteamAssetFkId(projection.getLinkedSteamAssetFkId());
        dto.setLinkedSteamAssetName(projection.getLinkedSteamAssetName());

        return dto;
    }

    @Override
    @Transactional
    public AOPMessageVM saveOperationalHours(
            List<UUID> plantIds,
            String financialYear,
            JMDOperationalHoursRequestDTO payload) {

        logger.info("[POST Service] Saving operational hours for plantIds: {}, financialYear: {}", plantIds, financialYear);
        AOPMessageVM aopMessageVM = new AOPMessageVM();

        try {
            int powerSaved = 0;
            int steamSaved = 0;
            int powerSkipped = 0;
            int steamSkipped = 0;
            
            List<Map<String, String>> missingIdRecords = new ArrayList<>();

            // Process Power Operational Hours
            if (payload.getPowerResponse() != null) {
                logger.info("[POST Service] Processing {} power operational hours records", payload.getPowerResponse().size());
                for (CPPAssetOperationalHoursResponseDto dto : payload.getPowerResponse()) {
                    if (dto.getId() == null) {
                        powerSkipped++;
                        String assetInfo = String.format("Power Asset: %s (AssetFkId: %s)", 
                            dto.getAssetName() != null ? dto.getAssetName() : "Unknown",
                            dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "null");
                        logger.warn("[POST Service - Power] Skipping record without ID - {}", assetInfo);
                        
                        Map<String, String> missingRecord = new HashMap<>();
                        missingRecord.put("assetName", dto.getAssetName() != null ? dto.getAssetName() : "Unknown");
                        missingRecord.put("assetFkId", dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "null");
                        missingRecord.put("category", "Power");
                        missingRecord.put("reason", "ID is null - cannot update non-existent record");
                        missingIdRecords.add(missingRecord);
                        continue;
                    }
                    
                    logger.debug("[POST Service] Saving power asset - ID: {}, AssetFkId: {}", dto.getId(), dto.getAssetFkId());
                    boolean saved = savePowerOperationalHours(dto, financialYear);
                    if (saved) {
                        powerSaved++;
                    } else {
                        powerSkipped++;
                        Map<String, String> missingRecord = new HashMap<>();
                        missingRecord.put("id", dto.getId().toString());
                        missingRecord.put("assetName", dto.getAssetName() != null ? dto.getAssetName() : "Unknown");
                        missingRecord.put("assetFkId", dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "null");
                        missingRecord.put("category", "Power");
                        missingRecord.put("reason", "Record with this ID does not exist in database");
                        missingIdRecords.add(missingRecord);
                    }
                }
                logger.info("[POST Service] Power assets - Saved: {}, Skipped: {}", powerSaved, powerSkipped);
            } else {
                logger.info("[POST Service] No power operational hours to process");
            }

            // Process Import Operational Hours
            int importSaved = 0;
            int importSkipped = 0;
            if (payload.getImportResponse() != null) {
                logger.info("[POST Service] Processing {} import operational hours records", payload.getImportResponse().size());
                for (CPPAssetOperationalHoursResponseDto dto : payload.getImportResponse()) {
                    if (dto.getId() == null) {
                        importSkipped++;
                        Map<String, String> missingRecord = new HashMap<>();
                        missingRecord.put("assetName", dto.getAssetName() != null ? dto.getAssetName() : "Unknown");
                        missingRecord.put("assetFkId", dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "null");
                        missingRecord.put("category", "Import");
                        missingRecord.put("reason", "ID is null - cannot update non-existent record");
                        missingIdRecords.add(missingRecord);
                        continue;
                    }
                    
                    boolean saved = saveImportOperationalHours(dto, financialYear);
                    if (saved) {
                        importSaved++;
                    } else {
                        importSkipped++;
                        Map<String, String> missingRecord = new HashMap<>();
                        missingRecord.put("id", dto.getId().toString());
                        missingRecord.put("assetName", dto.getAssetName() != null ? dto.getAssetName() : "Unknown");
                        missingRecord.put("assetFkId", dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "null");
                        missingRecord.put("category", "Import");
                        missingRecord.put("reason", "Record with this ID does not exist in database");
                        missingIdRecords.add(missingRecord);
                    }
                }
                logger.info("[POST Service] Import assets - Saved: {}, Skipped: {}", importSaved, importSkipped);
            } else {
                logger.info("[POST Service] No import operational hours to process");
            }

            // Process Steam Operational Hours
            if (payload.getSteamResponse() != null) {
                logger.info("[POST Service] Processing {} steam operational hours records", payload.getSteamResponse().size());
                for (CPPAssetOperationalHoursResponseDto dto : payload.getSteamResponse()) {
                    if (dto.getId() == null) {
                        steamSkipped++;
                        String assetInfo = String.format("Steam Asset: %s (AssetFkId: %s)", 
                            dto.getAssetName() != null ? dto.getAssetName() : "Unknown",
                            dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "null");
                        logger.warn("[POST Service - Steam] Skipping record without ID - {}", assetInfo);
                        
                        Map<String, String> missingRecord = new HashMap<>();
                        missingRecord.put("assetName", dto.getAssetName() != null ? dto.getAssetName() : "Unknown");
                        missingRecord.put("assetFkId", dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "null");
                        missingRecord.put("category", "Steam");
                        missingRecord.put("reason", "ID is null - cannot update non-existent record");
                        missingIdRecords.add(missingRecord);
                        continue;
                    }
                    
                    logger.debug("[POST Service] Saving steam asset - ID: {}, AssetFkId: {}", dto.getId(), dto.getAssetFkId());
                    boolean saved = saveSteamOperationalHours(dto, financialYear);
                    if (saved) {
                        steamSaved++;
                    } else {
                        steamSkipped++;
                        Map<String, String> missingRecord = new HashMap<>();
                        missingRecord.put("id", dto.getId().toString());
                        missingRecord.put("assetName", dto.getAssetName() != null ? dto.getAssetName() : "Unknown");
                        missingRecord.put("assetFkId", dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "null");
                        missingRecord.put("category", "Steam");
                        missingRecord.put("reason", "Record with this ID does not exist in database");
                        missingIdRecords.add(missingRecord);
                    }
                }
                logger.info("[POST Service] Steam assets - Saved: {}, Skipped: {}", steamSaved, steamSkipped);
            } else {
                logger.info("[POST Service] No steam operational hours to process");
            }

            // Sync linked GT/HRSG operational hours (GT → HRSG via LinkedPowerAsset_FK_ID)
            // syncedSteamKeys collects the plantId:assetFkId of every HRSG updated by the
            // GT cascade so the steam→steam sync below can propagate those values further.
            Set<String> syncedSteamKeys = new HashSet<>();
            int cascadeSynced = syncLinkedOperationalHours(payload, financialYear, syncedSteamKeys);
            if (cascadeSynced > 0) {
                logger.info("[POST Service] Cascade-synced {} linked operational hours records", cascadeSynced);
            }

            // Sync linked steam→steam operational hours (e.g. LP STEAM follows HP/SHP STEAM
            // via LinkedSteamAsset_FK_ID). Runs AFTER the GT→HRSG sync so children of an
            // HRSG receive the already-synced values.
            int steamCascadeSynced = syncLinkedSteamOperationalHours(payload, financialYear, syncedSteamKeys);
            if (steamCascadeSynced > 0) {
                logger.info("[POST Service] Cascade-synced {} steam→steam operational hours records", steamCascadeSynced);
            }

            Map<String, Object> data = new HashMap<>();
            data.put("powerAssetsSaved", powerSaved);
            data.put("steamAssetsSaved", steamSaved);
            data.put("importAssetsSaved", importSaved);
            data.put("totalSaved", powerSaved + steamSaved + importSaved);
            data.put("powerAssetsSkipped", powerSkipped);
            data.put("steamAssetsSkipped", steamSkipped);
            data.put("importAssetsSkipped", importSkipped);
            data.put("totalSkipped", powerSkipped + steamSkipped + importSkipped);
            data.put("cascadeSynced", cascadeSynced);
            data.put("steamCascadeSynced", steamCascadeSynced);
            
            if (!missingIdRecords.isEmpty()) {
                data.put("skippedRecords", missingIdRecords);
            }

            if (missingIdRecords.isEmpty()) {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All operational hours saved successfully");
            } else {
                aopMessageVM.setCode(207); // 207 Multi-Status - partial success
                aopMessageVM.setMessage(String.format("Partial success: %d saved, %d skipped (missing or invalid IDs)", 
                    powerSaved + steamSaved + importSaved, powerSkipped + steamSkipped + importSkipped));
            }
            
            aopMessageVM.setData(data);
            logger.info("[POST Service] Save operation completed - Saved: {} (Power: {}, Steam: {}, Import: {}), Skipped: {} (Power: {}, Steam: {}, Import: {})", 
                powerSaved + steamSaved + importSaved, powerSaved, steamSaved, importSaved, powerSkipped + steamSkipped + importSkipped, powerSkipped, steamSkipped, importSkipped);

        } catch (Exception e) {
            logger.error("[POST Service] Error saving operational hours: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to save operational hours: " + e.getMessage());
            aopMessageVM.setData(null);
        }

        return aopMessageVM;
    }

    private boolean savePowerOperationalHours(CPPAssetOperationalHoursResponseDto dto, String financialYear) {
        logger.debug("[POST Service - Power] Updating existing record with ID: {}", dto.getId());
        
        // Only update existing records - do not create new ones
        var optionalEntity = repository.findById(dto.getId());
        
        if (optionalEntity.isEmpty()) {
            logger.error("[POST Service - Power] Record with ID {} not found in database. Asset: {}", 
                dto.getId(), dto.getAssetName());
            return false;
        }
        
        CPPAssetOperationalHours entity = optionalEntity.get();
        entity.setModifiedDate(LocalDateTime.now());

        // Populate plantFkId and assetFkId on the DTO from the DB entity so that
        // the GT→HRSG sync (which indexes by plantId:assetFkId) works for Excel imports
        // where these fields may not be present in the imported data.
        if (dto.getPlantFkId() == null) {
            dto.setPlantFkId(entity.getPlantFkId());
        }
        if (dto.getAssetFkId() == null) {
            dto.setAssetFkId(entity.getAssetFkId());
        }

        // Update only monthly operational hours (Apr to Mar) and remarks
        entity.setApr(dto.getApr());
        entity.setMay(dto.getMay());
        entity.setJun(dto.getJun());
        entity.setJul(dto.getJul());
        entity.setAug(dto.getAug());
        entity.setSep(dto.getSep());
        entity.setOct(dto.getOct());
        entity.setNov(dto.getNov());
        entity.setDec(dto.getDec());
        entity.setJan(dto.getJan());
        entity.setFeb(dto.getFeb());
        entity.setMar(dto.getMar());
        entity.setRemarks(dto.getRemarks());

        CPPAssetOperationalHours saved = repository.save(entity);
        logger.debug("[POST Service - Power] Successfully updated entity with ID: {} - Monthly hours and remarks updated", saved.getId());
        return true;
    }

    private boolean saveImportOperationalHours(CPPAssetOperationalHoursResponseDto dto, String financialYear) {
        logger.debug("[POST Service - Import] Updating existing record with ID: {}", dto.getId());
        
        var optionalEntity = importRepository.findById(dto.getId());
        
        if (optionalEntity.isEmpty()) {
            logger.error("[POST Service - Import] Record with ID {} not found in database. Asset: {}", 
                dto.getId(), dto.getAssetName());
            return false;
        }
        
        CPPPowerSourceOperationHours entity = optionalEntity.get();
        entity.setModifiedDate(LocalDateTime.now());

        entity.setApr(dto.getApr());
        entity.setMay(dto.getMay());
        entity.setJun(dto.getJun());
        entity.setJul(dto.getJul());
        entity.setAug(dto.getAug());
        entity.setSep(dto.getSep());
        entity.setOct(dto.getOct());
        entity.setNov(dto.getNov());
        entity.setDec(dto.getDec());
        entity.setJan(dto.getJan());
        entity.setFeb(dto.getFeb());
        entity.setMar(dto.getMar());
        entity.setRemarks(dto.getRemarks());

        importRepository.save(entity);
        logger.debug("[POST Service - Import] Successfully updated entity with ID: {}", entity.getId());
        return true;
    }

    private boolean saveSteamOperationalHours(CPPAssetOperationalHoursResponseDto dto, String financialYear) {
        logger.debug("[POST Service - Steam] Updating existing record with ID: {}", dto.getId());
        
        // Only update existing records - do not create new ones
        var optionalEntity = steamRepository.findById(dto.getId());
        
        if (optionalEntity.isEmpty()) {
            logger.error("[POST Service - Steam] Record with ID {} not found in database. Asset: {}", 
                dto.getId(), dto.getAssetName());
            return false;
        }
        
        CPPSteamAssetsOperationalHours entity = optionalEntity.get();

        // Populate plantFkId and assetFkId on the DTO from the DB entity so that
        // the steam→steam sync (which indexes by plantId:assetFkId) works for
        // Excel imports where these fields may not be present in the file.
        // Done BEFORE the linked-asset skip below so a linked asset that is
        // itself a parent still propagates its (synced) values to its children.
        if (dto.getPlantFkId() == null) {
            dto.setPlantFkId(entity.getPlantFkId());
        }
        if (dto.getAssetFkId() == null) {
            dto.setAssetFkId(entity.getSteamAssetFkId());
        }

        // Skip saving steam assets that are linked to a parent asset:
        //  - LinkedPowerAsset_FK_ID → HRSG linked to a GT (GT→HRSG sync)
        //  - LinkedSteamAsset_FK_ID → steam asset linked to another steam asset
        //    e.g. LP STEAM follows HP/SHP STEAM (steam→steam sync)
        // These assets follow their parent's operational hours (one-way sync) and
        // should not be independently updated from grid save or Excel import.
        UUID steamAssetId = entity.getSteamAssetFkId();
        if (steamAssetId != null) {
            try {
                var linkedAsset = cppSteamGenerationAssetRepository.findById(steamAssetId);
                if (linkedAsset.isPresent()) {
                    CppSteamGenerationAsset steamAsset = linkedAsset.get();
                    // HMD exception: HRSGs keep independent operational hours —
                    // they are editable and NOT overwritten by GT sync.
                    boolean hmdSite = isHmdSiteOrPlant(entity.getSiteFkId(), entity.getPlantFkId());
                    if (steamAsset.getLinkedPowerAssetFkId() != null && !hmdSite) {
                        logger.info("[POST Service - Steam] Skipping HRSG {} (linked to GT {}) — values controlled by GT sync",
                                steamAssetId, steamAsset.getLinkedPowerAssetFkId());
                        return true; // return true so it's not counted as skipped/failed
                    }
                    if (hmdSite && steamAsset.getLinkedPowerAssetFkId() != null) {
                        logger.info("[POST Service - Steam] Saving HRSG {} independently (HMD site) — linked to GT {}",
                                steamAssetId, steamAsset.getLinkedPowerAssetFkId());
                    }
                    if (steamAsset.getLinkedSteamAssetFkId() != null) {
                        logger.info("[POST Service - Steam] Skipping steam asset {} (linked to steam asset {}) — values controlled by steam sync",
                                steamAssetId, steamAsset.getLinkedSteamAssetFkId());
                        return true; // return true so it's not counted as skipped/failed
                    }
                }
            } catch (Exception ex) {
                logger.warn("[POST Service - Steam] Could not check linked asset for steam asset {}: {}", steamAssetId, ex.getMessage());
            }
        }

        entity.setUpdatedDate(LocalDateTime.now());

        // Update only monthly operational hours (Apr to Mar) and remarks
        entity.setApr(dto.getApr());
        entity.setMay(dto.getMay());
        entity.setJun(dto.getJun());
        entity.setJul(dto.getJul());
        entity.setAug(dto.getAug());
        entity.setSep(dto.getSep());
        entity.setOct(dto.getOct());
        entity.setNov(dto.getNov());
        entity.setDec(dto.getDec());
        entity.setJan(dto.getJan());
        entity.setFeb(dto.getFeb());
        entity.setMar(dto.getMar());
        entity.setRemarks(dto.getRemarks());

        CPPSteamAssetsOperationalHours saved = steamRepository.save(entity);
        logger.debug("[POST Service - Steam] Successfully updated entity with ID: {} - Monthly hours and remarks updated", saved.getId());
        return true;
    }

    /**
     * Sync operational hours from linked GT (Power) to HRSG (Steam) assets — one-way.
     * When a GT is modified, all HRSGs linked via CPPSteamGenerationAsset.LinkedPowerAsset_FK_ID
     * get the same monthly operational hours values.
     * Editing an HRSG directly does NOT cascade back to the GT.
     */
    private int syncLinkedOperationalHours(JMDOperationalHoursRequestDTO payload, String financialYear,
                                           Set<String> syncedSteamKeys) {
        int cascadeCount = 0;
        Set<String> processedGroups = new HashSet<>();

        // Index modified power records by plantId:assetFkId
        Map<String, CPPAssetOperationalHoursResponseDto> modifiedPowerByKey = new HashMap<>();
        if (payload.getPowerResponse() != null) {
            for (CPPAssetOperationalHoursResponseDto dto : payload.getPowerResponse()) {
                if (dto.getAssetFkId() != null && dto.getPlantFkId() != null) {
                    modifiedPowerByKey.put(dto.getPlantFkId() + ":" + dto.getAssetFkId(), dto);
                }
            }
        }

        // Gather all plantIds involved (only from modified power records — one-way GT→HRSG)
        Set<UUID> plantIds = new HashSet<>();
        modifiedPowerByKey.values().forEach(d -> plantIds.add(d.getPlantFkId()));

        for (UUID plantId : plantIds) {
            // Load all GT operational hour records for this plant+year
            List<CPPAssetOperationalHours> gtRecords;
            try {
                gtRecords = repository.findByPlantFkIdAndAopYear(plantId, financialYear);
            } catch (Exception e) {
                logger.warn("[Sync] Could not load GT records for plant {} year {}: {}", plantId, financialYear, e.getMessage());
                continue;
            }

            for (CPPAssetOperationalHours gtRecord : gtRecords) {
                UUID gtAssetId = gtRecord.getAssetFkId();
                if (gtAssetId == null) continue;

                String groupKey = plantId + ":" + gtAssetId;
                if (processedGroups.contains(groupKey)) continue;

                // One-way: only process if the GT itself was modified
                boolean gtModified = modifiedPowerByKey.containsKey(groupKey);
                if (!gtModified) continue;
                processedGroups.add(groupKey);

                // Find HRSGs linked to this GT via CPPSteamGenerationAsset.LinkedPowerAsset_FK_ID (JPA)
                List<UUID> linkedHrsgIds;
                try {
                    linkedHrsgIds = cppSteamGenerationAssetRepository
                            .findByLinkedPowerAssetFkIdAndCppPlantFkId(gtAssetId, plantId)
                            .stream()
                            .map(CppSteamGenerationAsset::getAssetId)
                            .collect(Collectors.toList());
                } catch (Exception ex) {
                    logger.warn("[Sync] Could not query linked HRSGs for GT {} plant {}: {}", gtAssetId, plantId, ex.getMessage());
                    continue;
                }

                if (linkedHrsgIds == null || linkedHrsgIds.isEmpty()) continue;

                // Source-of-truth monthly values come from the modified GT
                CPPAssetOperationalHoursResponseDto src = modifiedPowerByKey.get(groupKey);
                Double sourceApr = src.getApr(), sourceMay = src.getMay(), sourceJun = src.getJun();
                Double sourceJul = src.getJul(), sourceAug = src.getAug(), sourceSep = src.getSep();
                Double sourceOct = src.getOct(), sourceNov = src.getNov(), sourceDec = src.getDec();
                Double sourceJan = src.getJan(), sourceFeb = src.getFeb(), sourceMar = src.getMar();
                String sourceRemarks = src.getRemarks();

                // Update all linked HRSGs with the GT's values
                for (UUID hrsgId : linkedHrsgIds) {
                    Optional<CPPSteamAssetsOperationalHours> hrsgOpt =
                            steamRepository.findBySteamAssetFkIdAndPlantFkIdAndAopYear(hrsgId, plantId, financialYear);
                    if (hrsgOpt.isPresent()) {
                        CPPSteamAssetsOperationalHours hrsg = hrsgOpt.get();
                        // HMD exception: HRSG operational hours are independent of GT
                        if (isHmdSiteOrPlant(hrsg.getSiteFkId(), hrsg.getPlantFkId())) {
                            logger.info("[Sync] Skipping HRSG {} — HMD site keeps operational hours independent of GT {}",
                                    hrsgId, gtAssetId);
                            continue;
                        }
                        hrsg.setApr(sourceApr); hrsg.setMay(sourceMay); hrsg.setJun(sourceJun);
                        hrsg.setJul(sourceJul); hrsg.setAug(sourceAug); hrsg.setSep(sourceSep);
                        hrsg.setOct(sourceOct); hrsg.setNov(sourceNov); hrsg.setDec(sourceDec);
                        hrsg.setJan(sourceJan); hrsg.setFeb(sourceFeb); hrsg.setMar(sourceMar);
                        hrsg.setRemarks(sourceRemarks);
                        hrsg.setUpdatedDate(LocalDateTime.now());
                        steamRepository.save(hrsg);
                        cascadeCount++;
                        // Record this HRSG as changed so steam→steam children can pick up the new values
                        if (syncedSteamKeys != null) {
                            syncedSteamKeys.add(plantId + ":" + hrsgId);
                        }
                        logger.info("[Sync] Updated HRSG {} to match GT {} values", hrsgId, gtAssetId);
                    } else {
                        logger.warn("[Sync] No operational hours record found for HRSG {} plant {} year {}",
                                hrsgId, plantId, financialYear);
                    }
                }
            }
        }

        return cascadeCount;
    }

    /**
     * Sync operational hours from a parent steam asset to its linked child steam
     * assets — one-way, via CPPSteamGenerationAsset.LinkedSteamAsset_FK_ID.
     * Example: AUXBOIL1_LP STEAM follows AUXBOIL1_HP STEAM / AUXBOIL1_SHP STEAM.
     * Editing a child steam asset directly does NOT cascade back to the parent.
     *
     * Steps:
     *  1. Build the set of "changed" steam assets for this request — every steam
     *     row submitted in payload.steamResponse, plus any HRSG that was just
     *     cascade-synced from a GT (passed in via gtSyncedSteamKeys).
     *  2. For each changed asset, resolve its effective monthly values from the
     *     CURRENT database row. Reading the DB (rather than the request DTO) is
     *     deliberate: modified parents were already saved, GT-synced HRSGs were
     *     just overwritten, and linked children whose submitted values were
     *     skipped keep their synced values — so the DB always holds the truth.
     *  3. Find child steam assets via LinkedSteamAsset_FK_ID and copy the parent's
     *     Apr–Mar hours + remarks into each child's CPPSteamAssetsOperationalHours row.
     *  4. Enqueue each updated child so multi-level chains (child → grandchild)
     *     propagate within the same request. Iteration is capped to guard against
     *     circular links; writes are idempotent so re-processing is harmless.
     */
    private int syncLinkedSteamOperationalHours(JMDOperationalHoursRequestDTO payload, String financialYear,
                                                Set<String> gtSyncedSteamKeys) {
        int cascadeCount = 0;

        // ── Step 1: seed the work queue with changed steam assets ──────────────
        // Key format: "plantId:assetFkId" (same convention as the GT→HRSG sync).
        Set<String> queue = new HashSet<>();
        if (payload.getSteamResponse() != null) {
            for (CPPAssetOperationalHoursResponseDto dto : payload.getSteamResponse()) {
                if (dto.getAssetFkId() != null && dto.getPlantFkId() != null) {
                    queue.add(dto.getPlantFkId() + ":" + dto.getAssetFkId());
                }
            }
        }
        if (gtSyncedSteamKeys != null) {
            queue.addAll(gtSyncedSteamKeys);
        }
        if (queue.isEmpty()) {
            return 0;
        }

        // ── Steps 2–4: propagate parent → child, level by level ────────────────
        // Cap iterations so a circular link (A→B→A) cannot loop forever.
        final int MAX_ITERATIONS = 10;
        for (int iteration = 0; iteration < MAX_ITERATIONS && !queue.isEmpty(); iteration++) {
            Set<String> nextQueue = new HashSet<>();

            for (String key : queue) {
                String[] parts = key.split(":", 2);
                if (parts.length != 2) continue;
                UUID plantId;
                UUID steamAssetId;
                try {
                    plantId = UUID.fromString(parts[0]);
                    steamAssetId = UUID.fromString(parts[1]);
                } catch (IllegalArgumentException ex) {
                    logger.warn("[Steam Sync] Malformed queue key {}", key);
                    continue;
                }

                // Step 2: parent's effective values = its current DB row
                Optional<CPPSteamAssetsOperationalHours> parentOpt =
                        steamRepository.findBySteamAssetFkIdAndPlantFkIdAndAopYear(steamAssetId, plantId, financialYear);
                if (parentOpt.isEmpty()) {
                    logger.warn("[Steam Sync] No operational hours record for parent steam asset {} plant {} year {}",
                            steamAssetId, plantId, financialYear);
                    continue;
                }
                CPPSteamAssetsOperationalHours parent = parentOpt.get();

                // Step 3: find child steam assets linked to this parent
                List<UUID> childIds;
                try {
                    childIds = cppSteamGenerationAssetRepository
                            .findByLinkedSteamAssetFkIdAndCppPlantFkId(steamAssetId, plantId)
                            .stream()
                            .map(CppSteamGenerationAsset::getAssetId)
                            .collect(Collectors.toList());
                } catch (Exception ex) {
                    logger.warn("[Steam Sync] Could not query linked steam assets for {} plant {}: {}",
                            steamAssetId, plantId, ex.getMessage());
                    continue;
                }
                if (childIds == null || childIds.isEmpty()) continue;

                for (UUID childId : childIds) {
                    Optional<CPPSteamAssetsOperationalHours> childOpt =
                            steamRepository.findBySteamAssetFkIdAndPlantFkIdAndAopYear(childId, plantId, financialYear);
                    if (childOpt.isPresent()) {
                        CPPSteamAssetsOperationalHours child = childOpt.get();
                        child.setApr(parent.getApr());  child.setMay(parent.getMay());  child.setJun(parent.getJun());
                        child.setJul(parent.getJul());  child.setAug(parent.getAug());  child.setSep(parent.getSep());
                        child.setOct(parent.getOct());  child.setNov(parent.getNov());  child.setDec(parent.getDec());
                        child.setJan(parent.getJan());  child.setFeb(parent.getFeb());  child.setMar(parent.getMar());
                        child.setRemarks(parent.getRemarks());
                        child.setUpdatedDate(LocalDateTime.now());
                        steamRepository.save(child);
                        cascadeCount++;
                        logger.info("[Steam Sync] Updated steam asset {} to match parent steam asset {} values",
                                childId, steamAssetId);
                    } else {
                        logger.warn("[Steam Sync] No operational hours record found for steam asset {} plant {} year {}",
                                childId, plantId, financialYear);
                    }

                    // Step 4: enqueue the child — if it is itself a parent, its own
                    // children get the propagated values on the next iteration.
                    nextQueue.add(plantId + ":" + childId);
                }
            }

            queue = nextQueue;
            if (iteration == MAX_ITERATIONS - 1 && !queue.isEmpty()) {
                logger.warn("[Steam Sync] Hit iteration cap ({}); possible circular LinkedSteamAsset_FK_ID chain", MAX_ITERATIONS);
            }
        }

        return cascadeCount;
    }

    @Override
    public byte[] exportPowerOperationalHours(List<UUID> plantIds, String financialYear) {
        logger.info("[Export Power] Exporting power operational hours for plantIds: {}, financialYear: {}", plantIds, financialYear);
        
        try {
            AOPMessageVM response = getOperationalHoursForPlants(plantIds, financialYear);
            
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) response.getData();
            
            @SuppressWarnings("unchecked")
            List<CPPAssetOperationalHoursResponseDto> powerData = 
                (List<CPPAssetOperationalHoursResponseDto>) data.get("PowerOperationalHours");
            
            @SuppressWarnings("unchecked")
            List<CPPAssetOperationalHoursResponseDto> importData = 
                (List<CPPAssetOperationalHoursResponseDto>) data.get("ImportOperationalHours");
            
            // Merge Import data into Power export (frontend merges them too)
            List<CPPAssetOperationalHoursResponseDto> combinedData = new ArrayList<>();
            if (powerData != null) combinedData.addAll(powerData);
            if (importData != null) combinedData.addAll(importData);
            powerData = combinedData;
            
            logger.info("[Export Power] Received {} power assets, {} import assets from GET service", 
                powerData != null ? powerData.size() : 0, importData != null ? importData.size() : 0);
            
            // Log all asset names for debugging
            if (powerData != null && !powerData.isEmpty()) {
                logger.debug("[Export Power] Asset list before sorting:");
                for (int i = 0; i < powerData.size(); i++) {
                    CPPAssetOperationalHoursResponseDto asset = powerData.get(i);
                    logger.debug("[Export Power]   [{}] Plant: {}, AssetType: {}, AssetName: {}, ID: {}", 
                        i + 1, asset.getPlantName(), asset.getAssetType(), asset.getAssetName(), asset.getId());
                }
            }
            
            // Sort by plantName first, then by assetType
            if (powerData != null && !powerData.isEmpty()) {
                int beforeSort = powerData.size();
                powerData.sort(Comparator
                    .comparing(CPPAssetOperationalHoursResponseDto::getPlantName, 
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                    .thenComparing(CPPAssetOperationalHoursResponseDto::getAssetType, 
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
                int afterSort = powerData.size();
                logger.info("[Export Power] Sorted {} power assets by plantName and assetType (before: {}, after: {})", 
                    afterSort, beforeSort, afterSort);
                
                if (beforeSort != afterSort) {
                    logger.error("[Export Power] WARNING: Asset count changed during sorting! Before: {}, After: {}", 
                        beforeSort, afterSort);
                }
            }
            
            logger.info("[Export Power] Generating Excel for {} power assets", powerData != null ? powerData.size() : 0);
            
            return generateExcel(powerData, "Power Operational Hours", financialYear);
            
        } catch (Exception e) {
            logger.error("[Export Power] Error exporting power operational hours: {}", e.getMessage(), e);
            return null;
        }
    }

    @Override
    public byte[] exportSteamOperationalHours(List<UUID> plantIds, String financialYear) {
        logger.info("[Export Steam] Exporting steam operational hours for plantIds: {}, financialYear: {}", plantIds, financialYear);
        
        try {
            AOPMessageVM response = getOperationalHoursForPlants(plantIds, financialYear);
            
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) response.getData();
            
            @SuppressWarnings("unchecked")
            List<CPPAssetOperationalHoursResponseDto> steamData = 
                (List<CPPAssetOperationalHoursResponseDto>) data.get("SteamOperationalHours");
            
            // Sort by plantName first, then by assetType
            if (steamData != null && !steamData.isEmpty()) {
                steamData.sort(Comparator
                    .comparing(CPPAssetOperationalHoursResponseDto::getPlantName, 
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                    .thenComparing(CPPAssetOperationalHoursResponseDto::getAssetType, 
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
                logger.debug("[Export Steam] Sorted {} steam assets by plantName and assetType", steamData.size());
            }
            
            logger.info("[Export Steam] Generating Excel for {} steam assets", steamData != null ? steamData.size() : 0);
            
            return generateExcel(steamData, "Steam Operational Hours", financialYear);
            
        } catch (Exception e) {
            logger.error("[Export Steam] Error exporting steam operational hours: {}", e.getMessage(), e);
            return null;
        }
    }

    private byte[] generateExcel(List<CPPAssetOperationalHoursResponseDto> dataList, String sheetName, String financialYear) throws Exception {
        logger.info("[Excel Generation] Creating workbook for sheet: {} with {} records", sheetName, dataList != null ? dataList.size() : 0);
        
        if (dataList != null && !dataList.isEmpty()) {
            logger.debug("[Excel Generation] Assets to be written to Excel:");
            for (int i = 0; i < dataList.size(); i++) {
                CPPAssetOperationalHoursResponseDto asset = dataList.get(i);
                logger.debug("[Excel Generation]   [{}] Plant: {}, AssetType: {}, AssetName: {}", 
                    i + 1, asset.getPlantName(), asset.getAssetType(), asset.getAssetName());
            }
        }
        
        // Calculate total available hours per month based on financial year
        Map<String, Double> totalHoursByMonth = calculateTotalAvailableHours(financialYear);
        
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet(sheetName);
        CellStyle headerStyle = createHeaderStyle(workbook);
        CellStyle dataStyle = createDataStyle(workbook);
        CellStyle remarksStyle = createRemarksStyle(workbook);

        String startYearSuffix = financialYear.substring(2, 4);
        String endYearSuffix = financialYear.substring(5, 7);
        
        int currentRow = 0;
        int col = 0;

        // Create top header row (Row 0) with merged cells for months
        Row topHeaderRow = sheet.createRow(currentRow++);
        col = 0;
        
        // Static columns that span both rows
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Asset Name", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Asset Type", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Plant Name", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Utility Distributed", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Distributed SAP Code", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Utility Generated", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Generated Utility Code", headerStyle);
        col++;
        
        // Month headers (each month spans 2 columns: Shutdown Hrs, Operational Hrs)
        String[] months = {"Apr-" + startYearSuffix, "May-" + startYearSuffix, "Jun-" + startYearSuffix, "Jul-" + startYearSuffix,
                "Aug-" + startYearSuffix, "Sep-" + startYearSuffix, "Oct-" + startYearSuffix, "Nov-" + startYearSuffix,
                "Dec-" + startYearSuffix, "Jan-" + endYearSuffix, "Feb-" + endYearSuffix, "Mar-" + endYearSuffix};
        
        int monthStartCol = col;
        for (String month : months) {
            createMergedHeaderCell(sheet, topHeaderRow, 0, 0, col, col + 1, month, headerStyle);
            col += 2;
        }
        
        int remarksCol = col;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Remarks", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "id", headerStyle);
        int idCol = col;
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "assetFkId", headerStyle);
        int assetFkIdCol = col;
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "assetCategory", headerStyle);
        int assetCategoryCol = col;
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "dataHash", headerStyle);
        int dataHashCol = col;
        col++;
        
        int totalColumns = col;
        
        // Use getRow instead of createRow to avoid destroying merged-cell styles
        // that createMergedHeaderCell already placed on row 1 for static columns (A-G)
        Row subHeaderRow = sheet.getRow(currentRow) != null
                ? sheet.getRow(currentRow) : sheet.createRow(currentRow);
        currentRow++;
        col = monthStartCol;
        
        // Sub-headers for each month (Shutdown Hrs, Operational Hrs)
        for (int i = 0; i < 12; i++) {
            Cell cell = subHeaderRow.createCell(col++);
            cell.setCellValue("Shutdown Hrs");
            cell.setCellStyle(headerStyle);
            
            cell = subHeaderRow.createCell(col++);
            cell.setCellValue("Operational Hrs");
            cell.setCellStyle(headerStyle);
        }
        
        // Create styles for locked and unlocked cells
        CellStyle lockedStyle = createLockedCellStyle(workbook);
        CellStyle unlockedStyle = createUnlockedCellStyle(workbook);
        CellStyle editableRemarksStyle = createEditableRemarksStyle(workbook);
        
        // Cache site→HMD resolution for the whole export ("siteFkId|plantFkId" → isHmd)
        Map<String, Boolean> siteHmdCache = new HashMap<>();

        // Data rows
        int rowCount = 0;
        for (CPPAssetOperationalHoursResponseDto dto : dataList) {
            rowCount++;
            int excelRowNum = currentRow + 1; // Excel row number (1-indexed)
            Row row = sheet.createRow(currentRow++);
            col = 0;
            logger.debug("[Excel Generation] Writing row {} for asset: {}", rowCount, dto.getAssetName());

            // Only editable cells stay white/unlocked — everything else is
            // greyed/locked so users can see at a glance what can be changed.
            // Linked (dependent) assets have NO editable cells, so their entire
            // row is greyed — except HMD HRSGs, which keep independent hours.
            String hmdCacheKey = dto.getSiteFkId() + "|" + dto.getPlantFkId();
            boolean isHmd = siteHmdCache.computeIfAbsent(hmdCacheKey,
                    k -> isHmdSiteOrPlant(dto.getSiteFkId(), dto.getPlantFkId()));
            boolean isLinkedRow = dto.getLinkedSteamAssetFkId() != null
                    || (dto.getLinkedPowerAssetFkId() != null && !isHmd);
            CellStyle rowDataStyle = lockedStyle;
            CellStyle shutdownCellStyle = isLinkedRow ? lockedStyle : unlockedStyle;

            createCell(row, col++, dto.getAssetName(), rowDataStyle);
            createCell(row, col++, dto.getAssetType(), rowDataStyle);
            createCell(row, col++, dto.getPlantName(), rowDataStyle);
            createCell(row, col++, dto.getUtilityDistributed(), rowDataStyle);
            createCell(row, col++, dto.getDistributedSapCode(), rowDataStyle);
            createCell(row, col++, dto.getUtilityGenerated(), rowDataStyle);
            createCell(row, col++, dto.getGeneratedUtilityCode(), rowDataStyle);

            // Monthly hours with formulas (convert operational to shutdown for export)
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getApr(), totalHoursByMonth.get("apr")), totalHoursByMonth.get("apr"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getMay(), totalHoursByMonth.get("may")), totalHoursByMonth.get("may"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getJun(), totalHoursByMonth.get("jun")), totalHoursByMonth.get("jun"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getJul(), totalHoursByMonth.get("jul")), totalHoursByMonth.get("jul"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getAug(), totalHoursByMonth.get("aug")), totalHoursByMonth.get("aug"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getSep(), totalHoursByMonth.get("sep")), totalHoursByMonth.get("sep"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getOct(), totalHoursByMonth.get("oct")), totalHoursByMonth.get("oct"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getNov(), totalHoursByMonth.get("nov")), totalHoursByMonth.get("nov"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getDec(), totalHoursByMonth.get("dec")), totalHoursByMonth.get("dec"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getJan(), totalHoursByMonth.get("jan")), totalHoursByMonth.get("jan"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getFeb(), totalHoursByMonth.get("feb")), totalHoursByMonth.get("feb"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, convertOperationalToShutdown(dto.getMar(), totalHoursByMonth.get("mar")), totalHoursByMonth.get("mar"), excelRowNum, shutdownCellStyle, lockedStyle);
            col += 2;

            createCell(row, col++, dto.getRemarks(), isLinkedRow ? lockedStyle : editableRemarksStyle);
            createCell(row, col++, dto.getId() != null ? dto.getId().toString() : "", rowDataStyle);
            createCell(row, col++, dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "", rowDataStyle);
            createCell(row, col++, dto.getAssetCategory(), rowDataStyle);

            // Generate and store hashcode from operational hours + remarks
            String dataHash = generateOperationalHoursHash(dto);
            createCell(row, col++, dataHash, rowDataStyle);
        }

        // Hide ID columns and hashcode column
        sheet.setColumnHidden(idCol, true);
        sheet.setColumnHidden(assetFkIdCol, true);
        sheet.setColumnHidden(assetCategoryCol, true);
        sheet.setColumnHidden(dataHashCol, true);

        // Auto-size columns
        for (int i = 0; i < totalColumns; i++) {
            if (i == remarksCol) {
                sheet.setColumnWidth(i, 8000);
                continue;
            }
            sheet.autoSizeColumn(i);
        }
        

        // Apply sheet protection while enabling AutoFilter on sub-header row (row 1),
        // sorting, selecting locked/unlocked cells (for copy-paste), and column/row resizing
        ExcelStyles.applySheetProtectionWithAutoFilter(sheet, 1, totalColumns);

        // POI writes formula cells without cached results — force Excel to
        // recalculate on open so Operational Hrs shows values immediately
        // and updates when Shutdown Hrs cells are edited.
        ((XSSFWorkbook) workbook).setForceFormulaRecalculation(true);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();
        
        logger.info("[Excel Generation] Successfully generated Excel with {} data rows (expected: {}, actual rows written: {})", 
            dataList.size(), dataList.size(), rowCount);
        
        if (dataList.size() != rowCount) {
            logger.error("[Excel Generation] ERROR: Mismatch between expected rows ({}) and actual rows written ({})", 
                dataList.size(), rowCount);
        }
        
        return outputStream.toByteArray();
    }
    
    /**
     * Generate error Excel file with Status and Comment columns for failed records
     */
    private byte[] generateErrorExcel(List<CPPAssetOperationalHoursResponseDto> dataList, List<String> failureReasons, String sheetName, String financialYear) throws Exception {
        logger.info("[Error Excel Generation] Creating error workbook for sheet: {} with {} failed records", sheetName, dataList != null ? dataList.size() : 0);
        
        Map<String, Double> totalHoursByMonth = calculateTotalAvailableHours(financialYear);
        
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet(sheetName);
        CellStyle headerStyle = createHeaderStyle(workbook);
        CellStyle dataStyle = createDataStyle(workbook);
        CellStyle remarksStyle = createRemarksStyle(workbook);
        CellStyle errorStyle = createErrorCellStyle(workbook);

        String startYearSuffix = financialYear.substring(2, 4);
        String endYearSuffix = financialYear.substring(5, 7);
        
        int currentRow = 0;
        int col = 0;

        // Create top header row (Row 0) with merged cells for months
        Row topHeaderRow = sheet.createRow(currentRow++);
        col = 0;
        
        // Static columns that span both rows
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Asset Name", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Asset Type", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Plant Name", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Utility Distributed", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Distributed SAP Code", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Utility Generated", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Generated Utility Code", headerStyle);
        col++;
        
        // Month headers
        String[] months = {"Apr-" + startYearSuffix, "May-" + startYearSuffix, "Jun-" + startYearSuffix, "Jul-" + startYearSuffix,
                "Aug-" + startYearSuffix, "Sep-" + startYearSuffix, "Oct-" + startYearSuffix, "Nov-" + startYearSuffix,
                "Dec-" + startYearSuffix, "Jan-" + endYearSuffix, "Feb-" + endYearSuffix, "Mar-" + endYearSuffix};
        
        int monthStartCol = col;
        for (String month : months) {
            createMergedHeaderCell(sheet, topHeaderRow, 0, 0, col, col + 1, month, headerStyle);
            col += 2;
        }
        
        int remarksCol = col;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Remarks", headerStyle);
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "id", headerStyle);
        int idCol = col;
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "assetFkId", headerStyle);
        int assetFkIdCol = col;
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "assetCategory", headerStyle);
        int assetCategoryCol = col;
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "dataHash", headerStyle);
        int dataHashCol = col;
        col++;
        
        // Add Status and Comment columns for error file
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Status", headerStyle);
        int statusCol = col;
        col++;
        createMergedHeaderCell(sheet, topHeaderRow, 0, 1, col, col, "Comment", headerStyle);
        int commentCol = col;
        col++;
        
        int totalColumns = col;
        
        // Use getRow instead of createRow to preserve merged-cell styles on row 1
        Row subHeaderRow = sheet.getRow(currentRow) != null
                ? sheet.getRow(currentRow) : sheet.createRow(currentRow);
        currentRow++;
        col = monthStartCol;
        
        for (int i = 0; i < 12; i++) {
            Cell cell = subHeaderRow.createCell(col++);
            cell.setCellValue("Shutdown Hrs");
            cell.setCellStyle(headerStyle);
            
            cell = subHeaderRow.createCell(col++);
            cell.setCellValue("Operational Hrs");
            cell.setCellStyle(headerStyle);
        }
        
        // Data rows
        int rowCount = 0;
        for (int i = 0; i < dataList.size(); i++) {
            CPPAssetOperationalHoursResponseDto dto = dataList.get(i);
            String errorComment = failureReasons.get(i);
            rowCount++;
            int excelRowNum = currentRow + 1;
            Row row = sheet.createRow(currentRow++);
            col = 0;
            logger.debug("[Error Excel Generation] Writing error row {} for asset: {} - {}", rowCount, dto.getAssetName(), errorComment);

            createCell(row, col++, dto.getAssetName(), dataStyle);
            createCell(row, col++, dto.getAssetType(), dataStyle);
            createCell(row, col++, dto.getPlantName(), dataStyle);
            createCell(row, col++, dto.getUtilityDistributed(), dataStyle);
            createCell(row, col++, dto.getDistributedSapCode(), dataStyle);
            createCell(row, col++, dto.getUtilityGenerated(), dataStyle);
            createCell(row, col++, dto.getGeneratedUtilityCode(), dataStyle);
            
            // Monthly hours
            setMonthCellValuesWithFormulas(row, col, dto.getApr(), totalHoursByMonth.get("apr"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getMay(), totalHoursByMonth.get("may"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getJun(), totalHoursByMonth.get("jun"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getJul(), totalHoursByMonth.get("jul"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getAug(), totalHoursByMonth.get("aug"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getSep(), totalHoursByMonth.get("sep"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getOct(), totalHoursByMonth.get("oct"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getNov(), totalHoursByMonth.get("nov"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getDec(), totalHoursByMonth.get("dec"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getJan(), totalHoursByMonth.get("jan"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getFeb(), totalHoursByMonth.get("feb"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            setMonthCellValuesWithFormulas(row, col, dto.getMar(), totalHoursByMonth.get("mar"), excelRowNum, dataStyle, dataStyle);
            col += 2;
            
            createCell(row, col++, dto.getRemarks(), remarksStyle);
            createCell(row, col++, dto.getId() != null ? dto.getId().toString() : "", dataStyle);
            createCell(row, col++, dto.getAssetFkId() != null ? dto.getAssetFkId().toString() : "", dataStyle);
            createCell(row, col++, dto.getAssetCategory(), dataStyle);
            
            // Generate and store hashcode
            String dataHash = generateOperationalHoursHash(dto);
            createCell(row, col++, dataHash, dataStyle);
            
            // Status column - mark as Failed
            createCell(row, col++, "Failed", errorStyle);
            
            // Comment column - show failure reason
            createCell(row, col++, errorComment, errorStyle);
        }

        // Hide ID columns and hashcode column
        sheet.setColumnHidden(idCol, true);
        sheet.setColumnHidden(assetFkIdCol, true);
        sheet.setColumnHidden(assetCategoryCol, true);
        sheet.setColumnHidden(dataHashCol, true);

        // Auto-size columns
        for (int i = 0; i < totalColumns; i++) {
            if (i == remarksCol || i == commentCol) {
                sheet.setColumnWidth(i, 8000);
                continue;
            }
            sheet.autoSizeColumn(i);
        }

        // Protect sheet – allow filtering, sorting, selecting/copying, and column resizing
        ExcelStyles.applySheetProtectionWithAutoFilter(sheet, 1, totalColumns);

        // Force recalculation on open so formula cells (Operational Hrs) show values
        ((XSSFWorkbook) workbook).setForceFormulaRecalculation(true);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();
        
        logger.info("[Error Excel Generation] Successfully generated error Excel with {} failed records", dataList.size());
        
        return outputStream.toByteArray();
    }
    
    private Map<String, Double> calculateTotalAvailableHours(String financialYear) {
        Map<String, Double> totalHours = new LinkedHashMap<>();
        
        String[] parts = financialYear.split("-");
        int startYear = Integer.parseInt(parts[0]);
        int endYear = startYear + 1;
        
        totalHours.put("apr", (double) getDaysInMonth(4, startYear) * 24);
        totalHours.put("may", (double) getDaysInMonth(5, startYear) * 24);
        totalHours.put("jun", (double) getDaysInMonth(6, startYear) * 24);
        totalHours.put("jul", (double) getDaysInMonth(7, startYear) * 24);
        totalHours.put("aug", (double) getDaysInMonth(8, startYear) * 24);
        totalHours.put("sep", (double) getDaysInMonth(9, startYear) * 24);
        totalHours.put("oct", (double) getDaysInMonth(10, startYear) * 24);
        totalHours.put("nov", (double) getDaysInMonth(11, startYear) * 24);
        totalHours.put("dec", (double) getDaysInMonth(12, startYear) * 24);
        totalHours.put("jan", (double) getDaysInMonth(1, endYear) * 24);
        totalHours.put("feb", (double) getDaysInMonth(2, endYear) * 24);
        totalHours.put("mar", (double) getDaysInMonth(3, endYear) * 24);
        
        return totalHours;
    }
    
    private int getDaysInMonth(int month, int year) {
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        calendar.set(year, month - 1, 1);
        return calendar.getActualMaximum(java.util.Calendar.DAY_OF_MONTH);
    }
    

    private void createMergedHeaderCell(Sheet sheet, Row row, int rowStart, int rowEnd, 
                                       int colStart, int colEnd, String value, CellStyle style) {
        if (rowStart != rowEnd || colStart != colEnd) {
            sheet.addMergedRegion(new CellRangeAddress(rowStart, rowEnd, colStart, colEnd));
        }
        
        Cell cell = row.createCell(colStart);
        cell.setCellValue(value);
        cell.setCellStyle(style);
        
        for (int r = rowStart; r <= rowEnd; r++) {
            Row currentRow = sheet.getRow(r);
            if (currentRow == null) {
                currentRow = sheet.createRow(r);
            }
            for (int c = colStart; c <= colEnd; c++) {
                Cell currentCell = currentRow.getCell(c);
                if (currentCell == null) {
                    currentCell = currentRow.createCell(c);
                }
                currentCell.setCellStyle(style);
            }
        }
    }

    private void createCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value != null ? value : "");
        cell.setCellStyle(style);
    }

    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    private CellStyle createDataStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        return style;
    }

    private CellStyle createRemarksStyle(Workbook workbook) {
        CellStyle style = createDataStyle(workbook);
        style.setWrapText(true);
        return style;
    }
    
    private CellStyle createEditableRemarksStyle(Workbook workbook) {
        CellStyle style = createDataStyle(workbook);
        style.setWrapText(true);
        style.setLocked(false);
        return style;
    }
    
    private CellStyle createLockedCellStyle(Workbook workbook) {
        CellStyle style = createDataStyle(workbook);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setLocked(true);
        return style;
    }
    
    private CellStyle createUnlockedCellStyle(Workbook workbook) {
        CellStyle style = createDataStyle(workbook);
        style.setLocked(false);
        return style;
    }
    
    private CellStyle createErrorCellStyle(Workbook workbook) {
        CellStyle style = createDataStyle(workbook);
        Font font = workbook.createFont();
        font.setColor(IndexedColors.RED.getIndex());
        font.setBold(true);
        style.setFont(font);
        style.setWrapText(true);
        return style;
    }
    
    private void setMonthCellValuesWithFormulas(Row row, int startCol, Double shutdownHours, Double totalHours, int rowNum, CellStyle unlockedStyle, CellStyle lockedStyle) {
        // Shutdown Hrs cell - editable, with validation
        Cell shutdownCell = row.createCell(startCol);
        if (shutdownHours != null) {
            shutdownCell.setCellValue(shutdownHours);
        } else {
            // Leave truly blank (not "") so the Operational Hrs formula
            // (total - shutdownCell) evaluates numerically instead of #VALUE!
            shutdownCell.setBlank();
        }
        shutdownCell.setCellStyle(unlockedStyle);
        
        // Operational Hrs cell - formula-based, locked
        Cell operationalCell = row.createCell(startCol + 1);
        String colLetter = getCellColumnLetter(startCol);
        // Formula: Operational Hrs = Total Available Hours - Shutdown Hrs
        // Without = sign (POI adds it automatically)
        String formula = String.valueOf(totalHours != null ? totalHours.intValue() : 0) + "-" + colLetter + rowNum;
        operationalCell.setCellFormula(formula);
        operationalCell.setCellStyle(lockedStyle);
    }
    
    private String getCellColumnLetter(int col) {
        StringBuilder result = new StringBuilder();
        col++; // Convert to 1-based indexing
        while (col > 0) {
            col--;
            result.insert(0, (char) ('A' + col % 26));
            col /= 26;
        }
        return result.toString();
    }
    
    /**
     * Generate hashcode from operational hours data (Apr-Mar) and remarks
     * This is used to detect if data has changed during import
     */
    private String generateOperationalHoursHash(CPPAssetOperationalHoursResponseDto dto) {
        try {
            StringBuilder dataToHash = new StringBuilder();
            
            // Append all monthly operational hours
            dataToHash.append(dto.getApr() != null ? dto.getApr().toString() : "null").append("|");
            dataToHash.append(dto.getMay() != null ? dto.getMay().toString() : "null").append("|");
            dataToHash.append(dto.getJun() != null ? dto.getJun().toString() : "null").append("|");
            dataToHash.append(dto.getJul() != null ? dto.getJul().toString() : "null").append("|");
            dataToHash.append(dto.getAug() != null ? dto.getAug().toString() : "null").append("|");
            dataToHash.append(dto.getSep() != null ? dto.getSep().toString() : "null").append("|");
            dataToHash.append(dto.getOct() != null ? dto.getOct().toString() : "null").append("|");
            dataToHash.append(dto.getNov() != null ? dto.getNov().toString() : "null").append("|");
            dataToHash.append(dto.getDec() != null ? dto.getDec().toString() : "null").append("|");
            dataToHash.append(dto.getJan() != null ? dto.getJan().toString() : "null").append("|");
            dataToHash.append(dto.getFeb() != null ? dto.getFeb().toString() : "null").append("|");
            dataToHash.append(dto.getMar() != null ? dto.getMar().toString() : "null").append("|");
            
            // Append remarks
            dataToHash.append(dto.getRemarks() != null ? dto.getRemarks() : "null");
            
            // Generate SHA-256 hash
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(dataToHash.toString().getBytes("UTF-8"));
            
            // Convert to hex string
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            
            return hexString.toString();
        } catch (Exception e) {
            logger.error("[Hash Generation] Error generating hash: {}", e.getMessage(), e);
            return "";
        }
    }
    
    /**
     * Check if the imported record has been modified compared to DB
     * Returns true if data or remarks have changed
     */
    private boolean isRecordModified(CPPAssetOperationalHoursResponseDto dto, Map<String, Double> totalHoursByMonth) {
        try {
            if (dto.getId() == null) {
                return true; // New record, treat as modified
            }

            Double dbApr = null, dbMay = null, dbJun = null, dbJul = null, dbAug = null, dbSep = null,
                   dbOct = null, dbNov = null, dbDec = null, dbJan = null, dbFeb = null, dbMar = null;
            String dbRemarks = null;

            if ("Steam".equals(dto.getAssetCategory())) {
                var optionalEntity = steamRepository.findById(dto.getId());
                if (optionalEntity.isEmpty()) {
                    return true;
                }
                CPPSteamAssetsOperationalHours dbEntity = optionalEntity.get();
                dbApr = dbEntity.getApr();
                dbMay = dbEntity.getMay();
                dbJun = dbEntity.getJun();
                dbJul = dbEntity.getJul();
                dbAug = dbEntity.getAug();
                dbSep = dbEntity.getSep();
                dbOct = dbEntity.getOct();
                dbNov = dbEntity.getNov();
                dbDec = dbEntity.getDec();
                dbJan = dbEntity.getJan();
                dbFeb = dbEntity.getFeb();
                dbMar = dbEntity.getMar();
                dbRemarks = dbEntity.getRemarks();
            } else if ("Import".equals(dto.getAssetCategory())) {
                var optionalEntity = importRepository.findById(dto.getId());
                if (optionalEntity.isEmpty()) {
                    return true;
                }
                CPPPowerSourceOperationHours dbEntity = optionalEntity.get();
                dbApr = dbEntity.getApr();
                dbMay = dbEntity.getMay();
                dbJun = dbEntity.getJun();
                dbJul = dbEntity.getJul();
                dbAug = dbEntity.getAug();
                dbSep = dbEntity.getSep();
                dbOct = dbEntity.getOct();
                dbNov = dbEntity.getNov();
                dbDec = dbEntity.getDec();
                dbJan = dbEntity.getJan();
                dbFeb = dbEntity.getFeb();
                dbMar = dbEntity.getMar();
                dbRemarks = dbEntity.getRemarks();
            } else {
                var optionalEntity = repository.findById(dto.getId());
                if (optionalEntity.isEmpty()) {
                    return true;
                }
                CPPAssetOperationalHours dbEntity = optionalEntity.get();
                dbApr = dbEntity.getApr();
                dbMay = dbEntity.getMay();
                dbJun = dbEntity.getJun();
                dbJul = dbEntity.getJul();
                dbAug = dbEntity.getAug();
                dbSep = dbEntity.getSep();
                dbOct = dbEntity.getOct();
                dbNov = dbEntity.getNov();
                dbDec = dbEntity.getDec();
                dbJan = dbEntity.getJan();
                dbFeb = dbEntity.getFeb();
                dbMar = dbEntity.getMar();
                dbRemarks = dbEntity.getRemarks();
            }

            // Create DTO from DB entity (DB stores operational hours)
            CPPAssetOperationalHoursResponseDto dbDto = new CPPAssetOperationalHoursResponseDto();
            dbDto.setApr(dbApr);
            dbDto.setMay(dbMay);
            dbDto.setJun(dbJun);
            dbDto.setJul(dbJul);
            dbDto.setAug(dbAug);
            dbDto.setSep(dbSep);
            dbDto.setOct(dbOct);
            dbDto.setNov(dbNov);
            dbDto.setDec(dbDec);
            dbDto.setJan(dbJan);
            dbDto.setFeb(dbFeb);
            dbDto.setMar(dbMar);
            dbDto.setRemarks(dbRemarks);

            // Create a copy of imported DTO and convert shutdown hours to operational hours for fair comparison
            // DB stores operational hours, but Excel/import DTO contains shutdown hours
            CPPAssetOperationalHoursResponseDto importedDtoForHash = new CPPAssetOperationalHoursResponseDto();
            importedDtoForHash.setApr(convertShutdownToOperational(dto.getApr(), totalHoursByMonth.get("apr")));
            importedDtoForHash.setMay(convertShutdownToOperational(dto.getMay(), totalHoursByMonth.get("may")));
            importedDtoForHash.setJun(convertShutdownToOperational(dto.getJun(), totalHoursByMonth.get("jun")));
            importedDtoForHash.setJul(convertShutdownToOperational(dto.getJul(), totalHoursByMonth.get("jul")));
            importedDtoForHash.setAug(convertShutdownToOperational(dto.getAug(), totalHoursByMonth.get("aug")));
            importedDtoForHash.setSep(convertShutdownToOperational(dto.getSep(), totalHoursByMonth.get("sep")));
            importedDtoForHash.setOct(convertShutdownToOperational(dto.getOct(), totalHoursByMonth.get("oct")));
            importedDtoForHash.setNov(convertShutdownToOperational(dto.getNov(), totalHoursByMonth.get("nov")));
            importedDtoForHash.setDec(convertShutdownToOperational(dto.getDec(), totalHoursByMonth.get("dec")));
            importedDtoForHash.setJan(convertShutdownToOperational(dto.getJan(), totalHoursByMonth.get("jan")));
            importedDtoForHash.setFeb(convertShutdownToOperational(dto.getFeb(), totalHoursByMonth.get("feb")));
            importedDtoForHash.setMar(convertShutdownToOperational(dto.getMar(), totalHoursByMonth.get("mar")));
            importedDtoForHash.setRemarks(dto.getRemarks());

            // Compare hashes
            String dbHash = generateOperationalHoursHash(dbDto);
            String importedHash = generateOperationalHoursHash(importedDtoForHash);

            boolean modified = !dbHash.equals(importedHash);
            if (!modified) {
                logger.debug("[isRecordModified] Record {} unchanged - hash match", dto.getId());
            } else {
                logger.debug("[isRecordModified] Record {} modified - hash mismatch", dto.getId());
            }
            return modified;
        } catch (Exception e) {
            logger.error("[isRecordModified] Error checking if record modified for ID {}: {}", dto.getId(), e.getMessage());
            return true; // On error, assume modified to be safe
        }
    }

    private Double convertShutdownToOperational(Double shutdownHours, Double totalHours) {
        if (shutdownHours == null || totalHours == null) {
            return null;
        }
        return totalHours - shutdownHours;
    }
    
    @Override
    public AOPMessageVM importPowerOperationalHours(List<UUID> plantIds, String financialYear, MultipartFile file) {
        logger.info("[Import Power Operational Hours] Starting import for plantIds: {}, financialYear: {}", plantIds, financialYear);
        
        AOPMessageVM response = new AOPMessageVM();
        try {
            // Read Excel file and parse shutdown hours
            List<CPPAssetOperationalHoursResponseDto> excelData = readOperationalHoursExcelJMD(file.getInputStream(), financialYear);
            logger.info("[Import Power Operational Hours] Read {} records from Excel", excelData.size());
            
            // Validate and calculate operational hours
            Map<String, Double> totalHoursByMonth = calculateTotalAvailableHours(financialYear);
            List<CPPAssetOperationalHoursResponseDto> validRecords = new ArrayList<>();
            List<CPPAssetOperationalHoursResponseDto> failedRecords = new ArrayList<>();
            List<String> failureReasons = new ArrayList<>();
            int skippedCount = 0;
            
            for (CPPAssetOperationalHoursResponseDto dto : excelData) {
                // FIRST: Check if record was actually modified by user
                // Skip unchanged records - they don't need validation or saving
                if (!isRecordModified(dto, totalHoursByMonth)) {
                    skippedCount++;
                    logger.debug("[Import Power Operational Hours] Skipping unchanged record: {}", dto.getAssetName());
                    continue;
                }
                
                // SECOND: Only validate records that were actually modified
                String validationError = validateShutdownHoursData(dto, totalHoursByMonth);
                if (validationError != null) {
                    failedRecords.add(dto);
                    failureReasons.add(validationError);
                    logger.warn("[Import Power Operational Hours] Invalid record - {}: {}", dto.getAssetName(), validationError);
                } else {
                    // Clone the DTO before converting to operational hours
                    CPPAssetOperationalHoursResponseDto recordToSave = cloneDto(dto);
                    calculateOperationalHoursFromShutdown(recordToSave, totalHoursByMonth);
                    validRecords.add(recordToSave);
                }
            }
            
            logger.info("[Import Power Operational Hours] {} records unchanged (skipped), {} modified records to process", skippedCount, excelData.size() - skippedCount);
            
            // Try to save valid records and track any that fail during save
            if (!validRecords.isEmpty()) {
                try {
                    // Separate Power and Import records
                    List<CPPAssetOperationalHoursResponseDto> powerRecords = new ArrayList<>();
                    List<CPPAssetOperationalHoursResponseDto> importRecords = new ArrayList<>();
                    for (CPPAssetOperationalHoursResponseDto dto : validRecords) {
                        if ("Import".equals(dto.getAssetCategory())) {
                            importRecords.add(dto);
                        } else {
                            powerRecords.add(dto);
                        }
                    }
                    
                    JMDOperationalHoursRequestDTO payload = new JMDOperationalHoursRequestDTO();
                    payload.setPowerResponse(powerRecords);
                    payload.setImportResponse(importRecords);
                    AOPMessageVM saveResult = saveOperationalHours(plantIds, financialYear, payload);
                    
                    // Check if any records were skipped during save (missing IDs)
                    if (saveResult.getCode() == 207) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> saveData = (Map<String, Object>) saveResult.getData();
                        if (saveData != null && saveData.containsKey("skippedRecords")) {
                            @SuppressWarnings("unchecked")
                            List<String> skippedRecords = (List<String>) saveData.get("skippedRecords");
                            logger.warn("[Import Power Operational Hours] {} records skipped during save", skippedRecords.size());
                        }
                    }
                    
                    logger.info("[Import Power Operational Hours] Successfully processed {} records", validRecords.size());
                } catch (Exception e) {
                    logger.error("[Import Power Operational Hours] Error saving records: {}", e.getMessage(), e);
                    // Mark all valid records as failed if save fails, converting operational back to shutdown hours
                    for (CPPAssetOperationalHoursResponseDto failedDto : validRecords) {
                        CPPAssetOperationalHoursResponseDto originalDto = cloneDto(failedDto);
                        originalDto.setApr(convertShutdownToOperational(failedDto.getApr(), totalHoursByMonth.get("apr")));
                        originalDto.setMay(convertShutdownToOperational(failedDto.getMay(), totalHoursByMonth.get("may")));
                        originalDto.setJun(convertShutdownToOperational(failedDto.getJun(), totalHoursByMonth.get("jun")));
                        originalDto.setJul(convertShutdownToOperational(failedDto.getJul(), totalHoursByMonth.get("jul")));
                        originalDto.setAug(convertShutdownToOperational(failedDto.getAug(), totalHoursByMonth.get("aug")));
                        originalDto.setSep(convertShutdownToOperational(failedDto.getSep(), totalHoursByMonth.get("sep")));
                        originalDto.setOct(convertShutdownToOperational(failedDto.getOct(), totalHoursByMonth.get("oct")));
                        originalDto.setNov(convertShutdownToOperational(failedDto.getNov(), totalHoursByMonth.get("nov")));
                        originalDto.setDec(convertShutdownToOperational(failedDto.getDec(), totalHoursByMonth.get("dec")));
                        originalDto.setJan(convertShutdownToOperational(failedDto.getJan(), totalHoursByMonth.get("jan")));
                        originalDto.setFeb(convertShutdownToOperational(failedDto.getFeb(), totalHoursByMonth.get("feb")));
                        originalDto.setMar(convertShutdownToOperational(failedDto.getMar(), totalHoursByMonth.get("mar")));
                        failedRecords.add(originalDto);
                        failureReasons.add("Save failed: " + e.getMessage());
                    }
                }
            }
            
            // Prepare response
            if (failedRecords.isEmpty()) {
                response.setCode(200);
                if (validRecords.isEmpty() && skippedCount > 0) {
                    response.setMessage("No changes detected in imported records. All " + skippedCount + " records unchanged.");
                } else {
                    response.setMessage("All power operational hours imported successfully. " + skippedCount + " records unchanged, " + validRecords.size() + " records updated.");
                }
            } else {
                // Export only failed records to Excel file with Status and Comment columns
                byte[] failedRecordsFile = generateErrorExcel(failedRecords, failureReasons, "Power Operational Hours", financialYear);
                String base64File = java.util.Base64.getEncoder().encodeToString(failedRecordsFile);
                response.setCode(400);
                response.setMessage("Partial import: " + validRecords.size() + " saved, " + failedRecords.size() + " failed, " + skippedCount + " unchanged. Download file for details.");
                response.setData(base64File);
                logger.info("[Import Power Operational Hours] Exported {} failed records to Excel", failedRecords.size());
            }
            
            logger.info("[Import Power Operational Hours] Import completed - Unchanged: {}, Saved: {}, Failed: {}", skippedCount, validRecords.size(), failedRecords.size());
        } catch (Exception e) {
            logger.error("[Import Power Operational Hours] Error during import: {}", e.getMessage(), e);
            response.setCode(500);
            response.setMessage("Failed to import power operational hours: " + e.getMessage());
        }
        return response;
    }
    
    @Override
    public AOPMessageVM importSteamOperationalHours(List<UUID> plantIds, String financialYear, MultipartFile file) {
        logger.info("[Import Steam Operational Hours] Starting import for plantIds: {}, financialYear: {}", plantIds, financialYear);
        
        AOPMessageVM response = new AOPMessageVM();
        try {
            // Read Excel file and parse shutdown hours
            List<CPPAssetOperationalHoursResponseDto> excelData = readOperationalHoursExcelJMD(file.getInputStream(), financialYear);
            logger.info("[Import Steam Operational Hours] Read {} records from Excel", excelData.size());
            
            // Validate and calculate operational hours
            Map<String, Double> totalHoursByMonth = calculateTotalAvailableHours(financialYear);
            List<CPPAssetOperationalHoursResponseDto> validRecords = new ArrayList<>();
            List<CPPAssetOperationalHoursResponseDto> failedRecords = new ArrayList<>();
            List<String> failureReasons = new ArrayList<>();
            
            int skippedCount = 0;
            
            for (CPPAssetOperationalHoursResponseDto dto : excelData) {
                // FIRST: Check if record was actually modified by user
                // Skip unchanged records - they don't need validation or saving
                if (!isRecordModified(dto, totalHoursByMonth)) {
                    skippedCount++;
                    logger.debug("[Import Steam Operational Hours] Skipping unchanged record: {}", dto.getAssetName());
                    continue;
                }
                
                // SECOND: Only validate records that were actually modified
                String validationError = validateShutdownHoursData(dto, totalHoursByMonth);
                if (validationError != null) {
                    failedRecords.add(dto);
                    failureReasons.add(validationError);
                    logger.warn("[Import Steam Operational Hours] Invalid record - {}: {}", dto.getAssetName(), validationError);
                } else {
                    // Clone the DTO before converting to operational hours
                    CPPAssetOperationalHoursResponseDto recordToSave = cloneDto(dto);
                    calculateOperationalHoursFromShutdown(recordToSave, totalHoursByMonth);
                    validRecords.add(recordToSave);
                }
            }
            
            logger.info("[Import Steam Operational Hours] {} records unchanged (skipped), {} modified records to process", skippedCount, excelData.size() - skippedCount);
            
            // Try to save valid records and track any that fail during save
            if (!validRecords.isEmpty()) {
                try {
                    JMDOperationalHoursRequestDTO payload = new JMDOperationalHoursRequestDTO();
                    payload.setSteamResponse(validRecords);
                    AOPMessageVM saveResult = saveOperationalHours(plantIds, financialYear, payload);
                    
                    // Check if any records were skipped during save (missing IDs)
                    if (saveResult.getCode() == 207) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> saveData = (Map<String, Object>) saveResult.getData();
                        if (saveData != null && saveData.containsKey("skippedRecords")) {
                            @SuppressWarnings("unchecked")
                            List<String> skippedRecords = (List<String>) saveData.get("skippedRecords");
                            logger.warn("[Import Steam Operational Hours] {} records skipped during save", skippedRecords.size());
                        }
                    }
                    
                    logger.info("[Import Steam Operational Hours] Successfully processed {} records", validRecords.size());
                } catch (Exception e) {
                    logger.error("[Import Steam Operational Hours] Error saving records: {}", e.getMessage(), e);
                    // Mark all valid records as failed if save fails, converting operational back to shutdown hours
                    for (CPPAssetOperationalHoursResponseDto failedDto : validRecords) {
                        CPPAssetOperationalHoursResponseDto originalDto = cloneDto(failedDto);
                        originalDto.setApr(convertShutdownToOperational(failedDto.getApr(), totalHoursByMonth.get("apr")));
                        originalDto.setMay(convertShutdownToOperational(failedDto.getMay(), totalHoursByMonth.get("may")));
                        originalDto.setJun(convertShutdownToOperational(failedDto.getJun(), totalHoursByMonth.get("jun")));
                        originalDto.setJul(convertShutdownToOperational(failedDto.getJul(), totalHoursByMonth.get("jul")));
                        originalDto.setAug(convertShutdownToOperational(failedDto.getAug(), totalHoursByMonth.get("aug")));
                        originalDto.setSep(convertShutdownToOperational(failedDto.getSep(), totalHoursByMonth.get("sep")));
                        originalDto.setOct(convertShutdownToOperational(failedDto.getOct(), totalHoursByMonth.get("oct")));
                        originalDto.setNov(convertShutdownToOperational(failedDto.getNov(), totalHoursByMonth.get("nov")));
                        originalDto.setDec(convertShutdownToOperational(failedDto.getDec(), totalHoursByMonth.get("dec")));
                        originalDto.setJan(convertShutdownToOperational(failedDto.getJan(), totalHoursByMonth.get("jan")));
                        originalDto.setFeb(convertShutdownToOperational(failedDto.getFeb(), totalHoursByMonth.get("feb")));
                        originalDto.setMar(convertShutdownToOperational(failedDto.getMar(), totalHoursByMonth.get("mar")));
                        failedRecords.add(originalDto);
                        failureReasons.add("Save failed: " + e.getMessage());
                    }
                }
            }
            
            // Prepare response
            if (failedRecords.isEmpty()) {
                response.setCode(200);
                if (validRecords.isEmpty() && skippedCount > 0) {
                    response.setMessage("No changes detected in imported records. All " + skippedCount + " records unchanged.");
                } else {
                    response.setMessage("All steam operational hours imported successfully. " + skippedCount + " records unchanged, " + validRecords.size() + " records updated.");
                }
            } else {
                // Export only failed records to Excel file with Status and Comment columns
                byte[] failedRecordsFile = generateErrorExcel(failedRecords, failureReasons, "Steam Operational Hours", financialYear);
                String base64File = java.util.Base64.getEncoder().encodeToString(failedRecordsFile);
                response.setCode(400);
                response.setMessage("Partial import: " + validRecords.size() + " saved, " + failedRecords.size() + " failed, " + skippedCount + " unchanged. Download file for details.");
                response.setData(base64File);
                logger.info("[Import Steam Operational Hours] Exported {} failed records to Excel", failedRecords.size());
            }
            
            logger.info("[Import Steam Operational Hours] Import completed - Unchanged: {}, Saved: {}, Failed: {}", skippedCount, validRecords.size(), failedRecords.size());
        } catch (Exception e) {
            logger.error("[Import Steam Operational Hours] Error during import: {}", e.getMessage(), e);
            response.setCode(500);
            response.setMessage("Failed to import steam operational hours: " + e.getMessage());
        }
        return response;
    }
    
    private List<CPPAssetOperationalHoursResponseDto> readOperationalHoursExcelJMD(InputStream inputStream, String financialYear) throws Exception {
        List<CPPAssetOperationalHoursResponseDto> dataList = new ArrayList<>();
        
        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Iterator<Row> rowIterator = sheet.iterator();
            
            // Skip both header rows (top header and sub-header)
            if (rowIterator.hasNext()) {
                rowIterator.next(); // Skip top header row
            }
            if (rowIterator.hasNext()) {
                rowIterator.next(); // Skip sub-header row
            }
            
            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();
                
                // Skip completely empty rows
                boolean isRowEmpty = true;
                for (int i = 0; i < row.getLastCellNum(); i++) {
                    Cell cell = row.getCell(i);
                    if (cell != null && !cell.toString().trim().isEmpty()) {
                        isRowEmpty = false;
                        break;
                    }
                }
                if (isRowEmpty) {
                    logger.debug("[Excel Import] Skipping empty row: {}", row.getRowNum());
                    continue;
                }
                
                CPPAssetOperationalHoursResponseDto dto = new CPPAssetOperationalHoursResponseDto();
                
                try {
                    int col = 0;
                    // Static columns
                    dto.setAssetName(getStringCellValue(row.getCell(col++)));
                    dto.setAssetType(getStringCellValue(row.getCell(col++)));
                    dto.setPlantName(getStringCellValue(row.getCell(col++)));
                    dto.setUtilityDistributed(getStringCellValue(row.getCell(col++)));
                    dto.setDistributedSapCode(getStringCellValue(row.getCell(col++)));
                    dto.setUtilityGenerated(getStringCellValue(row.getCell(col++)));
                    dto.setGeneratedUtilityCode(getStringCellValue(row.getCell(col++)));
                    
                    // Monthly shutdown hours (columns H, J, L, N, P, R, T, V, X, Z, AB, AD)
                    // Column H (Apr Shutdown)
                    dto.setApr(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column J (May Shutdown)
                    dto.setMay(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column L (Jun Shutdown)
                    dto.setJun(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column N (Jul Shutdown)
                    dto.setJul(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column P (Aug Shutdown)
                    dto.setAug(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column R (Sep Shutdown)
                    dto.setSep(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column T (Oct Shutdown)
                    dto.setOct(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column V (Nov Shutdown)
                    dto.setNov(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column X (Dec Shutdown)
                    dto.setDec(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column Z (Jan Shutdown)
                    dto.setJan(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column AB (Feb Shutdown)
                    dto.setFeb(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    // Column AD (Mar Shutdown)
                    dto.setMar(getNumericCellValue(row.getCell(col++)));
                    col++; // Skip operational hrs column
                    
                    // Remarks and hidden columns
                    dto.setRemarks(getStringCellValue(row.getCell(col++)));
                    
                    String idStr = getStringCellValue(row.getCell(col++));
                    if (idStr != null && !idStr.isEmpty()) {
                        dto.setId(UUID.fromString(idStr));
                    }
                    
                    String assetFkIdStr = getStringCellValue(row.getCell(col++));
                    if (assetFkIdStr != null && !assetFkIdStr.isEmpty()) {
                        dto.setAssetFkId(UUID.fromString(assetFkIdStr));
                    }
                    
                    dto.setAssetCategory(getStringCellValue(row.getCell(col++)));
                    
                    // Read the stored hash from Excel
                    String storedHash = getStringCellValue(row.getCell(col++));
                    // Store it temporarily in a custom field (we'll use it for validation)
                    // For now, we'll validate it in the validation method
                    
                    dataList.add(dto);
                    logger.debug("[Excel Import] Successfully read row for asset: {}", dto.getAssetName());
                    
                } catch (Exception e) {
                    logger.error("[Excel Import] Error reading row {}: {}", row.getRowNum(), e.getMessage());
                }
            }
        }
        
        return dataList;
    }
    
    private String validateShutdownHoursData(CPPAssetOperationalHoursResponseDto dto, Map<String, Double> totalHoursByMonth) {
        if (dto.getId() == null) {
            return "Record ID is missing";
        }
        
        // Validate remarks is not empty
        if (dto.getRemarks() == null || dto.getRemarks().trim().isEmpty()) {
            return "Remarks field is mandatory and cannot be empty";
        }
        
        // Check if remarks have been updated - MANDATORY requirement
        // This is only called for records that isRecordModified() detected as changed
        try {
            String dbRemarks = "";
            if ("Steam".equals(dto.getAssetCategory())) {
                var optionalEntity = steamRepository.findById(dto.getId());
                if (optionalEntity.isPresent()) {
                    dbRemarks = optionalEntity.get().getRemarks() != null ? optionalEntity.get().getRemarks().trim() : "";
                }
            } else if ("Import".equals(dto.getAssetCategory())) {
                var optionalEntity = importRepository.findById(dto.getId());
                if (optionalEntity.isPresent()) {
                    dbRemarks = optionalEntity.get().getRemarks() != null ? optionalEntity.get().getRemarks().trim() : "";
                }
            } else {
                var optionalEntity = repository.findById(dto.getId());
                if (optionalEntity.isPresent()) {
                    dbRemarks = optionalEntity.get().getRemarks() != null ? optionalEntity.get().getRemarks().trim() : "";
                }
            }
            String importedRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";
            
            // CRITICAL: Remarks MUST be different from DB value
            // This ensures users document why they're making changes
            if (dbRemarks.equals(importedRemarks)) {
                return "Remarks must be updated to explain the changes. Current remarks are identical to the database value.";
            }
        } catch (Exception e) {
            logger.error("[Validation] Error checking remarks for ID {}: {}", dto.getId(), e.getMessage());
            // Continue with other validations if DB check fails
        }
        
        // Validate each month's shutdown hours (must be >= 0 and <= max hours)
        if (dto.getApr() != null && (dto.getApr() < 0 || dto.getApr() > totalHoursByMonth.get("apr"))) {
            return "April shutdown hours (" + dto.getApr() + ") must be between 0 and " + totalHoursByMonth.get("apr");
        }
        if (dto.getMay() != null && (dto.getMay() < 0 || dto.getMay() > totalHoursByMonth.get("may"))) {
            return "May shutdown hours (" + dto.getMay() + ") must be between 0 and " + totalHoursByMonth.get("may");
        }
        if (dto.getJun() != null && (dto.getJun() < 0 || dto.getJun() > totalHoursByMonth.get("jun"))) {
            return "June shutdown hours (" + dto.getJun() + ") must be between 0 and " + totalHoursByMonth.get("jun");
        }
        if (dto.getJul() != null && (dto.getJul() < 0 || dto.getJul() > totalHoursByMonth.get("jul"))) {
            return "July shutdown hours (" + dto.getJul() + ") must be between 0 and " + totalHoursByMonth.get("jul");
        }
        if (dto.getAug() != null && (dto.getAug() < 0 || dto.getAug() > totalHoursByMonth.get("aug"))) {
            return "August shutdown hours (" + dto.getAug() + ") must be between 0 and " + totalHoursByMonth.get("aug");
        }
        if (dto.getSep() != null && (dto.getSep() < 0 || dto.getSep() > totalHoursByMonth.get("sep"))) {
            return "September shutdown hours (" + dto.getSep() + ") must be between 0 and " + totalHoursByMonth.get("sep");
        }
        if (dto.getOct() != null && (dto.getOct() < 0 || dto.getOct() > totalHoursByMonth.get("oct"))) {
            return "October shutdown hours (" + dto.getOct() + ") must be between 0 and " + totalHoursByMonth.get("oct");
        }
        if (dto.getNov() != null && (dto.getNov() < 0 || dto.getNov() > totalHoursByMonth.get("nov"))) {
            return "November shutdown hours (" + dto.getNov() + ") must be between 0 and " + totalHoursByMonth.get("nov");
        }
        if (dto.getDec() != null && (dto.getDec() < 0 || dto.getDec() > totalHoursByMonth.get("dec"))) {
            return "December shutdown hours (" + dto.getDec() + ") must be between 0 and " + totalHoursByMonth.get("dec");
        }
        if (dto.getJan() != null && (dto.getJan() < 0 || dto.getJan() > totalHoursByMonth.get("jan"))) {
            return "January shutdown hours (" + dto.getJan() + ") must be between 0 and " + totalHoursByMonth.get("jan");
        }
        if (dto.getFeb() != null && (dto.getFeb() < 0 || dto.getFeb() > totalHoursByMonth.get("feb"))) {
            return "February shutdown hours (" + dto.getFeb() + ") must be between 0 and " + totalHoursByMonth.get("feb");
        }
        if (dto.getMar() != null && (dto.getMar() < 0 || dto.getMar() > totalHoursByMonth.get("mar"))) {
            return "March shutdown hours (" + dto.getMar() + ") must be between 0 and " + totalHoursByMonth.get("mar");
        }
        
        return null; // Valid
    }
    
    private void calculateOperationalHoursFromShutdown(CPPAssetOperationalHoursResponseDto dto, Map<String, Double> totalHoursByMonth) {
        // Calculate operational hours: Total Available - Shutdown Hours
        if (dto.getApr() != null) {
            dto.setApr(totalHoursByMonth.get("apr") - dto.getApr());
        }
        if (dto.getMay() != null) {
            dto.setMay(totalHoursByMonth.get("may") - dto.getMay());
        }
        if (dto.getJun() != null) {
            dto.setJun(totalHoursByMonth.get("jun") - dto.getJun());
        }
        if (dto.getJul() != null) {
            dto.setJul(totalHoursByMonth.get("jul") - dto.getJul());
        }
        if (dto.getAug() != null) {
            dto.setAug(totalHoursByMonth.get("aug") - dto.getAug());
        }
        if (dto.getSep() != null) {
            dto.setSep(totalHoursByMonth.get("sep") - dto.getSep());
        }
        if (dto.getOct() != null) {
            dto.setOct(totalHoursByMonth.get("oct") - dto.getOct());
        }
        if (dto.getNov() != null) {
            dto.setNov(totalHoursByMonth.get("nov") - dto.getNov());
        }
        if (dto.getDec() != null) {
            dto.setDec(totalHoursByMonth.get("dec") - dto.getDec());
        }
        if (dto.getJan() != null) {
            dto.setJan(totalHoursByMonth.get("jan") - dto.getJan());
        }
        if (dto.getFeb() != null) {
            dto.setFeb(totalHoursByMonth.get("feb") - dto.getFeb());
        }
        if (dto.getMar() != null) {
            dto.setMar(totalHoursByMonth.get("mar") - dto.getMar());
        }
    }
    
    private String getStringCellValue(Cell cell) {
        if (cell == null) {
            return null;
        }
        try {
            if (cell.getCellType() == CellType.STRING) {
                return cell.getStringCellValue();
            } else if (cell.getCellType() == CellType.NUMERIC) {
                return String.valueOf((int) cell.getNumericCellValue());
            }
        } catch (Exception e) {
            logger.debug("[Excel Import] Error reading cell: {}", e.getMessage());
        }
        return null;
    }
    
    private Double getNumericCellValue(Cell cell) {
        if (cell == null) {
            return null;
        }
        try {
            if (cell.getCellType() == CellType.NUMERIC) {
                return cell.getNumericCellValue();
            } else if (cell.getCellType() == CellType.STRING) {
                String value = cell.getStringCellValue();
                if (value != null && !value.isEmpty()) {
                    return Double.parseDouble(value);
                }
            }
        } catch (Exception e) {
            logger.debug("[Excel Import] Error reading numeric cell: {}", e.getMessage());
        }
        return null;
    }

    private Double convertOperationalToShutdown(Double operationalHours, Double totalHours) {
        if (operationalHours == null || totalHours == null) {
            return null;
        }
        return totalHours - operationalHours;
    }

    private CPPAssetOperationalHoursResponseDto cloneDto(CPPAssetOperationalHoursResponseDto source) {
        if (source == null) {
            return null;
        }
        CPPAssetOperationalHoursResponseDto target = new CPPAssetOperationalHoursResponseDto();
        target.setId(source.getId());
        target.setAssetFkId(source.getAssetFkId());
        target.setUtilityDistributed(source.getUtilityDistributed());
        target.setDistributedSapCode(source.getDistributedSapCode());
        target.setUtilityGenerated(source.getUtilityGenerated());
        target.setGeneratedUtilityCode(source.getGeneratedUtilityCode());

        target.setApr(source.getApr());
        target.setMay(source.getMay());
        target.setJun(source.getJun());
        target.setJul(source.getJul());
        target.setAug(source.getAug());
        target.setSep(source.getSep());
        target.setOct(source.getOct());
        target.setNov(source.getNov());
        target.setDec(source.getDec());
        target.setJan(source.getJan());
        target.setFeb(source.getFeb());
        target.setMar(source.getMar());

        target.setAopYear(source.getAopYear());
        target.setRemarks(source.getRemarks());

        target.setAssetCategory(source.getAssetCategory());
        target.setSiteFkId(source.getSiteFkId());
        target.setVerticalFkId(source.getVerticalFkId());
        target.setPlantFkId(source.getPlantFkId());

        target.setCreatedDate(source.getCreatedDate());
        target.setModifiedDate(source.getModifiedDate());

        target.setAssetName(source.getAssetName());
        target.setPlantName(source.getPlantName());
        target.setAssetType(source.getAssetType());
        return target;
    }

    // ── UNIFIED export ─────────────────────────────────────────────────────────
    @Override
    public byte[] exportOperationalHoursExcel(List<UUID> plantIds, String financialYear, String assetCategory) {
        logger.info("[Export Unified] assetCategory={}, plantIds={}, financialYear={}", assetCategory, plantIds, financialYear);

        try {
            AOPMessageVM response = getOperationalHoursForPlants(plantIds, financialYear);

            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) response.getData();

            @SuppressWarnings("unchecked")
            List<CPPAssetOperationalHoursResponseDto> powerData =
                    (List<CPPAssetOperationalHoursResponseDto>) data.get("PowerOperationalHours");

            @SuppressWarnings("unchecked")
            List<CPPAssetOperationalHoursResponseDto> steamData =
                    (List<CPPAssetOperationalHoursResponseDto>) data.get("SteamOperationalHours");

            @SuppressWarnings("unchecked")
            List<CPPAssetOperationalHoursResponseDto> importData =
                    (List<CPPAssetOperationalHoursResponseDto>) data.get("ImportOperationalHours");

            List<CPPAssetOperationalHoursResponseDto> combined = new ArrayList<>();

            if ("Power".equalsIgnoreCase(assetCategory)) {
                if (powerData != null) combined.addAll(powerData);
                if (importData != null) combined.addAll(importData);
                logger.info("[Export Unified] Exporting {} Power+Import rows", combined.size());
            } else if ("Steam".equalsIgnoreCase(assetCategory)) {
                if (steamData != null) combined.addAll(steamData);
                logger.info("[Export Unified] Exporting {} Steam rows", combined.size());
            } else if ("Import".equalsIgnoreCase(assetCategory)) {
                if (importData != null) combined.addAll(importData);
                logger.info("[Export Unified] Exporting {} Import rows", combined.size());
            } else {
                // All – merge Power, Import, then Steam in a single sheet
                if (powerData != null) combined.addAll(powerData);
                if (importData != null) combined.addAll(importData);
                if (steamData != null) combined.addAll(steamData);
                logger.info("[Export Unified] Exporting {} combined rows (Power + Import + Steam)", combined.size());
            }

            String sheetLabel = "Power".equalsIgnoreCase(assetCategory)
                    ? "Power Operational Hours"
                    : "Steam".equalsIgnoreCase(assetCategory)
                            ? "Steam Operational Hours"
                            : "Import".equalsIgnoreCase(assetCategory)
                                    ? "Import Operational Hours"
                                    : "Operational Hours";

            return generateExcel(combined, sheetLabel, financialYear);

        } catch (Exception e) {
            logger.error("[Export Unified] Error: {}", e.getMessage(), e);
            return null;
        }
    }

    // ── UNIFIED import ─────────────────────────────────────────────────────────

    @Override
    public AOPMessageVM importOperationalHoursExcel(List<UUID> plantIds, String financialYear,
                                                    String assetCategory, MultipartFile file) {
        logger.info("[Import Unified] assetCategory={}, plantIds={}, financialYear={}", assetCategory, plantIds, financialYear);

        AOPMessageVM response = new AOPMessageVM();
        try {
            List<CPPAssetOperationalHoursResponseDto> excelData =
                    readOperationalHoursExcelJMD(file.getInputStream(), financialYear);
            logger.info("[Import Unified] Read {} records from Excel", excelData.size());

            Map<String, Double> totalHoursByMonth = calculateTotalAvailableHours(financialYear);

            List<CPPAssetOperationalHoursResponseDto> validPower   = new ArrayList<>();
            List<CPPAssetOperationalHoursResponseDto> validSteam   = new ArrayList<>();
            List<CPPAssetOperationalHoursResponseDto> validImport   = new ArrayList<>();
            List<CPPAssetOperationalHoursResponseDto> failedRecords = new ArrayList<>();
            List<String>                              failureReasons = new ArrayList<>();
            int skippedCount = 0;

            for (CPPAssetOperationalHoursResponseDto dto : excelData) {

                // Filter by requested assetCategory (skip rows that don't belong)
                String rowCategory = dto.getAssetCategory();
                if ("Power".equalsIgnoreCase(assetCategory) && !"Power".equalsIgnoreCase(rowCategory) && !"Import".equalsIgnoreCase(rowCategory)) {
                    skippedCount++;
                    continue;
                }
                if ("Steam".equalsIgnoreCase(assetCategory) && !"Steam".equalsIgnoreCase(rowCategory)) {
                    skippedCount++;
                    continue;
                }
                if ("Import".equalsIgnoreCase(assetCategory) && !"Import".equalsIgnoreCase(rowCategory)) {
                    skippedCount++;
                    continue;
                }

                // Skip unchanged records
                if (!isRecordModified(dto, totalHoursByMonth)) {
                    skippedCount++;
                    logger.debug("[Import Unified] Skipping unchanged record: {}", dto.getAssetName());
                    continue;
                }

                // Validate
                String validationError = validateShutdownHoursData(dto, totalHoursByMonth);
                if (validationError != null) {
                    failedRecords.add(dto);
                    failureReasons.add(validationError);
                    logger.warn("[Import Unified] Invalid record - {}: {}", dto.getAssetName(), validationError);
                } else {
                    CPPAssetOperationalHoursResponseDto recordToSave = cloneDto(dto);
                    calculateOperationalHoursFromShutdown(recordToSave, totalHoursByMonth);

                    if ("Steam".equalsIgnoreCase(rowCategory)) {
                        validSteam.add(recordToSave);
                    } else if ("Import".equalsIgnoreCase(rowCategory)) {
                        validImport.add(recordToSave);
                    } else {
                        // Power (or unknown – default to Power path)
                        validPower.add(recordToSave);
                    }
                }
            }

            logger.info("[Import Unified] Skipped: {}, validPower: {}, validSteam: {}, validImport: {}, failed: {}",
                    skippedCount, validPower.size(), validSteam.size(), validImport.size(), failedRecords.size());

            // Save Power + Import records together (Power path includes Import)
            if (!validPower.isEmpty() || !validImport.isEmpty()) {
                try {
                    JMDOperationalHoursRequestDTO payload = new JMDOperationalHoursRequestDTO();
                    payload.setPowerResponse(validPower);
                    payload.setImportResponse(validImport);
                    saveOperationalHours(plantIds, financialYear, payload);
                    logger.info("[Import Unified] Saved {} Power records, {} Import records", validPower.size(), validImport.size());
                } catch (Exception e) {
                    logger.error("[Import Unified] Error saving Power records: {}", e.getMessage(), e);
                    for (CPPAssetOperationalHoursResponseDto fd : validPower) {
                        CPPAssetOperationalHoursResponseDto orig = cloneDto(fd);
                        orig.setApr(convertShutdownToOperational(fd.getApr(), totalHoursByMonth.get("apr")));
                        orig.setMay(convertShutdownToOperational(fd.getMay(), totalHoursByMonth.get("may")));
                        orig.setJun(convertShutdownToOperational(fd.getJun(), totalHoursByMonth.get("jun")));
                        orig.setJul(convertShutdownToOperational(fd.getJul(), totalHoursByMonth.get("jul")));
                        orig.setAug(convertShutdownToOperational(fd.getAug(), totalHoursByMonth.get("aug")));
                        orig.setSep(convertShutdownToOperational(fd.getSep(), totalHoursByMonth.get("sep")));
                        orig.setOct(convertShutdownToOperational(fd.getOct(), totalHoursByMonth.get("oct")));
                        orig.setNov(convertShutdownToOperational(fd.getNov(), totalHoursByMonth.get("nov")));
                        orig.setDec(convertShutdownToOperational(fd.getDec(), totalHoursByMonth.get("dec")));
                        orig.setJan(convertShutdownToOperational(fd.getJan(), totalHoursByMonth.get("jan")));
                        orig.setFeb(convertShutdownToOperational(fd.getFeb(), totalHoursByMonth.get("feb")));
                        orig.setMar(convertShutdownToOperational(fd.getMar(), totalHoursByMonth.get("mar")));
                        failedRecords.add(orig);
                        failureReasons.add("Save failed: " + e.getMessage());
                    }
                    for (CPPAssetOperationalHoursResponseDto fd : validImport) {
                        CPPAssetOperationalHoursResponseDto orig = cloneDto(fd);
                        orig.setApr(convertShutdownToOperational(fd.getApr(), totalHoursByMonth.get("apr")));
                        orig.setMay(convertShutdownToOperational(fd.getMay(), totalHoursByMonth.get("may")));
                        orig.setJun(convertShutdownToOperational(fd.getJun(), totalHoursByMonth.get("jun")));
                        orig.setJul(convertShutdownToOperational(fd.getJul(), totalHoursByMonth.get("jul")));
                        orig.setAug(convertShutdownToOperational(fd.getAug(), totalHoursByMonth.get("aug")));
                        orig.setSep(convertShutdownToOperational(fd.getSep(), totalHoursByMonth.get("sep")));
                        orig.setOct(convertShutdownToOperational(fd.getOct(), totalHoursByMonth.get("oct")));
                        orig.setNov(convertShutdownToOperational(fd.getNov(), totalHoursByMonth.get("nov")));
                        orig.setDec(convertShutdownToOperational(fd.getDec(), totalHoursByMonth.get("dec")));
                        orig.setJan(convertShutdownToOperational(fd.getJan(), totalHoursByMonth.get("jan")));
                        orig.setFeb(convertShutdownToOperational(fd.getFeb(), totalHoursByMonth.get("feb")));
                        orig.setMar(convertShutdownToOperational(fd.getMar(), totalHoursByMonth.get("mar")));
                        failedRecords.add(orig);
                        failureReasons.add("Save failed: " + e.getMessage());
                    }
                }
            }

            // Save Steam records
            if (!validSteam.isEmpty()) {
                try {
                    JMDOperationalHoursRequestDTO payload = new JMDOperationalHoursRequestDTO();
                    payload.setSteamResponse(validSteam);
                    saveOperationalHours(plantIds, financialYear, payload);
                    logger.info("[Import Unified] Saved {} Steam records", validSteam.size());
                } catch (Exception e) {
                    logger.error("[Import Unified] Error saving Steam records: {}", e.getMessage(), e);
                    for (CPPAssetOperationalHoursResponseDto fd : validSteam) {
                        CPPAssetOperationalHoursResponseDto orig = cloneDto(fd);
                        orig.setApr(convertShutdownToOperational(fd.getApr(), totalHoursByMonth.get("apr")));
                        orig.setMay(convertShutdownToOperational(fd.getMay(), totalHoursByMonth.get("may")));
                        orig.setJun(convertShutdownToOperational(fd.getJun(), totalHoursByMonth.get("jun")));
                        orig.setJul(convertShutdownToOperational(fd.getJul(), totalHoursByMonth.get("jul")));
                        orig.setAug(convertShutdownToOperational(fd.getAug(), totalHoursByMonth.get("aug")));
                        orig.setSep(convertShutdownToOperational(fd.getSep(), totalHoursByMonth.get("sep")));
                        orig.setOct(convertShutdownToOperational(fd.getOct(), totalHoursByMonth.get("oct")));
                        orig.setNov(convertShutdownToOperational(fd.getNov(), totalHoursByMonth.get("nov")));
                        orig.setDec(convertShutdownToOperational(fd.getDec(), totalHoursByMonth.get("dec")));
                        orig.setJan(convertShutdownToOperational(fd.getJan(), totalHoursByMonth.get("jan")));
                        orig.setFeb(convertShutdownToOperational(fd.getFeb(), totalHoursByMonth.get("feb")));
                        orig.setMar(convertShutdownToOperational(fd.getMar(), totalHoursByMonth.get("mar")));
                        failedRecords.add(orig);
                        failureReasons.add("Save failed: " + e.getMessage());
                    }
                }
            }

            int totalSaved = validPower.size() + validSteam.size() + validImport.size();

            // Build response
            if (failedRecords.isEmpty()) {
                response.setCode(200);
                if (totalSaved == 0 && skippedCount > 0) {
                    response.setMessage("No changes detected. All " + skippedCount + " records unchanged.");
                } else {
                    response.setMessage("Import successful. " + totalSaved + " records updated, " + skippedCount + " unchanged.");
                }
            } else {
                String sheetLabel = "Power".equalsIgnoreCase(assetCategory)
                        ? "Power Operational Hours"
                        : "Steam".equalsIgnoreCase(assetCategory)
                                ? "Steam Operational Hours"
                                : "Import".equalsIgnoreCase(assetCategory)
                                        ? "Import Operational Hours"
                                        : "Operational Hours";
                byte[] failedFile = generateErrorExcel(failedRecords, failureReasons, sheetLabel, financialYear);
                String base64File = java.util.Base64.getEncoder().encodeToString(failedFile);
                response.setCode(400);
                response.setMessage("Partial import: " + totalSaved + " saved, "
                        + failedRecords.size() + " failed, " + skippedCount + " unchanged. Download file for details.");
                response.setData(base64File);
            }

            logger.info("[Import Unified] Done – saved: {}, failed: {}, skipped: {}", totalSaved, failedRecords.size(), skippedCount);

        } catch (Exception e) {
            logger.error("[Import Unified] Error during import: {}", e.getMessage(), e);
            response.setCode(500);
            response.setMessage("Failed to import operational hours: " + e.getMessage());
        }
        return response;
    }
}

