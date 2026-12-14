import { Box } from '@mui/material'
import { useSession } from 'SessionStoreContext'
import { generateHeaderNames } from 'components/Utilities/generateHeaders'
import getEnhancedAOPColDefs from 'components/data-tables/CommonHeader/kendo_ConfigHeader'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { useSelector } from 'react-redux'
import { DataService } from 'services/DataService'
import { getRoleName } from 'services/role-service'
import ValueFormatterProduction from 'utils/ValueFormatterProduction'
import KendoDataTables from './index'

const mapNaphthaRows = (list = []) =>
  (list || []).map((item, idx) => ({
    ...item,
    id: idx + 1,
    isEditable: true,
  }))

const NaphthaCrackerVMD = () => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { oldYear, plantObject, siteObject, verticalObject, year } =
    dataGridStore

  const PLANT_ID = plantObject?.id
  const PLANT_NAME = plantObject?.name?.toUpperCase()
  const SITE_NAME = siteObject?.name?.toUpperCase()
  const VERTICAL_NAME = verticalObject?.name?.toUpperCase()
  const AOP_YEAR = year?.selectedYear

  const IS_OLD_YEAR = oldYear?.oldYear
  const { isReleased } = dataGridStore
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, isReleased)

  const [rows, setRows] = useState([])
  const [modifiedCells, setModifiedCells] = useState({})
  const [loading, setLoading] = useState(false)
  const [isLoadedFromCalculate, setIsLoadedFromCalculate] = useState(false)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)

  const headerMap = useMemo(() => generateHeaderNames(AOP_YEAR), [AOP_YEAR])
  const FORMATE_VALUE = ValueFormatterProduction()

  const handleRemarkCellClick = (row) => {
    if (READ_ONLY) return
    setCurrentRemark(row.remarks || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }

  const columns = useMemo(
    () =>
      getEnhancedAOPColDefs({
        headerMap,
        handleRemarkCellClick,
        configType: 'Naphtha',
        FORMATE_VALUE,
      }),
    [headerMap, FORMATE_VALUE],
  )

  const fetchData = useCallback(async () => {
    if (!keycloak || !PLANT_ID || !AOP_YEAR) return
    setLoading(true)
    try {
      const resp = await DataService.getNaphthaData(
        keycloak,
        'Naphtha',
        PLANT_ID,
        AOP_YEAR,
      )
      setRows(mapNaphthaRows(resp?.data?.Data || []))
      setModifiedCells({})
      setIsLoadedFromCalculate(false)
    } catch (error) {
      console.error('Error fetching Naphtha data:', error)
      setRows([])
    } finally {
      setLoading(false)
    }
  }, [keycloak, PLANT_ID, AOP_YEAR])

  useEffect(() => {
    fetchData()
  }, [fetchData])

  // 1) Calculate button calls /load-naphtha-vmd, flushes prev rows, disables Export & Import, enables Save
  const handleCalculate = useCallback(async () => {
    if (!keycloak || !PLANT_ID || !AOP_YEAR) return
    setLoading(true)
    setRows([])
    setModifiedCells({})
    try {
      const resp = await DataService.loadNaphthaVmdData(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      setRows(mapNaphthaRows(resp?.data?.Data || []))
      setIsLoadedFromCalculate(true)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Naphtha data loaded successfully!',
        severity: 'success',
      })
    } catch (error) {
      console.error('Error loading Naphtha VMD data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to load Naphtha data!',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }, [keycloak, PLANT_ID, AOP_YEAR])

  // 3) Save sends ALL rows when calculated data is displayed, or only modified cells in regular save;
  // 4) After save, re-fetches GET API & re-enables Export/Import, disables Save
  const saveChanges = useCallback(async () => {
    const rowsToSave = isLoadedFromCalculate
      ? rows
      : Object.values(modifiedCells).filter((row) => row.inEdit)

    if (!rowsToSave || rowsToSave.length === 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No Records to Save!',
        severity: 'info',
      })
      return
    }

    setLoading(true)
    try {
      const payload = rowsToSave.map(({ id, inEdit, ...rest }) => rest)
      const response = await DataService.saveNaphthaData(
        payload,
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Data Saved Successfully!',
          severity: 'success',
        })
        await fetchData()
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Error saving Naphtha data!',
          severity: 'error',
        })
      }
    } catch (error) {
      console.error('Error saving Naphtha data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error saving Naphtha data!',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }, [
    rows,
    modifiedCells,
    isLoadedFromCalculate,
    keycloak,
    PLANT_ID,
    AOP_YEAR,
    fetchData,
  ])

  const downloadExcelForConfiguration = async () => {
    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Excel download started!',
      severity: 'success',
    })
    const EXCEL_NAME = `${VERTICAL_NAME}_${SITE_NAME}_${PLANT_NAME}_Optimizer_Input_${AOP_YEAR}`
    try {
      await DataService.exportNaphthaExcel(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
        EXCEL_NAME,
      )
      setSnackbarData({
        message: 'Excel download completed successfully!',
        severity: 'success',
      })
      setSnackbarOpen(true)
    } catch (error) {
      console.error('Error downloading Excel:', error)
      setSnackbarData({
        message: 'Failed to download Excel.',
        severity: 'error',
      })
      setSnackbarOpen(true)
    }
  }

  const handleExcelUpload = async (rawFile) => {
    setLoading(true)
    try {
      const response = await DataService.importNaphthaExcel(
        rawFile,
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Uploaded Successfully!',
          severity: 'success',
        })
        await fetchData()
      } else if (response?.code === 400 && response?.data) {
        const byteCharacters = atob(response.data)
        const byteNumbers = Array.from(byteCharacters, (char) =>
          char.charCodeAt(0),
        )
        const blob = new Blob([new Uint8Array(byteNumbers)], {
          type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
        })
        const url = window.URL.createObjectURL(blob)
        const link = document.createElement('a')
        link.href = url
        link.setAttribute('download', 'Error File - Optimizer Input.xlsx')
        document.body.appendChild(link)
        link.click()
        link.remove()
        window.URL.revokeObjectURL(url)

        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Partial data saved. Error file downloaded.',
          severity: 'warning',
        })
        await fetchData()
      }
    } catch (error) {
      console.error('Error uploading Naphtha Excel:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to upload Excel.',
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
    showUnit: false,
    showModes: false,
    saveWithRemark: true,
    saveBtn: true,
    allAction: true,
    showCalculate: true,
    showCalculateVisibility: true,
    uploadExcelBtn: true,
    downloadExcelBtn: true,
    disableExport: isLoadedFromCalculate,
    disableImport: isLoadedFromCalculate,
    alwaysEnableSave: isLoadedFromCalculate,
    hideRemarkForNonEditableRows: true,
    makePagable: true,
    showCalulcationPromt: false,
  }

  return (
    <Box sx={{ mb: 2 }}>
      <LoaderBackdrop open={!!loading} />
      <KendoDataTables
        rows={rows}
        setRows={setRows}
        fetchData={fetchData}
        configType='Naphtha'
        handleRemarkCellClick={handleRemarkCellClick}
        columns={columns}
        remarkDialogOpen={remarkDialogOpen}
        setRemarkDialogOpen={setRemarkDialogOpen}
        currentRemark={currentRemark}
        setCurrentRemark={setCurrentRemark}
        currentRowId={currentRowId}
        permissions={permissions}
        handleCalculate={handleCalculate}
        saveChanges={saveChanges}
        snackbarData={snackbarData}
        snackbarOpen={snackbarOpen}
        setSnackbarOpen={setSnackbarOpen}
        setSnackbarData={setSnackbarData}
        modifiedCells={modifiedCells}
        setModifiedCells={setModifiedCells}
        handleExcelUpload={handleExcelUpload}
        downloadExcelForConfiguration={downloadExcelForConfiguration}
        groupBy='type'
      />
    </Box>
  )
}

export default NaphthaCrackerVMD
