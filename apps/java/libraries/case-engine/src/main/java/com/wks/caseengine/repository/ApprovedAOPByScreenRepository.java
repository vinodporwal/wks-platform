package com.wks.caseengine.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.wks.caseengine.entity.ApprovedAOPByScreen;

@Repository
public interface ApprovedAOPByScreenRepository extends JpaRepository<ApprovedAOPByScreen, UUID> {

    @Query(value = "SELECT Id, ScreenType, AOPYear, ModifiedBy, ModifiedOn "
            + "FROM vwGetApprovedAOPByScreen "
            + "WHERE ScreenType = :screenType AND AOPYear = :aopYear",
            nativeQuery = true)
    List<ApprovedAOPByScreen> findByScreenTypeAndAOPYear(@Param("screenType") String screenType,
                                                          @Param("aopYear") String aopYear);

    @Query(value = "SELECT Id, ScreenType, AOPYear, ModifiedBy, ModifiedOn "
            + "FROM ApprovedAOPByScreen "
            + "WHERE ScreenType = :screenType AND AOPYear = :aopYear",
            nativeQuery = true)
    List<ApprovedAOPByScreen> findExistingByScreenTypeAndAOPYear(@Param("screenType") String screenType,
                                                                   @Param("aopYear") String aopYear);

}
