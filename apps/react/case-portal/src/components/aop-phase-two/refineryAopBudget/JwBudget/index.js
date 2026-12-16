import React, { useState, useEffect, useRef, useCallback, useMemo } from 'react'
import { Box } from '@mui/material'
import { useDispatch, useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import AdvanceKendoTable from '../../common/AdvanceKendoTable/index'
import { generateHeaderNames } from '../../common/utilities/generateHeaders'
import { customValueFormatterPhaseTwo } from '../../common/ValueFormatterPhaseTwo'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { JswBudgetSourceAPIService } from 'components/aop-phase-two/services/crude/jwBudgetSourceAPIService'
import { getUnitOptions } from './helpers'
import { JwSelectCellEditor } from './JwSelectCellEditor'
import ReleaseAPIService from 'components/aop-phase-two/services/common/releaseAPIService'
import { setIsReleased } from 'store/reducers/dataGridStore'
import ReleaseDialog from 'components/aop-phase-two/common/components/ReleaseDialog'
import { getRoleName } from 'services/role-service'

const JwBudgetScreen = () => {
  const keycloak = useSession()
  const dispatch = useDispatch()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { plantObject, siteObject, verticalObject, year, isReleased, isReleasedByScreen, oldYear } = dataGridStore

  const PLANT_ID = plantObject?.id
  const SITE_ID =
    siteObject?.id ||
    siteObject?.value ||
    plantObject?.siteId ||
    plantObject?.siteFKId
  const AOP_YEAR = year?.selectedYear || year
  const IS_OLD_YEAR = oldYear?.oldYear || oldYear?.isOldYear
  const VERTICAL_ID = verticalObject?.id
  const isFetchedRef = useRef(false)

  const [loading, setLoading] = useState(false)
  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  const [modifiedCells, setModifiedCells] = useState({})
  const [unitDropdown, setUnitDropdown] = useState([])
  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)

  const valueFormat = customValueFormatterPhaseTwo(5)
  const headerMap = generateHeaderNames(AOP_YEAR)

  // Release state
  const [openReleaseDialogBox, setOpenReleaseDialogBox] = useState(false)
  const [isReleaseDisabled, setIsReleaseDisabled] = useState(true)

  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, isReleased, isReleasedByScreen) || isReleaseDisabled

  const columns =  useMemo(() => [
    {
      field: 'id',
      title: 'Id',
      widthT: 250,
      minWidth: 200,
      type: 'text',
      editable: false,
      locked: true,
      hidden: true,
    },
    {
      field: 'unit',
      title: 'Unit',
      widthT: 120,
      minWidth: 120,
      width: 120,
      type: 'customSelect',
      cellEditor: JwSelectCellEditor,
      dynamicOptions: true,
      getOptions: (dataItem) => getUnitOptions(dataItem, unitDropdown, rows),
      editable: !READ_ONLY,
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
      field: 'uom',
      title: 'UOM',
      widthT: 80,
      minWidth: 80,
      width: 80,
      type: 'text',
      editable: false,
      locked: true,
    },
    {
      field: 'apr',
      title: headerMap[4],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'may',
      title: headerMap[5],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'jun',
      title: headerMap[6],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'jul',
      title: headerMap[7],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'aug',
      title: headerMap[8],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'sep',
      title: headerMap[9],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'oct',
      title: headerMap[10],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'nov',
      title: headerMap[11],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'dec',
      title: headerMap[12],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'jan',
      title: headerMap[1],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'feb',
      title: headerMap[2],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    {
      field: 'mar',
      title: headerMap[3],
      widthT: 120,
      minWidth: 120,
      type: 'number1',
      editable: !READ_ONLY,
      format: valueFormat,
    },
    // {
    //   field: 'remarks',
    //   title: 'Remarks',
    //   widthT: 250,
    //   minWidth: 180,
    //   type: 'text',
    //   editable: !READ_ONLY,
    // },
  ], [READ_ONLY])

  const getIsReleasedStatus = useCallback(async () => {
    if (!AOP_YEAR) return
    try {
      const response = await ReleaseAPIService.getReleaseAOPStatusByScreen(
        keycloak,
        'sez-job-work-throughput',
        AOP_YEAR,
      )
      const hasReleaseRecord = Array.isArray(response?.data)
        ? response.data.length > 0
        : response?.data &&
        typeof response.data === 'object' &&
        Object.keys(response.data).length > 0

      if (hasReleaseRecord) {
        setIsReleaseDisabled(true)
        dispatch(setIsReleased({ isReleasedByScreen: 1 }))
      } else {
        setIsReleaseDisabled(false)
        dispatch(setIsReleased({ isReleasedByScreen: 0 }))
      }
    } catch (error) {
      console.error('Error fetching release status:', error)
      setIsReleaseDisabled(false)
    }
  }, [keycloak, AOP_YEAR, dispatch])

  const handleRelease = useCallback(() => {
    setOpenReleaseDialogBox(true)
  }, [])

  const closeReleaseDialogBox = useCallback(() => {
    setOpenReleaseDialogBox(false)
  }, [])

  const submitConfirmation = useCallback(async () => {
    setOpenReleaseDialogBox(false)
    setLoading(true)
    try {
      const payload = {
        screenType: 'sez-job-work-throughput',
        aopYear: AOP_YEAR
      }
      await ReleaseAPIService.releaseAOPReportByScreen(keycloak, payload)

      if (setSnackbarOpen && setSnackbarData) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Released Successfully!',
          severity: 'success',
        })
      }
      setIsReleaseDisabled(true)
      dispatch(setIsReleased({ isReleasedByScreen: 1 }))
    } catch (error) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Release Failed!',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }, [
    keycloak,
    AOP_YEAR,
    setSnackbarOpen,
    setSnackbarData,
    dispatch
  ])

  useEffect(() => {
    if (SITE_ID) {
      fetchUnitDropdown()
    }
  }, [SITE_ID])

  const fetchUnitDropdown = async () => {
    try {
      const response = await JswBudgetSourceAPIService.getDropdownUnit(
        keycloak,
        SITE_ID,
        'SEZ',
      )
      const data = response?.data || response?.result || response || []
      const formattedOptions = Array.isArray(data)
        ? data.map((item) => ({
          label:
            item?.Unit || item?.unit || item?.name || item?.displayName || '',
          value: item?.Unit || item?.unit || item?.id || item?.Id || '',
          id: item?.Id || item?.id,
          unitId: item?.Id || item?.id,
          uom: item?.UOM || item?.uom || '',
        }))
        : []
      setUnitDropdown(formattedOptions)
    } catch (error) {
      console.error('Error fetching unit dropdown options:', error)
    }
  }

  // Ensure every new row gets a unique ID so multiple blank rows never collide
  const customAddRow = () => {
    const uniqueId = `new_row_${Date.now()}_${Math.random().toString(36).substring(2, 9)}`
    const newRow = {
      id: uniqueId,
      unit: '',
      normParameterTypeDisplayName: '',
      uom: '',
      UOM: '',
      unitId: '',
      unitFKId: '',
      normParameterFKId: '',
      isNew: true,
      isEditable: true,
      apr: '',
      may: '',
      jun: '',
      jul: '',
      aug: '',
      sep: '',
      oct: '',
      nov: '',
      dec: '',
      jan: '',
      feb: '',
      mar: '',
      remarks: '',
    }
    setRows((prev) => [newRow, ...prev])
  }

  const handleCustomItemChange = (e, setRowsState, setModifiedCellsState) => {
    const { dataItem, field, value } = e
    if (!dataItem) return

    const rowId = dataItem.id

    if (field === 'unit') {
      const valStr =
        typeof value === 'object'
          ? value?.value || value?.label || ''
          : String(value || '')
      const selectedObj = unitDropdown.find(
        (opt) =>
          String(opt.value || '').toLowerCase() === valStr.toLowerCase() ||
          String(opt.label || '').toLowerCase() === valStr.toLowerCase() ||
          String(opt.id || '').toLowerCase() === valStr.toLowerCase() ||
          String(opt.unitId || '').toLowerCase() === valStr.toLowerCase(),
      )
      if (selectedObj) {
        const uomVal = selectedObj.uom || ''
        const unitIdVal = selectedObj.unitId || selectedObj.id || ''
        const unitLabel = selectedObj.label || selectedObj.value || valStr

        const updatedRow = {
          ...dataItem,
          unit: unitLabel,
          uom: uomVal,
          UOM: uomVal,
          unitId: unitIdVal,
          unitFKId: unitIdVal,
          normParameterFKId: unitIdVal,
          inEdit: true,
        }

        setRowsState((prev) =>
          prev.map((r) => (String(r.id) === String(rowId) ? updatedRow : r)),
        )

        setModifiedCellsState((prev) => ({
          ...prev,
          [rowId]: {
            ...(prev[rowId] || {}),
            ...updatedRow,
          },
        }))
      }
    }
  }

  const fetchData = useCallback(async () => {
    if (!SITE_ID || !PLANT_ID || !VERTICAL_ID || !AOP_YEAR) return

    setLoading(true)
    try {
      const response = await JswBudgetSourceAPIService.getJswBudgetSourceData(
        keycloak,
        SITE_ID,
        AOP_YEAR,
        'SEZ',
      )
      const data = response?.data || []
      const formattedData = data?.map((item, index) => ({
        ...item,
        unit: item.unit || item.Unit || '',
        uom: item.uom || item.UOM || '',
        UOM: item.UOM || item.uom || '',
        remarks: item.remarks || '',
        id: item?.id || index + 1,
        isEditable: true,
      }))
      setRows(formattedData)
      setOriginalRows(formattedData)
      await getIsReleasedStatus()
    } catch (error) {
      console.error('Error fetching SEZ Job Work Throughput data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error fetching data',
        severity: 'error',
      })
      setRows([])
      setOriginalRows([])
    } finally {
      setLoading(false)
    }
  }, [keycloak, SITE_ID, PLANT_ID, VERTICAL_ID, AOP_YEAR])

  useEffect(() => {
    fetchData()
  }, [fetchData])

  const saveChanges = async () => {
    setLoading(true)

    const modifiedData = Object.values(modifiedCells)
    if (modifiedData.length === 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No Records to Save!',
        severity: 'info',
      })
      setLoading(false)
      return
    }

    const data = modifiedData.filter((row) => row.inEdit)
    if (data.length === 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No Records to Save!',
        severity: 'info',
      })
      setLoading(false)
      return
    }

    // VALIDATION: Remarks mandatory for modified rows (Commented)
    // for (const row of data) {
    //   const remarksVal = (row.remarks || '').trim()
    //   const desc = row.unit || 'Row'
    //   if (!remarksVal) {
    //     setSnackbarOpen(true)
    //     setSnackbarData({
    //       message: `Remarks is mandatory for: "${desc}". Please provide remarks!`,
    //       severity: 'warning',
    //     })
    //     setLoading(false)
    //     return
    //   }
    // }

    const payloadData = data.map((row) => {
      const matched = unitDropdown.find(
        (opt) =>
          opt.value === row.unit ||
          opt.label === row.unit ||
          opt.id === row.unit ||
          opt.unitId === row.unitId,
      )
      const actualUnitId =
        row.unitId ||
        matched?.unitId ||
        matched?.id ||
        (!String(row.id).startsWith('new_row_') ? row.id : '')

      return {
        ...row,
        id: actualUnitId,
        uom: row.uom || row.UOM || matched?.uom || '',
        jan: row.jan || 0,
        feb: row.feb || 0,
        mar: row.mar || 0,
        apr: row.apr || 0,
        may: row.may || 0,
        jun: row.jun || 0,
        jul: row.jul || 0,
        aug: row.aug || 0,
        sep: row.sep || 0,
        oct: row.oct || 0,
        nov: row.nov || 0,
        dec: row.dec || 0,
        remarks: row.remarks || '',
      }
    })

    try {
      await JswBudgetSourceAPIService.saveJswBudgetSourceData(
        payloadData,
        keycloak,
        AOP_YEAR,
        SITE_ID,
        'SEZ',
      )

      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Data saved successfully!',
        severity: 'success',
      })
      setModifiedCells({})
      setOriginalRows([])
      setRows([])
      await fetchData()
    } catch (error) {
      console.error('Error saving SEZ Job Work Throughput data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error saving data!',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  const handleRemarkCellClick = (row) => {
    setCurrentRemark(row.remarks || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }

  const deleteRowData = async (dataItem) => {
    if (!dataItem) return
    if (dataItem.isNew || String(dataItem.id).startsWith('new_row_')) {
      setRows((prev) => prev.filter((r) => r.id !== dataItem.id))
      setModifiedCells((prev) => {
        const copy = { ...prev }
        delete copy[dataItem.id]
        return copy
      })
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Row deleted successfully!',
        severity: 'success',
      })
      return
    }

    try {
      setLoading(true)
      const recordId = dataItem.unitId || dataItem.id
      await JswBudgetSourceAPIService.deleteJswBudgetSourceData(
        keycloak,
        recordId,
        AOP_YEAR,
      )
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Row deleted successfully!',
        severity: 'success',
      })
      await fetchData()
    } catch (error) {
      console.error('Error deleting record:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error deleting record!',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  const handleExcelUpload = async (file) => {
    if (!file) return

    setLoading(true)
    try {

      const response = await JswBudgetSourceAPIService.importJswBudgetSource(
        keycloak,
        AOP_YEAR,
        file,
        SITE_ID,
        'SEZ'
      )

      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Excel file imported successfully!',
          severity: 'success',
        })
        await fetchData()
      } else if (response?.code === 400 && response?.data) {
        try {
          const base64Data = response.data
          const binaryString = window.atob(base64Data)
          const bytes = new Uint8Array(binaryString.length)
          for (let i = 0; i < binaryString.length; i++) {
            bytes[i] = binaryString.charCodeAt(i)
          }
          const blob = new Blob([bytes], {
            type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
          })
          const url = window.URL.createObjectURL(blob)
          const link = document.createElement('a')
          link.href = url
          link.download = `${'SEZ_Job_Work_Throughput_Error'}_${new Date().getTime()}.xlsx`
          document.body.appendChild(link)
          link.click()
          document.body.removeChild(link)
          window.URL.revokeObjectURL(url)

          setSnackbarOpen(true)
          setSnackbarData({
            message:
              response?.message ||
              'Import failed with errors. Please check the downloaded file.',
            severity: 'error',
          })
          await fetchData()
        } catch (downloadError) {
          console.error('Error downloading error file:', downloadError)
          setSnackbarOpen(true)
          setSnackbarData({
            message: 'Import failed but could not download error file.',
            severity: 'error',
          })
        }
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Failed to import Excel file.',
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
      setLoading(false)
    }
  }

  const handleExport = async () => {
    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Excel download started!',
      severity: 'info',
    })

    try {
      const excelName = `SEZ_Job_Work_Throughput_${AOP_YEAR}`
      await JswBudgetSourceAPIService.exportJswBudgetSource(
        keycloak,
        AOP_YEAR,
        excelName,
        SITE_ID,
        'SEZ'
      )
      setSnackbarData({
        message: 'Excel download completed successfully!',
        severity: 'success',
      })
    } catch (error) {
      console.error('Error exporting data:', error)
      setSnackbarData({
        message: 'Excel download failed. Please try again.',
        severity: 'error',
      })
    }
  }

  const permissions = {
    showAction: true,
    addButton: true,
    addBtnName: 'Add Item',
    deleteButton: true,
    editButton: true,
    saveBtn: true,
    allAction: true,
    downloadExcelBtnFromUI: false,
    showExport: true,
    showImport: true,
    showCalculate: false,
    ExcelName: `SEZ Job Work Throughput_${AOP_YEAR}`,
    showTitleNameBusiness: true,
    showTitle: true,
    titleName: 'SEZ Job Work Throughput',
    showDropdown: false,
    remarksEditable: true,
    makePagable: false,
    showReleaseBtn: true,
    isReleaseDisabled: isReleaseDisabled,
    disableActionButtons: isReleaseDisabled,
    disableImportButton: isReleaseDisabled,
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
        deleteRowData={deleteRowData}
        customAddRow={customAddRow}
        customItemChange={handleCustomItemChange}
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
        pagable={false}
        customHeight={80}
        handleExcelUpload={handleExcelUpload}
        handleExport={handleExport} 
        openReleaseDialogBox={openReleaseDialogBox}
        setOpenReleaseDialogBox={setOpenReleaseDialogBox}
        handleRelease={handleRelease}
        isReleaseDisabled={isReleaseDisabled}
      />

      {openReleaseDialogBox && (
        <ReleaseDialog
          openReleaseDialogBox={openReleaseDialogBox}
          closeReleaseDialogBox={closeReleaseDialogBox}
          submitConfirmation={submitConfirmation}
        />
      )}
    </Box>
  )
}

export default JwBudgetScreen
