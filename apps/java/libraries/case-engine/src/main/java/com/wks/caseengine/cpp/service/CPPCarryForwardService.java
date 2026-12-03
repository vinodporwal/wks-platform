package com.wks.caseengine.cpp.service;

import java.util.List;
import java.util.UUID;

/**
 * Shared carry-forward support for CPP year-based data.
 *
 * When a GET API finds no data for the requested financial year, this service
 * invokes dbo.CPP_CarryForwardNormsData once per distinct (Site, Vertical)
 * resolved from the supplied CPP plant IDs. The SP copies the previous
 * financial year's CPPNorms / CPPMonthWisePrice / NormsMonthDetail rows and
 * is idempotent — it skips any table that already has target-year data.
 */
public interface CPPCarryForwardService {

    /**
     * Runs the carry-forward stored procedure for every distinct
     * (Site_FK_Id, Vertical_FK_Id) pair found on the given CPP plant IDs
     * (Plants rows with SourceName IS NULL).
     *
     * @param cppPlantIds CPP plant IDs (Plants.Id where SourceName IS NULL)
     * @param aopYear     target financial year, e.g. "2026-27"
     * @return true when the SP executed successfully for at least one
     *         site/vertical pair; false when nothing could be resolved or
     *         every call failed (callers should then return the original
     *         empty result).
     */
    boolean ensureYearData(List<UUID> cppPlantIds, String aopYear);
}
