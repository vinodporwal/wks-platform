package com.wks.caseengine.cpp.serviceimpl;

import com.wks.caseengine.cpp.dto.heatrate.CppAuxBoilerHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.CppCcppHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.CppGtHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.CppHrsgHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.CppSteamAssetHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.CppSteamGenerationAssetDto;
import com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateLookupDTO;
import com.wks.caseengine.cpp.dto.heatrate.HeatRateDTO;
import com.wks.caseengine.cpp.dto.heatrate.HeatRateProjection;
import com.wks.caseengine.cpp.dto.heatrate.PowerGenerationAssetDto;
import com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateProjection;
import com.wks.caseengine.cpp.dto.heatrate.STGHeatRateProjection;
import com.wks.caseengine.cpp.dto.heatrate.SelectedHeatRateType;
import com.wks.caseengine.cpp.dto.heatrate.STGHeatRateDTO;
import com.wks.caseengine.cpp.dto.heatrate.STGExtractionLookupDTO;
import com.wks.caseengine.cpp.entity.CppAuxBoilerHeatRate;
import com.wks.caseengine.cpp.entity.CppCCPPHeatRate;
import com.wks.caseengine.cpp.entity.CppGtHeatRate;
import com.wks.caseengine.cpp.entity.CppHrsgHeatRate;
import com.wks.caseengine.cpp.entity.CppSteamGenerationAsset;
import com.wks.caseengine.cpp.entity.CppStgHeatRate;
import com.wks.caseengine.cpp.entity.HRSGHeatRateLookup;
import com.wks.caseengine.cpp.entity.PowerGenerationAsset;
import com.wks.caseengine.cpp.entity.STGExtractionLookup;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.cpp.repository.CppAuxBoilerHeatRateRepository;
import com.wks.caseengine.cpp.repository.CppCCPPHeatRateRepository;
import com.wks.caseengine.cpp.repository.CppGtHeatRateRepository;
import com.wks.caseengine.cpp.repository.CppHrsgHeatRateRepository;
import com.wks.caseengine.cpp.repository.CppSteamGenerationAssetRepository;
import com.wks.caseengine.cpp.repository.CppStgHeatRateRepository;
import com.wks.caseengine.cpp.repository.JMDHRSGHeatRateLookupRepository;
import com.wks.caseengine.cpp.repository.JMDHeatRateRepository;
import com.wks.caseengine.cpp.repository.JMDSTGExtractionLookupRepository;
import com.wks.caseengine.cpp.repository.PowerGenerationAssetRepository;
import com.wks.caseengine.cpp.service.CPPCarryForwardService;
import com.wks.caseengine.cpp.service.JMDHeatRateService;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.message.vm.AOPMessageVM;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

@Service
public class JMDHeatRateServiceImpl implements JMDHeatRateService {

    private static final Logger logger = LoggerFactory.getLogger(JMDHeatRateServiceImpl.class);

    @Autowired
    private JMDHeatRateRepository heatRateRepository;

    @Autowired
    private JMDSTGExtractionLookupRepository stgExtractionLookupRepository;

    @Autowired
    private JMDHRSGHeatRateLookupRepository hrsgHeatRateLookupRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;
    
    @Autowired
    private  PowerGenerationAssetRepository assetRepository;
    
    @Autowired
    private  CppSteamGenerationAssetRepository cppSteamGenerationAssetRepository;
    
    @Autowired
    private CppGtHeatRateRepository cppGtHeatRateRepository;
    
    @Autowired
    private CppHrsgHeatRateRepository cppHrsgHeatRateRepository;
    
    @Autowired
    private CppStgHeatRateRepository cppStgHeatRateRepository;
    
    @Autowired
    private CppAuxBoilerHeatRateRepository cppAuxBoilerHeatRateRepository;
    
    @Autowired
    private CppCCPPHeatRateRepository cppCCPPHeatRateRepository;

    @Autowired
    private com.wks.caseengine.repository.PlantsRepository plantsRepository;

    @Autowired
    private SiteRepository siteRepository;

    @Autowired
    private CPPCarryForwardService cppCarryForwardService;

    /**
     * Resolves the site/vertical once from the supplied CPP plant IDs (all
     * plants in a request belong to the same site/vertical) and runs the
     * heat-rate carry-forward SP a single time for that pair.
     */
    private void ensureHeatRateCarryForward(List<UUID> plantIds, String year) {
        if (plantIds == null || plantIds.isEmpty() || year == null || year.isBlank()) {
            return;
        }
        for (Plants plant : plantsRepository.findAllById(plantIds)) {
            if (plant == null || plant.getSiteFkId() == null || plant.getVerticalFKId() == null) {
                continue;
            }
            if (plant.getSourceName() != null && !plant.getSourceName().isBlank()) {
                continue;
            }
            cppCarryForwardService.ensureHeatRateYearData(
                    plant.getSiteFkId(), plant.getVerticalFKId(), year);
            return;
        }
    }

    /**
     * Returns true when the plants in the request belong to the HMD site.
     * Used to gate HMD-only columns such as STG CondensingPower.
     */
    private boolean isHmdSite(List<UUID> plantIds) {
        if (plantIds == null || plantIds.isEmpty()) {
            return false;
        }
        try {
            for (Plants plant : plantsRepository.findAllById(plantIds)) {
                if (plant == null || plant.getSiteFkId() == null) {
                    continue;
                }
                return siteRepository.findById(plant.getSiteFkId())
                        .map(site -> "HMD".equalsIgnoreCase(site.getName()))
                        .orElse(false);
            }
        } catch (Exception e) {
            logger.warn("[HMD Check] Could not resolve site for plantIds {}: {}", plantIds, e.getMessage());
        }
        return false;
    }

    /**
     * Calls CPP_CalculateSTGConsumptionPower once per STG asset and returns the
     * constant CondensingPower value for the asset + financial year.
     * Returns null when the SP fails or yields no row.
     */
    private Double fetchSTGCondensingPower(UUID assetId, String startDate, String endDate, String financialYear) {
        if (assetId == null) {
            return null;
        }
        logger.info("[JMDHeatRate] Executing CPP_CalculateSTGConsumptionPower - AssetId: {}, StartDate: {}, EndDate: {}, FinancialYear: {}",
                assetId, startDate, endDate, financialYear);
        final Double[] result = new Double[1];
        try {
            jdbcTemplate.query(
                    "EXEC [dbo].[CPP_CalculateSTGConsumptionPower] " +
                            "@AssetId = ?, @StartDate = ?, @EndDate = ?, @FinancialYear = ?",
                    rs -> {
                        double value = rs.getDouble("CondensingPower");
                        result[0] = rs.wasNull() ? null : value;
                    },
                    assetId.toString(), startDate, endDate, financialYear);
        } catch (Exception e) {
            logger.warn("[JMDHeatRate] CPP_CalculateSTGConsumptionPower failed for assetId {}: {}",
                    assetId, e.getMessage());
        }
        logger.info("[JMDHeatRate] CPP_CalculateSTGConsumptionPower response for assetId {}: CondensingPower = {}",
                assetId, result[0]);
        return result[0];
    }

    /**
     * Populates condensingPower on every DTO for HMD sites. The SP returns a
     * single constant value per asset, so it is applied to all rows.
     */
    private void applyCondensingPowerIfHmd(List<STGHeatRateDTO> dtos, String assetId,
                                           String startDate, String endDate, String financialYear,
                                           List<UUID> plantIds) {
        if (dtos == null || dtos.isEmpty() || !isHmdSite(plantIds)) {
            return;
        }
        logger.info("[JMDHeatRate] HMD site detected for plantIds {} - resolving CondensingPower for assetId: {}",
                plantIds, assetId);
        try {
            Double condensingPower = fetchSTGCondensingPower(UUID.fromString(assetId), startDate, endDate, financialYear);
            if (condensingPower != null) {
                dtos.forEach(dto -> dto.setCondensingPower(condensingPower));
            }
        } catch (IllegalArgumentException e) {
            logger.warn("[JMDHeatRate] Invalid assetId for CondensingPower lookup: {}", assetId);
        }
    }

    /**
     * Export fallback: fills condensingPower on DTOs that don't already carry
     * it (e.g. failed rows re-exported after import), fetching the SP value
     * once per distinct asset.
     */
    private void ensureCondensingPowerForExport(List<STGHeatRateDTO> dtos, String startDate, String endDate,
                                                String financialYear, List<UUID> plantIds) {
        if (dtos == null || dtos.isEmpty() || !isHmdSite(plantIds)) {
            return;
        }
        Map<String, Double> cache = new HashMap<>();
        for (STGHeatRateDTO dto : dtos) {
            if (dto == null || dto.getCondensingPower() != null || dto.getAssetFkId() == null) {
                continue;
            }
            String key = dto.getAssetFkId();
            Double value = cache.computeIfAbsent(key, k -> {
                try {
                    return fetchSTGCondensingPower(UUID.fromString(k), startDate, endDate, financialYear);
                } catch (IllegalArgumentException e) {
                    return null;
                }
            });
            if (value != null) {
                dto.setCondensingPower(value);
            }
        }
    }

    
    // ============================================================
    // DROPDOWN METHODS (multi-plant)
    // ============================================================
    
    @Override
    public AOPMessageVM getGTAssetDropdown(List<UUID> plantIds,String assetType) {
        logger.info("[JMDHeatRate] getGTAssetDropdown - plantIds: {}, assetType: {}", plantIds, assetType);
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            // String assetType = "GT";
            List<PowerGenerationAsset> entities = assetRepository.findByPlantIdsAndAssetType(plantIds, assetType);

            List<PowerGenerationAssetDto> result = entities.stream()
                    .map(this::convertToDto)
                    .collect(Collectors.toList());

            logger.info("[JMDHeatRate] getGTAssetDropdown - found {} assets", result.size());
            
           
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getGTAssetDropdown error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch GT asset dropdown: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }    

    @Override
    public AOPMessageVM getHRSGAssetDropdown(List<UUID> plantIds,String assetType) {
        logger.info("[JMDHeatRate] getHRSGAssetDropdown - plantIds: {}, assetType: {}", plantIds, assetType);
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            // String assetType = "GT";
            List<CppSteamGenerationAsset> entities = cppSteamGenerationAssetRepository.findByPlantIdsAndAssetType(plantIds, assetType);

            // HRSG/AUXBOILER dropdown shows only SHP and HP steam assets
            if ("HRSG".equalsIgnoreCase(assetType) || "AUXBOILER".equalsIgnoreCase(assetType)) {
                entities = entities.stream()
                        .filter(a -> a.getSteamType() != null
                                && ("SHP".equalsIgnoreCase(a.getSteamType().trim())
                                    || "HP".equalsIgnoreCase(a.getSteamType().trim())))
                        .collect(Collectors.toList());
            }

            List<CppSteamGenerationAssetDto> result = entities.stream()
                    .map(this::convertToCppSteamGenerationAssetDto)
                    .collect(Collectors.toList());

            logger.info("[JMDHeatRate] getGTAssetDropdown - found {} assets", result.size());
            
           
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getGTAssetDropdown error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch GT asset dropdown: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }    

    
    @Override
    public AOPMessageVM getGTHeatRateData(UUID assetId, String year, String startDate, String endDate, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] getGTHeatRateData - assetId: {}, year: {}, startDate: {}, endDate: {}, plantIds: {}", 
                assetId, year, startDate, endDate, plantIds);
        
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            String prevYear = null;
            if (year != null && year.contains("-")) {
                String[] parts = year.split("-");
                int startYear = Integer.parseInt(parts[0]);
                int endYear = Integer.parseInt(parts[1]);
                prevYear = (startYear - 1) + "-" + (endYear - 1);
            }

            List<CppGtHeatRate> entities = cppGtHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, year);
            if (entities == null) {
                entities = new java.util.ArrayList<>();
            }
            if (entities.isEmpty()) {
                // No rows for this asset/year — carry forward from the
                // previous financial year (idempotent per asset+load).
                ensureHeatRateCarryForward(plantIds, year);
                entities = cppGtHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, year);
                if (entities == null) {
                    entities = new java.util.ArrayList<>();
                }
            }
            
            List<CppGtHeatRate> prevEntities = new java.util.ArrayList<>();
            if (prevYear != null) {
                prevEntities = cppGtHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, prevYear);
                if (prevEntities == null) prevEntities = new java.util.ArrayList<>();
            }
          
            java.util.Map<Double, Double> prevYearHeatRateMap = new java.util.HashMap<>();
            for (CppGtHeatRate prevEntity : prevEntities) {
                if (prevEntity != null && prevEntity.getGtLoad() != null) {
                    prevYearHeatRateMap.put(prevEntity.getGtLoad(), prevEntity.getFinalHeatRate());
                }
            }

            java.util.Map<Double, Double> proposedHeatRateMap = new java.util.HashMap<>();
            
            String plantIdsStr = "";
            if (plantIds != null && !plantIds.isEmpty()) {
                plantIdsStr = plantIds.stream()
                        .map(UUID::toString)
                        .collect(java.util.stream.Collectors.joining(","));
            }
            
            // ISOLATED TRY-CATCH GUARD: Prevents database Stored Procedure errors from crashing the API execution
            try {
                List<Object[]> spResultList = cppGtHeatRateRepository.executeCalculateCommonGTHeatRateSP(
                        startDate, endDate, assetId, plantIdsStr
                );

                if (spResultList != null) {
                    for (Object[] row : spResultList) {
                        if (row != null && row.length > 3) {
                            Double loadVal = row[1] != null ? Double.valueOf(row[1].toString()) : null;
                            Double proposedHeatRate = row[3] != null ? Double.valueOf(row[3].toString()) : null;
                            
                            if (loadVal != null && proposedHeatRate != null) {
                                proposedHeatRateMap.put(loadVal, proposedHeatRate);
                            }
                        }
                    }
                }
            } catch (Exception dbEx) {
                // Safely catches custom database exceptions like "Asset not found for selected plants."
                logger.warn("[JMDHeatRate] GT Stored procedure execution failed or bypassed for AssetId: [{}] and Plant IDs: [{}]. Reason: {}. Proceeding with default values.",
                        assetId, plantIdsStr, dbEx.getMessage());
            }
            
            List<CppGtHeatRateDto> resultList = new java.util.ArrayList<>();
            for (CppGtHeatRate entity : entities) {
                if (entity == null) continue;
                
                CppGtHeatRateDto dto = new CppGtHeatRateDto();

                dto.setId(entity.getId() != null ? entity.getId().toString() : null);
                dto.setAssetFkId(entity.getAssetFkId() != null ? entity.getAssetFkId().toString() : null);
                dto.setEquipType(entity.getAssetName() != null ? entity.getAssetName() : null);
                dto.setCppUtility(entity.getUtilityId() != null ? entity.getUtilityId() : null);
                dto.setFinancialYear(entity.getFinancialYear() != null ? entity.getFinancialYear() : null);
                dto.setGtLoad(entity.getGtLoad() != null ? entity.getGtLoad() : null);
                dto.setFreeSteamFactor(entity.getFreeSteamFactor() != null ? entity.getFreeSteamFactor() : null);
                dto.setRemarks(entity.getRemarks() != null ? entity.getRemarks() : "");
                
                // Native Date mapping
                dto.setCreatedDate(entity.getCreatedDate());
                dto.setUpdatedDate(entity.getUpdatedDate());
                
                dto.setFinalHeatRate(entity.getFinalHeatRate() != null ? entity.getFinalHeatRate() : null);
                dto.setOemHeatRate(entity.getOemHeatRate() != null ? entity.getOemHeatRate() : null);
                dto.setSelectedHeatRate(entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate() : "");
                
                if (entity.getGtLoad() != null && prevYearHeatRateMap.containsKey(entity.getGtLoad())) {
                    dto.setPrevYearFinalHeatRate(prevYearHeatRateMap.get(entity.getGtLoad()));
                } else {
                    dto.setPrevYearFinalHeatRate(0.0); 
                }

                if (entity.getGtLoad() != null && proposedHeatRateMap.containsKey(entity.getGtLoad())) {
                    dto.setProposedYearFinalHeatRate(proposedHeatRateMap.get(entity.getGtLoad()));
                } else {
                    dto.setProposedYearFinalHeatRate(0.0);
                }

                resultList.add(dto);
            }

            logger.info("[JMDHeatRate] getGTHeatRateData - found {} heat rate records", resultList.size());
            
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(resultList);
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getGTHeatRateData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch GT heat rate data: " + e.getMessage());
            vm.setData(null);
        }
        
        return vm;
    }
    
    
    @Override
    public AOPMessageVM getHRSGHeatRateData(UUID assetId, String year, String startDate, String endDate, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] getHRSGHeatRateData - assetId: {}, year: {}, startDate: {}, endDate: {}, plantIds: {}", 
                assetId, year, startDate, endDate, plantIds);
        
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            String prevYear = null;
            if (year != null && year.contains("-")) {
                String[] parts = year.split("-");
                int startYear = Integer.parseInt(parts[0]);
                int endYear = Integer.parseInt(parts[1]);
                prevYear = (startYear - 1) + "-" + (endYear - 1);
            }

            List<CppHrsgHeatRate> entities = cppHrsgHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, year);
            if (entities == null) {
                entities = new java.util.ArrayList<>();
            }
            if (entities.isEmpty()) {
                ensureHeatRateCarryForward(plantIds, year);
                entities = cppHrsgHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, year);
                if (entities == null) {
                    entities = new java.util.ArrayList<>();
                }
            }
            
            List<CppHrsgHeatRate> prevEntities = new java.util.ArrayList<>();
            if (prevYear != null) {
                prevEntities = cppHrsgHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, prevYear);
                if (prevEntities == null) prevEntities = new java.util.ArrayList<>();
            }
          
            java.util.Map<Double, Double> prevYearHeatRateMap = new java.util.HashMap<>();
            for (CppHrsgHeatRate prevEntity : prevEntities) {
                if (prevEntity != null && prevEntity.getHrsgLoad() != null) {
                    prevYearHeatRateMap.put(prevEntity.getHrsgLoad(), prevEntity.getFinalHeatRate());
                }
            }

            java.util.Map<Double, Double> proposedHeatRateMap = new java.util.HashMap<>();
            
            String plantIdsStr = "";
            if (plantIds != null && !plantIds.isEmpty()) {
                plantIdsStr = plantIds.stream()
                        .map(UUID::toString)
                        .collect(java.util.stream.Collectors.joining(","));
            }
            
            // ISOLATED TRY-CATCH GUARD: Prevents custom Stored Procedure business rule violations from breaking execution flow
            try {
                List<Object[]> spResultList = cppHrsgHeatRateRepository.executeCalculateCommonHRSGHeatRateSP(
                        startDate, endDate, assetId, plantIdsStr
                );

                if (spResultList != null) {
                    for (Object[] row : spResultList) {
                        if (row != null && row.length > 3) {
                            Double loadVal = row[1] != null ? Double.valueOf(row[1].toString()) : null;
                            Double proposedHeatRate = row[3] != null ? Double.valueOf(row[3].toString()) : null;
                            
                            if (loadVal != null && proposedHeatRate != null) {
                                proposedHeatRateMap.put(loadVal, proposedHeatRate);
                            }
                        }
                    }
                }
            } catch (Exception dbEx) {
                // Catches 'InvalidDataAccessResourceUsageException' or any custom DB error like 'Asset not found for selected plants.'
                logger.warn("[JMDHeatRate] HRSG Stored procedure execution bypassed/failed for AssetId: [{}] and Plant IDs: [{}]. Exception Message: {}. Proceeding with default values.",
                        assetId, plantIdsStr, dbEx.getMessage());
            }
            
            List<CppHrsgHeatRateDto> resultList = new java.util.ArrayList<>();
            for (CppHrsgHeatRate entity : entities) {
                if (entity == null) continue;
                
                CppHrsgHeatRateDto dto = new CppHrsgHeatRateDto();

                dto.setId(entity.getId() != null ? entity.getId().toString() : null);
                dto.setAssetFkId(entity.getAssetFkId() != null ? entity.getAssetFkId().toString() : null);
                dto.setEquipType(entity.getAssetName() != null ? entity.getAssetName() : null);
                dto.setCppUtility(entity.getUtilityId() != null ? entity.getUtilityId() : null);
                dto.setFinancialYear(entity.getFinancialYear() != null ? entity.getFinancialYear() : null);
                dto.setHrsgLoad(entity.getHrsgLoad() != null ? entity.getHrsgLoad() : null);
                dto.setRemarks(entity.getRemarks() != null ? entity.getRemarks() : "");
                
                dto.setCreatedDate(entity.getCreatedDate());
                dto.setUpdatedDate(entity.getUpdatedDate());
                
                dto.setFinalHeatRate(entity.getFinalHeatRate() != null ? entity.getFinalHeatRate() : null);
                dto.setOemHeatRate(entity.getOemHeatRate() != null ? entity.getOemHeatRate() : null);
                dto.setSelectedHeatRate(entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate() : "");
                
                if (entity.getHrsgLoad() != null && prevYearHeatRateMap.containsKey(entity.getHrsgLoad())) {
                    dto.setPrevYearFinalHeatRate(prevYearHeatRateMap.get(entity.getHrsgLoad()));
                } else {
                    dto.setPrevYearFinalHeatRate(0.0); 
                }

                if (entity.getHrsgLoad() != null && proposedHeatRateMap.containsKey(entity.getHrsgLoad())) {
                    dto.setProposedYearFinalHeatRate(proposedHeatRateMap.get(entity.getHrsgLoad()));
                } else {
                    dto.setProposedYearFinalHeatRate(0.0);
                }

                resultList.add(dto);
            }

            logger.info("[JMDHeatRate] getHRSGHeatRateData - found {} heat rate records", resultList.size());
            
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(resultList);
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getHRSGHeatRateData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch HRSG heat rate data: " + e.getMessage());
            vm.setData(null);
        }
        
        return vm;
    }

    @Override
    public AOPMessageVM getAuxboilerHeatRateData(UUID assetId, String year, String startDate, String endDate, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] getAuxBoilerHeatRateData - assetId: {}, year: {}, startDate: {}, endDate: {}, plantIds: {}", 
                assetId, year, startDate, endDate, plantIds);
        
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            String prevYear = null;
            if (year != null && year.contains("-")) {
                String[] parts = year.split("-");
                int startYear = Integer.parseInt(parts[0]);
                int endYear = Integer.parseInt(parts[1]);
                prevYear = (startYear - 1) + "-" + (endYear - 1);
            }

            List<CppAuxBoilerHeatRate> entities = cppAuxBoilerHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, year);
            if (entities == null) {
                entities = new java.util.ArrayList<>();
            }
            if (entities.isEmpty()) {
                ensureHeatRateCarryForward(plantIds, year);
                entities = cppAuxBoilerHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, year);
                if (entities == null) {
                    entities = new java.util.ArrayList<>();
                }
            }
            
            List<CppAuxBoilerHeatRate> prevEntities = new java.util.ArrayList<>();
            if (prevYear != null) {
                prevEntities = cppAuxBoilerHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, prevYear);
                if (prevEntities == null) prevEntities = new java.util.ArrayList<>();
            }
          
            java.util.Map<Double, Double> prevYearHeatRateMap = new java.util.HashMap<>();
            for (CppAuxBoilerHeatRate prevEntity : prevEntities) {
                if (prevEntity != null && prevEntity.getAuxBoilerLoad() != null) {
                    prevYearHeatRateMap.put(prevEntity.getAuxBoilerLoad(), prevEntity.getFinalHeatRate());
                }
            }

            java.util.Map<Double, Double> proposedHeatRateMap = new java.util.HashMap<>();
            
            String plantIdsStr = "";
            if (plantIds != null && !plantIds.isEmpty()) {
                plantIdsStr = plantIds.stream()
                        .map(UUID::toString)
                        .collect(java.util.stream.Collectors.joining(","));
            }
            
            // ISOLATED TRY-CATCH GUARD: Prevents custom Stored Procedure business rule violations from breaking execution flow
            try {
                List<Object[]> spResultList = cppAuxBoilerHeatRateRepository.executeCalculateCommonAUXBoilerHeatRateSP(
                        startDate, endDate, assetId, plantIdsStr
                );

                if (spResultList != null) {
                    for (Object[] row : spResultList) {
                        if (row != null && row.length > 3) {
                            Double loadVal = row[1] != null ? Double.valueOf(row[1].toString()) : null;
                            Double proposedHeatRate = row[3] != null ? Double.valueOf(row[3].toString()) : null;
                            
                            if (loadVal != null && proposedHeatRate != null) {
                                proposedHeatRateMap.put(loadVal, proposedHeatRate);
                            }
                        }
                    }
                }
            } catch (Exception dbEx) {
                // Catches 'InvalidDataAccessResourceUsageException' or any custom DB error like 'Asset not found for selected plants.'
                logger.warn("[JMDHeatRate] HRSG Stored procedure execution bypassed/failed for AssetId: [{}] and Plant IDs: [{}]. Exception Message: {}. Proceeding with default values.",
                        assetId, plantIdsStr, dbEx.getMessage());
            }
            
            List<CppAuxBoilerHeatRateDto> resultList = new java.util.ArrayList<>();
            for (CppAuxBoilerHeatRate entity : entities) {
                if (entity == null) continue;
                
                CppAuxBoilerHeatRateDto dto = new CppAuxBoilerHeatRateDto();

                dto.setId(entity.getId() != null ? entity.getId().toString() : null);
                dto.setAssetFkId(entity.getAssetFkId() != null ? entity.getAssetFkId().toString() : null);
                dto.setEquipType(entity.getAssetName() != null ? entity.getAssetName() : null);
                dto.setCppUtility(entity.getUtilityId() != null ? entity.getUtilityId() : null);
                dto.setFinancialYear(entity.getFinancialYear() != null ? entity.getFinancialYear() : null);
                dto.setAuxBoilerLoad(entity.getAuxBoilerLoad() != null ? entity.getAuxBoilerLoad() : null);
                dto.setRemarks(entity.getRemarks() != null ? entity.getRemarks() : "");    
                dto.setCreatedDate(entity.getCreatedDate());
                dto.setUpdatedDate(entity.getUpdatedDate()); 
                dto.setFinalHeatRate(entity.getFinalHeatRate() != null ? entity.getFinalHeatRate() : null);
                dto.setOemHeatRate(entity.getOemHeatRate() != null ? entity.getOemHeatRate() : null);
                dto.setSelectedHeatRate(entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate() : "");
                
                if (entity.getAuxBoilerLoad() != null && prevYearHeatRateMap.containsKey(entity.getAuxBoilerLoad())) {
                    dto.setPrevYearFinalHeatRate(prevYearHeatRateMap.get(entity.getAuxBoilerLoad()));
                } else {
                    dto.setPrevYearFinalHeatRate(0.0); 
                }

                if (entity.getAuxBoilerLoad() != null && proposedHeatRateMap.containsKey(entity.getAuxBoilerLoad())) {
                    dto.setProposedYearFinalHeatRate(proposedHeatRateMap.get(entity.getAuxBoilerLoad()));
                } else {
                    dto.setProposedYearFinalHeatRate(0.0);
                }

                resultList.add(dto);
            }

            logger.info("[JMDHeatRate] getAuxBoilerHeatRateData - found {} heat rate records", resultList.size());
            
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(resultList);
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getAuxBoilerHeatRateData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch HRSG heat rate data: " + e.getMessage());
            vm.setData(null);
        }
        
        return vm;
    }
    // ============================================================
    // ASSET-LEVEL HEAT RATE SUMMARY (HRSG + AUXBOILER)
    // One row per asset — HR is identical across all load rows.
    // ============================================================

    @Override
    public AOPMessageVM getSteamAssetHeatRateSummary(String year, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] getSteamAssetHeatRateSummary - year: {}, plantIds: {}", year, plantIds);
        AOPMessageVM vm = new AOPMessageVM();

        try {
            ensureHeatRateCarryForward(plantIds, year);

            // Resolve plant name + site name once per request
            Map<UUID, Plants> plantMap = new HashMap<>();
            Map<UUID, String> siteNameById = new HashMap<>();
            if (plantIds != null) {
                for (Plants plant : plantsRepository.findAllById(plantIds)) {
                    if (plant == null || plant.getId() == null) continue;
                    plantMap.put(plant.getId(), plant);
                    if (plant.getSiteFkId() != null && !siteNameById.containsKey(plant.getSiteFkId())) {
                        siteNameById.put(plant.getSiteFkId(),
                                siteRepository.findById(plant.getSiteFkId())
                                        .map(site -> site.getName())
                                        .orElse(null));
                    }
                }
            }

            List<CppSteamAssetHeatRateDto> result = new ArrayList<>();
            for (String assetType : new String[]{"HRSG", "AUXBOILER"}) {
                List<CppSteamGenerationAsset> assets = cppSteamGenerationAssetRepository
                        .findByPlantIdsAndAssetType(plantIds, assetType);
                if (assets == null) continue;

                // Same SHP/HP steam filter as the dropdown
                List<CppSteamGenerationAsset> filteredAssets = assets.stream()
                        .filter(a -> a != null && a.getAssetId() != null)
                        .filter(a -> a.getSteamType() != null
                                && ("SHP".equalsIgnoreCase(a.getSteamType().trim())
                                    || "HP".equalsIgnoreCase(a.getSteamType().trim())))
                        .collect(Collectors.toList());
                if (filteredAssets.isEmpty()) continue;

                // One batch query per asset type — rows grouped by asset,
                // ordered by load so the first row per asset is representative
                List<UUID> assetIds = filteredAssets.stream()
                        .map(CppSteamGenerationAsset::getAssetId)
                        .collect(Collectors.toList());

                Map<UUID, List<CppHrsgHeatRate>> hrsgByAsset = "HRSG".equals(assetType)
                        ? cppHrsgHeatRateRepository.findByAssetFkIdInAndFinancialYearNative(assetIds, year)
                                .stream()
                                .filter(e -> e.getAssetFkId() != null)
                                .collect(Collectors.groupingBy(CppHrsgHeatRate::getAssetFkId))
                        : null;
                Map<UUID, List<CppAuxBoilerHeatRate>> auxByAsset = "HRSG".equals(assetType)
                        ? null
                        : cppAuxBoilerHeatRateRepository.findByAssetFkIdInAndFinancialYearNative(assetIds, year)
                                .stream()
                                .filter(e -> e.getAssetFkId() != null)
                                .collect(Collectors.groupingBy(CppAuxBoilerHeatRate::getAssetFkId));

                for (CppSteamGenerationAsset asset : filteredAssets) {
                    result.add(buildSteamAssetHeatRateRow(
                            asset, assetType, year, plantMap, siteNameById,
                            hrsgByAsset != null ? hrsgByAsset.get(asset.getAssetId()) : null,
                            auxByAsset != null ? auxByAsset.get(asset.getAssetId()) : null));
                }
            }

            result.sort(Comparator
                    .comparing(CppSteamAssetHeatRateDto::getSiteName, Comparator.nullsLast(String::compareTo))
                    .thenComparing(CppSteamAssetHeatRateDto::getCppPlantName, Comparator.nullsLast(String::compareTo))
                    .thenComparing(CppSteamAssetHeatRateDto::getAssetName, Comparator.nullsLast(String::compareTo))
                    .thenComparing(CppSteamAssetHeatRateDto::getAssetType, Comparator.nullsLast(String::compareTo)));

            logger.info("[JMDHeatRate] getSteamAssetHeatRateSummary - found {} assets", result.size());
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);

        } catch (Exception e) {
            logger.error("[JMDHeatRate] getSteamAssetHeatRateSummary error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch steam asset heat rate summary: " + e.getMessage());
            vm.setData(null);
        }

        return vm;
    }

    private CppSteamAssetHeatRateDto buildSteamAssetHeatRateRow(
            CppSteamGenerationAsset asset, String assetType, String year,
            Map<UUID, Plants> plantMap, Map<UUID, String> siteNameById,
            List<CppHrsgHeatRate> hrsgEntities, List<CppAuxBoilerHeatRate> auxEntities) {

        CppSteamAssetHeatRateDto dto = new CppSteamAssetHeatRateDto();
        dto.setAssetId(asset.getAssetId() != null ? asset.getAssetId().toString() : null);
        dto.setAssetName(asset.getAssetName());
        dto.setAssetType(assetType);
        dto.setCppPlantFkId(asset.getCppPlantFkId() != null ? asset.getCppPlantFkId().toString() : null);
        dto.setPlantCode(asset.getPlantCode());
        dto.setSteamType(asset.getSteamType());
        dto.setFinancialYear(year);

        Plants plant = asset.getCppPlantFkId() != null ? plantMap.get(asset.getCppPlantFkId()) : null;
        if (plant != null) {
            dto.setCppPlantName(plant.getName());
            if (plant.getSiteFkId() != null) {
                dto.setSiteName(siteNameById.get(plant.getSiteFkId()));
            }
        }

        // Shared values are identical across load rows — first row is representative
        if ("HRSG".equals(assetType) && hrsgEntities != null && !hrsgEntities.isEmpty()) {
            CppHrsgHeatRate first = hrsgEntities.get(0);
            dto.setFinalHeatRate(first.getFinalHeatRate());
            dto.setRemarks(first.getRemarks());
            dto.setCppUtility(first.getUtilityId());
        } else if ("AUXBOILER".equals(assetType) && auxEntities != null && !auxEntities.isEmpty()) {
            CppAuxBoilerHeatRate first = auxEntities.get(0);
            dto.setFinalHeatRate(first.getFinalHeatRate());
            dto.setRemarks(first.getRemarks());
            dto.setCppUtility(first.getUtilityId());
        }
        // Asset with no heat-rate rows yet is still listed with blank values

        return dto;
    }

    @Override
    @Transactional
    public AOPMessageVM updateSteamAssetHeatRateSummary(List<CppSteamAssetHeatRateDto> dtoList, String year) {
        logger.info("[JMDHeatRate] updateSteamAssetHeatRateSummary - processing {} records for year: {}",
                dtoList != null ? dtoList.size() : 0, year);
        AOPMessageVM vm = new AOPMessageVM();

        try {
            if (dtoList == null || dtoList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            List<CppSteamAssetHeatRateDto> failedList = new ArrayList<>();
            List<CppSteamAssetHeatRateDto> validList = new ArrayList<>();

            // ---- Pass 1: basic validation, collect asset ids per type ----
            for (CppSteamAssetHeatRateDto dto : dtoList) {
                if (dto == null) continue;

                try {
                    UUID.fromString(dto.getAssetId());
                } catch (Exception e) {
                    dto.setSaveStatus("Failed");
                    dto.setErrDescription("Invalid asset id");
                    failedList.add(dto);
                    continue;
                }

                String assetType = dto.getAssetType() != null ? dto.getAssetType().trim().toUpperCase() : "";
                if (!"HRSG".equals(assetType) && !"AUXBOILER".equals(assetType)) {
                    dto.setSaveStatus("Failed");
                    dto.setErrDescription("Asset type must be HRSG or AUXBOILER");
                    failedList.add(dto);
                    continue;
                }

                if (dto.getFinalHeatRate() == null) {
                    dto.setSaveStatus("Failed");
                    dto.setErrDescription("Final Heat Rate is required");
                    failedList.add(dto);
                    continue;
                }

                validList.add(dto);
            }

            if (validList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("No valid records to update");
                vm.setData(failedList);
                return vm;
            }

            // ---- Batch fetch all load rows for submitted assets (one query per table) ----
            List<UUID> hrsgAssetIds = validList.stream()
                    .filter(d -> "HRSG".equalsIgnoreCase(d.getAssetType()))
                    .map(d -> UUID.fromString(d.getAssetId()))
                    .distinct()
                    .collect(Collectors.toList());
            List<UUID> auxAssetIds = validList.stream()
                    .filter(d -> "AUXBOILER".equalsIgnoreCase(d.getAssetType()))
                    .map(d -> UUID.fromString(d.getAssetId()))
                    .distinct()
                    .collect(Collectors.toList());

            Map<UUID, List<CppHrsgHeatRate>> hrsgRowsByAsset = hrsgAssetIds.isEmpty()
                    ? new HashMap<>()
                    : cppHrsgHeatRateRepository.findByAssetFkIdInAndFinancialYearNative(hrsgAssetIds, year)
                            .stream()
                            .filter(e -> e.getAssetFkId() != null)
                            .collect(Collectors.groupingBy(CppHrsgHeatRate::getAssetFkId));
            Map<UUID, List<CppAuxBoilerHeatRate>> auxRowsByAsset = auxAssetIds.isEmpty()
                    ? new HashMap<>()
                    : cppAuxBoilerHeatRateRepository.findByAssetFkIdInAndFinancialYearNative(auxAssetIds, year)
                            .stream()
                            .filter(e -> e.getAssetFkId() != null)
                            .collect(Collectors.groupingBy(CppAuxBoilerHeatRate::getAssetFkId));

            int updatedRowCount = 0;

            // ---- Pass 2: remarks validation + one bulk UPDATE per asset ----
            for (CppSteamAssetHeatRateDto dto : validList) {
                UUID assetUuid = UUID.fromString(dto.getAssetId());
                boolean isHrsg = "HRSG".equalsIgnoreCase(dto.getAssetType());

                List<CppHrsgHeatRate> hrsgEntities = isHrsg ? hrsgRowsByAsset.get(assetUuid) : null;
                List<CppAuxBoilerHeatRate> auxEntities = isHrsg ? null : auxRowsByAsset.get(assetUuid);

                boolean hasRows = isHrsg
                        ? (hrsgEntities != null && !hrsgEntities.isEmpty())
                        : (auxEntities != null && !auxEntities.isEmpty());
                if (!hasRows) {
                    dto.setSaveStatus("Failed");
                    dto.setErrDescription("No heat rate records found for this asset and year");
                    failedList.add(dto);
                    continue;
                }

                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";
                String existingRemarks = isHrsg
                        ? (hrsgEntities.get(0).getRemarks() != null ? hrsgEntities.get(0).getRemarks().trim() : "")
                        : (auxEntities.get(0).getRemarks() != null ? auxEntities.get(0).getRemarks().trim() : "");

                boolean changed = isHrsg
                        ? hrsgEntities.stream().anyMatch(e -> isDoubleChanged(e.getFinalHeatRate(), dto.getFinalHeatRate()))
                        : auxEntities.stream().anyMatch(e -> isDoubleChanged(e.getFinalHeatRate(), dto.getFinalHeatRate()));

                if (changed) {
                    if (incomingRemarks.isEmpty()) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when Final Heat Rate is updated");
                        failedList.add(dto);
                        continue;
                    }
                    if (incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because Final Heat Rate changed");
                        failedList.add(dto);
                        continue;
                    }
                } else if (incomingRemarks.isEmpty() || incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                    // Nothing changed — skip silently
                    continue;
                }

                // Asset-level entry is always a manual value — bulk update
                // every load row of the asset in one statement.
                String tableName = isHrsg ? "dbo.CPP_HRSGHeatRate" : "dbo.CPP_AUXBoilerHeatRate";
                if (changed) {
                    updatedRowCount += jdbcTemplate.update(
                            "UPDATE " + tableName +
                                    " SET FinalHeatRate = ?, Remarks = ?, SelectedHeatRate = ?, UpdatedDate = GETDATE()" +
                                    " WHERE Asset_FK_Id = ? AND FinancialYear = ?",
                            dto.getFinalHeatRate(), dto.getRemarks(),
                            SelectedHeatRateType.OTHER.getValue(), assetUuid, year);
                } else {
                    updatedRowCount += jdbcTemplate.update(
                            "UPDATE " + tableName +
                                    " SET Remarks = ?, UpdatedDate = GETDATE()" +
                                    " WHERE Asset_FK_Id = ? AND FinancialYear = ?",
                            dto.getRemarks(), assetUuid, year);
                }
            }

            int savedCount = updatedRowCount;

            if (savedCount > 0) {
                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("Data updated successfully");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage(failedList.isEmpty()
                        ? "No valid records met conditions to update"
                        : "No records could be updated");
                vm.setData(failedList);
            }

        } catch (Exception e) {
            logger.error("[JMDHeatRate] updateSteamAssetHeatRateSummary error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update steam asset heat rate data: " + e.getMessage());
            vm.setData(null);
        }

        return vm;
    }

    // ============================================================
    // STEAM ASSET-LEVEL HEAT RATE — EXPORT / IMPORT
    // ============================================================

    @Override
    public byte[] exportSteamAssetHeatRateExcelData(String year, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] exportSteamAssetHeatRateExcelData - year: {}, plantIds: {}", year, plantIds);
        try {
            AOPMessageVM vm = getSteamAssetHeatRateSummary(year, plantIds);
            List<CppSteamAssetHeatRateDto> data = new ArrayList<>();
            if (vm.getData() instanceof List) {
                for (Object o : (List<?>) vm.getData()) {
                    if (o instanceof CppSteamAssetHeatRateDto) {
                        data.add((CppSteamAssetHeatRateDto) o);
                    }
                }
            }
            return buildSteamAssetHeatRateExcel(data, false);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportSteamAssetHeatRateExcelData error: {}", e.getMessage(), e);
            return null;
        }
    }

    @Override
    public AOPMessageVM importSteamAssetHeatRateExcel(String year, List<UUID> plantIds, MultipartFile file) {
        logger.info("[JMDHeatRate] importSteamAssetHeatRateExcel - year: {}, file: {}", year, file.getOriginalFilename());
        AOPMessageVM vm = new AOPMessageVM();

        try {
            // Asset lookup context — one row per asset from the summary endpoint
            AOPMessageVM summary = getSteamAssetHeatRateSummary(year, plantIds);
            List<CppSteamAssetHeatRateDto> assets = new ArrayList<>();
            if (summary.getData() instanceof List) {
                for (Object o : (List<?>) summary.getData()) {
                    if (o instanceof CppSteamAssetHeatRateDto) {
                        assets.add((CppSteamAssetHeatRateDto) o);
                    }
                }
            }

            Map<String, CppSteamAssetHeatRateDto> byAssetId = new HashMap<>();
            Map<String, CppSteamAssetHeatRateDto> byTypePlantName = new HashMap<>();
            Map<String, List<CppSteamAssetHeatRateDto>> byTypeName = new HashMap<>();
            for (CppSteamAssetHeatRateDto a : assets) {
                if (a.getAssetId() != null) {
                    byAssetId.put(a.getAssetId().trim().toLowerCase(), a);
                }
                String type = a.getAssetType() != null ? a.getAssetType().trim().toUpperCase() : "";
                String name = a.getAssetName() != null ? a.getAssetName().trim().toLowerCase() : null;
                if (type.isEmpty() || name == null) continue;
                byTypeName.computeIfAbsent(type + "|" + name, k -> new ArrayList<>()).add(a);
                String plant = a.getCppPlantName() != null ? a.getCppPlantName().trim().toLowerCase() : "";
                byTypePlantName.put(type + "|" + plant + "|" + name, a);
            }

            List<CppSteamAssetHeatRateDto> dtos = new ArrayList<>();

            try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
                Sheet sheet = workbook.getSheetAt(0);
                Iterator<Row> rowIterator = sheet.iterator();
                if (rowIterator.hasNext()) rowIterator.next(); // header

                while (rowIterator.hasNext()) {
                    Row row = rowIterator.next();
                    if (row == null) continue;

                    CppSteamAssetHeatRateDto dto = new CppSteamAssetHeatRateDto();
                    dto.setFinancialYear(year);
                    try {
                        String cppPlantName = steamAssetCellString(row.getCell(0));
                        String assetName = steamAssetCellString(row.getCell(1));
                        String assetType = steamAssetCellString(row.getCell(2));
                        dto.setFinalHeatRate(steamAssetCellDouble(row.getCell(5), dto));
                        dto.setRemarks(steamAssetCellString(row.getCell(6)));
                        String assetIdCol = steamAssetCellString(row.getCell(7));
                        dto.setRowHash(steamAssetCellString(row.getCell(8)));

                        dto.setCppPlantName(cppPlantName);
                        dto.setAssetName(assetName);
                        dto.setAssetType(assetType);

                        CppSteamAssetHeatRateDto match = null;
                        if (assetIdCol != null) {
                            match = byAssetId.get(assetIdCol.toLowerCase());
                        }
                        if (match == null && assetType != null && assetName != null) {
                            String typeKey = assetType.trim().toUpperCase();
                            String nameKey = assetName.trim().toLowerCase();
                            if (cppPlantName != null) {
                                match = byTypePlantName.get(
                                        typeKey + "|" + cppPlantName.trim().toLowerCase() + "|" + nameKey);
                            }
                            if (match == null) {
                                List<CppSteamAssetHeatRateDto> candidates =
                                        byTypeName.getOrDefault(typeKey + "|" + nameKey, new ArrayList<>());
                                if (candidates.size() == 1) {
                                    match = candidates.get(0);
                                } else if (candidates.size() > 1) {
                                    dto.setSaveStatus("Failed");
                                    dto.setErrDescription(
                                            "Ambiguous asset name — use Asset Id or CPP Plant column to identify");
                                }
                            }
                        }

                        if (match == null && dto.getSaveStatus() == null) {
                            dto.setSaveStatus("Failed");
                            dto.setErrDescription("Asset not found for the selected plants/year");
                        }
                        if (match != null) {
                            dto.setAssetId(match.getAssetId());
                            dto.setAssetType(match.getAssetType());
                            dto.setAssetName(match.getAssetName());
                            dto.setCppPlantName(match.getCppPlantName() != null
                                    ? match.getCppPlantName() : cppPlantName);
                            dto.setSteamType(match.getSteamType());
                            dto.setCppUtility(match.getCppUtility());
                        }
                    } catch (Exception e) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription(e.getMessage());
                    }
                    dtos.add(dto);
                }
            }

            // Rows that failed at parse/resolve stage go straight to failures;
            // the rest go through the same validation + bulk update as the UI save.
            List<CppSteamAssetHeatRateDto> toSave = new ArrayList<>();
            List<CppSteamAssetHeatRateDto> preFailed = new ArrayList<>();
            for (CppSteamAssetHeatRateDto d : dtos) {
                if ("Failed".equalsIgnoreCase(d.getSaveStatus())) {
                    preFailed.add(d);
                } else if (d.getRowHash() != null && d.getRowHash().equals(computeSteamAssetRowHash(d))) {
                    // Row unchanged since export — skip (hash-based change detection)
                } else {
                    toSave.add(d);
                }
            }

            AOPMessageVM saveResult = toSave.isEmpty()
                    ? null
                    : updateSteamAssetHeatRateSummary(toSave, year);

            List<CppSteamAssetHeatRateDto> failedList = new ArrayList<>(preFailed);
            if (saveResult != null && saveResult.getData() instanceof List) {
                for (Object o : (List<?>) saveResult.getData()) {
                    if (o instanceof CppSteamAssetHeatRateDto) {
                        failedList.add((CppSteamAssetHeatRateDto) o);
                    }
                }
            }

            if (saveResult != null && saveResult.getCode() == 500) {
                vm.setCode(500);
                vm.setMessage(saveResult.getMessage());
                vm.setData(null);
                return vm;
            }

            if (!failedList.isEmpty()) {
                byte[] errorBytes = buildSteamAssetHeatRateExcel(failedList, true);
                if (errorBytes != null && errorBytes.length > 0) {
                    vm.setData(Base64.getEncoder().encodeToString(errorBytes));
                    vm.setCode(400);
                    vm.setMessage("Partial data has been saved. Please check the attached error details.");
                } else {
                    vm.setCode(400);
                    vm.setMessage("Partial data has been saved but the error file could not be generated.");
                    vm.setData(null);
                }
            } else {
                vm.setCode(200);
                vm.setMessage("All data has been saved successfully.");
                vm.setData(null);
            }

        } catch (Exception e) {
            logger.error("[JMDHeatRate] importSteamAssetHeatRateExcel error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to process file import: " + e.getMessage());
            vm.setData(null);
        }

        return vm;
    }

    /**
     * Builds the asset-level heat rate Excel. Column layout (round-trips with import):
     * CPP Plant | Asset Name | Asset Type | Steam Type | CPP Utility | Final HR | Remarks | Asset Id [| Error Description]
     * Asset Id is written for import matching but hidden, same as other heat rate exports.
     */
    private byte[] buildSteamAssetHeatRateExcel(List<CppSteamAssetHeatRateDto> rows, boolean withError) {
        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.createSheet("Heat Rate");
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle dataStyle = createDataStyle(workbook);
            CellStyle remarksStyle = createRemarksStyle(workbook);

            String[] headers = withError
                    ? new String[]{"CPP Plant", "Asset Name", "Asset Type", "Steam Type", "CPP Utility",
                            "Final HR", "Remarks", "Asset Id", "_hash", "Status", "Error Description"}
                    : new String[]{"CPP Plant", "Asset Name", "Asset Type", "Steam Type", "CPP Utility",
                            "Final HR", "Remarks", "Asset Id", "_hash"};

            int remarkCol = 6;
            int assetIdCol = 7;
            int hashCol = 8;

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }
            sheet.setColumnHidden(assetIdCol, true);
            sheet.setColumnHidden(hashCol, true);

            int r = 1;
            for (CppSteamAssetHeatRateDto d : rows) {
                if (d == null) continue;
                Row row = sheet.createRow(r++);
                int colNum = 0;

                row.createCell(colNum++).setCellValue(d.getCppPlantName() != null ? d.getCppPlantName() : "");
                row.createCell(colNum++).setCellValue(d.getAssetName() != null ? d.getAssetName() : "");
                row.createCell(colNum++).setCellValue(d.getAssetType() != null ? d.getAssetType() : "");
                row.createCell(colNum++).setCellValue(d.getSteamType() != null ? d.getSteamType() : "");
                row.createCell(colNum++).setCellValue(d.getCppUtility() != null ? d.getCppUtility() : "");

                Cell hrCell = row.createCell(colNum++);
                if (d.getFinalHeatRate() != null) {
                    hrCell.setCellValue(d.getFinalHeatRate());
                }

                Cell remarkCell = row.createCell(colNum++);
                remarkCell.setCellValue(d.getRemarks() != null ? d.getRemarks() : "");
                remarkCell.setCellStyle(remarksStyle);

                row.createCell(colNum++).setCellValue(d.getAssetId() != null ? d.getAssetId() : "");

                String rowHash = d.getRowHash() != null ? d.getRowHash() : computeSteamAssetRowHash(d);
                row.createCell(colNum++).setCellValue(rowHash != null ? rowHash : "");

                if (withError) {
                    row.createCell(colNum++).setCellValue(d.getSaveStatus() != null ? d.getSaveStatus() : "");
                    row.createCell(colNum++).setCellValue(d.getErrDescription() != null ? d.getErrDescription() : "");
                }

                for (int c = 0; c < colNum; c++) {
                    if (c != remarkCol) {
                        row.getCell(c).setCellStyle(dataStyle);
                    }
                }
            }

            for (int i = 0; i < headers.length; i++) {
                if (i == assetIdCol || i == hashCol) {
                    continue;
                }
                if (i == remarkCol) {
                    sheet.setColumnWidth(i, 8000);
                    continue;
                }
                sheet.autoSizeColumn(i);
                applyHeaderMinWidth(sheet, i, headers[i]);
            }

            workbook.write(bos);
            return bos.toByteArray();
        } catch (Exception e) {
            logger.error("[JMDHeatRate] buildSteamAssetHeatRateExcel error: {}", e.getMessage(), e);
            return null;
        }
    }

    private static String steamAssetCellString(Cell cell) {
        if (cell == null) return null;
        String val = new DataFormatter().formatCellValue(cell).trim();
        return val.isEmpty() ? null : val;
    }

    private static Double steamAssetCellDouble(Cell cell, CppSteamAssetHeatRateDto dto) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            return null;
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            return cell.getNumericCellValue();
        }
        String val = cell.getStringCellValue().trim();
        if (val.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(val);
        } catch (NumberFormatException e) {
            dto.setSaveStatus("Failed");
            dto.setErrDescription("Please enter numeric values");
            return null;
        }
    }

    @Override
    public AOPMessageVM getCcppHeatRateData(UUID assetId, String year, String startDate, String endDate, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] getAuxBoilerHeatRateData - assetId: {}, year: {}, startDate: {}, endDate: {}, plantIds: {}", 
                assetId, year, startDate, endDate, plantIds);
        
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            String prevYear = null;
            if (year != null && year.contains("-")) {
                String[] parts = year.split("-");
                int startYear = Integer.parseInt(parts[0]);
                int endYear = Integer.parseInt(parts[1]);
                prevYear = (startYear - 1) + "-" + (endYear - 1);
            }

            List<CppCCPPHeatRate> entities = cppCCPPHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, year);
            if (entities == null) {
                entities = new java.util.ArrayList<>();
            }
            if (entities.isEmpty()) {
                ensureHeatRateCarryForward(plantIds, year);
                entities = cppCCPPHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, year);
                if (entities == null) {
                    entities = new java.util.ArrayList<>();
                }
            }
            
            List<CppCCPPHeatRate> prevEntities = new java.util.ArrayList<>();
            if (prevYear != null) {
                prevEntities = cppCCPPHeatRateRepository.findByAssetFkIdAndFinancialYearNative(assetId, prevYear);
                if (prevEntities == null) prevEntities = new java.util.ArrayList<>();
            }
          
            java.util.Map<Double, Double> prevYearHeatRateMap = new java.util.HashMap<>();
            for (CppCCPPHeatRate prevEntity : prevEntities) {
                if (prevEntity != null && prevEntity.getCcppLoad() != null) {
                    prevYearHeatRateMap.put(prevEntity.getCcppLoad(), prevEntity.getFinalHeatRate());
                }
            }

            java.util.Map<Double, Double> proposedHeatRateMap = new java.util.HashMap<>();
            
            String plantIdsStr = "";
            if (plantIds != null && !plantIds.isEmpty()) {
                plantIdsStr = plantIds.stream()
                        .map(UUID::toString)
                        .collect(java.util.stream.Collectors.joining(","));
            }
            
            // ISOLATED TRY-CATCH GUARD: Prevents custom Stored Procedure business rule violations from breaking execution flow
            try {
                List<Object[]> spResultList = cppCCPPHeatRateRepository.executeCalculateCommonCCPPHeatRateSP(
                        startDate, endDate, assetId, plantIdsStr
                );

                if (spResultList != null) {
                    for (Object[] row : spResultList) {
                        if (row != null && row.length > 3) {
                            Double loadVal = row[1] != null ? Double.valueOf(row[1].toString()) : null;
                            Double proposedHeatRate = row[3] != null ? Double.valueOf(row[3].toString()) : null;
                            
                            if (loadVal != null && proposedHeatRate != null) {
                                proposedHeatRateMap.put(loadVal, proposedHeatRate);
                            }
                        }
                    }
                }
            } catch (Exception dbEx) {
                // Catches 'InvalidDataAccessResourceUsageException' or any custom DB error like 'Asset not found for selected plants.'
                logger.warn("[JMDHeatRate] HRSG Stored procedure execution bypassed/failed for AssetId: [{}] and Plant IDs: [{}]. Exception Message: {}. Proceeding with default values.",
                        assetId, plantIdsStr, dbEx.getMessage());
            }
            
            List<CppCcppHeatRateDto> resultList = new java.util.ArrayList<>();
            for (CppCCPPHeatRate entity : entities) {
                if (entity == null) continue;
                
                CppCcppHeatRateDto dto = new CppCcppHeatRateDto();

                dto.setId(entity.getId() != null ? entity.getId().toString() : null);
                dto.setAssetFkId(entity.getAssetFkId() != null ? entity.getAssetFkId().toString() : null);
                dto.setEquipType(entity.getAssetName() != null ? entity.getAssetName() : null);
                dto.setCppUtility(entity.getUtilityId() != null ? entity.getUtilityId() : null);
                dto.setFinancialYear(entity.getFinancialYear() != null ? entity.getFinancialYear() : null);
                dto.setCcppLoad(entity.getCcppLoad() != null ? entity.getCcppLoad() : null);
                dto.setRemarks(entity.getRemarks() != null ? entity.getRemarks() : "");    
                dto.setCreatedDate(entity.getCreatedDate());
                dto.setUpdatedDate(entity.getUpdatedDate()); 
                dto.setFinalHeatRate(entity.getFinalHeatRate() != null ? entity.getFinalHeatRate() : null);
                dto.setOemHeatRate(entity.getOemHeatRate() != null ? entity.getOemHeatRate() : null);
                dto.setSelectedHeatRate(entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate() : "");
                
                if (entity.getCcppLoad() != null && prevYearHeatRateMap.containsKey(entity.getCcppLoad())) {
                    dto.setPrevYearFinalHeatRate(prevYearHeatRateMap.get(entity.getCcppLoad()));
                } else {
                    dto.setPrevYearFinalHeatRate(0.0); 
                }

                if (entity.getCcppLoad() != null && proposedHeatRateMap.containsKey(entity.getCcppLoad())) {
                    dto.setProposedYearFinalHeatRate(proposedHeatRateMap.get(entity.getCcppLoad()));
                } else {
                    dto.setProposedYearFinalHeatRate(0.0);
                }

                resultList.add(dto);
            }

            logger.info("[JMDHeatRate] getAuxBoilerHeatRateData - found {} heat rate records", resultList.size());
            
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(resultList);
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getAuxBoilerHeatRateData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch HRSG heat rate data: " + e.getMessage());
            vm.setData(null);
        }
        
        return vm;
    }

    @Override
    public AOPMessageVM importGTHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file) {
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        try {
            
            List<CppGtHeatRateDto> data = readGTHeatRateData(file.getInputStream(), year);
            
            if (data != null && !data.isEmpty()) {
                CppGtHeatRateDto firstRow = data.get(0);
                if (assetId == null && firstRow.getAssetFkId() != null) {
                    assetId = UUID.fromString(firstRow.getAssetFkId());
                }
            }

            aopMessageVM = saveGTHeatRateData(data, year);
            
            List<CppGtHeatRateDto> failedList = (List<CppGtHeatRateDto>) aopMessageVM.getData();

            if (failedList != null && !failedList.isEmpty()) {
                byte[] fileByteArray = exportGTHeatRateExcelData(
                    assetId,     
                    year,        
                    startDate,   
                    endDate,    
                    plantIds,    
                    true,        
                    failedList   
                );
                
                if (fileByteArray != null && fileByteArray.length > 0) {
                    String base64File = Base64.getEncoder().encodeToString(fileByteArray);
                    aopMessageVM.setData(base64File);
                    aopMessageVM.setCode(400);
                    aopMessageVM.setMessage("Partial data has been saved. Please check the attached error details.");
                }
            } else {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All data has been saved successfully.");
                aopMessageVM.setData(null);
            }

            return aopMessageVM;
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error importing GT heat rate data: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to process file import: " + e.getMessage());
            aopMessageVM.setData(null);
        }
        return aopMessageVM;
    }
    
    // ============================================================
    // GT HEAT RATE - ALL ASSETS (multi-plant) EXPORT / IMPORT
    // ============================================================

    @Override
    public byte[] exportGTHeatRateAllExcelData(String year, String startDate, String endDate,
                                               List<UUID> plantIds, boolean isAfterSave, List<CppGtHeatRateDto> dtoList) {
        try {
            if (!isAfterSave || dtoList == null) {
                dtoList = buildGTHeatRateAllDtos(year, startDate, endDate, plantIds);
            }
            if (dtoList == null) {
                dtoList = new java.util.ArrayList<>();
            }
            try (Workbook workbook = new XSSFWorkbook();
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

                Sheet sheet = workbook.createSheet("Heat Rate");
                CellStyle headerStyle = createHeaderStyle(workbook);
                CellStyle dataStyle = createDataStyle(workbook);
                CellStyle remarksStyle = createRemarksStyle(workbook);
                List<String> headerList = new java.util.ArrayList<>(java.util.Arrays.asList(
                    "CPP Plant", "Equipment Type", "CPP Utility", "GT Load", "OEM HR",
                    "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)",
                    "Final HR", "Free Steam Factor", "Remark", "Selected Heat Rate", "Id", "Asset Id", "_hash"
                ));

                if (isAfterSave) {
                    headerList.add("Status");
                    headerList.add("Error Description");
                }

                int rowNum = 0;
                Row headerRow = sheet.createRow(rowNum++);
                for (int i = 0; i < headerList.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(headerList.get(i));
                    cell.setCellStyle(headerStyle);
                }
                sheet.setColumnHidden(10, true);
                sheet.setColumnHidden(11, true);
                sheet.setColumnHidden(12, true);
                sheet.setColumnHidden(13, true);
                for (CppGtHeatRateDto dto : dtoList) {
                    Row row = sheet.createRow(rowNum++);
                    int colNum = 0;

                    row.createCell(colNum++).setCellValue(dto.getCppPlantName() != null ? dto.getCppPlantName() : "");
                    row.createCell(colNum++).setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
                    row.createCell(colNum++).setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                    row.createCell(colNum++).setCellValue(dto.getGtLoad() != null ? dto.getGtLoad() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getPrevYearFinalHeatRate() != null ? dto.getPrevYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getProposedYearFinalHeatRate() != null ? dto.getProposedYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFreeSteamFactor() != null ? dto.getFreeSteamFactor() : 0.0);

                    Cell remarkCell = row.createCell(colNum++);
                    remarkCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    remarkCell.setCellStyle(remarksStyle);

                    row.createCell(colNum++).setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
                    row.createCell(colNum++).setCellValue(dto.getId() != null ? dto.getId() : "");
                    row.createCell(colNum++).setCellValue(dto.getAssetFkId() != null ? dto.getAssetFkId() : "");

                    // col 13 – row hash (hidden, used for change detection at import time)
                    // For error files (isAfterSave) preserve the hash embedded in the uploaded file
                    String gtRowHash = dto.getRowHash() != null ? dto.getRowHash() : computeGtRowHash(dto);
                    row.createCell(colNum++).setCellValue(gtRowHash != null ? gtRowHash : "");

                    if (isAfterSave) {
                        row.createCell(colNum++).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                        row.createCell(colNum++).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    }

                    for (int c = 0; c < colNum; c++) {
                        if (c != 9) {
                            row.getCell(c).setCellStyle(dataStyle);
                        }
                    }
                }

                for (int i = 0; i < headerList.size(); i++) {
                    if (i == 9) {
                        sheet.setColumnWidth(i, 8000);
                        continue;
                    }
                    if (i >= 10 && i <= 13) {
                        continue;
                    }
                    sheet.autoSizeColumn(i);
                    applyHeaderMinWidth(sheet, i, headerList.get(i));
                }

                workbook.write(outputStream);
                return outputStream.toByteArray();
            }
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportGTHeatRateAllExcelData error: {}", e.getMessage(), e);
        }
        return null;
    }

    private List<CppGtHeatRateDto> buildGTHeatRateAllDtos(String year, String startDate, String endDate, List<UUID> plantIds) {
        List<CppGtHeatRateDto> allDtos = new java.util.ArrayList<>();
        if (plantIds == null || plantIds.isEmpty()) {
            return allDtos;
        }

        Map<UUID, String> plantNameMap = getPlantNameMap(plantIds);
        List<PowerGenerationAsset> assets = assetRepository.findByPlantIdsAndAssetType(plantIds, "GT");
        if (assets == null) {
            return allDtos;
        }

        assets.sort((a, b) -> {
            String plantA = plantNameMap.getOrDefault(a.getCppPlantFkId(), "");
            String plantB = plantNameMap.getOrDefault(b.getCppPlantFkId(), "");
            int cmp = plantA.compareToIgnoreCase(plantB);
            if (cmp != 0) return cmp;
            return String.valueOf(a.getAssetName()).compareToIgnoreCase(String.valueOf(b.getAssetName()));
        });

        // Parallel per-asset fetch: each call runs JPA queries + a stored procedure,
        // so running assets concurrently avoids N+1 sequential DB roundtrips on export.
        List<List<CppGtHeatRateDto>> perAssetDtos = assets.parallelStream()
                .map(asset -> {
                    List<CppGtHeatRateDto> list = new java.util.ArrayList<>();
                    try {
                        AOPMessageVM vm = getGTHeatRateData(asset.getAssetId(), year, startDate, endDate, plantIds);
                        if (vm != null && vm.getData() instanceof List) {
                            List<CppGtHeatRateDto> assetDtos = (List<CppGtHeatRateDto>) vm.getData();
                            for (CppGtHeatRateDto dto : assetDtos) {
                                if (dto == null) continue;
                                dto.setCppPlantName(plantNameMap.get(asset.getCppPlantFkId()));
                                if (asset.getAssetId() != null) {
                                    dto.setAssetFkId(asset.getAssetId().toString());
                                }
                                list.add(dto);
                            }
                        }
                    } catch (Exception e) {
                        logger.warn("[JMDHeatRate] Failed to build GT heat rate rows for asset {}: {}", asset.getAssetId(), e.getMessage());
                    }
                    return list;
                })
                .collect(java.util.stream.Collectors.toList());
        perAssetDtos.forEach(allDtos::addAll);
        return allDtos;
    }

    private Map<UUID, String> getPlantNameMap(List<UUID> plantIds) {
        Map<UUID, String> map = new HashMap<>();
        try {
            List<Plants> plants = plantsRepository.findAllById(plantIds);
            if (plants != null) {
                for (Plants p : plants) {
                    String name = p.getName() != null ? p.getName() : p.getDisplayName();
                    map.put(p.getId(), name);
                }
            }
        } catch (Exception e) {
            logger.warn("[JMDHeatRate] Failed to resolve plant names: {}", e.getMessage());
        }
        return map;
    }

    @Override
    public AOPMessageVM importGTHeatRateAllData(String year, String startDate, String endDate, List<UUID> plantIds, MultipartFile file) {
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        try {
            List<CppGtHeatRateDto> data = readGTHeatRateAllData(file.getInputStream(), year);

            aopMessageVM = saveGTHeatRateAllData(data, year, plantIds);

            List<CppGtHeatRateDto> failedList = (List<CppGtHeatRateDto>) aopMessageVM.getData();

            if (failedList != null && !failedList.isEmpty()) {
                byte[] fileByteArray = exportGTHeatRateAllExcelData(
                    year, startDate, endDate, plantIds, true, failedList
                );

                if (fileByteArray != null && fileByteArray.length > 0) {
                    String base64File = Base64.getEncoder().encodeToString(fileByteArray);
                    aopMessageVM.setData(base64File);
                    aopMessageVM.setCode(400);
                    aopMessageVM.setMessage("Partial data has been saved. Please check the attached error details.");
                }
            } else {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All data has been saved successfully.");
                aopMessageVM.setData(null);
            }

            return aopMessageVM;

        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error importing all GT heat rate data: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to process file import: " + e.getMessage());
            aopMessageVM.setData(null);
        }
        return aopMessageVM;
    }

    public List<CppGtHeatRateDto> readGTHeatRateAllData(InputStream inputStream, String year) {
        List<CppGtHeatRateDto> cppGtHeatRateDtos = new ArrayList<>();

        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);

            Iterator<Row> rowIterator = sheet.iterator();

            if (rowIterator.hasNext())
                rowIterator.next();

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();

                CppGtHeatRateDto dto = new CppGtHeatRateDto();
                try {
                    dto.setCppPlantName(getStringCellValue(row.getCell(0), dto));
                    dto.setEquipType(getStringCellValue(row.getCell(1), dto));
                    dto.setCppUtility(getStringCellValue(row.getCell(2), dto));
                    dto.setGtLoad(getNumericCellValue(row.getCell(3), dto));
                    dto.setOemHeatRate(getNumericCellValue(row.getCell(4), dto));
                    dto.setPrevYearFinalHeatRate(getNumericCellValue(row.getCell(5), dto));
                    dto.setProposedYearFinalHeatRate(getNumericCellValue(row.getCell(6), dto));
                    dto.setFinalHeatRate(getNumericCellValue(row.getCell(7), dto));
                    dto.setFreeSteamFactor(getNumericCellValue(row.getCell(8), dto));
                    dto.setRemarks(getStringCellValue(row.getCell(9), dto));
                    dto.setFinancialYear(year);
                    dto.setSelectedHeatRate(getStringCellValue(row.getCell(10), dto));
                    dto.setId(getStringCellValue(row.getCell(11), dto));
                    dto.setAssetFkId(getStringCellValue(row.getCell(12), dto));
                    dto.setRowHash(getStringCellValue(row.getCell(13), dto));
                }
                catch (Exception e) {
                    e.printStackTrace();
                    dto.setErrDescription(e.getMessage());
                    dto.setSaveStatus("Failed");
                }
                cppGtHeatRateDtos.add(dto);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return cppGtHeatRateDtos;
    }

    private AOPMessageVM saveGTHeatRateAllData(List<CppGtHeatRateDto> dtoList, String year, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] saveGTHeatRateAllData - processing {} records for year: {}",
                dtoList != null ? dtoList.size() : 0, year);

        AOPMessageVM vm = new AOPMessageVM();

        try {
            if (dtoList == null || dtoList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            // ---- Load GT assets and plant lookup context once ----
            List<PowerGenerationAsset> assets = new java.util.ArrayList<>();
            if (plantIds != null && !plantIds.isEmpty()) {
                List<PowerGenerationAsset> found = assetRepository.findByPlantIdsAndAssetType(plantIds, "GT");
                if (found != null) assets.addAll(found);
            }

            Map<UUID, PowerGenerationAsset> assetById = new HashMap<>();
            Map<String, List<PowerGenerationAsset>> assetsByPlantAndName = new HashMap<>();
            Map<String, List<PowerGenerationAsset>> assetsByName = new HashMap<>();
            for (PowerGenerationAsset a : assets) {
                if (a.getAssetId() != null) assetById.put(a.getAssetId(), a);
                String nameKey = a.getAssetName() != null ? a.getAssetName().trim().toLowerCase() : null;
                if (nameKey != null) {
                    assetsByName.computeIfAbsent(nameKey, k -> new java.util.ArrayList<>()).add(a);
                    if (a.getCppPlantFkId() != null) {
                        assetsByPlantAndName.computeIfAbsent(a.getCppPlantFkId() + "|" + nameKey, k -> new java.util.ArrayList<>()).add(a);
                    }
                }
            }

            Map<String, UUID> plantLookup = new HashMap<>();
            try {
                List<Plants> plants = plantsRepository.findAllById(plantIds);
                if (plants != null) {
                    for (Plants p : plants) {
                        for (String candidate : new String[]{p.getName(), p.getDisplayName(), p.getSourceName()}) {
                            if (candidate != null && !candidate.trim().isEmpty()) {
                                plantLookup.putIfAbsent(candidate.trim().toLowerCase(), p.getId());
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("[JMDHeatRate] Failed to build plant lookup for import: {}", e.getMessage());
            }

            Map<UUID, List<CppGtHeatRate>> entitiesByAsset = new HashMap<>();
            List<CppGtHeatRateDto> failedList = new java.util.ArrayList<>();
            List<CppGtHeatRate> entitiesToSave = new java.util.ArrayList<>();

            for (CppGtHeatRateDto dto : dtoList) {
                if (dto == null) continue;

                if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
                    failedList.add(dto);
                    continue;
                }

                // ---- Hash-based change detection: skip rows unchanged since export ----
                if (dto.getRowHash() != null && dto.getRowHash().equals(computeGtRowHash(dto))) {
                    continue;
                }

                // ---- Resolve target asset (hidden Asset Id -> CPP Plant + Equipment -> unique Equipment) ----
                PowerGenerationAsset resolvedAsset = null;
                if (dto.getAssetFkId() != null && !dto.getAssetFkId().trim().isEmpty()) {
                    try {
                        resolvedAsset = assetById.get(UUID.fromString(dto.getAssetFkId().trim()));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (resolvedAsset == null && dto.getCppPlantName() != null && !dto.getCppPlantName().trim().isEmpty()
                        && dto.getEquipType() != null && !dto.getEquipType().trim().isEmpty()) {
                    UUID plantId = plantLookup.get(dto.getCppPlantName().trim().toLowerCase());
                    if (plantId != null) {
                        List<PowerGenerationAsset> candidates = assetsByPlantAndName.get(
                                plantId + "|" + dto.getEquipType().trim().toLowerCase());
                        if (candidates != null && !candidates.isEmpty()) {
                            resolvedAsset = candidates.get(0);
                        }
                    }
                }
                if (resolvedAsset == null && dto.getEquipType() != null && !dto.getEquipType().trim().isEmpty()) {
                    List<PowerGenerationAsset> candidates = assetsByName.get(dto.getEquipType().trim().toLowerCase());
                    if (candidates != null && candidates.size() == 1) {
                        resolvedAsset = candidates.get(0);
                    }
                }

                // ---- Resolve existing heat-rate entity ----
                CppGtHeatRate entity = null;
                if (dto.getId() != null && !dto.getId().trim().isEmpty()) {
                    try {
                        entity = cppGtHeatRateRepository.findById(UUID.fromString(dto.getId().trim())).orElse(null);
                    } catch (IllegalArgumentException e) {
                        logger.warn("[JMDHeatRate] Invalid UUID format provided: {}", dto.getId());
                    }
                }

                UUID resolvedAssetId = resolvedAsset != null ? resolvedAsset.getAssetId() : null;
                if (entity == null && resolvedAssetId != null && dto.getGtLoad() != null) {
                    List<CppGtHeatRate> assetEntities = entitiesByAsset.computeIfAbsent(resolvedAssetId,
                            k -> {
                                List<CppGtHeatRate> list = cppGtHeatRateRepository
                                        .findByAssetFkIdAndFinancialYearNative(k, year);
                                return list != null ? list : new java.util.ArrayList<>();
                            });
                    for (CppGtHeatRate candidate : assetEntities) {
                        if (candidate.getGtLoad() != null
                                && Double.compare(candidate.getGtLoad(), dto.getGtLoad()) == 0) {
                            entity = candidate;
                            break;
                        }
                    }
                }

                boolean isNewEntity = false;
                if (entity == null) {
                    if (resolvedAsset == null) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Unable to identify CPP Plant / asset for this row");
                        failedList.add(dto);
                        continue;
                    }
                    entity = new CppGtHeatRate();
                    entity.setAssetFkId(resolvedAsset.getAssetId());
                    entity.setAssetName(resolvedAsset.getAssetName());
                    entity.setFinancialYear(year);
                    entity.setCreatedDate(new java.util.Date());
                    entity.setUpdatedDate(new java.util.Date());
                    // Copy utility id from an existing row of the same asset/year when available
                    List<CppGtHeatRate> siblings = entitiesByAsset.computeIfAbsent(resolvedAssetId,
                            k -> {
                                List<CppGtHeatRate> list = cppGtHeatRateRepository
                                        .findByAssetFkIdAndFinancialYearNative(k, year);
                                return list != null ? list : new java.util.ArrayList<>();
                            });
                    if (!siblings.isEmpty() && siblings.get(0).getUtilityId() != null) {
                        entity.setUtilityId(siblings.get(0).getUtilityId());
                    }
                    isNewEntity = true;
                }

                // ---- Change detection + remarks validation (updates only) ----
                boolean isValueChanged = false;
                if (!isNewEntity) {
                    if (isDoubleChanged(entity.getGtLoad(), dto.getGtLoad())) isValueChanged = true;
                    if (isDoubleChanged(entity.getOemHeatRate(), dto.getOemHeatRate())) isValueChanged = true;
                    if (isDoubleChanged(entity.getFinalHeatRate(), dto.getFinalHeatRate())) isValueChanged = true;
                    if (isDoubleChanged(entity.getFreeSteamFactor(), dto.getFreeSteamFactor())) isValueChanged = true;

                    String existingSelectedHR = entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate().trim() : "";
                    String incomingSelectedHR = dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate().trim() : "";
                    if (!existingSelectedHR.equalsIgnoreCase(incomingSelectedHR)) {
                        isValueChanged = true;
                    }
                }

                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

                if (isValueChanged) {
                    if (incomingRemarks.isEmpty()) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when data values are updated");
                        failedList.add(dto);
                        continue;
                    }

                    String existingRemarks = entity.getRemarks() != null ? entity.getRemarks().trim() : "";
                    if (incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because data values changed");
                        failedList.add(dto);
                        continue;
                    }
                }

                entity.setGtLoad(dto.getGtLoad());
                entity.setOemHeatRate(dto.getOemHeatRate());
                entity.setFinalHeatRate(dto.getFinalHeatRate());
                entity.setFreeSteamFactor(dto.getFreeSteamFactor());
                entity.setSelectedHeatRate(dto.getSelectedHeatRate());
                entity.setRemarks(dto.getRemarks());
                entity.setUpdatedDate(new java.util.Date());

                entitiesToSave.add(entity);
            }

            if (!entitiesToSave.isEmpty()) {
                List<CppGtHeatRate> savedEntities = cppGtHeatRateRepository.saveAll(entitiesToSave);
                logger.info("[JMDHeatRate] saveGTHeatRateAllData - successfully saved {} records", savedEntities.size());

                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("Data updated successfully");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage("No valid records met conditions to update");
                vm.setData(failedList);
            }

        } catch (Exception e) {
            logger.error("[JMDHeatRate] saveGTHeatRateAllData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update GT heat rate data: " + e.getMessage());
            vm.setData(null);
        }

        return vm;
    }

    // ============================================================
    // STG HEAT RATE - ALL ASSETS (multi-plant) EXPORT / IMPORT
    // ============================================================

    @Override
    public byte[] exportSTGHeatRateAllExcelData(String year, String startDate, String endDate,
                                               List<UUID> plantIds, boolean isAfterSave, List<STGHeatRateDTO> dtoList) {
        try {
            if (!isAfterSave || dtoList == null) {
                dtoList = buildSTGHeatRateAllDtos(year, startDate, endDate, plantIds);
            }
            if (dtoList == null) {
                dtoList = new java.util.ArrayList<>();
            }
            boolean isHmd = isHmdSite(plantIds);
            if (isHmd) {
                ensureCondensingPowerForExport(dtoList, startDate, endDate, year, plantIds);
            }
            try (Workbook workbook = new XSSFWorkbook();
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

                Sheet sheet = workbook.createSheet("Heat Rate");
                CellStyle headerStyle = createHeaderStyle(workbook);
                CellStyle dataStyle = createDataStyle(workbook);
                CellStyle remarksStyle = createRemarksStyle(workbook);
                List<String> headerList = new java.util.ArrayList<>(java.util.Arrays.asList(
                    "CPP Plant", "Equipment Type", "CPP Utility", "STG Load (MW)", "OEM HR",
                    "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)",
                    "Final HR"
                ));
                if (isHmd) {
                    headerList.add("Net sp. stm cond. power");
                }
                headerList.addAll(java.util.Arrays.asList(
                    "Remark", "Selected Heat Rate", "Id", "Asset Id", "_hash"
                ));

                if (isAfterSave) {
                    headerList.add("Status");
                    headerList.add("Error Description");
                }

                int remarkCol = isHmd ? 9 : 8;
                int hiddenStartCol = remarkCol + 1;

                int rowNum = 0;
                Row headerRow = sheet.createRow(rowNum++);
                for (int i = 0; i < headerList.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(headerList.get(i));
                    cell.setCellStyle(headerStyle);
                }
                sheet.setColumnHidden(hiddenStartCol, true);
                sheet.setColumnHidden(hiddenStartCol + 1, true);
                sheet.setColumnHidden(hiddenStartCol + 2, true);
                sheet.setColumnHidden(hiddenStartCol + 3, true);
                for (STGHeatRateDTO dto : dtoList) {
                    Row row = sheet.createRow(rowNum++);
                    int colNum = 0;

                    row.createCell(colNum++).setCellValue(dto.getCppPlantName() != null ? dto.getCppPlantName() : "");
                    row.createCell(colNum++).setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
                    row.createCell(colNum++).setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                    row.createCell(colNum++).setCellValue(dto.getStgLoad() != null ? dto.getStgLoad() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getPreviousYearHeatRate() != null ? dto.getPreviousYearHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getProposedHeatRate() != null ? dto.getProposedHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);

                    if (isHmd) {
                        row.createCell(colNum++).setCellValue(dto.getCondensingPower() != null ? dto.getCondensingPower() : 0.0);
                    }

                    Cell remarkCell = row.createCell(colNum++);
                    remarkCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    remarkCell.setCellStyle(remarksStyle);

                    row.createCell(colNum++).setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
                    row.createCell(colNum++).setCellValue(dto.getId() != null ? dto.getId() : "");
                    row.createCell(colNum++).setCellValue(dto.getAssetFkId() != null ? dto.getAssetFkId() : "");

                    // col - row hash (hidden, used for change detection at import time)
                    // For error files (isAfterSave) preserve the hash embedded in the uploaded file
                    String stgRowHash = dto.getRowHash() != null ? dto.getRowHash() : computeStgRowHash(dto);
                    row.createCell(colNum++).setCellValue(stgRowHash != null ? stgRowHash : "");

                    if (isAfterSave) {
                        row.createCell(colNum++).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                        row.createCell(colNum++).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    }

                    for (int c = 0; c < colNum; c++) {
                        if (c != remarkCol) {
                            row.getCell(c).setCellStyle(dataStyle);
                        }
                    }
                }

                for (int i = 0; i < headerList.size(); i++) {
                    if (i == remarkCol) {
                        sheet.setColumnWidth(i, 8000);
                        continue;
                    }
                    if (i >= hiddenStartCol && i <= hiddenStartCol + 3) {
                        continue;
                    }
                    sheet.autoSizeColumn(i);
                    applyHeaderMinWidth(sheet, i, headerList.get(i));
                }

                workbook.write(outputStream);
                return outputStream.toByteArray();
            }
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportSTGHeatRateAllExcelData error: {}", e.getMessage(), e);
        }
        return null;
    }

    private List<STGHeatRateDTO> buildSTGHeatRateAllDtos(String year, String startDate, String endDate, List<UUID> plantIds) {
        List<STGHeatRateDTO> allDtos = new java.util.ArrayList<>();
        if (plantIds == null || plantIds.isEmpty()) {
            return allDtos;
        }

        Map<UUID, String> plantNameMap = getPlantNameMap(plantIds);
        List<PowerGenerationAsset> assets = assetRepository.findByPlantIdsAndAssetType(plantIds, "STG");
        if (assets == null) {
            return allDtos;
        }

        assets.sort((a, b) -> {
            String plantA = plantNameMap.getOrDefault(a.getCppPlantFkId(), "");
            String plantB = plantNameMap.getOrDefault(b.getCppPlantFkId(), "");
            int cmp = plantA.compareToIgnoreCase(plantB);
            if (cmp != 0) return cmp;
            return String.valueOf(a.getAssetName()).compareToIgnoreCase(String.valueOf(b.getAssetName()));
        });

        // Parallel per-asset fetch: each call runs JPA queries + a stored procedure,
        // so running assets concurrently avoids N+1 sequential DB roundtrips on export.
        List<List<STGHeatRateDTO>> perAssetDtos = assets.parallelStream()
                .map(asset -> {
                    List<STGHeatRateDTO> list = new java.util.ArrayList<>();
                    try {
                        AOPMessageVM vm = getSTGHeatRate(asset.getAssetId() != null ? asset.getAssetId().toString() : null,
                                year, startDate, endDate, plantIds);
                        if (vm != null && vm.getData() instanceof List) {
                            List<STGHeatRateDTO> assetDtos = (List<STGHeatRateDTO>) vm.getData();
                            for (STGHeatRateDTO dto : assetDtos) {
                                if (dto == null) continue;
                                dto.setCppPlantName(plantNameMap.get(asset.getCppPlantFkId()));
                                if (asset.getAssetId() != null) {
                                    dto.setAssetFkId(asset.getAssetId().toString());
                                }
                                list.add(dto);
                            }
                        }
                    } catch (Exception e) {
                        logger.warn("[JMDHeatRate] Failed to build STG heat rate rows for asset {}: {}", asset.getAssetId(), e.getMessage());
                    }
                    return list;
                })
                .collect(java.util.stream.Collectors.toList());
        perAssetDtos.forEach(allDtos::addAll);
        return allDtos;
    }

    @Override
    public AOPMessageVM importSTGHeatRateAllData(String year, String startDate, String endDate, List<UUID> plantIds, MultipartFile file) {
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        try {
            List<STGHeatRateDTO> data = readSTGHeatRateAllData(file.getInputStream(), year);

            aopMessageVM = saveSTGHeatRateAllData(data, year, plantIds);

            List<STGHeatRateDTO> failedList = (List<STGHeatRateDTO>) aopMessageVM.getData();

            if (failedList != null && !failedList.isEmpty()) {
                byte[] fileByteArray = exportSTGHeatRateAllExcelData(
                    year, startDate, endDate, plantIds, true, failedList
                );

                if (fileByteArray != null && fileByteArray.length > 0) {
                    String base64File = Base64.getEncoder().encodeToString(fileByteArray);
                    aopMessageVM.setData(base64File);
                    aopMessageVM.setCode(400);
                    aopMessageVM.setMessage("Partial data has been saved. Please check the attached error details.");
                }
            } else {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All data has been saved successfully.");
                aopMessageVM.setData(null);
            }

            return aopMessageVM;

        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error importing all STG heat rate data: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to process file import: " + e.getMessage());
            aopMessageVM.setData(null);
        }
        return aopMessageVM;
    }

    public List<STGHeatRateDTO> readSTGHeatRateAllData(InputStream inputStream, String year) {
        List<STGHeatRateDTO> stgHeatRateDTOs = new ArrayList<>();

        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);

            Iterator<Row> rowIterator = sheet.iterator();

            // Resolve columns by header name so optional columns (e.g.
            // CondensingPower on HMD) don't shift the fixed positions.
            Map<String, Integer> headerIndex = new HashMap<>();
            if (rowIterator.hasNext()) {
                Row headerRow = rowIterator.next();
                for (Cell cell : headerRow) {
                    if (cell.getCellType() == CellType.STRING) {
                        String header = cell.getStringCellValue();
                        if (header != null && !header.trim().isEmpty()) {
                            headerIndex.put(header.trim().toLowerCase(), cell.getColumnIndex());
                        }
                    }
                }
            }

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();

                STGHeatRateDTO dto = new STGHeatRateDTO();
                try {
                    dto.setCppPlantName(getStringCellValue(row.getCell(headerCol(headerIndex, "cpp plant", 0)), dto));
                    dto.setEquipType(getStringCellValue(row.getCell(headerCol(headerIndex, "equipment type", 1)), dto));
                    dto.setCppUtility(getStringCellValue(row.getCell(headerCol(headerIndex, "cpp utility", 2)), dto));
                    dto.setStgLoad(getNumericCellValue(row.getCell(headerCol(headerIndex, "stg load (mw)", 3)), dto));
                    dto.setOemHeatRate(getNumericCellValue(row.getCell(headerCol(headerIndex, "oem hr", 4)), dto));
                    dto.setPreviousYearHeatRate(getNumericCellValue(row.getCell(headerCol(headerIndex, "previous year budget hr", 5)), dto));
                    dto.setProposedHeatRate(getNumericCellValue(row.getCell(headerCol(headerIndex, "proposed hr (based on actual data)", 6)), dto));
                    dto.setFinalHeatRate(getNumericCellValue(row.getCell(headerCol(headerIndex, "final hr", 7)), dto));
                    Integer condensingCol = headerIndex.get("net sp. stm cond. power");
                    if (condensingCol == null) {
                        condensingCol = headerIndex.get("condensing power");
                    }
                    if (condensingCol == null) {
                        condensingCol = headerIndex.get("condensingpower");
                    }
                    if (condensingCol != null) {
                        dto.setCondensingPower(getNumericCellValue(row.getCell(condensingCol), dto));
                    }
                    dto.setRemarks(getStringCellValue(row.getCell(headerCol(headerIndex, "remark", 8)), dto));
                    dto.setFinancialYear(year);
                    dto.setSelectedHeatRate(getStringCellValue(row.getCell(headerCol(headerIndex, "selected heat rate", 9)), dto));
                    dto.setId(getStringCellValue(row.getCell(headerCol(headerIndex, "id", 10)), dto));
                    dto.setAssetFkId(getStringCellValue(row.getCell(headerCol(headerIndex, "asset id", 11)), dto));
                    dto.setRowHash(getStringCellValue(row.getCell(headerCol(headerIndex, "_hash", 12)), dto));
                }
                catch (Exception e) {
                    e.printStackTrace();
                    dto.setErrDescription(e.getMessage());
                    dto.setSaveStatus("Failed");
                }
                stgHeatRateDTOs.add(dto);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return stgHeatRateDTOs;
    }

    private static int headerCol(Map<String, Integer> headerIndex, String headerName, int fallback) {
        Integer idx = headerIndex.get(headerName);
        return idx != null ? idx : fallback;
    }

    private AOPMessageVM saveSTGHeatRateAllData(List<STGHeatRateDTO> dtoList, String year, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] saveSTGHeatRateAllData - processing {} records for year: {}",
                dtoList != null ? dtoList.size() : 0, year);

        AOPMessageVM vm = new AOPMessageVM();

        try {
            if (dtoList == null || dtoList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            // ---- Load STG assets and plant lookup context once ----
            List<PowerGenerationAsset> assets = new java.util.ArrayList<>();
            if (plantIds != null && !plantIds.isEmpty()) {
                List<PowerGenerationAsset> found = assetRepository.findByPlantIdsAndAssetType(plantIds, "STG");
                if (found != null) assets.addAll(found);
            }

            Map<UUID, PowerGenerationAsset> assetById = new HashMap<>();
            Map<String, List<PowerGenerationAsset>> assetsByPlantAndName = new HashMap<>();
            Map<String, List<PowerGenerationAsset>> assetsByName = new HashMap<>();
            for (PowerGenerationAsset a : assets) {
                if (a.getAssetId() != null) assetById.put(a.getAssetId(), a);
                String nameKey = a.getAssetName() != null ? a.getAssetName().trim().toLowerCase() : null;
                if (nameKey != null) {
                    assetsByName.computeIfAbsent(nameKey, k -> new java.util.ArrayList<>()).add(a);
                    if (a.getCppPlantFkId() != null) {
                        assetsByPlantAndName.computeIfAbsent(a.getCppPlantFkId() + "|" + nameKey, k -> new java.util.ArrayList<>()).add(a);
                    }
                }
            }

            Map<String, UUID> plantLookup = new HashMap<>();
            try {
                List<Plants> plants = plantsRepository.findAllById(plantIds);
                if (plants != null) {
                    for (Plants p : plants) {
                        for (String candidate : new String[]{p.getName(), p.getDisplayName(), p.getSourceName()}) {
                            if (candidate != null && !candidate.trim().isEmpty()) {
                                plantLookup.putIfAbsent(candidate.trim().toLowerCase(), p.getId());
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("[JMDHeatRate] Failed to build plant lookup for import: {}", e.getMessage());
            }

            Map<UUID, List<CppStgHeatRate>> entitiesByAsset = new HashMap<>();
            List<STGHeatRateDTO> failedList = new java.util.ArrayList<>();
            List<CppStgHeatRate> entitiesToSave = new java.util.ArrayList<>();

            for (STGHeatRateDTO dto : dtoList) {
                if (dto == null) continue;

                if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
                    failedList.add(dto);
                    continue;
                }

                // ---- Hash-based change detection: skip rows unchanged since export ----
                if (dto.getRowHash() != null && dto.getRowHash().equals(computeStgRowHash(dto))) {
                    continue;
                }

                // ---- Validate selectedHeatRate value ----
                String selectedHeatRate = dto.getSelectedHeatRate();
                if (selectedHeatRate != null && !selectedHeatRate.trim().isEmpty()) {
                    if (!SelectedHeatRateType.isValid(selectedHeatRate)) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription(String.format("Invalid selectedHeatRate value: '%s'. Must be one of: OEM, PREVIOUS_YEAR, PROPOSED, OTHER", selectedHeatRate));
                        failedList.add(dto);
                        continue;
                    }
                } else {
                    selectedHeatRate = SelectedHeatRateType.PROPOSED.getValue();
                    dto.setSelectedHeatRate(selectedHeatRate);
                }

                // ---- Resolve target asset (hidden Asset Id -> CPP Plant + Equipment -> unique Equipment) ----
                PowerGenerationAsset resolvedAsset = null;
                if (dto.getAssetFkId() != null && !dto.getAssetFkId().trim().isEmpty()) {
                    try {
                        resolvedAsset = assetById.get(UUID.fromString(dto.getAssetFkId().trim()));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (resolvedAsset == null && dto.getCppPlantName() != null && !dto.getCppPlantName().trim().isEmpty()
                        && dto.getEquipType() != null && !dto.getEquipType().trim().isEmpty()) {
                    UUID plantId = plantLookup.get(dto.getCppPlantName().trim().toLowerCase());
                    if (plantId != null) {
                        List<PowerGenerationAsset> candidates = assetsByPlantAndName.get(
                                plantId + "|" + dto.getEquipType().trim().toLowerCase());
                        if (candidates != null && !candidates.isEmpty()) {
                            resolvedAsset = candidates.get(0);
                        }
                    }
                }
                if (resolvedAsset == null && dto.getEquipType() != null && !dto.getEquipType().trim().isEmpty()) {
                    List<PowerGenerationAsset> candidates = assetsByName.get(dto.getEquipType().trim().toLowerCase());
                    if (candidates != null && candidates.size() == 1) {
                        resolvedAsset = candidates.get(0);
                    }
                }

                // ---- Resolve existing heat-rate entity ----
                CppStgHeatRate entity = null;
                if (dto.getId() != null && !dto.getId().trim().isEmpty()) {
                    try {
                        entity = cppStgHeatRateRepository.findById(UUID.fromString(dto.getId().trim())).orElse(null);
                    } catch (IllegalArgumentException e) {
                        logger.warn("[JMDHeatRate] Invalid UUID format provided: {}", dto.getId());
                    }
                }

                UUID resolvedAssetId = resolvedAsset != null ? resolvedAsset.getAssetId() : null;
                if (entity == null && resolvedAssetId != null && dto.getStgLoad() != null) {
                    List<CppStgHeatRate> assetEntities = entitiesByAsset.computeIfAbsent(resolvedAssetId,
                            k -> {
                                List<CppStgHeatRate> list = cppStgHeatRateRepository
                                        .findByAssetFkIdAndFinancialYearNative(k, year);
                                return list != null ? list : new java.util.ArrayList<>();
                            });
                    for (CppStgHeatRate candidate : assetEntities) {
                        if (candidate.getStgLoad() != null
                                && Double.compare(candidate.getStgLoad(), dto.getStgLoad()) == 0) {
                            entity = candidate;
                            break;
                        }
                    }
                }

                boolean isNewEntity = false;
                if (entity == null) {
                    if (resolvedAsset == null) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Unable to identify CPP Plant / asset for this row");
                        failedList.add(dto);
                        continue;
                    }
                    entity = new CppStgHeatRate();
                    entity.setAssetFkId(resolvedAsset.getAssetId());
                    entity.setAssetName(resolvedAsset.getAssetName());
                    entity.setFinancialYear(year);
                    entity.setCreatedDate(new java.util.Date());
                    entity.setUpdatedDate(new java.util.Date());
                    // Copy utility id from an existing row of the same asset/year when available
                    List<CppStgHeatRate> siblings = entitiesByAsset.computeIfAbsent(resolvedAssetId,
                            k -> {
                                List<CppStgHeatRate> list = cppStgHeatRateRepository
                                        .findByAssetFkIdAndFinancialYearNative(k, year);
                                return list != null ? list : new java.util.ArrayList<>();
                            });
                    if (!siblings.isEmpty() && siblings.get(0).getUtilityId() != null) {
                        entity.setUtilityId(siblings.get(0).getUtilityId());
                    }
                    isNewEntity = true;
                }

                // ---- Change detection + remarks validation (updates only) ----
                boolean isValueChanged = false;
                if (!isNewEntity) {
                    if (isDoubleChanged(entity.getStgLoad(), dto.getStgLoad())) isValueChanged = true;
                    if (isDoubleChanged(entity.getOemHeatRate(), dto.getOemHeatRate())) isValueChanged = true;
                    if (isDoubleChanged(entity.getFinalHeatRate(), dto.getFinalHeatRate())) isValueChanged = true;

                    String existingSelectedHR = entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate().trim() : "";
                    String incomingSelectedHR = dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate().trim() : "";
                    if (!existingSelectedHR.equalsIgnoreCase(incomingSelectedHR)) {
                        isValueChanged = true;
                    }
                }

                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

                if (isValueChanged) {
                    if (incomingRemarks.isEmpty()) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when data values are updated");
                        failedList.add(dto);
                        continue;
                    }

                    String existingRemarks = entity.getRemarks() != null ? entity.getRemarks().trim() : "";
                    if (incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because data values changed");
                        failedList.add(dto);
                        continue;
                    }
                }

                entity.setStgLoad(dto.getStgLoad());
                entity.setOemHeatRate(dto.getOemHeatRate());
                entity.setFinalHeatRate(dto.getFinalHeatRate());
                entity.setSelectedHeatRate(dto.getSelectedHeatRate());
                entity.setRemarks(dto.getRemarks());
                entity.setUpdatedDate(new java.util.Date());

                entitiesToSave.add(entity);
            }

            if (!entitiesToSave.isEmpty()) {
                List<CppStgHeatRate> savedEntities = cppStgHeatRateRepository.saveAll(entitiesToSave);
                logger.info("[JMDHeatRate] saveSTGHeatRateAllData - successfully saved {} records", savedEntities.size());

                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("Data updated successfully");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage("No valid records met conditions to update");
                vm.setData(failedList);
            }

        } catch (Exception e) {
            logger.error("[JMDHeatRate] saveSTGHeatRateAllData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update STG heat rate data: " + e.getMessage());
            vm.setData(null);
        }

        return vm;
    }

    // ============================================================
    // HRSG HEAT RATE - ALL ASSETS (multi-plant) EXPORT / IMPORT
    // ============================================================

    @Override
    public byte[] exportHRSGHeatRateAllExcelData(String year, String startDate, String endDate,
                                                List<UUID> plantIds, boolean isAfterSave, List<CppHrsgHeatRateDto> dtoList) {
        try {
            if (!isAfterSave || dtoList == null) {
                dtoList = buildHRSGHeatRateAllDtos(year, startDate, endDate, plantIds);
            }
            if (dtoList == null) {
                dtoList = new java.util.ArrayList<>();
            }
            try (Workbook workbook = new XSSFWorkbook();
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

                Sheet sheet = workbook.createSheet("Heat Rate");
                CellStyle headerStyle = createHeaderStyle(workbook);
                CellStyle dataStyle = createDataStyle(workbook);
                CellStyle remarksStyle = createRemarksStyle(workbook);
                List<String> headerList = new java.util.ArrayList<>(java.util.Arrays.asList(
                    "CPP Plant", "Equipment Type", "CPP Utility", "HRSG Load", "OEM HR",
                    "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)",
                    "Final HR", "Remark", "Selected Heat Rate", "Id", "Asset Id", "_hash"
                ));

                if (isAfterSave) {
                    headerList.add("Status");
                    headerList.add("Error Description");
                }

                int rowNum = 0;
                Row headerRow = sheet.createRow(rowNum++);
                for (int i = 0; i < headerList.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(headerList.get(i));
                    cell.setCellStyle(headerStyle);
                }
                sheet.setColumnHidden(9, true);
                sheet.setColumnHidden(10, true);
                sheet.setColumnHidden(11, true);
                sheet.setColumnHidden(12, true);
                for (CppHrsgHeatRateDto dto : dtoList) {
                    Row row = sheet.createRow(rowNum++);
                    int colNum = 0;

                    row.createCell(colNum++).setCellValue(dto.getCppPlantName() != null ? dto.getCppPlantName() : "");
                    row.createCell(colNum++).setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
                    row.createCell(colNum++).setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                    row.createCell(colNum++).setCellValue(dto.getHrsgLoad() != null ? dto.getHrsgLoad() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getPrevYearFinalHeatRate() != null ? dto.getPrevYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getProposedYearFinalHeatRate() != null ? dto.getProposedYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);

                    Cell remarkCell = row.createCell(colNum++);
                    remarkCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    remarkCell.setCellStyle(remarksStyle);

                    row.createCell(colNum++).setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
                    row.createCell(colNum++).setCellValue(dto.getId() != null ? dto.getId() : "");
                    row.createCell(colNum++).setCellValue(dto.getAssetFkId() != null ? dto.getAssetFkId() : "");

                    // col 12 – row hash (hidden, used for change detection at import time)
                    // For error files (isAfterSave) preserve the hash embedded in the uploaded file
                    String hrsgRowHash = dto.getRowHash() != null ? dto.getRowHash() : computeHrsgRowHash(dto);
                    row.createCell(colNum++).setCellValue(hrsgRowHash != null ? hrsgRowHash : "");

                    if (isAfterSave) {
                        row.createCell(colNum++).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                        row.createCell(colNum++).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    }

                    for (int c = 0; c < colNum; c++) {
                        if (c != 8) {
                            row.getCell(c).setCellStyle(dataStyle);
                        }
                    }
                }

                for (int i = 0; i < headerList.size(); i++) {
                    if (i == 8) {
                        sheet.setColumnWidth(i, 8000);
                        continue;
                    }
                    if (i >= 9 && i <= 12) {
                        continue;
                    }
                    sheet.autoSizeColumn(i);
                    applyHeaderMinWidth(sheet, i, headerList.get(i));
                }

                workbook.write(outputStream);
                return outputStream.toByteArray();
            }
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportHRSGHeatRateAllExcelData error: {}", e.getMessage(), e);
        }
        return null;
    }

    private List<CppHrsgHeatRateDto> buildHRSGHeatRateAllDtos(String year, String startDate, String endDate, List<UUID> plantIds) {
        List<CppHrsgHeatRateDto> allDtos = new java.util.ArrayList<>();
        if (plantIds == null || plantIds.isEmpty()) {
            return allDtos;
        }

        Map<UUID, String> plantNameMap = getPlantNameMap(plantIds);
        List<CppSteamGenerationAsset> assets = cppSteamGenerationAssetRepository.findByPlantIdsAndAssetType(plantIds, "HRSG");
        if (assets == null) {
            return allDtos;
        }

        assets.sort((a, b) -> {
            String plantA = plantNameMap.getOrDefault(a.getCppPlantFkId(), "");
            String plantB = plantNameMap.getOrDefault(b.getCppPlantFkId(), "");
            int cmp = plantA.compareToIgnoreCase(plantB);
            if (cmp != 0) return cmp;
            return String.valueOf(a.getAssetName()).compareToIgnoreCase(String.valueOf(b.getAssetName()));
        });

        // Parallel per-asset fetch: each call runs JPA queries + a stored procedure,
        // so running assets concurrently avoids N+1 sequential DB roundtrips on export.
        List<List<CppHrsgHeatRateDto>> perAssetDtos = assets.parallelStream()
                .map(asset -> {
                    List<CppHrsgHeatRateDto> list = new java.util.ArrayList<>();
                    try {
                        AOPMessageVM vm = getHRSGHeatRateData(asset.getAssetId(), year, startDate, endDate, plantIds);
                        if (vm != null && vm.getData() instanceof List) {
                            List<CppHrsgHeatRateDto> assetDtos = (List<CppHrsgHeatRateDto>) vm.getData();
                            for (CppHrsgHeatRateDto dto : assetDtos) {
                                if (dto == null) continue;
                                dto.setCppPlantName(plantNameMap.get(asset.getCppPlantFkId()));
                                if (asset.getAssetId() != null) {
                                    dto.setAssetFkId(asset.getAssetId().toString());
                                }
                                list.add(dto);
                            }
                        }
                    } catch (Exception e) {
                        logger.warn("[JMDHeatRate] Failed to build HRSG heat rate rows for asset {}: {}", asset.getAssetId(), e.getMessage());
                    }
                    return list;
                })
                .collect(java.util.stream.Collectors.toList());
        perAssetDtos.forEach(allDtos::addAll);
        return allDtos;
    }

    @Override
    public AOPMessageVM importHRSGHeatRateAllData(String year, String startDate, String endDate, List<UUID> plantIds, MultipartFile file) {
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        try {
            List<CppHrsgHeatRateDto> data = readHRSGHeatRateAllData(file.getInputStream(), year);

            aopMessageVM = saveHRSGHeatRateAllData(data, year, plantIds);

            List<CppHrsgHeatRateDto> failedList = (List<CppHrsgHeatRateDto>) aopMessageVM.getData();

            if (failedList != null && !failedList.isEmpty()) {
                byte[] fileByteArray = exportHRSGHeatRateAllExcelData(
                    year, startDate, endDate, plantIds, true, failedList
                );

                if (fileByteArray != null && fileByteArray.length > 0) {
                    String base64File = Base64.getEncoder().encodeToString(fileByteArray);
                    aopMessageVM.setData(base64File);
                    aopMessageVM.setCode(400);
                    aopMessageVM.setMessage("Partial data has been saved. Please check the attached error details.");
                }
            } else {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All data has been saved successfully.");
                aopMessageVM.setData(null);
            }

            return aopMessageVM;

        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error importing all HRSG heat rate data: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to process file import: " + e.getMessage());
            aopMessageVM.setData(null);
        }
        return aopMessageVM;
    }

    public List<CppHrsgHeatRateDto> readHRSGHeatRateAllData(InputStream inputStream, String year) {
        List<CppHrsgHeatRateDto> cppHrsgHeatRateDtos = new ArrayList<>();

        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);

            Iterator<Row> rowIterator = sheet.iterator();

            if (rowIterator.hasNext())
                rowIterator.next();

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();

                CppHrsgHeatRateDto dto = new CppHrsgHeatRateDto();
                try {
                    dto.setCppPlantName(getStringCellValue(row.getCell(0), dto));
                    dto.setEquipType(getStringCellValue(row.getCell(1), dto));
                    dto.setCppUtility(getStringCellValue(row.getCell(2), dto));
                    dto.setHrsgLoad(getNumericCellValue(row.getCell(3), dto));
                    dto.setOemHeatRate(getNumericCellValue(row.getCell(4), dto));
                    dto.setPrevYearFinalHeatRate(getNumericCellValue(row.getCell(5), dto));
                    dto.setProposedYearFinalHeatRate(getNumericCellValue(row.getCell(6), dto));
                    dto.setFinalHeatRate(getNumericCellValue(row.getCell(7), dto));
                    dto.setRemarks(getStringCellValue(row.getCell(8), dto));
                    dto.setFinancialYear(year);
                    dto.setSelectedHeatRate(getStringCellValue(row.getCell(9), dto));
                    dto.setId(getStringCellValue(row.getCell(10), dto));
                    dto.setAssetFkId(getStringCellValue(row.getCell(11), dto));
                    dto.setRowHash(getStringCellValue(row.getCell(12), dto));
                }
                catch (Exception e) {
                    e.printStackTrace();
                    dto.setErrDescription(e.getMessage());
                    dto.setSaveStatus("Failed");
                }
                cppHrsgHeatRateDtos.add(dto);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return cppHrsgHeatRateDtos;
    }

    private AOPMessageVM saveHRSGHeatRateAllData(List<CppHrsgHeatRateDto> dtoList, String year, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] saveHRSGHeatRateAllData - processing {} records for year: {}",
                dtoList != null ? dtoList.size() : 0, year);

        AOPMessageVM vm = new AOPMessageVM();

        try {
            if (dtoList == null || dtoList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            // ---- Load HRSG assets and plant lookup context once ----
            List<CppSteamGenerationAsset> assets = new java.util.ArrayList<>();
            if (plantIds != null && !plantIds.isEmpty()) {
                List<CppSteamGenerationAsset> found = cppSteamGenerationAssetRepository.findByPlantIdsAndAssetType(plantIds, "HRSG");
                if (found != null) assets.addAll(found);
            }

            Map<UUID, CppSteamGenerationAsset> assetById = new HashMap<>();
            Map<String, List<CppSteamGenerationAsset>> assetsByPlantAndName = new HashMap<>();
            Map<String, List<CppSteamGenerationAsset>> assetsByName = new HashMap<>();
            for (CppSteamGenerationAsset a : assets) {
                if (a.getAssetId() != null) assetById.put(a.getAssetId(), a);
                String nameKey = a.getAssetName() != null ? a.getAssetName().trim().toLowerCase() : null;
                if (nameKey != null) {
                    assetsByName.computeIfAbsent(nameKey, k -> new java.util.ArrayList<>()).add(a);
                    if (a.getCppPlantFkId() != null) {
                        assetsByPlantAndName.computeIfAbsent(a.getCppPlantFkId() + "|" + nameKey, k -> new java.util.ArrayList<>()).add(a);
                    }
                }
            }

            Map<String, UUID> plantLookup = new HashMap<>();
            try {
                List<Plants> plants = plantsRepository.findAllById(plantIds);
                if (plants != null) {
                    for (Plants p : plants) {
                        for (String candidate : new String[]{p.getName(), p.getDisplayName(), p.getSourceName()}) {
                            if (candidate != null && !candidate.trim().isEmpty()) {
                                plantLookup.putIfAbsent(candidate.trim().toLowerCase(), p.getId());
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("[JMDHeatRate] Failed to build plant lookup for import: {}", e.getMessage());
            }

            Map<UUID, List<CppHrsgHeatRate>> entitiesByAsset = new HashMap<>();
            List<CppHrsgHeatRateDto> failedList = new java.util.ArrayList<>();
            List<CppHrsgHeatRate> entitiesToSave = new java.util.ArrayList<>();

            for (CppHrsgHeatRateDto dto : dtoList) {
                if (dto == null) continue;

                if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
                    failedList.add(dto);
                    continue;
                }

                // ---- Hash-based change detection: skip rows unchanged since export ----
                if (dto.getRowHash() != null && dto.getRowHash().equals(computeHrsgRowHash(dto))) {
                    continue;
                }

                // ---- Resolve target asset (hidden Asset Id -> CPP Plant + Equipment -> unique Equipment) ----
                CppSteamGenerationAsset resolvedAsset = null;
                if (dto.getAssetFkId() != null && !dto.getAssetFkId().trim().isEmpty()) {
                    try {
                        resolvedAsset = assetById.get(UUID.fromString(dto.getAssetFkId().trim()));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (resolvedAsset == null && dto.getCppPlantName() != null && !dto.getCppPlantName().trim().isEmpty()
                        && dto.getEquipType() != null && !dto.getEquipType().trim().isEmpty()) {
                    UUID plantId = plantLookup.get(dto.getCppPlantName().trim().toLowerCase());
                    if (plantId != null) {
                        List<CppSteamGenerationAsset> candidates = assetsByPlantAndName.get(
                                plantId + "|" + dto.getEquipType().trim().toLowerCase());
                        if (candidates != null && !candidates.isEmpty()) {
                            resolvedAsset = candidates.get(0);
                        }
                    }
                }
                if (resolvedAsset == null && dto.getEquipType() != null && !dto.getEquipType().trim().isEmpty()) {
                    List<CppSteamGenerationAsset> candidates = assetsByName.get(dto.getEquipType().trim().toLowerCase());
                    if (candidates != null && candidates.size() == 1) {
                        resolvedAsset = candidates.get(0);
                    }
                }

                // ---- Resolve existing heat-rate entity ----
                CppHrsgHeatRate entity = null;
                if (dto.getId() != null && !dto.getId().trim().isEmpty()) {
                    try {
                        entity = cppHrsgHeatRateRepository.findById(UUID.fromString(dto.getId().trim())).orElse(null);
                    } catch (IllegalArgumentException e) {
                        logger.warn("[JMDHeatRate] Invalid UUID format provided: {}", dto.getId());
                    }
                }

                UUID resolvedAssetId = resolvedAsset != null ? resolvedAsset.getAssetId() : null;
                if (entity == null && resolvedAssetId != null && dto.getHrsgLoad() != null) {
                    List<CppHrsgHeatRate> assetEntities = entitiesByAsset.computeIfAbsent(resolvedAssetId,
                            k -> {
                                List<CppHrsgHeatRate> list = cppHrsgHeatRateRepository
                                        .findByAssetFkIdAndFinancialYearNative(k, year);
                                return list != null ? list : new java.util.ArrayList<>();
                            });
                    for (CppHrsgHeatRate candidate : assetEntities) {
                        if (candidate.getHrsgLoad() != null
                                && Double.compare(candidate.getHrsgLoad(), dto.getHrsgLoad()) == 0) {
                            entity = candidate;
                            break;
                        }
                    }
                }

                boolean isNewEntity = false;
                if (entity == null) {
                    if (resolvedAsset == null) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Unable to identify CPP Plant / asset for this row");
                        failedList.add(dto);
                        continue;
                    }
                    entity = new CppHrsgHeatRate();
                    entity.setAssetFkId(resolvedAsset.getAssetId());
                    entity.setAssetName(resolvedAsset.getAssetName());
                    entity.setFinancialYear(year);
                    entity.setCreatedDate(new java.util.Date());
                    entity.setUpdatedDate(new java.util.Date());
                    // Copy utility id from an existing row of the same asset/year when available
                    List<CppHrsgHeatRate> siblings = entitiesByAsset.computeIfAbsent(resolvedAssetId,
                            k -> {
                                List<CppHrsgHeatRate> list = cppHrsgHeatRateRepository
                                        .findByAssetFkIdAndFinancialYearNative(k, year);
                                return list != null ? list : new java.util.ArrayList<>();
                            });
                    if (!siblings.isEmpty() && siblings.get(0).getUtilityId() != null) {
                        entity.setUtilityId(siblings.get(0).getUtilityId());
                    }
                    isNewEntity = true;
                }

                // ---- Change detection + remarks validation (updates only) ----
                boolean isValueChanged = false;
                if (!isNewEntity) {
                    if (isDoubleChanged(entity.getHrsgLoad(), dto.getHrsgLoad())) isValueChanged = true;
                    if (isDoubleChanged(entity.getOemHeatRate(), dto.getOemHeatRate())) isValueChanged = true;
                    if (isDoubleChanged(entity.getFinalHeatRate(), dto.getFinalHeatRate())) isValueChanged = true;

                    String existingSelectedHR = entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate().trim() : "";
                    String incomingSelectedHR = dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate().trim() : "";
                    if (!existingSelectedHR.equalsIgnoreCase(incomingSelectedHR)) {
                        isValueChanged = true;
                    }
                }

                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

                if (isValueChanged) {
                    if (incomingRemarks.isEmpty()) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when data values are updated");
                        failedList.add(dto);
                        continue;
                    }

                    String existingRemarks = entity.getRemarks() != null ? entity.getRemarks().trim() : "";
                    if (incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because data values changed");
                        failedList.add(dto);
                        continue;
                    }
                }

                entity.setHrsgLoad(dto.getHrsgLoad());
                entity.setOemHeatRate(dto.getOemHeatRate());
                entity.setFinalHeatRate(dto.getFinalHeatRate());
                entity.setSelectedHeatRate(dto.getSelectedHeatRate());
                entity.setRemarks(dto.getRemarks());
                entity.setUpdatedDate(new java.util.Date());

                entitiesToSave.add(entity);
            }

            if (!entitiesToSave.isEmpty()) {
                List<CppHrsgHeatRate> savedEntities = cppHrsgHeatRateRepository.saveAll(entitiesToSave);
                logger.info("[JMDHeatRate] saveHRSGHeatRateAllData - successfully saved {} records", savedEntities.size());

                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("Data updated successfully");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage("No valid records met conditions to update");
                vm.setData(failedList);
            }

        } catch (Exception e) {
            logger.error("[JMDHeatRate] saveHRSGHeatRateAllData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update HRSG heat rate data: " + e.getMessage());
            vm.setData(null);
        }

        return vm;
    }

    // ============================================================
    // AUXBOILER HEAT RATE - ALL ASSETS (multi-plant) EXPORT / IMPORT
    // ============================================================

    @Override
    public byte[] exportAuxboilerHeatRateAllExcelData(String year, String startDate, String endDate,
                                                     List<UUID> plantIds, boolean isAfterSave, List<CppAuxBoilerHeatRateDto> dtoList) {
        try {
            if (!isAfterSave || dtoList == null) {
                dtoList = buildAuxboilerHeatRateAllDtos(year, startDate, endDate, plantIds);
            }
            if (dtoList == null) {
                dtoList = new java.util.ArrayList<>();
            }
            try (Workbook workbook = new XSSFWorkbook();
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

                Sheet sheet = workbook.createSheet("Heat Rate");
                CellStyle headerStyle = createHeaderStyle(workbook);
                CellStyle dataStyle = createDataStyle(workbook);
                CellStyle remarksStyle = createRemarksStyle(workbook);
                List<String> headerList = new java.util.ArrayList<>(java.util.Arrays.asList(
                    "CPP Plant", "Equipment Type", "CPP Utility", "Aux Boiler Load", "OEM HR",
                    "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)",
                    "Final HR", "Remark", "Selected Heat Rate", "Id", "Asset Id", "_hash"
                ));

                if (isAfterSave) {
                    headerList.add("Status");
                    headerList.add("Error Description");
                }

                int rowNum = 0;
                Row headerRow = sheet.createRow(rowNum++);
                for (int i = 0; i < headerList.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(headerList.get(i));
                    cell.setCellStyle(headerStyle);
                }
                sheet.setColumnHidden(9, true);
                sheet.setColumnHidden(10, true);
                sheet.setColumnHidden(11, true);
                sheet.setColumnHidden(12, true);
                for (CppAuxBoilerHeatRateDto dto : dtoList) {
                    Row row = sheet.createRow(rowNum++);
                    int colNum = 0;

                    row.createCell(colNum++).setCellValue(dto.getCppPlantName() != null ? dto.getCppPlantName() : "");
                    row.createCell(colNum++).setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
                    row.createCell(colNum++).setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                    row.createCell(colNum++).setCellValue(dto.getAuxBoilerLoad() != null ? dto.getAuxBoilerLoad() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getPrevYearFinalHeatRate() != null ? dto.getPrevYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getProposedYearFinalHeatRate() != null ? dto.getProposedYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);

                    Cell remarkCell = row.createCell(colNum++);
                    remarkCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    remarkCell.setCellStyle(remarksStyle);

                    row.createCell(colNum++).setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
                    row.createCell(colNum++).setCellValue(dto.getId() != null ? dto.getId() : "");
                    row.createCell(colNum++).setCellValue(dto.getAssetFkId() != null ? dto.getAssetFkId() : "");

                    // col 12 – row hash (hidden, used for change detection at import time)
                    // For error files (isAfterSave) preserve the hash embedded in the uploaded file
                    String auxRowHash = dto.getRowHash() != null ? dto.getRowHash() : computeAuxBoilerRowHash(dto);
                    row.createCell(colNum++).setCellValue(auxRowHash != null ? auxRowHash : "");

                    if (isAfterSave) {
                        row.createCell(colNum++).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                        row.createCell(colNum++).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    }

                    for (int c = 0; c < colNum; c++) {
                        if (c != 8) {
                            row.getCell(c).setCellStyle(dataStyle);
                        }
                    }
                }

                for (int i = 0; i < headerList.size(); i++) {
                    if (i == 8) {
                        sheet.setColumnWidth(i, 8000);
                        continue;
                    }
                    if (i >= 9 && i <= 12) {
                        continue;
                    }
                    sheet.autoSizeColumn(i);
                    applyHeaderMinWidth(sheet, i, headerList.get(i));
                }

                workbook.write(outputStream);
                return outputStream.toByteArray();
            }
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportAuxboilerHeatRateAllExcelData error: {}", e.getMessage(), e);
        }
        return null;
    }

    private List<CppAuxBoilerHeatRateDto> buildAuxboilerHeatRateAllDtos(String year, String startDate, String endDate, List<UUID> plantIds) {
        List<CppAuxBoilerHeatRateDto> allDtos = new java.util.ArrayList<>();
        if (plantIds == null || plantIds.isEmpty()) {
            return allDtos;
        }

        Map<UUID, String> plantNameMap = getPlantNameMap(plantIds);
        List<CppSteamGenerationAsset> assets = cppSteamGenerationAssetRepository.findByPlantIdsAndAssetType(plantIds, "AUXBOILER");
        if (assets == null) {
            return allDtos;
        }

        assets.sort((a, b) -> {
            String plantA = plantNameMap.getOrDefault(a.getCppPlantFkId(), "");
            String plantB = plantNameMap.getOrDefault(b.getCppPlantFkId(), "");
            int cmp = plantA.compareToIgnoreCase(plantB);
            if (cmp != 0) return cmp;
            return String.valueOf(a.getAssetName()).compareToIgnoreCase(String.valueOf(b.getAssetName()));
        });

        // Parallel per-asset fetch: each call runs JPA queries + a stored procedure,
        // so running assets concurrently avoids N+1 sequential DB roundtrips on export.
        List<List<CppAuxBoilerHeatRateDto>> perAssetDtos = assets.parallelStream()
                .map(asset -> {
                    List<CppAuxBoilerHeatRateDto> list = new java.util.ArrayList<>();
                    try {
                        AOPMessageVM vm = getAuxboilerHeatRateData(asset.getAssetId(), year, startDate, endDate, plantIds);
                        if (vm != null && vm.getData() instanceof List) {
                            List<CppAuxBoilerHeatRateDto> assetDtos = (List<CppAuxBoilerHeatRateDto>) vm.getData();
                            for (CppAuxBoilerHeatRateDto dto : assetDtos) {
                                if (dto == null) continue;
                                dto.setCppPlantName(plantNameMap.get(asset.getCppPlantFkId()));
                                if (asset.getAssetId() != null) {
                                    dto.setAssetFkId(asset.getAssetId().toString());
                                }
                                list.add(dto);
                            }
                        }
                    } catch (Exception e) {
                        logger.warn("[JMDHeatRate] Failed to build AUXBOILER heat rate rows for asset {}: {}", asset.getAssetId(), e.getMessage());
                    }
                    return list;
                })
                .collect(java.util.stream.Collectors.toList());
        perAssetDtos.forEach(allDtos::addAll);
        return allDtos;
    }

    @Override
    public AOPMessageVM importAuxboilerHeatRateAllData(String year, String startDate, String endDate, List<UUID> plantIds, MultipartFile file) {
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        try {
            List<CppAuxBoilerHeatRateDto> data = readAuxboilerHeatRateAllData(file.getInputStream(), year);

            aopMessageVM = saveAuxboilerHeatRateAllData(data, year, plantIds);

            List<CppAuxBoilerHeatRateDto> failedList = (List<CppAuxBoilerHeatRateDto>) aopMessageVM.getData();

            if (failedList != null && !failedList.isEmpty()) {
                byte[] fileByteArray = exportAuxboilerHeatRateAllExcelData(
                    year, startDate, endDate, plantIds, true, failedList
                );

                if (fileByteArray != null && fileByteArray.length > 0) {
                    String base64File = Base64.getEncoder().encodeToString(fileByteArray);
                    aopMessageVM.setData(base64File);
                    aopMessageVM.setCode(400);
                    aopMessageVM.setMessage("Partial data has been saved. Please check the attached error details.");
                }
            } else {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All data has been saved successfully.");
                aopMessageVM.setData(null);
            }

            return aopMessageVM;

        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error importing all AUXBOILER heat rate data: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to process file import: " + e.getMessage());
            aopMessageVM.setData(null);
        }
        return aopMessageVM;
    }

    public List<CppAuxBoilerHeatRateDto> readAuxboilerHeatRateAllData(InputStream inputStream, String year) {
        List<CppAuxBoilerHeatRateDto> cppAuxBoilerHeatRateDtos = new ArrayList<>();

        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);

            Iterator<Row> rowIterator = sheet.iterator();

            if (rowIterator.hasNext())
                rowIterator.next();

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();

                CppAuxBoilerHeatRateDto dto = new CppAuxBoilerHeatRateDto();
                try {
                    dto.setCppPlantName(getStringCellValue(row.getCell(0), dto));
                    dto.setEquipType(getStringCellValue(row.getCell(1), dto));
                    dto.setCppUtility(getStringCellValue(row.getCell(2), dto));
                    dto.setAuxBoilerLoad(getNumericCellValue(row.getCell(3), dto));
                    dto.setOemHeatRate(getNumericCellValue(row.getCell(4), dto));
                    dto.setPrevYearFinalHeatRate(getNumericCellValue(row.getCell(5), dto));
                    dto.setProposedYearFinalHeatRate(getNumericCellValue(row.getCell(6), dto));
                    dto.setFinalHeatRate(getNumericCellValue(row.getCell(7), dto));
                    dto.setRemarks(getStringCellValue(row.getCell(8), dto));
                    dto.setFinancialYear(year);
                    dto.setSelectedHeatRate(getStringCellValue(row.getCell(9), dto));
                    dto.setId(getStringCellValue(row.getCell(10), dto));
                    dto.setAssetFkId(getStringCellValue(row.getCell(11), dto));
                    dto.setRowHash(getStringCellValue(row.getCell(12), dto));
                }
                catch (Exception e) {
                    e.printStackTrace();
                    dto.setErrDescription(e.getMessage());
                    dto.setSaveStatus("Failed");
                }
                cppAuxBoilerHeatRateDtos.add(dto);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return cppAuxBoilerHeatRateDtos;
    }

    private AOPMessageVM saveAuxboilerHeatRateAllData(List<CppAuxBoilerHeatRateDto> dtoList, String year, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] saveAuxboilerHeatRateAllData - processing {} records for year: {}",
                dtoList != null ? dtoList.size() : 0, year);

        AOPMessageVM vm = new AOPMessageVM();

        try {
            if (dtoList == null || dtoList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            // ---- Load AUXBOILER assets and plant lookup context once ----
            List<CppSteamGenerationAsset> assets = new java.util.ArrayList<>();
            if (plantIds != null && !plantIds.isEmpty()) {
                List<CppSteamGenerationAsset> found = cppSteamGenerationAssetRepository.findByPlantIdsAndAssetType(plantIds, "AUXBOILER");
                if (found != null) assets.addAll(found);
            }

            Map<UUID, CppSteamGenerationAsset> assetById = new HashMap<>();
            Map<String, List<CppSteamGenerationAsset>> assetsByPlantAndName = new HashMap<>();
            Map<String, List<CppSteamGenerationAsset>> assetsByName = new HashMap<>();
            for (CppSteamGenerationAsset a : assets) {
                if (a.getAssetId() != null) assetById.put(a.getAssetId(), a);
                String nameKey = a.getAssetName() != null ? a.getAssetName().trim().toLowerCase() : null;
                if (nameKey != null) {
                    assetsByName.computeIfAbsent(nameKey, k -> new java.util.ArrayList<>()).add(a);
                    if (a.getCppPlantFkId() != null) {
                        assetsByPlantAndName.computeIfAbsent(a.getCppPlantFkId() + "|" + nameKey, k -> new java.util.ArrayList<>()).add(a);
                    }
                }
            }

            Map<String, UUID> plantLookup = new HashMap<>();
            try {
                List<Plants> plants = plantsRepository.findAllById(plantIds);
                if (plants != null) {
                    for (Plants p : plants) {
                        for (String candidate : new String[]{p.getName(), p.getDisplayName(), p.getSourceName()}) {
                            if (candidate != null && !candidate.trim().isEmpty()) {
                                plantLookup.putIfAbsent(candidate.trim().toLowerCase(), p.getId());
                            }
                        }
                    }
                }
            } catch (Exception e) {
                logger.warn("[JMDHeatRate] Failed to build plant lookup for import: {}", e.getMessage());
            }

            Map<UUID, List<CppAuxBoilerHeatRate>> entitiesByAsset = new HashMap<>();
            List<CppAuxBoilerHeatRateDto> failedList = new java.util.ArrayList<>();
            List<CppAuxBoilerHeatRate> entitiesToSave = new java.util.ArrayList<>();

            for (CppAuxBoilerHeatRateDto dto : dtoList) {
                if (dto == null) continue;

                if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
                    failedList.add(dto);
                    continue;
                }

                // ---- Hash-based change detection: skip rows unchanged since export ----
                if (dto.getRowHash() != null && dto.getRowHash().equals(computeAuxBoilerRowHash(dto))) {
                    continue;
                }

                // ---- Resolve target asset (hidden Asset Id -> CPP Plant + Equipment -> unique Equipment) ----
                CppSteamGenerationAsset resolvedAsset = null;
                if (dto.getAssetFkId() != null && !dto.getAssetFkId().trim().isEmpty()) {
                    try {
                        resolvedAsset = assetById.get(UUID.fromString(dto.getAssetFkId().trim()));
                    } catch (IllegalArgumentException ignored) {
                    }
                }
                if (resolvedAsset == null && dto.getCppPlantName() != null && !dto.getCppPlantName().trim().isEmpty()
                        && dto.getEquipType() != null && !dto.getEquipType().trim().isEmpty()) {
                    UUID plantId = plantLookup.get(dto.getCppPlantName().trim().toLowerCase());
                    if (plantId != null) {
                        List<CppSteamGenerationAsset> candidates = assetsByPlantAndName.get(
                                plantId + "|" + dto.getEquipType().trim().toLowerCase());
                        if (candidates != null && !candidates.isEmpty()) {
                            resolvedAsset = candidates.get(0);
                        }
                    }
                }
                if (resolvedAsset == null && dto.getEquipType() != null && !dto.getEquipType().trim().isEmpty()) {
                    List<CppSteamGenerationAsset> candidates = assetsByName.get(dto.getEquipType().trim().toLowerCase());
                    if (candidates != null && candidates.size() == 1) {
                        resolvedAsset = candidates.get(0);
                    }
                }

                // ---- Resolve existing heat-rate entity ----
                CppAuxBoilerHeatRate entity = null;
                if (dto.getId() != null && !dto.getId().trim().isEmpty()) {
                    try {
                        entity = cppAuxBoilerHeatRateRepository.findById(UUID.fromString(dto.getId().trim())).orElse(null);
                    } catch (IllegalArgumentException e) {
                        logger.warn("[JMDHeatRate] Invalid UUID format provided: {}", dto.getId());
                    }
                }

                UUID resolvedAssetId = resolvedAsset != null ? resolvedAsset.getAssetId() : null;
                if (entity == null && resolvedAssetId != null && dto.getAuxBoilerLoad() != null) {
                    List<CppAuxBoilerHeatRate> assetEntities = entitiesByAsset.computeIfAbsent(resolvedAssetId,
                            k -> {
                                List<CppAuxBoilerHeatRate> list = cppAuxBoilerHeatRateRepository
                                        .findByAssetFkIdAndFinancialYearNative(k, year);
                                return list != null ? list : new java.util.ArrayList<>();
                            });
                    for (CppAuxBoilerHeatRate candidate : assetEntities) {
                        if (candidate.getAuxBoilerLoad() != null
                                && Double.compare(candidate.getAuxBoilerLoad(), dto.getAuxBoilerLoad()) == 0) {
                            entity = candidate;
                            break;
                        }
                    }
                }

                boolean isNewEntity = false;
                if (entity == null) {
                    if (resolvedAsset == null) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Unable to identify CPP Plant / asset for this row");
                        failedList.add(dto);
                        continue;
                    }
                    entity = new CppAuxBoilerHeatRate();
                    entity.setAssetFkId(resolvedAsset.getAssetId());
                    entity.setAssetName(resolvedAsset.getAssetName());
                    entity.setFinancialYear(year);
                    entity.setCreatedDate(new java.util.Date());
                    entity.setUpdatedDate(new java.util.Date());
                    // Copy utility id from an existing row of the same asset/year when available
                    List<CppAuxBoilerHeatRate> siblings = entitiesByAsset.computeIfAbsent(resolvedAssetId,
                            k -> {
                                List<CppAuxBoilerHeatRate> list = cppAuxBoilerHeatRateRepository
                                        .findByAssetFkIdAndFinancialYearNative(k, year);
                                return list != null ? list : new java.util.ArrayList<>();
                            });
                    if (!siblings.isEmpty() && siblings.get(0).getUtilityId() != null) {
                        entity.setUtilityId(siblings.get(0).getUtilityId());
                    }
                    isNewEntity = true;
                }

                // ---- Change detection + remarks validation (updates only) ----
                boolean isValueChanged = false;
                if (!isNewEntity) {
                    if (isDoubleChanged(entity.getAuxBoilerLoad(), dto.getAuxBoilerLoad())) isValueChanged = true;
                    if (isDoubleChanged(entity.getOemHeatRate(), dto.getOemHeatRate())) isValueChanged = true;
                    if (isDoubleChanged(entity.getFinalHeatRate(), dto.getFinalHeatRate())) isValueChanged = true;

                    String existingSelectedHR = entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate().trim() : "";
                    String incomingSelectedHR = dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate().trim() : "";
                    if (!existingSelectedHR.equalsIgnoreCase(incomingSelectedHR)) {
                        isValueChanged = true;
                    }
                }

                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

                if (isValueChanged) {
                    if (incomingRemarks.isEmpty()) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when data values are updated");
                        failedList.add(dto);
                        continue;
                    }

                    String existingRemarks = entity.getRemarks() != null ? entity.getRemarks().trim() : "";
                    if (incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because data values changed");
                        failedList.add(dto);
                        continue;
                    }
                }

                entity.setAuxBoilerLoad(dto.getAuxBoilerLoad());
                entity.setOemHeatRate(dto.getOemHeatRate());
                entity.setFinalHeatRate(dto.getFinalHeatRate());
                entity.setSelectedHeatRate(dto.getSelectedHeatRate());
                entity.setRemarks(dto.getRemarks());
                entity.setUpdatedDate(new java.util.Date());

                entitiesToSave.add(entity);
            }

            if (!entitiesToSave.isEmpty()) {
                List<CppAuxBoilerHeatRate> savedEntities = cppAuxBoilerHeatRateRepository.saveAll(entitiesToSave);
                logger.info("[JMDHeatRate] saveAuxboilerHeatRateAllData - successfully saved {} records", savedEntities.size());

                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("Data updated successfully");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage("No valid records met conditions to update");
                vm.setData(failedList);
            }

        } catch (Exception e) {
            logger.error("[JMDHeatRate] saveAuxboilerHeatRateAllData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update AUXBOILER heat rate data: " + e.getMessage());
            vm.setData(null);
        }

        return vm;
    }

    @Override
    public AOPMessageVM importSTGHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file) {
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        try {
            
            List<STGHeatRateDTO> data = readSTGHeatRateData(file.getInputStream(), year);
            
            if (data != null && !data.isEmpty()) {
            	STGHeatRateDTO firstRow = data.get(0);
                if (assetId == null && firstRow.getId() != null) {
                    assetId = UUID.fromString(firstRow.getId());
                }
            }

            aopMessageVM = updateSTGHeatRate(data, year);
            
            List<STGHeatRateDTO> failedList = (List<STGHeatRateDTO>) aopMessageVM.getData();

            if (failedList != null && !failedList.isEmpty()) {
                byte[] fileByteArray = exportSTGHeatRateExcelData(
                    assetId,     
                    year,        
                    startDate,   
                    endDate,    
                    plantIds,    
                    true,        
                    failedList   
                );
                
                if (fileByteArray != null && fileByteArray.length > 0) {
                    String base64File = Base64.getEncoder().encodeToString(fileByteArray);
                    aopMessageVM.setData(base64File);
                    aopMessageVM.setCode(400);
                    aopMessageVM.setMessage("Partial data has been saved. Please check the attached error details.");
                }
            } else {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All data has been saved successfully.");
                aopMessageVM.setData(null);
            }

            return aopMessageVM;
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error importing GT heat rate data: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to process file import: " + e.getMessage());
            aopMessageVM.setData(null);
        }
        return aopMessageVM;
    }
    
    @Override
    public AOPMessageVM importHRSGHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file) {
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        try {
            
            List<CppHrsgHeatRateDto> data = readHRSGHeatRateData(file.getInputStream(), year);
            
            if (data != null && !data.isEmpty()) {
            	CppHrsgHeatRateDto firstRow = data.get(0);
                if (assetId == null && firstRow.getAssetFkId() != null) {
                    assetId = UUID.fromString(firstRow.getAssetFkId());
                }
            }

            aopMessageVM = saveHRSGHeatRateData(data, year);
            
            List<CppHrsgHeatRateDto> failedList = (List<CppHrsgHeatRateDto>) aopMessageVM.getData();

            if (failedList != null && !failedList.isEmpty()) {
                byte[] fileByteArray = exportHRSGHeatRateExcelData(
                    assetId,     
                    year,        
                    startDate,   
                    endDate,    
                    plantIds,    
                    true,        
                    failedList   
                );
                
                if (fileByteArray != null && fileByteArray.length > 0) {
                    String base64File = Base64.getEncoder().encodeToString(fileByteArray);
                    aopMessageVM.setData(base64File);
                    aopMessageVM.setCode(400);
                    aopMessageVM.setMessage("Partial data has been saved. Please check the attached error details.");
                }
            } else {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All data has been saved successfully.");
                aopMessageVM.setData(null);
            }

            return aopMessageVM;
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error importing GT heat rate data: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to process file import: " + e.getMessage());
            aopMessageVM.setData(null);
        }
        return aopMessageVM;
    }

    @Override
    public AOPMessageVM importAuxboilerHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file) {
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        try {
            
            List<CppAuxBoilerHeatRateDto> data = readAuxboilerHeatRateData(file.getInputStream(), year);
            
            if (data != null && !data.isEmpty()) {
            	CppAuxBoilerHeatRateDto firstRow = data.get(0);
                if (assetId == null && firstRow.getAssetFkId() != null) {
                    assetId = UUID.fromString(firstRow.getAssetFkId());
                }
            }

            aopMessageVM = updateAuxboilerHeatRate(data, year);
            
            List<CppAuxBoilerHeatRateDto> failedList = (List<CppAuxBoilerHeatRateDto>) aopMessageVM.getData();

            if (failedList != null && !failedList.isEmpty()) {
                byte[] fileByteArray = exportAuxboilerHeatRateExcelData(
                    assetId,     
                    year,        
                    startDate,   
                    endDate,    
                    plantIds,    
                    true,        
                    failedList   
                );
                
                if (fileByteArray != null && fileByteArray.length > 0) {
                    String base64File = Base64.getEncoder().encodeToString(fileByteArray);
                    aopMessageVM.setData(base64File);
                    aopMessageVM.setCode(400);
                    aopMessageVM.setMessage("Partial data has been saved. Please check the attached error details.");
                }
            } else {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All data has been saved successfully.");
                aopMessageVM.setData(null);
            }

            return aopMessageVM;
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error importing Auxboiler heat rate data: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to process file import: " + e.getMessage());
            aopMessageVM.setData(null);
        }
        return aopMessageVM;
    }

    public List<CppGtHeatRateDto> readGTHeatRateData(InputStream inputStream, String year) {
	    List<CppGtHeatRateDto> cppGtHeatRateDtos = new ArrayList<>();

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	        Sheet sheet = workbook.getSheetAt(0);

	        Iterator<Row> rowIterator = sheet.iterator();

	        if (rowIterator.hasNext())
	            rowIterator.next();  

	        while (rowIterator.hasNext()) {
	            Row row = rowIterator.next();
	            
	            CppGtHeatRateDto dto = new CppGtHeatRateDto();
	            try {
	                dto.setEquipType(getStringCellValue(row.getCell(0), dto));
	                dto.setCppUtility(getStringCellValue(row.getCell(1), dto));
	                dto.setGtLoad(getNumericCellValue(row.getCell(2), dto));
	                dto.setOemHeatRate(getNumericCellValue(row.getCell(3), dto));
	                dto.setPrevYearFinalHeatRate(getNumericCellValue(row.getCell(4), dto));
	                dto.setProposedYearFinalHeatRate(getNumericCellValue(row.getCell(5), dto));
	                dto.setFinalHeatRate(getNumericCellValue(row.getCell(6), dto));
	                dto.setFreeSteamFactor(getNumericCellValue(row.getCell(7), dto));
	                dto.setRemarks(getStringCellValue(row.getCell(8), dto));
	                dto.setFinancialYear(year);
	                dto.setSelectedHeatRate(getStringCellValue(row.getCell(9), dto));
	                dto.setId(getStringCellValue(row.getCell(10), dto));
	              } 
	              catch (Exception e) {
	                e.printStackTrace();
	                dto.setErrDescription(e.getMessage());
	                dto.setSaveStatus("Failed");
	            }
	            cppGtHeatRateDtos.add(dto);
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return cppGtHeatRateDtos;
	}

    public List<CppHrsgHeatRateDto> readHRSGHeatRateData(InputStream inputStream, String year) {
	    List<CppHrsgHeatRateDto> cppHrsgHeatRateDtos = new ArrayList<>();

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	        Sheet sheet = workbook.getSheetAt(0);

	        Iterator<Row> rowIterator = sheet.iterator();

	        if (rowIterator.hasNext())
	            rowIterator.next();  

	        while (rowIterator.hasNext()) {
	            Row row = rowIterator.next();
	            
	            CppHrsgHeatRateDto dto = new CppHrsgHeatRateDto();
	            try {
	                dto.setEquipType(getStringCellValue(row.getCell(0), dto));
	                dto.setCppUtility(getStringCellValue(row.getCell(1), dto));
	                dto.setHrsgLoad(getNumericCellValue(row.getCell(2), dto));
	                dto.setOemHeatRate(getNumericCellValue(row.getCell(3), dto));
	                dto.setPrevYearFinalHeatRate(getNumericCellValue(row.getCell(4), dto));
	                dto.setProposedYearFinalHeatRate(getNumericCellValue(row.getCell(5), dto));
	                dto.setFinalHeatRate(getNumericCellValue(row.getCell(6), dto));
	                dto.setRemarks(getStringCellValue(row.getCell(7), dto));
	                dto.setFinancialYear(year);
	                dto.setSelectedHeatRate(getStringCellValue(row.getCell(8), dto));
	                dto.setId(getStringCellValue(row.getCell(9), dto));
	              } 
	              catch (Exception e) {
	                e.printStackTrace();
	                dto.setErrDescription(e.getMessage());
	                dto.setSaveStatus("Failed");
	            }
	            cppHrsgHeatRateDtos.add(dto);
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return cppHrsgHeatRateDtos;
	}

    public List<CppAuxBoilerHeatRateDto> readAuxboilerHeatRateData(InputStream inputStream, String year) {
	    List<CppAuxBoilerHeatRateDto> cppAuxBoilerHeatRateDtos = new ArrayList<>();

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	        Sheet sheet = workbook.getSheetAt(0);

	        Iterator<Row> rowIterator = sheet.iterator();

	        if (rowIterator.hasNext())
	            rowIterator.next();  

	        while (rowIterator.hasNext()) {
	            Row row = rowIterator.next();
	            
	            CppAuxBoilerHeatRateDto dto = new CppAuxBoilerHeatRateDto();
	            try {
	                dto.setEquipType(getStringCellValue(row.getCell(0), dto));
	                dto.setCppUtility(getStringCellValue(row.getCell(1), dto));
	                dto.setAuxBoilerLoad(getNumericCellValue(row.getCell(2), dto));
	                dto.setOemHeatRate(getNumericCellValue(row.getCell(3), dto));
	                dto.setPrevYearFinalHeatRate(getNumericCellValue(row.getCell(4), dto));
	                dto.setProposedYearFinalHeatRate(getNumericCellValue(row.getCell(5), dto));
	                dto.setFinalHeatRate(getNumericCellValue(row.getCell(6), dto));
	                dto.setRemarks(getStringCellValue(row.getCell(7), dto));
	                dto.setFinancialYear(year);
	                dto.setSelectedHeatRate(getStringCellValue(row.getCell(8), dto));
	                dto.setId(getStringCellValue(row.getCell(9), dto));
	              } 
	              catch (Exception e) {
	                e.printStackTrace();
	                dto.setErrDescription(e.getMessage());
	                dto.setSaveStatus("Failed");
	            }
	            cppAuxBoilerHeatRateDtos.add(dto);
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return cppAuxBoilerHeatRateDtos;
	}

    public List<STGHeatRateDTO> readSTGHeatRateData(InputStream inputStream, String year) {
	    List<STGHeatRateDTO> stgHeatRateDTOs = new ArrayList<>();

	    try (Workbook workbook = new XSSFWorkbook(inputStream)) {
	        Sheet sheet = workbook.getSheetAt(0);

	        Iterator<Row> rowIterator = sheet.iterator();

	        // Resolve columns by header name so optional columns (e.g.
	        // CondensingPower on HMD) don't shift the fixed positions.
	        Map<String, Integer> headerIndex = new HashMap<>();
	        if (rowIterator.hasNext()) {
	            Row headerRow = rowIterator.next();
	            for (Cell cell : headerRow) {
	                if (cell.getCellType() == CellType.STRING) {
	                    String header = cell.getStringCellValue();
	                    if (header != null && !header.trim().isEmpty()) {
	                        headerIndex.put(header.trim().toLowerCase(), cell.getColumnIndex());
	                    }
	                }
	            }
	        }

	        while (rowIterator.hasNext()) {
	            Row row = rowIterator.next();

	            STGHeatRateDTO dto = new STGHeatRateDTO();
	            try {
	                dto.setEquipType(getStringCellValue(row.getCell(headerCol(headerIndex, "equipment type", 0)), dto));
	                dto.setCppUtility(getStringCellValue(row.getCell(headerCol(headerIndex, "cpp utility", 1)), dto));
	                dto.setStgLoad(getNumericCellValue(row.getCell(headerCol(headerIndex, "stg load (mw)", 2)), dto));
	                dto.setOemHeatRate(getNumericCellValue(row.getCell(headerCol(headerIndex, "oem hr", 3)), dto));
	                dto.setPreviousYearHeatRate(getNumericCellValue(row.getCell(headerCol(headerIndex, "previous year budget hr", 4)), dto));
	                dto.setProposedHeatRate(getNumericCellValue(row.getCell(headerCol(headerIndex, "proposed hr (based on actual data)", 5)), dto));
	                dto.setFinalHeatRate(getNumericCellValue(row.getCell(headerCol(headerIndex, "final hr", 6)), dto));
	                Integer condensingCol = headerIndex.get("net sp. stm cond. power");
	                if (condensingCol == null) {
	                    condensingCol = headerIndex.get("condensing power");
	                }
	                if (condensingCol == null) {
	                    condensingCol = headerIndex.get("condensingpower");
	                }
	                if (condensingCol != null) {
	                    dto.setCondensingPower(getNumericCellValue(row.getCell(condensingCol), dto));
	                }
	                dto.setRemarks(getStringCellValue(row.getCell(headerCol(headerIndex, "remark", 7)), dto));
	                dto.setFinancialYear(year);
	                dto.setSelectedHeatRate(getStringCellValue(row.getCell(headerCol(headerIndex, "selected heat rate", 8)), dto));
	                dto.setId(getStringCellValue(row.getCell(headerCol(headerIndex, "id", 9)), dto));
	              }
	              catch (Exception e) {
	                e.printStackTrace();
	                dto.setErrDescription(e.getMessage());
	                dto.setSaveStatus("Failed");
	            }
	            stgHeatRateDTOs.add(dto);
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	    }

	    return stgHeatRateDTOs;
	}

    private static Double getNumericCellValue(Cell cell, CppGtHeatRateDto dto) {
	    if (cell == null || cell.getCellType() == CellType.BLANK) {
	        return null;
	    }

	    if (cell.getCellType() == CellType.NUMERIC) {
	        return cell.getNumericCellValue();
	    } 
	    
	    if (cell.getCellType() == CellType.STRING) {
	        String val = cell.getStringCellValue().trim();
	        if (val.isEmpty()) {
	            return null; // Return null for blank strings
	        }
	        try {
	            return Double.parseDouble(val);
	        } catch (NumberFormatException e) {
	            dto.setSaveStatus("Failed");
	            dto.setErrDescription("Please enter numeric values");
	        }
	    }
	    return null;
	}

    
    private static String getStringCellValue(Cell cell, CppHrsgHeatRateDto dto) {
	    try {
	        if (cell == null || cell.getCellType() == CellType.BLANK) {
	            return null;
	        }
	        
	        cell.setCellType(CellType.STRING);
	        String val = cell.getStringCellValue().trim();
	        
	        // Return null if the string is empty after trimming
	        return val.isEmpty() ? null : val;
	        
	    } catch (Exception e) {
	        dto.setSaveStatus("Failed");
	        dto.setErrDescription("Please enter correct values");
	        e.printStackTrace();
	    }
	    return null;
	}

    private static Double getNumericCellValue(Cell cell, CppHrsgHeatRateDto dto) {
	    if (cell == null || cell.getCellType() == CellType.BLANK) {
	        return null;
	    }

	    if (cell.getCellType() == CellType.NUMERIC) {
	        return cell.getNumericCellValue();
	    } 
	    
	    if (cell.getCellType() == CellType.STRING) {
	        String val = cell.getStringCellValue().trim();
	        if (val.isEmpty()) {
	            return null; // Return null for blank strings
	        }
	        try {
	            return Double.parseDouble(val);
	        } catch (NumberFormatException e) {
	            dto.setSaveStatus("Failed");
	            dto.setErrDescription("Please enter numeric values");
	        }
	    }
	    return null;
	}

    private static String getStringCellValue(Cell cell, CppAuxBoilerHeatRateDto dto) {
	    try {
	        if (cell == null || cell.getCellType() == CellType.BLANK) {
	            return null;
	        }
	        
	        cell.setCellType(CellType.STRING);
	        String val = cell.getStringCellValue().trim();
	        
	        // Return null if the string is empty after trimming
	        return val.isEmpty() ? null : val;
	        
	    } catch (Exception e) {
	        dto.setSaveStatus("Failed");
	        dto.setErrDescription("Please enter correct values");
	        e.printStackTrace();
	    }
	    return null;
	}

    private static Double getNumericCellValue(Cell cell, CppAuxBoilerHeatRateDto dto) {
	    if (cell == null || cell.getCellType() == CellType.BLANK) {
	        return null;
	    }

	    if (cell.getCellType() == CellType.NUMERIC) {
	        return cell.getNumericCellValue();
	    } 
	    
	    if (cell.getCellType() == CellType.STRING) {
	        String val = cell.getStringCellValue().trim();
	        if (val.isEmpty()) {
	            return null; // Return null for blank strings
	        }
	        try {
	            return Double.parseDouble(val);
	        } catch (NumberFormatException e) {
	            dto.setSaveStatus("Failed");
	            dto.setErrDescription("Please enter numeric values");
	        }
	    }
	    return null;
	}

    private static String getStringCellValue(Cell cell, CppCcppHeatRateDto dto) {
	    try {
	        if (cell == null || cell.getCellType() == CellType.BLANK) {
	            return null;
	        }
	        
	        cell.setCellType(CellType.STRING);
	        String val = cell.getStringCellValue().trim();
	        
	        return val.isEmpty() ? null : val;
	        
	    } catch (Exception e) {
	        dto.setSaveStatus("Failed");
	        dto.setErrDescription("Please enter correct values");
	        e.printStackTrace();
	    }
	    return null;
	}

    private static Double getNumericCellValue(Cell cell, CppCcppHeatRateDto dto) {
	    if (cell == null || cell.getCellType() == CellType.BLANK) {
	        return null;
	    }

	    if (cell.getCellType() == CellType.NUMERIC) {
	        return cell.getNumericCellValue();
	    } 
	    
	    if (cell.getCellType() == CellType.STRING) {
	        String val = cell.getStringCellValue().trim();
	        if (val.isEmpty()) {
	            return null;
	        }
	        try {
	            return Double.parseDouble(val);
	        } catch (NumberFormatException e) {
	            dto.setSaveStatus("Failed");
	            dto.setErrDescription("Please enter numeric values");
	        }
	    }
	    return null;
	}

    private static String getStringCellValue(Cell cell, CppGtHeatRateDto dto) {
	    try {
	        if (cell == null || cell.getCellType() == CellType.BLANK) {
	            return null;
	        }
	        
	        cell.setCellType(CellType.STRING);
	        String val = cell.getStringCellValue().trim();
	        
	        // Return null if the string is empty after trimming
	        return val.isEmpty() ? null : val;
	        
	    } catch (Exception e) {
	        dto.setSaveStatus("Failed");
	        dto.setErrDescription("Please enter correct values");
	        e.printStackTrace();
	    }
	    return null;
	}

    private static Double getNumericCellValue(Cell cell, STGHeatRateDTO dto) {
	    if (cell == null || cell.getCellType() == CellType.BLANK) {
	        return null;
	    }

	    if (cell.getCellType() == CellType.NUMERIC) {
	        return cell.getNumericCellValue();
	    } 
	    
	    if (cell.getCellType() == CellType.STRING) {
	        String val = cell.getStringCellValue().trim();
	        if (val.isEmpty()) {
	            return null; // Return null for blank strings
	        }
	        try {
	            return Double.parseDouble(val);
	        } catch (NumberFormatException e) {
	            dto.setSaveStatus("Failed");
	            dto.setErrDescription("Please enter numeric values");
	        }
	    }
	    return null;
	}
    
    private static String getStringCellValue(Cell cell, STGHeatRateDTO dto) {
	    try {
	        if (cell == null || cell.getCellType() == CellType.BLANK) {
	            return null;
	        }
	        
	        cell.setCellType(CellType.STRING);
	        String val = cell.getStringCellValue().trim();
	        
	        // Return null if the string is empty after trimming
	        return val.isEmpty() ? null : val;
	        
	    } catch (Exception e) {
	        dto.setSaveStatus("Failed");
	        dto.setErrDescription("Please enter correct values");
	        e.printStackTrace();
	    }
	    return null;
	}

    @Override
    public AOPMessageVM saveGTHeatRateData(List<CppGtHeatRateDto> dtoList, String year) {
        logger.info("[JMDHeatRate] saveGTHeatRateData - processing {} records for year: {}", 
                dtoList != null ? dtoList.size() : 0, year);
        
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            if (dtoList == null || dtoList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            List<CppGtHeatRateDto> failedList = new java.util.ArrayList<>();
            List<CppGtHeatRate> entitiesToSave = new java.util.ArrayList<>();

            for (CppGtHeatRateDto dto : dtoList) {
                if (dto == null) continue;

               
                if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
                    failedList.add(dto);
                    continue;
                }
                
                
                CppGtHeatRate entity = null;
                if (dto.getId() != null && !dto.getId().trim().isEmpty()) {
                    try {
                        entity = cppGtHeatRateRepository.findById(UUID.fromString(dto.getId())).orElse(null);
                    } catch (IllegalArgumentException e) {
                        logger.warn("[JMDHeatRate] Invalid UUID format provided: {}", dto.getId());
                    }
                }
                
                if (entity == null) {
                    logger.warn("[JMDHeatRate] Record with ID {} not found. Skipping update.", dto.getId());
                    dto.setSaveStatus("Failed");
                    dto.setErrDescription("Record ID not found in database");
                    failedList.add(dto);
                    continue; 
                }

                
                boolean isValueChanged = false;

                if (isDoubleChanged(entity.getGtLoad(), dto.getGtLoad())) isValueChanged = true;
                if (isDoubleChanged(entity.getOemHeatRate(), dto.getOemHeatRate())) isValueChanged = true;
                if (isDoubleChanged(entity.getFinalHeatRate(), dto.getFinalHeatRate())) isValueChanged = true;
                if (isDoubleChanged(entity.getFreeSteamFactor(), dto.getFreeSteamFactor())) isValueChanged = true;
                
                String existingSelectedHR = entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate().trim() : "";
                String incomingSelectedHR = dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate().trim() : "";
                if (!existingSelectedHR.equalsIgnoreCase(incomingSelectedHR)) {
                    isValueChanged = true;
                }

                
                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

                if (isValueChanged) {
                    if (incomingRemarks.isEmpty()) {
                        
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when data values are updated");
                        failedList.add(dto);
                        continue;
                    }
                    
                    String existingRemarks = entity.getRemarks() != null ? entity.getRemarks().trim() : "";
                    if (incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                        
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because data values changed");
                        failedList.add(dto);
                        continue;
                    }
                }

                
                entity.setGtLoad(dto.getGtLoad());
                entity.setOemHeatRate(dto.getOemHeatRate());
                entity.setFinalHeatRate(dto.getFinalHeatRate());
                entity.setFreeSteamFactor(dto.getFreeSteamFactor());
                entity.setSelectedHeatRate(dto.getSelectedHeatRate());
                entity.setRemarks(dto.getRemarks()); 
                
                entitiesToSave.add(entity);
            }
         
            
            if (!entitiesToSave.isEmpty()) {
                List<CppGtHeatRate> savedEntities = cppGtHeatRateRepository.saveAll(entitiesToSave);
                logger.info("[JMDHeatRate] saveGTHeatRateData - successfully updated {} records", savedEntities.size());
                
                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("Data updated successfully");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage("No valid records met conditions to update");
                vm.setData(failedList);
            }
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] saveGTHeatRateData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update GT heat rate data: " + e.getMessage());
            vm.setData(null);
        }
        
        return vm;
    }

    @Override
    public AOPMessageVM saveHRSGHeatRateData(List<CppHrsgHeatRateDto> dtoList, String year) {
        logger.info("[JMDHeatRate] saveGTHeatRateData - processing {} records for year: {}", 
                dtoList != null ? dtoList.size() : 0, year);
        
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            if (dtoList == null || dtoList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            List<CppHrsgHeatRateDto> failedList = new java.util.ArrayList<>();
            List<CppHrsgHeatRate> entitiesToSave = new java.util.ArrayList<>();

            for (CppHrsgHeatRateDto dto : dtoList) {
                if (dto == null) continue;

               
                if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
                    failedList.add(dto);
                    continue;
                }
                
                
                CppHrsgHeatRate entity = null;
                if (dto.getId() != null && !dto.getId().trim().isEmpty()) {
                    try {
                        entity = cppHrsgHeatRateRepository.findById(UUID.fromString(dto.getId())).orElse(null);
                    } catch (IllegalArgumentException e) {
                        logger.warn("[JMDHeatRate] Invalid UUID format provided: {}", dto.getId());
                    }
                }
                
                if (entity == null) {
                    logger.warn("[JMDHeatRate] Record with ID {} not found. Skipping update.", dto.getId());
                    dto.setSaveStatus("Failed");
                    dto.setErrDescription("Record ID not found in database");
                    failedList.add(dto);
                    continue; 
                }

                
                boolean isValueChanged = false;

                if (isDoubleChanged(entity.getHrsgLoad(), dto.getHrsgLoad())) isValueChanged = true;
                if (isDoubleChanged(entity.getOemHeatRate(), dto.getOemHeatRate())) isValueChanged = true;
                if (isDoubleChanged(entity.getFinalHeatRate(), dto.getFinalHeatRate())) isValueChanged = true;
               
                
                String existingSelectedHR = entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate().trim() : "";
                String incomingSelectedHR = dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate().trim() : "";
                if (!existingSelectedHR.equalsIgnoreCase(incomingSelectedHR)) {
                    isValueChanged = true;
                }

                
                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

                if (isValueChanged) {
                    if (incomingRemarks.isEmpty()) {
                        
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when data values are updated");
                        failedList.add(dto);
                        continue;
                    }
                    
                    String existingRemarks = entity.getRemarks() != null ? entity.getRemarks().trim() : "";
                    if (incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                        
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because data values changed");
                        failedList.add(dto);
                        continue;
                    }
                }

                
                entity.setHrsgLoad(dto.getHrsgLoad());
                entity.setOemHeatRate(dto.getOemHeatRate());
                entity.setFinalHeatRate(dto.getFinalHeatRate());
               
                entity.setSelectedHeatRate(dto.getSelectedHeatRate());
                entity.setRemarks(dto.getRemarks()); 
                
                entitiesToSave.add(entity);
            }
         
            
            if (!entitiesToSave.isEmpty()) {
                List<CppHrsgHeatRate> savedEntities = cppHrsgHeatRateRepository.saveAll(entitiesToSave);
                logger.info("[JMDHeatRate] saveGTHeatRateData - successfully updated {} records", savedEntities.size());
                
                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("Data updated successfully");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage("No valid records met conditions to update");
                vm.setData(failedList);
            }
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] saveGTHeatRateData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update GT heat rate data: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    public AOPMessageVM updateAuxboilerHeatRate(List<CppAuxBoilerHeatRateDto> dtoList, String year) {
        logger.info("[JMDHeatRate] saveAuxboilerHeatRateData - processing {} records for year: {}", 
                dtoList != null ? dtoList.size() : 0, year);
        
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            if (dtoList == null || dtoList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            List<CppAuxBoilerHeatRateDto> failedList = new java.util.ArrayList<>();
            List<CppAuxBoilerHeatRate> entitiesToSave = new java.util.ArrayList<>();

            for (CppAuxBoilerHeatRateDto dto : dtoList) {
                if (dto == null) continue;
                if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
                    failedList.add(dto);
                    continue;
                }
                CppAuxBoilerHeatRate entity = null;
                if (dto.getId() != null && !dto.getId().trim().isEmpty()) {
                    try {
                        entity = cppAuxBoilerHeatRateRepository.findById(UUID.fromString(dto.getId())).orElse(null);
                    } catch (IllegalArgumentException e) {
                        logger.warn("[JMDHeatRate] Invalid UUID format provided: {}", dto.getId());
                    }
                }
                
                if (entity == null) {
                    logger.warn("[JMDHeatRate] Record with ID {} not found. Skipping update.", dto.getId());
                    dto.setSaveStatus("Failed");
                    dto.setErrDescription("Record ID not found in database");
                    failedList.add(dto);
                    continue; 
                }

                
                boolean isValueChanged = false;

                if (isDoubleChanged(entity.getAuxBoilerLoad(), dto.getAuxBoilerLoad())) isValueChanged = true;
                if (isDoubleChanged(entity.getOemHeatRate(), dto.getOemHeatRate())) isValueChanged = true;
                if (isDoubleChanged(entity.getFinalHeatRate(), dto.getFinalHeatRate())) isValueChanged = true;
               
                
                String existingSelectedHR = entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate().trim() : "";
                String incomingSelectedHR = dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate().trim() : "";
                if (!existingSelectedHR.equalsIgnoreCase(incomingSelectedHR)) {
                    isValueChanged = true;
                }

                
                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

                if (isValueChanged) {
                    if (incomingRemarks.isEmpty()) {
                        
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when data values are updated");
                        failedList.add(dto);
                        continue;
                    }
                    
                    String existingRemarks = entity.getRemarks() != null ? entity.getRemarks().trim() : "";
                    if (incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                        
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because data values changed");
                        failedList.add(dto);
                        continue;
                    }
                }

                
                entity.setAuxBoilerLoad(dto.getAuxBoilerLoad());
                entity.setOemHeatRate(dto.getOemHeatRate());
                entity.setFinalHeatRate(dto.getFinalHeatRate());
               
                entity.setSelectedHeatRate(dto.getSelectedHeatRate());
                entity.setRemarks(dto.getRemarks()); 
                
                entitiesToSave.add(entity);
            }
         
            
            if (!entitiesToSave.isEmpty()) {
                List<CppAuxBoilerHeatRate> savedEntities = cppAuxBoilerHeatRateRepository.saveAll(entitiesToSave);
                logger.info("[JMDHeatRate] saveAuxBoilerHeatRateData - successfully updated {} records", savedEntities.size());
                
                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("Data updated successfully");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage("No valid records met conditions to update");
                vm.setData(failedList);
            }
            
        } catch (Exception e) {
            logger.error("[JMDHeatRate] saveGTHeatRateData error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update AuxBoiler heat rate data: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }
    
    private boolean isDoubleChanged(Double dbValue, Double incomingValue) {
        double dbPrimitive = (dbValue == null) ? 0.0 : dbValue;
        double incomingPrimitive = (incomingValue == null) ? 0.0 : incomingValue;
        
        return Double.compare(dbPrimitive, incomingPrimitive) != 0;
    }

    // ============================================================
    // ROW HASH (change detection) - ALL ASSETS import/export
    // ============================================================

    private String md5Hex(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] hash = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            logger.warn("[computeRowHash] MD5 unavailable, using raw string as fallback");
            return raw;
        }
    }

    private String fmtHashDouble(Double val) {
        return val != null ? val.toString() : "0.0";
    }

    private String fmtHashString(String val) {
        return val != null ? val.trim() : "";
    }

    private String computeGtRowHash(CppGtHeatRateDto dto) {
        String raw = String.join("|",
                fmtHashString(dto.getCppPlantName()),
                fmtHashString(dto.getEquipType()),
                fmtHashString(dto.getCppUtility()),
                fmtHashDouble(dto.getGtLoad()),
                fmtHashDouble(dto.getOemHeatRate()),
                fmtHashDouble(dto.getPrevYearFinalHeatRate()),
                fmtHashDouble(dto.getProposedYearFinalHeatRate()),
                fmtHashDouble(dto.getFinalHeatRate()),
                fmtHashDouble(dto.getFreeSteamFactor()),
                fmtHashString(dto.getRemarks()),
                fmtHashString(dto.getSelectedHeatRate()));
        return md5Hex(raw);
    }

    private String computeStgRowHash(STGHeatRateDTO dto) {
        String raw = String.join("|",
                fmtHashString(dto.getCppPlantName()),
                fmtHashString(dto.getEquipType()),
                fmtHashString(dto.getCppUtility()),
                fmtHashDouble(dto.getStgLoad()),
                fmtHashDouble(dto.getOemHeatRate()),
                fmtHashDouble(dto.getPreviousYearHeatRate()),
                fmtHashDouble(dto.getProposedHeatRate()),
                fmtHashDouble(dto.getFinalHeatRate()),
                fmtHashString(dto.getRemarks()),
                fmtHashString(dto.getSelectedHeatRate()));
        return md5Hex(raw);
    }

    private String computeHrsgRowHash(CppHrsgHeatRateDto dto) {
        String raw = String.join("|",
                fmtHashString(dto.getCppPlantName()),
                fmtHashString(dto.getEquipType()),
                fmtHashString(dto.getCppUtility()),
                fmtHashDouble(dto.getHrsgLoad()),
                fmtHashDouble(dto.getOemHeatRate()),
                fmtHashDouble(dto.getPrevYearFinalHeatRate()),
                fmtHashDouble(dto.getProposedYearFinalHeatRate()),
                fmtHashDouble(dto.getFinalHeatRate()),
                fmtHashString(dto.getRemarks()),
                fmtHashString(dto.getSelectedHeatRate()));
        return md5Hex(raw);
    }

    private String computeAuxBoilerRowHash(CppAuxBoilerHeatRateDto dto) {
        String raw = String.join("|",
                fmtHashString(dto.getCppPlantName()),
                fmtHashString(dto.getEquipType()),
                fmtHashString(dto.getCppUtility()),
                fmtHashDouble(dto.getAuxBoilerLoad()),
                fmtHashDouble(dto.getOemHeatRate()),
                fmtHashDouble(dto.getPrevYearFinalHeatRate()),
                fmtHashDouble(dto.getProposedYearFinalHeatRate()),
                fmtHashDouble(dto.getFinalHeatRate()),
                fmtHashString(dto.getRemarks()),
                fmtHashString(dto.getSelectedHeatRate()));
        return md5Hex(raw);
    }

    private String computeSteamAssetRowHash(CppSteamAssetHeatRateDto dto) {
        String raw = String.join("|",
                fmtHashString(dto.getCppPlantName()),
                fmtHashString(dto.getAssetName()),
                fmtHashString(dto.getAssetType()),
                fmtHashString(dto.getSteamType()),
                fmtHashString(dto.getCppUtility()),
                fmtHashDouble(dto.getFinalHeatRate()),
                fmtHashString(dto.getRemarks()));
        return md5Hex(raw);
    }

    @Override
    public byte[] exportGTHeatRateExcelData(UUID assetId, String year, String startDate, String endDate, 
                                            List<UUID> plantIds, boolean isAfterSave, List<CppGtHeatRateDto> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM aopMessageVM = getGTHeatRateData(assetId, year, startDate, endDate, plantIds);
                if (aopMessageVM != null && aopMessageVM.getData() != null) {
                    dtoList = (List<CppGtHeatRateDto>) aopMessageVM.getData();
                }
            }
            if (dtoList == null) {
                dtoList = new java.util.ArrayList<>();
            }
            try (Workbook workbook = new XSSFWorkbook(); 
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
                 
                Sheet sheet = workbook.createSheet("Heat Rate");
                 CellStyle headerStyle = createHeaderStyle(workbook);
                CellStyle dataStyle = createDataStyle(workbook);
                CellStyle remarksStyle = createRemarksStyle(workbook);
                List<String> headerList = new java.util.ArrayList<>(java.util.Arrays.asList(
                    "Equipment Type", "CPP Utility", "GT Load", "OEM HR", 
                    "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)", 
                    "Final HR", "Free Steam Factor", "Remark", "Selected Heat Rate", "Id"
                ));

                if (isAfterSave) {
                    headerList.add("Status");
                    headerList.add("Error Description");
                }

                int rowNum = 0;
                Row headerRow = sheet.createRow(rowNum++);
                for (int i = 0; i < headerList.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(headerList.get(i));
                    cell.setCellStyle(headerStyle);
                }
                sheet.setColumnHidden(9, true);
                sheet.setColumnHidden(10, true);
                for (CppGtHeatRateDto dto : dtoList) {
                    Row row = sheet.createRow(rowNum++);
                    int colNum = 0;

                    row.createCell(colNum++).setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
                    row.createCell(colNum++).setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                    row.createCell(colNum++).setCellValue(dto.getGtLoad() != null ? dto.getGtLoad() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getPrevYearFinalHeatRate() != null ? dto.getPrevYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getProposedYearFinalHeatRate() != null ? dto.getProposedYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFreeSteamFactor() != null ? dto.getFreeSteamFactor() : 0.0);
                    
                    Cell remarkCell = row.createCell(colNum++);
                    remarkCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    remarkCell.setCellStyle(remarksStyle);

                    row.createCell(colNum++).setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
                    row.createCell(colNum++).setCellValue(dto.getId() != null ? dto.getId() : "");

                    if (isAfterSave) {
                        row.createCell(colNum++).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                        row.createCell(colNum++).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    }

                    for (int c = 0; c < colNum; c++) {
                        if (c != 8) { 
                            row.getCell(c).setCellStyle(dataStyle);
                        }
                    }
                }

                
                for (int i = 0; i < headerList.size(); i++) {
                    if (i == 8) {
                        sheet.setColumnWidth(i, 8000); 
                        continue;
                    }
                    sheet.autoSizeColumn(i);
                    applyHeaderMinWidth(sheet, i, headerList.get(i));
                }

                workbook.write(outputStream);
                return outputStream.toByteArray();
            }
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportGTHeatRateExcelData error: {}", e.getMessage(), e);
        }
        return null;
    }

    @Override
    public byte[] exportHRSGHeatRateExcelData(UUID assetId, String year, String startDate, String endDate, 
                                            List<UUID> plantIds, boolean isAfterSave, List<CppHrsgHeatRateDto> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM aopMessageVM = getHRSGHeatRateData(assetId, year, startDate, endDate, plantIds);
                if (aopMessageVM != null && aopMessageVM.getData() != null) {
                    dtoList = (List<CppHrsgHeatRateDto>) aopMessageVM.getData();
                }
            }
            if (dtoList == null) {
                dtoList = new java.util.ArrayList<>();
            }
            try (Workbook workbook = new XSSFWorkbook(); 
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
                 
                Sheet sheet = workbook.createSheet("Heat Rate");
                 CellStyle headerStyle = createHeaderStyle(workbook);
                CellStyle dataStyle = createDataStyle(workbook);
                CellStyle remarksStyle = createRemarksStyle(workbook);
                List<String> headerList = new java.util.ArrayList<>(java.util.Arrays.asList(
                    "Equipment Type", "CPP Utility", "HRSG Load", "OEM HR", 
                    "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)", 
                    "Final HR", "Remark", "Selected Heat Rate", "Id"
                ));

                if (isAfterSave) {
                    headerList.add("Status");
                    headerList.add("Error Description");
                }

                int rowNum = 0;
                Row headerRow = sheet.createRow(rowNum++);
                for (int i = 0; i < headerList.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(headerList.get(i));
                    cell.setCellStyle(headerStyle);
                }
                sheet.setColumnHidden(8, true);
                sheet.setColumnHidden(9, true);
                for (CppHrsgHeatRateDto dto : dtoList) {
                    Row row = sheet.createRow(rowNum++);
                    int colNum = 0;

                    row.createCell(colNum++).setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
                    row.createCell(colNum++).setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                    row.createCell(colNum++).setCellValue(dto.getHrsgLoad() != null ? dto.getHrsgLoad() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getPrevYearFinalHeatRate() != null ? dto.getPrevYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getProposedYearFinalHeatRate() != null ? dto.getProposedYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);
                    
                    Cell remarkCell = row.createCell(colNum++);
                    remarkCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    remarkCell.setCellStyle(remarksStyle);

                    row.createCell(colNum++).setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
                    row.createCell(colNum++).setCellValue(dto.getId() != null ? dto.getId() : "");

                    if (isAfterSave) {
                        row.createCell(colNum++).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                        row.createCell(colNum++).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    }

                    for (int c = 0; c < colNum; c++) {
                        if (c != 8) { 
                            row.getCell(c).setCellStyle(dataStyle);
                        }
                    }
                }

                
                for (int i = 0; i < headerList.size(); i++) {
                    if (i == 8) {
                        sheet.setColumnWidth(i, 8000); 
                        continue;
                    }
                    sheet.autoSizeColumn(i);
                    applyHeaderMinWidth(sheet, i, headerList.get(i));
                }

                workbook.write(outputStream);
                return outputStream.toByteArray();
            }
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportGTHeatRateExcelData error: {}", e.getMessage(), e);
        }
        return null;
    }

    @Override
    public byte[] exportAuxboilerHeatRateExcelData(UUID assetId, String year, String startDate, String endDate, 
                                            List<UUID> plantIds, boolean isAfterSave, List<CppAuxBoilerHeatRateDto> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM aopMessageVM = getAuxboilerHeatRateData(assetId, year, startDate, endDate, plantIds);
                if (aopMessageVM != null && aopMessageVM.getData() != null) {
                    dtoList = (List<CppAuxBoilerHeatRateDto>) aopMessageVM.getData();
                }
            }
            if (dtoList == null) {
                dtoList = new java.util.ArrayList<>();
            }
            try (Workbook workbook = new XSSFWorkbook(); 
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
                 
                Sheet sheet = workbook.createSheet("Heat Rate");
                 CellStyle headerStyle = createHeaderStyle(workbook);
                CellStyle dataStyle = createDataStyle(workbook);
                CellStyle remarksStyle = createRemarksStyle(workbook);
                List<String> headerList = new java.util.ArrayList<>(java.util.Arrays.asList(
                    "Equipment Type", "CPP Utility", "Aux Boiler Load", "OEM HR", 
                    "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)", 
                    "Final HR", "Remark", "Selected Heat Rate", "Id"
                ));

                if (isAfterSave) {
                    headerList.add("Status");
                    headerList.add("Error Description");
                }

                int rowNum = 0;
                Row headerRow = sheet.createRow(rowNum++);
                for (int i = 0; i < headerList.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(headerList.get(i));
                    cell.setCellStyle(headerStyle);
                }
                sheet.setColumnHidden(8, true);
                sheet.setColumnHidden(9, true);
                for (CppAuxBoilerHeatRateDto dto : dtoList) {
                    Row row = sheet.createRow(rowNum++);
                    int colNum = 0;

                    row.createCell(colNum++).setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
                    row.createCell(colNum++).setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                    row.createCell(colNum++).setCellValue(dto.getAuxBoilerLoad() != null ? dto.getAuxBoilerLoad() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getPrevYearFinalHeatRate() != null ? dto.getPrevYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getProposedYearFinalHeatRate() != null ? dto.getProposedYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);
                    
                    Cell remarkCell = row.createCell(colNum++);
                    remarkCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    remarkCell.setCellStyle(remarksStyle);

                    row.createCell(colNum++).setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
                    row.createCell(colNum++).setCellValue(dto.getId() != null ? dto.getId() : "");

                    if (isAfterSave) {
                        row.createCell(colNum++).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                        row.createCell(colNum++).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    }

                    for (int c = 0; c < colNum; c++) {
                        if (c != 8) { 
                            row.getCell(c).setCellStyle(dataStyle);
                        }
                    }
                }

                
                for (int i = 0; i < headerList.size(); i++) {
                    if (i == 8) {
                        sheet.setColumnWidth(i, 8000); 
                        continue;
                    }
                    sheet.autoSizeColumn(i);
                    applyHeaderMinWidth(sheet, i, headerList.get(i));
                }

                workbook.write(outputStream);
                return outputStream.toByteArray();
            }
        } catch (Exception e) {
            logger.error("[JMDHeatRate] export AuxboilerHeatRateExcelData error: {}", e.getMessage(), e);
        }
        return null;
    }

    public List<CppCcppHeatRateDto> readCcppHeatRateData(InputStream inputStream, String year) {
        List<CppCcppHeatRateDto> cppCcppHeatRateDtos = new ArrayList<>();

        try (Workbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);

            Iterator<Row> rowIterator = sheet.iterator();

            if (rowIterator.hasNext())
                rowIterator.next();

            while (rowIterator.hasNext()) {
                Row row = rowIterator.next();

                CppCcppHeatRateDto dto = new CppCcppHeatRateDto();
                try {
                    dto.setEquipType(getStringCellValue(row.getCell(0), dto));
                    dto.setCppUtility(getStringCellValue(row.getCell(1), dto));
                    dto.setCcppLoad(getNumericCellValue(row.getCell(2), dto));
                    dto.setOemHeatRate(getNumericCellValue(row.getCell(3), dto));
                    dto.setPrevYearFinalHeatRate(getNumericCellValue(row.getCell(4), dto));
                    dto.setProposedYearFinalHeatRate(getNumericCellValue(row.getCell(5), dto));
                    dto.setFinalHeatRate(getNumericCellValue(row.getCell(6), dto));
                    dto.setRemarks(getStringCellValue(row.getCell(7), dto));
                    dto.setFinancialYear(year);
                    dto.setSelectedHeatRate(getStringCellValue(row.getCell(8), dto));
                    dto.setId(getStringCellValue(row.getCell(9), dto));
                }
                catch (Exception e) {
                    e.printStackTrace();
                    dto.setErrDescription(e.getMessage());
                    dto.setSaveStatus("Failed");
                }
                cppCcppHeatRateDtos.add(dto);
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return cppCcppHeatRateDtos;
    }

    @Override
    public AOPMessageVM updateCcppHeatRate(List<CppCcppHeatRateDto> dtoList, String year) {
        logger.info("[JMDHeatRate] updateCcppHeatRate - processing {} records for year: {}",
                dtoList != null ? dtoList.size() : 0, year);

        AOPMessageVM vm = new AOPMessageVM();

        try {
            if (dtoList == null || dtoList.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            List<CppCcppHeatRateDto> failedList = new java.util.ArrayList<>();
            List<CppCCPPHeatRate> entitiesToSave = new java.util.ArrayList<>();

            for (CppCcppHeatRateDto dto : dtoList) {
                if (dto == null) continue;
                if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
                    failedList.add(dto);
                    continue;
                }
                CppCCPPHeatRate entity = null;
                if (dto.getId() != null && !dto.getId().trim().isEmpty()) {
                    try {
                        entity = cppCCPPHeatRateRepository.findById(UUID.fromString(dto.getId())).orElse(null);
                    } catch (IllegalArgumentException e) {
                        logger.warn("[JMDHeatRate] Invalid UUID format provided: {}", dto.getId());
                    }
                }

                if (entity == null) {
                    logger.warn("[JMDHeatRate] Record with ID {} not found. Skipping update.", dto.getId());
                    dto.setSaveStatus("Failed");
                    dto.setErrDescription("Record ID not found in database");
                    failedList.add(dto);
                    continue;
                }

                boolean isValueChanged = false;

                if (isDoubleChanged(entity.getCcppLoad(), dto.getCcppLoad())) isValueChanged = true;
                if (isDoubleChanged(entity.getOemHeatRate(), dto.getOemHeatRate())) isValueChanged = true;
                if (isDoubleChanged(entity.getFinalHeatRate(), dto.getFinalHeatRate())) isValueChanged = true;

                String existingSelectedHR = entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate().trim() : "";
                String incomingSelectedHR = dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate().trim() : "";
                if (!existingSelectedHR.equalsIgnoreCase(incomingSelectedHR)) {
                    isValueChanged = true;
                }

                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";

                if (isValueChanged) {
                    if (incomingRemarks.isEmpty()) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when data values are updated");
                        failedList.add(dto);
                        continue;
                    }

                    String existingRemarks = entity.getRemarks() != null ? entity.getRemarks().trim() : "";
                    if (incomingRemarks.equalsIgnoreCase(existingRemarks)) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because data values changed");
                        failedList.add(dto);
                        continue;
                    }
                }

                entity.setCcppLoad(dto.getCcppLoad());
                entity.setOemHeatRate(dto.getOemHeatRate());
                entity.setFinalHeatRate(dto.getFinalHeatRate());
                entity.setSelectedHeatRate(dto.getSelectedHeatRate());
                entity.setRemarks(dto.getRemarks());

                entitiesToSave.add(entity);
            }

            if (!entitiesToSave.isEmpty()) {
                List<CppCCPPHeatRate> savedEntities = cppCCPPHeatRateRepository.saveAll(entitiesToSave);
                logger.info("[JMDHeatRate] updateCcppHeatRate - successfully updated {} records", savedEntities.size());

                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("Data updated successfully");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage("No valid records met conditions to update");
                vm.setData(failedList);
            }

        } catch (Exception e) {
            logger.error("[JMDHeatRate] updateCcppHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update CCPP heat rate data: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    public byte[] exportCcppHeatRateExcelData(UUID assetId, String year, String startDate, String endDate,
                                            List<UUID> plantIds, boolean isAfterSave, List<CppCcppHeatRateDto> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM aopMessageVM = getCcppHeatRateData(assetId, year, startDate, endDate, plantIds);
                if (aopMessageVM != null && aopMessageVM.getData() != null) {
                    dtoList = (List<CppCcppHeatRateDto>) aopMessageVM.getData();
                }
            }
            if (dtoList == null) {
                dtoList = new java.util.ArrayList<>();
            }
            try (Workbook workbook = new XSSFWorkbook();
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

                Sheet sheet = workbook.createSheet("Heat Rate");
                CellStyle headerStyle = createHeaderStyle(workbook);
                CellStyle dataStyle = createDataStyle(workbook);
                CellStyle remarksStyle = createRemarksStyle(workbook);
                List<String> headerList = new java.util.ArrayList<>(java.util.Arrays.asList(
                    "Equipment Type", "CPP Utility", "CCPP Load", "OEM HR",
                    "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)",
                    "Final HR", "Remark", "Selected Heat Rate", "Id"
                ));

                if (isAfterSave) {
                    headerList.add("Status");
                    headerList.add("Error Description");
                }

                int rowNum = 0;
                Row headerRow = sheet.createRow(rowNum++);
                for (int i = 0; i < headerList.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(headerList.get(i));
                    cell.setCellStyle(headerStyle);
                }
                sheet.setColumnHidden(8, true);
                sheet.setColumnHidden(9, true);
                for (CppCcppHeatRateDto dto : dtoList) {
                    Row row = sheet.createRow(rowNum++);
                    int colNum = 0;

                    row.createCell(colNum++).setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
                    row.createCell(colNum++).setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                    row.createCell(colNum++).setCellValue(dto.getCcppLoad() != null ? dto.getCcppLoad() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getPrevYearFinalHeatRate() != null ? dto.getPrevYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getProposedYearFinalHeatRate() != null ? dto.getProposedYearFinalHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);

                    Cell remarkCell = row.createCell(colNum++);
                    remarkCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    remarkCell.setCellStyle(remarksStyle);

                    row.createCell(colNum++).setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
                    row.createCell(colNum++).setCellValue(dto.getId() != null ? dto.getId() : "");

                    if (isAfterSave) {
                        row.createCell(colNum++).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                        row.createCell(colNum++).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    }

                    for (int c = 0; c < colNum; c++) {
                        if (c != 7) {
                            row.getCell(c).setCellStyle(dataStyle);
                        }
                    }
                }

                for (int i = 0; i < headerList.size(); i++) {
                    if (i == 7) {
                        sheet.setColumnWidth(i, 8000);
                        continue;
                    }
                    sheet.autoSizeColumn(i);
                    applyHeaderMinWidth(sheet, i, headerList.get(i));
                }

                workbook.write(outputStream);
                return outputStream.toByteArray();
            }
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportCcppHeatRateExcelData error: {}", e.getMessage(), e);
        }
        return null;
    }

    @Override
    public AOPMessageVM importCcppHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file) {
        AOPMessageVM aopMessageVM = new AOPMessageVM();
        try {

            List<CppCcppHeatRateDto> data = readCcppHeatRateData(file.getInputStream(), year);

            if (data != null && !data.isEmpty()) {
                CppCcppHeatRateDto firstRow = data.get(0);
                if (assetId == null && firstRow.getAssetFkId() != null) {
                    assetId = UUID.fromString(firstRow.getAssetFkId());
                }
            }

            aopMessageVM = updateCcppHeatRate(data, year);

            List<CppCcppHeatRateDto> failedList = (List<CppCcppHeatRateDto>) aopMessageVM.getData();

            if (failedList != null && !failedList.isEmpty()) {
                byte[] fileByteArray = exportCcppHeatRateExcelData(
                    assetId,
                    year,
                    startDate,
                    endDate,
                    plantIds,
                    true,
                    failedList
                );

                if (fileByteArray != null && fileByteArray.length > 0) {
                    String base64File = Base64.getEncoder().encodeToString(fileByteArray);
                    aopMessageVM.setData(base64File);
                    aopMessageVM.setCode(400);
                    aopMessageVM.setMessage("Partial data has been saved. Please check the attached error details.");
                }
            } else {
                aopMessageVM.setCode(200);
                aopMessageVM.setMessage("All data has been saved successfully.");
                aopMessageVM.setData(null);
            }

            return aopMessageVM;

        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error importing CCPP heat rate data: {}", e.getMessage(), e);
            aopMessageVM.setCode(500);
            aopMessageVM.setMessage("Failed to process file import: " + e.getMessage());
            aopMessageVM.setData(null);
        }
        return aopMessageVM;
    }

    @Override
    public byte[] exportSTGHeatRateExcelData(UUID assetId, String year, String startDate, String endDate, 
                                            List<UUID> plantIds, boolean isAfterSave, List<STGHeatRateDTO> dtoList) {
        try {
            if (!isAfterSave) {
                AOPMessageVM aopMessageVM = getSTGHeatRate(assetId.toString(), year, startDate, endDate, plantIds);
                if (aopMessageVM != null && aopMessageVM.getData() != null) {
                    dtoList = (List<STGHeatRateDTO>) aopMessageVM.getData();
                }
            }
            if (dtoList == null) {
                dtoList = new java.util.ArrayList<>();
            }
            boolean isHmd = isHmdSite(plantIds);
            if (isHmd) {
                // Single-asset export: the SP value is constant for the asset,
                // so fetch once and fill any rows missing it (e.g. error files).
                Double resolvedCondensingPower = assetId != null
                        ? fetchSTGCondensingPower(assetId, startDate, endDate, year) : null;
                if (resolvedCondensingPower == null && !dtoList.isEmpty()
                        && dtoList.get(0) != null && dtoList.get(0).getId() != null) {
                    // Error-file path may pass a heat-rate row Id as assetId;
                    // resolve the real asset from the first row's record Id.
                    try {
                        UUID resolvedAssetId = cppStgHeatRateRepository
                                .findById(UUID.fromString(dtoList.get(0).getId()))
                                .map(CppStgHeatRate::getAssetFkId)
                                .orElse(null);
                        if (resolvedAssetId != null) {
                            resolvedCondensingPower = fetchSTGCondensingPower(resolvedAssetId, startDate, endDate, year);
                        }
                    } catch (Exception e) {
                        logger.warn("[JMDHeatRate] Could not resolve STG asset for CondensingPower: {}", e.getMessage());
                    }
                }
                final Double condensingPower = resolvedCondensingPower;
                if (condensingPower != null) {
                    dtoList.forEach(dto -> {
                        if (dto != null && dto.getCondensingPower() == null) {
                            dto.setCondensingPower(condensingPower);
                        }
                    });
                }
            }
            try (Workbook workbook = new XSSFWorkbook();
                 ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {

                Sheet sheet = workbook.createSheet("Heat Rate");
                 CellStyle headerStyle = createHeaderStyle(workbook);
                CellStyle dataStyle = createDataStyle(workbook);
                CellStyle remarksStyle = createRemarksStyle(workbook);
                List<String> headerList = new java.util.ArrayList<>(java.util.Arrays.asList(
                    "Equipment Type", "CPP Utility", "STG Load (MW)", "OEM HR",
                    "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)",
                    "Final HR"
                ));
                if (isHmd) {
                    headerList.add("Net sp. stm cond. power");
                }
                headerList.addAll(java.util.Arrays.asList(
                    "Remark", "Selected Heat Rate", "Id"
                ));

                if (isAfterSave) {
                    headerList.add("Status");
                    headerList.add("Error Description");
                }

                int remarkCol = isHmd ? 8 : 7;
                int hiddenStartCol = remarkCol + 1;

                int rowNum = 0;
                Row headerRow = sheet.createRow(rowNum++);
                for (int i = 0; i < headerList.size(); i++) {
                    Cell cell = headerRow.createCell(i);
                    cell.setCellValue(headerList.get(i));
                    cell.setCellStyle(headerStyle);
                }
                sheet.setColumnHidden(hiddenStartCol, true);
                sheet.setColumnHidden(hiddenStartCol + 1, true);
                for (STGHeatRateDTO dto : dtoList) {
                    Row row = sheet.createRow(rowNum++);
                    int colNum = 0;

                    row.createCell(colNum++).setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
                    row.createCell(colNum++).setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                    row.createCell(colNum++).setCellValue(dto.getStgLoad() != null ? dto.getStgLoad() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getPreviousYearHeatRate() != null ? dto.getPreviousYearHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getProposedHeatRate() != null ? dto.getProposedHeatRate() : 0.0);
                    row.createCell(colNum++).setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);

                    if (isHmd) {
                        row.createCell(colNum++).setCellValue(dto.getCondensingPower() != null ? dto.getCondensingPower() : 0.0);
                    }

                    Cell remarkCell = row.createCell(colNum++);
                    remarkCell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                    remarkCell.setCellStyle(remarksStyle);

                    row.createCell(colNum++).setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
                    row.createCell(colNum++).setCellValue(dto.getId() != null ? dto.getId() : "");

                    if (isAfterSave) {
                        row.createCell(colNum++).setCellValue(dto.getSaveStatus() != null ? dto.getSaveStatus() : "");
                        row.createCell(colNum++).setCellValue(dto.getErrDescription() != null ? dto.getErrDescription() : "");
                    }

                    for (int c = 0; c < colNum; c++) {
                        if (c != remarkCol) {
                            row.getCell(c).setCellStyle(dataStyle);
                        }
                    }
                }


                for (int i = 0; i < headerList.size(); i++) {
                    if (i == remarkCol) {
                        sheet.setColumnWidth(i, 8000);
                        continue;
                    }
                    if (i >= hiddenStartCol && i <= hiddenStartCol + 1) {
                        continue;
                    }
                    sheet.autoSizeColumn(i);
                    applyHeaderMinWidth(sheet, i, headerList.get(i));
                }

                workbook.write(outputStream);
                return outputStream.toByteArray();
            }
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportGTHeatRateExcelData error: {}", e.getMessage(), e);
        }
        return null;
    }

    private PowerGenerationAssetDto convertToDto(PowerGenerationAsset entity) {
        PowerGenerationAssetDto dto = new PowerGenerationAssetDto();

        dto.setAssetId(entity.getAssetId() != null ? entity.getAssetId() : null);
        dto.setAssetName(entity.getAssetName() != null ? entity.getAssetName() : null);
        dto.setCppPlantFkId(entity.getCppPlantFkId() != null ? entity.getCppPlantFkId() : null);
        dto.setPlantCode(entity.getPlantCode() != null ? entity.getPlantCode() : null);
        dto.setAssetType(entity.getAssetType() != null ? entity.getAssetType() : null);
        dto.setRemarks(entity.getRemarks() != null ? entity.getRemarks() : null);
        dto.setDisplayName(entity.getDisplayName() != null ? entity.getDisplayName() : null);
        dto.setUtilityGenerationFkId(entity.getUtilityGenerationFkId() != null ? entity.getUtilityGenerationFkId() : null);
        dto.setUtilityDistributedFkId(entity.getUtilityDistributedFkId() != null ? entity.getUtilityDistributedFkId() : null);
        dto.setCompatibleFuel(entity.getCompatibleFuel() != null ? entity.getCompatibleFuel() : null);

        return dto;
    }
    
    private CppSteamGenerationAssetDto convertToCppSteamGenerationAssetDto(CppSteamGenerationAsset entity) {
        if (entity == null) {
            return null;
        }

        CppSteamGenerationAssetDto dto = new CppSteamGenerationAssetDto();

        dto.setAssetId(entity.getAssetId() != null ? entity.getAssetId().toString() : null);
        dto.setCppPlantFkId(entity.getCppPlantFkId() != null ? entity.getCppPlantFkId().toString() : null);
        dto.setUtilityGenerationFkId(entity.getUtilityGenerationFkId() != null ? entity.getUtilityGenerationFkId().toString() : null);
        dto.setUtilityDistributedFkId(entity.getUtilityDistributedFkId() != null ? entity.getUtilityDistributedFkId().toString() : null);
        dto.setLinkedPowerAssetFkId(entity.getLinkedPowerAssetFkId() != null ? entity.getLinkedPowerAssetFkId().toString() : null);
        dto.setCreatedDate(entity.getCreatedDate());
        dto.setUpdatedDate(entity.getUpdatedDate());
        dto.setAssetName(entity.getAssetName());
        dto.setAssetType(entity.getAssetType());
        dto.setPlantCode(entity.getPlantCode());
        dto.setRemarks(entity.getRemarks());
        dto.setDisplayName(entity.getDisplayName());
        dto.setSteamType(entity.getSteamType());
        dto.setCompatibleFuel(entity.getCompatibleFuel());
        dto.setIsVisible(entity.getIsVisible());
        dto.setIsEditable(entity.getIsEditable());

        return dto;
    }
    
    @Override
    public AOPMessageVM getHRSGAssetDropdown(List<UUID> plantIds) {
        logger.info("[JMDHeatRate] getHRSGAssetDropdown - plantIds: {}", plantIds);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            String assetType = "HRSG";
            List<Object[]> result = new ArrayList<>();
            for (UUID plantId : plantIds) {
                result.addAll(heatRateRepository.findHRSGAssetNamesByCppIdAndAssetType(plantId, assetType).stream()
                        .map(projection -> new Object[]{projection.getAssetId(), projection.getAssetName()})
                        .toList());
            }
            logger.info("[JMDHeatRate] getHRSGAssetDropdown - found {} assets", result.size());
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getHRSGAssetDropdown error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch HRSG asset dropdown: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    // ============================================================
    // GT HEAT RATE
    // ============================================================

    @Override
    public AOPMessageVM getGTHeatRate(String assetId, String aopYear, String startDate, String endDate) {
        logger.info("[JMDHeatRate] getGTHeatRate - assetId: {}, aopYear: {}, startDate: {}, endDate: {}", assetId, aopYear, startDate, endDate);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<HeatRateDTO> result;
            if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
                result = getGTHeatRateWithProposed(assetId, aopYear, startDate, endDate);
            } else {
                result = getGTHeatRateByAssetId(assetId, aopYear);
            }
            logger.info("[JMDHeatRate] getGTHeatRate - returning {} records", result.size());
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getGTHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch GT heat rate: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    private List<HeatRateDTO> getGTHeatRateByAssetId(String assetId, String financialYear) {
        String previousFinancialYear = calculatePreviousFinancialYear(financialYear);
        UUID assetUUID = UUID.fromString(assetId);
        List<HeatRateProjection> projections = heatRateRepository.findGtHeatRateByAssetId(assetUUID, financialYear, previousFinancialYear);
        return projections.stream()
                .map(projection -> {
                    HeatRateDTO dto = new HeatRateDTO();
                    dto.setId(projection.getId());
                    dto.setEquipType(projection.getEquipType());
                    dto.setCppUtility(projection.getCPPUtility());
                    dto.setGtLoad(projection.getGTLoad());
                    dto.setHeatRate(projection.getHeatRate());
                    dto.setFreeSteamFactor(projection.getFreeSteamFactor());
                    dto.setRemarks(projection.getRemarks());
                    dto.setPreviousYearHeatRate(projection.getPreviousYearHeatRate());
                    dto.setFinalHeatRate(projection.getFinalHeatRate());
                    dto.setOemHeatRate(projection.getOemHeatRate());
                    dto.setSelectedHeatRate(projection.getSelectedHeatRate());
                    return dto;
                })
                .toList();
    }

    private List<HeatRateDTO> getGTHeatRateWithProposed(String assetId, String financialYear, String startDate, String endDate) {
        List<HeatRateDTO> heatRateDTOs = getGTHeatRateByAssetId(assetId, financialYear);
        if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
            UUID assetUUID = UUID.fromString(assetId);
            Map<Double, Double> proposedHeatRateMap = calculateProposedGTHeatRates(assetUUID, startDate, endDate);
            for (HeatRateDTO dto : heatRateDTOs) {
                Double proposedHeatRate = proposedHeatRateMap.get(dto.getGtLoad());
                if (proposedHeatRate != null) {
                    dto.setProposedHeatRate(proposedHeatRate);
                }
            }
        }
        return heatRateDTOs;
    }

    private Map<Double, Double> calculateProposedGTHeatRates(UUID assetId, String startDate, String endDate) {
        String assetName = null;
        try {
            assetName = jdbcTemplate.queryForObject(
                    "SELECT displayName FROM PowerGenerationAssets WITH(NOLOCK) WHERE AssetId = ?",
                    String.class, assetId);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error retrieving asset name for assetId {}: {}", assetId, e.getMessage());
        }
        if (assetName == null || assetName.trim().isEmpty()) {
            return new HashMap<>();
        }
        String sql = "EXEC CPP_CalculateGTHeatRate_ByDateRange @StartDate = ?, @EndDate = ?, @AssetName = ?";
        Map<Double, Double> proposedHeatRateMap = new HashMap<>();
        try {
            jdbcTemplate.query(sql,
                    (rs) -> {
                        Double gtLoad = rs.getDouble("GTLoad");
                        Double heatRate = rs.getDouble("HeatRate");
                        proposedHeatRateMap.put(gtLoad, heatRate);
                    },
                    startDate, endDate, assetName);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error calling GT stored procedure: {}", e.getMessage(), e);
        }
        return proposedHeatRateMap;
    }

    @Override
    @Transactional
    public AOPMessageVM updateGTHeatRate(List<HeatRateDTO> heatRateDTOs, String aopYear) {
        logger.info("[JMDHeatRate] updateGTHeatRate - {} records, aopYear: {}", heatRateDTOs != null ? heatRateDTOs.size() : 0, aopYear);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<Object[]> updates = new ArrayList<>();
            for (HeatRateDTO dto : heatRateDTOs) {
                String selectedHeatRate = dto.getSelectedHeatRate();
                if (selectedHeatRate != null && !selectedHeatRate.trim().isEmpty()) {
                    if (!SelectedHeatRateType.isValid(selectedHeatRate)) {
                        throw new IllegalArgumentException(
                                String.format("Invalid selectedHeatRate value: '%s'. Must be one of: OEM, PREVIOUS_YEAR, PROPOSED, OTHER", selectedHeatRate));
                    }
                } else {
                    selectedHeatRate = SelectedHeatRateType.PROPOSED.getValue();
                    dto.setSelectedHeatRate(selectedHeatRate);
                }
                updates.add(new Object[]{
                        dto.getGtLoad(),
                        dto.getFreeSteamFactor(),
                        dto.getFinalHeatRate(),
                        dto.getOemHeatRate(),
                        selectedHeatRate,
                        dto.getRemarks(),
                        dto.getId()
                });
            }
            if (!updates.isEmpty()) {
                String sql = "update CPP_GTHeatRate set GTLoad = ?, FreeSteamFactor = ?, FinalHeatRate = ?, OEMHeatRate = ?, SelectedHeatRate = ?, Remarks = ?, UpdatedDate = GETDATE() WHERE Id = ?";
                jdbcTemplate.batchUpdate(sql, updates);
            }
            vm.setCode(200);
            vm.setMessage("GT heat rate updated successfully. " + updates.size() + " records updated.");
            vm.setData(null);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] updateGTHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update GT heat rate: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    // ============================================================
    // HRSG HEAT RATE
    // ============================================================

    @Override
    public AOPMessageVM getHRSGHeatRate(String assetId, String aopYear, String startDate, String endDate) {
        logger.info("[JMDHeatRate] getHRSGHeatRate - assetId: {}, aopYear: {}, startDate: {}, endDate: {}", assetId, aopYear, startDate, endDate);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO> result;
            if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
                result = getHRSGHeatRateWithProposed(assetId, aopYear, startDate, endDate);
            } else {
                result = getHRSGHeatRateByAssetId(assetId, aopYear);
            }
            logger.info("[JMDHeatRate] getHRSGHeatRate - returning {} records", result.size());
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getHRSGHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch HRSG heat rate: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    private List<com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO> getHRSGHeatRateByAssetId(String assetId, String financialYear) {
        String previousFinancialYear = calculatePreviousFinancialYear(financialYear);
        UUID assetUUID = UUID.fromString(assetId);
        List<HRSGHeatRateProjection> projections = heatRateRepository.findHrsgHeatRateByAssetId(assetUUID, financialYear, previousFinancialYear);
        return projections.stream()
                .map(projection -> {
                    com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO dto = new com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO();
                    dto.setId(projection.getId());
                    dto.setEquipType(projection.getEquipType());
                    dto.setCppUtility(projection.getCPPUtility());
                    dto.setHrsgLoad(projection.getHRSGLoad());
                    dto.setHeatRate(projection.getHeatRate());
                    dto.setRemarks(projection.getRemarks());
                    dto.setPreviousYearHeatRate(projection.getPreviousYearHeatRate());
                    dto.setFinalHeatRate(projection.getFinalHeatRate());
                    dto.setOemHeatRate(projection.getOEMHeatRate());
                    dto.setSelectedHeatRate(projection.getSelectedHeatRate());
                    return dto;
                })
                .toList();
    }

    private List<com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO> getHRSGHeatRateWithProposed(String assetId, String financialYear, String startDate, String endDate) {
        List<com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO> dtos = getHRSGHeatRateByAssetId(assetId, financialYear);
        if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
            UUID assetUUID = UUID.fromString(assetId);
            Map<Double, Double> proposedHeatRateMap = calculateProposedHRSGHeatRates(assetUUID, startDate, endDate);
            for (com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO dto : dtos) {
                Double proposedHeatRate = proposedHeatRateMap.get(dto.getHrsgLoad());
                if (proposedHeatRate != null) {
                    dto.setProposedHeatRate(proposedHeatRate);
                }
            }
        }
        return dtos;
    }

    private Map<Double, Double> calculateProposedHRSGHeatRates(UUID assetId, String startDate, String endDate) {
        String assetName = null;
        try {
            assetName = jdbcTemplate.queryForObject(
                    "SELECT TOP 1 AssetName FROM CPP_HRSGHeatRate WITH(NOLOCK) WHERE Asset_FK_Id = ?",
                    String.class, assetId);
        } catch (Exception e) {
            try {
                assetName = jdbcTemplate.queryForObject(
                        "SELECT AssetName FROM SteamGenerationAssets WITH(NOLOCK) WHERE AssetId = ?",
                        String.class, assetId);
            } catch (Exception e2) {
                try {
                    assetName = jdbcTemplate.queryForObject(
                            "SELECT displayName FROM SteamGenerationAssets WITH(NOLOCK) WHERE AssetId = ?",
                            String.class, assetId);
                } catch (Exception e3) {
                    logger.error("[JMDHeatRate] Error retrieving HRSG asset name for assetId {}: {}", assetId, e3.getMessage());
                }
            }
        }
        if (assetName == null || assetName.trim().isEmpty()) {
            return new HashMap<>();
        }
        String spAssetName = assetName.replace("HRSG", "HRSG-");
        String sql = "EXEC CPP_CalculateHRSGHeatRate_ByDateRange @StartDate = ?, @EndDate = ?, @AssetName = ?";
        Map<Double, Double> proposedHeatRateMap = new HashMap<>();
        try {
            jdbcTemplate.query(sql,
                    (rs) -> {
                        Double hrsgLoad = rs.getDouble("HRSGLoad");
                        Double heatRate = rs.getDouble("HeatRate");
                        proposedHeatRateMap.put(hrsgLoad, heatRate);
                    },
                    startDate, endDate, spAssetName);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error calling HRSG stored procedure: {}", e.getMessage(), e);
        }
        return proposedHeatRateMap;
    }

    @Override
    @Transactional
    public AOPMessageVM updateHRSGHeatRate(List<com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO> hrsgHeatRateDTOs, String aopYear) {
        logger.info("[JMDHeatRate] updateHRSGHeatRate - {} records, aopYear: {}", hrsgHeatRateDTOs != null ? hrsgHeatRateDTOs.size() : 0, aopYear);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<Object[]> updates = new ArrayList<>();
            for (com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO dto : hrsgHeatRateDTOs) {
                String selectedHeatRate = dto.getSelectedHeatRate();
                if (selectedHeatRate != null && !selectedHeatRate.trim().isEmpty()) {
                    if (!SelectedHeatRateType.isValid(selectedHeatRate)) {
                        throw new IllegalArgumentException(
                                String.format("Invalid selectedHeatRate value: '%s'. Must be one of: OEM, PREVIOUS_YEAR, PROPOSED, OTHER", selectedHeatRate));
                    }
                } else {
                    selectedHeatRate = SelectedHeatRateType.PROPOSED.getValue();
                    dto.setSelectedHeatRate(selectedHeatRate);
                }
                updates.add(new Object[]{
                        dto.getHrsgLoad(),
                        dto.getFinalHeatRate(),
                        dto.getOemHeatRate(),
                        selectedHeatRate,
                        dto.getRemarks(),
                        dto.getId()
                });
            }
            if (!updates.isEmpty()) {
                String sql = "UPDATE CPP_HRSGHeatRate SET HRSGLoad = ?, FinalHeatRate = ?, OEMHeatRate = ?, SelectedHeatRate = ?, Remarks = ?, UpdatedDate = GETDATE() WHERE Id = ?";
                jdbcTemplate.batchUpdate(sql, updates);
            }
            vm.setCode(200);
            vm.setMessage("HRSG heat rate updated successfully. " + updates.size() + " records updated.");
            vm.setData(null);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] updateHRSGHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update HRSG heat rate: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    // ============================================================
    // STG HEAT RATE
    // ============================================================

    @Override
    public AOPMessageVM getSTGHeatRate(String assetId, String aopYear, String startDate, String endDate, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] getSTGHeatRate - assetId: {}, aopYear: {}, startDate: {}, endDate: {}, plantIds: {}", assetId, aopYear, startDate, endDate, plantIds);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<STGHeatRateDTO> result = getSTGHeatRateInternal(assetId, aopYear, startDate, endDate, plantIds);
            if (result.isEmpty()) {
                // No rows for this asset/year — carry forward from the
                // previous financial year (idempotent per asset+load).
                ensureHeatRateCarryForward(plantIds, aopYear);
                result = getSTGHeatRateInternal(assetId, aopYear, startDate, endDate, plantIds);
            }
            // HMD-only: attach the constant CondensingPower from
            // CPP_CalculateSTGConsumptionPower to every row of this asset.
            applyCondensingPowerIfHmd(result, assetId, startDate, endDate, aopYear, plantIds);
            logger.info("[JMDHeatRate] getSTGHeatRate - returning {} records", result.size());
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getSTGHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch STG heat rate: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    private List<STGHeatRateDTO> getSTGHeatRateInternal(String assetId, String aopYear, String startDate, String endDate, List<UUID> plantIds) {
        if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
            return getSTGHeatRateWithProposed(assetId, aopYear, startDate, endDate, plantIds);
        }
        return getSTGHeatRateByAssetId(assetId, aopYear);
    }

    private List<STGHeatRateDTO> getSTGHeatRateByAssetId(String assetId, String financialYear) {
        String previousFinancialYear = calculatePreviousFinancialYear(financialYear);
        UUID assetUUID = UUID.fromString(assetId);
        List<STGHeatRateProjection> projections = heatRateRepository.findStgHeatRateByAssetId(assetUUID, financialYear, previousFinancialYear);
        return projections.stream()
                .map(projection -> {
                    STGHeatRateDTO dto = new STGHeatRateDTO();
                    dto.setId(projection.getId().toString());
                    dto.setEquipType(projection.getEquipType());
                    dto.setCppUtility(projection.getCPPUtility());
                    dto.setStgLoad(projection.getSTGLoad());
                    dto.setHeatRate(projection.getHeatRate());
                    dto.setRemarks(projection.getRemarks());
                    dto.setPreviousYearHeatRate(projection.getPreviousYearHeatRate());
                    dto.setFinalHeatRate(projection.getFinalHeatRate());
                    dto.setOemHeatRate(projection.getOEMHeatRate());
                    dto.setSelectedHeatRate(projection.getSelectedHeatRate());
                    return dto;
                })
                .toList();
    }

    private List<STGHeatRateDTO> getSTGHeatRateWithProposed(String assetId, String financialYear, String startDate, String endDate, List<UUID> plantIds) {
        List<STGHeatRateDTO> dtos = getSTGHeatRateByAssetId(assetId, financialYear);
        if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
            UUID assetUUID = UUID.fromString(assetId);
            Map<Double, Double> proposedHeatRateMap = calculateProposedSTGHeatRates(assetUUID, startDate, endDate, plantIds, financialYear);
            for (STGHeatRateDTO dto : dtos) {
                // Always set proposedHeatRate: use map value if available, else 0.0
                // This ensures the field is always present in the JSON response
                Double proposedHeatRate = proposedHeatRateMap.get(dto.getStgLoad());
                dto.setProposedHeatRate(proposedHeatRate != null ? proposedHeatRate : 0.0);
            }
        }
        return dtos;
    }

    private Map<Double, Double> calculateProposedSTGHeatRates(UUID assetId, String startDate, String endDate,
            List<UUID> plantIds, String aopYear) {
        String plantIdsStr = "";
        if (plantIds != null && !plantIds.isEmpty()) {
            plantIdsStr = plantIds.stream()
                    .map(UUID::toString)
                    .collect(java.util.stream.Collectors.joining(","));
        }
        // @FinancialYear is passed so the SP can look up CPPPowerAssetCapacity
        // to determine MinLoad, MaxLoad, and LoadInterval dynamically
        String sql = "EXEC CPP_CalculateCommonSTGHeatRate_ByDateRange " +
                     "@StartDate = ?, @EndDate = ?, @AssetId = ?, @PlantIds = ?, @FinancialYear = ?";
        Map<Double, Double> proposedHeatRateMap = new HashMap<>();
        try {
            jdbcTemplate.query(sql,
                    (rs) -> {
                        Double stgLoad = rs.getDouble("STGLoad");
                        Double heatRate = rs.getDouble("HeatRate");
                        if (!rs.wasNull()) {
                            proposedHeatRateMap.put(stgLoad, heatRate);
                        }
                    },
                    startDate, endDate, assetId.toString(), plantIdsStr, aopYear);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] Error calling STG stored procedure: {}", e.getMessage(), e);
        }
        return proposedHeatRateMap;
    }

    @Override
    @Transactional
    public AOPMessageVM updateSTGHeatRate(List<STGHeatRateDTO> stgHeatRateDTOs, String aopYear) {
        logger.info("[JMDHeatRate] updateSTGHeatRate - {} records, aopYear: {}", 
                stgHeatRateDTOs != null ? stgHeatRateDTOs.size() : 0, aopYear);
        
        AOPMessageVM vm = new AOPMessageVM();
        
        try {
            if (stgHeatRateDTOs == null || stgHeatRateDTOs.isEmpty()) {
                vm.setCode(400);
                vm.setMessage("Request body cannot be empty");
                return vm;
            }

            List<STGHeatRateDTO> failedList = new java.util.ArrayList<>();
            List<CppStgHeatRate> entitiesToSave = new java.util.ArrayList<>();

            for (STGHeatRateDTO dto : stgHeatRateDTOs) {
                if (dto == null) continue;

                if (dto.getSaveStatus() != null && dto.getSaveStatus().equalsIgnoreCase("Failed")) {
                    failedList.add(dto);
                    continue;
                }

                String selectedHeatRate = dto.getSelectedHeatRate();
                if (selectedHeatRate != null && !selectedHeatRate.trim().isEmpty()) {
                    if (!SelectedHeatRateType.isValid(selectedHeatRate)) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription(String.format("Invalid selectedHeatRate value: '%s'. Must be one of: OEM, PREVIOUS_YEAR, PROPOSED, OTHER", selectedHeatRate));
                        failedList.add(dto);
                        continue;
                    }
                } else {
                    selectedHeatRate = SelectedHeatRateType.PROPOSED.getValue();
                    dto.setSelectedHeatRate(selectedHeatRate);
                }

                CppStgHeatRate entity = null;
                if (dto.getId() != null && !dto.getId().toString().trim().isEmpty()) {
                    try {
                        entity = cppStgHeatRateRepository.findById(UUID.fromString(dto.getId())).orElse(null);
                    } catch (IllegalArgumentException e) {
                        logger.warn("[JMDHeatRate] Invalid UUID format provided: {}", dto.getId());
                    }
                }

                if (entity == null) {
                    logger.warn("[JMDHeatRate] Record with ID {} not found. Skipping update.", dto.getId());
                    dto.setSaveStatus("Failed");
                    dto.setErrDescription("Record ID not found in database");
                    failedList.add(dto);
                    continue;
                }

                boolean isValueChanged = false;
                if (isDoubleChanged(entity.getStgLoad(), dto.getStgLoad())) isValueChanged = true;
                if (isDoubleChanged(entity.getOemHeatRate(), dto.getOemHeatRate())) isValueChanged = true;
                if (isDoubleChanged(entity.getFinalHeatRate(), dto.getFinalHeatRate())) isValueChanged = true;

                String dbSelected = entity.getSelectedHeatRate() != null ? entity.getSelectedHeatRate().trim() : "";
                String incomingSelectedHR = dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate().trim() : "";
                if (!dbSelected.equalsIgnoreCase(incomingSelectedHR)) {
                    isValueChanged = true;
                }

                String incomingRemarks = dto.getRemarks() != null ? dto.getRemarks().trim() : "";
                if (isValueChanged) {
                    if (incomingRemarks.isEmpty()) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks are mandatory when data values are updated");
                        failedList.add(dto);
                        continue;
                    }
                    
                    String dbRemarks = entity.getRemarks() != null ? entity.getRemarks().trim() : "";
                    if (incomingRemarks.equalsIgnoreCase(dbRemarks)) {
                        dto.setSaveStatus("Failed");
                        dto.setErrDescription("Remarks must be updated because data values changed");
                        failedList.add(dto);
                        continue;
                    }
                }

                entity.setStgLoad(dto.getStgLoad());
                entity.setFinalHeatRate(dto.getFinalHeatRate());
                entity.setOemHeatRate(dto.getOemHeatRate());
                entity.setSelectedHeatRate(selectedHeatRate);
                entity.setRemarks(dto.getRemarks());
                entity.setUpdatedDate(new java.util.Date()); 

                entitiesToSave.add(entity);
            }

            if (!entitiesToSave.isEmpty()) {
                List<CppStgHeatRate> savedEntities = cppStgHeatRateRepository.saveAll(entitiesToSave);
                logger.info("[JMDHeatRate] updateSTGHeatRate - successfully updated {} records", savedEntities.size());
                
                if (!failedList.isEmpty()) {
                    vm.setCode(400);
                    vm.setMessage("Partial data saved with validation exceptions");
                } else {
                    vm.setCode(200);
                    vm.setMessage("STG heat rate updated successfully. " + savedEntities.size() + " records updated.");
                }
                vm.setData(failedList);
            } else {
                vm.setCode(400);
                vm.setMessage("No valid records met conditions to update");
                vm.setData(failedList);
            }

        } catch (Exception e) {
            logger.error("[JMDHeatRate] updateSTGHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update STG heat rate: " + e.getMessage());
            vm.setData(null);
        }
        
        return vm;
    }
    
    // ============================================================
    // STG EXTRACTION LOOKUP
    // ============================================================

    @Override
    public AOPMessageVM getSTGExtractionLookup() {
        logger.info("[JMDHeatRate] getSTGExtractionLookup");
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<STGExtractionLookupDTO> result = stgExtractionLookupRepository.findAllByOrderByLoadMWAsc().stream()
                    .map(this::mapToSTGExtractionDTO)
                    .toList();
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getSTGExtractionLookup error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch STG extraction lookup: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    @Transactional
    public AOPMessageVM updateSTGExtraction(List<STGExtractionLookupDTO> stgExtractionLookupDTOs, String aopYear) {
        logger.info("[JMDHeatRate] updateSTGExtraction - {} records", stgExtractionLookupDTOs != null ? stgExtractionLookupDTOs.size() : 0);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<Object[]> updates = new ArrayList<>();
            for (STGExtractionLookupDTO dto : stgExtractionLookupDTOs) {
                updates.add(new Object[]{
                        dto.getLoadMW(), dto.getSvhInletTPH(), dto.getSmBleedFlowTPH(),
                        dto.getSlExtFlowTPH(), dto.getCondensingLoadM3Hr(), dto.getHeatRateKcalKWH(),
                        dto.getRemarks(), dto.getId()
                });
            }
            if (!updates.isEmpty()) {
                String sql = "update STGExtractionLookup set LoadMW = ?, SVHInletTPH = ?, SMBleedFlowTPH = ?, SLExtFlowTPH = ?, CondensingLoadM3Hr = ?, HeatRateKcalKWH = ?, Remarks = ? where Id = ?";
                jdbcTemplate.batchUpdate(sql, updates);
            }
            vm.setCode(200);
            vm.setMessage("STG extraction lookup updated successfully. " + updates.size() + " records updated.");
            vm.setData(null);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] updateSTGExtraction error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update STG extraction lookup: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    private STGExtractionLookupDTO mapToSTGExtractionDTO(STGExtractionLookup entity) {
        return STGExtractionLookupDTO.builder()
                .id(entity.getId())
                .loadMW(entity.getLoadMW())
                .svhInletTPH(entity.getSvhInletTPH())
                .smBleedFlowTPH(entity.getSmBleedFlowTPH())
                .slExtFlowTPH(entity.getSlExtFlowTPH())
                .condensingLoadM3Hr(entity.getCondensingLoadM3Hr())
                .heatRateKcalKWH(entity.getHeatRateKcalKWH())
                .remarks(entity.getRemarks())
                .build();
    }

    // ============================================================
    // HRSG HEAT RATE LOOKUP
    // ============================================================

    @Override
    public AOPMessageVM getHRSGHeatRateLookup() {
        logger.info("[JMDHeatRate] getHRSGHeatRateLookup");
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<HRSGHeatRateLookupDTO> result = hrsgHeatRateLookupRepository.findAllByOrderByHrsgLoadAsc().stream()
                    .map(this::mapToHRSGHeatRateDTO)
                    .toList();
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getHRSGHeatRateLookup error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch HRSG heat rate lookup: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    public AOPMessageVM getHRSGHeatRateByEquipmentName(String equipmentName) {
        logger.info("[JMDHeatRate] getHRSGHeatRateByEquipmentName - equipmentName: {}", equipmentName);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<HRSGHeatRateLookupDTO> result = hrsgHeatRateLookupRepository.findByEquipmentNameOrderByHrsgLoadAsc(equipmentName).stream()
                    .map(this::mapToHRSGHeatRateDTO)
                    .toList();
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getHRSGHeatRateByEquipmentName error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch HRSG heat rate by equipment name: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    public AOPMessageVM getHRSGHeatRateByCppUtility(String cppUtility) {
        logger.info("[JMDHeatRate] getHRSGHeatRateByCppUtility - cppUtility: {}", cppUtility);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<HRSGHeatRateLookupDTO> result = hrsgHeatRateLookupRepository.findByCppUtilityOrderByHrsgLoadAsc(cppUtility).stream()
                    .map(this::mapToHRSGHeatRateDTO)
                    .toList();
            vm.setCode(200);
            vm.setMessage("Success");
            vm.setData(result);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] getHRSGHeatRateByCppUtility error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to fetch HRSG heat rate by cpp utility: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    @Transactional
    public AOPMessageVM updateHRSGHeatRateLookup(List<HRSGHeatRateLookupDTO> hrsgHeatRateLookupDTOs, String aopYear) {
        logger.info("[JMDHeatRate] updateHRSGHeatRateLookup - {} records", hrsgHeatRateLookupDTOs != null ? hrsgHeatRateLookupDTOs.size() : 0);
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<Object[]> updates = new ArrayList<>();
            for (HRSGHeatRateLookupDTO dto : hrsgHeatRateLookupDTOs) {
                updates.add(new Object[]{dto.getHrsgLoad(), dto.getHeatRate(), dto.getRemarks(), dto.getId()});
            }
            if (!updates.isEmpty()) {
                String sql = "update HRSGHeatRateLookup set HRSGLoad = ?, HeatRate = ?, Remarks = ? where Id = ?";
                jdbcTemplate.batchUpdate(sql, updates);
            }
            vm.setCode(200);
            vm.setMessage("HRSG heat rate lookup updated successfully. " + updates.size() + " records updated.");
            vm.setData(null);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] updateHRSGHeatRateLookup error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to update HRSG heat rate lookup: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    private HRSGHeatRateLookupDTO mapToHRSGHeatRateDTO(HRSGHeatRateLookup entity) {
        return HRSGHeatRateLookupDTO.builder()
                .id(entity.getId())
                .equipmentName(entity.getEquipmentName())
                .cppUtility(entity.getCppUtility())
                .hrsgLoad(entity.getHrsgLoad())
                .heatRate(entity.getHeatRate())
                .remarks(entity.getRemarks())
                .build();
    }

    // ============================================================
    // EXPORT METHODS
    // ============================================================

    @Override
    public byte[] exportGTHeatRate(String assetId, String aopYear, String startDate, String endDate) {
        logger.info("[JMDHeatRate] exportGTHeatRate - assetId: {}, aopYear: {}", assetId, aopYear);
        try {
            List<HeatRateDTO> data;
            if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
                data = getGTHeatRateWithProposed(assetId, aopYear, startDate, endDate);
            } else {
                data = getGTHeatRateByAssetId(assetId, aopYear);
            }
            return generateGTHeatRateExcel(data);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportGTHeatRate error: {}", e.getMessage(), e);
            return null;
        }
    }

    private byte[] generateGTHeatRateExcel(List<HeatRateDTO> data) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Heat Rate");
        CellStyle headerStyle = createHeaderStyle(workbook);
        CellStyle dataStyle = createDataStyle(workbook);
        CellStyle remarksStyle = createRemarksStyle(workbook);

        int rowNum = 0;
        Row headerRow = sheet.createRow(rowNum++);
        String[] headers = {"Equipment Type", "CPP Utility", "GT Load", "OEM HR", "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)", "Final HR", "Free Steam Factor", "Remark", "Selected Heat Rate", "Id"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
        sheet.setColumnHidden(9, true);
        sheet.setColumnHidden(10, true);

        for (HeatRateDTO dto : data) {
            Row row = sheet.createRow(rowNum++);
            int colNum = 0;
            Cell cell = row.createCell(colNum++);
            cell.setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getGtLoad() != null ? dto.getGtLoad() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getPreviousYearHeatRate() != null ? dto.getPreviousYearHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getProposedHeatRate() != null ? dto.getProposedHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getFreeSteamFactor() != null ? dto.getFreeSteamFactor() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
            cell.setCellStyle(remarksStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getId() != null ? dto.getId().toString() : "");
            cell.setCellStyle(dataStyle);
        }
        for (int i = 0; i < headers.length; i++) {
            if (i == 8) {
                sheet.setColumnWidth(i, 8000);
                continue;
            }
            sheet.autoSizeColumn(i);
            applyHeaderMinWidth(sheet, i, headers[i]);
        }
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();
        return outputStream.toByteArray();
    }

    @Override
    public byte[] exportSTGHeatRate(String assetId, String aopYear, String startDate, String endDate, List<UUID> plantIds) {
        logger.info("[JMDHeatRate] exportSTGHeatRate - assetId: {}, aopYear: {}, plantIds: {}", assetId, aopYear, plantIds);
        try {
            List<STGHeatRateDTO> data;
            if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
                data = getSTGHeatRateWithProposed(assetId, aopYear, startDate, endDate, plantIds);
            } else {
                data = getSTGHeatRateByAssetId(assetId, aopYear);
            }
            return generateSTGHeatRateExcel(data);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportSTGHeatRate error: {}", e.getMessage(), e);
            return null;
        }
    }

    private byte[] generateSTGHeatRateExcel(List<STGHeatRateDTO> data) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("STG Heat Rate");
        CellStyle headerStyle = createHeaderStyle(workbook);
        CellStyle dataStyle = createDataStyle(workbook);
        CellStyle remarksStyle = createRemarksStyle(workbook);

        int rowNum = 0;
        Row headerRow = sheet.createRow(rowNum++);
        String[] headers = {"Equipment Type", "CPP Utility", "STG Load", "OEM HR", "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)", "Final HR", "Remark", "Selected Heat Rate", "Id"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
        sheet.setColumnHidden(8, true);
        sheet.setColumnHidden(9, true);

        for (STGHeatRateDTO dto : data) {
            Row row = sheet.createRow(rowNum++);
            int colNum = 0;
            Cell cell = row.createCell(colNum++);
            cell.setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getStgLoad() != null ? dto.getStgLoad() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getPreviousYearHeatRate() != null ? dto.getPreviousYearHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getProposedHeatRate() != null ? dto.getProposedHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
            cell.setCellStyle(remarksStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getId() != null ? dto.getId().toString() : "");
            cell.setCellStyle(dataStyle);
        }
        for (int i = 0; i < headers.length; i++) {
            if (i == 7) {
                sheet.setColumnWidth(i, 8000);
                continue;
            }
            sheet.autoSizeColumn(i);
            applyHeaderMinWidth(sheet, i, headers[i]);
        }
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();
        return outputStream.toByteArray();
    }

    @Override
    public byte[] exportHRSGHeatRate(String assetId, String aopYear, String startDate, String endDate) {
        logger.info("[JMDHeatRate] exportHRSGHeatRate - assetId: {}, aopYear: {}", assetId, aopYear);
        try {
            List<com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO> data;
            if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
                data = getHRSGHeatRateWithProposed(assetId, aopYear, startDate, endDate);
            } else {
                data = getHRSGHeatRateByAssetId(assetId, aopYear);
            }
            return generateHRSGHeatRateExcel(data);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportHRSGHeatRate error: {}", e.getMessage(), e);
            return null;
        }
    }

    private byte[] generateHRSGHeatRateExcel(List<com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO> data) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("HRSG Heat Rate");
        CellStyle headerStyle = createHeaderStyle(workbook);
        CellStyle dataStyle = createDataStyle(workbook);
        CellStyle remarksStyle = createRemarksStyle(workbook);

        int rowNum = 0;
        Row headerRow = sheet.createRow(rowNum++);
        String[] headers = {"Equipment Type", "CPP Utility", "HRSG Load", "OEM HR", "PREVIOUS YEAR BUDGET HR", "PROPOSED HR (Based On Actual Data)", "Final HR", "Remark", "Selected Heat Rate", "Id"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
        sheet.setColumnHidden(8, true);
        sheet.setColumnHidden(9, true);

        for (com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO dto : data) {
            Row row = sheet.createRow(rowNum++);
            int colNum = 0;
            Cell cell = row.createCell(colNum++);
            cell.setCellValue(dto.getEquipType() != null ? dto.getEquipType() : "");
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getHrsgLoad() != null ? dto.getHrsgLoad() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getOemHeatRate() != null ? dto.getOemHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getPreviousYearHeatRate() != null ? dto.getPreviousYearHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getProposedHeatRate() != null ? dto.getProposedHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getFinalHeatRate() != null ? dto.getFinalHeatRate() : 0.0);
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
            cell.setCellStyle(remarksStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getSelectedHeatRate() != null ? dto.getSelectedHeatRate() : "");
            cell.setCellStyle(dataStyle);
            cell = row.createCell(colNum++);
            cell.setCellValue(dto.getId() != null ? dto.getId().toString() : "");
            cell.setCellStyle(dataStyle);
        }
        for (int i = 0; i < headers.length; i++) {
            if (i == 7) {
                sheet.setColumnWidth(i, 8000);
                continue;
            }
            sheet.autoSizeColumn(i);
            applyHeaderMinWidth(sheet, i, headers[i]);
        }
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        workbook.write(outputStream);
        workbook.close();
        return outputStream.toByteArray();
    }

    @Override
    public byte[] exportHRSGHeatRateLookup() {
        logger.info("[JMDHeatRate] exportHRSGHeatRateLookup");
        try {
            List<HRSGHeatRateLookupDTO> data = hrsgHeatRateLookupRepository.findAllByOrderByHrsgLoadAsc().stream()
                    .map(this::mapToHRSGHeatRateDTO)
                    .toList();
            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("HRSG Heat Rate Lookup");
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle dataStyle = createDataStyle(workbook);
            CellStyle remarksStyle = createRemarksStyle(workbook);

            int rowNum = 0;
            Row headerRow = sheet.createRow(rowNum++);
            String[] headers = {"Equipment Type", "CPP Utility", "HRSG Load", "Heat Rate", "Remarks", "Id"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }
            sheet.setColumnHidden(5, true);

            for (HRSGHeatRateLookupDTO dto : data) {
                Row row = sheet.createRow(rowNum++);
                int colNum = 0;
                Cell cell = row.createCell(colNum++);
                cell.setCellValue(dto.getEquipmentName() != null ? dto.getEquipmentName() : "");
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getCppUtility() != null ? dto.getCppUtility() : "");
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getHrsgLoad() != null ? dto.getHrsgLoad().doubleValue() : 0.0);
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getHeatRate() != null ? dto.getHeatRate().doubleValue() : 0.0);
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                cell.setCellStyle(remarksStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getId() != null ? dto.getId().toString() : "");
                cell.setCellStyle(dataStyle);
            }
            for (int i = 0; i < headers.length; i++) {
                if (i == 4) {
                    sheet.setColumnWidth(i, 8000);
                    continue;
                }
                sheet.autoSizeColumn(i);
                applyHeaderMinWidth(sheet, i, headers[i]);
            }
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            workbook.write(outputStream);
            workbook.close();
            return outputStream.toByteArray();
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportHRSGHeatRateLookup error: {}", e.getMessage(), e);
            return null;
        }
    }

    @Override
    public byte[] exportSTGExtractionLookup() {
        logger.info("[JMDHeatRate] exportSTGExtractionLookup");
        try {
            List<STGExtractionLookupDTO> data = stgExtractionLookupRepository.findAllByOrderByLoadMWAsc().stream()
                    .map(this::mapToSTGExtractionDTO)
                    .toList();
            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("STG Extraction Lookup");
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle dataStyle = createDataStyle(workbook);
            CellStyle remarksStyle = createRemarksStyle(workbook);

            int rowNum = 0;
            Row headerRow = sheet.createRow(rowNum++);
            String[] headers = {"Load (MW)", "SVH Inlet (TPH)", "SM Bleed Flow (TPH)", "SL Ext Flow (TPH)",
                    "Condensing Load (M3/Hr)", "Heat Rate (Kcal/KWH)", "Remarks", "Id"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }
            sheet.setColumnHidden(7, true);

            for (STGExtractionLookupDTO dto : data) {
                Row row = sheet.createRow(rowNum++);
                int colNum = 0;
                Cell cell = row.createCell(colNum++);
                cell.setCellValue(dto.getLoadMW() != null ? dto.getLoadMW().doubleValue() : 0.0);
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getSvhInletTPH() != null ? dto.getSvhInletTPH().doubleValue() : 0.0);
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getSmBleedFlowTPH() != null ? dto.getSmBleedFlowTPH().doubleValue() : 0.0);
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getSlExtFlowTPH() != null ? dto.getSlExtFlowTPH().doubleValue() : 0.0);
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getCondensingLoadM3Hr() != null ? dto.getCondensingLoadM3Hr().doubleValue() : 0.0);
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getHeatRateKcalKWH() != null ? dto.getHeatRateKcalKWH().doubleValue() : 0.0);
                cell.setCellStyle(dataStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getRemarks() != null ? dto.getRemarks() : "");
                cell.setCellStyle(remarksStyle);
                cell = row.createCell(colNum++);
                cell.setCellValue(dto.getId() != null ? dto.getId().toString() : "");
                cell.setCellStyle(dataStyle);
            }
            for (int i = 0; i < headers.length; i++) {
                if (i == 6) {
                    sheet.setColumnWidth(i, 8000);
                    continue;
                }
                sheet.autoSizeColumn(i);
                applyHeaderMinWidth(sheet, i, headers[i]);
            }
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            workbook.write(outputStream);
            workbook.close();
            return outputStream.toByteArray();
        } catch (Exception e) {
            logger.error("[JMDHeatRate] exportSTGExtractionLookup error: {}", e.getMessage(), e);
            return null;
        }
    }

    // ============================================================
    // IMPORT METHODS
    // ============================================================

    @Override
    @Transactional
    public AOPMessageVM importGTHeatRate(MultipartFile file) {
        logger.info("[JMDHeatRate] importGTHeatRate - file: {}", file.getOriginalFilename());
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<HeatRateDTO> dtos = new ArrayList<>();
            try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
                Sheet sheet = workbook.getSheetAt(0);
                int totalRows = sheet.getLastRowNum();
                for (int i = 1; i <= totalRows; i++) {
                    Row row = sheet.getRow(i);
                    if (row == null) continue;
                    HeatRateDTO dto = new HeatRateDTO();
                    String idStr = getCellValueAsString(row, 10);
                    if (idStr != null && !idStr.isEmpty()) {
                        dto.setId(UUID.fromString(idStr));
                    }
                    dto.setEquipType(getCellValueAsString(row, 0));
                    dto.setCppUtility(getCellValueAsString(row, 1));
                    dto.setGtLoad(getCellValueAsDouble(row, 2));
                    dto.setOemHeatRate(getCellValueAsDouble(row, 3));
                    dto.setPreviousYearHeatRate(getCellValueAsDouble(row, 4));
                    dto.setFinalHeatRate(getCellValueAsDouble(row, 6));
                    dto.setFreeSteamFactor(getCellValueAsDouble(row, 7));
                    dto.setRemarks(getCellValueAsString(row, 8));
                    dto.setSelectedHeatRate(getCellValueAsString(row, 9));
                    dtos.add(dto);
                }
            }
            if (!dtos.isEmpty()) {
                updateGTHeatRate(dtos, null);
            }
            vm.setCode(200);
            vm.setMessage("GT heat rate imported successfully. " + dtos.size() + " records processed.");
            vm.setData(null);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] importGTHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to import GT heat rate: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    @Transactional
    public AOPMessageVM importSTGHeatRate(MultipartFile file) {
        logger.info("[JMDHeatRate] importSTGHeatRate - file: {}", file.getOriginalFilename());
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<STGHeatRateDTO> dtos = new ArrayList<>();
            try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
                Sheet sheet = workbook.getSheetAt(0);
                int totalRows = sheet.getLastRowNum();
                for (int i = 1; i <= totalRows; i++) {
                    Row row = sheet.getRow(i);
                    if (row == null) continue;
                    STGHeatRateDTO dto = new STGHeatRateDTO();
                    String idStr = getCellValueAsString(row, 9);
                    if (idStr != null && !idStr.isEmpty()) {
                        dto.setId(idStr);
                    }
                    dto.setEquipType(getCellValueAsString(row, 0));
                    dto.setCppUtility(getCellValueAsString(row, 1));
                    dto.setStgLoad(getCellValueAsDouble(row, 2));
                    dto.setOemHeatRate(getCellValueAsDouble(row, 3));
                    dto.setPreviousYearHeatRate(getCellValueAsDouble(row, 4));
                    dto.setFinalHeatRate(getCellValueAsDouble(row, 6));
                    dto.setRemarks(getCellValueAsString(row, 7));
                    dto.setSelectedHeatRate(getCellValueAsString(row, 8));
                    dtos.add(dto);
                }
            }
            if (!dtos.isEmpty()) {
                updateSTGHeatRate(dtos, null);
            }
            vm.setCode(200);
            vm.setMessage("STG heat rate imported successfully. " + dtos.size() + " records processed.");
            vm.setData(null);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] importSTGHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to import STG heat rate: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    @Transactional
    public AOPMessageVM importHRSGHeatRate(MultipartFile file) {
        logger.info("[JMDHeatRate] importHRSGHeatRate - file: {}", file.getOriginalFilename());
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO> dtos = new ArrayList<>();
            try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
                Sheet sheet = workbook.getSheetAt(0);
                int totalRows = sheet.getLastRowNum();
                for (int i = 1; i <= totalRows; i++) {
                    Row row = sheet.getRow(i);
                    if (row == null) continue;
                    com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO dto = new com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO();
                    String idStr = getCellValueAsString(row, 9);
                    if (idStr != null && !idStr.isEmpty()) {
                        dto.setId(UUID.fromString(idStr));
                    }
                    dto.setEquipType(getCellValueAsString(row, 0));
                    dto.setCppUtility(getCellValueAsString(row, 1));
                    dto.setHrsgLoad(getCellValueAsDouble(row, 2));
                    dto.setOemHeatRate(getCellValueAsDouble(row, 3));
                    dto.setPreviousYearHeatRate(getCellValueAsDouble(row, 4));
                    dto.setFinalHeatRate(getCellValueAsDouble(row, 6));
                    dto.setRemarks(getCellValueAsString(row, 7));
                    dto.setSelectedHeatRate(getCellValueAsString(row, 8));
                    dtos.add(dto);
                }
            }
            if (!dtos.isEmpty()) {
                updateHRSGHeatRate(dtos, null);
            }
            vm.setCode(200);
            vm.setMessage("HRSG heat rate imported successfully. " + dtos.size() + " records processed.");
            vm.setData(null);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] importHRSGHeatRate error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to import HRSG heat rate: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    @Transactional
    public AOPMessageVM importHRSGHeatRateLookup(MultipartFile file) {
        logger.info("[JMDHeatRate] importHRSGHeatRateLookup - file: {}", file.getOriginalFilename());
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<HRSGHeatRateLookupDTO> dtos = new ArrayList<>();
            try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
                Sheet sheet = workbook.getSheetAt(0);
                int totalRows = sheet.getLastRowNum();
                for (int i = 1; i <= totalRows; i++) {
                    Row row = sheet.getRow(i);
                    if (row == null) continue;
                    HRSGHeatRateLookupDTO dto = new HRSGHeatRateLookupDTO();
                    String idStr = getCellValueAsString(row, 5);
                    if (idStr != null && !idStr.isEmpty()) {
                        dto.setId(UUID.fromString(idStr));
                    }
                    dto.setEquipmentName(getCellValueAsString(row, 0));
                    dto.setCppUtility(getCellValueAsString(row, 1));
                    dto.setHrsgLoad(getCellValueAsBigDecimal(row, 2));
                    dto.setHeatRate(getCellValueAsBigDecimal(row, 3));
                    dto.setRemarks(getCellValueAsString(row, 4));
                    dtos.add(dto);
                }
            }
            if (!dtos.isEmpty()) {
                updateHRSGHeatRateLookup(dtos, null);
            }
            vm.setCode(200);
            vm.setMessage("HRSG heat rate lookup imported successfully. " + dtos.size() + " records processed.");
            vm.setData(null);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] importHRSGHeatRateLookup error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to import HRSG heat rate lookup: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    @Override
    @Transactional
    public AOPMessageVM importSTGExtractionLookup(MultipartFile file) {
        logger.info("[JMDHeatRate] importSTGExtractionLookup - file: {}", file.getOriginalFilename());
        AOPMessageVM vm = new AOPMessageVM();
        try {
            List<STGExtractionLookupDTO> dtos = new ArrayList<>();
            try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
                Sheet sheet = workbook.getSheetAt(0);
                int totalRows = sheet.getLastRowNum();
                for (int i = 1; i <= totalRows; i++) {
                    Row row = sheet.getRow(i);
                    if (row == null) continue;
                    STGExtractionLookupDTO dto = new STGExtractionLookupDTO();
                    String idStr = getCellValueAsString(row, 7);
                    if (idStr != null && !idStr.isEmpty()) {
                        dto.setId(UUID.fromString(idStr));
                    }
                    dto.setLoadMW(getCellValueAsBigDecimal(row, 0));
                    dto.setSvhInletTPH(getCellValueAsBigDecimal(row, 1));
                    dto.setSmBleedFlowTPH(getCellValueAsBigDecimal(row, 2));
                    dto.setSlExtFlowTPH(getCellValueAsBigDecimal(row, 3));
                    dto.setCondensingLoadM3Hr(getCellValueAsBigDecimal(row, 4));
                    dto.setHeatRateKcalKWH(getCellValueAsBigDecimal(row, 5));
                    dto.setRemarks(getCellValueAsString(row, 6));
                    dtos.add(dto);
                }
            }
            if (!dtos.isEmpty()) {
                updateSTGExtraction(dtos, null);
            }
            vm.setCode(200);
            vm.setMessage("STG extraction lookup imported successfully. " + dtos.size() + " records processed.");
            vm.setData(null);
        } catch (Exception e) {
            logger.error("[JMDHeatRate] importSTGExtractionLookup error: {}", e.getMessage(), e);
            vm.setCode(500);
            vm.setMessage("Failed to import STG extraction lookup: " + e.getMessage());
            vm.setData(null);
        }
        return vm;
    }

    // ============================================================
    // HELPER METHODS
    // ============================================================

    private String calculatePreviousFinancialYear(String financialYear) {
        if (financialYear == null || !financialYear.contains("-")) {
            throw new IllegalArgumentException("Invalid financial year format. Expected format: YYYY-YY");
        }
        String[] parts = financialYear.split("-");
        int startYear = Integer.parseInt(parts[0]);
        int endYear = Integer.parseInt(parts[1]);
        int prevStartYear = startYear - 1;
        int prevEndYear = endYear - 1;
        return prevStartYear + "-" + String.format("%02d", prevEndYear);
    }

    private String getCellValueAsString(Row row, int cellIndex) {
        if (row.getCell(cellIndex) == null) {
            return null;
        }
        try {
            DataFormatter formatter = new DataFormatter();
            String value = formatter.formatCellValue(row.getCell(cellIndex));
            return value != null && !value.trim().isEmpty() ? value.trim() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal getCellValueAsBigDecimal(Row row, int cellIndex) {
        if (row.getCell(cellIndex) == null) {
            return null;
        }
        try {
            switch (row.getCell(cellIndex).getCellType()) {
                case NUMERIC:
                    return BigDecimal.valueOf(row.getCell(cellIndex).getNumericCellValue());
                case STRING:
                    String strValue = row.getCell(cellIndex).getStringCellValue().trim();
                    if (strValue.isEmpty()) {
                        return null;
                    }
                    return new BigDecimal(strValue);
                default:
                    return null;
            }
        } catch (Exception e) {
            return null;
        }
    }

    private Double getCellValueAsDouble(Row row, int cellIndex) {
        if (row.getCell(cellIndex) == null) {
            return null;
        }
        try {
            switch (row.getCell(cellIndex).getCellType()) {
                case NUMERIC:
                    return row.getCell(cellIndex).getNumericCellValue();
                case STRING:
                    String strValue = row.getCell(cellIndex).getStringCellValue().trim();
                    if (strValue.isEmpty()) {
                        return null;
                    }
                    return Double.parseDouble(strValue);
                default:
                    return null;
            }
        } catch (Exception e) {
            return null;
        }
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

    private void applyHeaderMinWidth(Sheet sheet, int col, String headerText) {
        if (headerText == null || headerText.isBlank()) {
            return;
        }
        int headerWidth = Math.min(255 * 256, (headerText.length() + 2) * 256);
        if (sheet.getColumnWidth(col) < headerWidth) {
            sheet.setColumnWidth(col, headerWidth);
        }
    }
}
