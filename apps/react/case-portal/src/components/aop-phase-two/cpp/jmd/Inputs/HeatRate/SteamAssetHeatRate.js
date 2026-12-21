import { useState, useMemo, useCallback } from 'react'
import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import { HeatRateApiService } from 'components/aop-phase-two/services/cpp/jmd/heatRateApiService'
import { validateRowDataWithRemarks } from 'components/aop-phase-two/common/commonUtilityFunctions'
import AdvanceKendoTable from 'components/aop-phase-two/common/AdvanceKendoTable/index'
import { customValueFormatterPhaseTwo as customValueFormat } from 'components/aop-phase-two/common/ValueFormatterPhaseTwo'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { useDebounce } from 'hooks/useDebounce'
import { downloadBase64Excel } from 'components/aop-phase-two/common/utilities/downloadBase64Excel'

// Asset-level heat rate grid for HRSG + AUXBOILER.
// Since every load row of these assets shares the same OEM / Final Heat Rate,
// this grid shows ONE row per asset and the backend applies the saved
// Final Heat Rate + Remarks to every load row of that asset.
const SteamAssetHeatRate = () => {
  const keycloak = useSession()

  const [modifiedCells, setModifiedCells] = useState({})
  const [customModifiedCells, setCustomModifiedCells] = useState({})
  const [loading, setLoading] = useState(false)
  const [exportLoading, setExportLoading] = useState(false)
  const [importLoading, setImportLoading] = useState(false)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)

  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)

  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])

  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { year, screenTitle, jmdSelectedPlants } = dataGridStore
  const AOP_YEAR = year?.selectedYear

  const PLANT_ID_LIST = useMemo(
    () => jmdSelectedPlants?.map((plant) => plant.id) || [],
    [jmdSelectedPlants],
  )

  const columns = [
    {
      field: 'id',
      title: 'Id',
      width: 150,
      type: 'text',
      editable: false,
      locked: true,
      minWidth: 100,
      hidden: true,
    },
    // {
    //   field: 'siteName',
    //   title: 'Site',
    //   width: 140,
    //   type: 'text',
    //   editable: false,
    //   locked: true,
    //   minWidth: 140,
    // },
    {
      field: 'cppPlantName',
      title: 'CPP Plant',
      width: 160,
      type: 'text',
      editable: false,
      locked: true,
      minWidth: 160,
    },
    {
      field: 'assetName',
      title: 'Asset Name',
      width: 200,
      type: 'text',
      editable: false,
      locked: true,
      minWidth: 200,
    },
    {
      field: 'assetType',
      title: 'Asset Type',
      width: 120,
      type: 'text',
      editable: false,
      locked: true,
      minWidth: 120,
    },
    {
      field: 'steamType',
      title: 'Steam Type',
      width: 120,
      type: 'text',
      editable: false,
      minWidth: 120,
    },
    {
      field: 'cppUtility',
      title: 'CPP Utility',
      width: 140,
      type: 'text',
      editable: false,
      minWidth: 140,
    },
    {
      field: 'finalHeatRate',
      title: 'Final HR',
      width: 140,
      type: 'number1',
      format: customValueFormat(1),
      editable: true,
      minWidth: 140,
    },
    {
      field: 'remarks',
      title: 'Remark',
      width: 250,
      type: 'textarea',
      editable: true,
      minWidth: 250,
    },
  ]

  const fetchHeatRateData = useCallback(async () => {
    if (!PLANT_ID_LIST?.length || !AOP_YEAR) return
    setLoading(true)
    try {
      const res = await HeatRateApiService.getSteamAssetHeatRateSummary(
        keycloak,
        AOP_YEAR,
        PLANT_ID_LIST,
      )

      if (!res?.data || res?.data?.length === 0) {
        setRows([])
        setOriginalRows([])
        setSnackbarOpen(true)
        setSnackbarData({ message: 'No data found', severity: 'info' })
        return
      }

      const tempRes = res.data.map((item) => ({
        ...item,
        id: item.assetId,
        remarks: item.remarks || '',
      }))

      setRows(tempRes)
      setOriginalRows(tempRes)
    } catch (error) {
      console.error('Error fetching steam asset heat rate summary:', error)
      setRows([])
      setOriginalRows([])
      setSnackbarOpen(true)
      setSnackbarData({
        message: error?.message || 'Error fetching data',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }, [keycloak, AOP_YEAR, PLANT_ID_LIST])

  useDebounce(
    () => {
      if (PLANT_ID_LIST?.length && AOP_YEAR) {
        fetchHeatRateData()
        setModifiedCells({})
        setCustomModifiedCells({})
      }
    },
    1000,
    [PLANT_ID_LIST, AOP_YEAR, fetchHeatRateData],
  )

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
    ExcelName: `Steam Asset Heat Rate - ${AOP_YEAR}`,
    showTitle: true,
    showDropdown: false,
  }

  const saveChanges = async () => {
    setLoading(true)
    const modifiedData = Object.values(modifiedCells)
    const data = modifiedData.filter((row) => row.inEdit)
    if (data.length == 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No Records to Save!',
        severity: 'info',
      })
      setLoading(false)
      return
    }

    // Remarks are mandatory when Final Heat Rate is updated
    const validationError = validateRowDataWithRemarks(
      data,
      originalRows,
      ['finalHeatRate'],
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
      const payload = data.map((item) => ({
        assetId: item.assetId,
        assetType: item.assetType,
        finalHeatRate: item.finalHeatRate,
        remarks: item.remarks,
      }))

      const res = await HeatRateApiService.updateSteamAssetHeatRateSummary(
        keycloak,
        AOP_YEAR,
        payload,
      )

      if (res?.code === 200) {
        setModifiedCells({})
        setCustomModifiedCells({})
        setSnackbarOpen(true)
        setSnackbarData({
          message: `Successfully saved ${data.length} asset(s)!`,
          severity: 'success',
        })
        await fetchHeatRateData()
      } else {
        const failedList = Array.isArray(res?.data) ? res.data : []
        const failedNames = failedList
          .map((f) => f?.assetName)
          .filter(Boolean)
          .slice(0, 3)
          .join(', ')
        const moreCount = failedList.length > 3 ? ` +${failedList.length - 3} more` : ''
        setSnackbarOpen(true)
        setSnackbarData({
          message:
            res?.message ||
            (failedList.length > 0
              ? `Saved with ${failedList.length} failed record(s): ${failedNames}${moreCount}`
              : 'Failed to save changes'),
          severity: failedList.length > 0 ? 'warning' : 'error',
        })
        await fetchHeatRateData()
      }
    } catch (error) {
      console.error('Error saving steam asset heat rate data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: `Failed to save changes. Error: ${error?.message || 'Unknown error'}`,
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  const handleExcelUpload = async (file) => {
    if (!file) return

    setImportLoading(true)
    try {
      const response = await HeatRateApiService.importSteamAssetHeatRateExcel(
        file,
        keycloak,
        AOP_YEAR,
        PLANT_ID_LIST,
      )

      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Excel file imported successfully!',
          severity: 'success',
        })
        setModifiedCells({})
        setCustomModifiedCells({})
        await fetchHeatRateData()
      } else if (response?.code === 400 && response?.data) {
        downloadBase64Excel(response.data, 'Steam_Asset_Heat_Rate_Import_Status.xlsx')
        setSnackbarOpen(true)
        setSnackbarData({
          message:
            response?.message || 'Partial data saved. Error file downloaded.',
          severity: 'warning',
        })
        setModifiedCells({})
        setCustomModifiedCells({})
        await fetchHeatRateData()
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Upload Failed!',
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
      setImportLoading(false)
    }
  }

  const handleExport = async () => {
    setExportLoading(true)
    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Excel download started!',
      severity: 'info',
    })

    try {
      await HeatRateApiService.exportSteamAssetHeatRateExcel(
        keycloak,
        AOP_YEAR,
        PLANT_ID_LIST,
      )
      setSnackbarData({
        message: 'Excel download completed successfully!',
        severity: 'success',
      })
    } catch (error) {
      console.error('Error exporting steam asset heat rate data:', error)
      setSnackbarData({
        message: 'Excel download failed. Please try again.',
        severity: 'error',
      })
    } finally {
      setExportLoading(false)
    }
  }

  // Handle remark cell click
  const handleRemarkCellClick = (row) => {
    setCurrentRemark(row.remarks || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }

  return (
    <Box>
      <LoaderBackdrop open={!!(loading || exportLoading || importLoading)} />
      <AdvanceKendoTable
        columns={columns}
        rows={rows}
        setRows={setRows}
        modifiedCells={modifiedCells}
        setModifiedCells={setModifiedCells}
        externalCustomModifiedCells={customModifiedCells}
        externalSetCustomModifiedCells={setCustomModifiedCells}
        title='HRSG & Aux Boiler Heat Rate'
        permissions={permissions}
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
        customHeight={70}
        groupBy={['cppPlantName', 'assetType']}
        paginationConfig={{
          threshold: 20,
          buttonCount: 5,
          pageSizes: [10, 20, 50, 100],
          defaultPageSize: 100,
        }}
      />
    </Box>
  )
}

export default SteamAssetHeatRate
