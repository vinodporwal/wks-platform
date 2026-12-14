package com.wks.caseengine.cpp.service;
import java.util.List;
import java.util.UUID;

import org.springframework.web.multipart.MultipartFile;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.cpp.dto.CalculatedProcessDemandDTO;
import com.wks.caseengine.cpp.dto.PlantRequirementDTO;
import com.wks.caseengine.cpp.dto.ProcessDemandUpdateRequest;
import com.wks.caseengine.cpp.dto.ProcessDemandUpdateResponse;

public interface ConsumptionService {
	
	public List<PlantRequirementDTO> getCppConsumptions(UUID plantId, String financialYear);

	public List<CalculatedProcessDemandDTO> getProcessDemand(String financialYear);
	
	public List<CalculatedProcessDemandDTO> getProcessDemandByPlant(UUID plantId, String financialYear);

	public ProcessDemandUpdateResponse updateProcessDemand(String financialYear, List<ProcessDemandUpdateRequest> requests);

	/**
	 * Upsert variant of {@link #updateProcessDemand} that resolves rows by
	 * the CalculatedProcessDemand UUID (request.id) first, falling back to
	 * key matching narrowed by cppPlantId/cppPlant. Handles multiple
	 * sender-plant rows per (processPlantId, cppUtilityId) pair without
	 * NonUniqueResultException.
	 */
	public ProcessDemandUpdateResponse updateProcessDemandV2(String financialYear, List<ProcessDemandUpdateRequest> requests);

	public byte[] exportConsumption(UUID plantId, String financialYear, boolean isAfterSave, List<CalculatedProcessDemandDTO> dtoList);

	public AOPMessageVM importExcel(UUID plantId, String financialYear, MultipartFile file);

	/**
	 * Runs the site-wise recalculation SP
	 * {Vertical.Name}_{Site.Name}_GetCalculatedPlantRequirement
	 * (e.g. CPP_NMD_GetCalculatedPlantRequirement) for the given
	 * site/vertical/year.
	 */
	public AOPMessageVM refreshCalculatedPlantRequirement(UUID siteId, UUID verticalId, String aopYear);
}


