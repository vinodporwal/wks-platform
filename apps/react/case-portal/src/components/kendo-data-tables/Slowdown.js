import React, { useEffect, useMemo, useState } from 'react'
import { useSelector } from 'react-redux'
import { DataService } from 'services/DataService'
import { DtaDataService } from 'services/DtaDataservice'
import { useSession } from 'SessionStoreContext'
import { useGridApiRef } from '../../../node_modules/@mui/x-data-grid/index'

import Backdrop from '@mui/material/Backdrop'
import CircularProgress from '@mui/material/CircularProgress'

import {
  SlowDownElastomerColumns,
  SlowDownElastomerColumnsSBR,
  SlowDown_Elastomer_JMD_Columns,
  SlowDownElastomerColumnsPBR3,
} from 'components/colums/ElastomerColums'
import {
  SlowDownDmdVcmColumns,
  SlowDownVcmColumns,
  SlowDownVcmhmdColumns,
} from 'components/colums/VcmColums'
import { SlowDownChemicalhmdColumns } from 'components/colums/Chemicalcolumn'
import { SlowDownAromaticsColumns } from 'components/colums/AromaticsColumns'
import { SlowDownMegColumns } from 'components/colums/MegColums'
import { SlowDownPeColumns } from 'components/colums/PeColums'
import {
  SlowDownPpColumns,
  SlowDownPpDtaColumns,
  SlowDownPvcDmdColumns,
} from 'components/colums/PpColums'
import {
  SlowDownPtaColumns,
  SlowDownPtadmdColumns,
} from 'components/colums/PtaColums'
import { verticalEnums } from 'enums/verticalEnums'
import { validateFields } from 'utils/validationUtils'
import { Box, Tab, Tabs } from '../../../node_modules/@mui/material/index'
import { GridRowModes } from '../../../node_modules/@mui/x-data-grid/models/gridEditRowModel'
import KendoDataTables from './index'
import { MaintenanceDetailsApiService } from 'services/maintenance-details-api-service'
import ValueFormatterProduction from 'utils/ValueFormatterProduction'
import { getRoleName } from 'services/role-service'
import AopTabs from 'components/AopTabs'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'

import ElastomerSlowdown from './ElastomerSlowdown'
const SlowDown = ({ permissions }) => {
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
    screenTitle,
  } = dataGridStore

  const PLANT_ID = plantObject?.id
  const SITE_ID = siteObject?.id
  const VERTICAL_ID = verticalObject?.id
  const AOP_YEAR = year?.selectedYear
  const SCREEN_NAME = screenTitle?.title

  const PLANT_NAME_NO_CASE = plantObject?.name?.toUpperCase()
  const SITE_NAME_NO_CASE = siteObject?.name?.toUpperCase()
  const VERTICAL_NAME_NO_CASE = verticalObject?.name?.toUpperCase()

  const EXCEL_EXPORT_TITLE = `${VERTICAL_NAME_NO_CASE}_${SITE_NAME_NO_CASE}_${PLANT_NAME_NO_CASE}`

  const FORMATE_DECIMAL = ValueFormatterProduction()
  const vertName = verticalChange?.selectedVertical
  const plantName = plantObject?.name

  const PLANT_NAME_LOWER = plantObject?.name?.toLowerCase()
  const SITE_NAME_LOWER = siteObject?.name?.toLowerCase()

  const isOldYear = false
  const IS_OLD_YEAR = oldYear?.oldYear
  const [errorRows, setErrorRows] = useState(new Set())
  const lowerVertName = vertName?.toLowerCase()
  const lowerPlantName = plantName?.toLowerCase()
  const lowerSiteName = SITE_NAME_LOWER
  const [rowModesModel, setRowModesModel] = useState({})
  const [modifiedCells, setModifiedCells] = React.useState({})
  const [modifiedCells2, setModifiedCells2] = React.useState({})
  const [colDefs2, setColDefs2] = React.useState({})
  const [allProducts, setAllProducts] = useState([])
  const apiRef = useGridApiRef()
  const [open1, setOpen1] = useState(false)
  const [deleteId, setDeleteId] = useState(null)
  const [rows, setRows] = useState([])
  const [rowsShutdown, setRowsShutdown] = useState([])
  const [rows2, setRows2] = useState([])
  const [loading, setLoading] = useState(false)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const [allDescriptionDrpdwn, setAllDescriptionDrpdwn] = useState([])
  const [allLines, setAllLines] = useState([])
  const keycloak = useSession()

  const { isReleased } = dataGridStore
  const IS_RELEASED = isReleased
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, IS_RELEASED)
  const IS_PVC_VMD = lowerVertName === 'pvc' && lowerSiteName === 'vmd'
  const IS_ELASTOMER_JMD =
    lowerVertName === 'elastomer' && lowerSiteName === 'jmd'
  const IS_AROMATICS = lowerVertName === 'aromatics'
  const IS_AROMATICS_SEZ_PX4 =
    lowerVertName === 'aromatics' &&
    lowerSiteName === 'sez' &&
    lowerPlantName === 'px4'
  const IS_PVC_DMD = lowerVertName === 'pvc' && lowerSiteName === 'dmd'
  const IS_PVC_HMD = lowerVertName === 'pvc' && lowerSiteName === 'hmd'
  const SHOW_EXCEL_UPLOAD_BUTTON =
    lowerVertName === 'pe' ||
    lowerVertName === 'pp' ||
    lowerVertName === 'pet' ||
    lowerVertName === 'elastomer' ||
    lowerVertName == 'vcm' ||
    lowerVertName == 'pta' ||
    lowerVertName == 'chemical' ||
    lowerVertName == 'meg' ||
    lowerVertName == 'aromatics' ||
    IS_AROMATICS_SEZ_PX4 ||
    IS_PVC_HMD ||
    IS_PVC_DMD ||
    IS_PVC_VMD

  const IS_PE_PP = lowerVertName === 'pe' || lowerVertName === 'pp'
  const IS_PET = lowerVertName === 'pet'
  const IS_PTA_DMD = lowerVertName === 'pta' && lowerSiteName === 'dmd'
  const IS_PTA_HMD = lowerVertName === 'pta' && lowerSiteName === 'hmd'
  const IS_PTA_PMD = lowerVertName === 'pta' && lowerSiteName === 'pmd'
  const IS_PP_DTA = lowerVertName === 'pp' && lowerSiteName === 'dta'
  const IS_PP_SEZ = lowerVertName === 'pp' && lowerSiteName === 'sez'
  const IS_ELASTOMER_HMD_SBR =
    lowerVertName === 'elastomer' &&
    lowerSiteName === 'hmd' &&
    lowerPlantName === 'sbr'
  const IS_ELASTOMER_HMD_PBR3 =
    lowerVertName === 'elastomer' &&
    lowerSiteName === 'hmd' &&
    lowerPlantName === 'pbr3'
  const IS_PP_HMD = lowerVertName === 'pp' && lowerSiteName === 'hmd'
  const IS_CHEMICAL = lowerVertName === 'chemical'
  var IS_CHEMICAL_HMD_BUTADIENE =
    lowerVertName === 'chemical' &&
    lowerSiteName === 'hmd' &&
    lowerPlantName === 'butadiene'

  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)

  const unsavedChangesRef = React.useRef({
    unsavedRows: {},
    rowsBeforeChange: {},
  })

  const [selectedTab, setSelectedTab] = useState(0)
  const [tabIndex, setTabIndex] = useState(0)

  const handleTabChange = (event, newValue) => {
    setModifiedCells2({})
    setSelectedTab(newValue)

    if (newValue === 0) {
      setModifiedCells({})
    } else if (newValue === 1) {
      setColDefs2([])
      setRows2([])
      fetchData2()
    }
  }

  const handleCancelClick = () => () => {
    const rowsInEditMode = Object.keys(rowModesModel).filter(
      (id) => rowModesModel[id]?.mode === 'edit',
    )

    rowsInEditMode.forEach((id) => {
      apiRef.current.stopRowEditMode({ id })
    })
  }

  const handleRemarkCellClick = (row) => {
    if (READ_ONLY) return
    setCurrentRemark(row.remark || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }

  useEffect(() => {
    if (!PLANT_ID || !AOP_YEAR) return

    const getAllDescriptionDrpdwn = async () => {
      if (!PLANT_ID && !AOP_YEAR) return
      try {
        let data
        if (IS_PTA_DMD) {
          data = await DataService.dropdownValueSlowdown(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )
        } else {
          data = await DataService.dropdownValues(keycloak, PLANT_ID, AOP_YEAR)
        }

        // Normalize: handle both { data: [...] } and [...]
        const apiData = Array.isArray(data) ? data : data?.data || []

        const descriptionObjList = apiData.map((item) => ({
          id: item.Name,
          name: item.Name,
          displayName: item.DisplayName,
        }))
        setAllDescriptionDrpdwn(descriptionObjList)
      } catch (error) {
        console.error('Error fetching descriptions:', error)
        setAllDescriptionDrpdwn([])
      }
    }

    // Call for both VCM and PTA_DMD
    if (lowerVertName === 'vcm' || IS_PTA_DMD || IS_CHEMICAL_HMD_BUTADIENE) {
      getAllDescriptionDrpdwn()
    }
  }, [
    oldYear,
    AOP_YEAR,
    keycloak,
    PLANT_ID,
    lowerVertName,
    lowerSiteName,
    PLANT_NAME_LOWER,
  ])

  function addTimeOffset(dateTime) {
    if (!dateTime) return null
    const date = new Date(dateTime)
    date.setUTCHours(date.getUTCHours() + 5)
    date.setUTCMinutes(date.getUTCMinutes() + 30)
    return date
  }
  const findDuration = (v, row) => {
    if (row.durationInHrs) return row.durationInHrs

    if (row.maintStartDateTime && row.maintEndDateTime) {
      const start = new Date(row.maintStartDateTime)
      const end = new Date(row.maintEndDateTime)

      if (!isNaN(start.getTime()) && !isNaN(end.getTime())) {
        const durationInMs = end - start
        const durationInMinutes = durationInMs / (1000 * 60)
        const hours = Math.floor(durationInMinutes / 60)
        const minutes = durationInMinutes % 60
        return `${hours}.${minutes.toString().padStart(2, '0')}`
      }
    }

    return ''
  }
  const saveSlowDownData = async (newRow) => {
    setLoading(true)
    try {
      var plantId = PLANT_ID

      const slowDownDetailsMEG = newRow.map((row) => ({
        productId: (() => {
          const matched = allProducts.find(
            (p) => p.displayName === row.productName1,
          )
          return matched?.realId || null
        })(),
        productName: row.productName1,
        discription: row.discription,
        durationInHrs: (() => {
          const v = findDuration('1', row)
          if (!v) return null
          const [h = '00', m = '00'] = String(v).split('.')
          return `${h.padStart(2, '0')}.${m.padStart(2, '0')}`
        })(),
        maintEndDateTime: addTimeOffset(row.maintEndDateTime),
        maintStartDateTime: addTimeOffset(row.maintStartDateTime),
        remark: row.remark,
        rate: row.rate,
        audityear: AOP_YEAR,
        id: row.idFromApi || null,
        rateEO: row.rateEO,
        rateEOE: row.rateEOE,
      }))
      const slowDownDetailsElastomerHmdSbr = newRow.map((row) => ({
        productId: (() => {
          const matched = allProducts.find(
            (p) => p.displayName === row.productName1,
          )
          return matched?.realId || null
        })(),
        productName: row.productName1,
        discription: row.discription,
        durationInHrs: (() => {
          const v = findDuration('1', row)
          if (!v) return null
          const [h = '00', m = '00'] = String(v).split('.')
          return `${h.padStart(2, '0')}.${m.padStart(2, '0')}`
        })(),
        month: row.monthly,
        remark: row.remark,
        rate: row.rate,
        audityear: AOP_YEAR,
        id: row.idFromApi || null,
        rateEO: null,
        rateEOE: null,
      }))
      const slowDownDetailsElastomer = newRow.map((row) => ({
        productId: (() => {
          const matched = allProducts.find(
            (p) => p.displayName === row.productName1,
          )
          return matched?.realId || null
        })(),
        productName: row.productName1,
        discription: row.discription,
        durationInHrs: (() => {
          const v = findDuration('1', row)
          if (!v) return null
          const [h = '00', m = '00'] = String(v).split('.')
          return `${h.padStart(2, '0')}.${m.padStart(2, '0')}`
        })(),
        maintEndDateTime: addTimeOffset(row.maintEndDateTime),
        maintStartDateTime: addTimeOffset(row.maintStartDateTime),
        remark: row.remark,
        rate: row.rate,
        audityear: AOP_YEAR,
        id: row.idFromApi || null,
        rateEO: null,
        rateEOE: null,
      }))
      const slowDownDetailsPEPP = newRow.map((row) => ({
        productId: (() => {
          const matched = allProducts.find(
            (p) => p.displayName === row.productName1,
          )
          return matched?.realId || null
        })(),
        productName: row.productName1,
        discription: row.discription,
        durationInHrs:
          row.durationInHrs !== undefined &&
            row.durationInHrs !== null &&
            row.durationInHrs !== ''
            ? row.durationInHrs
            : (() => {
              const v = findDuration('1', row)
              if (!v) return null
              const [h = '00', m = '00'] = String(v).split('.')
              return `${h.padStart(2, '0')}.${m.padStart(2, '0')}`
            })(),
        month: row.monthly,
        remark: row.remark,
        rate: row.rate,
        audityear: AOP_YEAR,
        id: row.idFromApi || null,
        rateEO: null,
        rateEOE: null,
        ...(IS_PP_DTA || IS_PP_SEZ || IS_PVC_DMD || IS_PP_HMD || IS_PVC_HMD
          ? { lineId: row.lineId }
          : {}),
      }))
      const slowDownDetailsPTADMD = newRow.map((row) => ({
        productId: (() => {
          const matched = allProducts.find(
            (p) => p.displayName === row.productName1,
          )
          return matched?.realId || null
        })(),
        productName: row.productName1,
        discription: row.discription || row.discriptionDrpdwn,
        durationInHrs: (() => {
          const v = findDuration('1', row)
          if (!v) return null
          const [h = '00', m = '00'] = String(v).split('.')
          return `${h.padStart(2, '0')}.${m.padStart(2, '0')}`
        })(),
        remark: row.remark,
        rate: row.rate,
        audityear: AOP_YEAR,
        id: row.idFromApi || null,
        rateEO: row.rateEO,
        rateEOE: row.rateEOE,
        noOfRPF: row.noOfRPF,
        rpfDownTime: (() => {
          const v = row.rpfDownTime
          if (!v) return null
          const [h = '00', m = '00'] = String(v).split('.')
          return `${h.padStart(2, '0')}.${m.padStart(2, '0')}`
        })(),
        month: row.monthly,
      }))
      const response = await DataService.saveSlowdownData(
        plantId,
        IS_ELASTOMER_HMD_SBR || IS_ELASTOMER_HMD_PBR3
          ? slowDownDetailsElastomerHmdSbr
          : lowerVertName === 'elastomer' &&
            !IS_ELASTOMER_HMD_SBR &&
            !IS_ELASTOMER_HMD_PBR3
            ? slowDownDetailsElastomer
            : IS_PTA_DMD
              ? slowDownDetailsPTADMD
              : lowerVertName === 'pe' ||
                lowerVertName === 'pp' ||
                lowerVertName === 'pet' ||
                IS_PVC_VMD ||
                IS_PVC_DMD ||
                IS_PVC_HMD
                ? slowDownDetailsPEPP
                : slowDownDetailsMEG,
        keycloak,
      )

      const maintenanceResponse =
        await MaintenanceDetailsApiService.getMaintenanceData(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )

      setSnackbarOpen(true)

      setSnackbarData({
        message: 'Saved Successfully!',
        severity: 'success',
      })
      setModifiedCells({})

      unsavedChangesRef.current = {
        unsavedRows: {},
        rowsBeforeChange: {},
      }
      setLoading(false)

      return response
    } catch (error) {
      console.error('Error saving data:', error)
      setLoading(false)
    } finally {
      fetchData()

      setLoading(false)
    }
  }
  const saveSlowDownConfigurationData = async (row) => {
    setLoading(true)
    try {
      var plantId = PLANT_ID
      const year = AOP_YEAR
      const response = await DataService.saveSlowdownConfigData(
        plantId,
        year,
        row,
        keycloak,
      )
      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Saved Successfully!',
          severity: 'success',
        })
        setModifiedCells2({})

        unsavedChangesRef.current = {
          unsavedRows: {},
          rowsBeforeChange: {},
        }
        fetchConfigurationData()
      } else {
        setSnackbarOpen(true)

        setSnackbarData({
          message: 'Data Saved Failed!',
          severity: 'error',
        })
        setLoading(false)
      }

      return response
    } catch (error) {
      console.error('Error saving data:', error)
      setLoading(false)
    } finally {
      // fetchConfigurationData()
      // setLoading(false)
    }
  }

  const saveChanges = React.useCallback(async () => {
    try {
      var data = Object.values(modifiedCells)

      if (data.length === 0) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'No Records to Save!',
          severity: 'info',
        })
        return
      }
      const yearStr = AOP_YEAR
      let startLimit, endLimit
      if (yearStr) {
        const [startYear, endYear] = yearStr
          .split('-')
          .map((y) => parseInt(y.trim(), 10))
        if (!isNaN(startYear) && !isNaN(endYear)) {
          // Use yyyy-mm-dd format for reliable parsing
          startLimit = new Date(`${startYear}-04-01T00:00:00`)
          endLimit = new Date(`20${endYear}-03-31T23:59:59`)
        }
      }

      // Helper to format date as dd/mm/yyyy
      // eslint-disable-next-line
      function formatDateDDMMYYYY(date) {
        if (!(date instanceof Date) || isNaN(date)) return ''
        const d = date.getDate().toString().padStart(2, '0')
        const m = (date.getMonth() + 1).toString().padStart(2, '0')
        const y = date.getFullYear()
        return `${d}/${m}/${y}`
      }
      if (
        lowerVertName != 'pe' &&
        lowerVertName !== 'pp' &&
        lowerVertName !== 'pet' &&
        !IS_PTA_DMD &&
        !IS_PVC_VMD &&
        !IS_PVC_DMD &&
        !IS_PVC_HMD &&
        !IS_ELASTOMER_JMD &&
        !IS_ELASTOMER_HMD_SBR &&
        !IS_ELASTOMER_HMD_PBR3
      ) {
        for (const record of data) {
          const startDate =
            record.maintStartDateTime instanceof Date
              ? record.maintStartDateTime
              : new Date(record.maintStartDateTime)
          const endDate =
            record.maintEndDateTime instanceof Date
              ? record.maintEndDateTime
              : new Date(record.maintEndDateTime)

          // Validate date format: dd/mm/yyyy (by parsing and checking)
          if (
            startLimit &&
            endLimit &&
            (!startDate ||
              !endDate ||
              isNaN(startDate) ||
              isNaN(endDate) ||
              startDate < startLimit ||
              startDate > endLimit ||
              endDate < startLimit ||
              endDate > endLimit)
          ) {
            record.isError = true
            setSnackbarOpen(true)
            setSnackbarData({
              message: `Dates must be between ${formatDateDDMMYYYY(startLimit)} and ${formatDateDDMMYYYY(endLimit)} for selected year. `,
              severity: 'error',
            })
            return
          }
        }
      }

      // Select required fields based on vertical
      const requiredFields = ['discription', 'remark', 'rate']
      const requiredFieldsForElastomer = [
        'discription',
        'remark',
        'rate',
        'durationInHrs',
      ]
      const requiredFieldsForElastomerHMD = [
        'discription',
        'monthly',
        'remark',
        'rate',
        'durationInHrs',
      ]
      const requiredFieldsForPe = [
        'discription',
        'remark',
        'rate',
        'productName1',
        'durationInHrs',
        'monthly',
      ]
      const requiredFieldsForMeg = [
        'discription',
        'remark',
        'rateEOE',
        'rateEO',
      ]
      const requiredFieldsISPTADMD = [
        'discriptionDrpdwn',
        'remark',
        'monthly',
        'rpfDownTime',
        'noOfRPF',
        'rate',
        'durationInHrs',
      ]
      const requiredfieldISCHEMICALHMDBUTADIENE = [
        'discription',
        'durationInHrs',
        'rate',
        'remark',
      ]

      const chosenFields =
        IS_ELASTOMER_HMD_SBR || IS_ELASTOMER_HMD_PBR3
          ? requiredFieldsForElastomerHMD
          : lowerVertName === 'elastomer'
            ? requiredFieldsForElastomer
            : lowerVertName === 'meg'
              ? requiredFieldsForMeg
              : IS_PE_PP || IS_PET || IS_PVC_VMD
                ? requiredFieldsForPe
                : IS_PTA_DMD
                  ? requiredFieldsISPTADMD
                  : IS_CHEMICAL_HMD_BUTADIENE
                    ? requiredfieldISCHEMICALHMDBUTADIENE
                    : requiredFields

      // Missing required fields
      for (const record of data) {
        for (const field of chosenFields) {
          const value = record[field]
          if (
            value === null ||
            value === undefined ||
            (typeof value === 'string' && value.trim() === '')
          ) {
            let displayField = field
            if (field === 'productName1') displayField = 'Particulars'
            else if (field === 'monthly') displayField = 'Month'
            record.isError = true
            setRows((prevRows) =>
              prevRows.map((row) => {
                if (row.id === record.id) {
                  return { ...row, isError: true }
                }
                return row
              }),
            )
            setSnackbarOpen(true)
            setSnackbarData({
              message: `Required field "${displayField}" is missing for "${record.discription || 'this record'}".`,
              severity: 'error',
            })
            return
          }
        }
      }

      const validationMessage = validateFields(data, chosenFields)
      if (validationMessage) {
        data.forEach((r) => (r.isError = true))
        setRows((prevRows) =>
          prevRows.map((row) =>
            data.some((d) => d.id === row.id) ? { ...row, isError: true } : row,
          ),
        )
        setSnackbarOpen(true)
        setSnackbarData({
          message: validationMessage,
          severity: 'error',
        })
        return
      }

      // Duplicate check
      let duplicate = null
      let duplicateLineId = null

      if (IS_PVC_DMD) {
        const lineGroups = {}
        for (const r of rows) {
          const lId = r.lineId ?? 'default'
          if (!lineGroups[lId]) lineGroups[lId] = []
          lineGroups[lId].push(r)
        }

        for (const lId in lineGroups) {
          const groupDescs = lineGroups[lId].map((r) =>
            (r.discription || '').trim().toLowerCase(),
          )
          const found = groupDescs.find(
            (d, i) => d && groupDescs.indexOf(d) !== i,
          )
          if (found) {
            duplicate = found
            duplicateLineId = lId
            break
          }
        }
      } else {
        const allDescriptions = rows.map((r) =>
          (r.discription || '').trim().toLowerCase(),
        )
        duplicate = allDescriptions.find(
          (d, i) => d && allDescriptions.indexOf(d) !== i,
        )
      }

      if (
        duplicate &&
        lowerVertName !== 'vcm' &&
        !IS_PTA_DMD &&
        !IS_PTA_HMD &&
        !IS_PTA_PMD &&
        !IS_CHEMICAL &&
        !IS_CHEMICAL_HMD_BUTADIENE
      ) {
        rows.forEach((row) => {
          const desc = (row.discription || '').trim().toLowerCase()
          if (IS_PVC_DMD) {
            const lId = row.lineId ?? 'default'
            if (desc === duplicate && String(lId) === String(duplicateLineId)) {
              row.isError = true
            } else {
              row.isError = false
            }
          } else {
            if (desc === duplicate) {
              row.isError = true
            }
          }
        })
        setSnackbarOpen(true)
        setSnackbarData({
          message: `The description "${duplicate}" already exists. Please enter a unique description.`,
          severity: 'error',
        })
        return
      }

      // Date required + Start < End check
      if (
        lowerVertName != 'pe' &&
        lowerVertName !== 'pp' &&
        !IS_PTA_DMD &&
        lowerVertName !== 'pet' &&
        !IS_PVC_VMD &&
        !IS_PVC_DMD &&
        !IS_PVC_HMD &&
        !IS_ELASTOMER_JMD &&
        !IS_ELASTOMER_HMD_SBR &&
        !IS_ELASTOMER_HMD_PBR3
      ) {
        for (const record of data) {
          const startMissing = !record.maintStartDateTime
          const endMissing = !record.maintEndDateTime
          if (startMissing || endMissing) {
            record.isError = true
            setSnackbarOpen(true)
            setSnackbarData({
              message: 'Start Date and End Date are required for all records.',
              severity: 'error',
            })
            return
          }
          const startDate =
            record.maintStartDateTime instanceof Date
              ? record.maintStartDateTime
              : new Date(record.maintStartDateTime)
          const endDate =
            record.maintEndDateTime instanceof Date
              ? record.maintEndDateTime
              : new Date(record.maintEndDateTime)
          if (
            startDate &&
            endDate &&
            startDate.getTime() >= endDate.getTime()
          ) {
            record.isError = true
            setSnackbarOpen(true)
            setSnackbarData({
              message: `Start time must be before end time for "${record.discription || 'this record'}".`,
              severity: 'error',
            })
            return
          }
        }
      }
      if (lowerVertName === 'vcm') {
        const furnaceDecokingDescriptions = [
          'Furnace Decoking',
          'Furnace Decoking H-210',
          'Furnace Decoking H-220',
          'Furnace Decoking H-1220',
        ]
        for (const row of rows) {
          if (
            furnaceDecokingDescriptions.includes(
              (row.discription || '').trim(),
            ) &&
            row.maintStartDateTime &&
            row.maintEndDateTime
          ) {
            const startDate = new Date(row.maintStartDateTime)
            const endDate = new Date(row.maintEndDateTime)
            const diffTime = endDate - startDate
            const diffHours = diffTime / (1000 * 60 * 60)
            if (diffHours !== 192) {
              row.isError = true
              setSnackbarOpen(true)
              setSnackbarData({
                message: `For "${row.discription}", the duration between Start Date and End Date must be exactly 192 hours (8 days).`,
                severity: 'error',
              })
              return
            }
          }
        }
      }

      if (lowerVertName === 'vcm') {
        const furnaceDecokingRates = {
          'Furnace Decoking H-210': 27.0833,
          'Furnace Decoking H-220': 27.0833,
          'Furnace Decoking H-1220': 26.458,
        }
        for (const record of data) {
          const desc = (record.discription || '').trim()
          if (Object.keys(furnaceDecokingRates).includes(desc)) {
            // Validate rate for H-210, H-220, H-1220
            if (
              desc !== 'Furnace Decoking' &&
              Number(record.rate) !== Number(furnaceDecokingRates[desc])
            ) {
              record.isError = true
              setSnackbarOpen(true)
              setSnackbarData({
                message: `For "${desc}", the rate must be ${furnaceDecokingRates[desc]} TPH.`,
                severity: 'error',
              })
              return
            }
          }
        }
      }
      //----------------------------------
      // MEG specific checks
      if (
        lowerVertName === 'meg' ||
        lowerVertName === 'pta' ||
        lowerVertName === 'pet' ||
        lowerVertName === 'vcm' ||
        IS_PVC_VMD ||
        IS_CHEMICAL ||
        IS_AROMATICS
      ) {
        // Month span check
        //check timeframe Multiple month spilt into single

        if (
          lowerVertName != 'vcm' &&
          !IS_PTA_DMD &&
          lowerVertName !== 'pet' &&
          !IS_PVC_VMD
        ) {
          for (const row of rows) {
            const start = new Date(row.maintStartDateTime)
            const end = new Date(row.maintEndDateTime)
            if (isNaN(start) || isNaN(end)) continue

            const effectiveEnd =
              lowerVertName === 'meg' &&
              end > start &&
              end.getDate() === 1 &&
              end.getHours() === 0 &&
              end.getMinutes() === 0 &&
              end.getSeconds() === 0 &&
              end.getMilliseconds() === 0
                ? new Date(end.getTime() - 1)
                : end

            const isSameMonth =
              start.getMonth() === effectiveEnd.getMonth() &&
              start.getFullYear() === effectiveEnd.getFullYear()

            if (!isSameMonth) {
              row.isError = true
              setSnackbarOpen(true)
              setSnackbarData({
                message: `The slowdown timeframe for '${row.discription}' spans multiple months. Please split into separate entries.`,
                severity: 'error',
              })
              return
            }
          }
        }
        // Overlap within Slowdown  of timeframe ovelaping
        if (
          !IS_PTA_DMD &&
          lowerVertName !== 'pet' &&
          !IS_PTA_HMD &&
          !IS_PTA_PMD &&
          !IS_PVC_VMD &&
          !IS_CHEMICAL
        ) {
          for (let i = 0; i < rows.length; i++) {
            const a = rows[i]
            const aStart = new Date(a.maintStartDateTime).getTime()
            const aEnd = new Date(a.maintEndDateTime).getTime()
            if (isNaN(aStart) || isNaN(aEnd)) continue

            for (let j = i + 1; j < rows.length; j++) {
              const b = rows[j]
              const bStart = new Date(b.maintStartDateTime).getTime()
              const bEnd = new Date(b.maintEndDateTime).getTime()
              if (isNaN(bStart) || isNaN(bEnd)) continue
              if (
                (a.discription && a.discription === 'Seasonal Impact') ||
                (b.discription && b.discription === 'Seasonal Impact')
              ) {
                continue
              }

              if (aStart < bEnd && bStart < aEnd) {
                a.isError = true
                b.isError = true
                setSnackbarOpen(true)
                setSnackbarData({
                  message: `The slowdown timeframe for "${a.discription || b.discription || 'this record'}" overlaps with "${b.discription}". Please ensure no overlapping of timeframes.`,
                  severity: 'error',
                })
                return
              }
            }
          }
        }

        // Cross overlap the timeframe with Shutdown
        if (
          lowerVertName !== 'elastomer' &&
          // lowerVertName !== 'vcm' &&
          !IS_PTA_DMD &&
          lowerVertName !== 'pet' &&
          !IS_PTA_HMD &&
          !IS_PTA_PMD &&
          !IS_PVC_VMD &&
          !IS_CHEMICAL &&
          !IS_PP_SEZ &&
          !IS_PP_DTA &&
          !IS_PE_PP &&
          !IS_AROMATICS
        ) {
          for (let i = 0; i < rows.length; i++) {
            const a = rows[i]
            const aStart = new Date(a.maintStartDateTime).getTime()
            const aEnd = new Date(a.maintEndDateTime).getTime()
            if (isNaN(aStart) || isNaN(aEnd)) continue

            for (let j = 0; j < rowsShutdown.length; j++) {
              const b = rowsShutdown[j]
              const bStart = new Date(b.maintStartDateTime).getTime()
              const bEnd = new Date(b.maintEndDateTime).getTime()
              if (isNaN(bStart) || isNaN(bEnd)) continue
              if (
                (a.discription && a.discription === 'Seasonal Impact') ||
                (b.discription && b.discription === 'Seasonal Impact')
              ) {
                continue
              }

              if (aStart < bEnd && bStart < aEnd) {
                a.isError = true
                setSnackbarOpen(true)
                setSnackbarData({
                  message: `The timeframe for "${a.discription} (Slowdown)" overlaps with "${b.discription} (Shutdown)". Please ensure no overlapping of timeframes.`,
                  severity: 'error',
                })
                return
              }
            }
          }
        }
      }

      // If validations pass
      data.forEach((r) => (r.isError = false)) // Clear errors
      saveSlowDownData(data)
    } catch (error) {
      console.log('Error saving changes:', error)
    }
  }, [modifiedCells, rows, rowsShutdown, lowerVertName])

  const saveChanges2 = React.useCallback(async () => {
    try {
      let finalData = Object.values(modifiedCells2).map((mdata, i) => ({
        ...mdata,
        normParameterFKId: mdata.NormParameter_FK_Id,
        NormParameter_FK_Id: undefined,
        inEdit: undefined,
        particulars: undefined,
        id: undefined,
        aopYear: undefined,
        normParameterDisplayName: undefined,
        plantId: undefined,
        DisplayName: undefined,
        NormTypeName: undefined,
        srNo: undefined,
        isEditable: undefined,
        IsEditable: undefined,
        Particulars: undefined,
        uom: undefined,
        UOM: undefined,
      }))

      var data = Object.values(modifiedCells2)
      if (data.length == 0) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'No Records to Save!',
          severity: 'info',
        })
        return
      }

      saveSlowDownConfigurationData(finalData)
    } catch (error) {
      // setIsSaving(false);
    }
  }, [modifiedCells2])

  const updateSlowdownData = async (newRow) => {
    try {
      var maintenanceId = newRow?.maintenanceId

      const slowDownDetails = {
        productId: newRow.product,
        discription: newRow.discription,
        durationInHrs: newRow.durationInHrs,
        maintEndDateTime: newRow.maintEndDateTime,
        maintStartDateTime: newRow.maintStartDateTime,
        remark: newRow.remarks,
        rate: newRow.rate,
      }

      const response = await DataService.updateSlowdownData(
        maintenanceId,
        slowDownDetails,
        keycloak,
      )

      setSnackbarOpen(true)

      setSnackbarData({
        message: 'Updated successfully!',
        severity: 'success',
      })

      return response
    } catch (error) {
      console.error('Error saving data:', error)
    } finally {
      fetchData()

      // fetchConfigurationData()
    }
  }
  const updateSlowdownData2 = async (newRow) => {
    try {
      var maintenanceId = newRow?.maintenanceId

      const slowDownDetails = {
        productId: newRow.product,
        discription: newRow.discription,
        durationInHrs: newRow.durationInHrs,
        maintEndDateTime: newRow.maintEndDateTime,
        maintStartDateTime: newRow.maintStartDateTime,
        remark: newRow.remarks,
        rate: newRow.rate,
      }

      const response = await DataService.updateSlowdownData(
        maintenanceId,
        slowDownDetails,
        keycloak,
      )

      setSnackbarOpen(true)

      setSnackbarData({
        message: 'Updated successfully!',
        severity: 'success',
      })

      return response
    } catch (error) {
      console.error('Error saving data:', error)
    } finally {
      fetchData()
    }
  }

  const fetchData = async () => {
    if (!PLANT_ID || !AOP_YEAR) return
    setModifiedCells({})
    setLoading(true)
    try {
      const data = await DataService.getSlowDownPlantData(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      const dataShutDown = await DataService.getShutDownPlantData(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      const formattedDataShutDown = dataShutDown?.map((item, index) => ({
        ...item,
        idFromApi: item?.id,
        id: index,
        originalRemark: item.remark,
        inEdit: false,
        maintStartDateTime: new Date(item?.maintStartDateTime),
        maintEndDateTime: new Date(item?.maintEndDateTime),
      }))
      setRowsShutdown(formattedDataShutDown)

      const monthNames = [
        'January',
        'February',
        'March',
        'April',
        'May',
        'June',
        'July',
        'August',
        'September',
        'October',
        'November',
        'December',
      ]

      const formattedData = data.map((item, index) => {
        const descriptionObj = allDescriptionDrpdwn.find(
          (p) => p.name === item.discription,
        )

        return {
          ...item,
          product: item.productId,
          productName1: item.productName || '',
          idFromApi: item?.maintenanceId || item?.id,
          id: index,
          originalRemark: item.remark,
          discriptionDrpdwn: descriptionObj ? descriptionObj.displayName : '',
          maintStartDateTime: new Date(item?.maintStartDateTime),
          maintEndDateTime: new Date(item?.maintEndDateTime),
          monthly:
            item?.monthly ||
            item?.month ||
            (item?.maintStartDateTime
              ? monthNames[new Date(item?.maintStartDateTime).getMonth()]
              : ''),
          lineId: item?.lineId || null,
        }
      })

      setRows(formattedData)
      setLoading(false)
    } catch (error) {
      console.error('Error fetching SlowDown data:', error)
      setLoading(false)
    }
  }

  const [allRedCell, setAllRedCell] = useState([])

  const fetchConfigurationData = async () => {
    if (!PLANT_ID || !AOP_YEAR) return
    setModifiedCells2({})
    setRows2([])
    setLoading(true)
    try {
      var response = await DataService.getSlowDownConfigurationData(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      var data = response?.data?.data
      var redCells = response?.data?.changedData

      const normalized = redCells.map((obj) => ({
        ...obj,
        normParameterFKId: obj.NormParameter_FK_Id.toUpperCase(),
      }))
      setAllRedCell(normalized)

      const formattedData = data.map((item, index) => {
        const parsedItem = Object.entries(item).reduce((acc, [key, value]) => {
          if (
            typeof value === 'string' &&
            !isNaN(value) &&
            value.trim() !== ''
          ) {
            const parsedValue = parseFloat(value)
            acc[key] = isNaN(parsedValue) ? value : parsedValue
          } else {
            acc[key] = value
          }
          return acc
        }, {})

        return {
          ...parsedItem,
          id: index,
          particulars: item.DisplayName,
          Particulars: item?.NormTypeName,
          isEditable: item?.IsEditable,
        }
      })

      setRows2(formattedData)
      setLoading(false)
    } catch (error) {
      console.error('Error fetching SlowDown Configuration data:', error)
      setLoading(false)
      setRows2([])
    }
  }
  const fetchData2 = async () => {
    if (!PLANT_ID || !AOP_YEAR) return
    setModifiedCells2({})
    setLoading(true)
    setColDefs2([])
    try {
      var data1 = await DataService.getSlowDownPlantDataTab(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )

      const removedCols = [
        'srNo',
        'NormTypeName',
        'DisplayName',
        'NormParameter_FK_Id',
        'normParameterDisplayName',
        'aopYear',
        'plantId',
        'IsEditable',
      ]
      if (data1?.code === 200 && Array.isArray(data1.data)) {
        const dynamicColDefs = data1.data.map((item) => ({
          field: item.field,
          title: item.title,
          isVisible: removedCols.includes(item.field) ? false : true,

          minWidth: item.field.toLowerCase() === 'uom' ? 90 : 100,
          editable:
            item.field === 'particulars' || item.field.toLowerCase() === 'uom'
              ? false
              : true,
          hidden: removedCols.includes(item.field),
          ...(item.field !== 'particulars' &&
            item.field.toLowerCase() !== 'uom' && {
            format: FORMATE_DECIMAL,
            type: 'number',
            minWidth: 100,
          }),
        }))

        setColDefs2(dynamicColDefs)
        fetchConfigurationData()
      } else {
        setColDefs2([])
        setLoading(false)
      }
    } catch (error) {
      console.error('Error fetching data:', error)
      setLoading(false)
    }
  }

  useEffect(() => {
    setSelectedTab(0)
    const getAllProducts = async () => {
      try {
        var data = []
        if (lowerVertName == 'meg')
          data = await DataService.getAllProducts(keycloak, PLANT_ID, AOP_YEAR)
        else if (IS_PE_PP || IS_PET || IS_PVC_VMD || IS_ELASTOMER_HMD_SBR) {
          data = await DataService.gradeDetails(keycloak, AOP_YEAR, PLANT_ID)
        } else {
          data = await DataService.getAllProductsAll(
            keycloak,
            'Production',
            PLANT_ID,
          )
        }
        var productList = []
        if (lowerVertName === 'meg') {
          productList = data
            .filter((product) => ['EO', 'EOE'].includes(product.displayName))
            .map((product) => ({
              id: product.displayName,
              displayName: product.displayName,
              realId: product.id,
            }))
        } else if (IS_PE_PP || IS_PET || IS_PVC_VMD || IS_ELASTOMER_HMD_SBR) {
          productList = data?.data.map((product) => ({
            id: product.displayName,
            displayName: product.displayName,
            realId: product.id,
          }))
        } else {
          productList = data.map((product) => ({
            id: product.displayname,
            displayName: product.displayName,
            realId: product.id,
          }))
        }

        setAllProducts(productList)
      } catch (error) {
        console.error('Error fetching data', error)
      } finally {
        // handleMenuClose();
      }
    }

    fetchData()

    getAllProducts()

    if (selectedTab == 1) {
      setColDefs2([])
      setRows2([])
      fetchData2()
    }
  }, [oldYear, yearChanged, keycloak, PLANT_ID])
  useEffect(() => {
    if (
      (lowerVertName === 'vcm' || IS_PTA_DMD || IS_CHEMICAL_HMD_BUTADIENE) &&
      allDescriptionDrpdwn?.length > 0
    ) {
      fetchData()
    } else if (allProducts.length > 0) {
      if (!PLANT_ID || !AOP_YEAR) return
      fetchData()
    }
  }, [
    allProducts,
    allDescriptionDrpdwn,
    oldYear,
    yearChanged,
    keycloak,
    PLANT_ID,
    lowerVertName,
    lowerSiteName,
    PLANT_NAME_LOWER,
  ])
  const fetchLineDetails = async () => {
    try {
      const response = await DtaDataService.getLineDetails(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      const lines = Array.isArray(response?.data) ? response.data : []
      setAllLines(lines)
    } catch (error) {
      console.error('Error fetching line details:', error)
    }
  }
  useEffect(() => {
    if (IS_PP_DTA || IS_PP_SEZ || IS_PVC_DMD || IS_PP_HMD || IS_PVC_HMD) {
      fetchLineDetails()
    }
  }, [lowerVertName, lowerSiteName, keycloak, PLANT_ID, AOP_YEAR])

  const focusFirstField = async () => {
    const newRowId = rows.length
      ? Math.max(...rows.map((row) => row.id)) + 1
      : 1
    setRowModesModel((oldModel) => ({
      ...oldModel,
      [newRowId]: { mode: GridRowModes.Edit, fieldToFocus: 'product' },
    }))
  }

  const colDefs = useMemo(() => {
    var IS_VCM_DMD_VCM =
      lowerVertName === 'vcm' &&
      PLANT_NAME_LOWER === 'vcm' &&
      SITE_NAME_LOWER === 'dmd'

    var IS_VCM_HMD_VCM =
      lowerVertName === 'vcm' &&
      PLANT_NAME_LOWER === 'vcm' &&
      SITE_NAME_LOWER === 'hmd'

    var IS_ELASTOMER_HMD_SBR =
      lowerVertName === 'elastomer' &&
      PLANT_NAME_LOWER === 'sbr' &&
      SITE_NAME_LOWER === 'hmd'

    var IS_ELASTOMER_JMD =
      lowerVertName === 'elastomer' && lowerSiteName === 'jmd'

    switch (lowerVertName) {
      case verticalEnums.PE:
        return SlowDownPeColumns
      case verticalEnums.PP:
        return IS_PP_DTA || IS_PP_SEZ || IS_PVC_DMD || IS_PP_HMD || IS_PVC_HMD
          ? SlowDownPpDtaColumns
          : SlowDownPpColumns
      case verticalEnums.PTA:
        return IS_PTA_DMD ? SlowDownPtadmdColumns : SlowDownPtaColumns
      case verticalEnums.ELASTOMER:
        return IS_ELASTOMER_JMD
          ? SlowDown_Elastomer_JMD_Columns
          : IS_ELASTOMER_HMD_SBR
            ? SlowDownElastomerColumnsSBR
            : IS_ELASTOMER_HMD_PBR3
              ? SlowDownElastomerColumnsPBR3
              : SlowDownElastomerColumns
      case verticalEnums.MEG:
        return SlowDownMegColumns
      case verticalEnums.AROMATICS:
        return SlowDownAromaticsColumns
      case verticalEnums.PVC:
        return IS_PVC_VMD ? SlowDownPeColumns : IS_PVC_DMD ? SlowDownPvcDmdColumns : SlowDownPpDtaColumns
      case verticalEnums.VCM:
        return IS_VCM_DMD_VCM
          ? SlowDownVcmColumns
          : IS_VCM_HMD_VCM
            ? SlowDownVcmhmdColumns
            : SlowDownDmdVcmColumns
      case verticalEnums.PET:
        return SlowDownPeColumns
      case verticalEnums.CHEMICAL:
        return IS_CHEMICAL_HMD_BUTADIENE
          ? SlowDownChemicalhmdColumns
          : SlowDownPtaColumns
      default:
        return SlowDownMegColumns
    }
  }, [lowerVertName, PLANT_NAME_LOWER, SITE_NAME_LOWER])

  const deleteRowData = async (paramsForDelete) => {
    setLoading(true)

    try {
      const { idFromApi, id } = paramsForDelete
      const deleteId = id

      if (!idFromApi) {
        setRows((prevRows) => prevRows.filter((row) => row.id !== deleteId))
      }

      if (idFromApi) {
        await DataService.deleteSlowdownData(idFromApi, keycloak, PLANT_ID)
        setRows((prevRows) => prevRows.filter((row) => row.id !== deleteId))
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Record Deleted successfully!',
          severity: 'success',
        })
        fetchData()
        const maintenanceResponse =
          await MaintenanceDetailsApiService.getMaintenanceData(
            keycloak,
            PLANT_ID,
            AOP_YEAR,
          )
      } else {
        setLoading(false)
      }
    } catch (error) {
      console.error('Error deleting Record!', error)
    }
  }

  const handleDeleteSelected = async (deleteIds) => {
    if (!deleteIds || deleteIds?.length === 0) return
    setLoading(true)

    try {
      await DataService.deleteMultipleSlowdown(deleteIds, keycloak, PLANT_ID)

      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Records Deleted successfully!',
        severity: 'success',
      })
      fetchData()

      await MaintenanceDetailsApiService.getMaintenanceData(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
    } catch (error) {
      console.error('Error deleting Records', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error deleting records!',
        severity: 'error',
      })
      setLoading(false)
    }
  }

  const downloadExcelForConfiguration = async () => {
    setSnackbarOpen(true)
    setSnackbarData({
      message: 'Excel download started!',
      severity: 'success',
    })

    try {
      let response
      if (selectedTab === 1 && lowerVertName === 'meg') {
        response = await DtaDataService.ExcelSlowdownConfiguration(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          `${EXCEL_EXPORT_TITLE}-Slowdown Configuration`,
        )
      } else if (IS_ELASTOMER_JMD) {
        response = await DtaDataService.exportSlowdownElastomerJmd(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      } else if (
        IS_PP_DTA ||
        IS_PP_SEZ ||
        IS_PVC_DMD ||
        IS_PP_HMD ||
        IS_PVC_HMD
      ) {
        response = await DtaDataService.exportSlowdownLineWise(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      } else if (IS_PTA_DMD) {
        response = await DataService.ExportSlowdownDetailsPTADMD(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      } else if (
        (lowerVertName == 'elastomer' &&
          !IS_ELASTOMER_HMD_SBR &&
          !IS_ELASTOMER_HMD_PBR3) ||
        lowerVertName == 'vcm' ||
        lowerVertName === 'aromatics' ||
        lowerVertName === 'pta' ||
        IS_CHEMICAL
      ) {
        response = await DataService.slowdownDetailsElastomerExport(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      } else if (lowerVertName === 'chemical' || lowerVertName === 'meg') {
        response = await DataService.ExportSlowdownDetailsEOE(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      } else {
        response = await DataService.slowdownDetailsExport(
          keycloak,
          PLANT_ID,
          AOP_YEAR,
          EXCEL_EXPORT_TITLE,
        )
      }
    } catch (error) {
      console.error('Error downloading Excel:', error)
      setSnackbarData({
        message: 'Failed to download Excel.',
        severity: 'error',
      })
    } finally {
      setSnackbarOpen(true)
    }
  }
  const uploadShutdownDetails = async (rawFile) => {
    setLoading(true)

    try {
      let response

      if (lowerVertName === 'meg' && selectedTab === 1) {
        response = await DtaDataService.ImportSlowdownConfiguration(
          rawFile,
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      } else if (IS_ELASTOMER_JMD) {
        response = await DtaDataService.ImportSlowdownElastomerJmd(
          rawFile,
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      } else if (
        IS_PP_DTA ||
        IS_PP_SEZ ||
        IS_PVC_DMD ||
        IS_PP_HMD ||
        IS_PVC_HMD
      ) {
        response = await DtaDataService.ImportSlowdownLineWise(
          rawFile,
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      } else if (IS_PTA_DMD) {
        response = await DataService.ImportSlowdownPTADMDDetails(
          rawFile,
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      } else if (
        (lowerVertName == 'elastomer' &&
          !IS_ELASTOMER_HMD_SBR &&
          !IS_ELASTOMER_HMD_PBR3) ||
        lowerVertName == 'vcm' ||
        lowerVertName == 'pta' ||
        IS_AROMATICS_SEZ_PX4 ||
        IS_AROMATICS ||
        IS_CHEMICAL
      ) {
        response = await DataService.ImportSlowdownElastomerDetails(
          rawFile,
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      } else if (lowerVertName === 'meg') {
        response = await DataService.ImportSlowdownDetailsEOE(
          rawFile,
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      } else {
        response = await DataService.ImportSlowdownDetails(
          rawFile,
          keycloak,
          PLANT_ID,
          AOP_YEAR,
        )
      }

      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Uploaded Successfully!',
          severity: 'success',
        })
        setModifiedCells({})
        setModifiedCells2({})
        fetchData()
        fetchData2()
      } else if (response?.code === 400 && response?.data) {
        const byteCharacters = atob(response.data)
        const byteNumbers = Array.from(byteCharacters, (char) =>
          char.charCodeAt(0),
        )
        const byteArray = new Uint8Array(byteNumbers)

        const blob = new Blob([byteArray], {
          type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
        })

        const url = window.URL.createObjectURL(blob)
        const link = document.createElement('a')
        link.href = url
        link.setAttribute('download', 'Error File - Slowdown.xlsx')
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
        fetchData2()
      } else {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Upload Failed!',
          severity: 'error',
        })
      }

      return response
    } catch (error) {
      console.error('Error uploading xcel:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Unexpected error occurred!',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  const handleExcelUpload = (rawFile) => {
    uploadShutdownDetails(rawFile)
  }
  const getAdjustedPermissions = (permissions, isOldYear) => {
    if (isOldYear != 1) return permissions
    return {
      ...permissions,
      showAction: false,
      addButton: false,
      deleteButton: false,
      editButton: false,
      showUnit: false,
      saveWithRemark: false,
      saveBtn: false,
      isOldYear: isOldYear,
      allAction: false,
    }
  }

  const adjustedPermissions = getAdjustedPermissions(
    {
      showAction: permissions?.showAction ?? true,
      addButton: permissions?.addButton ?? true,
      deleteButton: permissions?.deleteButton ?? true,
      editButton: permissions?.editButton ?? false,
      showUnit: permissions?.showUnit ?? false,
      saveWithRemark: permissions?.saveWithRemark ?? true,
      saveBtn: permissions?.saveBtn ?? true,
      customHeight: permissions?.customHeight,
      allAction: true,
      downloadExcelBtn: true,
      showTitleNameBusiness: true,
      titleName: SCREEN_NAME,
      uploadExcelBtn: SHOW_EXCEL_UPLOAD_BUTTON,
      highlightDiscription:
        lowerVertName === 'pp' || lowerVertName === 'pe' ? true : false,
      MonthDropdownPEPPHighlight:
        lowerVertName === 'pp' || lowerVertName === 'pe' ? true : false,
      highlightRate:
        lowerVertName === 'pp' || lowerVertName === 'pe' ? true : false,
      highlightDuration:
        lowerVertName === 'pp' || lowerVertName === 'pe' ? true : false,
      highlightProductName1:
        lowerVertName === 'pp' || lowerVertName === 'pe' ? true : false,
      highlightLine:
        IS_PP_DTA || IS_PP_SEZ || IS_PVC_DMD || IS_PP_HMD || IS_PVC_HMD
          ? true
          : false,
      deleteMultiple: true, // IS_PP_DTA ? true : false,
    },
    isOldYear,
  )

  return (
    <div>
      <LoaderBackdrop open={!!loading} />

      {(lowerVertName === 'meg' ||
        (lowerVertName === 'elastomer' &&
          !IS_ELASTOMER_JMD &&
          !IS_ELASTOMER_HMD_SBR)) && (
          <Box style={{ margin: 0, padding: 0 }}>
            <AopTabs
              tabIndex={selectedTab}
              setTabIndex={(index) => handleTabChange(null, index)}
              tabs={[
                'Slowdown Details',
                lowerVertName === 'meg'
                  ? 'Slowdown Configuration'
                  : 'Slowdown History Config',
              ]}
            >
              {[
                'Slowdown Details',
                lowerVertName === 'meg'
                  ? 'Slowdown Configuration'
                  : 'Slowdown History Config',
              ].map((label, idx) => (
                <Tab
                  key={idx}
                  label={label}
                  sx={{
                    border: '1px solid #ADD8E6',
                    borderBottom: '1px solid #ADD8E6',
                    fontSize: '0.75rem',
                    padding: '9px',
                    minHeight: '12px',
                  }}
                />
              ))}
            </AopTabs>
          </Box>
        )}

      {/* TAB 1 - SAME FOR MEG + ELASTOMER */}
      {selectedTab === 0 && (
        <KendoDataTables
          modifiedCells={modifiedCells}
          setModifiedCells={setModifiedCells}
          setRows={setRows}
          columns={colDefs}
          rows={rows}
          paginationOptions={[100, 200, 300]}
          updateSlowdownData={updateSlowdownData}
          saveChanges={saveChanges}
          errorRows={errorRows}
          snackbarData={snackbarData}
          snackbarOpen={snackbarOpen}
          setSnackbarOpen={setSnackbarOpen}
          setSnackbarData={setSnackbarData}
          apiRef={apiRef}
          deleteId={deleteId}
          setDeleteId={setDeleteId}
          setOpen1={setOpen1}
          open1={open1}
          fetchData={fetchData}
          handleRemarkCellClick={handleRemarkCellClick}
          remarkDialogOpen={remarkDialogOpen}
          setRemarkDialogOpen={setRemarkDialogOpen}
          currentRemark={currentRemark}
          setCurrentRemark={setCurrentRemark}
          currentRowId={currentRowId}
          unsavedChangesRef={unsavedChangesRef}
          deleteRowData={deleteRowData}
          handleDeleteSelected={handleDeleteSelected}
          permissions={adjustedPermissions}
          handleCancelClick={handleCancelClick}
          focusFirstField={focusFirstField}
          allProducts={allProducts}
          disableRedHighlight={true}
          handleExcelUpload={handleExcelUpload}
          screenType='slowdown'
          downloadExcelForConfiguration={downloadExcelForConfiguration}
          allDescriptionDrpdwn={allDescriptionDrpdwn}
          allLines={allLines}
        />
      )}

      {/* TAB 2 FOR MEG (EXISTING CONFIG GRID) */}
      {selectedTab === 1 && lowerVertName === 'meg' && (
        <KendoDataTables
          modifiedCells={modifiedCells2}
          setModifiedCells={setModifiedCells2}
          setRows={setRows2}
          columns={colDefs2}
          rows={rows2}
          paginationOptions={[100, 200, 300]}
          updateSlowdownData={updateSlowdownData2}
          saveChanges={saveChanges2}
          errorRows={errorRows}
          snackbarData={snackbarData}
          snackbarOpen={snackbarOpen}
          setSnackbarOpen={setSnackbarOpen}
          setSnackbarData={setSnackbarData}
          apiRef={apiRef}
          deleteId={deleteId}
          setDeleteId={setDeleteId}
          setOpen1={setOpen1}
          open1={open1}
          fetchData={fetchData2}
          unsavedChangesRef={unsavedChangesRef}
          permissions={{
            saveBtn: true,
            addButton: false,
            deleteButton: false,
            editButton: true,
            allAction: true,
            onlyCellUpdate: true,
            downloadExcelBtn: true,
            uploadExcelBtn: true,
            ExcelName: `${EXCEL_EXPORT_TITLE}-Slowdown Activities(Configuration)`,
            showTitleNameBusiness: true,
            titleName: 'Configuration',
          }}
          handleCancelClick={handleCancelClick}
          groupBy='Particulars'
          allRedCell={allRedCell}
          downloadExcelForConfiguration={downloadExcelForConfiguration}
          handleExcelUpload={handleExcelUpload}
          cellHighlightStrategy='slowdownConfig'
        />
      )}

      {/* TAB 2 FOR ELASTOMER */}
      {selectedTab === 1 &&
        lowerVertName === 'elastomer' &&
        !IS_ELASTOMER_JMD &&
        !IS_ELASTOMER_HMD_SBR && <ElastomerSlowdown />}
    </div>
  )
}

export default SlowDown
