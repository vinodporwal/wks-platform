import React, { useEffect, useMemo, useState } from 'react'
import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import KendoDataTables from 'components/kendo-data-tables/index'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import Notification from 'components/Utilities/Notification'
import { getRoleName } from 'services/role-service'
import ValueFormatterConsumption from 'utils/ValueFormatterConsumption'
import { ReportDataService } from 'services/ReportDataService'

const getFiscalYearLabels = (aopYear) => {
  const currFY = aopYear || '2025-26'
  let prevFY = '2024-25'

  if (typeof currFY === 'string' && currFY.includes('-')) {
    const [startStr, endStr] = currFY.split('-')
    const startNum = Number(startStr)
    const endNum = Number(endStr)
    if (!Number.isNaN(startNum) && !Number.isNaN(endNum)) {
      prevFY = `${startNum - 1}-${String(endNum - 1).padStart(2, '0')}`
    }
  }

  const toShortFY = (fy) => {
    const parts = String(fy).split('-')
    if (parts.length !== 2) return fy
    return `${parts[0].slice(-2)}-${parts[1].slice(-2)}`
  }

  return {
    currFY,
    prevFY,
    currShort: toShortFY(currFY),
    prevShort: toShortFY(prevFY),
  }
}

const GradeMixReport = () => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const {
    plantObject,
    siteObject,
    verticalObject,
    year,
    oldYear,
    isReleased,
  } = dataGridStore

  const PLANT_ID = plantObject?.id
  const PLANT_NAME = plantObject?.name || ''
  const SITE_NAME = siteObject?.name || ''
  const VERTICAL_NAME = verticalObject?.name || ''
  const AOP_YEAR = year?.selectedYear
  const IS_OLD_YEAR = oldYear?.oldYear
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, isReleased)
  const EXCEL_NAME = `${VERTICAL_NAME}_${SITE_NAME}_${PLANT_NAME}_${AOP_YEAR || ''}_Norm_Comparison_With_Grade_Mix`

  const [rows, setRows] = useState([])
  const [loading, setLoading] = useState(false)
  const [modifiedCells, setModifiedCells] = useState({})
  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const valueFormatter = ValueFormatterConsumption()
  const { currFY, prevFY, currShort, prevShort } = useMemo(
    () => getFiscalYearLabels(AOP_YEAR),
    [AOP_YEAR],
  )

  const columns = useMemo(
    () => [
      {
        field: 'id',
        title: 'ID',
        widthT: 260,
        minWidth: 220,
        editable: false,
        hidden: true,
      },
      {
        field: 'material',
        title: 'Material',
        widthT: 260,
        minWidth: 220,
        editable: false,
        locked: true,
      },
      {
        title: prevFY,
        children: [
          {
            field: 'prevBudgetNorm',
            title: `Budget (${prevShort} Norms with ${prevShort} actual grade Mix)`,
            widthT: 200,
            minWidth: 160,
            editable: false,
            align: 'right',
            headerAlign: 'right',
            type: 'number',
            format: valueFormatter
          },
          {
            field: 'prevActualNorm',
            title: `Actual YTD (${prevShort} Actual Norm from Contribution Framework)`,
            widthT: 210,
            minWidth: 170,
            editable: false,
            align: 'right',
            headerAlign: 'right',
            type: 'number',
            format: valueFormatter
          },
        ],
      },
      {
        title: currFY,
        children: [
          {
            field: 'currBudgetBaseNorm',
            title: `Budget (${currShort} Norms with ${prevShort} Actual grade Mix)`,
            widthT: 200,
            minWidth: 160,
            editable: false,
            align: 'right',
            headerAlign: 'right',
            type: 'number',
            format: valueFormatter
          },
          {
            field: 'currBudgetPropNorm',
            title: `Budget (${currShort} Norms with proposed Grade Mix)`,
            widthT: 200,
            minWidth: 160,
            editable: false,
            align: 'right',
            headerAlign: 'right',
            type: 'number',
            format: valueFormatter
          },
          {
            field: 'sysGenCurrBudgetPropNorm',
            title: `Sys Gen Budget (${currShort} Norms with proposed Grade Mix)`,
            widthT: 200,
            minWidth: 160,
            editable: false,
            align: 'right',
            headerAlign: 'right',
            type: 'number',
            format: valueFormatter
          },
        ],
      },
      {
        field: 'remarks',
        title: 'Remark',
        widthT: 200,
        minWidth: 180,
        editable: true,
        hidden: true,
      },
    ],
    [prevFY, currFY, prevShort, currShort, valueFormatter],
  )

  const fetchGradeMixReportData = async () => {
    setLoading(true)
    try {
      const result = await ReportDataService.getReportNormComparisonWithGradeMix(keycloak, PLANT_ID, AOP_YEAR)
      const mappedRows = result?.data?.map((item, index) => ({
        ...item,
        // id: index,
        idRow: `GM-${index}`,
        inEdit: false,
        originalRemark: item.remarks ?? '',
        remarks: item.remarks ?? '',
        isEditable: true,
      }))
      setRows(mappedRows)
    } catch (error) {
      console.error('Error loading Grade Mix Report data:', error)
      setRows([])
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    fetchGradeMixReportData()
  }, [keycloak, AOP_YEAR, PLANT_ID])

  const handleRemarkCellClick = (row) => {
    if (READ_ONLY) return
    setCurrentRemark(row.remarks || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }

  const saveChanges = async () => {
    try {
      const data = Object.values(modifiedCells)
      if (data.length === 0) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'No Records to Save!',
          severity: 'info',
        })
        return
      }

      const updatedById = new Map(data.map((row) => [row.id, row]))
      setRows((prevRows) =>
        (prevRows || []).map((row) => {
          const edited = updatedById.get(row.id)
          if (!edited) return row
          return {
            ...row,
            ...edited,
            inEdit: false,
            originalRemark: edited.remarks ?? row.remarks ?? '',
          }
        }),
      )
      setModifiedCells({})
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Data Saved Successfully!',
        severity: 'success',
      })
    } catch (err) {
      console.error('Error while save:', err)
      setSnackbarOpen(true)
      setSnackbarData({
        message: err.message || 'Data Saved Failed!',
        severity: 'error',
      })
    }
  }

  return (
    <Box>
      <LoaderBackdrop open={!!loading} />
      <KendoDataTables
        modifiedCells={modifiedCells}
        rows={rows}
        setRows={setRows}
        columns={columns}
        remarkDialogOpen={remarkDialogOpen}
        setRemarkDialogOpen={setRemarkDialogOpen}
        currentRemark={currentRemark}
        setCurrentRemark={setCurrentRemark}
        currentRowId={currentRowId}
        setCurrentRowId={setCurrentRowId}
        handleRemarkCellClick={handleRemarkCellClick}
        title='Norm Comparison with Grade Mix'
        setModifiedCells={setModifiedCells}
        permissions={{
          textAlignment: 'center',
          remarksEditable: true,
          showCalculate: false,
          saveBtnForRemark: true,
          saveBtn: false,
          showWorkFlowBtns: true,
          showTitle: true,
          addButton: false,
          allAction: true,
          deleteButton: false,
          downloadExcelBtnFromUI: false,
          ExcelName: EXCEL_NAME,
          showTitleNameBusiness: true,
          titleName: 'Norm Comparison with Grade Mix',
        }}
        saveChanges={saveChanges}
      />
      <Notification
        open={snackbarOpen}
        message={snackbarData.message}
        severity={snackbarData.severity}
        onClose={() => setSnackbarOpen(false)}
      />
    </Box>
  )
}

export default GradeMixReport
