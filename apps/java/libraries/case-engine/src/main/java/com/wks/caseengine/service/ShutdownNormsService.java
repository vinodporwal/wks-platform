package com.wks.caseengine.service;

import java.util.List;
import java.util.UUID;

import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.dto.MCUNormsValueDTO;
import com.wks.caseengine.dto.ShutdownNormsValueDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;

public interface ShutdownNormsService {

	public AOPMessageVM getShutdownNormsData(String year, String plantId, String gradeId);

	public byte[] exportShutdownNorms(
			String year,
			UUID plantFKId,
			boolean isAfterSave,
			List<ShutdownNormsValueDTO> dtoList,
			boolean allGrade);
	public byte[] exportShutdownNormsAllGrades(
			String year,
			UUID plantFKId,
			boolean isAfterSave,
			List<ShutdownNormsValueDTO> dtoList);

	public AOPMessageVM importExcel(String year, UUID fromString,String gradeId, MultipartFile file,boolean allGrade);
	public AOPMessageVM saveShutDownNorms(String plantId,List<ShutdownNormsValueDTO> shutdownNormsValueDTOList);
	public AOPMessageVM getShutdownNormsSPData(String year, String plantId);
	public AOPMessageVM getUniqueGrades(String year, String plantId);
	public AOPMessageVM getShutConsumptionData( String year, String plantId,String gradeId);
	public byte[] exportShutdownConsumption(String year, UUID plantFKId,boolean isAfterSave,List<ShutdownNormsValueDTO> dtoList,String gradeId);
	public byte[] exportDMDShutdownConsumption(String year, UUID plantFKId,boolean isAfterSave,List<ShutdownNormsValueDTO> dtoList,String gradeId);
	public byte[] exportDMDShutdownConsumptionWithSapCode(String year, UUID plantFKId,boolean isAfterSave,List<ShutdownNormsValueDTO> dtoList,String gradeId);
	 public AOPMessageVM importShutdownConsumption(String year, UUID fromString,String gradeId, MultipartFile file);
	 public AOPMessageVM importShutdownConsumptionByMaterialId(String year, UUID plantFKId, String gradeId, MultipartFile file);
	public byte[] exportGradeWiseShutdownConsumption(String year, UUID plantFKId, boolean isAfterSave, List<ShutdownNormsValueDTO> dtoList);
	public AOPMessageVM importGradeWiseShutdownConsumption(String year, UUID plantFKId, MultipartFile file);
	public AOPMessageVM getShutdownNormsGradeWiseData(String year, String plantId, String gradeId);
	public AOPMessageVM saveShutDownNormsGradeWiseData(String plantId, List<ShutdownNormsValueDTO> shutdownNormsValueDTOList);
}
