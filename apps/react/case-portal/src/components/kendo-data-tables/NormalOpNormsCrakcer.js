import React, { useCallback, useEffect, useMemo, useState } from 'react'
import {
  Box,
  FormControl,
  InputLabel,
  MenuItem,
  Select,
  Tab,
  Tabs,
  Typography,
} from '@mui/material'
import Backdrop from '@mui/material/Backdrop'
import CircularProgress from '@mui/material/CircularProgress'
import { useGridApiRef } from '@mui/x-data-grid'
import getNormalOpNormColDef from 'components/data-tables/CommonHeader/getNormalOpNormColDef'
import { generateHeaderNames } from 'components/Utilities/generateHeaders'
import { useDispatch, useSelector } from 'react-redux'
import { NormalOperationNormsApiService } from 'services/normal-operation-norms-api-service'
import { useSession } from 'SessionStoreContext'
import { setIsBlocked } from 'store/reducers/dataGridStore'

import KendoDataTables from './index'
import SelectivityData from './SelectivityData'
import { DataService } from 'services/DataService'
import ValueFormatterConsumption from 'utils/ValueFormatterConsumption'
import { getRoleName } from 'services/role-service.js'
import { OptimizerDataApiService } from 'services/optimizer-api-service'
import CrakcerConstantsBestAchieved from './CrakcerConstantsBestAchieved'
import CrakcerConstants from './CrakcerConstants'
import { validateFields } from 'utils/validationUtils'
import CrackerConfiguration from './CrackerConfiguration'
import CrackerReportMannualEntry from './SiteAOPReport/CrackerReportMannualEntry'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import AopTabs from 'components/AopTabs'
import { TextField } from '../../../node_modules/@mui/material/index'
// Constants
const MONTHS = [
  'april',
  'may',
  'june',
  'july',
  'august',
  'september',
  'october',
  'november',
  'december',
  'january',
  'february',
  'march',
]

const mapApiRowToGrid = (list = [], prefix = '') =>
  (list || []).map((item, index) => ({
    ...item,
    idFromApi: item.id,
    id: `${prefix}${index}`,
    originalRemark: item.remark || '',
    remark: item.remark || '',
    Particulars: item.normType || item.normParameterTypeDisplayName,
  }))

const mapGridRowToPayload = (
  rows = [],
  savingMonthlyBestAchieved = false,
  isCrackerC2 = false,
) =>
  (rows || []).map((row) => {
    const payload = {}
    let shouldSaveAllMonthsWithApril = savingMonthlyBestAchieved
    if (isCrackerC2) {
      const idStr = String(row.id || '')
      if (idStr.startsWith('main-') || idStr.startsWith('best-')) {
        shouldSaveAllMonthsWithApril = true
      } else if (idStr.startsWith('expression-')) {
        shouldSaveAllMonthsWithApril = false
      }
    }
    MONTHS.forEach((m) => {
      if (shouldSaveAllMonthsWithApril) {
        payload[m] = row.april || 0
      } else {
        payload[m] = row[m] || 0
      }
    })

    payload.remark = row.remark || row.remarks || ''
    payload.isChecked = !!row.isChecked
    payload.id = row.idFromApi || null
    payload.materialFKId = row.materialFKId || row.materialFkId || null
    return payload
  })

const NormalOpNormsScreenCracker = () => {
  // state
  const [modifiedCells, setModifiedCells] = useState({})
  const [modifiedCellsFinalNorms, setModifiedCellsFinalNorms] = useState({})
  const [allRedCell, setAllRedCell] = useState([])
  const [allRedCell2, setAllRedCell2] = useState([])

  const [allRedCellFinalNorms, setAllRedCellFinalNorms] = useState([])

  const dataGridStore = useSelector((s) => s.dataGridStore) || {}
  const {
    verticalChange,
    yearChanged,
    oldYear,
    plantObject,
    siteObject,
    year,
  } = dataGridStore || {}

  const isOldYear = false
  const IS_OLD_YEAR = oldYear?.oldYear
  const PLANT_ID = plantObject?.id
  const AOP_YEAR = year?.selectedYear
  const vertName = verticalChange?.selectedVertical || ''
  const lowerVertName = (vertName || '').toLowerCase()
  const lowerSiteName = (siteObject?.name || '').toLowerCase()
  const lowerPlantName = (plantObject?.name || '').toLowerCase()
  const IS_CRACKER_C2 = lowerVertName === 'cracker' && lowerSiteName === 'c2'
  const IS_CRACKER_HMD = lowerVertName === 'cracker' && lowerSiteName === 'hmd'
  const IS_CRACKER_NMD = lowerVertName === 'cracker' && lowerSiteName === 'nmd'
  const IS_CRACKER_DMD = lowerVertName === 'cracker' && lowerSiteName === 'dmd'
  const dispatch = useDispatch()
  const keycloak = useSession()

  const { isReleased } = dataGridStore
  const IS_RELEASED = isReleased
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, IS_RELEASED)

  const headerMap = generateHeaderNames(AOP_YEAR)

  const [loading, setLoading] = useState(false)
  const [loading1, setLoading1] = useState(false)

  const [grades, setGrades] = useState([])
  const [rows, setRows] = useState([])
  const [rowsExpression, setRowsExpression] = useState([])
  const [rowsBestAchivedIndividual, setRowsBestAchivedIndividual] = useState([])
  const [rowsBestFinalNorms, setRowsBestFinalNorms] = useState([])

  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)

  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [remarkDialogOpen1, setRemarkDialogOpen1] = useState(false)
  const [remarkDialogOpen2, setRemarkDialogOpen2] = useState(false)
  const [remarkDialogOpen3, setRemarkDialogOpen3] = useState(false)
  const [remarkDialogOpen4, setRemarkDialogOpen4] = useState(false)
  const [remarkDialogOpenFinalNorms, setRemarkDialogOpenFinalNorms] =
    useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRemark1, setCurrentRemark1] = useState('')
  const [currentRemark2, setCurrentRemark2] = useState('')
  const [currentRemark3, setCurrentRemark3] = useState('')
  const [currentRemark4, setCurrentRemark4] = useState('')

  const [currentRemarkFinalNorms, setCurrentRemarkFinalNorms] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)
  const [currentRowId1, setCurrentRowId1] = useState(null)
  const [currentRowId2, setCurrentRowId2] = useState(null)
  const [currentRowId3, setCurrentRowId3] = useState(null)
  const [currentRowId4, setCurrentRowId4] = useState(null)
  const [currentRowIdFinalNorms, setCurrentRowIdFinalNorms] = useState(null)

  const [gradeId, setGradeId] = useState('')
  const [gradeDisplayName, setGradeDisplayName] = useState('')

  const [calculationObject, setCalculationObject] = useState({})
  const [selectedTab, setSelectedTab] = useState(0)
  const [productionRows, setProductionRows] = useState([])
  const [productionRowsConstants, setProductionRowsConstants] = useState([])

  const apiRef = useGridApiRef()
  const valueFormat = ValueFormatterConsumption()
  // column defs
  const colDefs = useMemo(
    () =>
      getNormalOpNormColDef({
        headerMap,
        valueFormat,
        lowerVertName,
        lowerSiteName,
        lowerPlantName,
      }),
    [
      headerMap,
      valueFormat,
      lowerVertName,
      AOP_YEAR,
      PLANT_ID,
      lowerSiteName,
      lowerPlantName,
    ],
  )

  const colDefsIndividual = useMemo(
    () => [
      {
        field: 'isChecked',
        type: 'switch2',
        widthT: 30,
        filter: false,
        minWidth: 60,
        locked: true,
      },
      {
        field: 'sapMaterialCode',
        title: 'SAP MAT Code',
        widthT: 120,
        editable: false,
        minWidth: 150,
        locked: true,
      },
      {
        field: 'materialDisplayName',
        title: 'Particulars',
        minWidth: 300,
        locked: true,
      },
      {
        field: 'uom',
        title: 'UOM',
        editable: false,
        widthT: 85,
        minWidth: 100,
        locked: true,
      },
      {
        field: 'april',
        title: 'Value',
        editable: true,
        align: 'right',
        format: valueFormat,
        type: 'number',
        widthT: 120,
        minWidth: 100,
      },
      {
        field: 'remark',
        title: 'Remarks',
        widthT: 200,
        editable: true,
        minWidth: 100,
      },
    ],
    [],
  )

  const monthIndexMap = {
    april: 4,
    may: 5,
    june: 6,
    july: 7,
    august: 8,
    september: 9,
    october: 10,
    november: 11,
    december: 12,
    january: 1,
    february: 2,
    march: 3,
  }

  const includeWtAverageInFinalNorms =
    IS_CRACKER_C2 || IS_CRACKER_DMD || IS_CRACKER_HMD

  const colDefsFinalNorms = useMemo(
    () => [
      {
        field: 'sapMaterialCode',
        title: 'SAP MAT Code',
        widthT: 120,
        editable: false,
        useMethodColors: true,
        minWidth: 150,
        locked: true,
      },
      {
        field: 'materialDisplayName',
        title: 'Particulars',
        widthT: 130,
        editable: false,
        minWidth: 300,
        locked: true,
      },
      {
        field: 'uom',
        title: 'UOM',
        widthT: 80,
        editable: false,
        minWidth: 100,
        locked: true,
      },
      ...MONTHS.map((m) => ({
        field: m,
        title: headerMap[monthIndexMap[m]] || m,
        editable: true,
        type: 'number',
        format: valueFormat,
        minWidth: 120,
      })),
      ...(includeWtAverageInFinalNorms
        ? [
            {
              field: 'wtAverage',
              title: 'Weighted Average',
              editable: false,
              type: 'number',
              format: valueFormat,
              minWidth: 140,
            },
          ]
        : []),
      {
        field: 'remark',
        title: 'Remarks',
        editable: true,
      },
      {
        field: 'isEditable',
        title: 'isEditable',
        hidden: true,
        isVisible: false,
      },
    ],
    [headerMap, valueFormat, includeWtAverageInFinalNorms],
  )

  const colDefsFinalNorms1 = useMemo(
    () => [
      {
        field: 'isChecked',
        type: 'switch2',
        widthT: 30,
        filter: false,
        minWidth: 60,
      },
      {
        field: 'sapMaterialCode',
        title: 'SAP MAT Code',
        widthT: 120,
        editable: false,
        minWidth: 150,
      },
      {
        field: 'materialDisplayName',
        title: 'Particulars',
        widthT: 130,
        editable: false,
        minWidth: 300,
        locked: true,
      },
      {
        field: 'uom',
        title: 'UOM',
        widthT: 80,
        editable: false,
        minWidth: 80,
        locked: true,
      },
      ...MONTHS.map((m, i) => ({
        field: m,
        title: headerMap[monthIndexMap[m]] || m,
        editable: true,
        width: 120,
        align: 'right',
        type: 'number',
        format: valueFormat,
        minWidth: 100,
      })),
      {
        field: 'isEditable',
        title: 'isEditable',
        hidden: true,
        minWidth: 100,
        isVisible: false,
      },
      {
        field: 'remark',
        title: 'Remark',
        widthT: 140,
        editable: true,
        minWidth: 100,
      },
    ],
    [headerMap, valueFormat],
  )

  const colDefsExpressionCatChem = useMemo(
    () => [
      {
        field: 'isChecked',
        type: 'switch',
        widthT: 30,
        filter: false,
        minWidth: 60,
      },
      {
        field: 'sapMaterialCode',
        title: 'SAP MAT Code',
        widthT: 120,
        editable: false,
        minWidth: 150,
      },
      {
        field: 'materialDisplayName',
        title: 'Particulars',
        widthT: 130,
        editable: false,
        minWidth: 300,
        locked: true,
      },
      {
        field: 'uom',
        title: 'UOM',
        widthT: 80,
        editable: false,
        minWidth: 80,
        locked: true,
      },
      ...MONTHS.map((m, i) => ({
        field: m,
        title: headerMap[monthIndexMap[m]] || m,
        editable: true,
        width: 120,
        align: 'right',
        type: 'number',
        format: valueFormat,
        minWidth: 100,
      })),
      {
        field: 'isEditable',
        title: 'isEditable',
        hidden: true,
        isVisible: false,
      },
      {
        field: 'remark',
        title: 'Remark',
        widthT: 140,
        editable: true,
        minWidth: 100,
      },
    ],
    [headerMap, valueFormat],
  )

  // permission helper: if old year, getAdjustedPermissions blocks actions
  const getAdjustedPermissions = useCallback((permissions, isOldYearFlag) => {
    if (isOldYearFlag != 1) return permissions
    return {
      ...permissions,
      showAction: false,
      addButton: false,
      deleteButton: false,
      editButton: false,
      showUnit: false,
      saveWithRemark: false,
      saveBtn: false,
      isOldYear: isOldYearFlag,
      showCalculate: false,
      uploadExcelBtn: false,
    }
  }, [])

  // base permission objects (these are not final; we'll apply topGrid toggles)
  const baseModePermissions = useMemo(
    () => ({
      showAction: false,
      allAction: true,
      addButton: false,
      deleteButton: false,
      editButton: false,
      showUnit: false,
      saveWithRemark: true,
      // saveBtn/showCalculate will be toggled per-grid depending on which is top
      saveBtn: true,
      showCalculate: true,
      downloadExcelBtnFromUI: gradeDisplayName !== 'Monthly' ? true : false,
      ExcelName: `${lowerVertName}_BestAcheived(Min CC)`,
      showCheckbox: false,
      marginBottom: false,
      showTitleNameBusiness: true,
      dropdownLabel: 'Mode',
      showCalculateVisibility: true,
      titleName: 'Best Achieved (Min CC)',
      isHeight: (rows?.length || 0) > 10,
    }),
    [calculationObject, lowerVertName, rows],
  )

  const baseExpressionPermissions = useMemo(
    () => ({
      showAction: false,
      allAction: true,
      showTitleNameBusiness: true,
      titleName: 'Expression (Norms)',
      saveBtn: true, // will be hidden if not top
      showCalculate: false,
      downloadExcelBtnFromUI: true,
      ExcelName: `${lowerVertName}_Expression_(Norms)`,
      showCheckbox: true,
      showCalculateVisibility: true,
    }),
    [lowerVertName],
  )

  const baseMonthlyPermissions = useMemo(
    () => ({
      showAction: false,
      allAction: true,
      showTitleNameBusiness: true,
      titleName: 'Best Achieved (Individual)',
      showCheckbox: true,
      downloadExcelBtnFromUI: true,
      ExcelName: `${lowerVertName}_Best Achieved (Norms)`,
      saveBtn: true, // visible only if top
      showCalculate: true, // visible only if top and calculation available
      showCalculateVisibility: true,
    }),
    [lowerVertName, calculationObject],
  )

  const baseFinalPermissions = useMemo(
    () => ({
      showAction: false,
      allAction: true,
      showTitleNameBusiness: true,
      titleName: 'Final (Norms)',
      downloadExcelBtn: true,
      uploadExcelBtn: true,
      ExcelName: `${lowerVertName}_Final_Norms`,
      saveWithRemark: true,
      saveBtn: true,
      showCalculate: true,
      showCalculateVisibility: true,
    }),
    [lowerVertName],
  )

  // Which grid is top?
  // Mode tab: if Monthly selected -> monthly grid is top; otherwise main is top.
  const isModeTab = selectedTab === 1
  const mainIsTop = isModeTab && gradeDisplayName !== 'Monthly'
  const monthlyIsTop = isModeTab && gradeDisplayName === 'Monthly'
  const finalIsTop = selectedTab === 2

  // derive per-grid permissions: top grid keeps save/calc flags, others have them hidden.
  const mainPermissions = useMemo(() => {
    const base = { ...baseModePermissions }
    base.saveBtn = selectedTab === 3 ? true : mainIsTop && base.saveBtn
    base.showCalculate = false
    return getAdjustedPermissions(base, isOldYear)
  }, [
    baseModePermissions,
    mainIsTop,
    getAdjustedPermissions,
    isOldYear,
    selectedTab,
  ])

  const expressionPermissions = useMemo(() => {
    const base = { ...baseExpressionPermissions }
    const showSave = !mainIsTop && !monthlyIsTop && isModeTab
    base.saveBtn = selectedTab === 3 ? true : showSave && base.saveBtn
    base.showCalculate = true
    base.showCalulcationPromt = lowerVertName === 'cracker'
    return getAdjustedPermissions(base, isOldYear)
  }, [
    baseExpressionPermissions,
    mainIsTop,
    monthlyIsTop,
    isModeTab,
    getAdjustedPermissions,
    isOldYear,
    selectedTab,
  ])

  const monthlyPermissions = useMemo(() => {
    const base = { ...baseMonthlyPermissions }
    base.saveBtn = selectedTab === 3 ? true : monthlyIsTop && base.saveBtn
    base.showCalculate = false

    return getAdjustedPermissions(base, isOldYear)
  }, [
    baseMonthlyPermissions,
    monthlyIsTop,
    calculationObject,
    getAdjustedPermissions,
    isOldYear,
    selectedTab,
  ])

  const finalPermissions = useMemo(() => {
    const base = { ...baseFinalPermissions }
    base.saveBtn = true
    base.showCalculate = true
    base.showCalulcationPromt = lowerVertName === 'cracker'
    return getAdjustedPermissions(base, isOldYear)
  }, [baseFinalPermissions, getAdjustedPermissions, isOldYear, lowerVertName])

  const getNormTransactions = async () => {
    try {
      const res = await NormalOperationNormsApiService.getNormTransactions(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      if (res?.code == 200) {
        const normalized = res?.data.map((obj) => ({
          ...obj,
          normParameterFKId: obj.normParameterFKId.toUpperCase(),
        }))
        setAllRedCell2(normalized)
      }
    } catch (error) {
      console.error('Error fetching data:', error)
    } finally {
      // handleMenuClose();
    }
  }

  const getCombinedNormTransactions = async () => {
    try {
      const [res1, res2] = await Promise.all([
        NormalOperationNormsApiService.getNormTransactionsForFinalNorms(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        ),
        NormalOperationNormsApiService.getNormTransactionsForFinalNormsModeWise(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        ),
      ])

      if (res1?.code === 200 && res2?.code === 200) {
        const normalized1 = res1.data.map((obj) => ({
          ...obj,
          normParameterFKId: obj.normParameterId.toUpperCase(),
        }))

        const normalized2 = res2.data.map((obj) => ({
          ...obj,
          normParameterFKId: obj.normParameterId.toUpperCase(),
        }))

        const combinedData = [...normalized1, ...normalized2]

        const uniqueCombinedData = combinedData.filter(
          (v, i, a) =>
            a.findIndex(
              (t) =>
                t.month === v.month &&
                t.normParameterFKId === v.normParameterFKId,
            ) === i,
        )

        setAllRedCellFinalNorms(uniqueCombinedData)
      }
    } catch (error) {
      console.error('Error fetching combined data:', error)
    }
  }

  // --- Data fetchers ---
  const fetchFinalNorms = useCallback(async () => {
    try {
      await getCombinedNormTransactions()

      const response = await NormalOperationNormsApiService.getfinalNorms(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      if (response?.code !== 200) {
        setRowsBestFinalNorms([])
        return
      }
      const mapped = response?.data?.mcuNormsValueDTOList || []

      // Map the data and ensure Method field is included
      const mappedWithMethod = mapped.map((item, index) => ({
        ...item,
        idFromApi: item.id,
        id: `${index}`,
        originalRemark: item.remark || '',
        remark: item.remark || '',
        Particulars: item.normType || item.normParameterTypeDisplayName,
        Method: item.Method || item.method,
        isEditable: true,
      }))

      setRowsBestFinalNorms(mappedWithMethod)
    } catch (err) {
      console.error('fetchFinalNorms', err)
    }
  }, [keycloak, PLANT_ID, AOP_YEAR])

  const fetchModeData = useCallback(
    async (gradeIdParam) => {
      if (!lowerVertName) return

      setLoading1(true)

      try {
        await getNormTransactions()

        if (lowerVertName === 'cracker') {
          const [bestResp, exprResp, yearlyResp, colorResp] = await Promise.all(
            [
              NormalOperationNormsApiService.getModeWiseNormsData(
                keycloak,
                gradeIdParam,
                'Best Achieved',
                PLANT_ID,
                AOP_YEAR,
              ),
              NormalOperationNormsApiService.getModeWiseNormsData(
                keycloak,
                gradeIdParam,
                'Expression',
                PLANT_ID,
                AOP_YEAR,
              ),
              NormalOperationNormsApiService.getModeWiseNormsData(
                keycloak,
                gradeIdParam,
                'Yearly Norms',
                PLANT_ID,
                AOP_YEAR,
              ),
              NormalOperationNormsApiService.BestAchivedColorCodes(
                keycloak,
                PLANT_ID,
                AOP_YEAR,
                gradeIdParam,
              ),
            ],
          )

          setCalculationObject(bestResp?.data?.aopCalculation || {})

          setAllRedCell(
            (colorResp?.data?.data || []).map((obj) => ({
              ...obj,
              normParameterFKId: (obj.NormParameter_FK_Id || '').toUpperCase(),
            })),
          )

          setRows(
            mapApiRowToGrid(bestResp?.data?.mcuNormsValueDTOList, 'main-'),
          )
          setRowsExpression(
            mapApiRowToGrid(
              exprResp?.data?.mcuNormsValueDTOList,
              'expression-',
            ),
          )
          setRowsBestAchivedIndividual(
            mapApiRowToGrid(yearlyResp?.data?.mcuNormsValueDTOList, 'best-'),
          )
        }
      } catch (err) {
        console.error('fetchModeData error:', err)
      } finally {
        setLoading1(false)
      }
    },
    [AOP_YEAR, PLANT_ID, keycloak, lowerVertName],
  )

  const fetchGrades = useCallback(
    async (type) => {
      try {
        const resp = await OptimizerDataApiService.fetchModes(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          type,
        )

        if (
          resp?.code === 200 &&
          Array.isArray(resp.data) &&
          resp.data.length > 0
        ) {
          const mapped = resp.data.map((item) => ({
            name: item.name,
            displayName: item.displayName,
            gradeId: item.name,
          }))

          setGrades(mapped)

          fetchAllDataNormsSelection(mapped[0]?.gradeId)
        } else {
          setGrades([])
          setRowsExpression([])
          setRows([])
          setRowsExpression([])
          setRowsBestAchivedIndividual([])
        }
      } catch (err) {
        console.error('Error fetching grades:', err)
        setGrades([])
      }
    },
    [keycloak, PLANT_ID, AOP_YEAR, selectedTab],
  )

  const fetchAllData = useCallback(
    async (gId, tabIndex) => {
      setLoading(true)
      try {
        // setGrades([
        //   { name: '4F', displayName: '4F', gradeId: '4F' },
        //   { name: '5F', displayName: '5F', gradeId: '5F' },
        //   { name: '4F+D', displayName: '4F+D', gradeId: '4F+D' },
        //   { name: 'Monthly', displayName: 'Monthly', gradeId: 'Monthly' },
        // ])

        const promises = []

        // Load data based on selected tab
        // if (tabIndex === 0) {
        //   promises.push(fetchData(gId))
        // }
        // else if (tabIndex === 3) {
        //   promises.push(fetchModeData(gId))
        // }
        if (tabIndex === 4) {
          promises.push(fetchFinalNorms())
        }

        await Promise.all(promises)
      } catch (err) {
        console.error('fetchAllData', err)
      } finally {
        setLoading(false)
      }
    },
    [fetchModeData, fetchFinalNorms],
  )

  const fetchAllDataNormsSelection = useCallback(
    async (gId) => {
      setLoading(true)
      try {
        const promises = []

        if (selectedTab === 3) {
          promises.push(fetchModeData(gId))
        }

        await Promise.all(promises)
      } catch (err) {
        console.error('fetchAllData', err)
      } finally {
        // setLoading(false)
      }
    },
    [fetchModeData, selectedTab, PLANT_ID, AOP_YEAR],
  )

  useEffect(() => {
    fetchAllData(gradeId, selectedTab)
  }, [
    fetchAllData,
    oldYear,
    yearChanged,
    keycloak,
    gradeId,
    plantObject?.id,
    selectedTab,
    PLANT_ID,
    AOP_YEAR,
  ])

  useEffect(() => {
    setSelectedTab(0)
    setGrades([])
    setModifiedCells({})
    setModifiedCellsFinalNorms({})
  }, [oldYear, yearChanged, keycloak, PLANT_ID, AOP_YEAR])

  useEffect(() => {
    setGrades([])
    setGradeId(null)

    if (selectedTab == 3) {
      fetchGrades('2')
    }
  }, [selectedTab, keycloak, PLANT_ID, AOP_YEAR, fetchGrades])

  useEffect(() => {
    if (!gradeId && grades.length > 0) {
      setGradeId(grades[0].gradeId)
    }
  }, [grades, gradeId])

  // remark handlers
  const handleRemarkCellClick = useCallback((row) => {
    if (!row?.isEditable || READ_ONLY) return
    setCurrentRemark(row.remark || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }, [])

  const handleRemarkCellClick1 = useCallback((row) => {
    if (!row?.isEditable || READ_ONLY) return
    setCurrentRemark1(row.remark || '')
    setCurrentRowId1(row.id)
    setRemarkDialogOpen1(true)
  }, [])
  const handleRemarkCellClick2 = useCallback((row) => {
    if (!row?.isEditable || READ_ONLY) return
    setCurrentRemark2(row.remark || '')
    setCurrentRowId2(row.id)
    setRemarkDialogOpen2(true)
  }, [])
  const handleRemarkCellClick3 = useCallback((row) => {
    if (!row?.isEditable || READ_ONLY) return
    setCurrentRemark3(row.remark || '')
    setCurrentRowId3(row.id)
    setRemarkDialogOpen3(true)
  }, [])
  const handleRemarkCellClick4 = useCallback((row) => {
    if (!row?.isEditable || READ_ONLY) return
    setCurrentRemark4(row.remark || '')
    setCurrentRowId4(row.id)
    setRemarkDialogOpen4(true)
  }, [])

  const handleRemarkCellClickFinalNorms = useCallback(
    (row) => {
      if (!row?.isEditable || READ_ONLY) return
      setCurrentRemarkFinalNorms(row.remark || '')
      setCurrentRowIdFinalNorms(row.id)
      setRemarkDialogOpenFinalNorms(true)
    },
    [READ_ONLY],
  )

  const isCellEditable = useCallback((params) => !!params.row.isEditable, [])

  // save/calc logic
  const saveRows = useCallback(
    async (rowsToSave, isFinal = false, savingAllMonthValues = false) => {
      if (!rowsToSave || rowsToSave.length === 0) {
        setSnackbarOpen(true)
        setSnackbarData({ message: 'No Records to Save!', severity: 'info' })
        return
      }

      //REMARKS VALIDATION REMOVED

      // const requiredFields = ['remark']
      // const validationMessage = validateFields(rowsToSave, requiredFields)
      // if (validationMessage) {
      //   setSnackbarOpen(true)
      //   setSnackbarData({
      //     message: validationMessage,
      //     severity: 'error',
      //   })
      //   return
      // }
      setLoading(true)
      if (isFinal) setLoading1(true)
      try {
        const payload = mapGridRowToPayload(
          rowsToSave,
          savingAllMonthValues,
          IS_CRACKER_C2,
        )
        const response = isFinal
          ? await NormalOperationNormsApiService.updateFinalNormsData(
              keycloak,
              gradeId,
              payload,
              PLANT_ID,
              AOP_YEAR,
            )
          : await NormalOperationNormsApiService.updateModeWiseNormsData(
              keycloak,
              gradeId,
              payload,
              PLANT_ID,
              AOP_YEAR,
            )

        if (response?.code === 200) {
          dispatch(setIsBlocked(false))
          setSnackbarOpen(true)
          setSnackbarData({
            message: 'Saved Successfully!',
            severity: 'success',
          })

          if (isFinal) {
            setModifiedCellsFinalNorms({})
            await fetchFinalNorms()
          } else {
            setModifiedCells({})
            await fetchModeData(gradeId)
          }
        } else if (isFinal && response?.code === 400) {
          setSnackbarOpen(true)
          setSnackbarData({
            message: response?.message || 'Partial data has been saved',
            severity: 'warning',
          })
          await fetchFinalNorms()
        } else {
          setSnackbarOpen(true)
          setSnackbarData({
            message: response?.message || 'Data not saved!',
            severity: 'error',
          })
        }
        return response
      } catch (err) {
        console.error('saveRows', err)
        setSnackbarOpen(true)
        setSnackbarData({
          message: err.message || 'Error saving data',
          severity: 'error',
        })
      } finally {
        setLoading(false)
        if (isFinal) setLoading1(false)
      }
    },
    [
      AOP_YEAR,
      IS_CRACKER_C2,
      PLANT_ID,
      dispatch,
      fetchFinalNorms,
      fetchModeData,
      gradeId,
      keycloak,
    ],
  )

  const saveChangesCrackerFinalNorms = useCallback(() => {
    const data = Object.values(modifiedCellsFinalNorms)
    if (!data || data.length === 0) {
      setSnackbarOpen(true)
      setSnackbarData({ message: 'No Records to Save!', severity: 'info' })
      return
    }
    const requiredFields = ['remark']

    const validationMessage = validateFields(data, requiredFields)

    if (validationMessage) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: validationMessage,
        severity: 'error',
      })
      setLoading(false)
      return
    }
    return saveRows(data, true)
  }, [modifiedCellsFinalNorms, saveRows])

  const saveChangesUnified = useCallback(
    async (extraParam) => {
      if (selectedTab === 4) return saveChangesCrackerFinalNorms()

      // Prepare modified rows for save
      let allModified = Object.values(modifiedCells)

      if (!allModified || allModified.length === 0) {
        setSnackbarOpen(true)
        setSnackbarData({ message: 'No Records to Save!', severity: 'info' })
        return
      }

      // Enforce single checked per materialName across the grids
      const materialGroups = {} // key = materialName, value = array of rows
      allModified.forEach((row) => {
        if (!materialGroups[row.materialName])
          materialGroups[row.materialName] = []
        materialGroups[row.materialName].push(row)
      })

      const updatedRows = []
      Object.values(materialGroups).forEach((rows) => {
        const checkedRow = rows.find((r) => r.isChecked)
        rows.forEach((r) => {
          if (r !== checkedRow) r.isChecked = false
          updatedRows.push(r)
        })
      })

      return saveRows(updatedRows, false, extraParam)
    },
    [
      selectedTab,
      gradeDisplayName,
      modifiedCells,
      saveRows,
      saveChangesCrackerFinalNorms,
      IS_CRACKER_C2,
    ],
  )

  const handleCalculate = useCallback(async () => {
    setLoading1(true)
    try {
      const res =
        await NormalOperationNormsApiService.handleCalculateNormalOperationNorms(
          PLANT_ID,
          AOP_YEAR,
          keycloak,
        )
      const success = res == 0 || !!res
      setSnackbarOpen(true)
      setSnackbarData({
        message: success
          ? 'Data refreshed successfully!'
          : 'Data Refresh Failed!',
        severity: success ? 'success' : 'error',
      })
      if (success) await fetchModeData(gradeId)
      return res
    } catch (err) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: err.message || 'An error occurred',
        severity: 'error',
      })
      console.error('handleCalculate', err)
    } finally {
      // setLoading(false)
    }
  }, [PLANT_ID, AOP_YEAR, fetchModeData, gradeId, keycloak, year])

  const handleCalculateFinalNorms = useCallback(async () => {
    setLoading(true)
    try {
      const res = await NormalOperationNormsApiService.calculateFinalNorms(
        PLANT_ID,
        AOP_YEAR,
        keycloak,
      )
      const success = res == 0 || !!res
      setSnackbarOpen(true)
      setSnackbarData({
        message: success
          ? 'Data refreshed successfully!'
          : 'Data Refresh Failed!',
        severity: success ? 'success' : 'error',
      })
      if (success) await fetchModeData(gradeId)

      if (success) await fetchFinalNorms()

      return res
    } catch (err) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: err.message || 'An error occurred',
        severity: 'error',
      })
      console.error('handleCalculateFinalNorms', err)
    } finally {
      // setLoading(false)
    }
  }, [PLANT_ID, fetchModeData, gradeId, keycloak, AOP_YEAR])

  const handleCalculateUnified = useCallback(async () => {
    if (selectedTab === 4) return handleCalculateFinalNorms()
    return handleCalculate()
  }, [selectedTab, handleCalculate, handleCalculateFinalNorms])

  const handleGlobalCheckboxChange = useCallback(
    (gridName, id, materialName, field, value, dataItem) => {
      // helper to ensure unique key format is consistent
      const normalizeUniqueId = (gName, rowId) => `${gName}-${rowId}`

      // 1) Build updated arrays synchronously from current state
      const newMainRows = (rows || []).map((row) => {
        if (gridName === 'main' && row.id === id)
          return { ...row, [field]: value }
        if (
          row.materialName === materialName &&
          !(gridName === 'main' && row.id === id)
        ) {
          return { ...row, [field]: false }
        }
        return row
      })

      const newExpressionRows = (rowsExpression || []).map((row) => {
        if (gridName === 'expression' && row.id === id)
          return { ...row, [field]: value }
        if (
          row.materialName === materialName &&
          !(gridName === 'expression' && row.id === id)
        ) {
          return { ...row, [field]: false }
        }
        return row
      })

      const newBestRows = (rowsBestAchivedIndividual || []).map((row) => {
        if (gridName === 'best' && row.id === id)
          return { ...row, [field]: value }
        if (
          row.materialName === materialName &&
          !(gridName === 'best' && row.id === id)
        ) {
          return { ...row, [field]: false }
        }
        return row
      })

      // 2) Collect unchecked rows from those new arrays (except the one we just checked)
      const uncheckedRows = []
        ;[
          { arr: newMainRows, gridName: 'main' },
          { arr: newExpressionRows, gridName: 'expression' },
          { arr: newBestRows, gridName: 'best' },
        ].forEach(({ arr, gridName: gName }) => {
          arr.forEach((r) => {
            // If this row belongs to the same material and is unchecked, and it's NOT the row we clicked,
            // then it's one of the rows that was implicitly unchecked
            if (
              r.materialName === materialName &&
              !(gName === gridName && r.id === id) &&
              !r[field]
            ) {
              uncheckedRows.push({ ...r, gridName: gName })
            }
          })
        })

      // 3) Apply the new arrays to state (this updates UI)
      setRows(newMainRows)
      setRowsExpression(newExpressionRows)
      setRowsBestAchivedIndividual(newBestRows)

      // 4) Build modifiedCells update using the full row objects we collected
      setModifiedCells((prev = {}) => {
        const updated = { ...prev }

        // checked row: prefer dataItem (from the grid event) but fall back to existing saved object
        const uniqueItemId = normalizeUniqueId(gridName, id)
        updated[uniqueItemId] = {
          ...(prev[uniqueItemId] || {}),
          ...(dataItem || {}),
          [field]: !!value,
          gridName,
          id,
        }

        // add/update all unchecked rows with their full data
        uncheckedRows.forEach((row) => {
          const rowUniqueId = normalizeUniqueId(row.gridName, row.id)
          updated[rowUniqueId] = {
            ...(prev[rowUniqueId] || {}),
            ...row, // includes months, idFromApi, materialFKId, materialName, etc.
            [field]: false,
          }
        })

        return updated
      })
    },
    // include the states/setters you use
    [
      rows,
      rowsExpression,
      rowsBestAchivedIndividual,
      setRows,
      setRowsExpression,
      setRowsBestAchivedIndividual,
      setModifiedCells,
    ],
  )

  const downloadExcelForConfiguration = useCallback(async () => {
    setSnackbarOpen(true)
    setSnackbarData({ message: 'Excel download started!', severity: 'success' })
    try {
      await NormalOperationNormsApiService.getNormalOpsNormsExcel(
        keycloak,
        gradeId,
      )
      setSnackbarData({
        message: 'Excel download completed successfully!',
        severity: 'success',
      })
    } catch (err) {
      console.error('downloadExcelForConfiguration', err)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to download Excel.',
        severity: 'error',
      })
    }
  }, [gradeId, keycloak])

  const downloadFinalNormsExcel = useCallback(async () => {
    setLoading1(true)
    setSnackbarOpen(true)
    setSnackbarData({ message: 'Excel download started!', severity: 'info' })
    try {
      const exportTitle = [vertName, siteObject?.name, plantObject?.name]
        .filter(Boolean)
        .join('_')
      await NormalOperationNormsApiService.exportFinalNormsExcel(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
        exportTitle,
      )
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Excel download completed successfully!',
        severity: 'success',
      })
    } catch (err) {
      console.error('downloadFinalNormsExcel', err)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to download Excel.',
        severity: 'error',
      })
    } finally {
      setLoading1(false)
    }
  }, [
    AOP_YEAR,
    PLANT_ID,
    keycloak,
    plantObject?.name,
    siteObject?.name,
    vertName,
  ])

  const handleFinalNormsExcelUpload = useCallback(
    async (rawFile) => {
      if (!rawFile) return
      if (!rawFile.name?.endsWith('.xlsx')) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Please upload a valid .xlsx Excel file.',
          severity: 'warning',
        })
        return
      }

      setLoading1(true)
      try {
        const response =
          await NormalOperationNormsApiService.importFinalNormsExcel(
            rawFile,
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )

        if (response?.code === 200) {
          dispatch(setIsBlocked(false))
          setSnackbarOpen(true)
          setSnackbarData({
            message: response?.message || 'Uploaded Successfully!',
            severity: 'success',
          })
          setModifiedCellsFinalNorms({})
          await fetchFinalNorms()
        } else if (response?.code === 400 && response?.data) {
          const byteCharacters = atob(response.data)
          const byteNumbers = new Array(byteCharacters.length)
          for (let i = 0; i < byteCharacters.length; i++) {
            byteNumbers[i] = byteCharacters.charCodeAt(i)
          }
          const byteArray = new Uint8Array(byteNumbers)
          const blob = new Blob([byteArray], {
            type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
          })
          const url = window.URL.createObjectURL(blob)
          const link = document.createElement('a')
          link.href = url
          link.setAttribute('download', 'Error_File_Final_Norms.xlsx')
          document.body.appendChild(link)
          link.click()
          link.remove()
          window.URL.revokeObjectURL(url)

          dispatch(setIsBlocked(false))
          setSnackbarOpen(true)
          setSnackbarData({
            message:
              'Partial data saved. Please check the downloaded error file.',
            severity: 'warning',
          })
          setModifiedCellsFinalNorms({})
          await fetchFinalNorms()
        } else {
          let errMsg = response?.message
          if (!errMsg && response && typeof response.json === 'function') {
            try {
              const errBody = await response.json()
              errMsg = errBody?.message
            } catch {
              // ignore non-JSON error responses
            }
          }
          setSnackbarOpen(true)
          setSnackbarData({
            message: errMsg || 'Failed to upload Excel.',
            severity: 'error',
          })
        }
      } catch (error) {
        console.error('handleFinalNormsExcelUpload', error)
        setSnackbarOpen(true)
        setSnackbarData({
          message: error?.message || 'Failed to upload Excel.',
          severity: 'error',
        })
      } finally {
        setLoading1(false)
      }
    },
    [AOP_YEAR, PLANT_ID, dispatch, fetchFinalNorms, keycloak],
  )

  // grade handlers
  const handleGradeChange = useCallback(
    (gId, gDisplayName) => {
      setGradeId(gId)
      setGradeDisplayName(gDisplayName)
      fetchAllDataNormsSelection(gId)
    },
    [PLANT_ID, AOP_YEAR, selectedTab],
  )

  const onModeSelect = useCallback(
    (event) => {
      const selectedId = event.target.value
      const sel = grades.find((g) => g.gradeId === selectedId) || {
        displayName: selectedId,
      }
      handleGradeChange(selectedId, sel.displayName)
    },
    [grades, handleGradeChange],
  )

  const [summaryEdited, setSummaryEdited] = useState(false)

  // tabs
  // const handleTabChange = useCallback(
  //   (_, newValue) => {
  //     setModifiedCells({})
  //     setSelectedTab(newValue)
  //     fetchAllData(gradeId, newValue)
  //   },
  //   [gradeId, fetchAllData, AOP_YEAR, PLANT_ID],
  // )

  const tabSx = {
    border: '1px solid #ADD8E6',
    borderBottom: '1px solid #ADD8E6',
    fontSize: '0.75rem',
    padding: '9px',
    minHeight: '12px',
  }
  const tabLabels = [
    'Configuration',
    'Constants',
    'Criteria for Best Achieved',
    'Norms Selection',
    'Final monthly norms',
    // 'Report Manual Entry',
  ]

  const menuItemStyle = {
    fontSize: 14,
    fontWeight: 500,
    color: '#303030',
    fontFamily: "'Honeywell Sans Web', 'Inter', sans-serif",
    letterSpacing: '0px',
    verticalAlign: 'middle',
  }

  // UI render
  return (
    <div>
      <LoaderBackdrop open={!!loading1} />

      <Box sx={{ margin: 0, padding: 0 }}>
        <AopTabs
          tabIndex={selectedTab}
          setTabIndex={setSelectedTab}
          tabs={tabLabels}
        />
      </Box>

      {selectedTab === 0 && <CrackerConfiguration tabIndex={0} />}

      {/* Constant Tab */}
      {selectedTab === 1 && <CrakcerConstants />}

      {/* Criteria Tab */}
      {selectedTab === 2 && <CrakcerConstantsBestAchieved />}

      {/* Norms Selection Tab */}
      {selectedTab === 3 && (
        <>
          {/* EXTERNAL DROPDOWN */}
          <Box
            sx={{ display: 'flex', alignItems: 'center', gap: 2, mt: 2, mb: 2 }}
          >
            {!IS_CRACKER_C2 && (
              <TextField
                select
                value={gradeId ?? ''}
                onChange={onModeSelect}
                variant='outlined'
                size='small'
                sx={{
                  minWidth: 140,
                  '& .MuiOutlinedInput-root': {
                    height: '30px',
                    backgroundColor: 'rgba(255, 255, 255, 0.85)',
                    borderRadius: '7px',
                    fontSize: '14px',
                    fontWeight: 700,
                    fontFamily: "'Honeywell Sans Web', 'Inter', sans-serif",
                    '& fieldset': {
                      border: 'none',
                    },
                    '&:hover fieldset': {
                      border: 'none',
                    },
                    '&.Mui-focused fieldset': {
                      border: 'none',
                    },
                  },
                  '& .MuiSelect-select': {
                    display: 'flex',
                    alignItems: 'center',
                    padding: '2px 6px !important',
                  },
                }}
                InputProps={{
                  startAdornment: (
                    <Typography
                      variant='caption'
                      sx={{
                        mr: 0.5,
                        color: '#606060',
                        fontWeight: 500,
                        fontSize: '14px',
                        textTransform: 'uppercase',
                        letterSpacing: '0.4px',
                        lineHeight: 1,
                        fontFamily: "'Honeywell Sans Web', 'Inter', sans-serif",
                      }}
                    >
                      Mode:
                    </Typography>
                  ),
                }}
                SelectProps={{
                  MenuProps: {
                    disableScrollLock: true,
                  },
                }}
                MenuProps={{ disableScrollLock: true }}
              >
                <MenuItem value='' disabled sx={menuItemStyle}>
                  Select Mode
                </MenuItem>

                {grades.map((m) => (
                  <MenuItem
                    key={m.gradeId}
                    value={m.gradeId}
                    sx={menuItemStyle}
                  >
                    {m.displayName}
                  </MenuItem>
                ))}
              </TextField>
            )}

            <Typography component='div' className='grid-title'>
              <span style={{ color: 'orange', fontWeight: 'bold' }}>
                Orange
              </span>{' '}
              - Overridden&nbsp;&nbsp;
              {/* Only show the following if SITE_NAME is NOT 'vmd' */}
              {lowerSiteName !== 'vmd' &&
                lowerSiteName !== 'hmd' &&
                lowerSiteName !== 'c2' && (
                  <>
                    <span style={{ color: 'red', fontWeight: 'bold' }}>
                      Red
                    </span>{' '}
                    - Propane (1Z)&nbsp;&nbsp;
                    <span style={{ color: 'green', fontWeight: 'bold' }}>
                      Green
                    </span>{' '}
                    - Propane (2Z)&nbsp;&nbsp;
                    <span style={{ color: 'purple', fontWeight: 'bold' }}>
                      Purple
                    </span>{' '}
                    - Copied From Other Season
                  </>
                )}
            </Typography>
          </Box>

          {/* MODE TAB: render TOP grid first depending on Monthly vs non-Monthly */}
          {IS_CRACKER_C2 ? (
            <>
              {/* 1) Best Achieved (Min CC) */}
              <KendoDataTables
                modifiedCells={modifiedCells}
                setModifiedCells={setModifiedCells}
                columns={colDefsIndividual.filter(
                  (col) => col.field !== 'isChecked',
                )}
                setRows={setRows}
                rows={rows}
                grades={grades}
                paginationOptions={[100, 200, 300]}
                saveChanges={() => saveChangesUnified(true)}
                isCellEditable={isCellEditable}
                snackbarData={snackbarData}
                handleCalculate={handleCalculateUnified}
                snackbarOpen={snackbarOpen}
                apiRef={apiRef}
                setSnackbarOpen={setSnackbarOpen}
                setSnackbarData={setSnackbarData}
                remarkDialogOpen={remarkDialogOpen3}
                setRemarkDialogOpen={setRemarkDialogOpen3}
                currentRemark={currentRemark3}
                setCurrentRemark={setCurrentRemark3}
                currentRowId={currentRowId3}
                handleRemarkCellClick={handleRemarkCellClick3}
                permissions={mainPermissions}
                allRedCell={allRedCell}
                groupBy='Particulars'
                downloadExcelForConfiguration={downloadExcelForConfiguration}
                handleGradeChange={handleGradeChange}
                onGlobalCheckboxChange={handleGlobalCheckboxChange}
                plantID={PLANT_ID}
                gridName='main'
                allRedCell2={allRedCell2}
                showThreeColors={true}
              />

              {/* 2) Best Achieved (Individual) */}
              <KendoDataTables
                modifiedCells={modifiedCells}
                setModifiedCells={setModifiedCells}
                title='Normal Operations Norms'
                columns={colDefsIndividual}
                setRows={setRowsBestAchivedIndividual}
                rows={rowsBestAchivedIndividual}
                grades={grades}
                paginationOptions={[100, 200, 300]}
                saveChanges={() => saveChangesUnified(true)}
                isCellEditable={isCellEditable}
                snackbarData={snackbarData}
                handleCalculate={handleCalculateUnified}
                snackbarOpen={snackbarOpen}
                apiRef={apiRef}
                setSnackbarOpen={setSnackbarOpen}
                setSnackbarData={setSnackbarData}
                remarkDialogOpen={remarkDialogOpen1}
                setRemarkDialogOpen={setRemarkDialogOpen1}
                currentRemark={currentRemark1}
                setCurrentRemark={setCurrentRemark1}
                currentRowId={currentRowId1}
                handleRemarkCellClick={handleRemarkCellClick1}
                permissions={monthlyPermissions}
                groupBy='Particulars'
                downloadExcelForConfiguration={downloadExcelForConfiguration}
                handleGradeChange={handleGradeChange}
                onGlobalCheckboxChange={handleGlobalCheckboxChange}
                plantID={PLANT_ID}
                gridName='best'
                showCatChemUtilityCheckbox2={true}
                showThreeColors={true}
                allRedCell2={allRedCell2}
              />

              {/* 3) Expression (Norms) */}
              <KendoDataTables
                modifiedCells={modifiedCells}
                setModifiedCells={setModifiedCells}
                title='Normal Operations Norms'
                columns={colDefsExpressionCatChem}
                setRows={setRowsExpression}
                rows={rowsExpression}
                grades={grades}
                paginationOptions={[100, 200, 300]}
                saveChanges={saveChangesUnified}
                isCellEditable={isCellEditable}
                snackbarData={snackbarData}
                handleCalculate={handleCalculateUnified}
                snackbarOpen={snackbarOpen}
                apiRef={apiRef}
                setSnackbarOpen={setSnackbarOpen}
                setSnackbarData={setSnackbarData}
                remarkDialogOpen={remarkDialogOpen4}
                setRemarkDialogOpen={setRemarkDialogOpen4}
                currentRemark={currentRemark4}
                setCurrentRemark={setCurrentRemark4}
                currentRowId={currentRowId4}
                handleRemarkCellClick={handleRemarkCellClick4}
                permissions={expressionPermissions}
                groupBy='Particulars'
                downloadExcelForConfiguration={downloadExcelForConfiguration}
                handleGradeChange={handleGradeChange}
                plantID={PLANT_ID}
                onGlobalCheckboxChange={handleGlobalCheckboxChange}
                gridName='expression'
                showCatChemUtilityCheckbox={true}
                allRedCell2={allRedCell2}
                showThreeColors={true}
              />
            </>
          ) : gradeDisplayName === 'Monthly' ? (
            <>
              {/* Monthly is top when Monthly selected -> monthly gets save/calc */}
              <KendoDataTables
                modifiedCells={modifiedCells}
                setModifiedCells={setModifiedCells}
                title='Normal Operations Norms'
                columns={colDefsIndividual}
                setRows={setRowsBestAchivedIndividual}
                rows={rowsBestAchivedIndividual}
                grades={grades}
                paginationOptions={[100, 200, 300]}
                saveChanges={() => saveChangesUnified(true)}
                isCellEditable={isCellEditable}
                snackbarData={snackbarData}
                handleCalculate={handleCalculateUnified}
                snackbarOpen={snackbarOpen}
                apiRef={apiRef}
                setSnackbarOpen={setSnackbarOpen}
                setSnackbarData={setSnackbarData}
                remarkDialogOpen={remarkDialogOpen1}
                setRemarkDialogOpen={setRemarkDialogOpen1}
                currentRemark={currentRemark1}
                setCurrentRemark={setCurrentRemark1}
                currentRowId={currentRowId1}
                handleRemarkCellClick={handleRemarkCellClick1}
                permissions={monthlyPermissions}
                groupBy='Particulars'
                downloadExcelForConfiguration={downloadExcelForConfiguration}
                handleGradeChange={handleGradeChange}
                onGlobalCheckboxChange={handleGlobalCheckboxChange}
                plantID={PLANT_ID}
                gridName='best'
                showCatChemUtilityCheckbox2={true}
                showThreeColors={true}
                allRedCell2={allRedCell2}
              />

              {/* expression below */}
              {/* {lowerSiteName !== 'vmd' && ( */}
              <KendoDataTables
                modifiedCells={modifiedCells}
                setModifiedCells={setModifiedCells}
                title='Normal Operations Norms'
                columns={
                  gradeDisplayName === 'Monthly' ? colDefsFinalNorms1 : colDefs
                }
                setRows={setRowsExpression}
                rows={rowsExpression}
                grades={grades}
                paginationOptions={[100, 200, 300]}
                saveChanges={saveChangesUnified}
                isCellEditable={isCellEditable}
                snackbarData={snackbarData}
                handleCalculate={handleCalculateUnified}
                snackbarOpen={snackbarOpen}
                apiRef={apiRef}
                setSnackbarOpen={setSnackbarOpen}
                setSnackbarData={setSnackbarData}
                remarkDialogOpen={remarkDialogOpen2}
                setRemarkDialogOpen={setRemarkDialogOpen2}
                currentRemark={currentRemark2}
                setCurrentRemark={setCurrentRemark2}
                currentRowId={currentRowId2}
                handleRemarkCellClick={handleRemarkCellClick2}
                permissions={expressionPermissions}
                groupBy='Particulars'
                downloadExcelForConfiguration={downloadExcelForConfiguration}
                handleGradeChange={handleGradeChange}
                plantID={PLANT_ID}
                onGlobalCheckboxChange={handleGlobalCheckboxChange}
                gridName='expression'
                allRedCell2={allRedCell2}
                showThreeColors={true}
                showCatChemUtilityCheckbox2={true}
              />
              {/* )} */}
            </>
          ) : (
            <>
              {/* Non-monthly: Main is top -> main gets save/calc */}
              <KendoDataTables
                modifiedCells={modifiedCells}
                setModifiedCells={setModifiedCells}
                columns={colDefs}
                setRows={setRows}
                rows={rows}
                grades={grades}
                paginationOptions={[100, 200, 300]}
                saveChanges={saveChangesUnified}
                isCellEditable={isCellEditable}
                snackbarData={snackbarData}
                handleCalculate={handleCalculateUnified}
                snackbarOpen={snackbarOpen}
                apiRef={apiRef}
                setSnackbarOpen={setSnackbarOpen}
                setSnackbarData={setSnackbarData}
                remarkDialogOpen={remarkDialogOpen3}
                setRemarkDialogOpen={setRemarkDialogOpen3}
                currentRemark={currentRemark3}
                setCurrentRemark={setCurrentRemark3}
                currentRowId={currentRowId3}
                handleRemarkCellClick={handleRemarkCellClick3}
                permissions={mainPermissions}
                allRedCell={allRedCell}
                groupBy='Particulars'
                downloadExcelForConfiguration={downloadExcelForConfiguration}
                handleGradeChange={handleGradeChange}
                onGlobalCheckboxChange={handleGlobalCheckboxChange}
                plantID={PLANT_ID}
                gridName='main'
                allRedCell2={allRedCell2}
                showThreeColors={true}
              />

              {/* expression below */}
              {lowerSiteName !== 'vmd' && lowerSiteName !== 'hmd' && (
                <KendoDataTables
                  modifiedCells={modifiedCells}
                  setModifiedCells={setModifiedCells}
                  title='Normal Operations Norms'
                  columns={colDefsExpressionCatChem}
                  setRows={setRowsExpression}
                  rows={rowsExpression}
                  grades={grades}
                  paginationOptions={[100, 200, 300]}
                  saveChanges={saveChangesUnified}
                  isCellEditable={isCellEditable}
                  snackbarData={snackbarData}
                  handleCalculate={handleCalculateUnified}
                  snackbarOpen={snackbarOpen}
                  apiRef={apiRef}
                  setSnackbarOpen={setSnackbarOpen}
                  setSnackbarData={setSnackbarData}
                  remarkDialogOpen={remarkDialogOpen4}
                  setRemarkDialogOpen={setRemarkDialogOpen4}
                  currentRemark={currentRemark4}
                  setCurrentRemark={setCurrentRemark4}
                  currentRowId={currentRowId4}
                  handleRemarkCellClick={handleRemarkCellClick4}
                  permissions={expressionPermissions}
                  groupBy='Particulars'
                  downloadExcelForConfiguration={downloadExcelForConfiguration}
                  handleGradeChange={handleGradeChange}
                  plantID={PLANT_ID}
                  onGlobalCheckboxChange={handleGlobalCheckboxChange}
                  gridName='expression'
                  showCatChemUtilityCheckbox={true}
                  allRedCell2={allRedCell2}
                  showThreeColors={true}
                />
              )}
            </>
          )}
        </>
      )}

      {/* FINAL norms tab: final grid is top */}
      {selectedTab === 4 && (
        <>
          {/* Add color-coded legend for Final norms */}
          <Box
            sx={{ display: 'flex', alignItems: 'center', gap: 1, mt: 1, mb: 1 }}
          >
            <Typography component='div' className='grid-title'>
              <span style={{ color: 'red', fontWeight: 'bold' }}>Red</span> -
              Expression &nbsp;&nbsp;
              <span style={{ color: 'green', fontWeight: 'bold' }}>
                Green
              </span>{' '}
              - Best Achieved (MinCC)&nbsp;&nbsp;
              <span style={{ color: 'blue', fontWeight: 'bold' }}>Blue</span> -
              Best Achieved (Indiv)&nbsp;&nbsp;
              <span style={{ color: 'orange', fontWeight: 'bold' }}>
                Orange
              </span>{' '}
              - Overridden&nbsp;&nbsp;
            </Typography>
          </Box>
          <KendoDataTables
            modifiedCells={modifiedCellsFinalNorms}
            setModifiedCells={setModifiedCellsFinalNorms}
            columns={colDefsFinalNorms}
            setRows={setRowsBestFinalNorms}
            rows={rowsBestFinalNorms}
            paginationOptions={[100, 200, 300]}
            saveChanges={saveChangesUnified}
            isCellEditable={isCellEditable}
            snackbarData={snackbarData}
            handleCalculate={handleCalculateUnified}
            snackbarOpen={snackbarOpen}
            apiRef={apiRef}
            setSnackbarOpen={setSnackbarOpen}
            setSnackbarData={setSnackbarData}
            remarkDialogOpen={remarkDialogOpenFinalNorms}
            setRemarkDialogOpen={setRemarkDialogOpenFinalNorms}
            currentRemark={currentRemarkFinalNorms}
            setCurrentRemark={setCurrentRemarkFinalNorms}
            currentRowId={currentRowIdFinalNorms}
            handleRemarkCellClick={handleRemarkCellClickFinalNorms}
            permissions={finalPermissions}
            groupBy='Particulars'
            plantID={PLANT_ID}
            allRedCell2={allRedCellFinalNorms}
            showThreeColors={true}
            downloadExcelForConfiguration={downloadFinalNormsExcel}
            handleExcelUpload={handleFinalNormsExcelUpload}
          />
        </>
      )}

      {/* Report Mannual Entry Tab */}
      {/* {selectedTab === 5 && <CrackerReportMannualEntry tabIndex={5} />} */}
    </div>
  )
}

export default NormalOpNormsScreenCracker
