package com.wks.caseengine.service;


import java.util.List;

import com.wks.caseengine.dto.ModeWiseNormsDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;

public interface FinalNormsService {

	
	AOPMessageVM getFinalNorms(String year, String plantId, String Mode, String Method);
	
	List<ModeWiseNormsDTO> updateFinalNorms(String year, String plantId, String Mode, String Method,List<ModeWiseNormsDTO> modeWiseNormsDTOList);
	
	byte[] createFinalNormsExcel(String year, String plantId, String mode, String method, boolean isAfterSave,
			List<ModeWiseNormsDTO> dtoList);

	AOPMessageVM importFinalNormsExcel(String year, String plantId, String mode, String method,
			org.springframework.web.multipart.MultipartFile file);

	AOPMessageVM calculateFinalNorms(String year, String plantId, String Mode, String Method);
}
