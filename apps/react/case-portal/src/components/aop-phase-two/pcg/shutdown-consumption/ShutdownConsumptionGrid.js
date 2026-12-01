import React, { useState, useEffect, useMemo } from 'react'
import { Box, Backdrop, CircularProgress } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import AdvanceKendoTable from '../../common/AdvanceKendoTable/index'
import { generateHeaderNames } from '../../common/utilities/generateHeaders'
import ValueFormatterPhaseTwo from '../../common/ValueFormatterPhaseTwo'
import { ShutdownConsumptionApiService } from 'components/aop-phase-two/services/common/shutdownConsumptionApiService'
import { validateRowDataWithRemarks } from '../../common/commonUtilityFunctions'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'

const MONTH_COLUMNS = [
  { field: 'apr', key: 4 },
  { field: 'may', key: 5 },
  { field: 'jun', key: 6 },
  { field: 'jul', key: 7 },
  { field: 'aug', key: 8 },
  { field: 'sep', key: 9 },
  { field: 'oct', key: 10 },
  { field: 'nov', key: 11 },
  { field: 'dec', key: 12 },
  { field: 'jan', key: 1 },
  { field: 'feb', key: 2 },
  { field: 'mar', key: 3 },
]

const MONTH_FIELDS = MONTH_COLUMNS.map((m) => m.field)

const toNullableNumber = (val) => {
  if (val === null || val === undefined || val === '') return null
  const num = Number(val)
  return Number.isNaN(num) ? null : num
}

const ShutdownConsumptionGrid = () => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { plantObject, siteObject, verticalObject, year } = dataGridStore

  const PLANT_ID = plantObject?.id
  const AOP_YEAR = year?.selectedYear

  const [loading, setLoading] = useState(false)
  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  const [shutdownMonths, setShutdownMonths] = useState([])
  const [modifiedCells, setModifiedCells] = useState({})
  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)

  const valueFormat = ValueFormatterPhaseTwo()
  const headerMap = generateHeaderNames(AOP_YEAR)

  const MONTH_MIN_WIDTH = 100
  const columns = useMemo(
    () => [
      {
        field: 'particulars',
        title: 'Particulars',
        widthT: 250,
        minWidth: 200,
        type: 'text',
        editable: false,
        locked: true,
      },
      {
        field: 'uom',
        title: 'UOM',
        widthT: 100,
        minWidth: 80,
        type: 'text',
        editable: false,
      },
      ...MONTH_COLUMNS.map((m) => ({
        field: m.field,
        title: headerMap[m.key],
        minWidth: MONTH_MIN_WIDTH,
        type: 'number1',
        editable: shutdownMonths.some((month) => Number(month) === m.key),
        format: valueFormat,
      })),
      {
        field: 'remarks',
        title: 'Remark',
        widthT: 150,
        minWidth: 120,
        type: 'textarea',
        editable: true,
      },
    ],
    [headerMap, shutdownMonths, valueFormat],
  )

  useEffect(() => {
    if (PLANT_ID && AOP_YEAR) {
      setShutdownMonths([])
      fetchData()
      fetchShutdownMonths()
    }
  }, [PLANT_ID, AOP_YEAR])

  const fetchShutdownMonths = async () => {
    try {
      const months = await ShutdownConsumptionApiService.getShutdownMonths(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      const monthsList = Array.isArray(months) ? months : months?.data || []
      setShutdownMonths(monthsList)
    } catch (error) {
      console.error('Error fetching shutdown months:', error)
      setShutdownMonths([])
    }
  }

  const fetchData = async () => {
    setLoading(true)
    try {
      const response =
        await ShutdownConsumptionApiService.getShutdownConsumption(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )

      // Handle both axios-style (response.data.data) and already-unwrapped responses
      const payload = response?.data?.mcuNormsValueDTOList
        ? response.data
        : response?.mcuNormsValueDTOList
          ? response
          : response?.data?.data ?? {}

      const list = Array.isArray(payload?.mcuNormsValueDTOList)
        ? payload.mcuNormsValueDTOList
        : []

      const data = list.map((item, index) => ({
        ...item,
        idFromApi: item.id ?? null,
        id: item.id ?? index,
        particulars:
          item.productName ??
          item.particulars ??
          item.materialName ??
          item.displayName ??
          '',
        uom: item.UOM ?? item.uom ?? '',
        apr: item.april,
        may: item.may,
        jun: item.june,
        jul: item.july,
        aug: item.august,
        sep: item.september,
        oct: item.october,
        nov: item.november,
        dec: item.december,
        jan: item.january,
        feb: item.february,
        mar: item.march,
        remarks: item.remarks ?? item.remark ?? '',
      }))

      setRows(data)
      setOriginalRows(data)
    } catch (error) {
      console.error('Error fetching shutdown consumption data:', error)
      setSnackbarOpen(true)
      setSnackbarData({ message: 'Error fetching data', severity: 'error' })
    } finally {
      setLoading(false)
    }
  }
}

  const saveChanges = async () => {
    const modifiedData = Object.values(modifiedCells)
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
      MONTH_FIELDS,
      'particulars',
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

    const dataToSave = modifiedData.map((r) => ({
      id: r.idFromApi ?? null,
      siteFkId: r.siteFkId ?? siteObject?.id ?? null,
      plantFkId: r.plantFkId ?? PLANT_ID ?? null,
      verticalFkId: r.verticalFkId ?? verticalObject?.id ?? null,
      materialFkId: r.materialFkId ?? null,
      normParameterTypeFkId: r.normParameterTypeFkId ?? null,
      normParameterTypeId: r.normParameterTypeId ?? null,
      normParameterTypeName: r.normParameterTypeName ?? null,
      normParameterTypeDisplayName: r.normParameterTypeDisplayName ?? null,
      april: toNullableNumber(r.apr),
      may: toNullableNumber(r.may),
      june: toNullableNumber(r.jun),
      july: toNullableNumber(r.jul),
      august: toNullableNumber(r.aug),
      september: toNullableNumber(r.sep),
      october: toNullableNumber(r.oct),
      november: toNullableNumber(r.nov),
      december: toNullableNumber(r.dec),
      january: toNullableNumber(r.jan),
      february: toNullableNumber(r.feb),
      march: toNullableNumber(r.mar),
      financialYear: r.financialYear ?? AOP_YEAR,
      remarks: r.remarks ?? null,
      mcuVersion: r.mcuVersion ?? null,
      UOM: r.uom ?? r.UOM ?? null,
      productName: r.productName ?? r.particulars ?? null,
      gradeFkId: r.gradeFkId ?? null,
      isEditable: r.isEditable,
    }))

    setLoading(true)
    try {
      const response =
        await ShutdownConsumptionApiService.saveShutdownConsumption(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          dataToSave,
        )

      const failedRows = response?.data?.data
      if (Array.isArray(failedRows) && failedRows.length > 0) {
        setSnackbarOpen(true)
        setSnackbarData({
          message:
            failedRows[0]?.errDescription ||
            'Some records failed to save. Please check values and remarks.',
          severity: 'error',
        })
        return
      }

      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Data saved successfully!',
        severity: 'success',
      })
      setModifiedCells({})
      await fetchData()
    } catch (error) {
      console.error('Error saving shutdown consumption data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error saving data!',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  const handleExport = async () => {
    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Excel export started!',
      severity: 'info',
    })

    try {
      const blob =
        await ShutdownConsumptionApiService.exportShutdownConsumption(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      const url = window.URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `Shutdown_Consumption_${AOP_YEAR}.xlsx`
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      window.URL.revokeObjectURL(url)

      setSnackbarData({
        message: 'Excel download completed successfully!',
        severity: 'success',
      })
    } catch (error) {
      console.error('Error exporting shutdown consumption data:', error)
      setSnackbarData({
        message: 'Excel download failed. Please try again.',
        severity: 'error',
      })
    }
  }

  const handleRemarkCellClick = (row) => {
    setCurrentRemark(row.remarks || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }

  const permissions = {
    showAction: true,
    addButton: false,
    deleteButton: false,
    editButton: true,
    saveBtn: true,
    allAction: true,
    showExport: true,
    ExcelName: `Shutdown_Consumption_Quantity_${AOP_YEAR}`,
    showImport: false,
    showTitleNameBusiness: true,
    showTitle: true,
    titleName: 'Shutdown Consumption (Quantity)',
    showDropdown: false,
    remarksEditable: true,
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
        setCurrentRowId={() => {}}
        saveChanges={saveChanges}
        handleExport={handleExport}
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

export default ShutdownConsumptionGrid
