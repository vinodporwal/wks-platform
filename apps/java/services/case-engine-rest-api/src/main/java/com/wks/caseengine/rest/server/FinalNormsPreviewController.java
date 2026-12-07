package com.wks.caseengine.rest.server;



import com.wks.caseengine.service.FinalNormsService;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.wks.caseengine.dto.ModeWiseNormsDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;

@RestController
@RequestMapping("task")
public class FinalNormsPreviewController {
	
	@Autowired
	private FinalNormsService finalNormsService;
		
	@GetMapping(value="/final-norms")
	public AOPMessageVM getFinalNorms(@RequestParam String year,@RequestParam String plantId,@RequestParam(required=false) String mode,@RequestParam(required=false) String method){
		return	finalNormsService.getFinalNorms(year, plantId,mode,method);
	}
	
	@GetMapping(value="/calculate-final-norms")
	public AOPMessageVM calculateFinalNorms(@RequestParam String year,@RequestParam String plantId,@RequestParam(required=false) String mode,@RequestParam(required=false) String method){
		return	finalNormsService.calculateFinalNorms(year, plantId,mode,method);
	}
	
	@GetMapping(value = "/final-norms-export")
	public org.springframework.http.ResponseEntity<byte[]> exportFinalNorms(@RequestParam String year,
			@RequestParam String plantId, @RequestParam(required = false) String mode,
			@RequestParam(required = false) String method) {
		try {
			byte[] excelBytes = finalNormsService.createFinalNormsExcel(year, plantId, mode, method, false, null);
			org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
			headers.setContentType(org.springframework.http.MediaType
					.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
			headers.setContentDisposition(org.springframework.http.ContentDisposition.builder("attachment")
					.filename("final_norms.xlsx").build());
			headers.setContentLength(excelBytes.length);
			return new org.springframework.http.ResponseEntity<>(excelBytes, headers,
					org.springframework.http.HttpStatus.OK);
		} catch (Exception e) {
			return new org.springframework.http.ResponseEntity<>(
					org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR);
		}
	}

	@PostMapping(value = "/final-norms-import", consumes = "multipart/form-data")
	public AOPMessageVM importFinalNorms(@RequestParam String year, @RequestParam String plantId,
			@RequestParam(required = false) String mode, @RequestParam(required = false) String method,
			@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
		return finalNormsService.importFinalNormsExcel(year, plantId, mode, method, file);
	}

	@PostMapping(value="/final-norms")
	public AOPMessageVM updateModeWiseNormsData(@RequestParam String year,@RequestParam String plantId,@RequestParam(required=false) String mode,@RequestParam(required=false) String method,@RequestBody List<ModeWiseNormsDTO> modeWiseNormsDTOList){
		List<ModeWiseNormsDTO> failedList =	finalNormsService.updateFinalNorms(year, plantId,mode,method,modeWiseNormsDTOList);
		if(failedList.size() > 0) {
			return new AOPMessageVM(400, "Partial data has been saved", failedList);
		}
		return new AOPMessageVM(200, "All data has been saved successfully", null);
	}
		
}

