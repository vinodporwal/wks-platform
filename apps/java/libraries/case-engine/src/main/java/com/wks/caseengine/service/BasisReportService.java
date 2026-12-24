package com.wks.caseengine.service;

import java.io.IOException;
import java.nio.file.Path;

import com.wks.caseengine.message.vm.AOPMessageVM;

public interface BasisReportService {
	
	public AOPMessageVM getNormhistorian(String plantId, String aopYear, String periodFrom, String periodTo,String type);
	public AOPMessageVM getNormhistorian(String plantId, String aopYear, String periodFrom, String periodTo, String type, boolean cacheExport);
	public byte[] exportNormhistorian(String plantId, String aopYear, String periodFrom, String periodTo,String type) throws IOException;
	public Path exportNormhistorianFile(String plantId, String aopYear, String periodFrom, String periodTo, String type) throws IOException;
	public Path exportNormhistorianFile(String plantId, String aopYear, String periodFrom, String periodTo, String type, String exportId) throws IOException;
	public byte[] exportBestAchieved(String plantId, String aopYear, String reportType) throws IOException;
	public AOPMessageVM getProductionTarget(String plantId, String aopYear);
	public AOPMessageVM getNormBasisReportCracker( String plantId, String aopYear, String type,String mode);
	public AOPMessageVM getBestAchievedCracker( String plantId, String aopYear, String reportType);
	public AOPMessageVM calculateBestAchieved( String year, String plantId,String periodTo, String periodFrom);
	public AOPMessageVM calculateBestAchievedIndividual(String year, String plantId, String periodTo,
			String periodFrom);
	public AOPMessageVM getOptimizerInputOutputReport(String plantId, String aopYear);
	public AOPMessageVM getCrackerExpressionNorms(String plantId, String aopYear);
    public AOPMessageVM getEtheleneStockBasis(String plantId, String aopYear);
}
