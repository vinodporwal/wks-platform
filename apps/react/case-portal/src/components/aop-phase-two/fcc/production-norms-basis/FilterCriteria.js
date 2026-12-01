import { useCallback, useEffect, useMemo, useState } from 'react'
import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import { getRoleName } from 'services/role-service'
import { ProductionNormsApiService } from 'components/aop-phase-two/services/fcc/productionNormsApiService'
import {
  convertFromScientificNotation,
  validateRowDataWithRemarks,
} from 'components/aop-phase-two/common/commonUtilityFunctions'
import AdvanceKendoTable from '../../common/AdvanceKendoTable/index'
import { customValueFormatterPhaseTwo } from 'components/aop-phase-two/common/ValueFormatterPhaseTwo'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { generateExcelNameWithoutExt } from 'components/aop-phase-two/common/utilities/excelNameUtil'
import {
  extractRowsList,
  formatGridNumber,
  isFcc1PlantName,
  isFlagEnabled,
  isSaveSuccess,
  toNullableNumber,
  toZeroOrNumberString,
} from './fccGridUtils'

const FilterCriteria = () => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { plantObject, year, oldYear, isReleased } = dataGridStore

  const PLANT_ID = plantObject?.id
  const AOP_YEAR = year?.selectedYear
  const IS_OLD_YEAR = oldYear?.oldYear
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, isReleased)
  const isFcc1Plant = isFcc1PlantName(
    plantObject?.name ?? plantObject?.plantName,
  )

  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  const [modifiedCells, setModifiedCells] = useState({})
  const [loading, setLoading] = useState(false)
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)

  const valueFormat = customValueFormatterPhaseTwo(5)

  const FilterNumericCell = useCallback(
    (props) => {
      const { dataItem, field, tdProps, customModifiedCells } = props
      const rowId = dataItem?.id
      const rawValue = dataItem?.[field]
      const cellEditable =
        !READ_ONLY &&
        dataItem?.isEditable !== false &&
        !dataItem?.nonEditableFields?.includes(field) &&
        (!dataItem?.editableFields || dataItem.editableFields.includes(field))

      const isEdited = Object.prototype.hasOwnProperty.call(
        customModifiedCells?.[rowId] || {},
        field,
      )
      const displayValue = formatGridNumber(rawValue, valueFormat)
      const tooltipValue =
        rawValue !== null && rawValue !== undefined && rawValue !== ''
          ? convertFromScientificNotation(rawValue) ?? String(rawValue)
          : ''

      const cellClass = !cellEditable
        ? 'k-number-right-disabled'
        : `k-number-right ${isEdited ? 'edited-cell' : ''}`.trim()

      return (
        <td
          {...tdProps}
          title={tooltipValue}
          className={`${tdProps?.className || ''} ${cellClass}`.trim()}
          style={{
            ...tdProps?.style,
            textAlign: 'right',
            cursor: cellEditable ? undefined : 'not-allowed',
          }}
        >
          {displayValue}
        </td>
      )
    },
    [READ_ONLY, valueFormat],
  )

  const columns = useMemo(
    () => [
      {
        field: 'displayName',
        title: 'Description',
        widthT: 280,
        minWidth: 240,
        type: 'text',
        editable: false,
      },
      {
        field: 'uom',
        title: 'UOM',
        widthT: 110,
        minWidth: 90,
        type: 'text',
        editable: false,
      },
      {
        title: 'Operation',
        children: [
          {
            field: 'upsetValue',
            title: 'Upset',
            editable: !READ_ONLY,
            widthT: 150,
            minWidth: 130,
            align: 'left',
            headerAlign: 'left',
            type: 'number1',
            format: valueFormat,
            allowNegative: true,
            customCell: FilterNumericCell,
          },
          {
            field: 'thermalCyclicValue',
            title: 'Thermal Cycling',
            editable: !READ_ONLY,
            widthT: 150,
            minWidth: 130,
            align: 'left',
            headerAlign: 'left',
            type: 'number1',
            format: valueFormat,
            allowNegative: true,
            customCell: FilterNumericCell,
          },
        ],
      },
      {
        field: 'remarks',
        title: 'Remark',
        widthT: 280,
        minWidth: 220,
        type: 'textarea',
        editable: !READ_ONLY,
      },
    ],
    [READ_ONLY, valueFormat, FilterNumericCell],
  )

  const permissions = useMemo(
    () => ({
      showAction: true,
      addButton: false,
      deleteButton: false,
      editButton: !READ_ONLY,
      saveBtn: !READ_ONLY,
      allAction: true,
      showExport: false,
      downloadExcelBtnFromUI: true,
      ExcelName: generateExcelNameWithoutExt(dataGridStore, 'Filter_Criteria'),
      showImport: false,
      showTitleNameBusiness: true,
      showTitle: true,
      titleName: 'Filter Criteria',
    }),
    [dataGridStore, READ_ONLY],
  )

  const fetchFilterCriteriaData = useCallback(async () => {
    if (!PLANT_ID || !AOP_YEAR) return
    setLoading(true)
    try {
      const res = await ProductionNormsApiService.getFilterCriteriaData(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      const list = extractRowsList(res).filter(
        (item) => item?.isVisible !== false && item?.IsVisible !== false,
      )

      if (list.length === 0) {
        setRows([])
        setOriginalRows([])
        return
      }

      const formattedData = list.map((item, index) => {
        const normParameterFKId =
          item?.normParameterFKId ??
          item?.normParameterFkId ??
          item?.NormParameter_FK_Id ??
          item?.normParameterId ??
          null
        const isRowEditable =
          !READ_ONLY && isFlagEnabled(item?.isEditable ?? item?.IsEditable)
        const isUpsetEditable = isFlagEnabled(
          item?.isUpsetEditable ?? item?.IsUpsetEditable,
        )
        const isThermalCyclicEditable = isFlagEnabled(
          item?.isThermalCyclicEditable ?? item?.IsThermalCyclicEditable,
        )

        const editableFields = isRowEditable
          ? [
              ...(isUpsetEditable ? ['upsetValue'] : []),
              ...(isThermalCyclicEditable ? ['thermalCyclicValue'] : []),
              'remarks',
            ]
          : []
        const nonEditableFields = isRowEditable
          ? [
              ...(!isUpsetEditable ? ['upsetValue'] : []),
              ...(!isThermalCyclicEditable ? ['thermalCyclicValue'] : []),
            ]
          : ['upsetValue', 'thermalCyclicValue', 'remarks']

        return {
          id: item?.id ?? normParameterFKId ?? index + 1,
          idFromApi: item?.id ?? null,
          normParameterFKId,
          displayName:
            item?.description ??
            item?.Description ??
            item?.displayName ??
            item?.DisplayName ??
            item?.productName ??
            '',
          uom: item?.uom ?? item?.UOM ?? '',
          upsetValue: toNullableNumber(item?.upsetValue ?? item?.UpsetValue),
          thermalCyclicValue: toNullableNumber(
            item?.thermalCyclicValue ?? item?.ThermalCyclicValue,
          ),
          isUpsetEditable,
          isThermalCyclicEditable,
          isEditable: isRowEditable,
          editableFields,
          nonEditableFields,
          remarks: item?.remarks ?? item?.Remarks ?? '',
          normParameterTypeDisplayName:
            item?.normParameterTypeDisplayName ??
            item?.NormParameterTypeDisplayName ??
            '',
        }
      })

      setRows(formattedData)
      setOriginalRows(formattedData)
      setModifiedCells({})
    } catch (error) {
      console.error('Error fetching filter criteria data:', error)
      setRows([])
      setOriginalRows([])
    } finally {
      setLoading(false)
    }
  }, [keycloak, PLANT_ID, AOP_YEAR, READ_ONLY])

  useEffect(() => {
    if (PLANT_ID && AOP_YEAR && isFcc1Plant) {
      fetchFilterCriteriaData()
    } else {
      setRows([])
      setOriginalRows([])
      setModifiedCells({})
    }
  }, [PLANT_ID, AOP_YEAR, isFcc1Plant, fetchFilterCriteriaData])

  const saveChanges = async () => {
    const modifiedData = Object.values(modifiedCells).filter(
      (row) => row?.inEdit !== false,
    )
    if (modifiedData.length === 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No Records to Save!',
        severity: 'info',
      })
      return
    }

    const validationError = validateRowDataWithRemarks(
      modifiedData,
      originalRows,
      ['upsetValue', 'thermalCyclicValue'],
      'displayName',
      'remarks',
    )
    if (validationError) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: validationError,
        severity: 'error',
      })
      return
    }

    const payload = modifiedData.map((r) => ({
      normParameterFKId: r.normParameterFKId ?? null,
      description: r.displayName ?? '',
      uom: r.uom ?? '',
      upsetValue: toZeroOrNumberString(r.upsetValue),
      thermalCyclicValue: toZeroOrNumberString(r.thermalCyclicValue),
      isUpsetEditable: r.isUpsetEditable,
      isThermalCyclicEditable: r.isThermalCyclicEditable,
      remarks: r.remarks ?? '',
      normParameterTypeDisplayName: r.normParameterTypeDisplayName || null,
      isEditable: r.isEditable,
      isVisible: true,
    }))

    setLoading(true)
    try {
      const response = await ProductionNormsApiService.saveFilterCriteriaData(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
        payload,
      )

      if (isSaveSuccess(response)) {
        setModifiedCells({})
        setSnackbarOpen(true)
        setSnackbarData({
          message:
            response?.message ||
            `Successfully saved ${modifiedData.length} changes!`,
          severity: 'success',
        })
        await fetchFilterCriteriaData()
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message:
            response?.message || 'Failed to save changes. Please try again.',
          severity: 'error',
        })
      }
    } catch (error) {
      console.error('Error saving filter criteria data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to save changes. Please try again.',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  const handleRemarkCellClick = (row) => {
    setCurrentRemark(row?.remarks || '')
    setCurrentRowId(row?.id ?? null)
    setRemarkDialogOpen(true)
  }

  if (!isFcc1Plant) {
    return null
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
        title={permissions.showTitle ? permissions.titleName : ''}
        permissions={permissions}
        handleRemarkCellClick={handleRemarkCellClick}
        remarkDialogOpen={remarkDialogOpen}
        setRemarkDialogOpen={setRemarkDialogOpen}
        currentRemark={currentRemark}
        setCurrentRemark={setCurrentRemark}
        currentRowId={currentRowId}
        setCurrentRowId={setCurrentRowId}
        saveChanges={saveChanges}
        snackbarData={snackbarData}
        snackbarOpen={snackbarOpen}
        setSnackbarOpen={setSnackbarOpen}
        setSnackbarData={setSnackbarData}
        paginationConfig={{
          threshold: 100,
          buttonCount: 5,
          pageSizes: [10, 20, 50, 100],
          defaultPageSize: 100,
        }}
      />
    </Box>
  )
}

export default FilterCriteria
