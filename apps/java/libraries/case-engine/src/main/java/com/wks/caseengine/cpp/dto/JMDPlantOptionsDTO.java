package com.wks.caseengine.cpp.dto;

import java.util.List;

import com.wks.caseengine.cpp.dto.norm.NormParameterDTO;
import lombok.Data;

/**
 * Dropdown options for the JMD Add/Edit Fixed Consumption dialog.
 * Resolved from the CPPPlantFuelSourceMapping cluster of the selected CPP
 * plant: sender/receiver plants, their cost centers, and sender-material
 * norm parameters — all scoped to the same plant group.
 */
@Data
public class JMDPlantOptionsDTO {

    /** Sub-plants of every main plant in the CPPPlantFuelSourceMapping cluster. */
    private List<CPPPlantDTO> plants;

    /** CPPCostCentersMaster rows for every plant in the cluster. */
    private List<CPPCostCenterDTO> costCenters;

    /** Utility norm parameters belonging to every plant in the cluster. */
    private List<NormParameterDTO> normParameters;
}
