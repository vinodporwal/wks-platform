import React, { useEffect, useMemo, useState } from 'react'
import { useSession } from 'SessionStoreContext'
import { Box } from '@mui/material'
import { getRoleName } from 'services/role-service'
import AdvanceKendoTable from 'components/aop-phase-two/common/AdvanceKendoTable/index'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { generateExcelName } from 'components/aop-phase-two/common/utilities/excelNameUtil'
import { downloadBase64Excel } from 'components/aop-phase-two/common/utilities/downloadBase64Excel'
import { validateRowDataWithRemarks } from 'components/aop-phase-two/common/commonUtilityFunctions'
import { useSelector } from 'react-redux'
import { ProposedAopApiService } from 'components/aop-phase-two/services/polyester/proposed-aop-api-service'
import { customValueFormatterPhaseTwo } from 'components/aop-phase-two/common/ValueFormatterPhaseTwo'
import GetFinancialYear from 'components/Utilities/GetFinancialYear'

const ProposedSteadyStateConsumption = () => {
  const [modifiedCells, setModifiedCells] = React.useState({})
  const [calculationObject, setCalculationObject] = useState([])
  const keycloak = useSession()

  const [open1, setOpen1] = useState(false)
  const defaultCustomHeight = { mainBox: '55vh', otherBox: '112%' }

  const dataGridStore = useSelector((state) => state.dataGridStore)

  const {
    verticalChange,
    yearChanged,
    oldYear,
    plantID,
    plantObject,
    siteObject,
    verticalObject,
    year,
  } = dataGridStore

  const PLANT_ID = plantObject?.id
  const AOP_YEAR = year?.selectedYear
  const SCREEN_NAME = 'Proposed Steady State Consumption'

  const isOldYear = false
  const IS_OLD_YEAR = oldYear?.oldYear
  const SITE_NAME = siteObject?.name?.toLowerCase()
  const isBMD = SITE_NAME === 'bmd'

  const { isReleased } = dataGridStore
  const IS_RELEASED = isReleased
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, IS_RELEASED)
  const { previousFYFormatted } = GetFinancialYear(AOP_YEAR)
  const [loading, setLoading] = useState(true)
  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const [gradeId, setGradeId] = useState(null)
  const [gradeName, setGradeName] = useState(null)
  const [grades, setGrades] = useState([])
  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)

  const valueFormat = customValueFormatterPhaseTwo(5)

  const handleRemarkCellClick = (row) => {
    if (READ_ONLY) return
    setCurrentRemark(row.remarks || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }

  const saveEditedData = async (newRows) => {
    setLoading(true)
    try {
      const payload = newRows.map((row) => ({
        id: row?.idFromApi ?? null,
        normParameterId: row?.normParameterId ?? null,
        normParameterTypeId: row?.normParameterTypeId ?? null,
        normParameterTypeDisplayName: row?.normParameterTypeDisplayName ?? null,
        productName: row?.productName ?? null,
        uom: row?.uom ?? null,
        lastFY: row?.lastFY ?? null,
        sysGrn: row?.sysGrn ?? null,
        proposed: row?.proposed === '' ? null : (row?.proposed ?? null),
        remarks: row?.remarks ?? null,
        plantId: row?.plantId ?? null,
        aopYear: row?.aopYear ?? null,
        gradeId: row?.gradeId ?? null,
      }))
      let response
      if (isBMD) {
        response = await ProposedAopApiService.saveProposedAOPWithGrade(
          keycloak,
          payload,
          PLANT_ID,
          AOP_YEAR
        )
      } else {
        response = await ProposedAopApiService.saveProposedAOP(
          keycloak,
          payload,
        )
      }

      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Saved Successfully!',
          severity: 'success',
        })
        setModifiedCells({})
        if (isBMD) {
          fetchGradeDropdowns()
        } else {
          fetchData()
        }
      } else {
        setLoading(false)
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Save Failed!',
          severity: 'error',
        })
      }
    } catch (error) {
      setLoading(false)
      console.error('Error saving data!', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error saving data!',
        severity: 'error',
      })
    } 
  }

  const saveChanges = React.useCallback(async () => {
    const editedData = Object.values(modifiedCells)
    if (editedData.length === 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No changes to save!',
        severity: 'info',
      })
      return
    }

    const fieldsToCheck = ['proposed']
    const validationMessage = validateRowDataWithRemarks(
      editedData,
      originalRows,
      fieldsToCheck,
      'productName'
    )
    if (validationMessage) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: validationMessage,
        severity: 'error',
      })
      return
    }

    saveEditedData(editedData)
  }, [modifiedCells, originalRows])

  const fetchGradeDropdowns = async () => {
    try {
      const response =
        await ProposedAopApiService.getProposedAOPNormsGrades(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )

      if (response?.code == 200) {
        const normalized = (response?.data || []).map((grade) => ({
          ...grade,
          displayName: grade.displayName || grade.DisplayName || grade.name || grade.Name || '',
          name: grade.name || grade.Name || '',
        }))
        setGrades(normalized)
        if (response?.data?.length > 0) {
          setGradeId(response?.data[0]?.gradeId)
          setGradeName(normalized[0]?.name)
        }
      }
      fetchData(response?.data[0]?.gradeId)

    } catch (error) {
      setGrades([])
      console.error('Error fetching data:', error)
    }
  }


  const fetchGradeDropdownsAfterCalc = async () => {
    try {
      setGrades([])
      const response =
        await ConsumptionNormsApiService.getProposedAOPNormsGrades(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )

      if (response?.code == 200) {
        const normalized = (response?.data || []).map((grade) => ({
          ...grade,
          displayName: grade.displayName || grade.DisplayName || grade.name || grade.Name || '',
          name: grade.name || grade.Name || '',
        }))
        setGrades(normalized)
      }

      if (response?.data?.length === 0) {
        await fetchData()
        return
      }

      const firstGrade = response?.data[0]
      const firstId =
        firstGrade?.id ?? firstGrade?.gradeId ?? firstGrade?.gradeFkId ?? null

      setGradeId(firstId)

      fetchData(firstId)
    } catch (error) {
      setGrades([])
      console.error('Error fetching Business Demand data:', error)
    }
  }


  const fetchData = async (gradeId) => {
    if (!PLANT_ID || !AOP_YEAR) return
    setLoading(true)
    try {
      let response
      setRows([])
      if (isBMD) {
        response = await ProposedAopApiService.getProposedAOPWithGrade(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          gradeId || null
        )
      } else {
        response = await ProposedAopApiService.getProposedAOP(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      }
      

      if (response?.code !== 200) {
        setRows([])
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Error fetching data.',
          severity: 'error',
        })
        return
      }

      setCalculationObject(response?.data?.aopCalculation || [])

      const formattedData = (response?.data?.proposedAOP || []).map(
        (item, index) => {
          return {
            ...item,
            idFromApi: item.id,
            originalRemark: item.remarks?.trim() || null,
            id: index,
            Particulars: item.normParameterTypeDisplayName || 'Type',
            UOM: item.uom,
            isEditable: item.isEditable,
          }
        },
      )

      setRows(formattedData)
      setOriginalRows(formattedData)
    } catch (error) {
      console.error('Error fetching data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error fetching data.',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if(isBMD){
      fetchGradeDropdowns()
    } else {
      fetchData()
    }
  }, [PLANT_ID, AOP_YEAR, oldYear, yearChanged, keycloak, isBMD])

  const productionColumns = useMemo(() => [
    {
      field: 'sapCode',
      title: 'SAP MAT Code',
      editable: false,
      minWidth: 110,
    },
    {
      field: 'productName',
      title: 'Particulars',
      editable: false,
      minWidth: 250,
      locked: true,
    },
    {
      field: 'UOM',
      title: 'UOM  / MT',
      editable: false,
      minWidth: 100,
    },
    {
      field: 'lastFY',
      title: `Budget ${previousFYFormatted}`,
      editable: false,
      type: 'number',
      minWidth: 140,
      format: valueFormat,
      allowNegative: true
    },
    {
      field: 'actualLastFY',
      title: `Actual ${previousFYFormatted}`,
      editable: false,
      type: 'number',
      minWidth: 140,
      format: valueFormat,
      allowNegative: true
    },
    {
      field: 'sysGrn',
      title: `Sys Gen AOP ${AOP_YEAR}`,
      editable: false,
      type: 'number',
      minWidth: 160,
      format: valueFormat,
      allowNegative: true
    },
    {
      field: 'proposed',
      title: `Proposed AOP ${AOP_YEAR}`,
      editable: gradeName === 'All Grade' ? false : true,
      type: 'number1',
      minWidth: 160,
      format: valueFormat,
      allowNegative: true
    },
    {
      field: 'remarks',
      title: 'Remarks',
      editable: gradeName === 'All Grade' ? false : true,
      minWidth: 200,
    },
  ],[gradeName, previousFYFormatted, AOP_YEAR])

  const handleCalculate = async () => {
    setLoading(true)
    try {
      const response = await ProposedAopApiService.calculateProposedAOP(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )

      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Data refreshed successfully!',
          severity: 'success',
        })
        if (isBMD) {
          fetchGradeDropdowns()
        } else {
          fetchData()
        }
      } else {
        setLoading(false)
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Data Refresh Failed!',
          severity: 'error',
        })
      }
    } catch (error) {
      setLoading(false)
      setSnackbarOpen(true)
      setSnackbarData({
        message: error.message || 'An error occurred during calculation',
        severity: 'error',
      })
      console.error('Calculation Error!', error)
    } 
  }

  const EXCEL_EXPORT_TITLE = generateExcelName(
    dataGridStore,
    'Proposed_Steady_State_Consumption'
  )

  const handleExport = async () => {
    if (!PLANT_ID || !AOP_YEAR) return

    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Excel download started!',
      severity: 'success',
    })

    try {
      if (isBMD) {
        await ProposedAopApiService.exportProposedAOPWithGrade(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      } else {
        
        await ProposedAopApiService.exportProposedAOP(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      }
    } catch (error) {
      console.error('Error downloading Excel:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to download Excel.',
        severity: 'error',
      })
    } finally {
      setSnackbarOpen(true)
    }
  }

  const handleExcelUpload = async (rawFile) => {
    if (!rawFile) return
    setLoading(true)
    try {
      let response
      if (isBMD) {
        response = await ProposedAopApiService.importProposedAOPWithGrade(
          rawFile,
          keycloak,
          PLANT_ID,
          AOP_YEAR
        )
      } else {
        response = await ProposedAopApiService.importProposedAOP(
          rawFile,
          keycloak,
        )
      }
      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Data Upload Successfully!',
          severity: 'success',
        })
        setModifiedCells({})
        if (isBMD) {
          fetchGradeDropdowns()
        } else {
          fetchData()
        }
      } else if (response?.code === 400 && response?.data) {
        setLoading(false)
        downloadBase64Excel(response.data, 'Error File - Proposed AOP.xlsx')
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Partial data saved. Error file downloaded.',
          severity: 'warning',
        })
      } else {
        setLoading(false)
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Upload Failed!',
          severity: 'error',
        })
      }
    } catch (error) {
      console.error('Error uploading excel:', error)
      setLoading(false)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Unexpected error occurred!',
        severity: 'error',
      })
    } 
  }
  const handleGradeChange = (selectedGradeId) => {
    setGradeId(selectedGradeId)
    const selectedGrade = grades.find((g) => (g.gradeId ?? g.id) === selectedGradeId)
    const selectedName = selectedGrade?.name ?? null
    setGradeName(selectedName)
    fetchData(selectedGradeId)
  }
  const permissions = {
    showAction: true,
    addButton: false,
    deleteButton: false,
    editButton: true,
    saveBtn: true,
    allAction: true,
    showExport: true,
    showImport: true,
    showCalculate: true,
    // Disable Calculate if no calculationObject from API (same as NormalOpNorms showCalculateVisibility)
    calculateDisabled:
      !calculationObject || Object.keys(calculationObject).length === 0,
    ExcelName: EXCEL_EXPORT_TITLE,
    showTitleNameBusiness: true,
    showTitle: true,
    titleName: `${SCREEN_NAME}`,
    showDropdown: isBMD || false,
    remarksEditable: true,
    marginBottom: true,
  }
  const dropdownConfig = {
    options: grades,
    label: 'Grade',
    placeholder: 'Select Grade',
    valueKey: 'gradeId',
    labelKey: 'displayName',
  }
  return (
    <div>
      <LoaderBackdrop open={!!loading} />
      <Box>
        <AdvanceKendoTable
          title={SCREEN_NAME}
          loading={loading}
          modifiedCells={modifiedCells}
          setModifiedCells={setModifiedCells}
          columns={productionColumns}
          rows={rows}
          setRows={setRows}
          saveChanges={saveChanges}
          snackbarData={snackbarData}
          snackbarOpen={snackbarOpen}
          setSnackbarOpen={setSnackbarOpen}
          setSnackbarData={setSnackbarData}
          handleCalculate={handleCalculate}
          handleRemarkCellClick={handleRemarkCellClick}
          remarkDialogOpen={remarkDialogOpen}
          setRemarkDialogOpen={setRemarkDialogOpen}
          currentRemark={currentRemark}
          setCurrentRemark={setCurrentRemark}
          currentRowId={currentRowId}
          setCurrentRowId={setCurrentRowId}
          permissions={permissions}
          groupBy='Particulars'
          handleExport={handleExport}
          handleExcelUpload={handleExcelUpload}
          customHeight={70}
          dropdownConfig={dropdownConfig}
          selectedDropdownValue={gradeId || ''}
          setSelectedDropdownValue={handleGradeChange}
          paginationConfig={{
            threshold: 100,
            buttonCount: 5,
            pageSizes: [10, 20, 50, 100],
            defaultPageSize: 100,
          }}
        />
      </Box>
    </div>
  )
}

export default ProposedSteadyStateConsumption
