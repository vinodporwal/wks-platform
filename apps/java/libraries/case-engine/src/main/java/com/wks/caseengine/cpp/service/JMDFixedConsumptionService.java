package com.wks.caseengine.cpp.service;

import com.wks.caseengine.cpp.dto.FixedConsumptionCreateRequestDto;
import com.wks.caseengine.cpp.dto.JMDFixedConsumptionCreateRequestDto;
import com.wks.caseengine.cpp.dto.JMDFixedConsumptionDto;
import com.wks.caseengine.message.vm.AOPMessageVM;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

public interface JMDFixedConsumptionService {

    AOPMessageVM getFixedConsumptionForPlants(
            List<UUID> plantIds,
            String financialYear);

    AOPMessageVM saveFixedConsumption(
            List<UUID> plantIds,
            String financialYear,
            List<JMDFixedConsumptionDto> payload);

    byte[] exportFixedConsumption(
            List<UUID> plantIds,
            String financialYear);

    AOPMessageVM importFixedConsumption(
            List<UUID> plantIds,
            String financialYear,
            MultipartFile file);

    byte[] exportFixedConsumptionV2(
            List<UUID> plantIds,
            String financialYear);

    AOPMessageVM importFixedConsumptionV2(
            List<UUID> plantIds,
            String financialYear,
            MultipartFile file);

    AOPMessageVM createFixedConsumption(FixedConsumptionCreateRequestDto request);

    AOPMessageVM updateFixedConsumption(FixedConsumptionCreateRequestDto request);

    AOPMessageVM createFixedConsumptionJMD(JMDFixedConsumptionCreateRequestDto request);

    AOPMessageVM updateFixedConsumptionJMD(JMDFixedConsumptionCreateRequestDto request);

    AOPMessageVM deleteFixedConsumption(UUID id);

    /**
     * Dropdown options for the Add/Edit Fixed Consumption dialog: the
     * CPPPlantFuelSourceMapping plant cluster of the given CPP plant plus
     * the cost centers and utility norm parameters belonging to those plants.
     *
     * @param plantId              CPP Plant GUID
     * @param includeProcessPlants when true, also include plants linked via
     *                             CPPProcessPlantsMapping; when false, only
     *                             Plants.SourceName matches are returned
     */
    AOPMessageVM getPlantOptions(String plantId, boolean includeProcessPlants);
}
