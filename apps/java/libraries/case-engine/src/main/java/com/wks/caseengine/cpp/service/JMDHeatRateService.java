package com.wks.caseengine.cpp.service;

import com.wks.caseengine.cpp.dto.heatrate.CppAuxBoilerHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.CppCcppHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.CppGtHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.CppHrsgHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.CppSteamAssetHeatRateDto;
import com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateLookupDTO;
import com.wks.caseengine.cpp.dto.heatrate.HeatRateDTO;
import com.wks.caseengine.cpp.dto.heatrate.STGExtractionLookupDTO;
import com.wks.caseengine.cpp.dto.heatrate.STGHeatRateDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface JMDHeatRateService {

    // ========================================
    // DROPDOWN ENDPOINTS (multi-plant)
    // ========================================
    AOPMessageVM getGTAssetDropdown(List<UUID> plantIds,String assetType);
    
    AOPMessageVM getHRSGAssetDropdown(List<UUID> plantIds,String assetType);
    
    AOPMessageVM getGTHeatRateData(UUID assetId, String year,  String startDate,  String endDate,   List<UUID> plantIds);
    
    AOPMessageVM getHRSGHeatRateData(UUID assetId, String year,  String startDate,  String endDate,   List<UUID> plantIds);
    
    AOPMessageVM getAuxboilerHeatRateData(UUID assetId, String year,  String startDate,  String endDate,   List<UUID> plantIds);

    // Asset-level summary for HRSG + AUXBOILER (one row per asset)
    AOPMessageVM getSteamAssetHeatRateSummary(String year, List<UUID> plantIds);

    AOPMessageVM updateSteamAssetHeatRateSummary(List<CppSteamAssetHeatRateDto> dtoList, String year);

    byte[] exportSteamAssetHeatRateExcelData(String year, List<UUID> plantIds);

    AOPMessageVM importSteamAssetHeatRateExcel(String year, List<UUID> plantIds, MultipartFile file);
   
    AOPMessageVM getCcppHeatRateData(UUID assetId, String year,  String startDate,  String endDate,   List<UUID> plantIds);
    
    AOPMessageVM getHRSGAssetDropdown(List<UUID> plantIds);
    
    public AOPMessageVM saveGTHeatRateData(
             List<CppGtHeatRateDto> dtoList, 
             String year);
    
    public AOPMessageVM saveHRSGHeatRateData(
            List<CppHrsgHeatRateDto> dtoList, 
            String year);
    
    public AOPMessageVM updateAuxboilerHeatRate(
            List<CppAuxBoilerHeatRateDto> dtoList, 
            String year);
            
    AOPMessageVM updateCcppHeatRate(List<CppCcppHeatRateDto> dtoList, String year);
    
    byte[] exportGTHeatRateExcelData(UUID assetId, String year, String startDate, String endDate, List<UUID> plantIds, boolean isAfterSave, List<CppGtHeatRateDto> dtoList);
    
    byte[] exportHRSGHeatRateExcelData(UUID assetId, String year, String startDate, String endDate, List<UUID> plantIds, boolean isAfterSave, List<CppHrsgHeatRateDto> dtoList);
    
   byte[] exportAuxboilerHeatRateExcelData(UUID assetId, String year, String startDate, String endDate, List<UUID> plantIds, boolean isAfterSave, List<CppAuxBoilerHeatRateDto> dtoList);
    
    byte[] exportSTGHeatRateExcelData(UUID assetId, String year, String startDate, String endDate, List<UUID> plantIds, boolean isAfterSave, List<STGHeatRateDTO> dtoList);
    
    byte[] exportCcppHeatRateExcelData(UUID assetId, String year, String startDate, String endDate, List<UUID> plantIds, boolean isAfterSave, List<CppCcppHeatRateDto> dtoList);
    
    AOPMessageVM importGTHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file);

    byte[] exportGTHeatRateAllExcelData(String year, String startDate, String endDate, List<UUID> plantIds, boolean isAfterSave, List<CppGtHeatRateDto> dtoList);

    AOPMessageVM importGTHeatRateAllData(String year, String startDate, String endDate, List<UUID> plantIds, MultipartFile file);

    byte[] exportSTGHeatRateAllExcelData(String year, String startDate, String endDate, List<UUID> plantIds, boolean isAfterSave, List<STGHeatRateDTO> dtoList);

    AOPMessageVM importSTGHeatRateAllData(String year, String startDate, String endDate, List<UUID> plantIds, MultipartFile file);

    byte[] exportHRSGHeatRateAllExcelData(String year, String startDate, String endDate, List<UUID> plantIds, boolean isAfterSave, List<CppHrsgHeatRateDto> dtoList);

    AOPMessageVM importHRSGHeatRateAllData(String year, String startDate, String endDate, List<UUID> plantIds, MultipartFile file);

    byte[] exportAuxboilerHeatRateAllExcelData(String year, String startDate, String endDate, List<UUID> plantIds, boolean isAfterSave, List<CppAuxBoilerHeatRateDto> dtoList);

    AOPMessageVM importAuxboilerHeatRateAllData(String year, String startDate, String endDate, List<UUID> plantIds, MultipartFile file);
    
    AOPMessageVM importHRSGHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file);
    
    AOPMessageVM importAuxboilerHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file);
    
    AOPMessageVM importCcppHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file);
    
    AOPMessageVM importSTGHeatRateData(String year, UUID assetId, String startDate, String endDate, List<UUID> plantIds, MultipartFile file);
    
    // ========================================
    // GT HEAT RATE
    // ========================================
    AOPMessageVM getGTHeatRate(String assetId, String aopYear, String startDate, String endDate);

    AOPMessageVM updateGTHeatRate(List<HeatRateDTO> heatRateDTOs, String aopYear);

    // ========================================
    // HRSG HEAT RATE
    // ========================================
    AOPMessageVM getHRSGHeatRate(String assetId, String aopYear, String startDate, String endDate);

    AOPMessageVM updateHRSGHeatRate(List<com.wks.caseengine.cpp.dto.heatrate.HRSGHeatRateDTO> hrsgHeatRateDTOs, String aopYear);

    // ========================================
    // STG HEAT RATE
    // ========================================
    AOPMessageVM getSTGHeatRate(String assetId, String aopYear, String startDate, String endDate, List<UUID> plantIds);

    AOPMessageVM updateSTGHeatRate(List<STGHeatRateDTO> stgHeatRateDTOs, String aopYear);

    // ========================================
    // STG EXTRACTION LOOKUP
    // ========================================
    AOPMessageVM getSTGExtractionLookup();

    AOPMessageVM updateSTGExtraction(List<STGExtractionLookupDTO> stgExtractionLookupDTOs, String aopYear);

    // ========================================
    // HRSG HEAT RATE LOOKUP
    // ========================================
    AOPMessageVM getHRSGHeatRateLookup();

    AOPMessageVM getHRSGHeatRateByEquipmentName(String equipmentName);

    AOPMessageVM getHRSGHeatRateByCppUtility(String cppUtility);

    AOPMessageVM updateHRSGHeatRateLookup(List<HRSGHeatRateLookupDTO> hrsgHeatRateLookupDTOs, String aopYear);

    // ========================================
    // EXPORT (byte[])
    // ========================================
    byte[] exportGTHeatRate(String assetId, String aopYear, String startDate, String endDate);

    byte[] exportSTGHeatRate(String assetId, String aopYear, String startDate, String endDate, List<UUID> plantIds);

    byte[] exportHRSGHeatRate(String assetId, String aopYear, String startDate, String endDate);

    byte[] exportHRSGHeatRateLookup();

    byte[] exportSTGExtractionLookup();

    // ========================================
    // IMPORT (AOPMessageVM)
    // ========================================
    AOPMessageVM importGTHeatRate(MultipartFile file);

    AOPMessageVM importSTGHeatRate(MultipartFile file);

    AOPMessageVM importHRSGHeatRate(MultipartFile file);

    AOPMessageVM importHRSGHeatRateLookup(MultipartFile file);

    AOPMessageVM importSTGExtractionLookup(MultipartFile file);
}
