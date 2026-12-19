package com.wks.caseengine.service;

import java.util.List;
import java.util.UUID;

import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.dto.ShutdownGradeWiseDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;

public interface ShutdownGradeWiseService {

	List<ShutdownGradeWiseDTO> getShutdownGradeWise(UUID plantId, String maintenanceTypeName, String year);

	List<ShutdownGradeWiseDTO> saveShutdownGradeWise(UUID plantId, String maintenanceTypeName, List<ShutdownGradeWiseDTO> dtoList);

	byte[] exportShutdownGradeWise(String year, String plantId, String maintenanceTypeName, boolean isAfterSave,
			List<ShutdownGradeWiseDTO> dtoList);

	AOPMessageVM importShutdownGradeWise(String year, UUID plantId, String maintenanceTypeName, MultipartFile file);
}
