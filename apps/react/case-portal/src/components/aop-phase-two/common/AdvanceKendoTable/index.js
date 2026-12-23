import '@progress/kendo-font-icons/dist/index.css'
import {
  Grid,
  GridColumn,
  isColumnMenuFilterActive,
  isColumnMenuSortActive,
} from '@progress/kendo-react-grid'
import { process } from '@progress/kendo-data-query'
import '@progress/kendo-theme-default/dist/all.css'
import GenericDropdown from 'components/aop-phase-two/common/utilities/GenericDropdown'
import { useCallback, useRef, useState, useEffect, useMemo } from 'react'
import '../../../../../src/kendo-data-grid.css'
import '../../css/advance-kendo-table.css'
import { useSession } from 'SessionStoreContext'
import { getRoleName } from 'services/role-service'
import { handleTabKeyNavigation, applyDateCalculations } from './utility'
import { useFilterChips } from '../hooks/useFilterChips'
import RemarkDialog from './components/RemarkDialog'
import FilterChips from './components/FilterChips'
import DeleteDialog from './components/DeleteDialog'
import SaveConfirmationDialog from './components/SaveConfirmationDialog'
import CalculateConfirmationDialog from './components/CalculateConfirmationDialog'
import { TextCellEditorUpdated } from '../utilities/TextCellEditorUpdated'
import { SelectCellEditor } from '../utilities/SelectCellEditor'
import { MultiselectCellEditor } from '../utilities/MultiselectCellEditor'
import { ConditionalCellEditor } from '../utilities/ConditionalCellEditor'
import { ExcelExport } from '../../../../../node_modules/@progress/kendo-react-excel-export/index'
import { NumberCellEditor } from '../utilities/NumberCellEditor'
import { UomNumberCellEditor } from '../utilities/UomNumberCellEditor'
import { SvgIcon } from '../../../../../node_modules/@progress/kendo-react-common/index'
import { trashIcon } from '../../../../../node_modules/@progress/kendo-svg-icons/dist/index'
import { Tooltip } from '../../../../../node_modules/@progress/kendo-react-tooltip/index'
import { Checkbox } from '@progress/kendo-react-inputs'
import { BooleanCellEditor } from '../utilities/BooleanCellEditor'
import { NumericEditorWithMinMax } from '../utilities/NumericEditorWithMinMax'
import {
  RadioCellEditor,
  RadioDisplayCell,
  InlineRadioCellEditor,
  InlineRadioDisplayCell,
} from '../utilities/RadioCellEditor'
import {
  Box,
  Button,
  Typography,
} from '../../../../../node_modules/@mui/material/index'
import { keyframes } from '@mui/material/styles'
import {
  FileExportIcon,
  FileImportIcon,
  SaveIcon as SaveImageIcon,
  CalculateIcon as CalculateImageIcon,
} from 'assets/images/icons'
import DateOnlyPicker from '../utilities/DatePicker'
import {
  DurationEditor,
  DurationDisplayWithTooltipCell,
} from '../utilities/numericViewCells'
import { NoSpinnerNumericEditor } from '../utilities/numbericColumns'
import { getColumnMenuDateFilter } from '../utilities/ColumnMenuDateFilter'
import { getColumnMenuCheckboxFilter } from '../utilities/ColumnMenu1'
import DateTimePickerEditor from '../utilities/DatePickeronSelectedYr'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import Notification from 'components/aop-phase-two/common/utilities/Notification'

import AddIcon from '@mui/icons-material/Add'
import RefreshIcon from '@mui/icons-material/Refresh'
import KeyboardArrowUpIcon from '@mui/icons-material/KeyboardArrowUp'
import Collapse from '@mui/material/Collapse'
import { useSelector } from 'react-redux'
import DeleteSelectedDialog from './components/DeleteSelectedDialog'
import GenericConfirmDialog from './components/GenericConfirmDialog'
import {
  calculateMonthDuration,
  getMonthStartEndDate,
} from '../utilities/durationHelpers'
import {
  convertFromScientificNotation,
  findRemarkColumnField,
} from '../commonUtilityFunctions'
import SegmentedSwitch from 'components/kendo-data-tables/components/SegmentedSwitch'

// Helper function to get nested value from object
const getNestedValue = (obj, path) => {
  if (!path || !obj) return undefined
  const parts = path.split('.')
  let value = obj
  for (let part of parts) {
    value = value?.[part]
  }
  return value
}

// Helper function to extract flat row sequence from grouped data
const extractFlatRowsFromGrouped = (data) => {
  const flatRows = []
  const traverse = (items) => {
    if (!items || !Array.isArray(items)) return
    items.forEach((item) => {
      if (item.items && Array.isArray(item.items)) {
        // This is a group header, traverse its children
        traverse(item.items)
      } else {
        // This is an actual data row
        flatRows.push(item)
      }
    })
  }
  traverse(data)
  return flatRows
}

// Helper function to create select tooltip renderer with label display
const createSelectToolTipRenderer = (allOptions, toolTipRenderer) => {
  return (props) => {
    const value = props.field?.includes('.')
      ? getNestedValue(props.dataItem, props.field)
      : props.dataItem[props.field]
    const displayMode = props.displayMode || 'label'

    let displayChildren = props.children
    let tooltipValue = value

    if (displayMode === 'label' && allOptions) {
      // Normalize values to handle 4 vs 4.0 mismatches for numeric options,
      // and fall back to plain string comparison for string options (e.g. "April")
      const normalizeValue = (val) => {
        if (val === '' || val === null || val === undefined) return ''
        const num = Number(val)
        return isNaN(num) ? String(val).trim() : String(num)
      }
      const option = allOptions.find(
        (opt) => normalizeValue(opt.value) === normalizeValue(value),
      )
      if (option) {
        displayChildren = option.label
        tooltipValue = option.label
      }
    }

    return toolTipRenderer({
      ...props,
      children: displayChildren,
      dataItem: { ...props.dataItem, [props.field]: tooltipValue },
    })
  }
}

// Helper function to apply Kendo number format
const applyKendoNumberFormat = (value, format) => {
  if (!format || value === null || value === undefined) return value

  // Parse Kendo format string like '{0:0.00}' or '{0:0.0000}'
  const match = format.match(/\{0:([^}]+)\}/)
  if (!match) return value

  const formatSpec = match[1]
  const numValue = parseFloat(value)

  if (isNaN(numValue)) return value

  // Handle whole number format like '0', 'n0', 'd'
  if (formatSpec.match(/^0+$/) || formatSpec === 'n0' || formatSpec === '0.' || formatSpec === 'd') {
    return Math.round(numValue).toString()
  }

  // Handle decimal format like '0.00' or '0.0000'
  if (formatSpec.match(/^0+\.0+$/)) {
    const decimalPlaces = formatSpec.split('.')[1].length
    // Normalize floating-point epsilon noise if value is a float
    const cleanValue =
      typeof value === 'number'
        ? Number(value.toFixed(Math.min(20, Math.max(decimalPlaces + 4, 12))))
        : value
    const strVal =
      typeof convertFromScientificNotation === 'function'
        ? convertFromScientificNotation(cleanValue) ?? String(cleanValue)
        : String(cleanValue)

    if (!isNaN(parseFloat(strVal))) {
      const parts = strVal.split('.')
      if (parts.length > 1) {
        const intPart = parts[0]
        const decPart = parts[1].slice(0, decimalPlaces).padEnd(decimalPlaces, '0')
        return decimalPlaces > 0 ? `${intPart}.${decPart}` : intPart
      } else {
        return decimalPlaces > 0 ? `${parts[0]}.${'0'.repeat(decimalPlaces)}` : parts[0]
      }
    }
    return numValue.toFixed(decimalPlaces)
  }

  return value
}

export const hiddenFields = [
  'maintenanceId',
  'id',
  'plantFkId',
  'aopCaseId',
  'aopType',
  'aopYear',
  'avgTph',
  'NormParameterMonthlyTransactionId',
  'aopStatus',
  'idFromApi',
  'isEditable',
  'period',
]
export const dateFields = [
  'endDateTA',
  'startDateTA',
  'endDateSD',
  'startDateSD',
  'endDateIBR',
  'startDateIBR',
  'toDate',
  'fromDate',
  'tentativeMonth',
  'ibrDueDate',
  'exclusionStartDate',
  'exclusionEndDate',
  'dateOfCommencement',
  'targetDate',
]
export const monthMap = {
  january: 1,
  february: 2,
  march: 3,
  april: 4,
  may: 5,
  june: 6,
  july: 7,
  august: 8,
  september: 9,
  october: 10,
  november: 11,
  december: 12,
}

const ADJUST_PADDING = 4
const COLUMN_MIN = 4

const buildSelectiveGroupData = (items, groupField) => {
  if (!items || !items.length || !groupField) return items || []
  const result = []
  let currentGroup = null

  items.forEach((item) => {
    const rawVal = item?.[groupField]
    const hasGroupVal =
      rawVal !== undefined && rawVal !== null && String(rawVal).trim() !== ''

    if (hasGroupVal) {
      const valStr = String(rawVal).trim()
      if (currentGroup && currentGroup.value === valStr) {
        currentGroup.items.push(item)
      } else {
        currentGroup = {
          field: groupField,
          value: valStr,
          [groupField]: valStr,
          items: [item],
        }
        result.push(currentGroup)
      }
    } else {
      currentGroup = null
      result.push(item)
    }
  })

  return result
}

const AdvanceKendoTable = ({
  allRedCell = [],
  allRedCell2 = [],
  allDescriptionDrpdwn = [],
  modifiedCells = [],
  title = '',
  rows = [],
  setRows,
  columns,
  loading = false,
  permissions = {},
  setSnackbarOpen = () => {},
  snackbarData = { message: '', severity: 'info' },
  snackbarOpen = false,
  setRemarkDialogOpen = () => {},
  currentRemark = '',
  setCurrentRemark = () => {},
  currentRowId = null,
  setModifiedCells = () => {},
  remarkDialogOpen = false,
  saveChanges = () => {},
  fetchData = () => {},
  onRefresh = null,
  deleteRowData = () => {},
  handleCalculate = () => {},
  handleUnitChange = () => {},
  handleRemarkCellClick = () => {},
  handleExport = () => {},
  handleExcelUpload = () => {},
  handleToggleShowAll = (val) => {},
  showThreeColors = false,
  groupBy = null,
  dropdownConfig = {},
  selectedDropdownValue,
  setSelectedDropdownValue,
  paginationConfig = {},
  dateCalculationConfig = {},
  initialFieldValues = {},
  customItemChange = null,
  onApproveClick = null,
  customHeight = null,
  customAddRow = null,
  customActionCell = null,
  externalCustomModifiedCells = null,
  externalSetCustomModifiedCells = null,
  customHandleRemarkSave = null,
  isReleaseDisabled = true,
  handleRelease = () => {},
  handleDeleteSelected = (selectedItems) => {},
  screenType = null,
  siteDropdown = [],
  plantDropdown = [],
  showToggleAllOptions = [],
  showToggleAllState = null,
  defaultGridExpanded = true,
  showFilters = false,
  convertScientificValue = false,
  pagable = true,
  extraExportGrid = null,
  isSignOffReport = false,
  enableRowSelection = false,
  showSelectAll = true,
  selectionAction = null,
}) => {
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const {
    plantObject,
    year,
    oldYear,
    yearChanged,
    verticalObject,
    siteObject,
  } = dataGridStore
  const IS_OLD_YEAR = oldYear?.oldYear
  const AOP_YEAR = year?.selectedYear
  const fileInputRef = useRef(null)
  const minGridWidth = useRef(0)
  const gridRef = useRef(null)
  const gridContainerRef = useRef(null)
  const activeCellRef = useRef({ rowId: null, field: null })
  const _export = useRef(null)
  const [gridExpanded, setGridExpanded] = useState(defaultGridExpanded)
  const [filter, setFilter] = useState({ logic: 'and', filters: [] })
  const [openDeleteDialogeBox, setOpenDeleteDialogeBox] = useState(false)
  const [isButtonDisabled, setIsButtonDisabled] = useState(false)
  const [openSaveDialogeBox, setOpenSaveDialogeBox] = useState(false)
  const [openCalculateDialogeBox, setOpenCalculateDialogeBox] = useState(false)
  const [paramsForDelete, setParamsForDelete] = useState([])
  const closeSaveDialogeBox = () => setOpenSaveDialogeBox(false)

  const openCalculateDialogBox = () => {
    setOpenCalculateDialogeBox(true)
  }

  const closeCalculateDialogBox = () => {
    setOpenCalculateDialogeBox(false)
  }

  const handleCalculateConfirmation = async () => {
    closeCalculateDialogBox()
    setIsButtonDisabled(true)
    handleCalculate()
    setTimeout(() => {
      setIsButtonDisabled(false)
    }, 500)
  }
  const [edit, setEdit] = useState({})
  const [sort, setSort] = useState([])
  const [issRowEdited, setIsRowEdited] = useState(false)
  const [applyMinWidth, setApplyMinWidth] = useState(false)
  const [gridCurrent, setGridCurrent] = useState(0)
  const [internalCustomModifiedCells, setInternalCustomModifiedCells] =
    useState({})
  const [disableRedHighlight, setDisableRedHighlight] = useState(false)
  const [selectedRows, setSelectedRows] = useState([])
  const [deleteMultipleConfirms, setDeleteMultipleConfirms] = useState(false)
  const [openSelectionDialog, setOpenSelectionDialog] = useState(false)
  const [openRefreshDialog, setOpenRefreshDialog] = useState(false)

  // Use external customModifiedCells if provided, otherwise use internal
  const customModifiedCells =
    externalCustomModifiedCells !== null
      ? externalCustomModifiedCells
      : internalCustomModifiedCells
  const setCustomModifiedCells =
    externalSetCustomModifiedCells !== null
      ? externalSetCustomModifiedCells
      : setInternalCustomModifiedCells

  const keycloak = useSession()
  const { isReleased, isReleasedByScreen } = dataGridStore
  const IS_RELEASED = isReleased
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, IS_RELEASED, isReleasedByScreen)
  const IS_CPP = verticalObject?.name?.toLowerCase() == 'cpp'
  const IS_CPP_JMD =
    verticalObject?.name?.toLowerCase() == 'cpp' &&
    siteObject?.name?.toLowerCase() == 'jmd'
  const editCellCacheRef = useRef(new Map())
  const getCellTextColorRef = useRef(null)
  const getStableEditCell = (cacheKey, editCell) => {
    const cache = editCellCacheRef.current
    if (!cache.has(cacheKey)) {
      cache.set(cacheKey, editCell)
    }
    return cache.get(cacheKey)
  }
  const ColumnMenuCheckboxFilterDate = getColumnMenuDateFilter(rows)
  const isGroupByNonNullOnly = Boolean(
    permissions?.groupByNonNullOnly ||
      permissions?.groupOnlyNonNull ||
      permissions?.isGroupByNonNullOnly
  )
  const selectiveGroupField = Array.isArray(groupBy)
    ? groupBy[0]
    : typeof groupBy === 'object'
      ? groupBy?.field
      : groupBy

  const selectiveGroupData = useMemo(() => {
    if (!isGroupByNonNullOnly || !selectiveGroupField) return rows
    return buildSelectiveGroupData(rows, selectiveGroupField)
  }, [rows, selectiveGroupField, isGroupByNonNullOnly])

  const rowsRef = useRef(rows)
  rowsRef.current = rows

  const [groupExpand, setGroupExpand] = useState([])
  const handleGroupExpandChange = useCallback((e) => {
    setGroupExpand(e.groupExpand)
  }, [])

  const initialGroup = Array.isArray(groupBy)
    ? groupBy.map((field) => ({ field, dir: undefined }))
    : groupBy
      ? [{ field: groupBy, dir: undefined }]
      : []

  // Process grouped data to get flat row sequence for tab navigation
  const processedFlatRows = useMemo(() => {
    if (!groupBy || initialGroup.length === 0 || isGroupByNonNullOnly) {
      return rows
    }

    const processedData = process(rows, {
      group: initialGroup,
      sort: sort,
      filter: filter,
    })

    return extractFlatRowsFromGrouped(processedData.data)
  }, [rows, groupBy, initialGroup, sort, filter, isGroupByNonNullOnly])

  const activeRows = useMemo(() => {
    return groupBy && processedFlatRows?.length > 0 ? processedFlatRows : (rows || [])
  }, [groupBy, processedFlatRows, rows])

  const toggleGrid = () => {
    setGridExpanded((prev) => !prev)
  }

  const showDeleteAll = permissions?.deleteMultiple && selectedRows.length > 0

  const menuItemStyle = {
    fontSize: 14,
    fontWeight: 500,
    color: '#303030',
    fontFamily: "'Honeywell Sans Web', 'Inter', sans-serif",
    letterSpacing: '0px',
    verticalAlign: 'middle',
  }

  const softPulse = keyframes`
    0% { transform: scale(1); opacity: 0.6; }
    50% { transform: scale(1.15); opacity: 1; }
    100% { transform: scale(1); opacity: 0.6; }
  `

  // Build pagination configuration with defaults
  const getPaginationConfig = useCallback(() => {
    if (permissions?.makePagable === false) {
      return false
    }
    const defaults = {
      threshold: 100,
      buttonCount: 4,
      pageSizes: [10, 20, 50, 100],
      defaultPageSize: 50,
    }
    const config = { ...defaults, ...paginationConfig }

    if (rows?.length > config.threshold) {
      return {
        buttonCount: config.buttonCount,
        pageSizes: config.pageSizes,
      }
    }
    return false
  }, [rows?.length, paginationConfig, permissions?.makePagable])

  // Constants for viewport height calculation
  const rowHeightVH = 5 // each row ~5vh
  const headerVH = 10 // grid's own header/filter area
  const pageHeaderVH = 20 // top app bar + stepper + controls
  const maxVH = 60 // cap grid height

  // Calculate dynamic viewport height based on number of rows
  const calculatedVH = useMemo(() => {
    if (!rows || rows?.length === 0) return 20
    const needed = rows?.length * rowHeightVH + headerVH
    const available = 100 - pageHeaderVH
    return Math.round(Math.min(needed, maxVH, available))
  }, [rows?.length])

  // Get the default page size from config
  const defaultTake = useMemo(() => {
    const defaults = {
      threshold: 100,
      buttonCount: 4,
      pageSizes: [10, 20, 50, 100],
      defaultPageSize: 50,
    }
    const config = { ...defaults, ...paginationConfig }

    // Always return defaultPageSize - let the pageable prop control if pagination shows
    return config.defaultPageSize
  }, [paginationConfig])

  // Helper function to extract all fields from columns including nested ones
  const extractAllColumns = useCallback((cols) => {
    const allCols = []
    const traverse = (columns) => {
      columns.forEach((col) => {
        if (col.children && Array.isArray(col.children)) {
          traverse(col.children)
        } else if (col.field) {
          allCols.push(col)
        }
      })
    }
    traverse(cols)
    return allCols
  }, [])

  // Map of field → textColor collected from column configs (supports grouped
  // children). `textColor` can be a CSS color string or a function
  // (dataItem, field) => color|undefined for conditional coloring.
  const textColorByField = useMemo(() => {
    const map = {}
    extractAllColumns(columns || []).forEach((col) => {
      if (col?.field && col?.textColor) {
        map[col.field] = col.textColor
      }
    })
    return map
  }, [columns, extractAllColumns])

  // Resolve the effective text color for a cell — supports static strings
  // and per-row conditional functions from the column config.
  const getCellTextColor = useCallback(
    (dataItem, field) => {
      const cfg = textColorByField[field]
      if (typeof cfg === 'function') return cfg(dataItem, field)
      return cfg
    },
    [textColorByField],
  )
  getCellTextColorRef.current = getCellTextColor

  // Calculate total minimum width and setup resize listener
  useEffect(() => {
    gridRef.current = gridContainerRef.current?.querySelector('.k-grid')
    if (!gridRef.current) return

    const allColumns = extractAllColumns(columns)

    // Calculate total min width
    minGridWidth.current = 0
    allColumns.forEach((col) => {
      if (col.minWidth !== undefined) {
        minGridWidth.current += col.minWidth
      }
    })

    // Add action column width if present
    if (permissions?.deleteButton) {
      minGridWidth.current += 80
    }

    const handleResize = () => {
      if (!gridRef.current) return

      if (
        gridRef.current.offsetWidth < minGridWidth.current &&
        !applyMinWidth
      ) {
        setApplyMinWidth(true)
      } else if (gridRef.current.offsetWidth > minGridWidth.current) {
        setGridCurrent(gridRef.current.offsetWidth)
        setApplyMinWidth(false)
      }
    }

    setGridCurrent(gridRef.current.offsetWidth)
    setApplyMinWidth(gridRef.current.offsetWidth < minGridWidth.current)

    window.addEventListener('resize', handleResize)
    return () => window.removeEventListener('resize', handleResize)
  }, [columns, permissions?.deleteButton, extractAllColumns, applyMinWidth])

  // Calculate dynamic width for each column using proportional distribution
  const setWidth = useCallback(
    (minWidth) => {
      if (minWidth === undefined) {
        minWidth = 50
      }

      if (applyMinWidth) {
        return minWidth
      }

      const allColumns = extractAllColumns(columns)
      const totalMinWidth =
        allColumns.reduce((sum, col) => {
          return sum + (col.minWidth || 50)
        }, 0) + (permissions?.deleteButton ? 80 : 0)

      // If total minWidth exceeds grid width, just use minWidth
      if (totalMinWidth >= gridCurrent) {
        return minWidth
      }

      // Calculate proportional width based on minWidth ratio
      const availableSpace = gridCurrent - totalMinWidth
      const proportionalShare = (minWidth / totalMinWidth) * availableSpace
      const width = minWidth + proportionalShare

      return Math.max(minWidth, width - ADJUST_PADDING)
    },
    [
      applyMinWidth,
      gridCurrent,
      columns,
      permissions?.deleteButton,
      extractAllColumns,
    ],
  )

  const handleEditChange = useCallback(
    (e) => {
      const nextEdit = e.edit

      // Veto entering edit mode when the target cell is not editable for
      // that row (row-level isEditable=false, per-row editableFields /
      // nonEditableFields, or a failing conditionalEditable rule). Without
      // this, clicking a non-editable cell still opens incell edit mode
      // because Kendo edit state is row-level.
      if (nextEdit && typeof nextEdit === 'object') {
        const rowId = Object.keys(nextEdit)[0]
        const field = nextEdit[rowId]?.[0]
        const row = (rows || []).find(
          (r) =>
            String(r?.id) === String(rowId) ||
            String(r?.idFromApi) === String(rowId),
        )
        const col = extractAllColumns(columns || []).find(
          (c) => c.field === field,
        )

        const blockedByRow = row?.isEditable === false
        const blockedByFields =
          row?.nonEditableFields?.includes(field) ||
          (row?.editableFields && !row.editableFields.includes(field))
        const { dependsOn, editableValues } = col?.conditionalEditable || {}
        const blockedByCondition =
          col?.conditionalEditable &&
          !editableValues.includes(row?.[dependsOn])

        if (blockedByRow || blockedByFields || blockedByCondition) {
          setEdit({})
          return
        }
      }

      setEdit(nextEdit)
      // e.edit = { rowId: [field] } — extract active cell
      if (nextEdit && typeof nextEdit === 'object') {
        const rowId = Object.keys(nextEdit)[0]
        const field = nextEdit[rowId]?.[0]
        if (rowId && field) {
          activeCellRef.current = { rowId, field }
        }
      }
    },
    [rows, columns, extractAllColumns],
  )

  // Helper function to add IST timezone offset (+5:30) to dates before sending to backend
  const addTimeOffset = (dateTime) => {
    if (!dateTime) return null
    const date = new Date(dateTime)
    date.setUTCHours(date.getUTCHours() + 5)
    date.setUTCMinutes(date.getUTCMinutes() + 30)
    return date
  }

  // Format date fields in data before sending to backend
  const formatDateFieldsForBackend = (data) => {
    if (!data) return data
    const formatted = { ...data }
    dateFields.forEach((field) => {
      if (field in formatted && formatted[field]) {
        formatted[field] = addTimeOffset(formatted[field])
      }
    })
    return formatted
  }

  // Wrapper for saveChanges that formats date fields
  const handleSaveChanges = useCallback(() => {
    // Get modified cells data
    const modifiedData = Object.values(modifiedCells)
    if (modifiedData.length === 0) {
      saveChanges()
      return
    }

    // Format date fields in all modified cells
    const formattedModifiedCells = {}
    Object.keys(modifiedCells).forEach((key) => {
      formattedModifiedCells[key] = formatDateFieldsForBackend(
        modifiedCells[key],
      )
    })

    // Temporarily update modifiedCells with formatted data, call saveChanges, then restore
    const originalModifiedCells = modifiedCells
    setModifiedCells(formattedModifiedCells)

    // Call the parent's saveChanges with formatted data
    saveChanges()
  }, [modifiedCells, saveChanges, setModifiedCells])

  const excelExport = () => {
    if (!_export.current) {
      return
    }

    const options = _export.current.workbookOptions()

    const CELL_BORDER = {
      size: 1,
      color: '#000000',
    }

    const HEADER_BORDER = {
      size: 1,
      color: '#000000',
    }

    const GROUP_HEADER_BORDER = {
      size: 2,
      color: '#000000',
    }
    const exportReportGroupWise = Boolean(permissions?.exportReportGroupWise)
    const shouldExportGroupByColumn = Boolean(
      groupBy &&
      (permissions?.exportGroupByColumn || permissions?.exportWithGroupColumn || permissions?.includeGroupColumnInExport)
    )
    const shouldExportGroupByBlankRow = Boolean(
      groupBy &&
      (permissions?.exportGroupByBlankRow || permissions?.isGroupByBlankRow || permissions?.hasGroupByBlankRow)
    )
    const groupByBlankRowBgColor =
      permissions?.groupByBlankRowBgColor ||
      permissions?.blankRowBgColor ||
      '#92D050'
    const visibleColumns =
      columns?.filter(
        (col) =>
          !hiddenFields.includes(col.field) &&
          !col.hidden &&
          col.isVisible !== false,
      ) || []

    const flattenCols = (cols = []) => {
      const result = []
      const traverse = (items) => {
        items?.forEach((c) => {
          if (c.children && Array.isArray(c.children)) {
            traverse(c.children)
          } else if (!hiddenFields.includes(c.field) && !c.hidden && c.isVisible !== false) {
            result.push(c)
          }
        })
      }
      traverse(cols)
      return result
    }
    const leafColumns = flattenCols(columns)
    const exportMonthCols = leafColumns.slice(2).filter((c) => {
      const f = (c.field || '').toLowerCase()
      return f && !f.includes('remark') && !f.includes('action')
    })

    options.sheets.forEach((sheet) => {
      let maxCols = 1

      const hasGroupHeaders = visibleColumns.some(
        (col) => Boolean(col.group || (col.field && col.field.includes('~'))),
      )
      if (hasGroupHeaders && exportReportGroupWise) {
        const groupCells = []
        let curGroup = null
        let curSpan = 0
        visibleColumns.forEach((col, idx) => {
          const grp = (
            col.group ||
            (col.field && col.field.includes('~') ? col.field.split('~')[1] : '') ||
            ''
          ).trim()
          if (idx === 0) {
            curGroup = grp
            curSpan = 1
          } else if (grp && grp === curGroup) {
            curSpan++
          } else {
            if (curGroup) {
              groupCells.push({
                value: curGroup,
                colSpan: curSpan,
                bold: true,
                textAlign: 'center',
                verticalAlign: 'center',
                background: '#DFDFDF',
                color: '#000000',
                disabled: true,
              })
            } else {
              for (let i = 0; i < curSpan; i++) {
                groupCells.push({
                  value: '',
                  colSpan: 1,
                  bold: true,
                  textAlign: 'center',
                  verticalAlign: 'center',
                  background: '#ffffff',
                  color: '#000000',
                  disabled: true,
                })
              }
            }
            curGroup = grp
            curSpan = 1
          }
        })
        if (curSpan > 0) {
          if (curGroup) {
            groupCells.push({
              value: curGroup,
              colSpan: curSpan,
              bold: true,
              textAlign: 'center',
              verticalAlign: 'center',
              background: '#DFDFDF',
              color: '#000000',
              disabled: true,
            })
          } else {
            for (let i = 0; i < curSpan; i++) {
              groupCells.push({
                value: '',
                colSpan: 1,
                bold: true,
                textAlign: 'center',
                verticalAlign: 'center',
                background: '#ffffff',
                color: '#000000',
                disabled: true,
              })
            }
          }
        }
        sheet.rows.unshift({ type: 'group-header', cells: groupCells })
      }

      const headerRows = sheet.rows.filter(
        (r) => r.type === 'header' || r.type === 'group-header',
      )
      const headerRowCount = headerRows.length

      sheet.rows.forEach((row, rIdx) => {
        let rowCols = 0
        const isHeader = row.type === 'header' || row.type === 'group-header'
        const dataRow = !isHeader ? activeRows?.[rIdx - headerRowCount] : null
        const isRowNonEditable = dataRow && dataRow.isEditable === false

        row.cells.forEach((cell, cIdx) => {
          rowCols += Number(cell.colSpan || 1)
          const isMerged = Number(cell.colSpan) > 1

          // -----------------------------
          // Border
          // -----------------------------
          let border = CELL_BORDER

          if (row.type === 'group-header' && isMerged) {
            border = GROUP_HEADER_BORDER
          } else if (isHeader) {
            border = HEADER_BORDER
          }

          cell.borderTop = border
          cell.borderBottom = border
          cell.borderLeft = border
          cell.borderRight = border

          // -----------------------------
          // Header styling
          // -----------------------------
          if (isHeader) {
            const isSignOff = Boolean(permissions?.isSignOffReport || isSignOffReport)

            if (typeof cell.value === 'string' && cell.value.includes('~')) {
              cell.value = cell.value.split('~')[0].replace(/_/g, ' ').trim()
            }

            const cellValStr = String(cell.value || '').trim()
            const isMonthHeader = /^(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)/i.test(cellValStr)
            const isSubHeaderCell = headerRowCount > 1 && rIdx > 0 && (!cell.rowSpan || cell.rowSpan === 1)

            if (isSignOff && (isMonthHeader || isSubHeaderCell)) {
              cell.background = '#CCFFFF'
            } else if (cell.value && (row.type === 'group-header' || Number(cell.colSpan) > 1 || rIdx === 0)) {
              cell.background = '#DFDFDF'
            } else {
              cell.background = cell.value ? '#DFDFDF' : '#ffffff'
            }

            cell.color = '#000000'
            cell.bold = true
            cell.textAlign = 'center'
            cell.verticalAlign = 'center'
            cell.wrap = true
            cell.disabled = true
          }

          if (row.type === 'group-header' && !cell.value) {
            cell.background = '#ffffff'
          }

          // -----------------------------
          // Data styling
          // -----------------------------
          if (!isHeader) {
            cell.verticalAlign = 'center'
            const isSignOff = Boolean(permissions?.isSignOffReport || isSignOffReport)
            const rawUom = dataRow?.UOM ?? dataRow?.uom
            const isUomBlank = rawUom === undefined || rawUom === null || String(rawUom).trim() === ''
            const labelField = leafColumns[0]?.field || visibleColumns[0]?.field
            const labelVal = dataRow ? dataRow[labelField] : ''
            const hasLabel = labelVal !== undefined && labelVal !== null && String(labelVal).trim() !== ''

            // Category Header detection: (UOM blank + Rest All Month Keys-Values are Blank)
            const isAllMonthValuesBlank = Boolean(
              isSignOff &&
              dataRow &&
              (exportMonthCols.length > 0
                ? exportMonthCols.every((c) => {
                    const val = dataRow[c.field]
                    return val === undefined || val === null || String(val).trim() === ''
                  })
                : Object.keys(dataRow)
                    .filter((k) => k.includes('~') || /^(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)/i.test(k))
                    .every((k) => {
                      const val = dataRow[k]
                      return val === undefined || val === null || String(val).trim() === ''
                    })
              )
            )
            const isCategoryHeader = isSignOff && isUomBlank && isAllMonthValuesBlank && hasLabel

            // Parameter & UOM header row detection
            const isParameterHeaderRow = Boolean(
              isSignOff &&
              dataRow &&
              String(labelVal).trim().toLowerCase() === 'parameter'
            )

            if (isCategoryHeader) {
              if (cIdx === 0) {
                cell.bold = true
                cell.background = '#F7C7AC'
                cell.color = '#000000'
              }
            } else if (isParameterHeaderRow) {
              if (cIdx === 0 || cIdx === 1) {
                cell.bold = true
                cell.background = '#DAE9F8'
                cell.color = '#000000'
              }
            }
            if (cell.disabled === undefined) {
              if (isRowNonEditable) {
                cell.disabled = true
              } else {
                const col = leafColumns[cIdx] || visibleColumns[cIdx]
                cell.disabled = col?.editable === false
              }
            }
          }
        })

        if (rowCols > maxCols) {
          maxCols = rowCols
        }
      })

      if (shouldExportGroupByColumn || shouldExportGroupByBlankRow) {
        let groupField = null
        if (Array.isArray(groupBy) && groupBy.length > 0) {
          groupField = typeof groupBy[0] === 'string' ? groupBy[0] : groupBy[0]?.field
        } else if (typeof groupBy === 'string') {
          groupField = groupBy
        } else if (groupBy && typeof groupBy === 'object') {
          groupField = groupBy.field
        }

        if (groupField) {
          const getGroupVal = (item, field) => {
            if (!item || !field) return ''
            if (item[field] !== undefined && item[field] !== null) {
              return String(item[field]).trim()
            }
            const targetLower = String(field).trim().toLowerCase()
            const matchKey = Object.keys(item).find(
              (k) => k.trim().toLowerCase() === targetLower,
            )
            return matchKey && item[matchKey] !== undefined && item[matchKey] !== null
              ? String(item[matchKey]).trim()
              : ''
          }

          // Compute contiguous group ranges from activeRows
          const groupRanges = []
          let currGroup = null
          activeRows.forEach((r, idx) => {
            const val = getGroupVal(r, groupField)
            if (currGroup && currGroup.value === val) {
              currGroup.count += 1
            } else {
              currGroup = { value: val, startIndex: idx, count: 1 }
              groupRanges.push(currGroup)
            }
          })

          if (shouldExportGroupByColumn) {
            // 1. Determine header title from column definitions or fallback to field name
            const groupColDef =
              leafColumns.find(
                (c) => c?.field?.trim().toLowerCase() === groupField.trim().toLowerCase(),
              ) ||
              visibleColumns.find(
                (c) => c?.field?.trim().toLowerCase() === groupField.trim().toLowerCase(),
              ) ||
              columns?.find(
                (c) => c?.field?.trim().toLowerCase() === groupField.trim().toLowerCase(),
              )
            const groupTitle = groupColDef?.title || groupColDef?.headerName || groupField

            // 2. Add header cell to the first header row (spanning all header rows if multiple)
            const firstHeaderRow = sheet.rows.find(
              (r) => r.type === 'header' || r.type === 'group-header',
            )
            if (firstHeaderRow) {
              firstHeaderRow.cells.unshift({
                value: groupTitle,
                bold: true,
                textAlign: 'center',
                verticalAlign: 'center',
                background: '#DFDFDF',
                color: '#000000',
                disabled: true,
                borderTop: HEADER_BORDER,
                borderBottom: HEADER_BORDER,
                borderLeft: HEADER_BORDER,
                borderRight: HEADER_BORDER,
                wrap: true,
                rowSpan: headerRowCount > 1 ? headerRowCount : undefined,
              })
            }

            // 3. Add column width definition to sheet.columns
            if (sheet.columns && Array.isArray(sheet.columns)) {
              sheet.columns.unshift({ autoWidth: true })
            }

            // 4. Unshift merged group cell into the first row of each group
            groupRanges.forEach((grp) => {
              const sheetRowIndex = headerRowCount + grp.startIndex
              const targetRow = sheet.rows[sheetRowIndex]
              if (targetRow && targetRow.type === 'data') {
                targetRow.cells.unshift({
                  value: grp.value,
                  rowSpan: grp.count > 1 ? grp.count : undefined,
                  bold: true,
                  textAlign: 'center',
                  verticalAlign: 'center',
                  background: '#ffffff',
                  color: '#000000',
                  disabled: true,
                  borderTop: CELL_BORDER,
                  borderBottom: CELL_BORDER,
                  borderLeft: CELL_BORDER,
                  borderRight: CELL_BORDER,
                  wrap: true,
                })
              }
            })
          }

          if (shouldExportGroupByBlankRow && groupRanges.length > 0) {
            const firstHeaderRow = sheet.rows.find(
              (r) => r.type === 'header' || r.type === 'group-header',
            )
            const totalCols =
              (sheet.columns && sheet.columns.length) ||
              (firstHeaderRow && firstHeaderRow.cells.length) ||
              maxCols

            for (let i = groupRanges.length - 1; i >= 0; i--) {
              const grp = groupRanges[i]
              const insertIndex = headerRowCount + grp.startIndex + grp.count

              const blankCells = []
              for (let c = 0; c < totalCols; c++) {
                blankCells.push({
                  value: '',
                  background: groupByBlankRowBgColor,
                  color: '#000000',
                  disabled: true,
                  borderTop: CELL_BORDER,
                  borderBottom: CELL_BORDER,
                  borderLeft: CELL_BORDER,
                  borderRight: CELL_BORDER,
                })
              }

              sheet.rows.splice(insertIndex, 0, {
                type: 'data',
                cells: blankCells,
              })
            }
          }
        }
      }

      const targetGrid = extraExportGrid || permissions?.extraExportGrid
      if (targetGrid?.rows && targetGrid?.columns) {
        // Blank row for spacing
        sheet.rows.push({
          type: 'data',
          cells: [{ value: '', disabled: true }],
        })

        // Header row matching web style
        sheet.rows.push({
          type: 'header',
          cells: targetGrid.columns.map((col) => ({
            value: col.title ?? col.headerName ?? '',
            bold: true,
            background: '#DFDFDF',
            color: '#000000',
            textAlign: 'center',
            verticalAlign: 'center',
            disabled: true,
            borderTop: CELL_BORDER,
            borderBottom: CELL_BORDER,
            borderLeft: CELL_BORDER,
            borderRight: CELL_BORDER,
            width: col?.width,
          })),
        })

        // Data rows matching web style
        targetGrid.rows.forEach((r) => {
          sheet.rows.push({
            type: 'data',
            cells: targetGrid.columns.map((col, idx) => {
              const isLabelCol = idx === 0 || col.editable === false
              const val = r[col.field] ?? ''
              return {
                value: val,
                bold: isLabelCol,
                background: isLabelCol ? '#DFDFDF' : '#ffffff',
                color: '#000000',
                textAlign: isLabelCol ? 'left' : 'center',
                verticalAlign: 'center',
                disabled: isLabelCol,
                borderTop: CELL_BORDER,
                borderBottom: CELL_BORDER,
                borderLeft: CELL_BORDER,
                borderRight: CELL_BORDER,
                width: col?.width,
              }
            }),
          })
        })
      }
    })

    _export.current.save(options)
  }
  const handleRowClick = (e) => {
    const item = e?.dataItem || e
    if (!item?.isEditable && item?.isEditable !== undefined) {
      setEdit({})
      return
    }

    const targetId = item?.id !== undefined ? item.id : item?.idFromApi
    if (targetId === undefined) return

    setRows((prev) =>
      (prev || []).map((r) => ({
        ...r,
        inEdit:
          (r.id !== undefined && String(r.id) === String(targetId)) ||
          (r.idFromApi !== undefined && String(r.idFromApi) === String(targetId)),
      })),
    )
  }

  const itemChange = useCallback(
    (e) => {
      setIsRowEdited(true)
      const { dataItem, field, value } = e

      // Guard against undefined field
      if (!field) {
        return
      }

      const itemId = dataItem?.id !== undefined ? dataItem.id : dataItem?.idFromApi

      if (screenType === 'shutdown' && field === 'monthly') {
        const monthDur = calculateMonthDuration(value, AOP_YEAR)
        const [start, end] = getMonthStartEndDate(value, AOP_YEAR)
        if (monthDur) {
          dataItem.durationInHrs = String(monthDur)
        }
        if (start && end) {
          dataItem.maintStartDateTime = start
          dataItem.maintEndDateTime = end
        }
      }

      const isDropdownSiteplant = columns?.some(
        (col) => col.field === 'siteName' && col.type === 'dropdownSiteplant',
      )

      const isCheckboxColumn = (cols) =>
        Array.isArray(cols) &&
        cols.some(
          (col) =>
            (col.field === field && col.type === 'checkbox') ||
            (Array.isArray(col.children) && isCheckboxColumn(col.children)),
        )

      const isCheckboxChange =
        isCheckboxColumn(columns) || dataItem?.type === 'checkbox'

      const targetGroupValue =
        permissions?.singleCheckboxPerGroup &&
        selectiveGroupField &&
        isCheckboxChange &&
        value === true
          ? String(dataItem?.[selectiveGroupField] ?? '').trim()
          : ''

      const shouldEnforceSingleCheckboxInGroup = Boolean(targetGroupValue)

      const siblingsToUncheck = shouldEnforceSingleCheckboxInGroup
        ? (rowsRef.current || []).filter((r) => {
            const rId = r?.id !== undefined ? r.id : r?.idFromApi
            const isSameRow =
              String(rId) === String(itemId) ||
              (r.idFromApi !== undefined &&
                String(r.idFromApi) === String(itemId))
            if (isSameRow) return false
            const rGroupVal = String(r?.[selectiveGroupField] ?? '').trim()
            return rGroupVal === targetGroupValue && Boolean(r?.[field])
          })
        : []

      // First update modifiedCells to accumulate all changes
      let updatedModifiedCells
      setModifiedCells((prev) => {
        // Merge with previous modified cells to get all accumulated changes
        const previousModified = prev[itemId] || {}
        // Ensure that the freshly calculated duration and dates from dataItem override previousModified
        const base = { ...dataItem, ...previousModified, [field]: value, inEdit: true }
        if (screenType === 'shutdown' && field === 'monthly') {
          if (dataItem.durationInHrs) base.durationInHrs = dataItem.durationInHrs
          if (dataItem.maintStartDateTime) base.maintStartDateTime = dataItem.maintStartDateTime
          if (dataItem.maintEndDateTime) base.maintEndDateTime = dataItem.maintEndDateTime
        }

        if (field === 'siteName' && isDropdownSiteplant) {
          base.plantName = ''
        }

        // Apply date calculations if config is provided (convert dates to ISO strings)
        const dateUpdates = applyDateCalculations(
          base,
          field,
          value,
          dateCalculationConfig,
          true,
        )
        Object.assign(base, dateUpdates)

        updatedModifiedCells = base
        const next = { ...prev, [itemId]: base }
        siblingsToUncheck.forEach((sib) => {
          const sibId = sib?.id !== undefined ? sib.id : sib?.idFromApi
          next[sibId] = {
            ...sib,
            ...(prev[sibId] || {}),
            [field]: false,
            inEdit: true,
          }
        })
        return next
      })

      // Then update rows using the accumulated modified data
      setRows((prev) =>
        prev.map((r) => {
          const isTarget =
            String(r.id) === String(itemId) ||
            (r.idFromApi !== undefined && String(r.idFromApi) === String(itemId))
          if (!isTarget) {
            if (
              shouldEnforceSingleCheckboxInGroup &&
              String(r?.[selectiveGroupField] ?? '').trim() ===
                targetGroupValue &&
              Boolean(r?.[field])
            ) {
              return { ...r, [field]: false, inEdit: true }
            }
            return r
          }

          // Handle nested field paths (e.g., "summer.kbpsd")
          const fieldParts = field.split('.')
          const updated = { ...r, inEdit: true }

          if (fieldParts.length === 1) {
            // Simple field
            updated[field] = value
          } else if (fieldParts.length === 2) {
            // Nested field (e.g., summer.kbpsd)
            const [parent, child] = fieldParts
            updated[parent] = { ...updated[parent], [child]: value }
          } else {
            // Deeper nesting (if needed in future)
            updated[field] = value
          }

          if (field === 'siteName' && isDropdownSiteplant) {
            updated.plantName = ''
          }

          // Apply date calculations using the accumulated modified data
          if (updatedModifiedCells && dateCalculationConfig) {
            const { dateField1, dateField2, daysField } = dateCalculationConfig
            // Copy calculated date fields from modifiedCells (which has ISO strings)
            if (updatedModifiedCells[dateField1] && field !== dateField1) {
              updated[dateField1] = new Date(updatedModifiedCells[dateField1])
            }
            if (updatedModifiedCells[dateField2] && field !== dateField2) {
              updated[dateField2] = new Date(updatedModifiedCells[dateField2])
            }
            if (
              updatedModifiedCells[daysField] !== undefined &&
              field !== daysField
            ) {
              updated[daysField] = updatedModifiedCells[daysField]
            }
          }
          return updated
        }),
      )

      // customModifiedCells: always set per-row custom changes (include months if percentChange)
      setCustomModifiedCells((prev) => {
        const base = { ...(prev[itemId] || {}), [field]: value, inEdit: true }

        if (field === 'siteName' && isDropdownSiteplant) {
          base.plantName = ''
        }

        // For customModifiedCells, use dataItem as source for unchanged fields
        const sourceData = { ...dataItem, ...base }
        const dateUpdates = applyDateCalculations(
          sourceData,
          field,
          value,
          dateCalculationConfig,
          true,
        )
        Object.assign(base, dateUpdates)

        const next = {
          ...prev,
          [itemId]: base,
        }
        siblingsToUncheck.forEach((sib) => {
          const sibId = sib?.id !== undefined ? sib.id : sib?.idFromApi
          next[sibId] = {
            ...(prev[sibId] || {}),
            [field]: false,
            inEdit: true,
          }
        })
        return next
      })

      // Call custom itemChange handler if provided
      if (customItemChange) {
        customItemChange(e, setRows, setModifiedCells, setCustomModifiedCells)
      }
    },
    [
      setRows,
      setModifiedCells,
      setCustomModifiedCells,
      customItemChange,
      columns,
      permissions?.singleCheckboxPerGroup,
      selectiveGroupField,
    ],
  )

  // Handle Tab key navigation between editable cells in the grid
  const onTabKeyPressed = (e) => {
    handleTabKeyNavigation({
      e,
      activeCellRef,
      columns,
      hiddenFields,
      rows: processedFlatRows, // Use processed flat rows for correct grouped sequence
      setRows,
      setEdit,
      extractAllColumns,
    })
  }

  const prevModifiedCellsRef = useRef(modifiedCells)

  // Close inline edit mode when user clicks outside the grid container
  useEffect(() => {
    const handleOutsideClick = (e) => {
      // Check if click is on Kendo popup/portal elements (dropdown, date picker, etc.)
      const isKendoPopup = e.target.closest(
        '.k-animation-container, .k-popup, .k-list-container, .k-calendar-container',
      )

      // Check if click is inside another AdvanceKendoTable grid instance
      const isInsideAnotherGrid =
        e.target.closest('.kendo-data-grid') &&
        gridContainerRef.current &&
        !gridContainerRef.current.contains(e.target)

      if (
        gridContainerRef.current &&
        !gridContainerRef.current.contains(e.target) &&
        !isKendoPopup && // Don't close if clicking on Kendo popup elements
        !isInsideAnotherGrid // Don't close if clicking inside another grid instance
      ) {
        setRows((prev) =>
          prev.map((r) => (r.inEdit ? { ...r, inEdit: false } : r)),
        )
        setEdit({})
      }
    }
    document.addEventListener('mousedown', handleOutsideClick)
    return () => document.removeEventListener('mousedown', handleOutsideClick)
  }, [setRows])

  useEffect(() => {
    const isModifiedCellsEmpty = Object.keys(modifiedCells).length === 0
    const isCustomModifiedCellsEmpty =
      Object.keys(customModifiedCells).length === 0
    const wasPreviouslyNotEmpty =
      Object.keys(prevModifiedCellsRef.current).length > 0

    if (isModifiedCellsEmpty && !isCustomModifiedCellsEmpty) {
      setCustomModifiedCells({})
    }

    // Only update if we're transitioning from non-empty to empty
    if (isModifiedCellsEmpty && wasPreviouslyNotEmpty) {
      setEdit({})
      setRows((prev) =>
        prev.map((r) => ({
          ...r,
          inEdit: false,
        })),
      )
    }

    prevModifiedCellsRef.current = modifiedCells
  }, [modifiedCells, customModifiedCells])

  const handleRemarkSave = () => {
    // Use custom remark save handler if provided
    if (customHandleRemarkSave) {
      customHandleRemarkSave()
      return
    }

    setRows((prevRows) => {
      let updatedRow = null
      let keyToUpdate = ''
      const updatedRows = prevRows.map((row) => {
        if (row.id === currentRowId) {
          const keysToUpdate = [
            'aopRemarks',
            'AOPRemarks',
            'remarks',
            'remark',
            'Remark',
            'Remarks',
            'purpose',
            'reasons',
            'majorJobs',
          ].filter((key) => key in row)
          keyToUpdate =
            keysToUpdate[0] || findRemarkColumnField(columns) || 'remark'
          updatedRow = { ...row, [keyToUpdate]: currentRemark, inEdit: true }
          return updatedRow
        }
        return row
      })
      if (updatedRow) {
        setModifiedCells((prev) => ({
          ...prev,
          [updatedRow.id]: updatedRow,
        }))

        // Also update customModifiedCells to highlight the remark field
        setCustomModifiedCells((prev) => ({
          ...prev,
          [updatedRow.id]: {
            ...(prev[updatedRow.id] || {}),
            [keyToUpdate]: currentRemark,
          },
        }))
      }

      return updatedRows
    })

    setRemarkDialogOpen(false)
  }

  const handleAddRow = () => {
    // Use custom add row handler if provided
    if (customAddRow) {
      customAddRow()
      return
    }

    if (isButtonDisabled) return
    setIsButtonDisabled(true)
    // Generate unique ID using timestamp to avoid NaN with non-numeric IDs
    const newRowId = `new_row_${Date.now()}`
    console.log('columns', columns)

    // Helper function to extract all fields from columns including nested ones
    const extractFields = (cols) => {
      const fields = []
      cols.forEach((col) => {
        if (col.field) {
          // It's a leaf column with a field
          fields.push(col.field)
        }
        if (col.children && Array.isArray(col.children)) {
          // It's a parent column with nested children
          fields.push(...extractFields(col.children))
        }
      })
      return fields
    }

    const allFields = extractFields(columns)
    console.log('allFields', allFields)
    const newRow = {
      id: newRowId,
      isNew: true,
      isEditable: true, // Ensure new rows are editable
      ...Object.fromEntries(allFields.map((field) => [field, ''])),
      ...initialFieldValues, // Override with any initial values provided
    }

    console.log('newRow', newRow)

    setRows((prevRows) => [newRow, ...prevRows])

    setTimeout(() => {
      setIsButtonDisabled(false)
    }, 500)
  }

  const saveConfirmation = async () => {
    handleSaveChanges()
    setOpenSaveDialogeBox(false)
    setEdit({})
  }
  const handleDeleteClick = async (params) => {
    setParamsForDelete(params)
    setOpenDeleteDialogeBox(true)
  }
  const deleteTheRecord = async () => {
    deleteRowData(paramsForDelete)
    setOpenDeleteDialogeBox(false)
  }
  const ActionsCell = ({ dataItem, tdProps }) => {
    const isNonDeletable =
      (!dataItem.isEditable && dataItem?.isEditable !== undefined) ||
      dataItem?.hideDelete === true
    if (isNonDeletable) {
      return (
        <td
          {...tdProps}
          style={{
            ...tdProps?.style,
            textAlign: 'center',
            verticalAlign: 'middle',
          }}
        />
      )
    }
    return (
      <td
        {...tdProps}
        style={{
          ...tdProps?.style,
          textAlign: 'center',
          verticalAlign: 'middle',
        }}
      >
        <SvgIcon
          onClick={() => !READ_ONLY && handleDeleteClick(dataItem)}
          icon={trashIcon}
          themeColor='dark'
        />
      </td>
    )
  }
  const saveModalOpen = async () => {
    setIsButtonDisabled(true)
    setOpenSaveDialogeBox(true)
    setTimeout(() => {
      setIsButtonDisabled(false)
    }, 500)
  }
  const approveModalOpen = async () => {
    if (onApproveClick) {
      onApproveClick()
    }
  }
  const handleCalculateBtn = async () => {
    if (permissions?.showCalulcationPromt) {
      openCalculateDialogBox()
    } else {
      setIsButtonDisabled(true)
      handleCalculate()
      setTimeout(() => {
        setIsButtonDisabled(false)
      }, 500)
    }
  }
  const handleRefreshConfirm = async () => {
    setOpenRefreshDialog(false)
    await handleRefresh()
  }

  const handleRefresh = async () => {
    setIsButtonDisabled(true)
    try {
      if (onRefresh) {
        await onRefresh()
      } else {
        fetchData()
      }
    } catch (error) {
      console.error('Error saving refresh data:', error)
    } finally {
      setTimeout(() => {
        setIsButtonDisabled(false)
      }, 500)
    }
  }

  const handleDeleteMultiple = () => {
    if (permissions?.deleteMultiple && selectedRows?.length > 0) {
      handleDeleteSelected(selectedRows)
      setSelectedRows([])
      setDeleteMultipleConfirms(false)
    } else {
      handleDeleteSelected()
      setDeleteMultipleConfirms(false)
    }
  }

  const handleOpenDeleteMultipleDialog = () => {
    setDeleteMultipleConfirms(true)
  }

  const handleSelectionActionConfirm = async () => {
    setOpenSelectionDialog(false)
    const selectedIds = [...selectedRows]
    setSelectedRows([])
    if (selectionAction?.onConfirm) {
      await selectionAction.onConfirm(selectedIds)
    }
  }

  const RemarkCell = (props) => {
    const {
      dataItem,
      field,
      onRemarkClick,
      isSorted,
      tdProps,
      selectionChange,
      showPlaceholder = true,
      ...restProps
    } = props
    const rawValue = dataItem[field]
    const displayText = String(rawValue ?? '')
    const rowId = dataItem.id

    // Check if row is editable
    const isRowEditable = !(
      !dataItem.isEditable && dataItem?.isEditable !== undefined
    )

    // Check if this remark field was edited
    const isEdited = Object.prototype.hasOwnProperty.call(
      customModifiedCells?.[rowId] || {},
      field,
    )

    return (
      <td
        {...tdProps}
        title={displayText}
        style={{
          ...tdProps?.style,
          cursor: isRowEditable ? 'pointer' : 'not-allowed',
          color:
            isEdited && displayText ? 'orange' : rawValue ? 'inherit' : 'gray',
          fontWeight: isEdited && displayText ? 700 : 500,
          fontFamily: 'Honeywell Sans Web, Inter, sans-serif',
          fontSize: '15px',
          overflow: 'hidden',
          textOverflow: 'ellipsis',
          whiteSpace: 'nowrap',
          opacity: isRowEditable ? 1 : 0.6,
        }}
        className={`${tdProps?.className || ''} remark-cell ${isEdited ? 'edited-cell' : ''}`.trim()}
        onClick={(e) => {
          e.preventDefault()
          e.stopPropagation()
        }}
        onDoubleClick={(e) => {
          e.preventDefault()
          e.stopPropagation()
          if (!isRowEditable) {
            return
          }
          onRemarkClick(dataItem)
          setEdit?.({})
        }}
      >
        {displayText || (showPlaceholder ? 'Add remark' : '')}
      </td>
    )
  }

  const CustomRow = useCallback(({ dataItem, className, ...rest }) => {
    const isDisabled =
      !dataItem.isEditable && dataItem?.isEditable !== undefined
    const rowClassName = [
      className,
      isDisabled ? 'custom-disabled-row' : '',
      dataItem.isBold ? 'custom-bold-row' : '',
    ]
      .filter(Boolean)
      .join(' ')
    return (
      <tr
        {...rest?.trProps}
        className={rowClassName}
        style={{ width: '200px' }}
      >
        {rest.children}
      </tr>
    )
  }, [])

  const RedHighlightCell = (props) => {
    const {
      dataItem,
      field,
      tdProps,
      children,
      customModifiedCells,
      allRedCell,
      format = null,
    } = props
    const rowId = dataItem.id
    // Handle nested fields like 'apr.kbpsd'
    let value = field?.includes('.')
      ? getNestedValue(dataItem, field)
      : dataItem[field]
    let formattedValue = value

    // Format Date objects as strings
    if (value instanceof Date) {
      formattedValue = value.toLocaleString('en-GB', {
        day: '2-digit',
        month: '2-digit',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        hour12: true,
      })
    }
    // Apply Kendo number format if provided
    else if (
      format &&
      (typeof value === 'number' || typeof value === 'string')
    ) {
      const isDaysUom =
        permissions?.isDaysUomInInteger &&
        String(dataItem?.UOM || dataItem?.uom || '').trim().toLowerCase() ===
        'days'
      const numValue = typeof value === 'string' ? parseFloat(value) : value
      if (!isNaN(numValue)) {
        formattedValue = isDaysUom
          ? String(Math.round(numValue))
          : applyKendoNumberFormat(value ?? numValue, format)
      }
    }

    if (disableRedHighlight) {
      return (
        <td
          {...tdProps}
          title={
            convertScientificValue
              ? convertFromScientificNotation(value)
              : value
          }
          style={{
            ...tdProps?.style,
            color: getCellTextColor(dataItem, field),
            '--grid-cell-color': getCellTextColor(dataItem, field),
          }}
        >
          {children}
        </td>
      )
    }

    const isEdited = Object.prototype.hasOwnProperty.call(
      customModifiedCells?.[rowId] || {},
      field,
    )

    const month = field
    const normId = dataItem.materialFkId || dataItem.NormParameter_FK_Id

    const isRedFromAllRedCell = allRedCell?.some(
      (cell) =>
        cell.month === month &&
        cell.NormParameter_FK_Id?.toLowerCase() === normId?.toLowerCase(),
    )

    const shouldHighlight = isEdited || isRedFromAllRedCell

    return (
      <td
        {...tdProps}
        title={convertFromScientificNotation(value) ?? value}
        className={`${tdProps?.className || ''} ${shouldHighlight ? 'edited-cell' : ''}`.trim()}
        style={{
          ...tdProps?.style,
          color: getCellTextColor(dataItem, field),
          '--grid-cell-color': getCellTextColor(dataItem, field),
        }}
      >
        {formattedValue}
      </td>
    )
  }

  const RedHighlightCell2 = (props) => {
    const {
      dataItem,
      field,
      tdProps,
      children,
      customModifiedCells,
      allRedCell,
      allRedCell2,
      format = null,
    } = props
    const rowId = dataItem.id
    // Handle nested fields like 'apr.kbpsd'
    let value = field?.includes('.')
      ? getNestedValue(dataItem, field)
      : dataItem[field]
    let formattedValue = value

    // Apply Kendo number format if provided
    if (format && (typeof value === 'number' || typeof value === 'string')) {
      const isDaysUom =
        permissions?.isDaysUomInInteger &&
        String(dataItem?.UOM || dataItem?.uom || '').trim().toLowerCase() ===
        'days'
      const numValue = typeof value === 'string' ? parseFloat(value) : value
      if (!isNaN(numValue)) {
        formattedValue = isDaysUom
          ? String(Math.round(numValue))
          : applyKendoNumberFormat(value ?? numValue, format)
      }
    }

    if (disableRedHighlight) {
      return (
        <td
          {...tdProps}
          title={
            convertScientificValue
              ? convertFromScientificNotation(value)
              : value
          }
          style={{
            color: getCellTextColor(dataItem, field),
            '--grid-cell-color': getCellTextColor(dataItem, field),
          }}
        >
          {formattedValue}
        </td>
      )
    }

    const isEdited = Object.prototype.hasOwnProperty.call(
      customModifiedCells?.[rowId] || {},
      field,
    )

    const month = field

    const normId = dataItem.materialFKId || dataItem.NormParameter_FK_Id

    const matchedCell = allRedCell?.find(
      (cell) =>
        cell.month?.toLowerCase() === month?.toLowerCase() &&
        cell.NormParameter_FK_Id?.toLowerCase() === normId?.toLowerCase(),
    )

    const getMonthNumber = (m) => {
      if (m == null) return null
      const map = {
        january: 1,
        february: 2,
        march: 3,
        april: 4,
        may: 5,
        june: 6,
        july: 7,
        august: 8,
        september: 9,
        october: 10,
        november: 11,
        december: 12,
      }
      const lower = String(m).trim().toLowerCase()
      return map[lower] || Number(lower) || null
    }

    const isRedFromAllRedCell = allRedCell2?.some((cell) => {
      const cellMonthNum = getMonthNumber(cell.month)
      const fieldMonthNum = getMonthNumber(month)

      const sameMonth = cellMonthNum === fieldMonthNum
      const sameNormId =
        cell.normParameterFKId?.toLowerCase() === normId?.toLowerCase()

      return sameMonth && sameNormId
    })

    let highlightColor
    let highlightColorFullCell = false

    if (isEdited || isRedFromAllRedCell) {
      highlightColor = 'orange'
    } else if (matchedCell?.mode === 'Propane(1Z)') {
      highlightColor = 'red'
    } else if (matchedCell?.mode === 'Propane(2Z)') {
      highlightColor = 'green'
    } else if (matchedCell?.mode === 'Copied') {
      highlightColor = 'purple'
      highlightColorFullCell = true
    }

    return (
      <td
        {...tdProps}
        title={convertFromScientificNotation(value) ?? value}
        className={`${tdProps?.className || ''} ${highlightColor ? 'edited-cell' : ''}`.trim()}
        style={{
          color:
            highlightColor && highlightColor !== 'orange'
              ? highlightColor
              : getCellTextColor(dataItem, field) || undefined,
          '--grid-cell-color': getCellTextColor(dataItem, field) || undefined,
          ...tdProps?.style,
        }}
      >
        {permissions?.isDaysUomInInteger && String(dataItem?.UOM || dataItem?.uom || '').trim().toLowerCase() === 'days' && (typeof value === 'number' || (typeof value === 'string' && value.trim() !== '')) && !isNaN(parseFloat(value))
          ? String(Math.round(parseFloat(value)))
          : children}
      </td>
    )
  }

  const BooleanHighlightCell = (props) => {
    const {
      dataItem,
      field,
      tdProps,
      customModifiedCells,
      allRedCell,
      disableRedHighlight = false,
    } = props

    const value = dataItem[field]
    const rowId = dataItem.id
    const displayValue =
      typeof value === 'boolean' ? (value ? 'Yes' : 'No') : value

    if (disableRedHighlight) {
      return (
        <td
          {...tdProps}
          title={displayValue}
          style={{ textAlign: 'center', ...tdProps?.style }}
        >
          {displayValue}
        </td>
      )
    }

    // Check if this cell was modified
    const isEdited = Object.prototype.hasOwnProperty.call(
      customModifiedCells?.[rowId] || {},
      field,
    )

    const month = field
    const normId = dataItem.materialFkId || dataItem.NormParameter_FK_Id

    // Check if this cell is in the red highlight list
    const isRedFromAllRedCell = allRedCell?.some(
      (cell) =>
        cell.month === month &&
        cell.NormParameter_FK_Id?.toLowerCase() === normId?.toLowerCase(),
    )

    const shouldHighlight = isEdited || isRedFromAllRedCell

    return (
      <td
        {...tdProps}
        title={displayValue}
        className={`${tdProps?.className || ''} ${shouldHighlight ? 'edited-cell' : ''}`.trim()}
        style={{
          ...tdProps?.style,
          textAlign: 'center',
        }}
      >
        {displayValue}
      </td>
    )
  }

  const SimpleHeaderWithTooltip = (props) => {
    const { ariaSort, ...restThProps } = props.thProps || {}
    const subtitle = props.subtitle

    return (
      <th
        {...restThProps}
        aria-sort={ariaSort}
        title={props.title}
        style={{
          ...restThProps?.style,
          padding: '0px',
          // borderRight: '1px solid #878787',
          textAlign: 'start',
          width: { ...restThProps['width'] },
        }}
      >
        <Tooltip
          position='top'
          anchorElement='target'
          parentTitle={true}
          className='test'
        >
          <div style={{ display: 'flex', flexDirection: 'column', gap: '2px' }}>
            <div>{props.children}</div>
            {subtitle && (
              <div
                style={{
                  fontSize: '0.75rem',
                  fontWeight: 'normal',
                  fontStyle: 'italic',
                }}
              >
                {subtitle}
              </div>
            )}
          </div>
        </Tooltip>
      </th>
    )
  }

  // Helper to create header cell with subtitle
  const createHeaderWithSubtitle = (subtitle) => {
    const HeaderWithSubtitle = (props) => (
      <SimpleHeaderWithTooltip {...props} subtitle={subtitle} />
    )
    HeaderWithSubtitle.displayName = `HeaderWithSubtitle(${subtitle})`
    return HeaderWithSubtitle
  }

  const {
    activeFilters,
    getColumnTitle,
    handleRemoveFilter,
    handleClearAllFilters,
  } = useFilterChips(filter, setFilter, columns)

  const ColumnMenuCheckboxFilter = getColumnMenuCheckboxFilter(rows)

  const isColumnActive = (field, filter, sort) => {
    return (
      isColumnMenuFilterActive(field, filter) ||
      isColumnMenuSortActive(field, sort)
    )
  }

  // Helper to check if a cell is editable based on conditional rules
  const isCellEditableByCondition = (dataItem, col) => {
    // Check per-cell configuration from code
    if (dataItem?.nonEditableFields?.includes(col.field)) return false;
    if (dataItem?.editableFields && !dataItem?.editableFields?.includes(col.field)) return false;

    if (!col.conditionalEditable) return true

    const { dependsOn, editableValues } = col.conditionalEditable
    const dependentValue = dataItem[dependsOn]

    // Cell is editable only if dependent field value is in editableValues
    return editableValues.includes(dependentValue)
  }

  const renderMultipleSelectionCheckbox = () => {
    return (
      <GridColumn
        field='selected'
        width='50px'
        cells={{
          data: (props) => (
            <td
              {...props.tdProps}
              style={{ ...props.tdProps?.style, textAlign: 'center' }}
              onClick={(e) => e.stopPropagation()}
            >
              <Checkbox
                checked={selectedRows?.includes(props.dataItem?.idFromApi)}
                onChange={() => {
                  const id = props.dataItem?.idFromApi
                  if (selectedRows?.includes(id)) {
                    setSelectedRows(selectedRows?.filter((r) => r !== id))
                  } else {
                    setSelectedRows([...selectedRows, id])
                  }
                }}
              />
            </td>
          ),
          headerCell: (props) => (
            <th
              {...props.thProps}
              style={{ ...props.thProps?.style, textAlign: 'center' }}
            >
              {showSelectAll && (
                <Checkbox
                  checked={
                    selectedRows?.length > 0 &&
                    selectedRows?.length === rows?.length
                  }
                  onChange={(e) => {
                    e?.stopPropagation?.()
                    const checked = e?.value ?? e?.target?.checked ?? false
                    if (checked) {
                      setSelectedRows(rows.map((r) => r?.idFromApi))
                    } else {
                      setSelectedRows([])
                    }
                  }}
                />
              )}
            </th>
          ),
        }}
      />
    )
  }

  const renderColumns = (cols, filter, sort) =>
    cols.map((col, idx) => {
      // Determine if column is editable, considering conditional editing rules
      let isEditable = !READ_ONLY && col.editable === true

      // Support conditional editing based on another field's value
      if (isEditable && col.conditionalEditable) {
        const { dependsOn, editableValues } = col.conditionalEditable
        // For each row, check if the dependent field value allows editing
        // This will be checked per-row in the cell editor
        isEditable = true // Column is editable, but per-row logic will apply
      }

      const isActive = isColumnActive(col.field, filter, sort)

      const headerColorClass = undefined
      if (col.children) {
        return (
          <GridColumn
            key={col.title || idx}
            title={col.title}
            headerClassName='center-group-header'
            locked={col?.locked || false}
          >
            {renderColumns(col.children, filter, sort)}
          </GridColumn>
        )
      }

      // Merged Cells Handler
      if (col.type === 'mergedCells' && col.cell) {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={false}
            filterable={false}
            className={col.className || 'k-text-center'}
            headerClassName={col.headerClassName || 'k-text-center'}
            cells={{
              data: col.cell,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            width={setWidth(col?.minWidth || col?.widthT || 80)}
          />
        )
      }

      // Textarea type handler (for dialog-based editing)
      if (col.type === 'textarea') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            width={setWidth(col?.minWidth || 120)}
            locked={col?.locked || false}
            className={!isEditable ? 'non-editable-cell' : undefined}
            cells={{
              data: (cellProps) => {
                const cellIsEditable = isEditable && cellProps.dataItem?.isEditable !== false && isCellEditableByCondition(cellProps.dataItem, col);
                return (
                  <RemarkCell
                    {...cellProps}
                    showPlaceholder={col.showPlaceholder}
                    onRemarkClick={cellIsEditable ? handleRemarkCellClick : () => {}}
                  />
                );
              },
              headerCell: SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            headerClassName={isActive ? 'active-column' : ''}
          />
        )
      }

      if (
        [
          'aopRemarks',
          'remarks',
          'remark',
          'Remark',
          'purpose',
          'reasons',
        ].includes(col.field)
      ) {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            width={setWidth(col?.minWidth || 120)}
            locked={col?.locked || false}
            className={!isEditable ? 'non-editable-cell' : ''}
            cells={{
              data: (cellProps) => {
                const cellIsEditable = isEditable && cellProps.dataItem?.isEditable !== false && isCellEditableByCondition(cellProps.dataItem, col);
                return (
                  <RemarkCell
                    {...cellProps}
                    onRemarkClick={cellIsEditable ? handleRemarkCellClick : () => {}}
                  />
                );
              },
              headerCell: SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            headerClassName={isActive ? 'active-column' : ''}
          />
        )
      }
      if (dateFields.includes(col.field)) {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            locked={col?.locked || false}
            cells={{
              edit: { date: DateOnlyPicker },
              data: toolTipRenderer,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            format='{0:dd-MM-yyyy}'
            editor='date'
            editable={isEditable}
            hidden={col.hidden}
            className={!isEditable ? 'non-editable-cell' : ''}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }
      if (col.type == 'dateTime') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            locked={col?.locked || false}
            cells={{
              edit: {
                date:
                  col?.type == 'dateTime'
                    ? (props) => (
                        <DateTimePickerEditor
                          {...props}
                          isFinancialYear={col.isFinancialYear !== false}
                        />
                      )
                    : DateOnlyPicker,
              },
              data: (props) => (
                <RedHighlightCell
                  {...props}
                  customModifiedCells={customModifiedCells}
                  allRedCell={allRedCell}
                  disableRedHighlight={disableRedHighlight}
                  format={col.format}
                />
              ),
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            format={
              col.type == 'dateTime'
                ? '{0:dd-MM-yyyy hh:mm a}'
                : '{0:dd-MM-yyyy}'
            }
            editor='date'
            hidden={col.hidden}
            filter='date'
            columnMenu={ColumnMenuCheckboxFilterDate}
            editable={isEditable}
            className={!isEditable ? 'non-editable-cell' : ''}
            width={col?.width}
          />
        )
      }
      if (col.field.includes('durationInHrs')) {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            locked={col?.locked || false}
            editable={isEditable}
            columnMenu={ColumnMenuCheckboxFilter}
            hidden={col.hidden}
            format={'{0:n2}'}
            className={!isEditable ? 'non-editable-cell' : ''}
            cells={{
              edit: { text: DurationEditor },
              data: (cellProps) => (
                <DurationDisplayWithTooltipCell
                  {...cellProps}
                  customModifiedCells={customModifiedCells}
                  allRedCell={allRedCell}
                />
              ),
            }}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }
      if (col.type === 'numberNonGrey') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            className={
              !isEditable ? 'k-number-right-disabled' : 'k-number-right'
            }
            editable={isEditable}
            headerClassName={isActive ? 'active-column' : ''}
            cells={{
              edit: {
                text: getStableEditCell(
                  `jmd${IS_CPP_JMD}:numberNonGrey:${col.field}`,
                  function NoSpinnerNumericEditCell(cellProps) {
                    return (
                      <NoSpinnerNumericEditor
                        {...cellProps}
                        autoSelect={IS_CPP_JMD}
                      />
                    )
                  },
                ),
              },
              data: toolTipRenderer,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      if (col.type === 'number') {
        // Determine which numeric editor to use based on min/max constraints
        const hasMinMaxConstraints =
          col.minValue !== undefined || col.maxValue !== undefined

        // Resolve minValue and maxValue from dataItem if they are string references
        const getResolvedValue = (value, dataItem) => {
          if (typeof value === 'string') {
            return dataItem[value]
          }
          return value
        }

        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            className={
              !isEditable ? 'k-number-right-disabled' : 'k-number-right'
            }
            editable={isEditable}
            headerClassName={isActive ? 'active-column' : ''}
            cells={{
              edit: hasMinMaxConstraints
                ? {
                    text: getStableEditCell(
                      `jmd${IS_CPP_JMD}:numberMinMax:${col.field}:${col.minValue}|${col.maxValue}|${col.wholeNumberOnly}|${col.errorMessage}`,
                      function NumericMinMaxEditCell(cellProps) {
                        return (
                          <NumericEditorWithMinMax
                            {...cellProps}
                            min={getResolvedValue(col.minValue, cellProps.dataItem)}
                            max={getResolvedValue(col.maxValue, cellProps.dataItem)}
                            wholeNumberOnly={col.wholeNumberOnly === true}
                            errorMessage={col.errorMessage}
                            autoSelect={IS_CPP_JMD}
                          />
                        )
                      },
                    ),
                  }
                : {
                    text: getStableEditCell(
                      `jmd${IS_CPP_JMD}:number:${col.field}`,
                      function NoSpinnerNumericEditCell(cellProps) {
                        return (
                          <NoSpinnerNumericEditor
                            {...cellProps}
                            autoSelect={IS_CPP_JMD}
                          />
                        )
                      },
                    ),
                  },
              data: (props) =>
                showThreeColors ? (
                  <RedHighlightCell2
                    {...props}
                    customModifiedCells={customModifiedCells}
                    allRedCell={allRedCell}
                    allRedCell2={allRedCell2}
                    disableRedHighlight={disableRedHighlight}
                    format={col.format}
                  />
                ) : (
                  <RedHighlightCell
                    {...props}
                    customModifiedCells={customModifiedCells}
                    allRedCell={allRedCell}
                    disableRedHighlight={disableRedHighlight}
                    format={col.format}
                  />
                ),
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      if (col.type === 'number1' && permissions.dropdownCell) {
        // Special handler for Pigging Status dropdown in SteadyStateConsumption
        const dropdownOptions = [
          { value: '4', label: 'P-4' },
          { value: '5', label: 'P-5' },
          { value: '1', label: 'NP' },
          { value: '2', label: 'P' },
          { value: '0', label: 'NR' },
        ]

        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={
              !isEditable ? 'k-number-right-disabled' : 'k-number-right'
            }
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: {
                text: getStableEditCell(
                  `jmd${IS_CPP_JMD}:number1Dropdown:${col.field}`,
                  function Number1DropdownEditCell(cellProps) {
                    const isPiggingStatus =
                      cellProps.dataItem?.normParameterTypeName ===
                        'Pigging Status' ||
                      cellProps.dataItem?.productName ==
                        'Pigging (P)/Non-Pigging (NP)'

                    if (isPiggingStatus) {
                      return (
                        <SelectCellEditor
                          {...cellProps}
                          options={dropdownOptions}
                          textField='label'
                          valueField='value'
                          placeholder='Select...'
                        />
                      )
                    }

                    return (
                      <NoSpinnerNumericEditor
                        {...cellProps}
                        autoSelect={IS_CPP_JMD}
                      />
                    )
                  },
                ),
              },
              data: (props) => {
                const isPiggingStatus =
                  props.dataItem?.normParameterTypeName === 'Pigging Status' ||
                  props.dataItem?.productName == 'Pigging (P)/Non-Pigging (NP)'

                if (isPiggingStatus) {
                  return createSelectToolTipRenderer(
                    dropdownOptions,
                    toolTipRenderer,
                  )({ ...props, displayMode: 'label' })
                }

                return toolTipRenderer(props)
              },
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      if (col.type === 'number1') {
        // Determine which numeric editor to use based on min/max constraints
        const hasMinMaxConstraints =
          col.minValue !== undefined || col.maxValue !== undefined

        // Resolve minValue and maxValue from dataItem if they are string references
        const getResolvedValue = (value, dataItem) => {
          if (typeof value === 'string') {
            return dataItem[value]
          }
          return value
        }

        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={
              !isEditable ? 'k-number-right-disabled' : 'k-number-right'
            }
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: {
                text: getStableEditCell(
                  `jmd${IS_CPP_JMD}:number1:${col.field}:${col.minValue}|${col.maxValue}|${col.wholeNumberOnly}|${col.errorMessage}|${col.allowNegative}`,
                  function Number1EditCell(cellProps) {
                    // Check if cell is editable based on conditional rules
                    const cellEditableByCondition = isCellEditableByCondition(
                      cellProps.dataItem,
                      col,
                    )

                    // If not editable by condition, show disabled display cell
                    if (!cellEditableByCondition) {
                      return (
                        <td
                          style={{
                            backgroundColor: '#f5f5f5',
                            color:
                              getCellTextColorRef.current?.(
                                cellProps.dataItem,
                                col.field,
                              ) || '#999',
                            '--grid-cell-color':
                              getCellTextColorRef.current?.(
                                cellProps.dataItem,
                                col.field,
                              ) || undefined,
                            padding: '3px 6px',
                            cursor: 'not-allowed',
                          }}
                        >
                          {cellProps.dataItem[col.field]}
                        </td>
                      )
                    }

                    // Otherwise show the appropriate editor
                    if (hasMinMaxConstraints) {
                      return (
                        <NumericEditorWithMinMax
                          {...cellProps}
                          min={getResolvedValue(col.minValue, cellProps.dataItem)}
                          max={getResolvedValue(col.maxValue, cellProps.dataItem)}
                          wholeNumberOnly={col.wholeNumberOnly === true}
                          errorMessage={col.errorMessage}
                          autoSelect={IS_CPP_JMD}
                        />
                      )
                    }

                    return (
                      <NoSpinnerNumericEditor
                        {...cellProps}
                        allowNegative={col.allowNegative === true}
                        autoSelect={IS_CPP_JMD}
                      />
                    )
                  },
                ),
              },
              data: col.customCell
                ? (props) => (
                    <col.customCell
                      {...props}
                      customModifiedCells={customModifiedCells}
                    />
                  )
                : (props) =>
                    showThreeColors ? (
                      <RedHighlightCell2
                        {...props}
                        customModifiedCells={customModifiedCells}
                        allRedCell={allRedCell}
                        allRedCell2={allRedCell2}
                        disableRedHighlight={disableRedHighlight}
                        format={col.format}
                      />
                    ) : (
                      <RedHighlightCell
                        {...props}
                        customModifiedCells={customModifiedCells}
                        allRedCell={allRedCell}
                        disableRedHighlight={disableRedHighlight}
                        format={col.format}
                      />
                    ),
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      if (col.type === 'wholeNumber') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={
              !isEditable ? 'k-number-right-disabled' : 'k-number-right'
            }
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: {
                text: getStableEditCell(
                  `jmd${IS_CPP_JMD}:wholeNumber:${col.field}`,
                  function WholeNumberEditCell(cellProps) {
                    return (
                      <NumberCellEditor
                        {...cellProps}
                        wholeNumberOnly={true}
                        autoSelect={IS_CPP_JMD}
                      />
                    )
                  },
                ),
              },
              data: (props) =>
                showThreeColors ? (
                  <RedHighlightCell2
                    {...props}
                    customModifiedCells={customModifiedCells}
                    allRedCell={allRedCell}
                    allRedCell2={allRedCell2}
                    disableRedHighlight={disableRedHighlight}
                    format={col.format}
                  />
                ) : (
                  <RedHighlightCell
                    {...props}
                    customModifiedCells={customModifiedCells}
                    allRedCell={allRedCell}
                    disableRedHighlight={disableRedHighlight}
                    format={col.format}
                  />
                ),
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      if (col.type === 'uomWholeNumber' || col.uomWholeNumber) {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={
              !isEditable ? 'k-number-right-disabled' : 'k-number-right'
            }
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: {
                text: (cellProps) => (
                  <UomNumberCellEditor
                    {...cellProps}
                    allowNegative={col.allowNegative === true}
                  />
                ),
              },
              data: (props) =>
                showThreeColors ? (
                  <RedHighlightCell2
                    {...props}
                    customModifiedCells={customModifiedCells}
                    allRedCell={allRedCell}
                    allRedCell2={allRedCell2}
                    disableRedHighlight={disableRedHighlight}
                    format={col.format}
                  />
                ) : (
                  <RedHighlightCell
                    {...props}
                    customModifiedCells={customModifiedCells}
                    allRedCell={allRedCell}
                    disableRedHighlight={disableRedHighlight}
                    format={col.format}
                  />
                ),
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      //New Creted Code for Text Type
      if (col.type == 'text') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={!isEditable ? 'k-left-disabled' : undefined}
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: { text: TextCellEditorUpdated },
              data: toolTipRenderer,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            // filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT || col?.width)}
          />
        )
      }
      //New Creted Code for Text Type
      if (col.type == 'long-text') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={!isEditable ? 'k-left-disabled' : undefined}
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: {
                text: (cellProps) => {
                  // Check if cell is editable based on conditional rules
                  const cellEditableByCondition = isCellEditableByCondition(
                    cellProps.dataItem,
                    col,
                  )

                  // If not editable by condition, show disabled display cell
                  if (!cellEditableByCondition) {
                    return (
                      <td
                        style={{
                          backgroundColor: '#f5f5f5',
                          color:
                            getCellTextColor(cellProps.dataItem, col.field) ||
                            '#999',
                          '--grid-cell-color':
                            getCellTextColor(cellProps.dataItem, col.field) ||
                            undefined,
                          padding: '3px 6px',
                          cursor: 'not-allowed',
                        }}
                      >
                        {cellProps.dataItem[col.field]}
                      </td>
                    )
                  }

                  return <TextCellEditorUpdated {...cellProps} />
                },
              },
              data: toolTipRenderer,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            // filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT || col?.width)}
          />
        )
      }

      // Row-Based Type - uses custom cells from RowBasedKendoTable wrapper
      if (col.type === 'row-based' && col.cells) {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={
              !isEditable ? 'k-number-right-disabled' : 'k-number-right'
            }
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              ...col.cells,
              headerCell: SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      // Conditional Type - handles both dropdown and numeric based on row data
      if (col.type === 'conditional') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={
              !isEditable ? 'k-number-right-disabled' : 'k-number-right'
            }
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: {
                text: (cellProps) => (
                  <ConditionalCellEditor {...cellProps} format={col.format} />
                ),
              },
              data: (props) =>
                showThreeColors ? (
                  <RedHighlightCell2
                    {...props}
                    customModifiedCells={customModifiedCells}
                    allRedCell={allRedCell}
                    allRedCell2={allRedCell2}
                    disableRedHighlight={disableRedHighlight}
                    format={col.format}
                  />
                ) : (
                  <RedHighlightCell
                    {...props}
                    customModifiedCells={customModifiedCells}
                    allRedCell={allRedCell}
                    disableRedHighlight={disableRedHighlight}
                    format={col.format}
                  />
                ),
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }
      if (col?.type === 'dropdownSiteplant') {
        const isSiteColumn = col.field === 'siteName'

        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            cells={{
              edit: {
                text: (cellProps) => {
                  let options = []
                  if (isSiteColumn) {
                    options = siteDropdown.map((s) => ({
                      label: s.displayName || s.name,
                      value: s.name,
                    }))
                  } else {
                    const selectedSiteName = cellProps.dataItem.siteName
                    const site = siteDropdown.find(
                      (s) => s.name === selectedSiteName,
                    )
                    const plants = site?.plants || []
                    options = plants.map((p) => ({
                      label: p.displayName || p.name,
                      value: p.name,
                    }))
                  }
                  return (
                    <SelectCellEditor
                      {...cellProps}
                      options={options}
                      textField='label'
                      valueField='value'
                      placeholder='Select...'
                      searchable={col.searchable || false}
                      showClearOption={col.showClearOption || false}
                    />
                  )
                },
              },
              data: (props) => {
                let options = []
                if (isSiteColumn) {
                  options = siteDropdown.map((s) => ({
                    label: s.displayName || s.name,
                    value: s.name,
                  }))
                } else {
                  const selectedSiteName = props.dataItem.siteName
                  const site = siteDropdown.find(
                    (s) => s.name === selectedSiteName,
                  )
                  const plants = site?.plants || []
                  options = plants.map((p) => ({
                    label: p.displayName || p.name,
                    value: p.name,
                  }))
                }
                return createSelectToolTipRenderer(
                  options,
                  toolTipRenderer,
                )({ ...props, displayMode: col.displayMode || 'label' })
              },
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            className={!isEditable ? 'non-editable-cell' : ''}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }
      if (col?.type === 'select') {
        const isDynamic = !!col.dynamicOptions

        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            cells={{
              edit: {
                text: (cellProps) => {
                  // Check if cell is editable based on conditional rules
                  const cellEditableByCondition = isCellEditableByCondition(
                    cellProps.dataItem,
                    col,
                  )
                  if (!cellEditableByCondition) {
                    const resolvedOptions = isDynamic
                      ? col.getOptions(cellProps.dataItem)
                      : col.options
                    return createSelectToolTipRenderer(
                      resolvedOptions,
                      toolTipRenderer,
                    )({
                      ...cellProps,
                      displayMode: col.displayMode || 'label',
                      tdProps: {
                        ...cellProps.tdProps,
                        className:
                          `${cellProps.tdProps?.className || ''} non-editable-cell`.trim(),
                      },
                    })
                  }

                  // Resolve options per-row here, where cellProps.dataItem is available
                  const resolvedOptions = isDynamic
                    ? col.getOptions(cellProps.dataItem)
                    : col.options
                  return (
                    <SelectCellEditor
                      {...cellProps}
                      options={resolvedOptions}
                      textField='label'
                      valueField='value'
                      placeholder='Select...'
                      searchable={col.searchable || false}
                      showClearOption={col.showClearOption || false}
                      returnFullObject={col.returnFullObject || false}
                      keyboardNavigation={col.keyboardNavigation || false}
                    />
                  )
                },
              },
              data: (props) => {
                // Resolve options per-row here, where props.dataItem is available
                const resolvedOptions = isDynamic
                  ? col.getOptions(props.dataItem)
                  : col.options
                // If conditional rules block editing for this row, add the
                // non-editable-cell class so the display cell gets gray styling.
                const blockedByCondition =
                  col.conditionalEditable &&
                  !isCellEditableByCondition(props.dataItem, col)
                return createSelectToolTipRenderer(
                  resolvedOptions,
                  toolTipRenderer,
                )({
                  ...props,
                  displayMode: col.displayMode || 'label',
                  tdProps: blockedByCondition
                    ? {
                        ...props.tdProps,
                        className:
                          `${props.tdProps?.className || ''} non-editable-cell`.trim(),
                      }
                    : props.tdProps,
                })
              },
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            className={!isEditable ? 'non-editable-cell' : ''}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }
      if (col?.type === 'customSelect' || col?.cellEditor) {
        const isDynamic = !!col.dynamicOptions
        const EditorComponent = col.cellEditor

        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            cells={{
              edit: {
                text: (cellProps) => {
                  const resolvedOptions = isDynamic
                    ? col.getOptions(cellProps.dataItem)
                    : col.options
                  return (
                    <EditorComponent
                      {...cellProps}
                      options={resolvedOptions}
                      textField={col.textField || 'label'}
                      valueField={col.valueField || 'value'}
                      placeholder={col.placeholder || 'Select...'}
                      searchable={col.searchable || false}
                      showClearOption={col.showClearOption || false}
                      returnFullObject={col.returnFullObject || false}
                    />
                  )
                },
              },
              data: (props) => {
                const resolvedOptions = isDynamic
                  ? col.getOptions(props.dataItem)
                  : col.options
                return createSelectToolTipRenderer(
                  resolvedOptions,
                  toolTipRenderer,
                )({ ...props, displayMode: col.displayMode || 'label' })
              },
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            className={!isEditable ? 'non-editable-cell' : ''}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }
      if (col?.type === 'multi-select') {
        // Change this to your multiselect field name
        let allOptions = col.options || []
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            cells={{
              edit: {
                text: (cellProps) => (
                  <MultiselectCellEditor
                    {...cellProps}
                    options={allOptions}
                    textField='label'
                    valueField='value'
                    placeholder='Select multiple...'
                    tagLimit={3} // Optional: limit display tags
                  />
                ),
              },
              data: toolTipRenderer,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            className={!isEditable ? 'non-editable-cell' : ''}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      // Boolean Type Handler
      if (col.type === 'boolean') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={!isEditable ? 'k-right-disabled' : undefined}
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: {
                text: (cellProps) => (
                  <BooleanCellEditor
                    {...cellProps}
                    useCheckbox={col?.useCheckbox !== false}
                    trueLabel={col?.trueLabel || 'Yes'}
                    falseLabel={col?.falseLabel || 'No'}
                    size={col?.size || 'medium'}
                  />
                ),
              },
              data: (cellProps) => (
                <BooleanHighlightCell
                  {...cellProps}
                  customModifiedCells={customModifiedCells}
                  allRedCell={allRedCell}
                  disableRedHighlight={disableRedHighlight}
                />
              ),
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      // Checkbox Type Handler — column-level checkbox (col.type === 'checkbox')
      // Fires itemChange like any other editor so changes are tracked in modifiedCells
      if (col.type === 'checkbox') {
        const renderCheckboxCell = (cellProps) => {
          const { dataItem, field, tdProps } = cellProps
          const checked = !!dataItem?.[field]
          const isCellDisabled =
            !isEditable ||
            dataItem?.isEditable === false ||
            !isCellEditableByCondition(dataItem, col)

          return (
            <td
              {...tdProps}
              style={{
                textAlign: 'center',
                ...tdProps?.style,
              }}
              onClick={(e) => {
                if (e.target.closest?.('.MuiCheckbox-root')) return
                if (!isCellDisabled) {
                  handleRowClick(dataItem)
                }
              }}
            >
              {dataItem?.hideCheckbox ? null : (
                <Checkbox
                  checked={checked}
                  disabled={isCellDisabled}
                  size='medium'
                  onChange={(e) => {
                    if (isCellDisabled) return
                    const nextVal =
                      typeof e?.value === 'boolean'
                        ? e.value
                        : e?.target?.checked ?? !checked
                    const rowWithEdit = {
                      ...dataItem,
                      [field]: nextVal,
                      inEdit: true,
                    }
                    if (cellProps.onChange) {
                      cellProps.onChange({
                        dataItem: rowWithEdit,
                        field,
                        value: nextVal,
                      })
                    } else {
                      itemChange({
                        dataItem: rowWithEdit,
                        field,
                        value: nextVal,
                      })
                    }
                    handleRowClick(rowWithEdit)
                  }}
                />
              )}
            </td>
          )
        }

        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={!isEditable ? 'non-editable-cell' : undefined}
            headerClassName={`${isActive ? 'active-column' : ''}`}
            cells={{
              edit: {
                text: renderCheckboxCell,
              },
              data: renderCheckboxCell,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      // Number with Inline Radio Type Handler
      if (col.type === 'numberWithRadio') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={
              !isEditable ? 'k-number-right-disabled' : 'k-number-right'
            }
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: {
                text: (cellProps) => (
                  <InlineRadioCellEditor
                    {...cellProps}
                    radioGroupField={
                      col.radioGroupField || 'selectedHeatRateSource'
                    }
                    targetField={col.targetField || 'finalHeatRate'}
                    radioValue={col.radioValue}
                    isNumberEditable={col.numericEditable || false}
                  />
                ),
              },
              data: (cellProps) => (
                <InlineRadioDisplayCell
                  {...cellProps}
                  radioGroupField={
                    col.radioGroupField || 'selectedHeatRateSource'
                  }
                  format={col.format}
                  radioValue={col.radioValue}
                  customModifiedCells={customModifiedCells}
                  isNumberEditable={col.numericEditable || false}
                />
              ),
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            filter='numeric'
            format={col.format}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      // Radio Type Handler
      if (col.type === 'radio') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            className={!isEditable ? 'k-right-disabled' : undefined}
            headerClassName={`${isActive ? 'active-column' : ''} ${headerColorClass}`}
            cells={{
              edit: {
                text: (cellProps) => (
                  <RadioCellEditor
                    {...cellProps}
                    sourceFields={col.sourceFields || []}
                    targetField={col.targetField || ''}
                  />
                ),
              },
              data: (cellProps) => (
                <RadioDisplayCell
                  {...cellProps}
                  sourceFields={col.sourceFields || []}
                />
              ),
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      if (col?.type === 'discriptionDrpdwn') {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            cells={{
              edit: {
                text: (cellProps) => (
                  <SelectCellEditor
                    {...cellProps}
                    options={allDescriptionDrpdwn || []}
                    textField='displayName'
                    valueField='id'
                    placeholder='Select...'
                  />
                ),
              },
              data: toolTipRenderer,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            className={!isEditable ? 'non-editable-cell' : ''}
            width={setWidth(col?.minWidth || col?.widthT || 150)}
          />
        )
      }

      // Example: Using SelectCellEditor for specific field
      if (col?.field === 'property') {
        let allOptions = [
          { id: 'API', displayName: 'API' },
          { id: 'TAN', displayName: 'TAN' },
          { id: 'Sulfer', displayName: 'Sulfer' },
          { id: 'Asp to Resin ratio', displayName: 'Asp to Resin ratio' },
          { id: 'Salts', displayName: 'Salts' },
          { id: 'BS&W', displayName: 'BS&W' },
        ]
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={isEditable}
            cells={{
              edit: {
                text: (cellProps) => (
                  <SelectCellEditor
                    {...cellProps}
                    options={allOptions}
                    textField='displayName'
                    valueField='id'
                    placeholder='Select...'
                  />
                ),
              },
              data: toolTipRenderer,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            columnMenu={ColumnMenuCheckboxFilter}
            className={!isEditable ? 'non-editable-cell' : ''}
            width={setWidth(col?.minWidth || col?.widthT)}
          />
        )
      }

      // Custom Action Cell Handler — always render column, pass editable to cell
      if (col.type === 'customAction' && col.cell) {
        return (
          <GridColumn
            key={col.field}
            field={col.field}
            title={col.title || col.headerName}
            hidden={col.hidden}
            locked={col?.locked || false}
            editable={false}
            filterable={false}
            className={col.className || 'k-text-center'}
            headerClassName={col.headerClassName || 'k-text-center'}
            cells={{
              data: col.cell,
              headerCell: col.subtitle
                ? createHeaderWithSubtitle(col.subtitle)
                : SimpleHeaderWithTooltip,
            }}
            width={setWidth(col?.minWidth || col?.widthT || 80)}
          />
        )
      }

      return (
        <GridColumn
          key={col.field}
          field={col.field}
          title={col.title || col.headerName}
          locked={col?.locked || false}
          editable={col.editable || false}
          format={col.format || '{0:0.000}'}
          cells={{
            edit: {
              text: getStableEditCell(
                `jmd${IS_CPP_JMD}:default:${col.field}`,
                function DefaultNumericEditCell(cellProps) {
                  return (
                    <NoSpinnerNumericEditor
                      {...cellProps}
                      autoSelect={IS_CPP_JMD}
                    />
                  )
                },
              ),
            },
            data: col.cell || toolTipRenderer,
            headerCell: col.subtitle
              ? createHeaderWithSubtitle(col.subtitle)
              : SimpleHeaderWithTooltip,
          }}
          className={`${!isEditable ? 'non-editable-cell' : ''}`}
          columnMenu={ColumnMenuCheckboxFilter}
          headerClassName={isActive ? 'active-column' : ''}
          width={setWidth(col?.minWidth || col?.widthT)}
        />
      )
    })

  const toolTipRenderer = (props) => {
    const value = props.field?.includes('.')
      ? getNestedValue(props.dataItem, props.field)
      : props.dataItem[props.field]

    const month = monthMap[props.field?.toLowerCase()]
    const normId = props.dataItem.materialFkId
    const rowId = props.dataItem.id

    const isRedFromAllRedCell = allRedCell.some(
      (cell) =>
        cell.month === month &&
        cell.normParameterFKId?.toLowerCase() === normId?.toLowerCase(),
    )

    // Check if this cell was edited
    const isEdited = Object.prototype.hasOwnProperty.call(
      customModifiedCells?.[rowId] || {},
      props.field,
    )

    const shouldHighlight = isEdited || isRedFromAllRedCell

    const isSignOff = Boolean(permissions?.isSignOffReport || isSignOffReport)

    const leafCols = []
    const traverseLeafs = (items) => {
      items?.forEach((c) => {
        if (c.children && Array.isArray(c.children)) {
          traverseLeafs(c.children)
        } else if (!hiddenFields.includes(c.field) && !c.hidden && c.isVisible !== false) {
          leafCols.push(c)
        }
      })
    }
    traverseLeafs(columns || [])

    const isFirstCol = props.field === leafCols[0]?.field
    const isSecondCol = props.field === leafCols[1]?.field
    const rawUom = props.dataItem?.UOM ?? props.dataItem?.uom
    const isUomBlank = rawUom === undefined || rawUom === null || String(rawUom).trim() === ''
    const labelField = leafCols[0]?.field
    const labelVal = props.dataItem ? props.dataItem[labelField] : ''
    const hasLabel = labelVal !== undefined && labelVal !== null && String(labelVal).trim() !== ''

    // Month-wise columns: all leaf columns after leading label & UOM, excluding remarks/actions
    const cellMonthCols = leafCols.slice(2).filter((c) => {
      const f = (c.field || '').toLowerCase()
      return f && !f.includes('remark') && !f.includes('action')
    })

    // Category Header detection: (UOM blank + Rest All Month Keys-Values are Blank)
    const isAllMonthValuesBlank = Boolean(
      isSignOff &&
      props.dataItem &&
      (cellMonthCols.length > 0
        ? cellMonthCols.every((c) => {
            const val = props.dataItem[c.field]
            return val === undefined || val === null || String(val).trim() === ''
          })
        : Object.keys(props.dataItem)
            .filter((k) => k.includes('~') || /^(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)/i.test(k))
            .every((k) => {
              const val = props.dataItem[k]
              return val === undefined || val === null || String(val).trim() === ''
            })
      )
    )
    const isCategoryHeader = isSignOff && isUomBlank && isAllMonthValuesBlank && hasLabel
    const isCategoryHeaderCell = isCategoryHeader && isFirstCol

    const isParameterHeaderRow = Boolean(
      isSignOff &&
      props.dataItem &&
      String(labelVal).trim().toLowerCase() === 'parameter'
    )
    const isParameterHeaderCell = isParameterHeaderRow && (isFirstCol || isSecondCol)

    // Convert boolean values or scientific notation for display in tooltip title
    const displayValue =
      typeof value === 'boolean'
        ? value
          ? 'Yes'
          : 'No'
        : convertFromScientificNotation(value) ?? value

    const cellContent =
      typeof value === 'boolean' ? displayValue : props.children

    return (
      <td
        {...props.tdProps}
        title={displayValue}
        className={`${props.tdProps?.className || ''} ${shouldHighlight ? 'edited-cell' : ''} ${isCategoryHeaderCell ? 'cell-category-header cell-no-uom-header' : ''} ${isParameterHeaderCell ? 'cell-parameter-header' : ''}`.trim()}
        style={{
          ...props.tdProps?.style,
          color: getCellTextColor(props.dataItem, props.field),
          '--grid-cell-color': getCellTextColor(props.dataItem, props.field),
          textAlign: typeof value === 'boolean' ? 'center' : undefined,
          ...(isCategoryHeaderCell
            ? { fontWeight: 'bold', backgroundColor: '#F7C7AC' }
            : {}),
          ...(isParameterHeaderCell
            ? { fontWeight: 'bold', backgroundColor: '#DAE9F8' }
            : {}),
        }}
      >
        {cellContent}
      </td>
    )
  }

  const triggerFileUpload = () => {
    if (fileInputRef.current) {
      fileInputRef.current.click()
    }
  }

  const onFileChange = (event) => {
    const file = event.target.files[0]
    if (!file) return

    handleExcelUpload(file)
    event.target.value = ''
  }

  return (
    <div className='k-table-box' style={{ position: 'relative' }}>
      {loading && <LoaderBackdrop open={!!loading} />}

      {(permissions?.allAction ?? true) && (
        <Box className='action-box' sx={{ mb: 1 }}>
          <Box
            sx={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              width: '100%',
              ...(permissions?.marginTop && { marginTop: '10px' }),
            }}
          >
            {/* Left side - Title + toggle */}
            <Box>
              {title ? (
                <Typography
                  component='div'
                  sx={{
                    fontSize: '16px',
                    fontWeight: 700,
                    fontFamily: 'Honeywell Sans Web, Inter, sans-serif',
                    color: '#252525',
                    display: 'flex',
                    alignItems: 'center',
                    gap: 1.5,
                    mb: permissions?.marginBottom ? '12px' : '4px',
                  }}
                >
                  {/* TOGGLE ICON */}
                  <Box
                    sx={{
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      width: 32,
                      height: 32,
                      borderRadius: '6px',
                      backgroundColor: '#ECEEFF',
                      color: '#1e293b',
                      ml: 1,
                      cursor: 'pointer',
                      padding: '8px',
                    }}
                    onClick={toggleGrid}
                  >
                    <KeyboardArrowUpIcon
                      sx={{
                        fontSize: 20,
                        transition: '0.2s',
                        transform: gridExpanded
                          ? 'rotate(0deg)'
                          : 'rotate(180deg)',
                      }}
                    />
                  </Box>

                  {/* TITLE */}
                  {title || permissions?.titleName}
                  {permissions?.showNote && (
                    <Box sx={{ pl: 0.1 }}>
                      <Typography
                        component='div'
                        sx={{
                          fontSize: '14px',
                          fontWeight: '600',
                          fontFamily: "'Honeywell Cond Web', 'Inter', sans-serif",
                          display: 'flex',
                          alignItems: 'center',
                        }}
                      >
                        {permissions?.note}
                      </Typography>
                    </Box>
                  )}
                  {permissions?.showDropdown && (
                    <GenericDropdown
                      options={dropdownConfig?.options}
                      value={selectedDropdownValue || ''}
                      onChange={(value) => setSelectedDropdownValue(value)}
                      label={dropdownConfig?.label || 'Select'}
                      placeholder={dropdownConfig?.placeholder || 'Select'}
                      valueKey={dropdownConfig?.valueKey || 'id'}
                      labelKey={dropdownConfig?.labelKey || 'name'}
                    />
                  )}
                  {/* ROWS BADGE */}
                  <Box
                    sx={{
                      p: '4px 8px',
                      borderRadius: '100px',
                      backgroundColor: '#ECEEFF',
                      border: '1px solid #41424D',
                    }}
                  >
                    <Typography
                      sx={{
                        fontSize: '12px',
                        fontWeight: 700,
                        color: '#41424D',
                        fontFamily: "'Honeywell Cond Web', 'Inter', sans-serif",
                      }}
                    >
                      {rows?.length || 0} {rows?.length === 1 ? 'Row' : 'Rows'}
                    </Typography>
                  </Box>
                </Typography>
              ) : (
                /* Only toggle icon when showTitleNameBusiness is false */
                <Box
                  sx={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    width: 32,
                    height: 32,
                    borderRadius: '6px',
                    backgroundColor: '#ECEEFF',
                    color: '#1e293b',
                    ml: 1,
                    cursor: 'pointer',
                    padding: '8px',
                  }}
                  onClick={toggleGrid}
                >
                  <KeyboardArrowUpIcon
                    sx={{
                      fontSize: 20,
                      transition: '0.2s',
                      transform: gridExpanded
                        ? 'rotate(0deg)'
                        : 'rotate(180deg)',
                    }}
                  />
                </Box>
              )}
              
            </Box>

            {/* Right side - Unit dropdown + action buttons */}
            <Box
              sx={{
                display: 'flex',
                alignItems: 'center',
                gap: 1,
                paddingBottom: 0.25,
              }}
            >
              {permissions?.addButton && (
                <Button
                  variant='contained'
                  className='btn-add'
                  startIcon={<AddIcon />}
                  onClick={handleAddRow}
                  disabled={
                    isButtonDisabled ||
                    READ_ONLY ||
                    permissions?.disableActionButtons
                  }
                >
                  {permissions?.addBtnName || 'Add Item'}
                </Button>
              )}

              {permissions?.showExport && (
                <Button
                  variant='contained'
                  className='btn-export'
                  startIcon={
                    <Box
                      component='img'
                      src={FileExportIcon}
                      className='w16-icon'
                    />
                  }
                  onClick={handleExport}
                  disabled={isButtonDisabled || rows?.length === 0}
                >
                  Export
                </Button>
              )}

              {permissions?.downloadExcelBtnFromUI && (
                <Button
                  variant='contained'
                  className='btn-export'
                  startIcon={
                    <Box
                      component='img'
                      src={FileExportIcon}
                      className='w16-icon'
                    />
                  }
                  onClick={excelExport}
                  disabled={rows?.length === 0}
                >
                  Export
                </Button>
              )}

              {permissions?.showImport && (
                <>
                  <Button
                    variant='contained'
                    onClick={triggerFileUpload}
                    startIcon={
                      <Box
                        component='img'
                        src={FileImportIcon}
                        className='w16-icon'
                      />
                    }
                    disabled={
                      isButtonDisabled || READ_ONLY || rows?.length === 0 || permissions?.disableImportButton
                    }
                    className='btn-import'
                  >
                    Import
                  </Button>

                  <input
                    type='file'
                    accept='.xlsx,.xls'
                    onChange={onFileChange}
                    ref={fileInputRef}
                    style={{ display: 'none' }}
                  />
                </>
              )}

              {permissions?.saveBtn && (
                <Button
                  variant='contained'
                  className='btn-save'
                  startIcon={
                    <Box
                      component='img'
                      src={SaveImageIcon}
                      className='w16-icon'
                    />
                  }
                  onClick={saveModalOpen}
                  disabled={
                    isButtonDisabled ||
                    READ_ONLY ||
                    permissions?.disableActionButtons ||
                    Object.keys(modifiedCells).length === 0
                  }
                >
                  Save
                </Button>
              )}

              {permissions?.showCalculate && (
                <Button
                  variant='contained'
                  onClick={handleCalculateBtn}
                  startIcon={
                    <Box
                      component='img'
                      src={CalculateImageIcon}
                      className='w16-icon'
                    />
                  }
                  disabled={
                    isButtonDisabled ||
                    READ_ONLY ||
                    !!permissions?.calculateDisabled
                  }
                  className='btn-calculate'
                >
                  {permissions?.calculateButtonName || 'Calculate'}
                </Button>
              )}

              {permissions?.showRefresh && (
                <Button
                  variant='contained'
                  onClick={() => setOpenRefreshDialog(true)}
                  startIcon={<RefreshIcon sx={{ fontSize: 16 }} />}
                  disabled={isButtonDisabled || READ_ONLY}
                  className='btn-calculate'
                >
                  {permissions?.refreshButtonName || 'Refresh'}
                </Button>
              )}

              {permissions?.showFinalSubmit && (
                <Button
                  variant='contained'
                  disabled={isButtonDisabled || READ_ONLY}
                  className='btn-save'
                >
                  Submit
                </Button>
              )}

              {permissions?.showReleaseBtn && (
                <Button
                  variant='contained'
                  className='btn-save'
                  disabled={isReleaseDisabled || READ_ONLY}
                  onClick={handleRelease}
                >
                  Release
                </Button>
              )}

              {permissions?.deleteMultiple && (
                <Button
                  variant='contained'
                  className='btn-calculate'
                  onClick={handleOpenDeleteMultipleDialog}
                  disabled={isButtonDisabled || READ_ONLY || !showDeleteAll}
                >
                  Delete
                </Button>
              )}

              {selectionAction && (
                <Button
                  variant='contained'
                  className={selectionAction.className || 'btn-calculate'}
                  onClick={() => setOpenSelectionDialog(true)}
                  disabled={
                    isButtonDisabled ||
                    READ_ONLY ||
                    selectedRows?.length === 0 ||
                    !!selectionAction.disabled
                  }
                >
                  {selectionAction.label || 'Action'}
                </Button>
              )}
              {permissions?.showToggleAll && (
                <SegmentedSwitch
                  options={showToggleAllOptions}
                  value={showToggleAllState}
                  onChange={handleToggleShowAll}
                  disabled={isButtonDisabled || READ_ONLY}
                />
              )}
            </Box>
          </Box>
        </Box>
      )}

      {(showFilters || IS_CPP) && (
        <FilterChips
          activeFilters={activeFilters}
          getColumnTitle={getColumnTitle}
          handleRemoveFilter={handleRemoveFilter}
          handleClearAllFilters={handleClearAllFilters}
        />
      )}

      <Collapse in={gridExpanded}>
        <div className='kendo-data-grid' ref={gridContainerRef}>
          <Tooltip openDelay={50} position='auto' anchorElement='target'>
            <ExcelExport
              data={activeRows}
              ref={_export}
              fileName={`${permissions?.ExcelName}.xlsx`}
            >
              <Grid
                key={groupBy}
                style={{
                  flex: 1,
                  overflow: 'auto',
                  height: customHeight
                    ? `${customHeight}vh`
                    : rows?.length > 10
                      ? `${calculatedVH}vh`
                      : undefined,
                }}
                modifiedCells={modifiedCells}
                data={isGroupByNonNullOnly ? selectiveGroupData : rows}
                rows={{ data: CustomRow }}
                sortable={{
                  mode: 'multiple',
                }}
                autoProcessData={
                  isGroupByNonNullOnly
                    ? { group: false, sort: true, filter: true, page: true }
                    : true
                }
                dataItemKey='id'
                editField='inEdit'
                editable={{ mode: 'incell' }}
                onEditChange={handleEditChange}
                edit={edit}
                filter={filter}
                onFilterChange={(e) => setFilter(e.filter)}
                onItemChange={itemChange}
                onKeyDown={(e) => onTabKeyPressed(e)}
                resizable={true}
                defaultSkip={0}
                group={isGroupByNonNullOnly ? initialGroup : undefined}
                defaultGroup={isGroupByNonNullOnly ? undefined : initialGroup}
                groupExpand={isGroupByNonNullOnly ? groupExpand : undefined}
                onGroupExpandChange={
                  isGroupByNonNullOnly ? handleGroupExpandChange : undefined
                }
                defaultTake={defaultTake}
                contextMenu={true}
                filterable={
                  permissions.filterable &&
                  columns.some((col) => dateFields.includes(col.field))
                }
                groupable={{
                  enabled: false,
                  footer: 'none',
                  showGroupPanel: false,
                }}
                size='small'
                pageable={pagable && getPaginationConfig()}
                onRowClick={handleRowClick}
                lockGroups={true}
              >
                {(permissions?.deleteMultiple || enableRowSelection) &&
                  renderMultipleSelectionCheckbox()}
                {renderColumns(
                  columns.filter(
                    (col) =>
                      !hiddenFields.includes(col.field) &&
                      !col.hidden &&
                      col.isVisible !== false,
                  ),
                  filter,
                  sort,
                )}

                {!READ_ONLY && permissions?.deleteButton && (
                  <GridColumn
                    key='actions'
                    field='actions'
                    title='Action'
                    width={80}
                    className='k-text-center'
                    filterable={false}
                    editable={false}
                    cells={{
                      data: ActionsCell,
                    }}
                  />
                )}

                {!READ_ONLY && customActionCell && (
                  <GridColumn
                    key='customActions'
                    field='customActions'
                    title='Action'
                    width={80}
                    className='k-text-center'
                    filterable={false}
                    editable={false}
                    cells={{
                      data: customActionCell,
                    }}
                  />
                )}
              </Grid>
            </ExcelExport>
          </Tooltip>
        </div>
      </Collapse>

      {/* snackbar toaster */}
      <Notification
        open={snackbarOpen}
        message={snackbarData?.message || ''}
        severity={snackbarData?.severity || 'info'}
        onClose={() => setSnackbarOpen(false)}
        autoHide={snackbarData?.autoHide}
      />

      {/* Delete Dialog */}
      <DeleteDialog
        openDeleteDialogeBox={openDeleteDialogeBox}
        setOpenDeleteDialogeBox={setOpenDeleteDialogeBox}
        deleteTheRecord={deleteTheRecord}
        confirmButtonText={'Delete'}
      />
      {/* Remark Dialog */}
      <RemarkDialog
        remarkDialogOpen={remarkDialogOpen}
        setRemarkDialogOpen={setRemarkDialogOpen}
        currentRemark={currentRemark}
        setCurrentRemark={setCurrentRemark}
        handleRemarkSave={handleRemarkSave}
      />
      {/* Save confirmation */}
      <SaveConfirmationDialog
        openSaveDialogeBox={openSaveDialogeBox}
        closeSaveDialogeBox={closeSaveDialogeBox}
        saveConfirmation={saveConfirmation}
      />
      {/* Calculate confirmation */}
      <CalculateConfirmationDialog
        openCalculateDialogeBox={openCalculateDialogeBox}
        closeCalculateDialogBox={closeCalculateDialogBox}
        handleCalculateConfirmation={handleCalculateConfirmation}
      />
      {/* Delete Selected Dialog */}
      <DeleteSelectedDialog
        openDeleteDialogeBox={deleteMultipleConfirms}
        setOpenDeleteDialogeBox={setDeleteMultipleConfirms}
        deleteTheRecord={handleDeleteMultiple}
        confirmButtonText={'Delete'}
      />
      {/* Refresh confirmation */}
      {permissions?.showRefresh && (
        <GenericConfirmDialog
          open={openRefreshDialog}
          onClose={() => setOpenRefreshDialog(false)}
          onConfirm={handleRefreshConfirm}
          title={permissions?.refreshDialogTitle || 'CONFIRM'}
          message={
            permissions?.refreshDialogMessage ||
            'Refreshing will recalculate and override the current plant requirement data for this year. Do you want to continue?'
          }
          confirmText={permissions?.refreshConfirmText || 'Yes'}
        />
      )}
      {/* Generic selection action confirmation */}
      {selectionAction && (
        <GenericConfirmDialog
          open={openSelectionDialog}
          onClose={() => setOpenSelectionDialog(false)}
          onConfirm={handleSelectionActionConfirm}
          title={selectionAction.dialogTitle || 'CONFIRM'}
          message={
            selectionAction.dialogMessage ||
            `Are you sure you want to ${selectionAction.label || 'continue'} for ${selectedRows?.length || 0} selected row(s)?`
          }
          confirmText={selectionAction.confirmText || 'Yes'}
        />
      )}
    </div>
  )
}

export default AdvanceKendoTable
