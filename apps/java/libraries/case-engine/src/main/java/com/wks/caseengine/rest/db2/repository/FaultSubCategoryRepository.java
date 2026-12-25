package com.wks.caseengine.rest.db2.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.wks.caseengine.rest.db2.entity.FaultSubCategory;

@Repository
public interface FaultSubCategoryRepository extends JpaRepository<FaultSubCategory, Long> {
    List<FaultSubCategory> findByFaultCategoryId(Long faultCategoryId);
}