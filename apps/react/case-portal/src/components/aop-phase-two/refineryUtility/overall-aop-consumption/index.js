import React, { useState, useEffect, useMemo, useCallback } from 'react'
import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import AdvanceKendoTable from '../../common/AdvanceKendoTable/index'
import { generateHeaderNames } from '../../common/utilities/generateHeaders'
import { customValueFormatterPhaseTwo } from '../../common/ValueFormatterPhaseTwo'
import { convertFromScientificNotation } from '../../common/commonUtilityFunctions'
import { OverallAopConsumptionApiService } from 'components/aop-phase-two/services/common/overallAopConsumptionApiService'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { generateExcelName } from 'components/aop-phase-two/common/utilities/excelNameUtil'
import useReleaseAOP from 'components/aop-phase-two/common/hooks/useReleaseAOP'
import RowBasedKendoTable from 'components/aop-phase-two/common/RowBasedKendoTable/index'

const CoolingTowerUom=['Kg/Km3', 'kWh/km3', 'm3/km3', 'Nm3/Km3']
const ThreeDecimalUomM3= [
    'Kg/m3',
    'km3/m3',
    'KW/m3',
    'KWH/m3',
    'm3/m3',
    'MT/m3',
    'Nm3/m3',
    'MW/m3', 
    'nm3/m3'
]

const normalizeKey = (s) =>
  String(s ?? '')
    .replace(/\s+/g, '') 
    .toLowerCase()

// Norm parameter types that show 3 decimals for DTA_PCG CT plants
const THREE_DECIMAL_NORM_TYPES = [
'Power Norms',
'Norms proposed for Next FY-Total Power',
].map(normalizeKey)
const SIX_DECIMAL_NORM_TYPES=[
'Norms proposed for Next FY-Cooling Water',
'Cooling Water Norms',
].map(normalizeKey)
const THREE_DECIMAL_NORM_TYPESDMD=['Utility Consumption'].map(normalizeKey)
const THREE_DECIMAL_NORM_TYPESVMD=['Utility Consumption', 'Utility Specific Consumption(Total) Norms'].map(normalizeKey)
const MONTH_COLUMNS = [
  { field: 'april', headerKey: 4, widthT: 120 },
  { field: 'may', headerKey: 5, widthT: 120 },
  { field: 'june', headerKey: 6, widthT: 120 },
  { field: 'july', headerKey: 7, widthT: 120 },
  { field: 'aug', headerKey: 8, widthT: 120 },
  { field: 'sep', headerKey: 9, widthT: 120 },
  { field: 'oct', headerKey: 10, widthT: 120 },
  { field: 'nov', headerKey: 11, widthT: 120 },
  { field: 'dec', headerKey: 12, widthT: 120 },
  { field: 'jan', headerKey: 1, widthT: 120 },
  { field: 'feb', headerKey: 2, widthT: 120 },
  { field: 'march', headerKey: 3 },
]

const THREE_DECIMAL_NORM_TYPESSMD = [
    'Raw Material',
    'Utility Consumption',
    'Catalyst & Chemicals',
    'Stores & Spares'
].map(normalizeKey)

const resolveValueFormat = (dependantAttributeConfig, fallbackDecimals = 5) => {
  if (dependantAttributeConfig === null || dependantAttributeConfig === undefined) {
    return fallbackDecimals
  }

  if (typeof dependantAttributeConfig === 'string') {
    const trimmed = dependantAttributeConfig.trim()
    if (!trimmed) return fallbackDecimals

    const match = trimmed.match(/["']?\bValueFormat\b["']?\s*:\s*["']?(\d+)["']?/i)
    if (match) {
      const parsed = parseInt(match[1], 10)
      if (!isNaN(parsed)) return Math.max(0, Math.min(parsed, 20))
    }
    return fallbackDecimals
  }

  if (Array.isArray(dependantAttributeConfig)) {
    for (const item of dependantAttributeConfig) {
      const resolved = resolveValueFormat(item, null)
      if (resolved !== null) return resolved
    }
    return fallbackDecimals
  }

  if (typeof dependantAttributeConfig === 'object') {
    const rawVal =
      dependantAttributeConfig.ValueFormat ?? dependantAttributeConfig.valueFormat
    if (rawVal !== undefined && rawVal !== null && rawVal !== '') {
      const parsed = Number(rawVal)
      if (!isNaN(parsed)) return Math.max(0, Math.min(Math.trunc(parsed), 20))
    }
  }

  return fallbackDecimals
}

const OverallAopConsumption = () => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { plantObject, year, siteObject } = dataGridStore
  const EXCEL_NAME = generateExcelName(dataGridStore, 'Overall_AOP_Consumption')
  const PLANT_ID = plantObject?.id
  const AOP_YEAR = year?.selectedYear

  const siteName = (siteObject?.name || '').trim().toUpperCase()
  const plantName = (plantObject?.name || '').trim()
  const [calculationObject, setCalculationObject] = useState([])
  // const valueFormat = customValueFormatterPhaseTwo(5)
  const isDtaUnitPlants=siteName.toLowerCase() === 'dta' &&
(
    plantName.toLowerCase() === 'spent_caustic (palpro)' ||
    plantName.toLowerCase() === 'cpu_unit (722)' ||
    plantName.toLowerCase() === 'passivation_unit (712)' ||
    plantName.toLowerCase() === 'wao_unit (672)' ||
    plantName.toLowerCase() === 'med_unit (927/711)' ||
    plantName.toLowerCase() === 'dm_unit (721)'
)
const isSEZPlnatsUomM3=siteName.toLowerCase() === 'sez' &&
(
    plantName.toLowerCase() === 'ct_remeneralisation_unit (z715)' ||
    plantName.toLowerCase() === 'remineralisation_unit (z712)' ||
    plantName.toLowerCase() === 'cold condensate distribution (z722)' ||
    plantName.toLowerCase() === 'chiller unit (z141)' ||
    plantName.toLowerCase() === 'refinery fire water system (z713)' ||
    plantName.toLowerCase() === 'cpu (z722)' ||
    plantName.toLowerCase() === 'dm unit (z721)' ||
    plantName.toLowerCase() === 'med_units (z711)' ||
    plantName.toLowerCase() === 'ct9 px4 (z739)' ||
    plantName.toLowerCase() === 'ct7 (z737)' ||
    plantName.toLowerCase() === 'ct1 (z731)' ||
    plantName.toLowerCase() === 'ct5 (z735)' ||
    plantName.toLowerCase() === 'ct4 (z734)' ||
    plantName.toLowerCase() === 'ct8 (z761)' ||
    plantName.toLowerCase() === 'ct3 (z733)' ||
    plantName.toLowerCase() === 'ct6 (z736)' ||
    plantName.toLowerCase() === 'ct2 (z732)'
)
const isC2UnitPlants= siteName.toLowerCase() === 'c2' &&
(
    plantName.toLowerCase() === 'cpu_unit (c722)' ||
    plantName.toLowerCase() === 'dm_unit (c721)'   ||
    plantName.toLowerCase() === 'chiller_system (c131)' ||
    plantName.toLowerCase() === 'remineralisation_unit (z712)' ||
    plantName.toLowerCase() === 'cpu_unit (c722)' ||
    plantName.toLowerCase() === 'rwtp (d151)' ||
    plantName.toLowerCase() === 'swro_storage (c711)' ||
    plantName.toLowerCase() === 'fire_water_system (c714)' ||
    plantName.toLowerCase() === 'dm_unit (c721)'
)
  const isDtapcgCtPlant =
    siteName.toLowerCase() === 'dta_pcg'&&
    (plantName.toLowerCase() === 'ct1 (g731)' ||
      plantName.toLowerCase() === 'ct3 (g733)')

  const isSezpcgCtPlant=siteName.toLowerCase() === 'sez_pcg' && (plantName.toLowerCase() === 'ct1 (h731)' ||
      plantName.toLowerCase() === 'ct3 (h733)' || plantName.toLowerCase() === 'ct2 (h732)' || plantName.toLowerCase() === 'ct4 (h734)')
  const isFCCTame = siteName === 'DTA' && plantName === 'FCC-2_SHP-TAME'
  const isAsuPlant =
    (siteName === 'DTA' &&
      (plantName.toLowerCase() === 'air & asu' ||
        plantName.toLowerCase() === 'pcg asu')) ||
    (siteName === 'SEZ' &&
      (plantName.toLowerCase() === 'air & asu' ||
        plantName.toLowerCase() === 'pcg asu')) ||
    (siteName === 'C2' &&
      (plantName.toLowerCase() === 'air' ||
        plantName.toLowerCase() === 'c2_asu'))

  const isDtaCtPlant=siteName === 'DTA' &&
      (
  plantName.toLowerCase() === 'ct1 (731)' ||
  plantName.toLowerCase() === 'ct2 (732)' ||
  plantName.toLowerCase() === 'ct3 (733)' ||
  plantName.toLowerCase() === 'ct4 (734)' ||
  plantName.toLowerCase() === 'ct5 (735)' ||
  plantName.toLowerCase() === 'ct6 (736)' ||
  plantName.toLowerCase() === 'ct7 (737)' ||
  plantName.toLowerCase() === 'ct8 (738)' ||
  plantName.toLowerCase() === 'ct9 (739)' ||
  plantName.toLowerCase() === 'ct10 (740)' 
)
const isSezCtPlant=siteName === 'SEZ' &&
      (
  plantName.toLowerCase() === 'ct1 (z731)' ||
  plantName.toLowerCase() === 'ct5 (z735)' ||
  plantName.toLowerCase() === 'ct4 (z734)' ||
  plantName.toLowerCase() === 'ct8 (z761)' ||
  plantName.toLowerCase() === 'ct3 (z733)' ||
  plantName.toLowerCase() === 'ct2 (z732)' ||
  plantName.toLowerCase() === 'ct6 (z736)'||
  plantName.toLowerCase() === 'ct7 (z737)'||
  plantName.toLowerCase() === 'ct9 px4 (z739)'
)
const isDtaUnitPlant =
  siteName === 'DTA' &&
  (plantName.toLowerCase() === 'new_cpu_unit (722)' ||
    plantName.toLowerCase() === 'new_dm_unit (721)' ||
    plantName.toLowerCase() === 'new_remineralisation_unit (712)' ||
    plantName.toLowerCase() === 'old_cpu_unit (722)' ||
    plantName.toLowerCase() === 'old_dm_unit (721)' ||
    plantName.toLowerCase() === 'old_remineralisation_unit (712)' ||
    plantName.toLowerCase() === 'spent_caustic (palpro)' ||
    plantName.toLowerCase() === 'wao_unit (672)')
const ISDMD_Plants=siteName.toLowerCase() === 'dmd'
const ISVMD_Plants=siteName.toLowerCase() === 'vmd'
const ISSMD_Plants=siteName.toLowerCase() === 'smd'
const ISETP_Plants=(siteName === 'DTA' &&
  (plantName.toLowerCase() === 'etp-hero (ro-2)' ||
    plantName.toLowerCase() === 'etp' ||
    plantName.toLowerCase() === 'etp-ufro (ro-3)')) ||
    (siteName === 'SEZ' &&
  (plantName.toLowerCase() === 'etp')) ||
  (siteName === 'C2' &&
  (plantName.toLowerCase() === 'complex etp')) ||
  (siteName === 'MTF' &&
  (plantName.toLowerCase() === 'etp'))

  const [loading, setLoading] = useState(false)
  const [rows, setRows] = useState([])
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const { isReleaseDisabled, handleRelease, ReleaseDialogComponent } =
    useReleaseAOP({
      setSnackbarOpen,
      setSnackbarData,
    })
  const formatValueByUom = useCallback(
    (val, uom, row = {}) => {
      if (val === null || val === undefined || val === '') return ''
      const num = parseFloat(val)
      if (isNaN(num)) return val

      const dynamicDecimals = resolveValueFormat(
        row?.dependantAttributeConfig ?? row?.dependentAttributeConfig,
      )
      if (dynamicDecimals !== null) {
        return num.toFixed(dynamicDecimals)
      }

      if (isDtaUnitPlant) {
        return num.toFixed(2)
      }

      if (isDtapcgCtPlant || isSezpcgCtPlant || isDtaCtPlant || isSezCtPlant) {
        // Decide by normParameterTypeName (or display name), not by UOM
        const cleanUom = String(uom ?? '')
          .trim()
          .toLowerCase()
        const isThreeDecimal = CoolingTowerUom.some(
          (u) => u.trim().toLowerCase() === cleanUom,
        )
        if (isThreeDecimal) {
          return num.toFixed(3)
        }
        return Math.trunc(num).toString()
      }
      if (isDtaUnitPlants || isC2UnitPlants || isSEZPlnatsUomM3) {
        // Decide by normParameterTypeName (or display name), not by UOM
        const cleanUom = String(uom ?? '')
          .trim()
          .toLowerCase()
        const isThreeDecimal = ThreeDecimalUomM3.some(
          (u) => u.trim().toLowerCase() === cleanUom,
        )
        if (isThreeDecimal) {
          return num.toFixed(3)
        }
        return Math.trunc(num).toString()
      }
      if (ISETP_Plants) {
        // Decide by normParameterTypeName (or display name), not by UOM
        const cleanUom = String(uom ?? '')
          .trim()
          .toLowerCase()
        const isThreeDecimal = ThreeDecimalUomM3.some(
          (u) => u.trim().toLowerCase() === cleanUom,
        )
        if (isThreeDecimal) {
          return num.toFixed(5)
        }
        return Math.trunc(num).toString()
      }
      if (isFCCTame) {
        return num.toFixed(5)
      }
      if (isAsuPlant) {
        const typeKeys = [
          normalizeKey(row?.normParameterTypeName),
          normalizeKey(row?.normParameterTypeDisplayName),
        ]
        const isThreeDecimal = typeKeys.some((k) =>
          THREE_DECIMAL_NORM_TYPES.includes(k),
        )
        if (isThreeDecimal) {
          return num.toFixed(3)
        }
        const isSixDecimal = typeKeys.some((k) =>
          SIX_DECIMAL_NORM_TYPES.includes(k),
        )
        if (isSixDecimal) {
          return num.toFixed(6)
        }
        return num.toFixed(5)
      }
      if (ISDMD_Plants) {
        const typeKeys = [
          normalizeKey(row?.normParameterTypeName),
          normalizeKey(row?.normParameterTypeDisplayName),
        ]
        const isThreeDecimal = typeKeys.some((k) =>
          THREE_DECIMAL_NORM_TYPESDMD.includes(k),
        )
        if (isThreeDecimal) {
          return num.toFixed(3)
        }
        return Math.trunc(num).toString()
      }
      if (ISSMD_Plants) {
        const typeKeys = [
          normalizeKey(row?.normParameterTypeName),
          normalizeKey(row?.normParameterTypeDisplayName),
        ]
        const isThreeDecimal = typeKeys.some((k) =>
          THREE_DECIMAL_NORM_TYPESSMD.includes(k),
        )
        if (isThreeDecimal) {
          return num.toFixed(3)
        }
        return Math.trunc(num).toString()
      }
      if (ISVMD_Plants) {
        const typeKeys = [
          normalizeKey(row?.normParameterTypeName),
          normalizeKey(row?.normParameterTypeDisplayName),
        ]
        const isThreeDecimal = typeKeys.some((k) =>
          THREE_DECIMAL_NORM_TYPESVMD.includes(k),
        )
        if (isThreeDecimal) {
          return num.toFixed(3)
        }
        return Math.trunc(num).toString()
      }

      return Math.trunc(num).toString()
    },
    [
      isDtaCtPlant,
      isDtapcgCtPlant,
      isSezpcgCtPlant,
      isAsuPlant,
      isFCCTame,
      ISDMD_Plants,
      ISSMD_Plants,
      ISVMD_Plants,
      isSezCtPlant,
      isDtaUnitPlant,
      isDtaUnitPlants,
      isC2UnitPlants,
      ISETP_Plants,
      isSEZPlnatsUomM3,
    ],
  )

  const MonthDataCell = useCallback(
    (props) => {
      const { dataItem, field, tdProps, customModifiedCells } = props
      const rowId = dataItem?.id
      const rawValue = dataItem?.[field]
      const uom = dataItem?.UOM || dataItem?.uom || ''
      const formattedValue = formatValueByUom(rawValue, uom, dataItem)

      const isEdited = Object.prototype.hasOwnProperty.call(
        customModifiedCells?.[rowId] || {},
        field,
      )

      const tooltipText =
        rawValue !== null && rawValue !== undefined && rawValue !== ''
          ? convertFromScientificNotation(rawValue) ?? String(rawValue)
          : ''

      return (
        <td
          {...tdProps}
          title={tooltipText}
          className={`${tdProps?.className || ''} ${isEdited ? 'edited-cell' : ''} k-number-right`.trim()}
          style={{
            ...tdProps?.style,
            textAlign: 'right',
          }}
        >
          {formattedValue}
        </td>
      )
    },
    [formatValueByUom],
  )

  const columns = useMemo(() => {
    const headerMap = generateHeaderNames(AOP_YEAR)

    return [
      {
        field: 'sapCode',
        title: 'SAP MAT Code',
        widthT: 250,
        minWidth: 150,
        type: 'text',
        editable: false,
        locked: true,
      },
      {
        field: 'productName',
        title: 'Particulars',
        widthT: 250,
        minWidth: 200,
        type: 'text',
        editable: false,
        locked: true,
      },
      {
        field: 'normParameterTypeDisplayName',
        title: 'Type',
        widthT: 250,
        minWidth: 200,
        type: 'text',
        editable: false,
        locked: true,
        hidden: true,
      },
      {
        field: 'UOM',
        title: 'UOM',
        widthT: 120,
        minWidth: 120,
        type: 'text',
        editable: false,
        locked: true,
      },
      ...MONTH_COLUMNS.map(({ field, headerKey, widthT }) => ({
        field,
        title: headerMap[headerKey],
        ...(widthT ? { widthT } : {}),
        minWidth: 120,
        type: 'number1',
        editable: false,
        customCell: MonthDataCell,
      })),
    ]
  }, [AOP_YEAR, MonthDataCell])

  useEffect(() => {
    if (PLANT_ID && AOP_YEAR) {
      fetchData()
    }
  }, [
    PLANT_ID,
    AOP_YEAR,
    isDtaCtPlant,
    isAsuPlant,
    isFCCTame,
    isDtapcgCtPlant,
    isSezpcgCtPlant,
    ISDMD_Plants,
    ISSMD_Plants,
    ISVMD_Plants,
    isSezCtPlant,
    isDtaUnitPlant,
    isDtaUnitPlants,
    isC2UnitPlants,
    ISETP_Plants,
    isSEZPlnatsUomM3,
  ])

  const fetchData = async () => {
    setLoading(true)
    try {
      const response =
        await OverallAopConsumptionApiService.getOverallAopConsumptionRefinery(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      setCalculationObject(response?.data?.aopCalculation || [])
      const data =
        response?.data?.aopConsumptionNormDTOList?.map((item, index) => {
          const monthValues = MONTH_COLUMNS.map(({ field }) => {
            const val = item[field]
            return val !== null && val !== undefined && !isNaN(val)
              ? Number(val)
              : 0
          })

          const sum = monthValues.reduce((acc, val) => acc + val, 0)
          const avgNorms = sum / 12

          return {
            ...item,
            id: item?.id || index + 1,
            avgNorms,
            isEditable: false,
          }
        }) || []
      setRows(data)
    } catch (error) {
      console.error('Error fetching overall AOP consumption data:', error)
      setRows([])
    } finally {
      setLoading(false)
    }
  }

  const handleCalculate = async () => {
    setLoading(true)
    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Calculating...',
      severity: 'info',
    })

    try {
      const calculatedData =
        await OverallAopConsumptionApiService.calculateOverallAopConsumption(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      setSnackbarData({
        message: 'Calculation completed successfully!',
        severity: 'success',
      })
      await fetchData()
    } catch (error) {
      console.error('Error calculating overall AOP consumption:', error)
      setSnackbarData({
        message: 'Calculation failed. Please try again.',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  const permissions = {
    showAction: false,
    addButton: false,
    deleteButton: false,
    editButton: false,
    saveBtn: false,
    allAction: true,
    // showExport: true,
    downloadExcelBtnFromUI: true,
    showCalculate: true,
    ExcelName: EXCEL_NAME,
    showImport: false,
    showTitleNameBusiness: true,
    calculateDisabled:
      !calculationObject || Object.keys(calculationObject).length === 0,
    showTitle: true,
    titleName: 'Overall AOP Consumption (Norm/Quantity)',
    showDropdown: false,
    showCalulcationPromt: true,
    showReleaseBtn: true,
    isReleaseDisabled: isReleaseDisabled,
  }

  return (
    <Box>
      <LoaderBackdrop open={!!loading} />

      <AdvanceKendoTable
        columns={columns}
        rows={rows}
        setRows={setRows}
        title={permissions.showTitle ? permissions.titleName : ''}
        permissions={permissions}
        handleCalculate={handleCalculate}
        handleRelease={handleRelease}
        isReleaseDisabled={isReleaseDisabled}
        snackbarData={snackbarData}
        snackbarOpen={snackbarOpen}
        setSnackbarOpen={setSnackbarOpen}
        setSnackbarData={setSnackbarData}
        groupBy={['normParameterTypeDisplayName']}
        customHeight={70}
        paginationConfig={{
          threshold: 100,
          buttonCount: 5,
          pageSizes: [10, 20, 50, 100],
          defaultPageSize: 100,
        }}
      />
      {ReleaseDialogComponent}
    </Box>
  )
}

export default OverallAopConsumption