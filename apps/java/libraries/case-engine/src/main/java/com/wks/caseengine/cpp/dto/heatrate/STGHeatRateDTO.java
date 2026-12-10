package com.wks.caseengine.cpp.dto.heatrate;

import java.util.UUID;

import lombok.Data;

@Data
public class STGHeatRateDTO {
    
    private String id;
    private String assetFkId;
    private String cppPlantName;
    private String equipType;
    private String cppUtility;
    private Double stgLoad;
    private Double heatRate;
    private String remarks;
    private Double previousYearHeatRate;
    private Double finalHeatRate;
    private Double oemHeatRate;
    private String selectedHeatRate;
    private Double proposedHeatRate;
    private Double condensingPower;
    private String saveStatus;
    private String errDescription;
    private String financialYear;
    private String rowHash;
}
