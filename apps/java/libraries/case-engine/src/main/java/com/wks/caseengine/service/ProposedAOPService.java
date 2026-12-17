package com.wks.caseengine.service;

import java.util.List;
import java.util.UUID;

import org.springframework.web.multipart.MultipartFile;

import com.wks.caseengine.dto.ProposedAOPDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;

public interface ProposedAOPService {

    public AOPMessageVM getProposedAOP(UUID plantId, String aopYear, UUID gradeId);

    public AOPMessageVM calculateProposedAOP(UUID plantId, String aopYear);

    public List<ProposedAOPDTO> saveProposedAOP(List<ProposedAOPDTO> dtoList);

    public byte[] createProposedAOPExcel(UUID plantId, String aopYear, boolean isAfterSave, List<ProposedAOPDTO> dtoList);

    public AOPMessageVM importProposedAOPExcel(MultipartFile file);

    public AOPMessageVM getProposedSteadyState(UUID plantId, String aopYear);

    public List<ProposedAOPDTO> saveProposedSteadyState(List<ProposedAOPDTO> dtoList);

    public byte[] createProposedSteadyStateExcel(UUID plantId, String aopYear, boolean isAfterSave, List<ProposedAOPDTO> dtoList);

    public AOPMessageVM importProposedSteadyState(MultipartFile file);

    public AOPMessageVM getProposedSteadyStateGradeWise(UUID plantId, String aopYear, UUID gradeId);

    public List<ProposedAOPDTO> saveProposedSteadyStateGradeWise(String plantId, String aopYear, List<ProposedAOPDTO> dtoList);

    public byte[] createProposedSteadyStateGradeWiseExcel(UUID plantId, String aopYear, boolean isAfterSave, List<ProposedAOPDTO> dtoList);

    public AOPMessageVM importProposedSteadyStateGradeWise(MultipartFile file, UUID plantId, String aopYear);
}
