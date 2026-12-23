package com.wks.caseengine.service;

import java.util.List;
import java.util.UUID;

import com.wks.caseengine.dto.AOPConsumptionNormDTO;
import com.wks.caseengine.dto.CalculatedConsumptionNormsDTO;
import com.wks.caseengine.dto.ShutdownNormsValueDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;


public interface AOPConsumptionNormService {
	public byte[] exportOverallConsumptionWithoutGrades(String year, UUID plantFKId,boolean isAfterSave,List<AOPConsumptionNormDTO> dtoList);
	public AOPMessageVM getAOPConsumptionNorm(String plantId,String year,String gradeId);
	public byte[] exportOverallConsumption(String year, UUID plantFKId,boolean isAfterSave,List<AOPConsumptionNormDTO> dtoList);
	public List<AOPConsumptionNormDTO> saveAOPConsumptionNorm(List<AOPConsumptionNormDTO> aOPConsumptionNormDTOList);
	public AOPMessageVM calculateExpressionConsumptionNorms(String year,String plantId);
	public List<CalculatedConsumptionNormsDTO> getCalculatedConsumptionNorms(String year, String plantId);
	public AOPMessageVM getConsumptionAOPGrades(String year,String plantId);
	public AOPMessageVM getProposedAOPGrades(String year,String plantId);
	public AOPMessageVM getAOPConsumptionNormWithYTD(String plantId,String year,String gradeId);
	public byte[] exportOverallConsumptionWithYTD(String year, UUID plantFKId,boolean isAfterSave,List<AOPConsumptionNormDTO> dtoList);
	public byte[] exportGradeWiseConsumptionWithYTD(String year, UUID plantFKId);
	public byte[] exportOverallConsumptionWithYTDAndSAPCode(String year, UUID plantFKId,boolean isAfterSave,List<AOPConsumptionNormDTO> dtoList);
	public AOPMessageVM getAOPConsumptionNormWithValueFormat(String plantId,String year,String gradeId);
}
