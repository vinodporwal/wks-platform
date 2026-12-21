import { useEffect, useMemo, useRef, useState } from 'react'
import { Box } from '@mui/material'
import { ExcelExport, ExcelExportColumn } from '@progress/kendo-react-excel-export'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import { validateRowDataWithRemarks } from 'components/aop-phase-two/common/commonUtilityFunctions'
import RowBasedKendoTable from 'components/aop-phase-two/common/RowBasedKendoTable/index'
import { ProductionNormsApiService } from 'components/aop-phase-two/services/pcg/productionNormsApiService'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'

const COLUMNS = [
  { field: 'displayName', title: 'Data Filters', widthT: 300, minWidth: 300, type: 'text', editable: false },
  { field: 'uom', title: 'UOM', widthT: 80, minWidth: 60, type: 'text', editable: false },
  { field: 'targetValue', title: 'Target Value', editable: true, widthT: 120, minWidth: 100, type: 'row-based' },
  { field: 'range', title: 'Range', editable: true, widthT: 120, minWidth: 100, type: 'row-based' },
  { field: 'selection', title: 'Selection', editable: true, widthT: 80, minWidth: 80, type: 'checkbox' },
  { field: 'remarks', title: 'Criteria', widthT: 200, type: 'textarea', editable: false, minWidth: 200, showPlaceholder: false },
  { field: 'dependantAttributeId', title: 'Applicable Utilities & Cat-Chems', widthT: 250, minWidth: 200, type: 'text', editable: false },
]

const FILTER_CONFIG = [
  { id: 1, displayName: 'Sulphur Production', uom: '', targetValue: 'PIMS Sulphur Production (auto fetch from PIMS throughput tab)', range: '+/- 5%', selection: false, remarks: '', utilities: 'Fuel, HP Stam, LP Steam, Oxygen, Power, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: ['targetValue'], type: 'formula-text' },
  { id: 2, displayName: 'AGR C003 Inline/Bypass', uom: '', targetValue: 'Bypass', range: '', selection: false, remarks: '', utilities: 'Fuel, HP Stam, LP Steam, Oxygen, Power, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: [''], type: 'dropdown', options: ['Inline', 'Bypass'] },
  { id: 3, displayName: 'AGR C003 Inline (G330PI400340 A/B/C)', uom: 'kg/cm2g', targetValue: '1.2', range: '', selection: false, remarks: 'Less than target value', utilities: 'Fuel, HP Stam, LP Steam, Oxygen, Power, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: [''], type: 'number1', hideCheckbox: true },
  { id: 4, displayName: 'AGR C003 Inline ( G330FIC400305)', uom: '%', targetValue: '10', range: '', selection: false, remarks: 'more than target value', utilities: 'Fuel, HP Stam, LP Steam, Oxygen, Power, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: [''], type: 'number1', hideCheckbox: true },
  { id: 5, displayName: 'AGR C003 Bypass (G330PI400340 A/B/C)', uom: 'kg/cm2g', targetValue: '1.6', range: '', selection: false, remarks: 'more than target value', utilities: 'Fuel, HP Stam, LP Steam, Oxygen, Power, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: [''], type: 'number1', hideCheckbox: true },
  { id: 6, displayName: 'AGR C003 Bypass (G330FIC400305)', uom: '%', targetValue: '2', range: '', selection: false, remarks: 'Less than target value', utilities: 'Fuel, HP Stam, LP Steam, Oxygen, Power, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: [''], type: 'number1', hideCheckbox: true },
  { id: 7, displayName: 'J1 Acid Gas Flow', uom: 'Nm3/Hr', targetValue: 'Manual input', range: '+/- 500', selection: false, remarks: '', utilities: 'Fuel, HP Stam, LP Steam, Oxygen, Power, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: [], type: 'formula-text' },
  { id: 8, displayName: 'Average J3 Acid Gas H2S Concentration', uom: '%', targetValue: 'Manual input', range: '+/- 2%', selection: false, remarks: '', utilities: 'Fuel, HP Stam, LP Steam, Oxygen, Power, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: [], type: 'formula-text' },
  { id: 9, displayName: 'Incinerator Temperature (G360TIC000157)', uom: 'Deg C', targetValue: '740', range: '', selection: false, remarks: 'more than target value', utilities: 'Fuel, HP Stam, LP Steam, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: ['range'], type: 'number1' },
  { id: 10, displayName: 'Incinerator Temperature (G361TIC000157)', uom: 'Deg C', targetValue: '740', range: '', selection: false, remarks: 'more than target value', utilities: 'Fuel, HP Stam, LP Steam, Return Steam Condensate, BFW', isEditable: true, nonEditableFields: ['range'], type: 'number1' },
  { id: 11, displayName: 'Average O2 Enrichment', uom: '%', targetValue: 'Manual input', range: '+/- 2%', selection: false, remarks: '', utilities: 'Oxygen, Power', isEditable: true, nonEditableFields: [], type: 'formula-text' },
  { id: 12, displayName: 'SWS-1 Sour Water Processing Rate', uom: 'M3/Hr', targetValue: '200', range: '', selection: false, remarks: 'More than target value', utilities: 'LP Steam & Return Steam Condensate', isEditable: true, nonEditableFields: ['range'], type: 'number1' },
  { id: 13, displayName: 'SRU-1 Sulphur production (GSR1PR001)', uom: 'TPD', targetValue: '50', range: '', selection: false, remarks: 'More than target value', utilities: 'LLP N2, LP N2, Instrument Air, DM Water, Utility Water, Plant Air, caustic, CHEM Ammonia, Chem Maxtreat 3223 SJ', isEditable: true, nonEditableFields: ['range'], type: 'number1' },
  { id: 14, displayName: 'SRU-2 Sulphur production (GSR2PR001)', uom: 'TPD', targetValue: '50', range: '', selection: false, remarks: 'More than target value', utilities: 'LLP N2, LP N2, Instrument Air, DM Water, Utility Water, Plant Air, caustic, CHEM Ammonia, Chem Maxtreat 3223 SJ', isEditable: true, nonEditableFields: ['range'], type: 'number1' }
]

const PERMISSIONS = {
  showAction: true, addButton: false, deleteButton: false, editButton: true, saveBtn: true,
  allAction: true, downloadExcelBtnFromUI: false, showExport: true, ExcelName: 'Production_Norms_Configuration',
  showImport: false, showTitleNameBusiness: true, showTitle: true, titleName: 'Configuration',
}

const parseConfig = (config) => {
  if (!config) return null
  try { return typeof config === 'string' ? JSON.parse(config) : config }
  catch { return null }
}

const normalizeOption = (opt) => {
  if (opt && typeof opt === 'object') {
    const resolvedLabel =
      opt.label ??
      opt.lable ??
      opt.Label ??
      opt.Lable ??
      opt.name ??
      opt.value ??
      opt.Value ??
      ''
    const resolvedValue = opt.value ?? opt.Value ?? opt.id ?? resolvedLabel
    return {
      ...opt,
      label: String(resolvedLabel),
      value: resolvedValue,
    }
  }
  return typeof opt === 'string' ? opt.trim() : opt
}

const normalizeOptionList = (arr) =>
  arr
    .map(normalizeOption)
    .filter((opt) => {
      if (opt === null || opt === undefined || opt === '') return false
      if (typeof opt === 'object') {
        return opt.label !== '' || (opt.value !== '' && opt.value !== undefined && opt.value !== null)
      }
      return true
    })

const extractBracketedArrayByKey = (str, keyName) => {
  const keyMatch = new RegExp(`["']?${keyName}["']?\\s*:\\s*`, 'i').exec(str)
  if (!keyMatch) return null

  const startIdx = keyMatch.index + keyMatch[0].length
  if (str[startIdx] !== '[') return null

  let depth = 0
  let inQuote = null
  let escaped = false

  for (let i = startIdx; i < str.length; i++) {
    const ch = str[i]
    if (escaped) {
      escaped = false
      continue
    }
    if (ch === '\\') {
      escaped = true
      continue
    }
    if (inQuote) {
      if (ch === inQuote) inQuote = null
      continue
    }
    if (ch === '"' || ch === "'") {
      inQuote = ch
      continue
    }
    if (ch === '[') {
      depth++
    } else if (ch === ']') {
      depth--
      if (depth === 0) {
        return str.slice(startIdx, i + 1)
      }
    }
  }

  return null
}

const coercePseudoJsonToJson = (raw) => {
  let out = ''
  let i = 0

  // Convert single-quoted string literals to double-quoted JSON strings
  while (i < raw.length) {
    const ch = raw[i]
    if (ch === '"') {
      out += ch
      i++
      while (i < raw.length) {
        const inner = raw[i]
        out += inner
        if (inner === '\\' && i + 1 < raw.length) {
          out += raw[i + 1]
          i += 2
          continue
        }
        i++
        if (inner === '"') break
      }
    } else if (ch === "'") {
      out += '"'
      i++
      while (i < raw.length) {
        const inner = raw[i]
        if (inner === '\\' && i + 1 < raw.length) {
          out += raw[i + 1] === "'" ? "'" : raw[i] + raw[i + 1]
          i += 2
          continue
        }
        if (inner === "'") {
          i++
          break
        }
        out += inner === '"' ? '\\"' : inner
        i++
      }
      out += '"'
    } else {
      out += ch
      i++
    }
  }

  // Quote unquoted object keys outside double-quoted strings (e.g., {label: "Yes", value: "yes"})
  let quotedKeys = ''
  i = 0
  while (i < out.length) {
    const ch = out[i]
    if (ch === '"') {
      quotedKeys += ch
      i++
      while (i < out.length) {
        const inner = out[i]
        quotedKeys += inner
        if (inner === '\\' && i + 1 < out.length) {
          quotedKeys += out[i + 1]
          i += 2
          continue
        }
        i++
        if (inner === '"') break
      }
      continue
    }
    const keySlice = out.slice(i)
    const keyMatch = /^([A-Za-z_$][A-Za-z0-9_$]*)(\s*:)/.exec(keySlice)
    if (keyMatch && (i === 0 || /[\s{,]/.test(out[i - 1]))) {
      quotedKeys += `"${keyMatch[1]}"${keyMatch[2]}`
      i += keyMatch[0].length
      continue
    }
    quotedKeys += ch
    i++
  }

  return quotedKeys
}

const parseRawArray = (rawArray) => {
  if (Array.isArray(rawArray)) {
    return rawArray
  }
  if (typeof rawArray !== 'string') return null

  const trimmed = rawArray.trim()
  if (!trimmed.startsWith('[') || !trimmed.endsWith(']')) return null

  try {
    const parsed = JSON.parse(trimmed)
    if (Array.isArray(parsed)) return parsed
  } catch {
    try {
      const coerced = JSON.parse(coercePseudoJsonToJson(trimmed))
      if (Array.isArray(coerced)) return coerced
    } catch {
      // Fallback for unquoted plain string lists like [Inline, Bypass]
      const inner = trimmed.slice(1, -1).trim()
      if (!inner) return []
      return inner.split(',').map((item) => item.trim().replace(/^['"]|['"]$/g, '').trim())
    }
  }

  return null
}

const parseOptionsArray = (rawArray) => {
  const parsed = parseRawArray(rawArray)
  return parsed ? normalizeOptionList(parsed) : null
}

const normalizeFieldList = (arr) =>
  Array.isArray(arr)
    ? arr.map((field) => String(field ?? '').trim()).filter(Boolean)
    : []

const parseStringFieldArray = (rawArray) => {
  const parsed = parseRawArray(rawArray)
  return parsed ? normalizeFieldList(parsed) : null
}

const resolveArrayFromDependentConfig = (dependentAttributeConfig, keyNames, arrayParser) => {
  if (!dependentAttributeConfig) return null

  if (typeof dependentAttributeConfig === 'string') {
    const trimmed = dependentAttributeConfig.trim()
    if (!trimmed) return null

    try {
      const parsedJson = JSON.parse(trimmed)
      if (parsedJson && typeof parsedJson === 'object' && !Array.isArray(parsedJson)) {
        for (const key of keyNames) {
          const parsedArr = arrayParser(parsedJson[key])
          if (parsedArr) return parsedArr
        }
      }
    } catch {
      // Pseudo-JSON string like "[IsCheckBoxVisible:false,\"options\":[\"option1\" , \"option2\"], nonEditableFields: [\"range\"]]"
    }

    for (const key of keyNames) {
      const rawArrayStr = extractBracketedArrayByKey(trimmed, key)
      if (rawArrayStr) {
        const parsedArr = arrayParser(rawArrayStr)
        if (parsedArr) return parsedArr
      }
    }
    return null
  }

  if (typeof dependentAttributeConfig === 'object') {
    for (const key of keyNames) {
      const parsedArr = arrayParser(dependentAttributeConfig[key])
      if (parsedArr) return parsedArr
    }
  }

  return null
}

const resolveDropdownOptions = (dependentAttributeConfig, fallbackOptions = []) => {
  const resolved = resolveArrayFromDependentConfig(
    dependentAttributeConfig,
    ['options', 'Options'],
    parseOptionsArray,
  )
  if (resolved) return resolved

  return Array.isArray(fallbackOptions) ? normalizeOptionList(fallbackOptions) : []
}

const resolveNonEditableFields = (dependentAttributeConfig, fallbackFields = []) => {
  const resolved = resolveArrayFromDependentConfig(
    dependentAttributeConfig,
    ['nonEditableFields', 'noneditableFields', 'NonEditableFields'],
    parseStringFieldArray,
  )
  if (resolved) return resolved

  return normalizeFieldList(fallbackFields)
}

const resolveHideCheckbox = (dependentAttributeConfig, fallbackHideCheckbox) => {
  if (dependentAttributeConfig) {
    if (typeof dependentAttributeConfig === 'string') {
      const match = dependentAttributeConfig.match(/["']?isCheckBoxVisible["']?\s*:\s*["']?(true|false)["']?/i)
      if (match) {
        return match[1].toLowerCase() === 'false'
      }
    } else if (typeof dependentAttributeConfig === 'object') {
      if (typeof dependentAttributeConfig.isCheckBoxVisible === 'boolean') {
        return !dependentAttributeConfig.isCheckBoxVisible
      }
      if (typeof dependentAttributeConfig.isCheckBoxVisible === 'string') {
        return dependentAttributeConfig.isCheckBoxVisible.toLowerCase() === 'false'
      }
    }
  }
  return Boolean(fallbackHideCheckbox)
}

const formatDate = (val) => {
  if (!val) return val
  const d = new Date(val)
  if (isNaN(d.getTime())) return val
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

const Configuration = ({ startDate, endDate, refreshData }) => {
  const keycloak = useSession()
  const { plantObject, year, siteObject } = useSelector((state) => state.dataGridStore)

  const PLANT_ID = plantObject?.id
  const AOP_YEAR = year?.selectedYear
  const [modifiedCells, setModifiedCells] = useState({})
  const [loading, setLoading] = useState(false)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  const [customModifiedCells, setCustomModifiedCells] = useState({})
  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)
  const PLANT_NAME = plantObject?.name?.toLowerCase()
  const SITE_NAME = siteObject?.name?.toLowerCase()

  const isDropdownDisable = useMemo(() => {
    if (['dta', 'sez'].includes(SITE_NAME) && ['sru'].includes(PLANT_NAME)) {
      return true;
    }
    return false;
  }, [SITE_NAME, PLANT_NAME])

  const showSnackbar = (message, severity = 'info', autoHide = true) => {
    setSnackbarOpen(true)
    setSnackbarData({ message, severity, autoHide })
  }

  useEffect(() => {
    if (PLANT_ID && AOP_YEAR) fetchConfigurationData()
  }, [PLANT_ID, AOP_YEAR, refreshData])

  const fetchConfigurationData = async () => {
    setLoading(true)
    try {
      const apiRes = await ProductionNormsApiService.getConfigurationData(keycloak, PLANT_ID, AOP_YEAR)

      const res = apiRes?.length ? apiRes.map((apiItem, index) => {
        const configItem = FILTER_CONFIG.find(d => [apiItem.displayName, apiItem.productName].includes(d.displayName)) || {}
        const fallbackHideCheckbox =
          apiItem.hideCheckbox ??
          apiItem.hideCheckBox ??
          configItem.hideCheckbox ??
          configItem.hideCheckBox ??
          false
          
        const hideCheckbox = resolveHideCheckbox(apiItem.dependentAttributeConfig, fallbackHideCheckbox)
        const fallbackOptions =
          Array.isArray(apiItem.options) && apiItem.options.length
            ? apiItem.options
            : (configItem.options || [])
        const resolvedOptions = resolveDropdownOptions(apiItem.dependentAttributeConfig, fallbackOptions)
        const apiNonEditableFields = resolveNonEditableFields(
          apiItem.dependentAttributeConfig,
          Array.isArray(apiItem.nonEditableFields) ? apiItem.nonEditableFields : [],
        )
        const isApiNonEditable =
          apiItem.isEditable === false || apiItem.isEditable === 'false' || apiItem.isEditable === 0

        return {
          ...configItem, ...apiItem,
          hideCheckbox,
          hideCheckBox: hideCheckbox,
          isEditable: true,
          isApiEditable: !isApiNonEditable,
          nonEditableFields: isApiNonEditable
            ? Array.from(new Set([...apiNonEditableFields, 'targetValue', 'range', 'remarks']))
            : apiNonEditableFields,
          editableFields: isApiNonEditable
            ? ['selection']
            : undefined,
          type: configItem.type || 'number1',
          dataType: apiItem.dataType || configItem.type || 'number1',
          options: resolvedOptions
        }
      }) : FILTER_CONFIG

      if (!res.length) {
        showSnackbar('No data found')
        setLoading(false)
        setRows([])
        setOriginalRows([])
        return
      }

      let formattedData = res.map((item, index) => {
        const config = parseConfig(item.config)
        const mappingKeys = config?.valueMapping ? Object.keys(config.valueMapping) : []
        const type = item.dataType || item.type || (mappingKeys.length ? 'dropdown' : undefined)
        const isTargetDropdown = ['dropdown', 'select'].includes(String(type || '').toLowerCase())
        const nonEditableFields = isTargetDropdown
          ? Array.from(new Set([...(item.nonEditableFields || []), 'range']))
          : item.nonEditableFields

        return {
          ...item,
          config, type,
          nonEditableFields,
          options: item.options?.length ? item.options : mappingKeys,
          remarks: item.remarks || '',
          id: item.id || index + 1,
          attributeValue: ['date', 'datetime'].includes(type) ? formatDate(item.attributeValue) : item.attributeValue,
          allowNegative: item.allowNegative,
          selection: item.selection?.toLowerCase() === 'true' ? true : false
        }
      })

      const inlineBypassRow = formattedData.find(row => row.displayName === 'AGR C003 Inline/Bypass')
      if (inlineBypassRow && !isDropdownDisable) {
        const value = inlineBypassRow.targetValue
        formattedData = formattedData.map(row => {
          if (row.displayName !== 'AGR C003 Inline/Bypass') {
            const isInline = row.displayName?.includes('AGR C003 Inline')
            const isBypass = row.displayName?.includes('AGR C003 Bypass')
            if (isInline || isBypass) {
              return { ...row, isEditable: row.isApiEditable === false ? false : value === (isInline ? 'Inline' : 'Bypass'), hideCheckbox: true }
            }
          }
          return row
        })
      }

      setRows(formattedData)
      setOriginalRows(formattedData)
      setLoading(false)
    } catch (error) {
      console.error('Error fetching data:', error)
      showSnackbar('Error fetching data', 'error')
      setLoading(false)
    }
  }

  const saveChanges = async () => {
    const modifiedData = Object.values(modifiedCells)
    const dataToSave = modifiedData.filter((row) => row.inEdit)
    if (!dataToSave.length) return showSnackbar('No Records to Save!')

    // const validationError = validateRowDataWithRemarks(
    //   dataToSave.filter((item) => item.isEditable),
    //   originalRows,
    //   ['targetValue', 'range', 'selection'],
    //   'displayName'
    // )

    // if (validationError) return showSnackbar(validationError, 'error')

    setLoading(true)

    const payload = modifiedData.map((rest) => ({
      ...rest,
      isEditable: rest.isApiEditable !== undefined ? rest.isApiEditable : rest.isEditable,
    }))

    try {
      const response = await ProductionNormsApiService.saveConfigurationData(keycloak, AOP_YEAR, payload, PLANT_ID)
      setModifiedCells({})

      showSnackbar(`Successfully saved ${modifiedData.length} changes!`, 'success')
      if (response?.code === 422) {
        setTimeout(() => showSnackbar(response.message || 'Validation error occurred.', 'error', false), 1000)
      }
      await fetchConfigurationData()
    } catch (error) {
      console.error('Error saving data:', error)
      showSnackbar('Failed to save changes. Please try again.', 'error')
      setLoading(false)
    }
  }

  const handleExcelUpload = async (file) => {
    if (!file) return
    setLoading(true)
    try {
      const response = await ProductionNormsApiService.importConfigurationExcel(file, keycloak, PLANT_ID, AOP_YEAR)

      if (response?.code === 200) {
        showSnackbar(response.message || 'Excel file imported successfully!', 'success')
        await fetchConfigurationData()
      } else if (response?.code === 400 && response?.data) {
        downloadErrorExcel(response.data)
        showSnackbar(response.message || 'Import failed with errors. Please check the downloaded file.', 'error')
        await fetchConfigurationData()
      } else {
        showSnackbar(response?.message || 'Failed to import Excel file.', 'error')
      }
    } catch (error) {
      showSnackbar(`Failed to import Excel file: ${error.message}`, 'error')
    } finally {
      setLoading(false)
    }
  }

  const downloadErrorExcel = (base64Data) => {
    try {
      const binaryString = window.atob(base64Data)
      const bytes = new Uint8Array(binaryString.length)
      for (let i = 0; i < binaryString.length; i++) bytes[i] = binaryString.charCodeAt(i)

      const blob = new Blob([bytes], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' })
      const url = window.URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `Configuration_Errors_${Date.now()}.xlsx`
      document.body.appendChild(link)
      link.click()
      link.remove()
      window.URL.revokeObjectURL(url)
    } catch (e) {
      console.error('Error downloading error file:', e)
    }
  }

  const excelExportRef = useRef(null)

  const exportRows = useMemo(
    () =>
      rows.map((row) => ({
        ...row,
        selection: row.hideCheckbox ? 'N/A' : 'Yes',
      })),
    [rows],
  )

  const handleExport = () => {
    if (!excelExportRef.current) return
    showSnackbar('Excel download started!')
    try {
      const options = excelExportRef.current.workbookOptions()
      const border = { size: 1, color: '#000000' }
      options?.sheets?.forEach((sheet) => {
        sheet.columns = COLUMNS.map((c) => ({ width: c.widthT || c.minWidth || 120 }))
        sheet.rows?.forEach((row, rIdx) => {
          row.cells?.forEach((cell) => {
            cell.borderTop = border
            cell.borderBottom = border
            cell.borderLeft = border
            cell.borderRight = border
            if (rIdx === 0 || row.type === 'header') {
              cell.bold = true
              cell.background = '#DFDFDF'
              cell.color = '#000000'
              cell.textAlign = 'center'
            }
          })
        })
      })
      excelExportRef.current.save(options)
      showSnackbar('Excel download completed successfully!', 'success')
    } catch (error) {
      showSnackbar('Excel download failed. Please try again.', 'error')
    }
  }

  const handleCustomItemChange = ({ dataItem, field, value }, setRowsCallback) => {
    if (isDropdownDisable) return
    if (!['targetValue', 'range'].includes(field)) return

    if (dataItem.displayName === 'AGR C003 Inline/Bypass' && field === 'targetValue') {
      setRowsCallback((currentRows) => currentRows.map((row) => {
        if (row.displayName !== 'AGR C003 Inline/Bypass') {
          const isInline = row.displayName?.includes('AGR C003 Inline')
          const isBypass = row.displayName?.includes('AGR C003 Bypass')
          if (isInline || isBypass) {
            return { ...row, isEditable: row.isApiEditable === false ? false : value === (isInline ? 'Inline' : 'Bypass'), hideCheckbox: true }
          }
        }
        return row
      }))
    }
  }
  return (
    <Box>
      <LoaderBackdrop open={loading} />
      <ExcelExport
        data={exportRows}
        fileName={`${PERMISSIONS.ExcelName}_${AOP_YEAR}.xlsx`}
        ref={excelExportRef}
      >
        {COLUMNS.map((col) => (
          <ExcelExportColumn key={col.field} field={col.field} title={col.title} />
        ))}
      </ExcelExport>
      <RowBasedKendoTable
        columns={COLUMNS}
        rows={rows}
        setRows={setRows}
        modifiedCells={modifiedCells}
        setModifiedCells={setModifiedCells}
        title={PERMISSIONS.showTitle ? PERMISSIONS.titleName : ''}
        permissions={{ ...PERMISSIONS, ExcelName: `${PERMISSIONS.ExcelName}_${AOP_YEAR}` }}
        handleRemarkCellClick={(row) => { setCurrentRemark(row.remarks || ''); setCurrentRowId(row.id); setRemarkDialogOpen(true) }}
        remarkDialogOpen={remarkDialogOpen}
        setRemarkDialogOpen={setRemarkDialogOpen}
        currentRemark={currentRemark}
        setCurrentRemark={setCurrentRemark}
        currentRowId={currentRowId}
        setCurrentRowId={setCurrentRowId}
        saveChanges={saveChanges}
        handleExcelUpload={handleExcelUpload}
        handleExport={handleExport}
        snackbarData={snackbarData}
        snackbarOpen={snackbarOpen}
        setSnackbarOpen={setSnackbarOpen}
        setSnackbarData={setSnackbarData}
        customItemChange={handleCustomItemChange}
        externalCustomModifiedCells={customModifiedCells}
        externalSetCustomModifiedCells={setCustomModifiedCells}
        pagable={false}
        paginationConfig={{ threshold: 100, buttonCount: 5, pageSizes: [10, 20, 50, 100], defaultPageSize: 100 }}
      />
    </Box>
  )
}

export default Configuration
