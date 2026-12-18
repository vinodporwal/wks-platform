package com.wks.caseengine.service;

import java.util.List;
import java.util.UUID;

import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.dto.SlowdownGradeWiseDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;

public interface SlowdownGradeWiseService {

	List<SlowdownGradeWiseDTO> getSlowdownGradeWise(UUID plantId, String maintenanceTypeName, String year);

	List<SlowdownGradeWiseDTO> saveSlowdownGradeWise(UUID plantId, List<SlowdownGradeWiseDTO> dtoList);

	byte[] exportSlowdownGradeWise(String year, String plantId, String maintenanceTypeName, boolean isAfterSave,
			List<SlowdownGradeWiseDTO> dtoList);

	AOPMessageVM importSlowdownGradeWise(String year, UUID plantId, String maintenanceTypeName, MultipartFile file);
}
