import { useState, useMemo, useCallback, useRef } from 'react'
import { Box } from '@mui/material'
import { generateHeaderNames } from 'components/aop-phase-two/common/utilities/generateHeaders'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import ValueFormatterPhaseTwo from 'components/aop-phase-two/common/ValueFormatterPhaseTwo'
import { InputApiService } from 'components/aop-phase-two/services/cpp/jmd/inputApiService'
import { validateRowDataWithRemarks } from 'components/aop-phase-two/common/commonUtilityFunctions'
import AdvanceKendoTable from 'components/aop-phase-two/common/AdvanceKendoTable/index'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { useDebounce } from 'hooks/useDebounce'
import { generateExcelName } from 'components/aop-phase-two/common/utilities/excelNameUtil'

// Static constants — defined at module level so they are never re-created
const MONTH_TO_INDEX = {
  apr: 4,
  may: 5,
  jun: 6,
  jul: 7,
  aug: 8,
  sep: 9,
  oct: 10,
  nov: 11,
  dec: 12,
  jan: 1,
  feb: 2,
  mar: 3,
}

const FUEL_PRIORITY_FIELDS = [
  { field: 'primary', title: 'Primary' },
  { field: 'secondary', title: 'Secondary' },
  { field: 'tertiary', title: 'Tertiary' },
]

const MONTH_FIELDS = [
  'apr',
  'may',
  'jun',
  'jul',
  'aug',
  'sep',
  'oct',
  'nov',
  'dec',
  'jan',
  'feb',
  'mar',
]

const MONTH_BASE_COLUMN_CONFIG = {
  editable: true,
  widthT: 150,
  minWidth: 150,
}

const APPLY_APR_FIELD = 'applyAprToAll'

const capField = (field) => field.charAt(0).toUpperCase() + field.slice(1)

// All non-APR fuel cell fields (11 months x 3 priorities = 33 fields)
const NON_APR_FUEL_NAME_FIELDS = MONTH_FIELDS.filter((mon) => mon !== 'apr')
  .map((mon) =>
    FUEL_PRIORITY_FIELDS.map(({ field }) => `${mon}${capField(field)}FuelName`),
  )
  .flat()

// Copy APR's primary/secondary/tertiary fuels (UUID + display label) into
// every other month. `source` must contain apr* and apr*FuelName fields.
const buildAprCopiedUpdates = (source) => {
  const updates = {}
  MONTH_FIELDS.forEach((mon) => {
    if (mon === 'apr') return
    FUEL_PRIORITY_FIELDS.forEach(({ field }) => {
      const suffix = capField(field)
      updates[`${mon}${suffix}`] = source[`apr${suffix}`]
      updates[`${mon}${suffix}FuelName`] = source[`apr${suffix}FuelName`]
    })
  })
  return updates
}

const AssetFuelPriority = ({ fuelOptions = [], plantFuelMap = {} }) => {
  const keycloak = useSession()
  // State management

  const [modifiedCells, setModifiedCells] = useState({})
  const [loading, setLoading] = useState(false)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { year, screenTitle, jmdSelectedPlants } = dataGridStore
  const AOP_YEAR = year?.selectedYear
  const EXCEL_NAME = generateExcelName(dataGridStore, 'Asset_Fuel_Priority')

  const PLANT_ID_LIST = useMemo(
    () => jmdSelectedPlants?.map((plant) => plant.id) || [],
    [jmdSelectedPlants],
  )
  const headerMap = generateHeaderNames(AOP_YEAR)
  const valueFormat = ValueFormatterPhaseTwo()

  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)

  // Fuel options per plant — same list for every month (months only carry
  // quantities in Fuel Availability). Lookup by cppPlantFkId first (immune to
  // plant-name mismatches across multiple selected plants), plantName as
  // fallback. No fallback to all fuels — empty means the plant has no fuels
  // declared in Fuel Availability.
  const getOptions = useCallback(
    (dataItem) =>
      plantFuelMap[dataItem?.cppPlantFkId] ||
      plantFuelMap[dataItem?.plantName] ||
      [],
    [plantFuelMap],
  )

  // Generate month columns dynamically — memoized so grid doesn't remount on every render
  const MONTH_COLUMNS = useMemo(
    () =>
      MONTH_FIELDS.map((mon) => ({
        ...MONTH_BASE_COLUMN_CONFIG,
        field: mon,
        title: headerMap[MONTH_TO_INDEX[mon]],
        children: FUEL_PRIORITY_FIELDS.map(({ field, title }) => ({
          widthT: 120,
          minWidth: 120,
          type: 'select',
          dynamicOptions: true,
          getOptions,
          displayMode: 'label',
          editable: true,
          showClearOption: true,
          returnFullObject: true,
          keyboardNavigation: true,
          field: `${mon}${field.charAt(0).toUpperCase() + field.slice(1)}FuelName`,
          title,
        })),
      })),
    [getOptions, headerMap],
  )

  // Column definitions — memoized so AdvanceKendoTable doesn't rebuild on unrelated renders
  const columns = useMemo(
    () => [
      {
        field: 'assetName',
        title: 'Asset Name',
        widthT: 150,
        type: 'text',
        editable: false,
        locked: true,
        minWidth: 150,
      },
      // Monthly columns — Apr → Mar (generated, no duplication)
      ...MONTH_COLUMNS,
      {
        field: APPLY_APR_FIELD,
        title: 'Apply Apr to All',
        type: 'checkbox',
        editable: true,
        widthT: 150,
        minWidth: 150,
      },
      {
        field: 'remarks',
        title: 'Remarks',
        widthT: 250,
        type: 'textarea',
        editable: true,
        minWidth: 250,
        locked: true,
        lockPosition: 'right',
      },
    ],
    [MONTH_COLUMNS],
  )

  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  // Snapshots of non-APR month fuels taken when "Apply Apr to All" is checked,
  // restored on uncheck. Kept outside rows so they are never sent to the API.
  const aprSnapshots = useRef({})

  const fetchAssetPriorityData = useCallback(async () => {
    setLoading(true)
    try {
      const res = await InputApiService.getAssetFuelPriority(
        keycloak,
        PLANT_ID_LIST,
        AOP_YEAR,
      )

      const nonFuelAssetType = ['PRDS', 'STG']
      const rawList =
        res?.data?.filter(
          (item) => !nonFuelAssetType.includes(item.assetType),
        ) || []

      if (rawList.length === 0) {
        setRows([])
        setSnackbarOpen(true)
        setSnackbarData({ message: 'No data found', severity: 'info' })
        setLoading(false)
        return
      }

      // API returns UUIDs in fuel fields (aprPrimary, aprSecondary, etc.)
      // Add FuelName fields with labels for display, keep UUID fields as-is for saving
      const rowsWithEditableFlag = rawList.map((row, index) => {
        const transformed = {
          ...row,
          id: row.id || index + 1,
          remarks: row.remarks || '',
          [APPLY_APR_FIELD]: row[APPLY_APR_FIELD] || false,
        }
        MONTH_FIELDS.forEach((mon) => {
          FUEL_PRIORITY_FIELDS.forEach(({ field }) => {
            const fieldName = `${mon}${field.charAt(0).toUpperCase() + field.slice(1)}`
            const fuelNameField = `${fieldName}FuelName`
            const uuid = row[fieldName]
            if (uuid) {
              const option = fuelOptions.find(
                (o) => String(o.value) === String(uuid),
              )
              transformed[fuelNameField] = option ? option.label : ''
            } else {
              transformed[fuelNameField] = ''
            }
          })
        })
        return transformed
      })

      setRows(rowsWithEditableFlag)
      setOriginalRows(rowsWithEditableFlag)
      aprSnapshots.current = {}
    } catch (error) {
      console.error('Error fetching asset fuel priority data:', error)
      setSnackbarOpen(true)
      setSnackbarData({ message: 'Error fetching data', severity: 'error' })
    } finally {
      setLoading(false)
    }
  }, [keycloak, PLANT_ID_LIST, AOP_YEAR, fuelOptions])

  useDebounce(
    () => {
      if (PLANT_ID_LIST?.length && AOP_YEAR && fuelOptions?.length > 0) {
        fetchAssetPriorityData()
        setModifiedCells({})
      }
    },
    1000,
    [PLANT_ID_LIST, AOP_YEAR, fuelOptions?.length, fetchAssetPriorityData],
  )

  // Permissions (adjust as needed)
  const permissions = {
    showAction: true,
    addButton: false,
    deleteButton: false,
    editButton: true,
    saveBtn: true,
    allAction: true,
    showTitleNameBusiness: true,
    titleName: screenTitle?.title,
    showImport: true,
    showExport: true,
    ExcelName: EXCEL_NAME,
    showTitle: true,
  }

  // Save handler with API call
  const saveChanges = async () => {
    setLoading(true)
    const modifiedData = Object.values(modifiedCells)
    if (modifiedData.length == 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No Records to Save!',
        severity: 'info',
      })
      setLoading(false)
      return
    }

    var rawData = Object.values(modifiedCells)
    const data = rawData.filter((row) => row.inEdit)
    if (data.length == 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No Records to Save!',
        severity: 'info',
      })
      setLoading(false)
      return
    }

    // Validate no duplicate fuels within the same month for any modified row
    for (const row of data) {
      for (const mon of MONTH_FIELDS) {
        const primary = row[`${mon}PrimaryFuelName`]
        const secondary = row[`${mon}SecondaryFuelName`]
        const tertiary = row[`${mon}TertiaryFuelName`]

        const selectedFuels = [primary, secondary, tertiary].filter(
          (val) => val && String(val).trim() !== '',
        )
        const uniqueFuels = new Set(selectedFuels)

        if (selectedFuels.length !== uniqueFuels.size) {
          const monthName = mon.charAt(0).toUpperCase() + mon.slice(1)
          setSnackbarOpen(true)
          setSnackbarData({
            message: `Duplicate fuels selected in ${monthName} for asset ${row.assetName || ''}.`,
            severity: 'error',
          })
          setLoading(false)
          return
        }
      }
    }

    // Custom validation: If any row data is updated, remarks must be filled and different from original
    const fieldsToCheck = MONTH_FIELDS.map((mon) =>
      FUEL_PRIORITY_FIELDS.map(
        ({ field }) =>
          `${mon}${field.charAt(0).toUpperCase() + field.slice(1)}FuelName`,
      ),
    ).flat()
    const validationError = validateRowDataWithRemarks(
      data,
      originalRows,
      fieldsToCheck,
      'assetName',
    )

    if (validationError) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: validationError,
        severity: 'error',
      })
      setLoading(false)
      return
    }

    try {
      const payload = modifiedData.map((item) => {
        const { inEdit, ...rest } = item
        // Remove FuelName display fields, keep UUID fields for backend
        const cleanedItem = {
          ...rest,
          financialYear: item.financialYear || AOP_YEAR,
        }
        MONTH_FIELDS.forEach((mon) => {
          FUEL_PRIORITY_FIELDS.forEach(({ field }) => {
            const fuelNameField = `${mon}${field.charAt(0).toUpperCase() + field.slice(1)}FuelName`
            delete cleanedItem[fuelNameField]
          })
        })
        // UI-only fields — never sent to the backend
        delete cleanedItem[APPLY_APR_FIELD]
        delete cleanedItem.nonEditableFields
        return cleanedItem
      })

      // Call PUT /task/asset-fuel-priority to save all modified rows
      await InputApiService.saveAssetFuelPriority(keycloak, payload)

      setModifiedCells({})
      setSnackbarOpen(true)
      setSnackbarData({
        message: `Successfully saved ${modifiedData.length} changes!`,
        severity: 'success',
      })
      fetchAssetPriorityData()
    } catch (error) {
      console.error('Error saving asset fuel priority data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to save changes. Please try again.',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  // Custom item change handler — follows PlantFuelAvailability pattern
  // field is the FuelName field (e.g. aprPrimaryFuelName)
  // Store label in FuelName field for display, UUID in the original field for saving
  const handleCustomItemChange = useCallback(({ dataItem, field, value }) => {
    // "Apply Apr to All" checkbox — copy APR fuels to the other 11 months
    if (field === APPLY_APR_FIELD) {
      const updates = { [field]: value }
      if (value) {
        // Snapshot current non-APR values once so uncheck can restore them
        if (!aprSnapshots.current[dataItem.id]) {
          const snapshot = {}
          NON_APR_FUEL_NAME_FIELDS.forEach((f) => {
            snapshot[f] = dataItem[f]
          })
          MONTH_FIELDS.filter((mon) => mon !== 'apr').forEach((mon) => {
            FUEL_PRIORITY_FIELDS.forEach(({ field: pf }) => {
              const suffix = capField(pf)
              snapshot[`${mon}${suffix}`] = dataItem[`${mon}${suffix}`]
            })
          })
          aprSnapshots.current[dataItem.id] = snapshot
        }
        Object.assign(updates, buildAprCopiedUpdates(dataItem))
        // Lock non-APR fuel cells while the flag is checked
        updates.nonEditableFields = NON_APR_FUEL_NAME_FIELDS
      } else {
        const snapshot = aprSnapshots.current[dataItem.id]
        if (snapshot) {
          Object.assign(updates, snapshot)
          delete aprSnapshots.current[dataItem.id]
        }
        updates.nonEditableFields = undefined
      }

      const applyToRow = (row) =>
        row.id === dataItem.id ? { ...row, ...updates, inEdit: true } : row
      setRows((prev) => prev.map(applyToRow))
      setModifiedCells((prev) => ({
        ...prev,
        [dataItem.id]: {
          ...prev[dataItem.id],
          ...dataItem,
          ...updates,
          inEdit: true,
        },
      }))
      return
    }

    const updates = { [field]: value }
    // If field ends with FuelName, also update the UUID field
    if (field.endsWith('FuelName')) {
      const uuidField = field.replace('FuelName', '')
      let uuidValue = null
      let labelValue = ''
      if (value && typeof value === 'object' && value.value) {
        uuidValue = value.value // UUID for saving
        labelValue = value.label // name for display
      }
      updates[uuidField] = uuidValue
      updates[field] = labelValue

      // While "Apply Apr to All" is checked, an APR edit propagates the same
      // fuel to that priority in every other month
      const aprMatch = field.match(/^apr(Primary|Secondary|Tertiary)FuelName$/)
      if (aprMatch && dataItem[APPLY_APR_FIELD]) {
        const suffix = aprMatch[1]
        MONTH_FIELDS.forEach((mon) => {
          if (mon === 'apr') return
          updates[`${mon}${suffix}`] = uuidValue
          updates[`${mon}${suffix}FuelName`] = labelValue
        })
      }
    }

    setRows((prevRows) =>
      prevRows.map((row) =>
        row.id === dataItem.id ? { ...row, ...updates, inEdit: true } : row,
      ),
    )
    setModifiedCells((prev) => ({
      ...prev,
      [dataItem.id]: {
        ...prev[dataItem.id],
        ...dataItem,
        ...updates,
        inEdit: true,
      },
    }))
  }, [])

  // Handle remark cell click
  const handleRemarkCellClick = (row) => {
    setCurrentRemark(row.remarks || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }

  const handleExcelUpload = async (file) => {
    if (!file) return
    setLoading(true)
    try {
      const response = await InputApiService.importAssetFuelPriorityExcel(
        file,
        keycloak,
        PLANT_ID_LIST,
        AOP_YEAR,
      )

      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Excel file imported successfully!',
          severity: 'success',
        })
        setModifiedCells({})
        await fetchAssetPriorityData()
      } else if (response?.code === 400 && response?.data) {
        try {
          const base64Data = response.data
          const binaryString = window.atob(base64Data)
          const bytes = new Uint8Array(binaryString.length)
          for (let i = 0; i < binaryString.length; i++) {
            bytes[i] = binaryString.charCodeAt(i)
          }
          const blob = new Blob([bytes], {
            type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
          })
          const url = window.URL.createObjectURL(blob)
          const link = document.createElement('a')
          link.href = url
          link.download = `Asset_Fuel_Priority_Errors_${new Date().getTime()}.xlsx`
          document.body.appendChild(link)
          link.click()
          document.body.removeChild(link)
          window.URL.revokeObjectURL(url)

          setSnackbarOpen(true)
          setSnackbarData({
            message:
              response?.message ||
              'Import failed with errors. Please check the downloaded file.',
            severity: 'error',
          })
          await fetchAssetPriorityData()
        } catch (downloadError) {
          console.error('Error downloading error file:', downloadError)
          setSnackbarOpen(true)
          setSnackbarData({
            message: 'Import failed but could not download error file.',
            severity: 'error',
          })
        }
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Failed to import Excel file.',
          severity: 'error',
        })
      }
    } catch (error) {
      console.error('Error uploading Excel file:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: `Failed to import Excel file: ${error.message}`,
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  const handleExport = async () => {
    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Excel download started!',
      severity: 'info',
    })

    try {
      await InputApiService.exportAssetFuelPriorityExcel(
        keycloak,
        PLANT_ID_LIST,
        AOP_YEAR,
        EXCEL_NAME,
      )
      setSnackbarData({
        message: 'Excel download completed successfully!',
        severity: 'success',
      })
    } catch (error) {
      console.error('Error exporting Asset Fuel Priority data:', error)
      setSnackbarData({
        message: 'Excel download failed. Please try again.',
        severity: 'error',
      })
    }
  }
  return (
    <Box>
      <LoaderBackdrop open={!!loading} />
      <AdvanceKendoTable
        columns={columns}
        rows={rows}
        setRows={setRows}
        modifiedCells={modifiedCells}
        setModifiedCells={setModifiedCells}
        title='Asset Wise Fuel Priority'
        permissions={permissions}
        customItemChange={handleCustomItemChange}
        handleRemarkCellClick={handleRemarkCellClick}
        remarkDialogOpen={remarkDialogOpen}
        setRemarkDialogOpen={setRemarkDialogOpen}
        currentRemark={currentRemark}
        setCurrentRemark={setCurrentRemark}
        currentRowId={currentRowId}
        setCurrentRowId={() => {}}
        saveChanges={saveChanges}
        handleExcelUpload={handleExcelUpload}
        handleExport={handleExport}
        snackbarData={snackbarData}
        snackbarOpen={snackbarOpen}
        setSnackbarOpen={setSnackbarOpen}
        setSnackbarData={setSnackbarData}
        groupBy={['plantName', 'assetType']}
      />
    </Box>
  )
}

export default AssetFuelPriority
