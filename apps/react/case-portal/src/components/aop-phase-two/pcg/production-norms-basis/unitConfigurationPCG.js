import React, { useState, useEffect, useMemo, useCallback } from 'react'
import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import AdvanceKendoTable from '../../common/AdvanceKendoTable/index'
import { generateHeaderNames } from '../../common/utilities/generateHeaders'
import { customValueFormatterPhaseTwo } from '../../common/ValueFormatterPhaseTwo'
import { validateRowDataWithRemarks } from '../../common/commonUtilityFunctions'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { ProductionNormsApiService } from 'components/aop-phase-two/services/pcg/productionNormsApiService'

// Groups parameter-wise dropdown options into { [normalizedParamKey]: [{ value, label }] }
const normalizeOptionsByParameter = (raw) => {
  const list = Array.isArray(raw) ? raw : raw?.data || []
  const grouped = {}

  list.forEach((item) => {
    if (item === null || item === undefined) return

    const paramKey =
      typeof item === 'object' && item.parameter
        ? String(item.parameter).trim().toLowerCase()
        : '__default__'

    let option = null
    if (typeof item !== 'object') {
      option = { value: String(item), label: String(item) }
    } else {
      const value = item.value ?? item.name ?? item.id ?? item.key ?? item.code
      const label =
        item.displayName ?? item.label ?? item.name ?? item.text ?? value
      if (value !== undefined && value !== null) {
        option = { value: String(value), label: String(label) }
      }
    }

    if (!option) return
    if (!grouped[paramKey]) {
      grouped[paramKey] = []
    }
    grouped[paramKey].push(option)
  })

  return grouped
}

const monthColumns = [
  { field: 'apr', headerIndex: 4 },
  { field: 'may', headerIndex: 5 },
  { field: 'jun', headerIndex: 6 },
  { field: 'jul', headerIndex: 7 },
  { field: 'aug', headerIndex: 8 },
  { field: 'sep', headerIndex: 9 },
  { field: 'oct', headerIndex: 10 },
  { field: 'nov', headerIndex: 11 },
  { field: 'dec', headerIndex: 12 },
  { field: 'jan', headerIndex: 1 },
  { field: 'feb', headerIndex: 2 },
  { field: 'mar', headerIndex: 3 },
]

const UnitConfigurationPCG = () => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { plantObject, year, siteObject } = dataGridStore

  const PLANT_ID = plantObject?.id
  const AOP_YEAR = year?.selectedYear

  const [loading, setLoading] = useState(false)
  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  const [dropdownOptionsByParam, setDropdownOptionsByParam] = useState({})
  const [modifiedCells, setModifiedCells] = useState({})
  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)

  const valueFormat = useMemo(() => customValueFormatterPhaseTwo(5), [])
  const headerMap = useMemo(() => generateHeaderNames(AOP_YEAR), [AOP_YEAR])

  const PLANT_NAME = plantObject?.name?.toLowerCase()
  const SITE_NAME = siteObject?.name?.toLowerCase()

  const showError = (message) => {
    setSnackbarOpen(true)
    setSnackbarData({ message, severity: 'error' })
  }

  const gridTitle = useMemo(() => {
    let name = 'TGC Online/Offline'
    if (['dta', 'sez'].includes(SITE_NAME) && ['sru'].includes(PLANT_NAME)) {
      name = 'AGR Inline/Bypass'
    } else if (['ssh_dea', 'ssh & dea', 'psa'].includes(PLANT_NAME?.trim())) {
      name = plantObject?.name?.toUpperCase() || name
    }
    return name
  }, [SITE_NAME, PLANT_NAME, plantObject?.name])

  const getOptionsForRow = useCallback(
    (dataItem) => {
      if (!dataItem) return dropdownOptionsByParam.__default__ || []

      const candidateKeys = [
        dataItem.name,
        dataItem.displayName,
        dataItem.productName,
        dataItem.id,
      ]
        .filter(Boolean)
        .map((val) => String(val).trim().toLowerCase())

      for (const key of candidateKeys) {
        if (dropdownOptionsByParam[key]) {
          return dropdownOptionsByParam[key]
        }
      }

      return dropdownOptionsByParam.__default__ || []
    },
    [dropdownOptionsByParam],
  )

  const columns = useMemo(
    () => [
      {
        field: 'id',
        title: 'Id',
        minWidth: 200,
        type: 'text',
        editable: false,
        locked: true,
        hidden: true,
      },
      {
        field: 'productName',
        title: 'Particulars',
        minWidth: 200,
        type: 'text',
        editable: false,
        locked: true,
      },
      {
        field: 'TypeDisplayName',
        title: 'Type',
        minWidth: 200,
        type: 'text',
        editable: false,
        locked: true,
        hidden: true,
      },
      ...monthColumns.map((month) => ({
        field: month.field,
        title: headerMap[month.headerIndex],
        minWidth: 160,
        type: 'select',
        dynamicOptions: true,
        getOptions: getOptionsForRow,
        options: [],
        displayMode: 'label',
        editable: true,
        format: valueFormat,
      })),
      {
        field: 'remarks',
        title: 'Remark',
        width: 300,
        minWidth: 250,
        widthT: 300,
        type: 'textarea',
        editable: true,
      },
    ],
    [getOptionsForRow, headerMap, valueFormat],
  )

  const fetchDropdownData = async () => {
    try {
      const response =
        await ProductionNormsApiService.getTcgOnlineofflineDropdownParameterWiseData(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      setDropdownOptionsByParam(normalizeOptionsByParameter(response))
    } catch (error) {
      console.error('Error fetching parameter-wise dropdown data:', error)
      setDropdownOptionsByParam({})
      showError('Error fetching dropdown options')
    }
  }

  const fetchData = async () => {
    setLoading(true)
    try {
      const response = await ProductionNormsApiService.getTcgOnlineofflineData(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )

      const tableData = Array.isArray(response) ? response : response?.data || []

      const dataWithEditFlag = tableData.map((row) => ({
        ...row,
        id: row.normparameterFkId,
        productName: row.displayName || row.name,
        TypeDisplayName: row.normParameterType,
        UOM: row.uom,
        remarks: row.remarks ?? '',
        inEdit: false,
      }))

      setRows(dataWithEditFlag)
      setOriginalRows(dataWithEditFlag)
    } catch (error) {
      console.error('Error fetching data:', error)
      showError('Error fetching data')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (PLANT_ID && AOP_YEAR) {
      fetchDropdownData()
      fetchData()
    }
  }, [PLANT_ID, AOP_YEAR])

  const saveChanges = async () => {
    setLoading(true)

    const modifiedData = Object.values(modifiedCells)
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

    const fieldsToCheck = monthColumns.map((m) => m.field)
    const validationError = validateRowDataWithRemarks(
      data,
      originalRows,
      fieldsToCheck,
      'productName',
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

    const convertedData = data.map((row) => ({
      apr: row.apr,
      may: row.may,
      jun: row.jun,
      jul: row.jul,
      aug: row.aug,
      sep: row.sep,
      oct: row.oct,
      nov: row.nov,
      dec: row.dec,
      jan: row.jan,
      feb: row.feb,
      mar: row.mar,
      uom: row.uom || '',
      normparameterFkId: row.normparameterFkId,
      remarks: row.remarks || '',
    }))

    try {
      await ProductionNormsApiService.saveTcgOnlineoffline(
        keycloak,
        AOP_YEAR,
        PLANT_ID,
        convertedData,
      )

      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Data saved successfully!',
        severity: 'success',
      })
      setModifiedCells({})
      await fetchData()
    } catch (error) {
      console.error('Error saving data:', error)
      setLoading(false)
      showError('Error saving data!')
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
    showExport: false,
    showImport: false,
    showTitleNameBusiness: true,
    showTitle: true,
    titleName: gridTitle,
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

export default UnitConfigurationPCG
