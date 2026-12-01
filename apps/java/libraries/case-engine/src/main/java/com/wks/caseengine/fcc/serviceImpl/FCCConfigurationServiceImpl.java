package com.wks.caseengine.fcc.serviceImpl;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.wks.caseengine.entity.NormAttributeTransactions;
import com.wks.caseengine.entity.Plants;
import com.wks.caseengine.entity.Sites;
import com.wks.caseengine.entity.Verticals;
import com.wks.caseengine.exception.RestInvalidArgumentException;
import com.wks.caseengine.fcc.dto.FilterCriteriaDTO;
import com.wks.caseengine.fcc.dto.ThermocyclingDTO;
import com.wks.caseengine.fcc.service.FCCConfigurationService;
import com.wks.caseengine.message.vm.AOPMessageVM;
import com.wks.caseengine.repository.PlantsRepository;
import com.wks.caseengine.repository.SiteRepository;
import com.wks.caseengine.repository.VerticalsRepository;
import com.wks.caseengine.utility.Utility;
import com.wks.caseengine.repository.NormAttributeTransactionsRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

@Service
public class FCCConfigurationServiceImpl implements FCCConfigurationService {
   
    @Autowired 
    private PlantsRepository plantsRepository;

    @Autowired
    private VerticalsRepository verticalRepository;

    @Autowired
    private SiteRepository siteRepository;

    @PersistenceContext 
    private EntityManager entityManager;

    @Autowired
    private NormAttributeTransactionsRepository normAttributeTransactionsRepository;

    @Override
    public AOPMessageVM getThermocyclingData(String plantId, String aopYear) {

			AOPMessageVM aopMessageVM = new AOPMessageVM();
		    Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
		    Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
		    Sites site = siteRepository.findById(plant.getSiteFkId()).get();

			String procedureName = vertical.getName() + "_" + site.getName() + "_GetThermocyclicNorms";
		
			List<Object[]> resultList = new ArrayList<>();
		
			resultList = getThermocyclingDataFromSP(plantId, aopYear, procedureName);
			List<ThermocyclingDTO> dtoList = new ArrayList<>();

			for (Object[] row : resultList) {

				ThermocyclingDTO dto = new ThermocyclingDTO();

				dto.setNormParameterFKId(row[0] != null ? row[0].toString() : null);
				dto.setDescription(row[1] != null ? row[1].toString() : null);
				dto.setUom(row[2] != null ? row[2].toString() : null);
				dto.setHistorianValue(row[3] != null ? row[3].toString() : null);
				dto.setValue(row[4] != null ? row[4].toString() : null);
				dto.setRemarks(row[5] != null ? row[5].toString() : null);
				dto.setNormParameterTypeDisplayName(row[6] != null ? row[6].toString() : null);
				dto.setIsEditable(resolveBooleanValue(row[7]));
				dto.setIsVisible(resolveBooleanValue(row[8]));
				
				dtoList.add(dto);
			}
			aopMessageVM.setCode(200);
			aopMessageVM.setMessage("Data fetched successfully");
			aopMessageVM.setData(dtoList);
			return aopMessageVM;
	
	}

    
	public List<Object[]> getThermocyclingDataFromSP(String plantId, String aopYear, String procedureName) {
		try {
			String sql = "EXEC " + "[" + procedureName + "]" + " @plantId = :plantId, @aopYear = :aopYear";

			Query query = entityManager.createNativeQuery(sql);
			query.setParameter("plantId", plantId);
			query.setParameter("aopYear", aopYear);

			return query.getResultList();
		} catch (IllegalArgumentException e) {
			throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
		} catch (Exception ex) {
			throw new RuntimeException("Failed to fetch data", ex);
		}
	}

	@Override
	@Transactional 
	public List<ThermocyclingDTO> saveThermocyclingData(List<ThermocyclingDTO> thermocyclingDTOList, String plantId, String aopYear) {
	
		List<ThermocyclingDTO> failedList = new ArrayList<>();
	
		for(ThermocyclingDTO thermocyclingDTO : thermocyclingDTOList) {
	
		UUID normParameterFKId = UUID.fromString(thermocyclingDTO.getNormParameterFKId());
		String attributeValue = thermocyclingDTO.getValue();
		String remark = thermocyclingDTO.getRemarks();
	
		Optional<NormAttributeTransactions> existingRecord = normAttributeTransactionsRepository
				.findByNormParameterFKIdAndAOPMonthAndAuditYear(normParameterFKId, 4, aopYear);
	
		NormAttributeTransactions normAttributeTransactions;
	
		if (existingRecord.isPresent()) {
			normAttributeTransactions = existingRecord.get();
			normAttributeTransactions.setModifiedOn(new Date());
	
		} else {
	
			normAttributeTransactions = new NormAttributeTransactions();
			normAttributeTransactions.setCreatedOn(new Date());
			normAttributeTransactions.setNormParameterFKId(normParameterFKId);
			normAttributeTransactions.setAopMonth(4);
			normAttributeTransactions.setAuditYear(aopYear);
		}
	
		normAttributeTransactions
				.setAttributeValue(attributeValue);
		normAttributeTransactions.setRemarks(remark);
		normAttributeTransactions.setUserName(Utility.getUserName());
		normAttributeTransactionsRepository.save(normAttributeTransactions);
		}
	
		return failedList;
		
		}

	
		@Override
		public AOPMessageVM getFilterCriteria(String plantId, String aopYear) {
	
				AOPMessageVM aopMessageVM = new AOPMessageVM();
				Plants plant = plantsRepository.findById(UUID.fromString(plantId)).get();
				Verticals vertical = verticalRepository.findById(plant.getVerticalFKId()).get();
				Sites site = siteRepository.findById(plant.getSiteFkId()).get();
	
				String procedureName = vertical.getName() + "_" + site.getName() + "_GetFilterCriteria";
			
				List<Object[]> resultList = new ArrayList<>();
			
				resultList = getFilterCriteriaFromSP(plantId, aopYear, procedureName);
				List<FilterCriteriaDTO> dtoList = new ArrayList<>();
	
				for (Object[] row : resultList) {
	
					FilterCriteriaDTO dto = new FilterCriteriaDTO();
	
					dto.setNormParameterFKId(row[0] != null ? row[0].toString() : null);
					dto.setDescription(row[1] != null ? row[1].toString() : null);
					dto.setUom(row[2] != null ? row[2].toString() : null);
					dto.setUpsetValue(row[3] != null ? row[3].toString() : null);
					dto.setThermalCyclicValue(row[4] != null ? row[4].toString() : null);
					dto.setIsUpsetEditable(resolveBooleanValue(row[5]));
					dto.setIsThermalCyclicEditable(resolveBooleanValue(row[6]));
					dto.setRemarks(row[7] != null ? row[7].toString() : null);
					dto.setNormParameterTypeDisplayName(row[8] != null ? row[8].toString() : null);
					dto.setIsEditable(resolveBooleanValue(row[9]));
					dto.setIsVisible(resolveBooleanValue(row[10]));
					
					dtoList.add(dto);
				}
				aopMessageVM.setCode(200);
				aopMessageVM.setMessage("Data fetched successfully");
				aopMessageVM.setData(dtoList);
				return aopMessageVM;
		
		}
	
		
		public List<Object[]> getFilterCriteriaFromSP(String plantId, String aopYear, String procedureName) {
			try {
				String sql = "EXEC " + "[" + procedureName + "]" + " @plantId = :plantId, @aopYear = :aopYear";
	
				Query query = entityManager.createNativeQuery(sql);
				query.setParameter("plantId", plantId);
				query.setParameter("aopYear", aopYear);
	
				return query.getResultList();
			} catch (IllegalArgumentException e) {
				throw new RestInvalidArgumentException("Invalid UUID format for Plant ID", e);
			} catch (Exception ex) {
				throw new RuntimeException("Failed to fetch data", ex);
			}
		}

		private Boolean resolveBooleanValue(Object value) {

			if(value == null) return null;
	
			if (value instanceof Boolean) {
				return (Boolean) value;
			} else if (value instanceof Number) {
				return ((Number) value).intValue() == 1;
			}
			return false;
		}

  @Override
  public AOPMessageVM saveFilterCriteriaData(List<FilterCriteriaDTO> filterCriteriaDTOList, String plantId, String aopYear) {
		
	
		for(FilterCriteriaDTO filterCriteriaDTO : filterCriteriaDTOList) {
			saveFilterCriteriaDataInDB(filterCriteriaDTO, 4, aopYear);
			saveFilterCriteriaDataInDB(filterCriteriaDTO, 5, aopYear);
		}
		AOPMessageVM aopMessageVM = new AOPMessageVM();
		aopMessageVM.setCode(200);
		aopMessageVM.setMessage("Data saved successfully");
		return aopMessageVM;
	}
		
	@Transactional 
	public void saveFilterCriteriaDataInDB(FilterCriteriaDTO filterCriteriaDTO, int month, String aopYear) {
	
		UUID normParameterFKId = UUID.fromString(filterCriteriaDTO.getNormParameterFKId());
		String attributeValue = getFilterCriteriaAttributeValue(filterCriteriaDTO, month);
		String remark = filterCriteriaDTO.getRemarks();
	
	
		Optional<NormAttributeTransactions> existingRecord = normAttributeTransactionsRepository
				.findByNormParameterFKIdAndAOPMonthAndAuditYear(normParameterFKId, month, aopYear);
	
		NormAttributeTransactions normAttributeTransactions;
	
		if (existingRecord.isPresent()) {
			normAttributeTransactions = existingRecord.get();
			normAttributeTransactions.setModifiedOn(new Date());
	
		} else {
	
			normAttributeTransactions = new NormAttributeTransactions();
			normAttributeTransactions.setCreatedOn(new Date());
			normAttributeTransactions.setNormParameterFKId(normParameterFKId);
			normAttributeTransactions.setAopMonth(month);
			normAttributeTransactions.setAuditYear(aopYear);
		}
	
		normAttributeTransactions
				.setAttributeValue(attributeValue);
		normAttributeTransactions.setRemarks(remark);
		normAttributeTransactions.setUserName(Utility.getUserName());
		normAttributeTransactionsRepository.save(normAttributeTransactions);
		}
	
		
	private String getFilterCriteriaAttributeValue(FilterCriteriaDTO filterCriteriaDTO, int month) {
		if(month == 4) {
			return filterCriteriaDTO.getUpsetValue();
		} else if(month == 5) {
			return filterCriteriaDTO.getThermalCyclicValue();
		}
		 throw new RestInvalidArgumentException("Invalid month", null);
	}
		
		
}
