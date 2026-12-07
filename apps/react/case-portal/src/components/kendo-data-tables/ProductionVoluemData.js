import React, { useEffect, useMemo, useState } from 'react'
import { useSession } from 'SessionStoreContext'
import { useGridApiRef } from '@mui/x-data-grid'
import { generateHeaderNames } from 'components/Utilities/generateHeaders'
import { useSelector } from 'react-redux'
import getEnhancedProductionColDefs from '../data-tables/CommonHeader/Kendo_ProductionVolumeHeader'

import Backdrop from '@mui/material/Backdrop'
import CircularProgress from '@mui/material/CircularProgress'
import { useDispatch } from 'react-redux'
import { setIsBlocked } from 'store/reducers/dataGridStore'
import { Typography, Box } from '../../../node_modules/@mui/material/index'
// import { usePermissions } from 'hooks/usePermissions'
import KendoDataTables from './index'
import { validateFields } from 'utils/validationUtils'
import { ProductionVolumeDataApiService } from 'services/production-volume-data-api-service'
import { DataService } from 'services/DataService'
import {
  getColDefsDesignCapacity,
  getColDefsDesignCapacityPEPP,
  getColDefsDesignCapacityPTA,
  getColDefsDesignCapacityPTADMD,
  getColDefsDesignCapacityPVC,
  getColDefsMaxAchievedCapacity,
  getColDefsMaxAchievedCapacityPEPP,
  getColDefsMaxAchievedCapacityPTA,
  getColDefsMaxAchievedCapacityPTAPMDPIA,
  getColDefsNonEditable,
  getColDefsPercentageSummary,
  getColDefsPercentageSummaryPEPP,
} from './Utilities-Kendo/productionTargetColDefs'
import ProductionTarget from './ProductionTarget'
import AromaticsProductionGrids from './AromaticsProductionGrids'
import ValueFormatterProduction from 'utils/ValueFormatterProduction'
import { getRoleName } from 'services/role-service'
import AopTabs from 'components/AopTabs'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import PercentageDeviations from './percentageDeviations'

const ProductionvolumeData = ({
  isBusinessDemand,
  permissions,
  setSelectedLineData,
}) => {
  // State for tabs and line details
  const [tabIndex, setTabIndex] = useState(0)
  const [tabs, setTabs] = useState([])
  const [lineDetails, setLineDetails] = useState([])
  // const { isReadOnly, isWriteOnly, isReadWrite, isFullAccess, isApproveOnly } =
  //   usePermissions()

  const [editResetKey, setEditResetKey] = useState(0)

  const [modifiedCells, setModifiedCells] = React.useState({})
  const [enableSaveAddBtn, setEnableSaveAddBtn] = useState(false)
  const [modifiedCellsDesignCapacity, setModifiedCellsDesignCapacity] =
    React.useState({})
  const [enableSaveAddBtnDesignCapacity, setEnableSaveAddBtnDesignCapacity] =
    useState(false)
  const [modifiedCellsMaxCapacity, setModifiedCellsMaxCapacity] =
    React.useState({})
  const [enableSaveAddBtnMaxCapacity, setEnableSaveAddBtnMaxCapacity] =
    useState(false)
  const [_plantID, set_PlantID] = useState('')

  const keycloak = useSession()

  const [calculationObject, setCalculationObject] = useState([])

  const apiRef = useGridApiRef()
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

  const IS_OLD_YEAR = oldYear?.oldYear
  const isOldYear = false

  const { isReleased } = dataGridStore
  const IS_RELEASED = isReleased
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, IS_RELEASED)

  const PLANT_ID = plantObject?.id
  const VERTICAL_ID = verticalObject?.id
  const SITE_ID = siteObject?.id
  const AOP_YEAR = year?.selectedYear

  const PLANT_NAME = plantObject?.name?.toLowerCase()

  const VERTICAL_NAME = verticalObject?.name?.toLowerCase()

  const PLANT_NAME_NO_CASE = plantObject?.name
  const SITE_NAME_NO_CASE = siteObject?.name
  const VERTICAL_NAME_NO_CASE = verticalObject?.name
  const EXCEL_EXPORT_TITLE = `${VERTICAL_NAME_NO_CASE}_${SITE_NAME_NO_CASE}_${PLANT_NAME_NO_CASE}`

  const IS_PE_PP =
    verticalObject?.name?.toLowerCase() == 'pe' ||
    verticalObject?.name?.toLowerCase() == 'pp'

  const IS_PTA = verticalObject?.name?.toLowerCase() == 'pta'
  const IS_PTA_DMD = IS_PTA && siteObject?.name?.toLowerCase() == 'dmd'
  const IS_CHEMICAL = verticalObject?.name?.toLowerCase() == 'chemical'
  const IS_VCM = verticalObject?.name?.toLowerCase() == 'vcm'
  const SITE_NAME = siteObject?.name?.toLowerCase()
  const IS_PET = verticalObject?.name?.toLowerCase() == 'pet'
  const IS_PVC = verticalObject?.name?.toLowerCase() == 'pvc'
  const IS_PVC_VMD =
    verticalObject?.name?.toLowerCase() == 'pvc' &&
    siteObject?.name?.toLowerCase() == 'vmd'
  const IS_VCM_VMD = IS_VCM && SITE_NAME === 'vmd'
  const IS_VCM_DMD_VCM = IS_VCM && SITE_NAME == 'dmd' && PLANT_NAME == 'vcm'
  const IS_AROMATICS_DTA = VERTICAL_NAME === 'aromatics' && SITE_NAME === 'dta'
  const IS_AROMATICS_HMD = VERTICAL_NAME === 'aromatics' && SITE_NAME === 'hmd'
  const IS_AROMATICS_PMD = VERTICAL_NAME === 'aromatics' && SITE_NAME === 'pmd'
  const IS_ELASTOMER_JMD = VERTICAL_NAME === 'elastomer' && SITE_NAME === 'jmd'
  // Check if it's PP VERTICAL | DTA SITE
  const IS_PP_DTA = VERTICAL_NAME === 'pp' && SITE_NAME === 'dta'
  const IS_PP_SEZ = VERTICAL_NAME === 'pp' && SITE_NAME === 'sez'
  const IS_PVC_DMD = VERTICAL_NAME === 'pvc' && SITE_NAME === 'dmd'
  const IS_PVC_HMD = VERTICAL_NAME === 'pvc' && SITE_NAME === 'hmd'
  const IS_PP_HMD = VERTICAL_NAME === 'pp' && SITE_NAME === 'hmd'
  const IS_PTA_HMD = VERTICAL_NAME === 'pta' && SITE_NAME === 'hmd'
  const IS_CRACKER_VMD = VERTICAL_NAME === 'cracker' && SITE_NAME === 'vmd'
  const IS_AROMATICS_SEZ_PX4 =
    VERTICAL_NAME === 'aromatics' && SITE_NAME === 'sez' && PLANT_NAME === 'px4'
  const IS_CRACKER_HMD = VERTICAL_NAME === 'cracker' && SITE_NAME === 'hmd'
  const IS_CRACKER_C2 = VERTICAL_NAME === 'cracker' && SITE_NAME === 'c2'
  const IS_CRACKER_DMD = VERTICAL_NAME === 'cracker' && SITE_NAME === 'dmd'
  const IS_VCM_DMD_EDC = IS_VCM && SITE_NAME === 'dmd' && PLANT_NAME === 'edc'
  const IS_PTA_PMD_PIA =
    VERTICAL_NAME === 'pta' && SITE_NAME === 'pmd' && PLANT_NAME === 'pia'
  const headerMap = generateHeaderNames(AOP_YEAR)
  const [rows, setRows] = useState()
  const [rowsPercentageSummary, setRowsPercentageSummary] = useState()
  const [rowsFormattedAndNonEditable, setRowsFormattedAndNonEditable] =
    useState()

  const valueFormat_ = ValueFormatterProduction()

  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const [unitDesignCapacity, setUnitDesignCapacity] = useState('TPH')
  const [unitMaxCapacity, setUnitMaxCapacity] = useState('TPH')
  const [selectedUnit, setSelectedUnit] = useState('TPH')
  const [loading, setLoading] = useState(false)

  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [remarkDialogOpenDesignCapacity, setRemarkDialogOpenDesignCapacity] =
    useState(false)
  const [remarkDialogOpenMaxCapacity, setRemarkDialogOpenMaxCapacity] =
    useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRemarkDesignCapacity, setCurrentRemarkDesignCapacity] =
    useState('')
  const [currentRemarkMaxCapacity, setCurrentRemarkMaxCapacity] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)
  const [currentRowIdDesignCapacity, setCurrentRowIdDesignCapacity] =
    useState(null)
  const [currentRowIdMaxCapacity, setCurrentRowIdMaxCapacity] = useState(null)
  const [startDate, setStartDate] = useState(null)
  const [endDate, setEndDate] = useState(null)
  const dispatch = useDispatch()
  const [rowsDesignCapacity, setRowsDesignCapacity] = useState([])
  const [rowsMaxCapacity, setRowsMaxCapacity] = useState([])
  const [mcuMaxCapValues, setMcuMaxCapValues] = useState(null)
  const [configurationExecutionDetails, setConfigurationExecutionDetails] =
    useState(null)
  const textNote = IS_PVC_HMD
    ? 'K6711 MCU LISTED IN THE PAGE REPRESENT GRADE-MIX MCU FOR LINE1 and LINE2 COMBINED.'
    : ''
  const textNoteWhileSaving = IS_PP_SEZ ? 'Update MCU for All Line' : ''
  const handleRemarkCellClick = (row) => {
    if (READ_ONLY) return
    setCurrentRemark(row.remarks || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }
  const handleRemarkCellClickDesignCapacity = (row) => {
    if (READ_ONLY) return
    setCurrentRemarkDesignCapacity(row.remarks || '')
    setCurrentRowIdDesignCapacity(row.id)
    setRemarkDialogOpenDesignCapacity(true)
  }
  const handleRemarkCellClickMaxCapacity = (row) => {
    if (READ_ONLY) return
    setCurrentRemarkMaxCapacity(row.remarks || '')
    setCurrentRowIdMaxCapacity(row.id)
    setRemarkDialogOpenMaxCapacity(true)
  }

  const findAvg = (value, row) => {
    const months = [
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

    const values = months.map((month) => row[month] || 0)
    const sum = values.reduce((acc, val) => acc + val, 0)
    const avg = sum / values.length

    return avg === '0.00' ? null : avg
  }

  const editAOPMCCalculatedData = async (newRows) => {
    setLoading(true)
    try {
      const isTPH = selectedUnit == 'TPD'

      const aopmccCalculatedData = newRows.map((row) => ({
        april: isTPH && row.april ? row.april / 24 : row.april || null,
        may: isTPH && row.may ? row.may / 24 : row.may || null,
        june: isTPH && row.june ? row.june / 24 : row.june || null,
        july: isTPH && row.july ? row.july / 24 : row.july || null,
        august: isTPH && row.august ? row.august / 24 : row.august || null,
        september:
          isTPH && row.september ? row.september / 24 : row.september || null,
        october: isTPH && row.october ? row.october / 24 : row.october || null,
        november:
          isTPH && row.november ? row.november / 24 : row.november || null,
        december:
          isTPH && row.december ? row.december / 24 : row.december || null,
        january: isTPH && row.january ? row.january / 24 : row.january || null,
        february:
          isTPH && row.february ? row.february / 24 : row.february || null,
        march: isTPH && row.march ? row.march / 24 : row.march || null,

        financialYear: AOP_YEAR,
        plantFKId: PLANT_ID,
        siteFKId: SITE_ID,
        materialFKId: row.normParametersFKId,
        verticalFKId: VERTICAL_ID,
        id: row.idFromApi || null,
        avgTPH: findAvg('1', row) || null,
        remark: row.remarks,
        remarks: row.remarks,
      }))
      const aopmccCalculatedDataPPHMDDTA = newRows.map((row) => ({
        april: isTPH && row.april ? row.april / 24 : row.april || null,
        may: isTPH && row.april ? row.april / 24 : row.april || null,
        june: isTPH && row.april ? row.april / 24 : row.april || null,
        july: isTPH && row.april ? row.april / 24 : row.april || null,
        august: isTPH && row.april ? row.april / 24 : row.april || null,
        september: isTPH && row.april ? row.april / 24 : row.april || null,
        october: isTPH && row.april ? row.april / 24 : row.april || null,
        november: isTPH && row.april ? row.april / 24 : row.april || null,
        december: isTPH && row.april ? row.april / 24 : row.april || null,
        january: isTPH && row.april ? row.april / 24 : row.april || null,
        february: isTPH && row.april ? row.april / 24 : row.april || null,
        march: isTPH && row.april ? row.april / 24 : row.april || null,

        financialYear: AOP_YEAR,
        plantFKId: PLANT_ID,
        siteFKId: SITE_ID,
        materialFKId: row.normParametersFKId,
        verticalFKId: VERTICAL_ID,
        id: row.idFromApi || null,
        avgTPH: findAvg('1', row) || null,
        remark: row.remarks,
        remarks: row.remarks,
      }))
      const Payload =
        IS_PP_DTA || IS_PP_HMD
          ? aopmccCalculatedDataPPHMDDTA
          : aopmccCalculatedData

      const response =
        await ProductionVolumeDataApiService.editAOPMCCalculatedData(
          Payload,
          PLANT_ID,
          AOP_YEAR,
          keycloak,
        )

      if (response) {
        dispatch(setIsBlocked(false))
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Saved Successfully!',
          severity: 'success',
        })
        setModifiedCells({})
        // setEdit({})

        const responseForNorms =
          await DataService.calculateNormsHistorianValues(
            PLANT_ID,
            AOP_YEAR,
            startDate,
            endDate,
            keycloak,
          )

        setLoading(false)
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Please fill all fields, try again!',
          severity: 'error',
        })
        setLoading(false)
      }
      fetchData()
      return response
    } catch (error) {
      console.error('Error saving Data:', error)
    } finally {
      // fetchData()
      setLoading(false)
    }
  }

  const editDesignCapacityData = async (newRows) => {
    setLoading(true)
    try {
      const isTPH = unitDesignCapacity === 'TPD'

      const months = [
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

      const designCapacityData = newRows.map((row) => {
        const mapped = { id: row.idFromApi || null }
        months.forEach((month) => {
          mapped[month] =
            isTPH && row[month] ? row[month] / 24 : row[month] || null
        })
        mapped.remarks = row.remarks || row.remark || ''
        mapped.materialFKId = row.normParametersFKId || row.materialFKId || null
        mapped.productName = row.productName || row.materialDisplayName || null
        return mapped
      })

      const response =
        await ProductionVolumeDataApiService.editDesignCapacityData(
          designCapacityData,
          PLANT_ID,
          AOP_YEAR,
          keycloak,
        )

      if (response && response.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Saved Successfully!',
          severity: 'success',
        })
        setModifiedCellsDesignCapacity({})
        setEnableSaveAddBtnDesignCapacity(false)
        fetchDesignCapacityData(unitDesignCapacity)
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Please fill all fields, try again!',
          severity: 'error',
        })
      }
      setLoading(false)
      return response
    } catch (error) {
      console.error('Error saving Design Capacity:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error saving Design Capacity!',
        severity: 'error',
      })
      setLoading(false)
    }
  }
  const saveChangesDesignCapacity = React.useCallback(async () => {
    try {
      const data = Object.values(modifiedCellsDesignCapacity)

      if (data.length === 0) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'No Records to Save!',
          severity: 'info',
        })
        return
      }

      const requiredFields = ['remarks']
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

      editDesignCapacityData(data)
      setEnableSaveAddBtnDesignCapacity(false)
    } catch (error) {
      console.log('Facing issue at saving data', error)
    }
  }, [modifiedCellsDesignCapacity, unitDesignCapacity])

  const editMaxCapacityData = async (newRows) => {
    setLoading(true)
    try {
      const isTPH = unitMaxCapacity === 'TPD'

      const months = [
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

      const maxCapacityData = newRows.map((row) => {
        const mapped = { id: row.idFromApi || null }
        months.forEach((month) => {
          mapped[month] =
            isTPH && row[month] ? row[month] / 24 : row[month] || null
        })
        mapped.remarks = row.remarks || row.remark || ''
        mapped.materialFKId = row.normParametersFKId || row.materialFKId || null
        mapped.productName = row.productName || row.materialDisplayName || null
        return mapped
      })

      const response =
        await ProductionVolumeDataApiService.editMaxAchievedCapacityData(
          maxCapacityData,
          PLANT_ID,
          AOP_YEAR,
          keycloak,
        )

      if (response && (response.code === 200 || response.status === 200)) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Saved Successfully!',
          severity: 'success',
        })
        setModifiedCellsMaxCapacity({})
        setEnableSaveAddBtnMaxCapacity(false)
        fetchMaxCapacityData(unitMaxCapacity)
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Please fill all fields, try again!',
          severity: 'error',
        })
      }
      setLoading(false)
      return response
    } catch (error) {
      console.error('Error saving Max Achieved Capacity:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error saving Max Achieved Capacity!',
        severity: 'error',
      })
      setLoading(false)
    }
  }

  const saveChangesMaxCapacity = React.useCallback(async () => {
    try {
      const data = Object.values(modifiedCellsMaxCapacity)

      if (data.length === 0) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'No Records to Save!',
          severity: 'info',
        })
        return
      }
      const requiredFields = ['remarks']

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
      editMaxCapacityData(data)
      setEnableSaveAddBtnMaxCapacity(false)
    } catch (error) {
      console.log('Facing issue at saving data', error)
    }
  }, [modifiedCellsMaxCapacity, unitMaxCapacity, IS_PTA_PMD_PIA])

  //
  const saveChanges = React.useCallback(async () => {
    try {
      var data = Object.values(modifiedCells)
      if (data.length == 0) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'No Records to Save!',
          severity: 'info',
        })
        return
      }

      const months = [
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
      const isPPDTAorHMD = IS_PP_DTA || IS_PP_HMD
      const invalidRows = data.filter((row) => {
        if (!row.normParametersFKId || !row.normParametersFKId.trim()) {
          return true
        }

        if (isPPDTAorHMD || IS_PTA_PMD_PIA) {
          // Only "april" is required
          const value = row['april']
          if (
            value === 0 ||
            value === null ||
            (typeof value === 'string' && !value.toString().trim())
          ) {
            return true
          }
        } else if (IS_AROMATICS_SEZ_PX4) {
          // At least one month value is required
          const hasAnyMonthValue = months.some((month) => {
            const value = row[month]
            return !(
              value === 0 ||
              value === null ||
              value === undefined ||
              (typeof value === 'string' && !value.toString().trim())
            )
          })
          if (!hasAnyMonthValue) {
            return true
          }
        } else {
          // All months required
          for (const month of months) {
            const value = row[month]
            if (
              value === 0 ||
              value === null ||
              (typeof value === 'string' && !value.toString().trim())
            ) {
              return true
            }
          }
        }

        const remarkValue = row.remark || row.remarks
        const originalRemarkValue =
          row.originalRemark || row.originalRemarks || ''

        if (
          !remarkValue ||
          (typeof remarkValue === 'string' && !remarkValue.trim()) ||
          remarkValue.trim() === originalRemarkValue.trim()
        ) {
          return true
        }

        return false
      })

      if (invalidRows.length > 0) {
        setSnackbarData({
          message:
            isPPDTAorHMD || IS_PTA_PMD_PIA
              ? 'Please fill April and Remark in edited row!'
              : IS_AROMATICS_SEZ_PX4
                ? 'update the Remark in edited row!'
                : 'Please fill all fields in edited row and update the Remark!',
          severity: 'error',
        })
        setSnackbarOpen(true)
        return
      } else {
        editAOPMCCalculatedData(data)
      }
      setEnableSaveAddBtn(false)
    } catch (error) {
      console.log('Facing issue at saving data', error)
    }
  }, [modifiedCells, selectedUnit])

  useEffect(() => {
    const fetchMcuMaxCapValues = async () => {
      if (!PLANT_ID || !AOP_YEAR) return
      try {
        const response =
          await ProductionVolumeDataApiService.getMcuMaxCapvalues(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )
        if (response?.code === 200) {
          setMcuMaxCapValues(response.data)
        } else {
          setMcuMaxCapValues(null)
        }
      } catch (error) {
        console.error('Error fetching MCU Max Cap values:', error)
        setMcuMaxCapValues(null)
      }
    }

    fetchMcuMaxCapValues()
  }, [PLANT_ID, AOP_YEAR, keycloak])

  const fetchData = async (unit = selectedUnit) => {
    if (!PLANT_ID || !SITE_ID || !VERTICAL_ID || !AOP_YEAR) return

    setModifiedCellsDesignCapacity({})
    setEnableSaveAddBtnDesignCapacity({})
    setModifiedCells({})
    // setEdit({})
    // Get the selected line ID based on the current tab
    const selectedLine = lineDetails[tabIndex]
    const lineId = selectedLine?.id
    try {
      setLoading(true)
      let response = ''
      let responsesForAllLines = []
      if (IS_PP_SEZ && isBusinessDemand) {
        const promises = lineDetails.map((line) =>
          ProductionVolumeDataApiService.getAOPMCCalculatedDataLineWise(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
            line.id,
          ),
        )
        responsesForAllLines = await Promise.all(promises)
        response = responsesForAllLines[tabIndex]
      } else if (
        IS_PP_DTA ||
        IS_PP_SEZ ||
        IS_PVC_DMD ||
        IS_PP_HMD ||
        IS_PVC_HMD
      ) {
        response =
          await ProductionVolumeDataApiService.getAOPMCCalculatedDataLineWise(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
            lineId,
          )
      } else {
        response = await ProductionVolumeDataApiService.getAOPMCCalculatedData(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      }
      if (response?.code != 200) {
        setRows([])
        setLoading(false)
        return
      }
      setCalculationObject(response?.data?.aopCalculation)
      const isPPDTAorHMD = IS_PP_DTA || IS_PP_HMD

      const MONTH_FIELDS = [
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

      var formattedData = response?.data?.aopMCCalculatedDataDTOList.map(
        (item, index) => {
          const isTPH = selectedUnit == 'TPD'

          // Compute boldCells for IS_PP_SEZ by comparing across all lines
          const boldCells = []
          if (IS_PP_SEZ && responsesForAllLines.length > 0) {
            const currentMaterialId = item?.materialFKId
            MONTH_FIELDS.forEach((month) => {
              const values = responsesForAllLines.map((res) => {
                const list = res?.data?.aopMCCalculatedDataDTOList || []
                const matchedItem = Array.isArray(list)
                  ? list.find((r) => r?.materialFKId === currentMaterialId)
                  : null
                return matchedItem != null ? matchedItem[month] : null
              })
              const firstNonNull = values.find(
                (v) => v !== null && v !== undefined,
              )
              const hasDifference = values.some((val) => {
                if (val === null || val === undefined) return false
                if (val === firstNonNull) return false
                const v1 = Number(val)
                const v2 = Number(firstNonNull)
                if (!isNaN(v1) && !isNaN(v2)) {
                  return Math.abs(v1 - v2) > 0.0001
                }
                return val !== firstNonNull
              })
              if (hasDifference) boldCells.push(month)
            })
          }

          return {
            ...item,
            idFromApi: item?.id || null,
            normParametersFKId: item?.materialFKId.toLowerCase(),
            remarks: item?.remarks?.trim() || null,
            originalRemark: item?.remarks?.trim() || null,
            boldCells,

            id: index,

            ...(isTPH && {
              april: item.april ? item.april * 24 : item.april || null,
              may: item.may ? item.may * 24 : item.may || null,
              june: item.june ? item.june * 24 : item.june || null,
              july: item.july ? item.july * 24 : item.july || null,
              august: item.august ? item.august * 24 : item.august || null,
              september: item.september
                ? item.september * 24
                : item.september || null,
              october: item.october ? item.october * 24 : item.october || null,
              november: item.november
                ? item.november * 24
                : item.november || null,
              december: item.december
                ? item.december * 24
                : item.december || null,
              january: item.january ? item.january * 24 : item.january || null,
              february: item.february
                ? item.february * 24
                : item.february || null,
              march: item.march ? item.march * 24 : item.march || null,
              isEditable: IS_VCM_DMD_EDC ? false : item.isEditable ?? true,
            }),
          }
        },
      )

      const formulatedData = normalizeAllRows(formattedData)

      const nonEditableRows = formulatedData.map((item) => ({
        ...item,
        isEditable: false,
      }))
      var formattedDataNONEDITABLE = formattedData.map((item) => ({
        ...item,
        isEditable: false,
      }))

      formattedData = formattedData.map((item) => ({
        ...item,
        remarks: item.remarks ? item.remarks.trim() : '',
      }))
      // For AROMATICS_HMD/PMD, percentage summary is based on MAX_ACHIEVED_CAPACITY (set in fetchMaxCapacityData)
      if (!IS_AROMATICS_HMD && !IS_AROMATICS_PMD) {
        setRowsPercentageSummary(nonEditableRows)
      }
      setRows(formattedData)
      setRowsFormattedAndNonEditable(formattedDataNONEDITABLE)
      setLoading(false)
    } catch (error) {
      console.error('Error fetching data:', error)
      setLoading(false)
    }
  }

  function formatDate(date) {
    if (!date) return ''
    const year = date?.getFullYear()
    const month = String(date.getMonth() + 1).padStart(2, '0')
    const day = String(date.getDate()).padStart(2, '0')
    return `${year}-${month}-${day}`
  }

  const fetchConfiguration = async () => {
    if (!PLANT_ID || !AOP_YEAR) return
    try {
      setLoading(true)
      const configData = await DataService.getConfigurationExecutionDetails(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      if (configData?.code !== 200) return

      const StartDate = configData.data.find(
        (d) => d.Name === 'StartDate',
      )?.AttributeValue
      const EndDate = configData.data.find(
        (d) => d.Name === 'EndDate',
      )?.AttributeValue

      if (!StartDate || !EndDate) {
        const today = new Date()
        const endDate = new Date(today.getFullYear(), today.getMonth(), 0)
        const startDate = new Date(today.getFullYear() - 5, today.getMonth(), 1)

        setStartDate(formatDate(startDate))
        setEndDate(formatDate(endDate))
      } else {
        setConfigurationExecutionDetails(configData.data)
        setStartDate(StartDate)
        setEndDate(EndDate)
      }
      setLoading(false)
    } catch (error) {
      console.error('Error fetching data:', error)
      setLoading(false)
    }
  }

  function normalizeAllRows(grid, maxCapacityGrid) {
    const monthKeys = [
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

    return grid?.map((row, index) => {
      // Shallow-clone the entire row (carries over id, remarks, all FKs, etc.)
      const newRow = { ...row }

      if (maxCapacityGrid) {
        // Match row to corresponding max capacity row by materialFKId, normParametersFKId, or productName
        const matchedMaxRow =
          maxCapacityGrid?.find(
            (maxRow) =>
              (maxRow.materialFKId &&
                row.materialFKId &&
                maxRow.materialFKId.toLowerCase() ===
                  row.materialFKId.toLowerCase()) ||
              (maxRow.normParametersFKId &&
                row.normParametersFKId &&
                maxRow.normParametersFKId.toLowerCase() ===
                  row.normParametersFKId.toLowerCase()) ||
              (maxRow.productName &&
                row.productName &&
                maxRow.productName === row.productName),
          ) || maxCapacityGrid?.[index]

        monthKeys.forEach((key) => {
          const orig = Number(row[key] || 0)
          let pct = 0
          if (matchedMaxRow) {
            const maxVal = Number(matchedMaxRow[key] || 0)
            pct = maxVal ? (orig / maxVal) * 100 : 0
          } else {
            // fallback to self-normalization if no match
            const vals = monthKeys?.map((k) => Number(row[k]))
            const selfMax = Math.max(...vals)
            pct = selfMax ? (orig / selfMax) * 100 : 0
          }
          newRow[key] = Number(pct.toFixed(2))
        })
      } else {
        // Self-normalization: compare each month against this row's max month value
        const vals = monthKeys?.map((k) => Number(row[k]))
        const maxVal = Math.max(...vals)

        monthKeys.forEach((key) => {
          const orig = Number(row[key] || 0)
          const pct = maxVal ? (orig / maxVal) * 100 : 0
          newRow[key] = Number(pct)
        })
      }

      return newRow
    })
  }

  const valueFormat = IS_VCM ? '{0:0.000}' : valueFormat_

  const colDefs_percentage_summary = IS_PE_PP
    ? getColDefsPercentageSummaryPEPP(headerMap, valueFormat)
    : getColDefsPercentageSummary(headerMap, valueFormat)

  const colDefs_design_capacity =
    IS_PE_PP || IS_PET || IS_PVC_VMD
      ? getColDefsDesignCapacityPEPP(headerMap, valueFormat)
      : IS_PTA_DMD
        ? getColDefsDesignCapacityPTADMD(headerMap, valueFormat)
        : IS_PTA || IS_CHEMICAL
          ? getColDefsDesignCapacityPTA(headerMap, valueFormat)
          : IS_PVC
            ? getColDefsDesignCapacityPVC(headerMap, valueFormat)
            : getColDefsDesignCapacity(headerMap, valueFormat)

  const colDefs_max_achieved_capacity =
    IS_PE_PP || IS_PET || IS_PVC_VMD
      ? getColDefsMaxAchievedCapacityPEPP(headerMap, valueFormat)
      : IS_PTA_PMD_PIA
        ? getColDefsMaxAchievedCapacityPTAPMDPIA(headerMap, valueFormat)
        : IS_PTA || IS_CHEMICAL
          ? getColDefsMaxAchievedCapacityPTA(headerMap, valueFormat)
          : getColDefsMaxAchievedCapacity(headerMap, valueFormat)

  const colDefs_non_editable = getColDefsNonEditable(headerMap, valueFormat)

  useEffect(() => {
    setModifiedCellsDesignCapacity({})
    setEnableSaveAddBtnDesignCapacity(false)
    setModifiedCellsMaxCapacity({})
    setEnableSaveAddBtnMaxCapacity(false)
    setModifiedCells({})

    fetchData()

    fetchConfiguration()
  }, [oldYear, yearChanged, keycloak, selectedUnit, PLANT_ID, tabIndex])

  useEffect(() => {
    if (isBusinessDemand) {
      const selectedLine = lineDetails[tabIndex]
      setSelectedLineData(selectedLine)
    }
  }, [lineDetails, tabIndex])

  // Fetch line details when component mounts or plantID/year changes
  const fetchLineDetails = async () => {
    if (!PLANT_ID || !AOP_YEAR) return

    try {
      const response = await DataService.getLineDetails(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )

      if (response?.code != 200) {
        setTabs([])
        return
      }
      if (response && Array.isArray(response?.data)) {
        setLineDetails(response.data)
        // Update tabs based on the response
        const lineTabs = response?.data.map((line) => line.displayName)
        setTabs(lineTabs)
      }
    } catch (err) {
      console.error('Error fetching line details:', err)
      // Fallback to default tabs if API fails
      setTabs([])
    }
  }

  useEffect(() => {
    if (IS_PP_DTA || IS_PP_SEZ || IS_PVC_DMD || IS_PP_HMD || IS_PVC_HMD) {
      fetchLineDetails()
    }
  }, [
    PLANT_ID,
    keycloak,
    yearChanged,
    IS_PP_DTA,
    IS_PP_SEZ,
    IS_PVC_DMD,
    IS_PVC_HMD,
  ])

  // Call fetchData when lineDetails is updated and has at least one item
  useEffect(() => {
    if (
      (IS_PP_DTA ||
        IS_PP_SEZ ||
        IS_PVC_DMD ||
        IS_PP_HMD ||
        IS_PVC_HMD ||
        IS_PVC_HMD) &&
      lineDetails.length > 0 &&
      lineDetails[tabIndex]
    ) {
      fetchData()
      fetchDesignCapacityData()
      fetchMaxCapacityData()
    }
  }, [lineDetails, tabIndex, IS_PP_DTA, IS_PP_SEZ, IS_PVC_DMD, IS_PVC_HMD])

  const colDefs_editable = getEnhancedProductionColDefs({
    headerMap,
    valueFormat,
  })

  const handleUnitChangeDesignCapacity = (unit) => {
    setUnitDesignCapacity(unit)
  }

  const handleUnitChangeMaxCapacity = (unit) => {
    setUnitMaxCapacity(unit)
    setUnitDesignCapacity(unit)
    setSelectedUnit(unit)
  }

  const handleUnitChangeMain = (unit) => {
    setSelectedUnit(unit)
  }

  const handleCalculate = () => {
    if (VERTICAL_NAME == 'meg' || VERTICAL_NAME == 'elastomer') {
      handleCalculateMeg()
    } else if (VERTICAL_NAME == 'aromatics' && SITE_NAME == 'sez') {
      handleCalculateSez()
    } else {
      // handleCalculatePe()
    }
  }

  const fetchDesignCapacityData = async (unit = unitDesignCapacity) => {
    if (!PLANT_ID || !SITE_ID || !VERTICAL_ID || !AOP_YEAR) return

    setLoading(true)
    const selectedLine = lineDetails[tabIndex]
    const lineId = selectedLine?.id
    try {
      let response = ''
      if (IS_PP_DTA || IS_PP_SEZ || IS_PVC_DMD || IS_PP_HMD || IS_PVC_HMD) {
        response =
          await ProductionVolumeDataApiService.getDesignCapacityDataLineWise(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
            lineId,
          )
      } else {
        response = await ProductionVolumeDataApiService.getDesignCapacityData(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      }
      let data = response?.data?.aopMCCalculatedDataDTOList
      if (data && !Array.isArray(data)) {
        data = [data]
      }
      if (response?.code === 200 && data) {
        const isTPD = unit === 'TPD'
        const formatted = data.map((item, index) => ({
          ...item,
          id: index + 1,
          idFromApi: item?.id || null,
          productName: item?.materialDisplayName,
          remarks: item?.remarks?.trim() || null,
          originalRemark: item?.remarks?.trim() || null,
          remark: item.remarks?.trim() || '',
          isEditable:
            item.isEditable ??
            !(
              IS_PE_PP ||
              IS_PET ||
              (IS_VCM && !IS_VCM_VMD) ||
              IS_PTA_DMD ||
              IS_PVC_VMD ||
              IS_PVC
            ),

          april:
            isTPD && item.april ? item.april * 24 : item.april || item.april,
          may: isTPD && item.may ? item.may * 24 : item.may || item.may,
          june: isTPD && item.june ? item.june * 24 : item.june || item.june,
          july: isTPD && item.july ? item.july * 24 : item.july || item.july,
          august:
            isTPD && item.august
              ? item.august * 24
              : item.august || item.august,
          september:
            isTPD && item.september
              ? item.september * 24
              : item.september || item.september,
          october:
            isTPD && item.october
              ? item.october * 24
              : item.october || item.october,
          november:
            isTPD && item.november
              ? item.november * 24
              : item.november || item.november,
          december:
            isTPD && item.december
              ? item.december * 24
              : item.december || item.december,
          january:
            isTPD && item.january
              ? item.january * 24
              : item.january || item.january,
          february:
            isTPD && item.february
              ? item.february * 24
              : item.february || item.february,
          march:
            isTPD && item.march ? item.march * 24 : item.march || item.march,
        }))
        setRowsDesignCapacity(formatted)
      } else {
        setRowsDesignCapacity([])
      }
    } catch (error) {
      console.error('Error fetching Design Capacity:', error)
      setRowsDesignCapacity([])
    } finally {
      setLoading(false)
    }
  }
  const fetchMaxCapacityData = async (unit = unitMaxCapacity) => {
    if (!PLANT_ID || !SITE_ID || !VERTICAL_ID || !AOP_YEAR) return

    setLoading(true)
    const selectedLine = lineDetails[tabIndex]
    const lineId = selectedLine?.id
    try {
      let response = ''
      if (IS_PP_DTA || IS_PP_SEZ || IS_PVC_DMD || IS_PP_HMD || IS_PVC_HMD) {
        response =
          await ProductionVolumeDataApiService.getMaxAchievedCapacityDataLineWise(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
            lineId,
          )
      } else {
        response =
          await ProductionVolumeDataApiService.getMaxAchievedCapacityData(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )
      }
      let data = response?.data?.aopMCCalculatedDataDTOList
      if (data && !Array.isArray(data)) {
        data = [data]
      }
      if (response?.code === 200 && data) {
        // Conversion logic
        const isTPD = unit === 'TPD'
        const formatted = data.map((item, index) => ({
          ...item,
          id: index + 1,
          idFromApi: item?.id || null,
          productName: item?.materialDisplayName,
          remarks: item?.remarks?.trim() || null,
          originalRemark: item?.remarks?.trim() || null,
          remark: item?.remarks?.trim() || '',
          april: isTPD && item.april ? item.april * 24 : item.april,
          may: isTPD && item.may ? item.may * 24 : item.may,
          june: isTPD && item.june ? item.june * 24 : item.june,
          july: isTPD && item.july ? item.july * 24 : item.july,
          august: isTPD && item.august ? item.august * 24 : item.august,
          september:
            isTPD && item.september ? item.september * 24 : item.september,
          october: isTPD && item.october ? item.october * 24 : item.october,
          november: isTPD && item.november ? item.november * 24 : item.november,
          december: isTPD && item.december ? item.december * 24 : item.december,
          january: isTPD && item.january ? item.january * 24 : item.january,
          february: isTPD && item.february ? item.february * 24 : item.february,
          march: isTPD && item.march ? item.march * 24 : item.march,
          isEditable: IS_PTA_PMD_PIA ? true : false,
        }))
        setRowsMaxCapacity(formatted)
      } else {
        setRowsMaxCapacity([])
      }
    } catch (error) {
      console.error('Error fetching Max Achieved Capacity:', error)
      setRowsMaxCapacity([])
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    fetchDesignCapacityData(unitDesignCapacity)
  }, [unitDesignCapacity, PLANT_ID, yearChanged, keycloak])

  useEffect(() => {
    fetchMaxCapacityData(unitMaxCapacity)
  }, [unitMaxCapacity, PLANT_ID, yearChanged, keycloak])

  // For AROMATICS_HMD/PMD, compute PERCENTAGE_SUMMARY once both rows and maxCapacity are available
  // (same approach as ProductionTarget uses for elastomer: production / maxCapacity * 100)
  useEffect(() => {
    if (
      (IS_AROMATICS_HMD || IS_AROMATICS_PMD) &&
      rows?.length > 0 &&
      rowsMaxCapacity?.length > 0
    ) {
      const percentageFromMax = normalizeAllRows(rows, rowsMaxCapacity).map(
        (item) => ({
          ...item,
          isEditable: false,
        }),
      )
      setRowsPercentageSummary(percentageFromMax)
    }
  }, [rows, rowsMaxCapacity, IS_AROMATICS_HMD, IS_AROMATICS_PMD])

  const handleCalculateMeg = async () => {
    if (!PLANT_ID || !SITE_ID || !VERTICAL_ID || !AOP_YEAR) return

    try {
      const data =
        await ProductionVolumeDataApiService.handleCalculateProductionVolData(
          PLANT_ID,
          AOP_YEAR,
          keycloak,
        )

      if (data || data == 0) {
        // dispatch(setIsBlocked(true))
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Data refreshed successfully!',
          severity: 'success',
        })
        fetchData()
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Data Refresh Failed!',
          severity: 'error',
        })
      }

      return data
    } catch (error) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: error.message || 'An error occurred',
        severity: 'error',
      })
      console.error('Error!', error)
    }
  }

  const handleCalculateSez = async () => {
    if (!PLANT_ID || !SITE_ID || !VERTICAL_ID || !AOP_YEAR) return

    try {
      const startDateObj = configurationExecutionDetails.find(
        (item) => item.Name === 'StartDate',
      )
      const endDateObj = configurationExecutionDetails.find(
        (item) => item.Name === 'EndDate',
      )
      const payload = [
        {
          apr: startDate,
          UOM: '',
          auditYear: AOP_YEAR,
          normParameterFKId: startDateObj?.NormParameter_FK_Id,
          remarks: 'Initiated',
          id: startDateObj?.Id || null,
          plantId: PLANT_ID,
        },
        {
          apr: endDate,
          UOM: '',
          auditYear: AOP_YEAR,
          normParameterFKId: endDateObj?.NormParameter_FK_Id,
          remarks: 'Initiated',
          id: endDateObj?.Id || null,
          plantId: PLANT_ID,
        },
      ]
      setLoading(true)
      const data = await DataService.executeConfiguration(payload, keycloak)

      if (data || data == 0) {
        // dispatch(setIsBlocked(true))
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Data refreshed successfully!',
          severity: 'success',
        })
        fetchData()
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Data Refresh Failed!',
          severity: 'error',
        })
      }

      return data
    } catch (error) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: error.message || 'An error occurred',
        severity: 'error',
      })
      console.error('Error!', error)
    } finally {
      setLoading(false)
    }
  }

  const getAdjustedPermissions = (permissions, isOldYear) => {
    if (isOldYear != 1) return permissions
    return {
      ...permissions,
      allAction: false,
      showAction: false,
      addButton: false,
      deleteButton: false,
      editButton: false,
      showUnit: false,
      saveWithRemark: false,
      saveBtn: false,
      isOldYear: isOldYear,
      showCalculate: false,
    }
  }

  const percentageTitle =
    IS_PE_PP || IS_PET || IS_PVC_VMD
      ? 'Max Achieved Capacity'
      : VERTICAL_NAME === 'cracker'
        ? SITE_NAME === 'vmd'
          ? 'Max Achieved Capacity (Naphtha Quality - 75 %)'
          : SITE_NAME === 'hmd' // Check specifically for hmd
            ? 'Max Achieved Capacity'
            : SITE_NAME === 'c2'
              ? 'Max Achieved Capacity (Ethylene+Propylene)'
              : 'Max Achieved Capacity (Ethylene)'
        : 'Max Achieved Capacity'
  const adjustedPermissionsGrid1 = getAdjustedPermissions(
    {
      showAction: permissions?.showAction ?? false,
      allAction: permissions?.allAction ?? true,
      addButton: permissions?.addButton ?? false,
      deleteButton: permissions?.deleteButton ?? false,
      editButton: permissions?.editButton ?? false,
      showUnit: permissions?.showUnit ?? false,
      saveWithRemark: permissions?.saveWithRemark ?? true,
      showRefreshBtn: permissions?.showRefreshBtn ?? true,
      saveBtn: IS_PTA_PMD_PIA ? true : false,
      units: ['TPH', 'TPD'],
      // downloadExcelBtn: permissions?.hideDownloadExcel ? false : true,
      titleName: percentageTitle,

      showTitleAndInformation:
        VERTICAL_NAME == 'cracker' || VERTICAL_NAME == 'vcm' ? true : false,
      titleAndInformation: IS_CRACKER_C2
        ? 'Computed the month-wise average E+P (Ethylene + Propylene) over the selected historical period, determined the month with the maximum average E+P, and extracted the corresponding Ethylene and Propylene values from that month.'
        : VERTICAL_NAME == 'cracker'
          ? 'Maximum Ethylene Production achieved in the last 05 years historical data for 05 consecutive days in different furnace mode of operation.'
          : VERTICAL_NAME == 'vcm'
            ? `Maximum ${PLANT_NAME_NO_CASE} production achieved in the last five year historical data derived as average of top 10 percent data points.`
            : '',

      showTitleNameBusiness:
        VERTICAL_NAME !== 'cracker' && VERTICAL_NAME !== 'vcm' ? true : false,

      downloadExcelBtnFromUI:
        IS_CRACKER_C2 ||
        IS_PE_PP ||
        IS_PET ||
        IS_PVC_VMD ||
        IS_PVC_DMD ||
        IS_AROMATICS_SEZ_PX4 ||
        IS_PVC_HMD ||
        IS_PTA_PMD_PIA ||
        VERTICAL_NAME === 'meg'
          ? false
          : true,
      ExcelName: `${EXCEL_EXPORT_TITLE}_Max Achieved Capacity`,
      disabledUOM: unitDesignCapacity,
      showDisabledUOM: IS_CRACKER_C2,
    },
    isOldYear,
  )

  useEffect(() => {
    setUnitDesignCapacity('TPH')
    setUnitMaxCapacity('TPH')
    setSelectedUnit('TPH')
  }, [tabIndex, PLANT_ID])

  const excelBtnGrid2 = useMemo(() => {
    if (IS_PE_PP && unitDesignCapacity === 'TPD') {
      return false
    }
    if (IS_AROMATICS_SEZ_PX4 && unitDesignCapacity === 'TPD') {
      return false
    }
    if (IS_CRACKER_DMD || IS_CRACKER_C2) {
      return unitDesignCapacity === 'TPD' ? false : true
    }
    if (
      IS_PE_PP ||
      IS_PET ||
      IS_PVC_VMD ||
      IS_PVC ||
      IS_PP_SEZ ||
      IS_AROMATICS_SEZ_PX4 ||
      IS_PVC_DMD ||
      IS_PVC_HMD ||
      IS_PTA_PMD_PIA ||
      VERTICAL_NAME === 'meg'
    ) {
      return true
    }
    return false
  }, [
    IS_PE_PP,
    IS_PET,
    IS_PVC_VMD,
    IS_PVC,
    IS_PP_SEZ,
    unitDesignCapacity,
    IS_AROMATICS_SEZ_PX4,
    IS_CRACKER_DMD,
    IS_PVC_DMD,
    IS_PVC_HMD,
    IS_PTA_PMD_PIA,
    IS_CRACKER_C2,
    VERTICAL_NAME,
  ])

  const excelUploadBtnGrid2 = useMemo(() => {
    if (IS_PE_PP && unitDesignCapacity === 'TPD') {
      return false
    }
    if (IS_AROMATICS_SEZ_PX4 && unitDesignCapacity === 'TPD') {
      return false
    }
    if (IS_CRACKER_DMD) {
      return unitDesignCapacity === 'TPD' ? false : true
    }
    if (
      IS_PE_PP ||
      IS_PET ||
      IS_PVC_VMD ||
      IS_PVC ||
      IS_PP_SEZ ||
      IS_AROMATICS_SEZ_PX4 ||
      IS_PVC_DMD ||
      IS_PVC_HMD ||
      IS_CRACKER_C2 ||
      IS_PTA_PMD_PIA ||
      VERTICAL_NAME === 'meg'
    ) {
      return true
    }
    return false
  }, [
    IS_PE_PP,
    IS_PET,
    IS_PVC_VMD,
    IS_PVC,
    IS_PP_SEZ,
    unitDesignCapacity,
    IS_AROMATICS_SEZ_PX4,
    IS_CRACKER_DMD,
    IS_PVC_DMD,
    IS_PVC_HMD,
    IS_PTA_PMD_PIA,
    IS_CRACKER_C2,
    VERTICAL_NAME === 'meg',
  ])
  const adjustedPermissionsGrid2 = getAdjustedPermissions(
    {
      showAction: permissions?.showAction ?? false,
      allAction: permissions?.allAction ?? true,
      addButton: permissions?.addButton ?? false,
      deleteButton: permissions?.deleteButton ?? false,
      editButton: permissions?.editButton ?? false,
      showUnit: permissions?.showUnit ?? true,
      saveWithRemark: permissions?.saveWithRemark ?? true,
      showRefreshBtn: permissions?.showRefreshBtn ?? true,
      showNote: IS_PVC_HMD ? true : false,
      saveBtn:
        IS_PE_PP ||
        IS_PET ||
        (IS_VCM && !IS_VCM_VMD) ||
        IS_PTA_DMD ||
        IS_PVC_VMD ||
        IS_PVC
          ? false
          : true,
      units: ['TPH', 'TPD'],

      // downloadExcelBtn: permissions?.hideDownloadExcel ? false : true,
      downloadExcelBtnFromUI:
        IS_PE_PP ||
        IS_PET ||
        IS_PVC_VMD ||
        IS_PVC ||
        IS_PP_SEZ ||
        IS_AROMATICS_SEZ_PX4 ||
        IS_CRACKER_DMD ||
        IS_PVC_DMD ||
        IS_PVC_HMD ||
        IS_CRACKER_C2 ||
        IS_PTA_PMD_PIA ||
        VERTICAL_NAME === 'meg'
          ? false
          : true,
      downloadExcelBtn: excelBtnGrid2,
      uploadExcelBtn: excelUploadBtnGrid2,
      ExcelName: `${EXCEL_EXPORT_TITLE}_Design Capacity`,

      showTitleAndInformation:
        VERTICAL_NAME == 'cracker' || VERTICAL_NAME == 'vcm' ? true : false,
      titleAndInformation: IS_CRACKER_C2
        ? 'Design capacity values for Ethylene and Propylene are defined according to standard industry guidelines.'
        : VERTICAL_NAME == 'cracker'
          ? 'Design plant capacity for different furnace mode of operation as per licensor provided data.'
          : VERTICAL_NAME == 'vcm'
            ? 'Design plant capacity as per licensor provided data.'
            : '',

      showTitleNameBusiness:
        VERTICAL_NAME !== 'cracker' && VERTICAL_NAME !== 'vcm' ? true : false,

      titleName:
        VERTICAL_NAME === 'cracker' && SITE_NAME === 'vmd'
          ? 'Design Capacity (Naphtha Quality - 75 %)'
          : VERTICAL_NAME === 'cracker' && SITE_NAME === 'hmd' // New condition
            ? 'Design Capacity'
            : VERTICAL_NAME === 'cracker' && SITE_NAME === 'c2'
              ? 'Design Capacity (Ethylene+Propylene)'
              : VERTICAL_NAME === 'cracker'
                ? 'Design Capacity (Ethylene)'
                : VERTICAL_NAME === 'pp' && SITE_NAME === 'nmd'
                  ? 'Design Capacity (MCU from MCU Portal)'
                  : 'Design Capacity',
      showCalculate: VERTICAL_NAME === 'aromatics' && SITE_NAME === 'sez',
      showCalculateVisibility:
        VERTICAL_NAME === 'aromatics' && SITE_NAME === 'sez',
    },
    isOldYear,
  )

  const adjustedPermissions = getAdjustedPermissions(
    {
      showAction: permissions?.showAction ?? false,
      allAction: permissions?.allAction ?? true,
      addButton: permissions?.addButton ?? false,
      deleteButton: permissions?.deleteButton ?? false,
      editButton: permissions?.editButton ?? false,
      showUnit: permissions?.showUnit ?? false,
      saveWithRemark: permissions?.saveWithRemark ?? true,
      showRefreshBtn: permissions?.showRefreshBtn ?? true,
      saveBtn:
        IS_CRACKER_C2 || IS_VCM_DMD_EDC ? false : permissions?.saveBtn ?? true,
      units: ['TPH', 'TPD'],
      showCalculate: permissions?.hideSummary ? false : VERTICAL_NAME === 'meg',
      showRedCellsForOroductionTarget: VERTICAL_NAME == 'pta' ? true : false,
      showCalculateVisibility:
        VERTICAL_NAME === 'meg' &&
        Object.keys(calculationObject || {}).length > 0
          ? true
          : false,
      downloadExcelBtn:
        IS_CRACKER_C2 ||
        IS_PE_PP ||
        IS_PET ||
        IS_PVC_VMD ||
        IS_PVC_DMD ||
        IS_AROMATICS_SEZ_PX4 ||
        IS_PVC_HMD ||
        IS_PVC_VMD ||
        IS_PTA_PMD_PIA ||
        permissions?.hideDownloadExcel ||
        VERTICAL_NAME === 'meg'
          ? false
          : true,
      uploadExcelBtn:
        IS_CRACKER_C2 ||
        IS_PE_PP ||
        IS_PET ||
        IS_PVC_VMD ||
        IS_PVC_DMD ||
        IS_AROMATICS_SEZ_PX4 ||
        IS_PVC_HMD ||
        IS_PVC_VMD ||
        IS_VCM_DMD_EDC ||
        IS_PTA_PMD_PIA ||
        permissions?.hideDownloadExcel ||
        VERTICAL_NAME === 'meg'
          ? false
          : true,

      showTitleAndInformation:
        VERTICAL_NAME == 'cracker' || VERTICAL_NAME == 'vcm' ? true : false,

      //TEXT NOTE CHANGED TO 01 YEARS
      titleAndInformation: IS_CRACKER_C2
        ? 'The Ethylene and Propylene values for the proposed operating capacity are sourced from the Optimizer Output – Total Product screen.'
        : VERTICAL_NAME == 'cracker'
          ? 'Maximum Ethylene Production achieved in the last 01 years historical data for 05 consecutive days in different furnace mode of operation.'
          : VERTICAL_NAME == 'vcm'
            ? 'Steady state production operating capacity which is proposed for the AOP FY.'
            : '',

      showTitleNameBusiness:
        VERTICAL_NAME !== 'cracker' && VERTICAL_NAME !== 'vcm' ? true : false,
      titleName:
        VERTICAL_NAME === 'cracker'
          ? SITE_NAME === 'c2'
            ? 'Proposed Operating Capacity (Ethylene+Propylene)'
            : 'Proposed Operating Capacity (Ethylene)'
          : IS_VCM
            ? 'Steady State Operating Capacity'
            : VERTICAL_NAME === 'meg'
              ? 'Proposed Operating Capacity / Production Volume Target (PVT)'
              : 'Proposed Operating Capacity',
      showNoteWhileSaving: IS_PP_SEZ ? true : false,
      disabledUOM: unitDesignCapacity,
      showDisabledUOM: IS_CRACKER_C2,
    },
    isOldYear,
  )

  const isAromaticsHmd = VERTICAL_NAME === 'aromatics' && SITE_NAME === 'hmd'

  const adjustedPermissionsLast = getAdjustedPermissions(
    {
      allAction: true,
      showTitleAndInformation:
        VERTICAL_NAME === 'cracker' || VERTICAL_NAME === 'vcm' || isAromaticsHmd
          ? true
          : false,
      titleAndInformation: isAromaticsHmd
        ? 'Proposed Operating Capacity compared with Max Achieved Capacity'
        : VERTICAL_NAME === 'cracker'
          ? 'Percentage Summary (Ethylene)'
          : VERTICAL_NAME === 'vcm'
            ? `Percentage summary represent a month-wise percentage summary, comparing each months value against the highest ${PLANT_NAME_NO_CASE} production rate over the past 12 months.`
            : '',
      showTitleNameBusiness:
        VERTICAL_NAME !== 'cracker' &&
        VERTICAL_NAME !== 'vcm' &&
        !isAromaticsHmd
          ? true
          : false,
      titleName:
        VERTICAL_NAME === 'cracker'
          ? 'Percentage Summary (Ethylene)'
          : !IS_PE_PP && !IS_PET && !IS_PVC_VMD
            ? 'Percentage Summary'
            : '% Summary of Proposed Operating Capacity',
    },
    isOldYear,
  )

  var colDefs_current_operating_capacity = permissions?.hideSummary
    ? colDefs_non_editable
    : colDefs_editable

  var rows1 = permissions?.hideSummary ? rowsFormattedAndNonEditable : rows

  const handleExcelUpload = (rawFile, gridType) => {
    saveExcelFile(rawFile, gridType)
  }
  const downloadExcelForConfiguration = async (gridType) => {
    if (!PLANT_ID || !SITE_ID || !VERTICAL_ID || !AOP_YEAR) return

    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Excel download started!',
      severity: 'success',
    })

    try {
      if (IS_PP_DTA || IS_PP_SEZ || IS_PVC_DMD || IS_PP_HMD || IS_PVC_HMD) {
        const selectedLine = lineDetails[tabIndex]
        const lineId = selectedLine?.id
        const LineName = lineDetails[tabIndex]?.displayName
        await ProductionVolumeDataApiService.getProductionVolExcelLineWise(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          lineId,
          EXCEL_EXPORT_TITLE,
          LineName,
        )
      } else if (
        IS_PE_PP ||
        IS_PET ||
        IS_PVC_VMD ||
        IS_AROMATICS_SEZ_PX4 ||
        VERTICAL_NAME === 'meg'
      ) {
        await ProductionVolumeDataApiService.getProductionVolExcelCommon(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      } else {
        if (gridType === 'design') {
          if ( IS_CRACKER_C2 || IS_PTA_PMD_PIA) {
            await ProductionVolumeDataApiService.getProductionVolExcelCommon(
              keycloak,
              PLANT_ID,
              AOP_YEAR,
              EXCEL_EXPORT_TITLE,
            )
          }else if(IS_CRACKER_DMD) {
            await ProductionVolumeDataApiService.getDesignCapacityExcelDmd(
              keycloak,
              PLANT_ID,
              AOP_YEAR,
              EXCEL_EXPORT_TITLE,
            )
          }
           else {
            await ProductionVolumeDataApiService.getDesignCapacityExcel(
              keycloak,
              PLANT_ID,
              AOP_YEAR,
              EXCEL_EXPORT_TITLE,
            )
          }
        } else if (gridType === 'max') {
          await ProductionVolumeDataApiService.getMaxAchievedCapacityExcel(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
            EXCEL_EXPORT_TITLE,
          )
        } else {
          await ProductionVolumeDataApiService.getProductionVolExcel(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
            EXCEL_EXPORT_TITLE,
          )
        }
      }

      setSnackbarData({
        message: 'Excel download completed successfully!',
        severity: 'success',
      })
    } catch (error) {
      console.error('Error!', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to download Excel.',
        severity: 'error',
      })
    }
  }
  const saveExcelFile = async (rawFile, gridType) => {
    if (!PLANT_ID || !SITE_ID || !VERTICAL_ID || !AOP_YEAR) return

    setLoading(true)
    try {
      let response
      if (
        IS_PP_SEZ ||
        IS_PP_DTA ||
        IS_PP_HMD ||
        IS_PVC_DMD ||
        IS_PVC_HMD
        // ||
        // VERTICAL_NAME == 'meg'
      ) {
        response =
          await ProductionVolumeDataApiService.saveProductionVolDataLineExcel(
            rawFile,
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )
      } else if (( IS_CRACKER_C2) && gridType === 'design') {
        response =
          await ProductionVolumeDataApiService.saveProductionVolDataExcel(
            rawFile,
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )
      } else if(IS_CRACKER_DMD) {
        response =
          await ProductionVolumeDataApiService.saveProductionVolDataExcelDmd(
            rawFile,
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )
      }else {
        response =
          await ProductionVolumeDataApiService.saveProductionVolDataExcel(
            rawFile,
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )
      }
      if (response?.code == 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Data Upload Successfully!',
          severity: 'success',
        })
        setModifiedCells({})
        // setEdit({})

        const responseForNorms =
          await DataService.calculateNormsHistorianValues(
            PLANT_ID,
            AOP_YEAR,
            startDate,
            endDate,
            keycloak,
          )

        setLoading(false)

        // setLoading(false)

        fetchData()
        fetchDesignCapacityData()
        if (IS_CRACKER_DMD || IS_CRACKER_C2) {
          fetchDesignCapacityData(unitDesignCapacity)
        }
        if (IS_PTA_PMD_PIA) {
          fetchMaxCapacityData()
        }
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
        link.setAttribute('download', 'Error File Production Target.xlsx')
        document.body.appendChild(link)
        link.click()
        link.remove()
        window.URL.revokeObjectURL(url)
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Partial data saved. Error file downloaded.',
          severity: 'warning',
        })

        fetchData()
        fetchDesignCapacityData()
        if (IS_PTA_PMD_PIA) {
          fetchMaxCapacityData()
        }
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Data Saved Falied!',
          severity: 'error',
        })
      }

      return response
    } catch (error) {
      console.error('Error saving data:', error)
      setLoading(false)
    } finally {
      // fetchData()
      setLoading(false)
    }
  }

  const conditionForFirst = !permissions?.hideSummary
  let max_achieved_capacity = []

  max_achieved_capacity = colDefs_max_achieved_capacity

  if (VERTICAL_NAME?.toLowerCase() == 'elastomer' && conditionForFirst) {
    return <ProductionTarget />
  }
  if (IS_AROMATICS_DTA && conditionForFirst) {
    return <AromaticsProductionGrids />
  }

  return (
    <div>
      <LoaderBackdrop open={!!loading} />

      {/* LINE1-LINE6 Tabs - Only for PP VERTICAL | DTA SITE */}
      {(IS_PP_DTA || IS_PP_SEZ || IS_PVC_DMD || IS_PP_HMD || IS_PVC_HMD) && (
        <Box display='flex' alignItems='center' sx={{ mb: 1, mt: 1 }}>
          <AopTabs tabIndex={tabIndex} setTabIndex={setTabIndex} tabs={tabs} />
        </Box>
      )}

      {/* DESIGN_CAPACITY */}
      {conditionForFirst && (
        <KendoDataTables
          key={`${VERTICAL_NAME}-${PLANT_ID}-${tabIndex}`}
          modifiedCells={modifiedCellsDesignCapacity}
          setModifiedCells={setModifiedCellsDesignCapacity}
          enableSaveAddBtn={enableSaveAddBtnDesignCapacity}
          setRows={setRowsDesignCapacity}
          columns={colDefs_design_capacity}
          rows={rowsDesignCapacity}
          paginationOptions={[100, 200, 300]}
          saveChanges={saveChangesDesignCapacity}
          snackbarData={snackbarData}
          snackbarOpen={snackbarOpen}
          setSnackbarOpen={setSnackbarOpen}
          setSnackbarData={setSnackbarData}
          apiRef={apiRef}
          fetchData={fetchDesignCapacityData}
          handleUnitChange={handleUnitChangeMaxCapacity}
          handleRemarkCellClick={handleRemarkCellClickDesignCapacity}
          experimentalFeatures={{ newEditingApi: true }}
          remarkDialogOpen={remarkDialogOpenDesignCapacity}
          setRemarkDialogOpen={setRemarkDialogOpenDesignCapacity}
          currentRemark={currentRemarkDesignCapacity}
          setCurrentRemark={setCurrentRemarkDesignCapacity}
          currentRowId={currentRowIdDesignCapacity}
          setEnableSaveAddBtn={setEnableSaveAddBtnDesignCapacity}
          permissions={adjustedPermissionsGrid2}
          selectedUnit={unitDesignCapacity}
          setSelectedUnit={setUnitDesignCapacity}
          // supressGridHeight={!IS_PP_HMD}
          supressGridHeight={!(rows?.length > 10)}
          downloadExcelForConfiguration={() =>
            downloadExcelForConfiguration('design')
          }
          handleExcelUpload={(rawFile) => handleExcelUpload(rawFile, 'design')}
          resetEditSignal={editResetKey}
          setEditResetKey={setEditResetKey}
          groupBy={
            VERTICAL_NAME?.toLowerCase() === 'cracker' ? 'normType' : undefined
          }
          handleCalculate={handleCalculate}
          note={textNote}
        />
      )}

      {/* MAX_ACHIEVED_CAPACITY */}
      {conditionForFirst && (
        <KendoDataTables
          modifiedCells={modifiedCellsMaxCapacity}
          setModifiedCells={setModifiedCellsMaxCapacity}
          enableSaveAddBtn={enableSaveAddBtnMaxCapacity}
          setEnableSaveAddBtn={setEnableSaveAddBtnMaxCapacity}
          setRows={setRowsMaxCapacity}
          columns={max_achieved_capacity}
          rows={rowsMaxCapacity}
          fetchData={fetchMaxCapacityData}
          permissions={adjustedPermissionsGrid1}
          selectedUnit={unitDesignCapacity}
          setSelectedUnit={setUnitDesignCapacity}
          handleUnitChange={handleUnitChangeMaxCapacity}
          saveChanges={IS_PTA_PMD_PIA ? saveChangesMaxCapacity : undefined}
          handleRemarkCellClick={handleRemarkCellClickMaxCapacity}
          experimentalFeatures={{ newEditingApi: true }}
          remarkDialogOpen={remarkDialogOpenMaxCapacity}
          setRemarkDialogOpen={setRemarkDialogOpenMaxCapacity}
          currentRemark={currentRemarkMaxCapacity}
          setCurrentRemark={setCurrentRemarkMaxCapacity}
          currentRowId={currentRowIdMaxCapacity}
          snackbarData={snackbarData}
          snackbarOpen={snackbarOpen}
          setSnackbarOpen={setSnackbarOpen}
          setSnackbarData={setSnackbarData}
          apiRef={apiRef}
          // supressGridHeight={!IS_PP_HMD}
          supressGridHeight={!(rows?.length > 10)}
          downloadExcelForConfiguration={() =>
            downloadExcelForConfiguration('max')
          }
          resetEditSignal={editResetKey}
          setEditResetKey={setEditResetKey}
          groupBy={
            VERTICAL_NAME?.toLowerCase() === 'cracker' ? 'normType' : undefined
          }
        />
      )}

      {/* CURRENT_OPERATING_CAPACITY */}
      {!IS_CRACKER_VMD && !IS_CRACKER_HMD && (
        <KendoDataTables
          modifiedCells={modifiedCells}
          setModifiedCells={setModifiedCells}
          enableSaveAddBtn={enableSaveAddBtn}
          setRows={setRows}
          columns={colDefs_current_operating_capacity}
          rows={rows1}
          paginationOptions={[100, 200, 300]}
          saveChanges={saveChanges}
          snackbarData={snackbarData}
          snackbarOpen={snackbarOpen}
          setSnackbarOpen={setSnackbarOpen}
          setSnackbarData={setSnackbarData}
          apiRef={apiRef}
          fetchData={fetchData}
          handleUnitChange={handleUnitChangeMaxCapacity}
          handleRemarkCellClick={handleRemarkCellClick}
          experimentalFeatures={{ newEditingApi: true }}
          remarkDialogOpen={remarkDialogOpen}
          setRemarkDialogOpen={setRemarkDialogOpen}
          currentRemark={currentRemark}
          setCurrentRemark={setCurrentRemark}
          currentRowId={currentRowId}
          handleCalculate={handleCalculate}
          permissions={adjustedPermissions}
          selectedUnit={unitDesignCapacity}
          setSelectedUnit={setUnitDesignCapacity}
          handleExcelUpload={handleExcelUpload}
          // supressGridHeight={!IS_PP_HMD}
          supressGridHeight={!(rows?.length > 10)}
          downloadExcelForConfiguration={() =>
            downloadExcelForConfiguration('main')
          }
          resetEditSignal={editResetKey}
          setEditResetKey={setEditResetKey}
          mcuMaxCapValues={mcuMaxCapValues}
          noteOnSaveDialogeBox={textNoteWhileSaving}
        />
      )}

      {/* PERCENTAGE_SUMMARY */}
      {!permissions?.hideSummary &&
        VERTICAL_NAME !== 'pta' &&
        !IS_CHEMICAL &&
        !IS_CRACKER_VMD &&
        !IS_CRACKER_HMD &&
        !IS_CRACKER_C2 && (
          <>
            <KendoDataTables
              setRows={setRowsPercentageSummary}
              columns={colDefs_percentage_summary}
              rows={rowsPercentageSummary}
              title='Production target Reference'
              fetchData={fetchData}
              permissions={adjustedPermissionsLast}
              // supressGridHeight={!IS_PP_HMD}
              supressGridHeight={!(rows?.length > 10)}
              resetEditSignal={editResetKey}
              setEditResetKey={setEditResetKey}
            />
          </>
        )}

      {/* PERCENTAGE_DEVIATIONS for Cracker C2 */}
      {IS_CRACKER_C2 && <PercentageDeviations viewOnly={READ_ONLY} />}
    </div>
  )
}

export default ProductionvolumeData
