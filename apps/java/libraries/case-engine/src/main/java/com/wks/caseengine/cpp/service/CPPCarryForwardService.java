package com.wks.caseengine.cpp.service;

import java.util.List;
import java.util.UUID;

/**
 * Shared carry-forward support for CPP year-based data.
 *
 * When a GET API finds no data for the requested financial year, this service
 * invokes the carry-forward stored procedures once per distinct
 * (Site, Vertical) resolved from the supplied CPP plant IDs. Both SPs copy
 * the previous financial year's rows and are idempotent — they skip any
 * (asset, load) / header that already has target-year data.
 */
public interface CPPCarryForwardService {

    /**
     * Runs dbo.CPP_CarryForwardNormsData for every distinct
     * (Site_FK_Id, Vertical_FK_Id) pair found on the given CPP plant IDs
     * (Plants rows with SourceName IS NULL). Copies CPPNorms /
     * CPPMonthWisePrice / NormsMonthDetail.
     *
     * @param cppPlantIds CPP plant IDs (Plants.Id where SourceName IS NULL)
     * @param aopYear     target financial year, e.g. "2026-27"
     * @return true when the SP executed successfully for at least one
     *         site/vertical pair; false when nothing could be resolved or
     *         every call failed (callers should then return the original
     *         empty result).
     */
    boolean ensureYearData(List<UUID> cppPlantIds, String aopYear);

    /**
     * Runs dbo.CPP_CarryForwardHeatRateData once for the given site/vertical.
     * Copies CPP_GTHeatRate / CPP_STGHeatRate / CPP_HRSGHeatRate /
     * CPP_AUXBoilerHeatRate / CPP_CCPPHeatRate for every CPP plant under
     * that site/vertical. Idempotent per (asset, load) — existing
     * target-year rows are skipped.
     *
     * @param siteId      site ID (Plants.Site_FK_Id of the CPP plant)
     * @param verticalId  vertical ID (Plants.Vertical_FK_Id of the CPP plant)
     * @param aopYear     target financial year, e.g. "2026-27"
     * @return true when the SP executed successfully; false on failure or
     *         invalid input (callers should then return the original
     *         empty result).
     */
    boolean ensureHeatRateYearData(UUID siteId, UUID verticalId, String aopYear);

    /**
     * Runs dbo.CPP_CarryForwardProcessDemand once for the given
     * site/vertical. Copies previous-FY CalculatedProcessDemand rows
     * into the target year for every demand line under the site's CPP
     * plants (ProcessDemandMaster.cpp_plant_FK_Id → Plants with
     * SourceName IS NULL) that doesn't have target-year data yet.
     * Idempotent per (process_plant_id, cpp_utility_id, cpp_plant_id) —
     * existing target-year rows are skipped.
     *
     * @param siteId      site ID (Plants.Site_FK_Id of the CPP plant)
     * @param verticalId  vertical ID (Plants.Vertical_FK_Id of the CPP plant)
     * @param aopYear     target financial year, e.g. "2026-27"
     * @return true when the SP executed successfully; false on failure or
     *         invalid input (callers should then return the original
     *         result).
     */
    boolean ensureProcessDemandYearData(UUID siteId, UUID verticalId, String aopYear);
}
