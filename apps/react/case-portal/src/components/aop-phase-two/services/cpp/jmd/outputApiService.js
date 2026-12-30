import Config from 'consts/index'
import { json } from 'services/request'

export const OutputApiService = {
  // Used in: Outputs/heat-rate/index.js (Final Heat Rate output grid)
  getFinalHeatRate,
  exportFinalHeatRateExcel,

  // Used in: Outputs/sr-mapping/index.js (SR Mapping output grid)
  getSRMappingOutput,
  exportSRMappingOutputExcel,

  // Used in: Outputs/average-asset-loading/index.js (Average Asset Loading output grid)
  getAverageAssetLoading,
  exportAverageAssetLoadingExcel,

  // Used in: Outputs/average-asset-loading/index.js (Power and Asset Loading grid)
  getPowerAndSteamLoading,
  exportPowerAndSteamLoadingExcel,

  // Used in: Outputs/monthly-calculated-norms/index.js (Monthly Calculated Norms output grid)
  getMonthlyCalculatedNorms,
  exportMonthlyCalculatedNormsExcel,

  // Used in: Outputs/utility-rate/UtilityRateGrid.js (Utility Rate output grid)
  getUtilityRateData,
  exportUtilityRateExcel,
  calculateRunCost,

  // Used in: Outputs/spinning-margin-report/index.js (Spinning Margin report grid)
  getSpinningMarginReport,
  exportSpinningMarginReportExcel,
  saveSpinningMarginReport,
  importSpinningMarginReportExcel,
  saveSpinningMarginReportExcel: importSpinningMarginReportExcel,

  // Used in: Outputs/power-purchase-sell/PowerDemandGrid.js (Power Demand output grid)
  getPowerDemand,
  exportPowerDemand: exportPowerDemandExcel,
  exportPowerDemandExcel,

  // Used in: Outputs/monthly-asset-dispatch/index.js (Monthly Asset Dispatch output grid)
  getMonthlyAssetDispatch,
  exportMonthlyAssetDispatchExcel,

  // Used in: Outputs/fuel-allocation/index.js (Fuel Allocation output grid)
  getFuelAllocationQuantity,
  exportFuelAllocationQuantityExcel,

  // Used in: Outputs/fuel-consumption/index.js (Fuel Consumption output report)
  getFuelConsumption,
  exportFuelConsumptionExcel,

  // Used in: Outputs/intersite-steam/index.js (Intersite Steam output grid)
  getIntersiteSteamTransferMonthly,
  exportIntersiteSteamTransferMonthlyExcel,

  // Used in: Outputs/steam-bifurcation/index.js (Steam Bifurcation output grid)
  getSteamBifurcation,
  exportSteamBifurcationExcel,
}

// ===================== GENERIC HELPERS ===================== //

function buildPlantIdsParam(plantIds) {
  const plantIdArray = Array.isArray(plantIds) ? plantIds : [plantIds]
  return plantIdArray.join(',')
}

// ===================== || FINAL HEAT RATE OUTPUT APIs || ===================== //
// GET /task/jmd/final-heat-rate?plantIds=...&aopYear=...
// Returns aggregated final heat rate rows across all asset types for the given plant(s).
// Each row is expected to contain: siteName, cppPlantName, assetType, assetName,
// utilityId, load, finalHeatRate.
async function getFinalHeatRate(keycloak, plantIds, aopYear) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/final-heat-rate?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching final heat rate data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/final-heat-rate/export?plantIds=...&aopYear=...
async function exportFinalHeatRateExcel(
  keycloak,
  plantIds,
  aopYear,
  EXCEL_NAME,
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/final-heat-rate/export?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting final heat rate Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || AVERAGE ASSET LOADING OUTPUT APIs || ===================== //
// GET /task/jmd/average-asset-loading?plantIds=...&aopYear=...
// Returns average asset loading rows for the given plant(s).
// Each row is expected to contain: cppPlantName, generatingPlantName, generatingUom,
// generatingUtility, issuingMaterial, issuingPlantName, and 12 monthly fields (apr → mar).
async function getAverageAssetLoading(keycloak, plantIds, aopYear) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/average-asset-loading?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching average asset loading data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/average-asset-loading/export?plantIds=...&aopYear=...
async function exportAverageAssetLoadingExcel(
  keycloak,
  plantIds,
  aopYear,
  EXCEL_NAME,
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/average-asset-loading/export?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting average asset loading Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || POWER AND STEAM LOADING OUTPUT APIs || ===================== //
// GET /task/jmd/power-and-steam-loading?plantIds=...&aopYear=...
// Calls SP CPP_GetPowerAndSteamLoading.
// Returns power/steam loading rows for the given plant(s).
// Each row contains: cppPlantName, generatingPlantName, generatingPlantCode,
// materialCategory, loadingUOM, utilityName, uom, materialName,
// issuingPlantName, issuingPlantCode, issuingUom,
// and 12 monthly fields (aprGenQty → marAvgLoading).
async function getPowerAndSteamLoading(keycloak, plantIds, aopYear) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/power-and-steam-loading?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching power and steam loading data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/power-and-steam-loading/export?plantIds=...&aopYear=...
async function exportPowerAndSteamLoadingExcel(
  keycloak,
  plantIds,
  aopYear,
  EXCEL_NAME,
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/power-and-steam-loading/export?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting power and steam loading Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || SR MAPPING OUTPUT APIs || ===================== //
// GET /task/sr-mapping-qty?plantIds=...&financialYear=...&dataType=...
// Calls SP CPP_GetSRMappingQTY (dataType=utility, default) or
//         CPP_GetSRPlantFixedSummary (dataType=all — JMD: utility+process+fixed).
// Returns SR mapping output rows with monthly QTY values for the given plant(s).
// Field names follow SenderReceiverMapping.js convention:
//   id, dataType, cppPlantId, cppPlantName,
//   senderPlantName, senderPlantCode, senderPlantId,
//   senderUtilityId, senderUtilityName, senderUtilityCode, senderUtilityUOM,
//   senderCostCenterId, senderCostCenterName, senderCostCenterCode,
//   receiverPlantName, receiverPlantCode, receiverPlantId,
//   receiverUtilityId, receiverUtilityName, receiverUtilityCode, receiverUtilityUOM,
//   receiverCostCenterId, receiverCostCenterName, receiverCostCenterCode,
//   remarks, and 12 monthly QTY fields (apr → mar).
async function getSRMappingOutput(
  keycloak,
  plantIds,
  financialYear,
  dataType = 'utility',
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/sr-mapping-qty?plantIds=${queryParams}&financialYear=${financialYear}&dataType=${dataType}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching SR mapping output data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/sr-mapping-qty/export?plantIds=...&financialYear=...&dataType=...
async function exportSRMappingOutputExcel(
  keycloak,
  plantIds,
  financialYear,
  EXCEL_NAME,
  dataType = 'utility',
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/sr-mapping-qty/export?plantIds=${queryParams}&financialYear=${financialYear}&dataType=${dataType}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting SR mapping output Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || MONTHLY CALCULATED NORMS OUTPUT APIs || ===================== //
// GET /task/jmd/monthly-calculated-norms?plantIds=...&aopYear=...&fromDate=...&toDate=...
// Calls SP CPP_GetMonthWiseFixedCalculatedUtilityNorms.
// Returns monthly calculated norms rows for the given plant(s).
// Each row is expected to contain: generatingPlantName, utilityName, utilityId,
// uom, accountName, materialName, materialId, issuingPlantName, issuingUom,
// normTypeName, and 12 monthly fields (aprNorms → marNorms).
async function getMonthlyCalculatedNorms(
  keycloak,
  plantIds,
  aopYear,
  fromDate,
  toDate,
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/monthly-calculated-norms?plantIds=${queryParams}&aopYear=${aopYear}&fromDate=${fromDate}&toDate=${toDate}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching monthly calculated norms data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/monthly-calculated-norms/export?plantIds=...&aopYear=...&fromDate=...&toDate=...
async function exportMonthlyCalculatedNormsExcel(
  keycloak,
  plantIds,
  aopYear,
  EXCEL_NAME,
  fromDate,
  toDate,
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/monthly-calculated-norms/export?plantIds=${queryParams}&aopYear=${aopYear}&fromDate=${fromDate}&toDate=${toDate}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting monthly calculated norms Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || UTILITY RATE OUTPUT APIs || ===================== //
// GET /task/jmd/cpp-utility-rates?plantIds=...&aopYear=...
// Returns utility rate rows across all selected CPP plants for the given AOP year (multiplant).
// Each row is expected to contain: siteDescription, utilityPlant, utilityPlantId,
// utilityName, utilityId, uom, weightedAvgPrice, and 12 monthly price fields (apr → mar).
async function getUtilityRateData(keycloak, plantIds, aopYear) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/cpp-utility-rates?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching utility rate data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/cpp-utility-rates/export?plantIds=...&aopYear=...
async function exportUtilityRateExcel(keycloak, plantIds, aopYear, EXCEL_NAME) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/cpp-utility-rates/export?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting utility rate Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || RUN COST CALCULATION API || ===================== //
// POST /task/jmd-run-full-year-cost-module
// Runs the standalone cost module for all CPPs in the requested financial year.
async function calculateRunCost(keycloak, plantIds, aopYear) {
  const url = Config.CaseEngineUrl + '/task/jmd-run-full-year-cost-module'
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: 'Bearer ' + keycloak.token,
  }
  const financialYearStart = String(aopYear).split('-')[0]
  const body = JSON.stringify({
    financial_year: financialYearStart,
    cpp_ids: plantIds,
    save_to_db: true,
  })
  try {
    const resp = await fetch(url, { method: 'POST', headers, body })
    if (!resp.ok) {
      let errorMessage = 'HTTP error! Status: ' + resp.status
      try {
        const errorBody = await resp.json()
        errorMessage = errorBody?.error || errorMessage
      } catch (_) {
        // Retain the HTTP status if the response body is not JSON.
      }
      throw new Error(errorMessage)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error calculating yearly JMD run cost:', e)
    return await Promise.reject(e)
  }
}

// ===================== || SPINNING MARGIN REPORT APIs || ===================== //
// GET /task/jmd/spinning-margin-report?aopYear=...[&plantIds=...]
// Returns Spinning Margin Maintained rows from dbo.CPPMonthlySpinningMarginMaintained
// for the given AOP year. plantIds is optional — when omitted, all rows for the
// year are returned; rows where Plant_FK_Id IS NULL are common to all plants.
// Each row contains: id, aopYear, marginType, plantFkId, plantName,
// 12 monthly margin fields (apr → mar).
async function getSpinningMarginReport(keycloak, plantIds, aopYear) {
  const plantParams = plantIds?.length
    ? `&plantIds=${buildPlantIdsParam(plantIds)}`
    : ''
  const url = `${Config.CaseEngineUrl}/task/jmd/spinning-margin-report?aopYear=${aopYear}${plantParams}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching Spinning Margin report data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/spinning-margin-report/export?aopYear=...[&plantIds=...][&showMaintained=...]
async function exportSpinningMarginReportExcel(
  keycloak,
  plantIds,
  aopYear,
  EXCEL_NAME,
  showMaintained = true,
) {
  const plantParams = plantIds?.length
    ? `&plantIds=${buildPlantIdsParam(plantIds)}`
    : ''
  const showMaintainedParam =
    showMaintained !== undefined ? `&showMaintained=${showMaintained}` : ''
  const url = `${Config.CaseEngineUrl}/task/jmd/spinning-margin-report/export?aopYear=${aopYear}${plantParams}${showMaintainedParam}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting Spinning Margin report Excel:', e)
    return Promise.reject(e)
  }
}

// POST /task/jmd/spinning-margin-report?aopYear=...[&plantIds=...]
async function saveSpinningMarginReport(keycloak, plantIds, aopYear, payload) {
  const plantParams = plantIds?.length
    ? `&plantIds=${buildPlantIdsParam(plantIds)}`
    : ''
  const url = `${Config.CaseEngineUrl}/task/jmd/spinning-margin-report?aopYear=${aopYear}${plantParams}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  const body = JSON.stringify(payload)
  try {
    const resp = await fetch(url, { method: 'POST', headers, body })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    const result = await json(keycloak, resp)
    return result || { success: true }
  } catch (e) {
    console.error('Error saving Spinning Margin report data:', e)
    return await Promise.reject(e)
  }
}

// POST /task/jmd/spinning-margin-report/import?aopYear=...[&plantIds=...] (multipart)
async function importSpinningMarginReportExcel(
  file,
  keycloak,
  plantIds,
  aopYear,
) {
  const plantParams = plantIds?.length
    ? `&plantIds=${buildPlantIdsParam(plantIds)}`
    : ''
  const url = `${Config.CaseEngineUrl}/task/jmd/spinning-margin-report/import?aopYear=${aopYear}${plantParams}`
  const formData = new FormData()
  formData.append('file', file)
  const headers = {
    Accept: 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body: formData,
    })

    const responseData = await json(keycloak, resp)

    if (resp.status === 400 || resp.status === 200 || resp.status === 207) {
      return responseData
    }

    if (!resp.ok) {
      throw new Error(
        `Failed to import data: ${resp.status} ${resp.statusText}`,
      )
    }

    return responseData
  } catch (e) {
    console.error('Error importing Spinning Margin report Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || POWER DEMAND OUTPUT APIs || ===================== //
// GET /task/jmd/power-demand?plantIds=...&financialYear=...
// Returns Power Demand rows for the given plant(s) and financial year.
// Each row contains: id, cppPlantId, cppPlantName, normParameterId, utilityName,
// utilityId, utilityUOM, financialYear, type, apr..mar, remarks.
async function getPowerDemand(keycloak, plantIds, financialYear) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/power-demand?plantIds=${queryParams}&financialYear=${financialYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching Power Demand data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/power-demand/export?plantIds=...&financialYear=...
async function exportPowerDemandExcel(
  keycloak,
  plantIds,
  financialYear,
  EXCEL_NAME,
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/power-demand/export?plantIds=${queryParams}&financialYear=${financialYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting Power Demand Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || MONTHLY ASSET DISPATCH OUTPUT APIs || ===================== //
// GET /task/jmd/monthly-asset-dispatch?plantIds=...&aopYear=...
// Calls SP dbo.CPP_GetMonthlyAssetDispatch.
// Returns one row per (plant × asset) with per-month GenerationQty, GenerationUOM,
// IsAvailable, IsDispatched, and Loading values.
// Each row contains: id, cppPlantId, cppPlant, plantCode, utilityPlant,
//   utility, utilityCode, asset, assetMasterType, assetType,
//   material, materialCode, materialPlant, materialPlantCode,
//   priority, minLoading, maxLoading, loadingUOM, netOperatingHours,
//   heatRate, heatRateUOM, mandatoryToRun, sourceType, sourceDirection,
//   and 12 monthly groups ({mon}GenerationQty, {mon}GenerationUOM,
//   {mon}IsAvailable, {mon}IsDispatched, {mon}Loading) for apr → mar.
async function getMonthlyAssetDispatch(keycloak, plantIds, aopYear) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/monthly-asset-dispatch?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching monthly asset dispatch data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/monthly-asset-dispatch/export?plantIds=...&aopYear=...
async function exportMonthlyAssetDispatchExcel(
  keycloak,
  plantIds,
  aopYear,
  EXCEL_NAME,
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/monthly-asset-dispatch/export?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting monthly asset dispatch Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || FUEL ALLOCATION QUANTITY OUTPUT APIs || ===================== //
// GET /task/jmd/fuel-allocation-quantity?plantIds=...&aopYear=...
// Calls SP dbo.CPP_GetFuelAllocationQuantity.
// Returns one row per (CPP plant × generating plant × material × issuing plant) combination
// with per-month GenerationQuantity and AllocationQuantity values.
// Each row contains: id, cppPlantId, cppPlantName, generatingPlantId, generatingPlantName,
//   normsHeaderId, assetId, materialName, issuingPlantName, issuingPlantId, issuingUOM,
//   normParameterId, accountName, financialYear,
//   and 12 monthly groups ({mon}GenerationQuantity, {mon}AllocationQuantity) for apr → mar.
async function getFuelAllocationQuantity(keycloak, plantIds, aopYear) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/fuel-allocation-quantity?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching fuel allocation quantity data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/fuel-allocation-quantity/export?plantIds=...&aopYear=...
async function exportFuelAllocationQuantityExcel(
  keycloak,
  plantIds,
  aopYear,
  EXCEL_NAME,
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/fuel-allocation-quantity/export?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting fuel allocation quantity Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || FUEL CONSUMPTION OUTPUT APIs || ===================== //
// GET /task/cpp/fuel-consumption?siteId=...&financialYear=...
// Calls SP dbo.CPP_GetFuelConsumption.
// Returns one row per (CPP plant × fuel) combination for the given site with
// per-month Available/Allocated/Remaining values (Jan→Dec).
// Each row contains: plantName, plantCode, plantId, fuelDisplayName, fuelFkId,
//   financialYear, and 12 monthly groups ({mon}Available, {mon}Allocated,
//   {mon}Remaining) for jan → dec.
async function getFuelConsumption(keycloak, siteId, financialYear) {
  const url = `${Config.CaseEngineUrl}/task/cpp/fuel-consumption?siteId=${siteId}&financialYear=${financialYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching fuel consumption data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/cpp/fuel-consumption/export?siteId=...&financialYear=...
async function exportFuelConsumptionExcel(
  keycloak,
  siteId,
  financialYear,
  EXCEL_NAME,
) {
  const url = `${Config.CaseEngineUrl}/task/cpp/fuel-consumption/export?siteId=${siteId}&financialYear=${financialYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting fuel consumption Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || INTERSITE STEAM OUTPUT APIs || ===================== //
// GET /task/jmd/intersite-steam-transfer-monthly?aopYear=...
// Calls SP CPP_JMD_GetIntersiteSteamTransferMonthly on dbo.CPPInterSiteSteamTransferMonthly.
// Returns all intersite steam transfer rows for the financial year.
// Each row contains: fromPlantName, fromPlantCode, toPlantName, toPlantCode,
// steamGrade, uom, and 12 monthly pairs (aprMt/aprTph → marMt/marTph).
async function getIntersiteSteamTransferMonthly(keycloak, aopYear) {
  const url = `${Config.CaseEngineUrl}/task/jmd/intersite-steam-transfer-monthly?aopYear=${aopYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching intersite steam transfer monthly data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/intersite-steam-transfer-monthly/export?aopYear=...
async function exportIntersiteSteamTransferMonthlyExcel(
  keycloak,
  aopYear,
  EXCEL_NAME,
) {
  const url = `${Config.CaseEngineUrl}/task/jmd/intersite-steam-transfer-monthly/export?aopYear=${aopYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting intersite steam transfer monthly Excel:', e)
    return Promise.reject(e)
  }
}

// ===================== || STEAM BIFURCATION OUTPUT APIs || ===================== //
// GET /task/jmd/steam-bifurcation?plantIds=...&aopYear=...
// Calls SP CPP_GetSteamBifurcation.
// Returns steam bifurcation rows for the given plant(s).
// Each row contains: cppPlantName, cppPlantDisplayName, plantCode,
// assetId, assetName, assetType, steamType,
// linkedPowerAssetId, linkedPowerAssetName, linkedPowerAssetCode,
// and 12 monthly groups of {Mon}FreeSteamMT, {Mon}FiredSteamMT, {Mon}TotalGenerationMT (apr → mar).
async function getSteamBifurcation(keycloak, plantIds, aopYear) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/steam-bifurcation?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error fetching steam bifurcation data:', e)
    return await Promise.reject(e)
  }
}

// GET /task/jmd/steam-bifurcation/export?plantIds=...&aopYear=...
async function exportSteamBifurcationExcel(
  keycloak,
  plantIds,
  aopYear,
  EXCEL_NAME,
) {
  const queryParams = buildPlantIdsParam(plantIds)
  const url = `${Config.CaseEngineUrl}/task/jmd/steam-bifurcation/export?plantIds=${queryParams}&aopYear=${aopYear}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(
        `Failed to export Excel: ${resp.status} ${resp.statusText}`,
      )
    }
    const blob = await resp.blob()
    const urlBlob = window.URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = urlBlob

    // Extract filename from Content-Disposition header if available
    const contentDisposition = resp.headers.get('content-disposition')
    let downloadFileName = EXCEL_NAME
    if (contentDisposition) {
      const filenameMatch = contentDisposition.match(/filename="?([^";\n]+)"?/i)
      if (filenameMatch && filenameMatch[1]) {
        downloadFileName = filenameMatch[1]
      }
    }

    a.download = downloadFileName
    document.body.appendChild(a)
    a.click()
    a.remove()
    window.URL.revokeObjectURL(urlBlob)

    return { success: true, message: 'Excel exported successfully' }
  } catch (e) {
    console.error('Error exporting steam bifurcation Excel:', e)
    return Promise.reject(e)
  }
}

export default OutputApiService
