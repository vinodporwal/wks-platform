package com.wks.caseengine.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.wks.caseengine.entity.CalculatedProcessDemand;

@Repository
public interface CalculatedProcessDemandRepository extends JpaRepository<CalculatedProcessDemand, UUID> {

    List<CalculatedProcessDemand> findByFinancialYearOrderByProcessPlant(String financialYear);

    @Query(value = "EXEC dbo.CPP_NMD_GetProcessDemandByYear @FinancialYear = :financialYear", nativeQuery = true)
    List<Object[]> getProcessDemandByYear(@Param("financialYear") String financialYear);
    
    @Query(value = "EXEC dbo.CPP_NMD_GetProcessDemandByYear @FinancialYear = :financialYear, @CppPlant_Id = :plantId", nativeQuery = true)
    List<Object[]> getProcessDemandByYearAndPlant(@Param("financialYear") String financialYear, @Param("plantId") UUID plantId);

    /**
     * Find existing record by composite key for upsert operation
     */
    Optional<CalculatedProcessDemand> findByFinancialYearAndProcessPlantIdAndCppUtilityId(
            String financialYear, String processPlantId, String cppUtilityId);

    /**
     * List variant — a (financialYear, processPlantId, cppUtilityId) key can
     * have multiple rows, one per sender cpp_plant_id. Used by the
     * id/key-narrowed upsert (updateProcessDemandV2).
     */
    List<CalculatedProcessDemand> findAllByFinancialYearAndProcessPlantIdAndCppUtilityId(
            String financialYear, String processPlantId, String cppUtilityId);

}
