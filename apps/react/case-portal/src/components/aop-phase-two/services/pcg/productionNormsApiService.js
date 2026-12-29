import Config from 'consts/index'

import { ImportExportApiService } from '../common/importExportApiService'
import { json } from 'services/request'

export const ProductionNormsApiService = {
  // Configuration APIs
  getConfigurationData,
  saveConfigurationData,
  importConfigurationExcel,
  exportConfigurationExcel,

  // Constants APIs
  getConstantsData,
  saveConstantsData,
  importConstantsExcel,
  exportConstantsExcel,

  // Norm Calculation API
  loadButtonNormCalculation,

  //Manual entry
  getManualEntry,
  saveManualEntry,

  // Generic Import/Export helpers
  saveExcelData,
  exportExcelData,

  // PIMS Throughput APIs
  savePIMSThroughputData,
  getPIMSThroughputData,
  importPIMSThroughputExcel,
  exportPIMSThroughputExcel,

  // Target Gasifier Operation APIs
  saveTargetGasifierOperationData,
  getTargetGasifierOperationData,
  importTargetGasifierOperationExcel,
  exportTargetGasifierOperationExcel,

  // Gasifier Filter Dropdown and Target Gasifier Filters APIs
  getGasifierDropdownAopBasis,
  getTargetGasifierFilters,
  saveTargetGasifierFilters,

  // Gasifier Target Actual DAF Throughput APIs
  getTargetActualDafThroughtFilter,
  saveTargetActualDafThroughtFilter,

  // Gasifier O2/DAF Filter APIs
  getGasifierO2DafFilter,
  saveGasifierO2DafFilter,

  // Configuration Execution & Norms Historian APIs
  getConfigurationExecutionDetails,
  getProductionVolDataBasisPe,

  //
  getTcgOnlineofflineData,
  saveTcgOnlineoffline,
  getTcgOnlineofflineDropdownData,
  getTcgOnlineofflineDropdownParameterWiseData,
}

// ========================|| Configuration APIs ||=====================================//
/**
 * Get Production Norms Configuration data
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} Configuration data
 */
async function getConfigurationData(keycloak, plantId, year) {
  const url = `${Config.CaseEngineUrl}/task/norm-basis-filters?aopYear=${year}&plantId=${plantId}`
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
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * Save Production Norms Configuration data
 * @param {Object} keycloak - Keycloak session
 * @param {string} year - AOP Year
 * @param {Array} payload - Data to save
 * @param {string} plantId - Plant ID
 * @returns {Promise} Save response
 */
async function saveConfigurationData(keycloak, year, payload, plantId) {
  const url = `${Config.CaseEngineUrl}/task/norm-basis-filters?aopYear=${year}&plantId=${plantId}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  const body = JSON.stringify(payload)
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body,
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    const result = await json(keycloak, resp)
    return result || { success: true }
  } catch (e) {
    console.log(e)
    return await Promise.reject(e)
  }
}

// ======================= IMPORT AND EXPORT
/**
 * Import Configuration Excel file
 * @param {File} file - Excel file
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} Import response
 */
async function importConfigurationExcel(file, keycloak, plantId, year) {
  return ImportExportApiService.saveExcelData(
    file,
    keycloak,
    'vgoht/production-norms/configuration/import',
    plantId,
    year,
  )
}

/**
 * Export Configuration Excel file
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} Export response
 */
async function exportConfigurationExcel(keycloak, plantId, year) {
  return ImportExportApiService.exportExcelData(keycloak, {
    endpoint: `vgoht/production-norms/configuration/export/${plantId}/${year}`,
    queryParams: {},
    fileName: `VGOHT_Production_Norms_Configuration_${year}.xlsx`,
    method: 'GET',
  })
}

// ===================== || GENERIC EXCEL IMPORT FUNCTION || ===================== //
/**
 * Generic function to upload Excel file to any Production Norms endpoint
 * @param {File} file - The Excel file to upload
 * @param {Object} keycloak - Keycloak session object
 * @param {string} endpoint - The API endpoint base path (e.g., 'vgoht/norms-basis/constant/import')
 * @param {Object} queryParams - Query parameters (plantFKId, year, etc.) - will be sent as form fields
 * @returns {Promise} API response
 */
async function saveExcelData(file, keycloak, endpoint, queryParams = {}) {
  const url = `${Config.CaseEngineUrl}/task/${endpoint}`

  const formData = new FormData()
  formData.append('file', file)

  // Append all query parameters as form fields
  Object.keys(queryParams).forEach((key) => {
    formData.append(key, queryParams[key])
  })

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
    if (!resp.ok) {
      throw new Error(
        `Failed to import data: ${resp.status} ${resp.statusText}`,
      )
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error(`Error importing Excel data to ${endpoint}:`, e)
    return Promise.reject(e)
  }
}

// ===================== || GENERIC EXCEL EXPORT FUNCTION || ===================== //
/**
 * Generic function to export Excel file from backend
 * @param {Object} keycloak - Keycloak session object
 * @param {string} endpoint - The API endpoint base path (e.g., 'vgoht/norms-basis/constant/export')
 * @param {Object} queryParams - Query parameters (plantFKId, year, etc.)
 * @param {string} fileName - Downloaded file name
 * @returns {Promise} Success/error response
 */
async function exportExcelData(keycloak, endpoint, queryParams = {}, fileName) {
  const queryString = new URLSearchParams(queryParams).toString()
  const url = queryString
    ? `${Config.CaseEngineUrl}/task/${endpoint}?${queryString}`
    : `${Config.CaseEngineUrl}/task/${endpoint}`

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
    let downloadFileName = fileName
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
    console.error(`Error exporting Excel from ${endpoint}:`, e)
    return Promise.reject(e)
  }
}

// ========================|| Constants APIs ||=====================================//
/**
 * Get Production Norms Constants data
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} Constants data
 */
async function getConstantsData(keycloak, plantId, year) {
  const url = `${Config.CaseEngineUrl}/task/vgoht/norms-basis/constant?year=${year}&plantFKId=${plantId}`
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
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * Save Production Norms Constants data
 * @param {Object} keycloak - Keycloak session
 * @param {string} year - AOP Year
 * @param {string} plantId - Plant ID
 * @param {string} siteId - Site ID
 * @param {string} periodFrom - Period start date
 * @param {string} periodTo - Period end date
 * @param {Array} payload - Data to save
 * @returns {Promise} Save response
 */
async function saveConstantsData(
  keycloak,
  year,
  plantId,
  siteId,
  periodFrom,
  periodTo,
  payload,
) {
  const url = `${Config.CaseEngineUrl}/task/vgoht/norms-basis/constant?year=${year}&plantFKId=${plantId}&siteId=${siteId}&periodFrom=${periodFrom}&periodTo=${periodTo}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  const body = JSON.stringify(payload)
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body,
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    const result = await json(keycloak, resp)
    return result || { success: true }
  } catch (e) {
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * Import Constants Excel file
 * @param {File} file - Excel file
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @param {string} periodFrom - Period start date
 * @param {string} periodTo - Period end date
 * @returns {Promise} Import response
 */
async function importConstantsExcel(
  file,
  keycloak,
  plantId,
  year,
  periodFrom,
  periodTo,
) {
  return saveExcelData(file, keycloak, 'vgoht/norms-basis/constant/import', {
    year: year,
    plantFKId: plantId,
    periodFrom: periodFrom,
    periodTo: periodTo,
  })
}

/**
 * Export Constants Excel file
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} Export response
 */
async function exportConstantsExcel(keycloak, plantId, year, fileName) {
  return exportExcelData(
    keycloak,
    'vgoht/norms-basis/constant/export',
    { year: year, plantFKId: plantId },
    fileName || `PCG_Production_Norms_Constants_${year}.xlsx`,
  )
}

// ========================|| Norm Calculation API ||=====================================//
/**
 * Load Button Norm Calculation
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} aopYear - AOP Year
 * @param {string} siteId - Site ID
 * @param {string} periodFrom - Period start date
 * @param {string} periodTo - Period end date
 * @returns {Promise} Norm calculation response
 */
async function loadButtonNormCalculation(
  keycloak,
  plantId,
  aopYear,
  siteId,
  periodFrom,
  periodTo,
) {
  const url = `${Config.CaseEngineUrl}/task/vgoht/load-button-norm-calculation?plantId=${plantId}&aopYear=${aopYear}&siteId=${siteId}&periodFrom=${periodFrom}&periodTo=${periodTo}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, {
      method: 'GET',
      headers,
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    const result = await json(keycloak, resp)
    return result || { success: true }
  } catch (e) {
    console.log(e)
    return await Promise.reject(e)
  }
}

// ========================|| Manual Entry API ||=====================================//
/**
 * Get Manual Entry data for Production Norms
 * @param {Object} keycloak - Keycloak session
 * @param {string} year - AOP Year
 * @param {string} plantFKId - Plant ID
 * @param {string} type - Configuration type
 * @param {string} version - Version (optional)
 * @returns {Promise} Manual entry data
 */
async function getManualEntry(keycloak, year, plantFKId, type, version = '') {
  const url = `${Config.CaseEngineUrl}/task/production-norms-by-type?year=${year}&plantFKId=${plantFKId}&type=${type}${version ? `&version=${version}` : ''}`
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
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * Save Manual Entry data for Production Norms
 * @param {Object} keycloak - Keycloak session
 * @param {string} year - AOP Year
 * @param {string} plantFKId - Plant ID
 * @param {Array} payload - Data to save (list of ConfigurationDTO)
 * @param {string} version - Version (optional)
 * @returns {Promise} Save response
 */
async function saveManualEntry(
  keycloak,
  year,
  plantFKId,
  payload,
  version = '',
) {
  const url = `${Config.CaseEngineUrl}/task/production-norms?year=${year}&plantFKId=${plantFKId}${version ? `&version=${version}` : ''}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  const body = JSON.stringify(payload)
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body,
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.log(e)
    return await Promise.reject(e)
  }
}

// ========================|| PIMS Throughput APIs ||=====================================//
/**
 * Get PIMS Throughput data
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} PIMS Throughput data
 */
async function getPIMSThroughputData(keycloak, plantId, year) {
  const url = `${Config.CaseEngineUrl}/task/pims-throughput?plantId=${plantId}&aopYear=${year}`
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
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * Save PIMS Throughput data
 * @param {Object} keycloak - Keycloak session
 * @param {string} year - AOP Year
 * @param {Array} payload - Data to save
 * @param {string} plantId - Plant ID
 * @param {string} siteId - Site ID
 * @param {string} periodFrom - Period start date
 * @param {string} periodTo - Period end date
 * @returns {Promise} Save response
 */
async function savePIMSThroughputData(
  keycloak,
  year,
  payload,
  plantId,
  siteId,
  periodFrom,
  periodTo,
) {
  const url = `${Config.CaseEngineUrl}/task/pims-throughput?plantId=${plantId}&aopYear=${year}&siteId=${siteId}&periodFrom=${periodFrom}&periodTo=${periodTo}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  const body = JSON.stringify(payload)
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body,
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    const result = await json(keycloak, resp)
    return result || { success: true }
  } catch (e) {
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * Import PIMS Throughput Excel file
 * @param {File} file - Excel file
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} Import response
 */
async function importPIMSThroughputExcel(file, keycloak, plantId, year) {
  return ImportExportApiService.saveExcelData(
    file,
    keycloak,
    'production-norms/pims-throughput/import',
    plantId,
    year,
  )
}

/**
 * Export PIMS Throughput Excel file
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} Export response
 */
async function exportPIMSThroughputExcel(keycloak, plantId, year) {
  return ImportExportApiService.exportExcelData(keycloak, {
    endpoint: `production-norms/pims-throughput/export/${plantId}/${year}`,
    queryParams: {},
    fileName: `Production_Norms_PIMS_Throughput_${year}.xlsx`,
    method: 'GET',
  })
}

// ======================= Target Gasifier Operation APIs =======================//
/**
 * Get Target Gasifier Operation data
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} Target Gasifier Operation data
 */
async function getTargetGasifierOperationData(keycloak, plantId, year) {
  const url = `${Config.CaseEngineUrl}/task/production-range?year=${year}&plantId=${plantId}`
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
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * Save Target Gasifier Operation data
 * @param {Object} keycloak - Keycloak session
 * @param {string} year - AOP Year
 * @param {Array} payload - Data to save
 * @param {string} plantId - Plant ID
 * @returns {Promise} Save response
 */
async function saveTargetGasifierOperationData(
  keycloak,
  year,
  payload,
  plantId,
) {
  const url = `${Config.CaseEngineUrl}/task/production-norms?year=${year}&plantFKId=${plantId}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  const body = JSON.stringify(payload)
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body,
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    const result = await json(keycloak, resp)
    return result || { success: true }
  } catch (e) {
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * Import Target Gasifier Operation Excel file
 * @param {File} file - Excel file
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @returns {Promise} Import response
 */
async function importTargetGasifierOperationExcel(
  file,
  keycloak,
  plantId,
  year,
) {
  return saveExcelData(file, keycloak, 'production-range-import', {
    year: year,
    plantId: plantId,
    isMinMax: true,
  })
}

/**
 * Export Target Gasifier Operation Excel file
 * @param {Object} keycloak - Keycloak session
 * @param {string} plantId - Plant ID
 * @param {string} year - AOP Year
 * @param {string} fileName - File name
 * @returns {Promise} Export response
 */
async function exportTargetGasifierOperationExcel(
  keycloak,
  plantId,
  year,
  fileName,
) {
  return ImportExportApiService.exportExcelData(keycloak, {
    endpoint: `production-range-export?year=${year}&plantId=${plantId}`,
    queryParams: {},
    fileName:
      fileName || `Production_Norms_Target_Gasifier_Operation_${year}.xlsx`,
    method: 'GET',
  })
}

/**
 * Get Gasifier Filter Dropdown AOP Basis
 * GET /task/gasifier-filter-dropdown-aop-basis?plantId=&aopYear=
 */
async function getGasifierDropdownAopBasis(keycloak, plantId, aopYear) {
  const url = `${Config.CaseEngineUrl}/task/gasifier-filter-dropdown-aop-basis?plantId=${plantId}&aopYear=${aopYear}`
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
    console.error('Error in getGasifierDropdownAopBasis:', e)
    return Promise.reject(e)
  }
}

/**
 * Get Target Gasifier Filters
 * GET /task/target-gasifier-filters?plantId=&aopYear=
 */
async function getTargetGasifierFilters(keycloak, plantId, aopYear) {
  const url = `${Config.CaseEngineUrl}/task/target-gasifier-filters?plantId=${plantId}&aopYear=${aopYear}`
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
    console.error('Error in getTargetGasifierFilters:', e)
    return Promise.reject(e)
  }
}

/**
 * Save Target Gasifier Filters
 * POST /task/target-gasifier-filters?year=
 */
async function saveTargetGasifierFilters(keycloak, year, payload) {
  const url = `${Config.CaseEngineUrl}/task/target-gasifier-filters?year=${year}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body: JSON.stringify(payload),
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error in saveTargetGasifierFilters:', e)
    return Promise.reject(e)
  }
}

/**
 * Get Gasifier Target Actual DAF Throughput Filter
 * GET /task/gasifier-target-actual-daf-throughput?plantId=&aopYear=
 */
async function getTargetActualDafThroughtFilter(keycloak, plantId, aopYear) {
  const url = `${Config.CaseEngineUrl}/task/gasifier-target-actual-daf-throughput?plantId=${plantId}&aopYear=${aopYear}`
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
    console.error('Error in getTargetActualDafThroughtFilter:', e)
    return Promise.reject(e)
  }
}

/**
 * Save Gasifier Target Actual DAF Throughput Filter
 * POST /task/gasifier-target-actual-daf-throughput?year=
 */
async function saveTargetActualDafThroughtFilter(keycloak, year, payload) {
  const url = `${Config.CaseEngineUrl}/task/gasifier-target-actual-daf-throughput?year=${year}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body: JSON.stringify(payload),
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error in saveTargetActualDafThroughtFilter:', e)
    return Promise.reject(e)
  }
}

/**
 * Get Gasifier O2/DAF Filter
 * GET /task/gasifier-o2-daf-filter?plantId=&aopYear=
 */
async function getGasifierO2DafFilter(keycloak, plantId, aopYear) {
  const url = `${Config.CaseEngineUrl}/task/gasifier-o2-daf-filter?plantId=${plantId}&aopYear=${aopYear}`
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
    console.error('Error in getGasifierO2DafFilter:', e)
    return Promise.reject(e)
  }
}

/**
 * Save Gasifier O2/DAF Filter
 * POST /task/gasifier-o2-daf-filter?year=
 */
async function saveGasifierO2DafFilter(keycloak, year, payload) {
  const url = `${Config.CaseEngineUrl}/task/gasifier-o2-daf-filter?year=${year}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body: JSON.stringify(payload),
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error in saveGasifierO2DafFilter:', e)
    return Promise.reject(e)
  }
}

async function getTcgOnlineofflineData(keycloak, plantId, aopYear) {
  const url = `${Config.CaseEngineUrl}/task/tgc-on-transaction?plantId=${plantId}&aopYear=${aopYear}`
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
    console.error('Error in getTcgOnlineofflineData:', e)
    return Promise.reject(e)
  }
}
async function saveTcgOnlineoffline(keycloak, year, plantId, payload) {
  const url = `${Config.CaseEngineUrl}/task/tgc-on-transaction?aopYear=${year}&plantId=${plantId}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, {
      method: 'POST',
      headers,
      body: JSON.stringify(payload),
    })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    return json(keycloak, resp)
  } catch (e) {
    console.error('Error in TCG Online Offline:', e)
    return Promise.reject(e)
  }
}
async function getTcgOnlineofflineDropdownData(keycloak, plantId, aopYear) {
  const url = `${Config.CaseEngineUrl}/task/tgc-on-dropdown?plantId=${plantId}&aopYear=${aopYear}`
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
    console.error('Error in getTcgOnlineofflineData:', e)
    return Promise.reject(e)
  }
}

async function getTcgOnlineofflineDropdownParameterWiseData(
  keycloak,
  plantId,
  aopYear,
) {
  const url = `${Config.CaseEngineUrl}/task/tgc-on-dropdown-parameter-wise?plantId=${plantId}&aopYear=${aopYear}`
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
    console.error(
      'Error in getTcgOnlineofflineDropdownParameterWiseData:',
      e,
    )
    return Promise.reject(e)
  }
}

/**
 * Get Configuration Execution Details (StartDate, EndDate)
 * GET /task/configuration-execution?plantId=&year=
 */
async function getConfigurationExecutionDetails(keycloak, plantId, aopYear) {
  const url = `${Config.CaseEngineUrl}/task/configuration-execution?plantId=${encodeURIComponent(plantId)}&year=${encodeURIComponent(aopYear)}`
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
    console.error('Error in getConfigurationExecutionDetails:', e)
    return Promise.reject(e)
  }
}

/**
 * Get Production Volume / Norms Historian Basis Data
 * GET /task/data-set-norms-historian?plantId=&year=&type=&periodFrom=&periodTo=
 */
async function getProductionVolDataBasisPe(
  keycloak,
  reportType,
  periodFrom,
  periodTo,
  mode,
  plantId,
  aopYear,
) {
  let url = `${Config.CaseEngineUrl}/task/data-set-norms-historian?plantId=${encodeURIComponent(plantId)}&year=${encodeURIComponent(aopYear)}&type=${encodeURIComponent(reportType)}`
  if (periodFrom !== undefined && periodFrom !== null) {
    url += `&periodFrom=${encodeURIComponent(periodFrom)}`
  }
  if (periodTo !== undefined && periodTo !== null) {
    url += `&periodTo=${encodeURIComponent(periodTo)}`
  }
  if (mode !== undefined && mode !== null) {
    url += `&mode=${encodeURIComponent(mode)}`
  }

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
    console.error('Error in getProductionVolDataBasisPe:', e)
    return Promise.reject(e)
  }
}
