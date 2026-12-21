import { useState, useEffect, useCallback, useMemo, useRef } from 'react'
import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import AdvanceKendoTable from '../../common/AdvanceKendoTable/index'
import { ShutdownPlanApiService } from '../../services/polyester/shutdownPlanApiService'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { generateExcelName } from '../../common/utilities/excelNameUtil'
import { downloadBase64Excel } from '../../common/utilities/downloadBase64Excel'
import { calculateMonthDuration } from 'components/aop-phase-two/common/utilities/durationHelpers'
import { validateRowDataWithRemarks } from 'components/aop-phase-two/common/commonUtilityFunctions'
import { ProposedAopApiService } from 'components/aop-phase-two/services/polyester/proposed-aop-api-service'

// ─── Constants ────────────────────────────────────────────────────────────────
const MAINTENANCE_TYPE = 'Shutdown'

// ─── Helpers ──────────────────────────────────────────────────────────────────

// ─── Month options (April → March fiscal order) ───────────────────────────────
const MONTH_OPTIONS = [
  'April',
  'May',
  'June',
  'July',
  'August',
  'September',
  'October',
  'November',
  'December',
  'January',
  'February',
  'March',
]

/** Add IST (+5:30) offset to a Date before sending to API */
function addTimeOffset(dateTime) {
  if (!dateTime) return null
  const date = new Date(dateTime)
  date.setUTCHours(date.getUTCHours() + 5)
  date.setUTCMinutes(date.getUTCMinutes() + 30)
  return date
}

/**
 * Compute duration from start/end dates if not manually set.
 * Returns "HH.MM" string e.g. "10.30".
 */
function findDuration(row) {
  if (row.durationInHrs) return row.durationInHrs
  if (row.maintStartDateTime && row.maintEndDateTime) {
    const start = new Date(row.maintStartDateTime)
    const end = new Date(row.maintEndDateTime)
    if (!isNaN(start.getTime()) && !isNaN(end.getTime())) {
      const mins = (end - start) / (1000 * 60)
      const hours = Math.floor(mins / 60)
      const minutes = mins % 60
      return `${hours}.${Math.round(minutes).toString().padStart(2, '0')}`
    }
  }
  return ''
}

/** Format a duration string to "HH.MM" with zero-padding */
function formatDuration(row) {
  const v = findDuration(row)
  if (!v) return null
  const [h = '00', m = '00'] = String(v).split('.')
  return `${h.padStart(2, '0')}.${m.padStart(2, '0')}`
}

/** Parse fiscal year string "2026-27" → { startYear: 2026, endYear: 2027 } */
function parseFiscalYear(yearStr) {
  if (!yearStr || !yearStr.includes('-')) return null
  const parts = yearStr.split('-')
  const startYear = parseInt(parts[0], 10)
  const endYearShort = parseInt(parts[1], 10)
  const endYear = endYearShort < 100 ? 2000 + endYearShort : endYearShort
  if (isNaN(startYear) || isNaN(endYear)) return null
  return {
    startLimit: new Date(`${startYear}-04-01T00:00:00`),
    endLimit: new Date(`${endYear}-03-31T23:59:59`),
  }
}

/** Format a Date to "dd/mm/yyyy" */
function formatDateDDMMYYYY(date) {
  if (!(date instanceof Date) || isNaN(date)) return ''
  const d = date.getDate().toString().padStart(2, '0')
  const m = (date.getMonth() + 1).toString().padStart(2, '0')
  return `${d}/${m}/${date.getFullYear()}`
}

// Helper: parse "HH.MM" string ? total minutes (numeric)
const parseDurationToMinutes = (val) => {
  if (!val && val !== 0) return 0
  const [hrsPart, minPart = '0'] = String(val).split('.')
  const hrs = parseInt(hrsPart, 10) || 0
  const mins = parseInt(String(minPart).padEnd(2, '0').slice(0, 2), 10) || 0
  return hrs * 60 + mins
}

// Helper: format total minutes back to "HH.MM" for display
const formatMinutesToDuration = (totalMins) => {
  const hrs = Math.floor(totalMins / 60)
  const mins = totalMins % 60
  return `${hrs}.${mins.toString().padStart(2, '0')}`
}

// ─── Column definitions ────────────────────
const BMD_PARTICULARS_COLUMN = {
  // Particulars / Grade — select input dropdown
  field: 'productName1',
  title: 'Particulars',
  type: 'select',
  editable: true,
  widthT: 160,
  minWidth: 160,
}

const columns = [
  {
    field: 'discription',
    title: 'Shutdown Desc',
    type: 'text',
    editable: true,
    minWidth: 300,
    widthT: 300,
  },
  {
    field: 'maintenanceId',
    title: 'Maintenance ID',
    hidden: true,
    editable: false,
  },
  {
    field: 'monthly',
    title: 'Month',
    type: 'select',
    editable: true,
    widthT: 150,
    minWidth: 150,
  },
  {
    // Auto-handled by AdvanceKendoTable: field name includes 'durationInHrs'
    field: 'durationInHrs',
    title: 'Duration (hrs)',
    editable: true,
    widthT: 140,
    minWidth: 140,
  },
  {
    // Auto-handled by AdvanceKendoTable: field name is 'remark' → RemarkCell dialog
    field: 'remark',
    title: 'Remarks',
    editable: true,
    widthT: 250,
    minWidth: 250,
  },
]

// Initial field values for new rows added via the "Add Item" button
const initialFieldValues = {
  discription: '',
  maintenanceId: null,
  productName1: '',
  maintStartDateTime: null,
  maintEndDateTime: null,
  durationInHrs: '',
  remark: '',
  isEditable: true,
}

/**
 * Date ↔ Duration auto-calculation config.
 * AdvanceKendoTable's built-in applyDateCalculations handles all 5 scenarios:
 *   1. start + end change  → compute durationInHrs
 *   2. duration change + start exists → compute maintEndDateTime
 *   3. duration change + end exists (no start) → compute maintStartDateTime
 *   4. start changes + duration exists (no end) → compute maintEndDateTime
 *   5. end changes + duration exists (no start) → compute maintStartDateTime
 *
 * requiredInHr: true → duration string is in "HH.MM" format (hours + minutes)
 */
const dateCalculationConfig = {
  dateField1: 'maintStartDateTime',
  dateField2: 'maintEndDateTime',
  daysField: 'durationInHrs',
  requiredInHr: true,
}

// ─── Component ────────────────────────────────────────────────────────────────

const ShutdownPlan = () => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { plantObject, siteObject, verticalObject, year, screenTitle } =
    dataGridStore

  const PLANT_ID = plantObject?.id
  const PLANT_NAME = plantObject?.name?.toUpperCase()
  const SITE_NAME = siteObject?.name?.toUpperCase()
  const VERTICAL_NAME = verticalObject?.name?.toUpperCase()
  const AOP_YEAR = year?.selectedYear

  const EXCEL_EXPORT_TITLE = `${VERTICAL_NAME}_${SITE_NAME}_${PLANT_NAME}`
  const EXCEL_NAME = generateExcelName(dataGridStore, 'Shutdown_Plan')

  // ─── State ──────────────────────────────────────────────────────────────────
  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  const [modifiedCells, setModifiedCells] = useState({})
  const [loading, setLoading] = useState(false)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)

  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)
  const [products, setProducts] = useState([])
  const productsRef = useRef([])

  const IS_BMD = SITE_NAME === 'BMD'

  // ─── Dynamic column options (month + product) ─────────────────────────────

  const activeColumns = useMemo(() => {
    if (!IS_BMD) return columns
    const maintenanceIdx = columns.findIndex(
      (col) => col.field === 'maintenanceId',
    )
    if (maintenanceIdx === -1) return [...columns, BMD_PARTICULARS_COLUMN]
    return [
      ...columns.slice(0, maintenanceIdx + 1),
      BMD_PARTICULARS_COLUMN,
      ...columns.slice(maintenanceIdx + 1),
    ]
  }, [IS_BMD])

  const columnsWithOptions = useMemo(() => {
    return activeColumns.map((col) => {
      if (col.field === 'monthly') {
        return {
          ...col,
          options: MONTH_OPTIONS.map((m) => ({ value: m, label: m })),
        }
      }
      if (col.field === 'productName1') {
        return {
          ...col,
          options: products.map((p) => ({
            value: p.displayName,
            label: p.displayName,
          })),
        }
      }
      return col
    })
  }, [activeColumns, products])

  // ─── Fetch ───────────────────────────────────────────────────────────────────

  const fetchData = useCallback(async () => {
    if (!PLANT_ID || !AOP_YEAR) return
    setLoading(true)
    setModifiedCells({})
    try {
      const data = IS_BMD
        ? await ShutdownPlanApiService.getShutdownGradeWise(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
            MAINTENANCE_TYPE,
          )
        : await ShutdownPlanApiService.getShutdownPlan(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )
      // API returns a plain array (not {code, data})
      const arr = Array.isArray(data) ? data : data?.data || []

      // Full month names in calendar order (Jan=0 … Dec=11)
      const CALENDAR_MONTH_NAMES = [
        'January',
        'February',
        'March',
        'April',
        'May',
        'June',
        'July',
        'August',
        'September',
        'October',
        'November',
        'December',
      ]

      const formatted = arr.map((item, index) => {
        const startDate = item?.maintStartDateTime
          ? new Date(item.maintStartDateTime)
          : null
        const endDate = item?.maintEndDateTime
          ? new Date(item.maintEndDateTime)
          : null
        const matchedProduct = IS_BMD
          ? productsRef.current.find(
              (p) =>
                p.realId &&
                item?.product &&
                String(p.realId).toLowerCase() ===
                  String(item.product).toLowerCase(),
            )
          : null

        return {
          ...item,
          idFromApi: item?.id,
          id: index,
          originalRemark: item.remark,
          inEdit: false,
          maintStartDateTime: startDate,
          maintEndDateTime: endDate,
          discription: item.discription,
          productName1:
            item.productName ||
            item.productName1 ||
            matchedProduct?.displayName ||
            '',
          monthly:
            item?.monthly ||
            item?.month && CALENDAR_MONTH_NAMES[item?.month - 1] ||
            (startDate && !isNaN(startDate.getTime())
              ? CALENDAR_MONTH_NAMES[startDate.getMonth()]
              : ''),
          remark: item?.remark === 'null' || item?.remark === 'NULL' ? '' : (item?.remark || ''),
        }
      })

      setRows(formatted)
      setOriginalRows(formatted)
    } catch (error) {
      console.error('Error fetching shutdown plan data:', error)
      setRows([])
    } finally {
      setLoading(false)
    }
  }, [PLANT_ID, AOP_YEAR, IS_BMD, keycloak])

  const fetchProducts = useCallback(async () => {
    if (!PLANT_ID || !AOP_YEAR) return []
    try {
      const res = await ProposedAopApiService.getProposedAOPNormsGrades(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      const list = Array.isArray(res) ? res : res?.data || []
      const productList = list
        .map((product) => {
          const displayName =
            product.displayName ||
            product.DisplayName ||
            product.name ||
            product.Name ||
            ''
          const realId = product.gradeId || product.id || null
          return {
            id: displayName,
            displayName,
            realId,
          }
        })
        .filter((p) => p.displayName)
      productsRef.current = productList
      setProducts(productList)
      return productList
    } catch (error) {
      console.error('Error fetching grades:', error)
      productsRef.current = []
      setProducts([])
      return []
    }
  }, [PLANT_ID, AOP_YEAR, keycloak])

  // ─── Initial load ────────────────────────────────────────────────────────────

  useEffect(() => {
    if (!PLANT_ID || !AOP_YEAR) return
    let isCancelled = false
    setRows([])
    const loadInitialData = async () => {
      if (IS_BMD) {
        await fetchProducts()
      } else {
        productsRef.current = []
        setProducts([])
      }
      if (!isCancelled) {
        await fetchData()
      }
    }
    loadInitialData()
    return () => {
      isCancelled = true
    }
  }, [PLANT_ID, AOP_YEAR, IS_BMD])

  // ─── Save ─────────────────────────────────────────────────────────────────────

  const saveChanges = useCallback(async () => {
    const data = Object.values(modifiedCells)

    // 1. No records
    if (data.length === 0) {
      setSnackbarOpen(true)
      setSnackbarData({ message: 'No Records to Save!', severity: 'info' })
      return
    }

    // 2. Parse fiscal year boundary
    // const fiscalLimits = parseFiscalYear(AOP_YEAR)

    for (const record of data) {
      const expectedDuration = calculateMonthDuration(record.monthly, AOP_YEAR)
      if (!expectedDuration) continue // no valid month  skip
      const recordMins = parseDurationToMinutes(record.durationInHrs)
      const expectedMins = parseDurationToMinutes(expectedDuration)
      if (recordMins > expectedMins) {
        record.isError = true
        setSnackbarOpen(true)
        setSnackbarData({
          message: `Duration hrs for ${record.monthly} should not exceed ${expectedDuration}.`,
          severity: 'error',
        })
        return
      }
    }

    const modifiedById = {}
    for (const record of data) {
      modifiedById[record.id] = record
    }
    const existingRowIds = new Set(rows.map((r) => r.id))
    const mergedExisting = rows.map((row) => modifiedById[row.id] ?? row)
    const newRows = data.filter((record) => !existingRowIds.has(record.id))
    const allRowsMerged = [...mergedExisting, ...newRows]

    // Group by month and sum total minutes
    const monthTotals = {}
    const monthDisplayName = {}
    for (const row of allRowsMerged) {
      const monthKey = (row.monthly || '').toLowerCase()
      if (!monthKey) continue
      monthTotals[monthKey] =
        (monthTotals[monthKey] || 0) + parseDurationToMinutes(row.durationInHrs)
      if (!monthDisplayName[monthKey]) monthDisplayName[monthKey] = row.monthly
    }

    // Validate each month's total against its max
    for (const [monthKey, totalMins] of Object.entries(monthTotals)) {
      const displayMonth = monthDisplayName[monthKey] || monthKey
      const expectedDuration = calculateMonthDuration(displayMonth, AOP_YEAR)
      const expectedMins = parseDurationToMinutes(expectedDuration)
      if (totalMins > expectedMins) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: `Total shutdown hours for ${displayMonth} (${formatMinutesToDuration(totalMins)} hrs) exceeds the month limit of ${expectedDuration} hrs. Please reduce the entries for ${displayMonth}.`,
          severity: 'error',
        })
        return
      }
    }

    // 4. Required fields: discription, (productName1 for BMD), monthly and remark
    const fieldsToCheck = IS_BMD
      ? ['discription', 'productName1', 'monthly', 'durationInHrs']
      : ['discription', 'monthly', 'durationInHrs']
    const validationError = validateRowDataWithRemarks(
      data,
      originalRows,
      fieldsToCheck,
      'discription',
      'remark',
    )
    if (validationError) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: validationError,
        severity: 'error',
      })
      return
    }

    for (const record of data) {
      if (!record.discription || String(record.discription).trim() === '') {
        record.isError = true
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Shutdown Desc is required for all records.',
          severity: 'error',
        })
        return
      }
      if (
        IS_BMD &&
        (!record.productName1 || String(record.productName1).trim() === '')
      ) {
        record.isError = true
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Particulars is required for all records.',
          severity: 'error',
        })
        return
      }
      if (!record.monthly || String(record.monthly).trim() === '') {
        record.isError = true
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Monthly is required for all records.',
          severity: 'error',
        })
        return
      }
      const isRemarkEmpty =
        !record.remark ||
        String(record.remark).trim() === '' ||
        String(record.remark).trim().toLowerCase() === 'null'
      if (isRemarkEmpty) {
        record.isError = true
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Please update the field: Shutdown Basis',
          severity: 'error',
        })
        return
      }
    }

    // 5. Duplicate description check across all rows
    // For BMD sites, allow the same description across different Particulars (productName1)
    if (IS_BMD) {
      const seenKeys = new Set()
      let duplicatePair = null
      for (const r of allRowsMerged) {
        const desc = (r.discription || '').trim().toLowerCase()
        if (!desc) continue
        const part = (r.productName1 || '').trim().toLowerCase()
        const key = `${desc}||${part}`
        if (seenKeys.has(key)) {
          duplicatePair = {
            desc,
            part,
            rawDesc: (r.discription || '').trim(),
            rawPart: (r.productName1 || '').trim(),
          }
          break
        }
        seenKeys.add(key)
      }
      if (duplicatePair) {
        rows.forEach((row) => {
          row.isError =
            (row.discription || '').trim().toLowerCase() === duplicatePair.desc &&
            (row.productName1 || '').trim().toLowerCase() === duplicatePair.part
        })
        setSnackbarOpen(true)
        setSnackbarData({
          message: `The description "${duplicatePair.rawDesc}" with particulars "${duplicatePair.rawPart}" already exists. Please enter a unique combination.`,
          severity: 'error',
        })
        return
      }
    } else {
      const allDescriptions = allRowsMerged.map((r) =>
        (r.discription || '').trim().toLowerCase(),
      )
      const duplicate = allDescriptions.find(
        (d, i) => d && allDescriptions.indexOf(d) !== i,
      )
      if (duplicate) {
        rows.forEach((row) => {
          row.isError = (row.discription || '').trim().toLowerCase() === duplicate
        })
        setSnackbarOpen(true)
        setSnackbarData({
          message: `The description "${duplicate}" already exists. Please enter a unique description.`,
          severity: 'error',
        })
        return
      }
    }

    // 6. Build payload
    const shutdownDetails = data.map((row) => {
      const matchedProduct = IS_BMD
        ? products.find((p) => p.displayName === row.productName1)
        : null
      return {
        discription: row.discription || row.discriptionDrpdwn,
        rate: row.rate,
        durationInHrs: (() => {
          const v = findDuration(row)
          if (!v) return null
          const [h = '00', m = '00'] = String(v).split('.')
          return `${h.padStart(2, '0')}.${m.padStart(2, '0')}`
        })(),
        month: row.monthly || row.month, // Use month field
        audityear: AOP_YEAR,
        id: row.idFromApi || null,
        remark: row.remark || 'null',
        ...(IS_BMD && {
          productId: matchedProduct?.realId || null,
          productName: row.productName1 || null,
        }),
      }
    })

    setLoading(true)
    try {
      const response = IS_BMD
        ? await ShutdownPlanApiService.saveShutdownGradeWise(
            keycloak,
            PLANT_ID,
            shutdownDetails,
          )
        : await ShutdownPlanApiService.saveShutdownPlan(
            keycloak,
            PLANT_ID,
            shutdownDetails,
          )
      const failedRecords = Array.isArray(response)
        ? response.filter(
            (item) => item?.saveStatus?.toLowerCase() === 'failed',
          )
        : []
      if (failedRecords.length > 0) {
        setSnackbarOpen(true)
        setSnackbarData({
          message:
            failedRecords[0]?.errDescription ||
            'Some records failed to save. Please review.',
          severity: 'error',
        })
        await fetchData()
        return
      }
      setSnackbarOpen(true)
      setSnackbarData({ message: 'Saved Successfully!', severity: 'success' })
      await fetchData()
    } catch (error) {
      console.error('Error saving shutdown plan:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to save. Please try again.',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }, [
    modifiedCells,
    rows,
    originalRows,
    AOP_YEAR,
    PLANT_ID,
    IS_BMD,
    products,
    keycloak,
    fetchData,
  ])

  // ─── Delete ───────────────────────────────────────────────────────────────────

  const deleteRowData = useCallback(
    async (dataItem) => {
      const { idFromApi, id } = dataItem

      // New row (not yet persisted) — just remove from local state
      if (!idFromApi) {
        setRows((prev) => prev.filter((row) => row.id !== id))
        setModifiedCells((prev) => {
          const next = { ...prev }
          delete next[id]
          return next
        })
        return
      }

      // Persisted row — call DELETE endpoint
      setLoading(true)
      try {
        await ShutdownPlanApiService.deleteShutdownActivity(
          keycloak,
          idFromApi,
          PLANT_ID,
        )
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Record Deleted Successfully!',
          severity: 'success',
        })
        await fetchData()
      } catch (error) {
        console.error('Error deleting shutdown activity:', error)
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Error deleting record!',
          severity: 'error',
        })
      } finally {
        setLoading(false)
      }
    },
    [keycloak, PLANT_ID, fetchData],
  )

  // ─── Import ───────────────────────────────────────────────────────────────────

  const handleExcelUpload = useCallback(
    async (file) => {
      if (!file) return
      setLoading(true)
      try {
        const response = IS_BMD
          ? await ShutdownPlanApiService.importShutdownGradeWise(
              file,
              keycloak,
              PLANT_ID,
              AOP_YEAR,
              MAINTENANCE_TYPE,
            )
          : await ShutdownPlanApiService.importShutdownPlan(
              file,
              keycloak,
              PLANT_ID,
              AOP_YEAR,
            )

        if (response?.code === 200) {
          setSnackbarOpen(true)
          setSnackbarData({
            message: response?.message || 'Uploaded Successfully!',
            severity: 'success',
          })
          setModifiedCells({})
          await fetchData()
        } else if (response?.code === 400 && response?.data) {
          // Partial save — download error Excel
          downloadBase64Excel(
            response.data,
            `Error File - ${MAINTENANCE_TYPE}.xlsx`,
          )
          setSnackbarOpen(true)
          setSnackbarData({
            message:
              response?.message || 'Partial data saved. Error file downloaded.',
            severity: 'warning',
          })
          await fetchData()
        } else {
          setSnackbarOpen(true)
          setSnackbarData({
            message: response?.message || 'Upload Failed!',
            severity: 'error',
          })
        }
      } catch (error) {
        console.error('Error importing shutdown plan:', error)
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Unexpected error during import.',
          severity: 'error',
        })
      } finally {
        setLoading(false)
      }
    },
    [keycloak, PLANT_ID, AOP_YEAR, IS_BMD, fetchData],
  )

  // ─── Delete Selected ───────────────────────────────────────────────────────────────────

  const handleDeleteSelected = async (deleteIds) => {
    const validIds = (deleteIds || []).filter(Boolean)
    if (validIds.length === 0) return
    setLoading(true)
    try {
      await ShutdownPlanApiService.deleteMultipleShutdown(
        validIds,
        keycloak,
        PLANT_ID,
      )
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Record Deleted Successfully!',
        severity: 'success',
      })
      await fetchData()
    } catch (error) {
      console.error('Error deleting shutdown activity:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error deleting record!',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  // ─── Export ───────────────────────────────────────────────────────────────────

  const handleExport = useCallback(async () => {
    setSnackbarOpen(true)
    setSnackbarData({ message: 'Excel download started!', severity: 'info' })
    try {
      if (IS_BMD) {
        await ShutdownPlanApiService.exportShutdownGradeWise(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
          MAINTENANCE_TYPE,
        )
      } else {
        await ShutdownPlanApiService.exportShutdownPlan(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      }
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Excel downloaded successfully!',
        severity: 'success',
      })
    } catch (error) {
      console.error('Error exporting shutdown plan:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Excel download failed. Please try again.',
        severity: 'error',
      })
    }
  }, [keycloak, PLANT_ID, AOP_YEAR, EXCEL_EXPORT_TITLE, IS_BMD])

  // ─── Remark dialog ────────────────────────────────────────────────────────────

  const handleRemarkCellClick = useCallback((row) => {
    setCurrentRemark(row.remark || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }, [])

  // ─── Permissions ──────────────────────────────────────────────────────────────

  const permissions = {
    allAction: true,
    showAction: true,
    addButton: true, // "Add Item" button — adds a blank row inline
    deleteButton: true, // trash icon on each editable row
    editButton: false,
    saveBtn: true,
    showImport: true, // Excel import button
    showExport: true, // Excel export (download) button
    showTitleNameBusiness: true,
    titleName: screenTitle?.title,
    showTitle: true,
    ExcelName: EXCEL_NAME,
    remarksEditable: true,
    marginBottom: true,
    deleteMultiple: true,
  }

  // ─── Render ───────────────────────────────────────────────────────────────────

  return (
    <Box>
      <LoaderBackdrop open={!!loading} />

      <AdvanceKendoTable
        columns={columnsWithOptions}
        rows={rows}
        setRows={setRows}
        modifiedCells={modifiedCells}
        setModifiedCells={setModifiedCells}
        title={permissions.titleName}
        permissions={permissions}
        // Remark dialog wiring
        handleRemarkCellClick={handleRemarkCellClick}
        remarkDialogOpen={remarkDialogOpen}
        setRemarkDialogOpen={setRemarkDialogOpen}
        currentRemark={currentRemark}
        setCurrentRemark={setCurrentRemark}
        currentRowId={currentRowId}
        setCurrentRowId={() => { }}
        // Actions
        saveChanges={saveChanges}
        deleteRowData={deleteRowData}
        handleExcelUpload={handleExcelUpload}
        handleExport={handleExport}
        fetchData={fetchData}
        // New-row defaults
        initialFieldValues={initialFieldValues}
        // 3-field auto-calculation: start ↔ end ↔ duration
        dateCalculationConfig={dateCalculationConfig}
        // Snackbar
        snackbarData={snackbarData}
        snackbarOpen={snackbarOpen}
        setSnackbarOpen={setSnackbarOpen}
        setSnackbarData={setSnackbarData}
        handleDeleteSelected={handleDeleteSelected}
        customHeight={70}
        screenType='shutdown'
      />
    </Box>
  )
}

export default ShutdownPlan
