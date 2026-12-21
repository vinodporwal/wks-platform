package com.wks.caseengine.cpp.dto.heatrate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Asset-level heat rate row for HRSG / AUXBOILER assets.
 * One row per asset — the Final Heat Rate and Remarks are applied to
 * every load row of that asset in CPP_HRSGHeatRate / CPP_AUXBoilerHeatRate.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CppSteamAssetHeatRateDto {

    private String assetId;
    private String assetName;
    private String assetType;
    private String cppPlantFkId;
    private String cppPlantName;
    private String plantCode;
    private String siteName;
    private String steamType;
    private String cppUtility;
    private Double finalHeatRate;
    private String remarks;
    private String financialYear;
    private String saveStatus;
    private String errDescription;
    private String rowHash;
}
