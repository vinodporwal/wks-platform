package com.wks.caseengine.rest.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.wks.caseengine.rest.entity.CaseCauseCategory;

@Repository
public interface CaseCauseCategoryRepository extends JpaRepository<CaseCauseCategory, Long> {
    List<CaseCauseCategory> findByFaultCategoryId(Long faultCategoryId);
    List<CaseCauseCategory> findByFaultCategoryIdIsNull();
}
