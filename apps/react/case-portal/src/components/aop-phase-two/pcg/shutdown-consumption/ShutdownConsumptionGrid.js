import React, { useState, useEffect } from 'react'
import { Box, Backdrop, CircularProgress } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import AdvanceKendoTable from '../../common/AdvanceKendoTable/index'
import { generateHeaderNames } from '../../common/utilities/generateHeaders'
import ValueFormatterPhaseTwo from '../../common/ValueFormatterPhaseTwo'
import { ShutdownConsumptionApiService } from 'components/aop-phase-two/services/common/shutdownConsumptionApiService'
import { validateRowDataWithRemarks } from '../../common/commonUtilityFunctions'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'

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
  const columns = [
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
    {
      field: 'apr',
      title: headerMap[4],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'may',
      title: headerMap[5],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'jun',
      title: headerMap[6],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'jul',
      title: headerMap[7],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'aug',
      title: headerMap[8],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'sep',
      title: headerMap[9],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'oct',
      title: headerMap[10],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'nov',
      title: headerMap[11],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'dec',
      title: headerMap[12],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'jan',
      title: headerMap[1],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'feb',
      title: headerMap[2],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'mar',
      title: headerMap[3],
      minWidth: MONTH_MIN_WIDTH,
      type: 'number1',
      editable: true,
      format: valueFormat,
    },
    {
      field: 'remarks',
      title: 'Remark',
      widthT: 150,
      minWidth: 120,
      type: 'textarea',
      editable: true,
    },
  ]

  useEffect(() => {
    if (PLANT_ID && AOP_YEAR) {
      fetchData()
    }
  }, [PLANT_ID, AOP_YEAR])

  const fetchData = async () => {
<<<<<<< HEAD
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
=======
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
      id: item.id ?? item.materialFkId ?? index,
      particulars: item.particulars ?? item.materialName ?? item.displayName ?? '',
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
      remark: item.remark ?? item.remarks ?? '',
    }))

    setRows(data)
    setOriginalRows(data)
  } catch (error) {
    console.error('Error fetching shutdown consumption data:', error)
    setSnackbarOpen(true)
    setSnackbarData({ message: 'Error fetching data', severity: 'error' })
  } finally {
    setLoading(false)
>>>>>>> b4499faee926d4efd6105cee044c4602b861e212
  }
}

  const saveChanges = async () => {
<<<<<<< HEAD
    const modifiedData = Object.values(modifiedCells)
=======
    setLoading(true)

    const modifiedData = Object.values(modifiedCells).map((r) => ({
  ...r,
  UOM: r.uom,
  april: r.apr, may: r.may, june: r.jun, july: r.jul,
  august: r.aug, september: r.sep, october: r.oct,
  november: r.nov, december: r.dec,
  january: r.jan, february: r.feb, march: r.mar,
}))
>>>>>>> b4499faee926d4efd6105cee044c4602b861e212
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
