package com.wks.caseengine.service;
import com.wks.caseengine.dto.ApprovedAOPByScreenRequestDTO;
import com.wks.caseengine.message.vm.AOPMessageVM;

public interface ApprovedAOPService {
	
	public AOPMessageVM getApprovedAOP(String plantId, String year);
	public AOPMessageVM updateApprovedAOP(String plantId, String year);
	public AOPMessageVM deleteApprovedAOP(String id);
	public AOPMessageVM getApprovedAOPByScreen(String screenType, String aopYear);
	public AOPMessageVM saveOrUpdateApprovedAOPByScreen(ApprovedAOPByScreenRequestDTO requestDTO);
	
}
