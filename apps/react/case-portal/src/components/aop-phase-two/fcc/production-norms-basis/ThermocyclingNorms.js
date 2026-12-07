import { useCallback, useEffect, useMemo, useState } from 'react'
import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import { getRoleName } from 'services/role-service'
import { ProductionNormsApiService } from 'components/aop-phase-two/services/fcc/productionNormsApiService'
import { validateRowDataWithRemarks } from 'components/aop-phase-two/common/commonUtilityFunctions'
import AdvanceKendoTable from '../../common/AdvanceKendoTable/index'
import { customValueFormatterPhaseTwo } from 'components/aop-phase-two/common/ValueFormatterPhaseTwo'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { generateExcelNameWithoutExt } from 'components/aop-phase-two/common/utilities/excelNameUtil'
import {
  extractRowsList,
  isFlagEnabled,
  isSaveSuccess,
  toNullableNumber,
  toZeroOrNumberString,
} from './fccGridUtils'

const ThermocyclingNorms = () => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { plantObject, year, oldYear, isReleased } = dataGridStore

  const PLANT_ID = plantObject?.id
  const AOP_YEAR = year?.selectedYear
  const IS_OLD_YEAR = oldYear?.oldYear
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, isReleased)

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

  const columns = useMemo(
    () => [
      {
        field: 'srNo',
        title: 'Sr No',
        widthT: 80,
        minWidth: 70,
        type: 'text',
        editable: false,
      },
      {
        field: 'displayName',
        title: 'Description',
        widthT: 260,
        minWidth: 220,
        type: 'text',
        editable: false,
      },
      {
        field: 'uom',
        title: 'UOM',
        widthT: 100,
        minWidth: 80,
        type: 'text',
        editable: false,
      },
      {
        field: 'historianValue',
        title: 'Calculated from Historian',
        widthT: 190,
        minWidth: 160,
        align: 'left',
        headerAlign: 'left',
        type: 'number1',
        editable: false,
        format: valueFormat,
      },
      {
        field: 'value',
        title: 'New Value',
        widthT: 150,
        minWidth: 130,
        align: 'left',
        headerAlign: 'left',
        type: 'number1',
        editable: !READ_ONLY,
        format: valueFormat,
        allowNegative: true,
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
    [READ_ONLY, valueFormat],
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
      ExcelName: generateExcelNameWithoutExt(
        dataGridStore,
        'Thermal_Cyclic_Norms',
      ),
      showImport: false,
      showTitleNameBusiness: true,
      showTitle: true,
      titleName: 'Thermal Cyclic Norms',
    }),
    [dataGridStore, READ_ONLY],
  )

  const fetchThermocyclingNormsData = useCallback(async () => {
    if (!PLANT_ID || !AOP_YEAR) return
    setLoading(true)
    try {
      const res = await ProductionNormsApiService.getThermocyclingNormsData(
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

        return {
          id: item?.id ?? normParameterFKId ?? index + 1,
          idFromApi: item?.id ?? null,
          srNo: index + 1,
          normParameterFKId,
          displayName:
            item?.description ??
            item?.Description ??
            item?.displayName ??
            item?.DisplayName ??
            item?.productName ??
            '',
          uom: item?.uom ?? item?.UOM ?? '',
          historianValue: toNullableNumber(
            item?.historianValue ?? item?.HistorianValue,
          ),
          value: toNullableNumber(item?.value ?? item?.Value),
          remarks: item?.remarks ?? item?.Remarks ?? '',
          normParameterTypeDisplayName:
            item?.normParameterTypeDisplayName ??
            item?.NormParameterTypeDisplayName ??
            '',
          isEditable: isRowEditable,
        }
      })

      setRows(formattedData)
      setOriginalRows(formattedData)
      setModifiedCells({})
    } catch (error) {
      console.error('Error fetching thermocycling norms data:', error)
      setRows([])
      setOriginalRows([])
    } finally {
      setLoading(false)
    }
  }, [keycloak, PLANT_ID, AOP_YEAR, READ_ONLY])

  useEffect(() => {
    if (PLANT_ID && AOP_YEAR) {
      fetchThermocyclingNormsData()
    }
  }, [PLANT_ID, AOP_YEAR, fetchThermocyclingNormsData])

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
      ['value'],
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
      historianValue: toZeroOrNumberString(r.historianValue),
      value: toZeroOrNumberString(r.value),
      normParameterTypeDisplayName: r.normParameterTypeDisplayName || null,
      remarks: r.remarks ?? '',
      isEditable: r.isEditable,
      isVisible: true,
    }))

    setLoading(true)
    try {
      const response =
        await ProductionNormsApiService.saveThermocyclingNormsData(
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
        await fetchThermocyclingNormsData()
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message:
            response?.message || 'Failed to save changes. Please try again.',
          severity: 'error',
        })
      }
    } catch (error) {
      console.error('Error saving thermocycling norms data:', error)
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

export default ThermocyclingNorms
