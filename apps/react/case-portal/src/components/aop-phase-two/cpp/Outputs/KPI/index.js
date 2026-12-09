import { useState, useMemo } from 'react'
import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import AdvanceKendoTable from 'components/aop-phase-two/common/AdvanceKendoTable/index'
import { generateExcelName } from 'components/aop-phase-two/common/utilities/excelNameUtil'

// TODO: Replace mock rows with API call once KPI endpoint is available

const MOCK_ROWS = [
  // DTA CPP
  {
    id: 'row_1',
    plantName: 'DTA CPP',
    kpiCode: '3.a',
    kpi: 'Fr6 GT heat rate',
    uom: 'Kcal/kwh',
    planValue: 2902,
    remarks: '',
  },
  {
    id: 'row_2',
    plantName: 'DTA CPP',
    kpiCode: '3.b',
    kpi: 'Fr9 GT heat rate',
    uom: 'Kcal/kwh',
    planValue: 2663,
    remarks: '',
  },
  {
    id: 'row_3',
    plantName: 'DTA CPP',
    kpiCode: '3.c',
    kpi: 'GT/HRSG Co-gen efficiency',
    uom: '%',
    planValue: '81.3%',
    remarks: '',
  },
  {
    id: 'row_4',
    plantName: 'DTA CPP',
    kpiCode: '3.d',
    kpi: 'Overall fuel utilization efficiency',
    uom: '%',
    planValue: '78.1%',
    remarks: '',
  },
  {
    id: 'row_5',
    plantName: 'DTA CPP',
    kpiCode: '6.1',
    kpi: 'Total Power Cost (Complex Distribution)',
    uom: 'Rs/KWH',
    planValue: 9.53,
    remarks: '',
  },
  {
    id: 'row_6',
    plantName: 'DTA CPP',
    kpiCode: '6.2',
    kpi: 'Total Steam Cost (Complex Distribution)',
    uom: 'Rs/MT',
    planValue: 3642,
    remarks: '',
  },
  {
    id: 'row_7',
    plantName: 'DTA CPP',
    kpiCode: '6.3',
    kpi: 'Power Export',
    uom: 'MWh',
    planValue: '',
    remarks: '',
  },

  // SEZ CPP
  {
    id: 'row_8',
    plantName: 'SEZ CPP',
    kpiCode: '3.a',
    kpi: 'Fr6 GT heat rate',
    uom: 'Kcal/kwh',
    planValue: 'NA',
    remarks: '',
  },
  {
    id: 'row_9',
    plantName: 'SEZ CPP',
    kpiCode: '3.b',
    kpi: 'Fr9 GT heat rate',
    uom: 'Kcal/kwh',
    planValue: 2726,
    remarks: '',
  },
  {
    id: 'row_10',
    plantName: 'SEZ CPP',
    kpiCode: '3.c',
    kpi: 'GT/HRSG Co-gen efficiency',
    uom: '%',
    planValue: '79.6%',
    remarks: '',
  },
  {
    id: 'row_11',
    plantName: 'SEZ CPP',
    kpiCode: '3.d',
    kpi: 'Overall fuel utilization efficiency',
    uom: '%',
    planValue: '80.3%',
    remarks: '',
  },
  {
    id: 'row_12',
    plantName: 'SEZ CPP',
    kpiCode: '6.1',
    kpi: 'Total Power Cost (Complex Distribution)',
    uom: 'Rs/KWH',
    planValue: 6.63,
    remarks: '',
  },
  {
    id: 'row_13',
    plantName: 'SEZ CPP',
    kpiCode: '6.2',
    kpi: 'Total Steam Cost (Complex Distribution)',
    uom: 'Rs/MT',
    planValue: 3421,
    remarks: '',
  },
  {
    id: 'row_14',
    plantName: 'SEZ CPP',
    kpiCode: '6.3',
    kpi: 'Power Export',
    uom: 'MWh',
    planValue: '',
    remarks: '',
  },

  // C2 CPP
  {
    id: 'row_15',
    plantName: 'C2 CPP',
    kpiCode: '3.a',
    kpi: 'Fr6 GT heat rate',
    uom: 'Kcal/kwh',
    planValue: 'NA',
    remarks: '',
  },
  {
    id: 'row_16',
    plantName: 'C2 CPP',
    kpiCode: '3.b',
    kpi: 'Fr9 GT heat rate',
    uom: 'Kcal/kwh',
    planValue: 2663,
    remarks: '78.7%',
  },
  {
    id: 'row_17',
    plantName: 'C2 CPP',
    kpiCode: '3.c',
    kpi: 'GT/HRSG Co-gen efficiency',
    uom: '%',
    planValue: '77.5%',
    remarks: '79.3%',
  },
  {
    id: 'row_18',
    plantName: 'C2 CPP',
    kpiCode: '3.d',
    kpi: 'Overall fuel utilization efficiency',
    uom: '%',
    planValue: '79.6%',
    remarks: '',
  },
  {
    id: 'row_19',
    plantName: 'C2 CPP',
    kpiCode: '6.1',
    kpi: 'Total Power Cost (Complex Distribution)',
    uom: 'Rs/KWH',
    planValue: 5.89,
    remarks: '',
  },
  {
    id: 'row_20',
    plantName: 'C2 CPP',
    kpiCode: '6.2',
    kpi: 'Total Steam Cost (Complex Distribution)',
    uom: 'Rs/MT',
    planValue: 3886,
    remarks: '',
  },
  {
    id: 'row_21',
    plantName: 'C2 CPP',
    kpiCode: '6.3',
    kpi: 'Power Export',
    uom: 'MWh',
    planValue: '',
    remarks: '',
  },

  // RSL CPP
  {
    id: 'row_22',
    plantName: 'RSL CPP',
    kpiCode: '3.a',
    kpi: 'Fr6 GT heat rate',
    uom: 'Kcal/kwh',
    planValue: 'NA',
    remarks: '',
  },
  {
    id: 'row_23',
    plantName: 'RSL CPP',
    kpiCode: '3.b',
    kpi: 'Fr9 GT heat rate',
    uom: 'Kcal/kwh',
    planValue: 2711,
    remarks: '',
  },
  {
    id: 'row_24',
    plantName: 'RSL CPP',
    kpiCode: '3.c',
    kpi: 'GT/HRSG Co-gen efficiency',
    uom: '%',
    planValue: '76.3%',
    remarks: '',
  },
  {
    id: 'row_25',
    plantName: 'RSL CPP',
    kpiCode: '3.d',
    kpi: 'Overall fuel utilization efficiency',
    uom: '%',
    planValue: '76.3%',
    remarks: '',
  },
  {
    id: 'row_26',
    plantName: 'RSL CPP',
    kpiCode: '6.1',
    kpi: 'Total Power Cost (Complex Distribution)',
    uom: 'Rs/KWH',
    planValue: 6.01,
    remarks: '',
  },
  {
    id: 'row_27',
    plantName: 'RSL CPP',
    kpiCode: '6.2',
    kpi: 'Total Steam Cost (Complex Distribution)',
    uom: 'Rs/MT',
    planValue: 3325,
    remarks: '',
  },
  {
    id: 'row_28',
    plantName: 'RSL CPP',
    kpiCode: '6.3',
    kpi: 'Power Export',
    uom: 'MWh',
    planValue: 'NA',
    remarks: '',
  },
]

const KPIData = () => {
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { year, screenTitle } = dataGridStore

  const AOP_YEAR = year?.selectedYear
  const EXCEL_NAME = generateExcelName(dataGridStore, 'KPI_Data')

  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })

  const [snackbarOpen, setSnackbarOpen] = useState(false)

  // TODO: Replace mock rows with API call once KPI endpoint is available
  const [rows, setRows] = useState(() =>
    MOCK_ROWS.map((row, index) => ({
      ...row,
      id: row.id || `row_${index}`,
      remarks: row.remarks || '',
    })),
  )

  // Common columns for all CPP plants
  const columns = useMemo(
    () => [
      {
        field: 'plantName',
        title: 'Plant',
        widthT: 180,
        minWidth: 180,
        type: 'text',
        editable: false,
        locked: true,
      },
      {
        field: 'kpi',
        title: 'KPI',
        widthT: 320,
        minWidth: 280,
        type: 'text',
        editable: false,
        locked: true,
      },
      {
        field: 'uom',
        title: 'UOM',
        widthT: 130,
        minWidth: 120,
        type: 'text',
        editable: false,
        locked: true,
      },
      {
        field: 'planValue',
        title: `Plan FY ${AOP_YEAR || ''}`,
        widthT: 180,
        minWidth: 160,
        type: 'number1',
        editable: true,
      },
      {
        field: 'remarks',
        title: 'Remarks',
        widthT: 250,
        minWidth: 200,
        type: 'textarea',
        editable: true,
      },
    ],
    [AOP_YEAR],
  )

  const permissions = {
    showAction: true,
    addButton: false,
    deleteButton: false,
    editButton: false,
    saveBtn: false,
    allAction: true,
    showTitleNameBusiness: true,
    titleName: screenTitle?.title || 'KPI',
    showImport: false,
    showExport: true,
    ExcelName: EXCEL_NAME,
    showTitle: true,
  }

  const handleExport = async () => {
    // TODO: Wire up KPI export API once available
    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Export will be available once the KPI API is ready',
      severity: 'info',
    })
  }

  return (
    <Box>
      <AdvanceKendoTable
        columns={columns}
        rows={rows}
        setRows={setRows}
        title='KPI'
        permissions={permissions}
        handleExport={handleExport}
        snackbarData={snackbarData}
        snackbarOpen={snackbarOpen}
        setSnackbarOpen={setSnackbarOpen}
        setSnackbarData={setSnackbarData}
        groupBy={['plantName']}
        customHeight={65}
        pagable={false}
      />
    </Box>
  )
}

export default KPIData
