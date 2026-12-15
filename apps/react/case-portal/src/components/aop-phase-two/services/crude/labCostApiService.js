import Config from 'consts/index'
import { json } from 'services/request'
import { ImportExportApiService } from '../common/importExportApiService'

export const LabCostApiService = {
  getLabCostData,
  getLabCostCostCenterDropdown,
  saveLabCostData,
  deleteLabCostData,
  exportLabCost,
  importLabCost
}

/**
 * 1) GET API - SP_GetLabCostData
 */
async function getLabCostData(keycloak, year) {
  const url = `${Config.CaseEngineUrl}/task/lab-cost?aopYear=${encodeURIComponent(year || '')}`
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
 * 2) Dropdown API - Lab Cost Cost Center Dropdown
 */
async function getLabCostCostCenterDropdown(keycloak) {
  const url = `${Config.CaseEngineUrl}/task/lab-cost-cost-center-dropdown`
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
 * 3) SAVE API - Insert or Update Lab Cost records
 */
async function saveLabCostData(payload, keycloak, aopYear) {
  const url = `${Config.CaseEngineUrl}/task/lab-cost?aopYear=${encodeURIComponent(aopYear || '')}`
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
    return json(keycloak, resp)
  } catch (e) {
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * 4) DELETE API - Delete Lab Cost transaction by masterId and AOP year
 */
async function deleteLabCostData(keycloak, masterId, year) {
  const url = `${Config.CaseEngineUrl}/task/lab-cost?masterId=${encodeURIComponent(masterId || '')}&aopYear=${encodeURIComponent(year || '')}`
  const headers = {
    Accept: 'application/json',
    'Content-Type': 'application/json',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'DELETE', headers })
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
 * Export to Excel
 */
async function exportLabCost(keycloak, year, excelName) {
  const url = `${Config.CaseEngineUrl}/task/lab-cost-export?aopYear=${encodeURIComponent(year || '')}`
  const headers = {
    'Content-Type': 'application/json',
    Accept: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    Authorization: `Bearer ${keycloak.token}`,
  }
  try {
    const resp = await fetch(url, { method: 'GET', headers })
    if (!resp.ok) {
      throw new Error(`HTTP error! Status: ${resp.status}`)
    }
    const blob = await resp.blob()
    const downloadUrl = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = downloadUrl
    link.setAttribute('download', `${excelName}.xlsx`)
    document.body.appendChild(link)
    link.click()
    link.parentNode.removeChild(link)
    window.URL.revokeObjectURL(downloadUrl)
    return true
  } catch (e) {
    console.log(e)
    return await Promise.reject(e)
  }
}

/**
 * Import Excel
 */
async function importLabCost(keycloak, year, file) {
  return ImportExportApiService.importExcel(
      file,
      keycloak,
      'lab-cost-import',
      {aopYear: year},
    )
}