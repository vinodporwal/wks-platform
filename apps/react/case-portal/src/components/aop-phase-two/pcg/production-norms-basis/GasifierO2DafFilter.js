import { useState, useEffect, useCallback, useMemo, useRef } from 'react'
import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import { getRoleName } from 'services/role-service'
import AdvanceKendoTable from '../../common/AdvanceKendoTable/index'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { generateExcelName } from '../../common/utilities/excelNameUtil'
import { downloadBase64Excel } from '../../common/utilities/downloadBase64Excel'
import { callNormsHistorianAfterChange } from '../../common/utilities/normsHistorianUtil'
import { ProductionNormsApiService } from 'components/aop-phase-two/services/pcg/productionNormsApiService'
import { validateRowDataWithRemarks } from 'components/aop-phase-two/common/commonUtilityFunctions'

const GasifierO2DafFilter = ({ onSaveSuccess }) => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const {
    plantObject,
    siteObject,
    verticalObject,
    year,
    oldYear,
    isReleased,
    screenTitle,
  } = dataGridStore

  const PLANT_ID = plantObject?.id || plantObject?.plantId
  const PLANT_NAME = plantObject?.name || ''
  const SITE_NAME = siteObject?.name || ''
  const AOP_YEAR = year?.selectedYear || year
  const VERTICAL_NAME = verticalObject?.name || ''
  const IS_OLD_YEAR = oldYear?.oldYear
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, isReleased)

  const apiRef = useRef(null)
  const [gridTitle, setGridTitle] = useState('O2/DAF Filter')
  const [dynamicCols, setDynamicCols] = useState([])
  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  const [modifiedCells, setModifiedCells] = useState({})
  const [loading, setLoading] = useState(false)
  const [open1, setOpen1] = useState(false)
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)

  const columns = useMemo(
    () =>
      (dynamicCols || [])
        .filter((col) => !col.hidden)
        .map((col) => ({
          ...col,
          editable: Boolean(col.editable) && !READ_ONLY,
        })),
    [dynamicCols, READ_ONLY],
  )

  const columnRoles = useMemo(() => {
    const idCol = dynamicCols.find((c) => c.role === 'id')
    const operationCol =
      dynamicCols.find((c) => c.role === 'operation') ||
      dynamicCols.find((c) => !c.hidden && !c.editable)
    const remarkCol = dynamicCols.find((c) => c.role === 'remark')
    const o2Col = dynamicCols.find(
      (c) => c.role === 'o2Daf' || c.aopMonth === 4,
    )
    const rangeCol = dynamicCols.find(
      (c) => c.role === 'range' || c.aopMonth === 5,
    )
    const editableNumberFields = dynamicCols
      .filter((c) => c.editable && c.type === 'number')
      .map((c) => c.field)

    return {
      idField: idCol?.field || 'GasifierOperationId',
      operationField: operationCol?.field || 'Operation',
      remarkField: remarkCol?.field || 'Remark',
      o2Field: o2Col?.field || editableNumberFields[0],
      rangeField: rangeCol?.field || editableNumberFields[1],
      editableNumberFields,
    }
  }, [dynamicCols])

  const permissions = useMemo(
    () => ({
      showAction: true,
      addButton: false,
      deleteButton: false,
      editButton: false,
      saveBtn: !READ_ONLY,
      allAction: true,
      downloadExcelBtnFromUI: true,
      showExport: false,
      ExcelName: `${VERTICAL_NAME}_${SITE_NAME}_${PLANT_NAME}_${AOP_YEAR}_${gridTitle}`,
      showImport: false,
      showTitleNameBusiness: true,
      showTitle: true,
      titleName: gridTitle,
      showCalculate: false,
      calculateDisabled: true,
    }),
    [VERTICAL_NAME, SITE_NAME, PLANT_NAME, gridTitle, AOP_YEAR, READ_ONLY],
  )

  const fetchData = useCallback(async () => {
    if (!PLANT_ID || !AOP_YEAR) return
    setLoading(true)
    setModifiedCells({})
    try {
      const response = await ProductionNormsApiService.getGasifierO2DafFilter(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      const payload = response?.data || response || {}
      const apiTitle = payload?.gridTitle || 'O2/DAF Filter'
      const apiCols = Array.isArray(payload?.columns) ? payload.columns : []
      const apiRows = Array.isArray(payload?.rows) ? payload.rows : []

      setGridTitle(apiTitle)
      setDynamicCols(apiCols)

      const idCol = apiCols.find((c) => c.role === 'id')
      const idKey = idCol?.field || 'GasifierOperationId'
      const remarkCol = apiCols.find((c) => c.role === 'remark')
      const remarkKey = remarkCol?.field || 'Remark'

      const activeRows = apiRows.filter(
        (item) => item?.isActive !== false && item?.isActive !== 0,
      )

      if (activeRows.length > 0) {
        const formattedRows = activeRows.map((item, index) => {
          const remarkVal = item?.[remarkKey] || ''
          const rowEditable =
            item?.isEditable !== undefined && item?.isEditable !== null
              ? Boolean(item.isEditable) && !READ_ONLY
              : !READ_ONLY
          return {
            ...item,
            id: item?.[idKey] || `row_${index + 1}`,
            [remarkKey]: remarkVal,
            remarks: remarkVal,
            remark: remarkVal,
            aopYear: item?.aopYear || AOP_YEAR,
            plantId: item?.plantId || PLANT_ID,
            isEditable: rowEditable,
            inEdit: false,
          }
        })
        setRows(formattedRows)
        setOriginalRows(formattedRows)
      } else {
        setRows([])
        setOriginalRows([])
      }
    } catch (error) {
      console.error('Error fetching Gasifier O2/DAF Filter:', error)
      setRows([])
      setOriginalRows([])
    } finally {
      setLoading(false)
    }
  }, [PLANT_ID, AOP_YEAR, keycloak, READ_ONLY])

  useEffect(() => {
    if (PLANT_ID && AOP_YEAR) {
      fetchData()
    }
  }, [PLANT_ID, AOP_YEAR, fetchData])

  const saveChanges = useCallback(async () => {
    const data = Object.values(modifiedCells)
    if (data.length === 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No changes to save.',
        severity: 'info',
      })
      return
    }

    const {
      idField,
      operationField,
      remarkField,
      o2Field,
      rangeField,
      editableNumberFields,
    } = columnRoles

    const validationError = validateRowDataWithRemarks(
      data,
      originalRows,
      editableNumberFields,
      operationField,
      remarkField,
    )

    if (validationError) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: validationError,
        severity: 'error',
      })
      return
    }

    setLoading(true)
    try {
      const payload = data.map((modifiedRow) => {
        const o2Val = o2Field ? modifiedRow?.[o2Field] : null
        const rangeVal = rangeField ? modifiedRow?.[rangeField] : null
        const remarkVal =
          modifiedRow?.[remarkField] ??
          modifiedRow?.remarks ??
          modifiedRow?.remark ??
          ''

        return {
          gasifierOperationId: modifiedRow?.[idField] || modifiedRow?.id || null,
          gOperation: modifiedRow?.[operationField] || '',
          o2Daf:
            o2Val !== '' && o2Val !== null && o2Val !== undefined
              ? Number(o2Val)
              : 0,
          range:
            rangeVal !== '' && rangeVal !== null && rangeVal !== undefined
              ? Number(rangeVal)
              : 0,
          remarks: remarkVal,
          aopYear: modifiedRow?.aopYear || AOP_YEAR,
          plantId: modifiedRow?.plantId || PLANT_ID,
        }
      })

      const res = await ProductionNormsApiService.saveGasifierO2DafFilter(
        keycloak,
        AOP_YEAR,
        payload,
      )

      if (
        res?.code === 200 ||
        res?.message?.toLowerCase().includes('success') ||
        res?.status === 200
      ) {
        setSnackbarData({
          message: res?.message || `${gridTitle} saved successfully!`,
          severity: 'success',
        })
        setSnackbarOpen(true)
        setModifiedCells({})

        await callNormsHistorianAfterChange({
          keycloak,
          plantId: PLANT_ID,
          aopYear: AOP_YEAR,
          verticalName: VERTICAL_NAME,
          plantName: PLANT_NAME,
        })

        await Promise.all([
          fetchData(),
          typeof onSaveSuccess === 'function'
            ? onSaveSuccess()
            : Promise.resolve(),
        ])
      } else {
        setSnackbarData({
          message: res?.message || `Failed to save ${gridTitle}.`,
          severity: 'error',
        })
        setSnackbarOpen(true)
      }
    } catch (error) {
      console.error('Error saving Gasifier O2/DAF Filter:', error)
      setSnackbarData({
        message: error.message || 'Failed to save changes',
        severity: 'error',
      })
      setSnackbarOpen(true)
    } finally {
      setLoading(false)
    }
  }, [
    modifiedCells,
    originalRows,
    columnRoles,
    gridTitle,
    keycloak,
    AOP_YEAR,
    PLANT_ID,
    PLANT_NAME,
    VERTICAL_NAME,
    fetchData,
    onSaveSuccess,
  ])

  const handleRemarkCellClick = useCallback(
    (param1, param2) => {
      if (READ_ONLY) return
      const { remarkField } = columnRoles
      if (typeof param1 === 'object' && param1 !== null) {
        setCurrentRowId(param1?.id)
        setCurrentRemark(
          param1?.[remarkField] || param1?.remarks || param1?.remark || '',
        )
      } else {
        setCurrentRowId(param1)
        setCurrentRemark(param2 || '')
      }
      setRemarkDialogOpen(true)
    },
    [READ_ONLY, columnRoles],
  )

  const handleExport = useCallback(() => {
    const excelName = generateExcelName(
      screenTitle || gridTitle || 'O2 DAF Filter',
      AOP_YEAR,
      plantObject?.plantCode,
    )
    downloadBase64Excel(rows, columns, excelName)
  }, [screenTitle, gridTitle, AOP_YEAR, plantObject, rows, columns])

  return (
    <Box>
      <LoaderBackdrop open={!!loading} />
      <Box>
        <AdvanceKendoTable
          modifiedCells={modifiedCells}
          setModifiedCells={setModifiedCells}
          setRows={setRows}
          columns={columns}
          rows={rows}
          snackbarData={snackbarData}
          snackbarOpen={snackbarOpen}
          apiRef={apiRef}
          open1={open1}
          setOpen1={setOpen1}
          setSnackbarOpen={setSnackbarOpen}
          setSnackbarData={setSnackbarData}
          handleRemarkCellClick={handleRemarkCellClick}
          fetchData={fetchData}
          remarkDialogOpen={remarkDialogOpen}
          setRemarkDialogOpen={setRemarkDialogOpen}
          currentRemark={currentRemark}
          setCurrentRemark={setCurrentRemark}
          currentRowId={currentRowId}
          setCurrentRowId={setCurrentRowId}
          permissions={permissions}
          saveChanges={saveChanges}
          title={permissions.showTitle ? permissions.titleName : ''}
          handleExport={handleExport}
          paginationConfig={{
            threshold: 100,
            buttonCount: 5,
            pageSizes: [10, 20, 50, 100],
            defaultPageSize: 100,
          }}
        />
      </Box>
    </Box>
  )
}

export default GasifierO2DafFilter
