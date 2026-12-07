import { useEffect, useMemo, useRef, useState } from 'react'
import { Box } from '@mui/material'
import { generateHeaderNames } from 'components/aop-phase-two/common/utilities/generateHeaders'
import { useDispatch, useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import ValueFormatterPhaseTwo, {
  customValueFormatterPhaseTwo,
} from 'components/aop-phase-two/common/ValueFormatterPhaseTwo'
import { validateNestedRowDataWithRemarks } from 'components/aop-phase-two/common/commonUtilityFunctions'
import { UtilityPlantApiServiceV2 } from 'components/aop-phase-two/services/cpp/utilityPlantApiServiceV2'
import NestedKendoTable from '../common/NestedKendoTable/index'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import { setIsReleased } from 'store/reducers/dataGridStore'
import ReleaseDialog from '../common/components/ReleaseDialog'
import { ReleaseAPIService } from '../services/common/releaseAPIService'
import NormsJMD from './jmd/NormsJMD'
import NormsDMD from './dmd/NormsDMD'

const Norms = () => {
  const keycloak = useSession()
  // State management
  const dispatch = useDispatch()
  const [modifiedCells, setModifiedCells] = useState({})
  const [loading, setLoading] = useState(false)
  const [fetchLoading, setFetchLoading] = useState(false)
  const fetchIdRef = useRef(0)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })
  const [snackbarOpen, setSnackbarOpen] = useState(false)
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
  const VERTICAL_NAME = verticalObject?.name
  const AOP_YEAR = year?.selectedYear

  const lowerVertName = verticalObject?.name?.toLowerCase()
  const lowerSiteName = siteObject?.name?.toLowerCase()
  const IS_CPP = lowerVertName === 'cpp'

  const headerMap = generateHeaderNames(AOP_YEAR)
  const valueFormat = customValueFormatterPhaseTwo(4)
  const valueFormatTwoDigits = customValueFormatterPhaseTwo(2)

  const [remarkDialogOpen, setRemarkDialogOpen] = useState(false)
  const [currentRemark, setCurrentRemark] = useState('')
  const [currentRowId, setCurrentRowId] = useState(null)

  const [calculateBtnEnabled, setCalculateBtnEnabled] = useState(false)
  const [openReleaseDialogBox, setOpenReleaseDialogBox] = useState(false)
  const [isReleaseDisabled, setIsReleaseDisabled] = useState(true)
  // Column definitions
  const nestedColumns = [
    //Generating Plant
    {
      field: 'generatingPlantName',
      title: 'Generating Plant',
      widthT: 180,
      type: 'text',
      editable: false,
      locked: true,
      minWidth: 180,
    },
    //Utility
    {
      field: 'utilityName',
      title: 'Utility',
      widthT: 120,
      type: 'text',
      editable: false,
      locked: true,
      minWidth: 120,
    },
    // Utility ID
    {
      field: 'utilityId',
      title: 'Utility ID',
      widthT: 120,
      type: 'text',
      editable: false,
      locked: true,
      minWidth: 120,
    },
    //UOM
    {
      field: 'uom',
      title: 'Generation UOM',
      widthT: 180,
      type: 'text',
      editable: false,
      minWidth: 180,
    },
    // Account
    {
      field: 'accountName',
      title: 'Account',
      widthT: 120,
      type: 'text',
      editable: false,
      minWidth: 120,
    },
    // Material
    {
      field: 'materialName',
      title: 'Material',
      widthT: 120,
      type: 'text',
      editable: false,
      minWidth: 120,
    },
    // SAP Code
    {
      field: 'materialId',
      title: 'SAP Code',
      widthT: 120,
      type: 'text',
      editable: false,
      minWidth: 120,
    },
    // Issuing Plant
    {
      field: 'issuingPlantName',
      title: 'Issuing Plant',
      widthT: 150,
      type: 'text',
      editable: false,
      minWidth: 150,
    },
    {
      field: 'issuingUom',
      title: 'Issuing UOM',
      widthT: 150,
      type: 'text',
      editable: false,
      minWidth: 150,
    },
    // Apr
    {
      title: headerMap[4],
      children: [
        {
          field: 'apr.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'apr.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'apr.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'apr.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    // May
    {
      title: headerMap[5],
      children: [
        {
          field: 'may.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'may.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'may.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'may.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    // Jun
    {
      title: headerMap[6],
      children: [
        {
          field: 'jun.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'jun.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'jun.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'jun.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    // Jul
    {
      title: headerMap[7],
      children: [
        {
          field: 'jul.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'jul.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'jul.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'jul.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    // Aug
    {
      title: headerMap[8],
      children: [
        {
          field: 'aug.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'aug.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'aug.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'aug.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    // Sep
    {
      title: headerMap[9],
      children: [
        {
          field: 'sep.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'sep.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'sep.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'sep.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    // Oct
    {
      title: headerMap[10],
      children: [
        {
          field: 'oct.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'oct.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'oct.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'oct.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    // Nov
    {
      title: headerMap[11],
      children: [
        {
          field: 'nov.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'nov.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'nov.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'nov.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    // Dec
    {
      title: headerMap[12],
      children: [
        {
          field: 'dec.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'dec.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'dec.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'dec.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    //Jan
    {
      title: headerMap[1],
      children: [
        {
          field: 'jan.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'jan.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'jan.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'jan.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    //Feb
    {
      title: headerMap[2],
      children: [
        {
          field: 'feb.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'feb.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'feb.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'feb.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    //Mar
    {
      title: headerMap[3],
      children: [
        {
          field: 'mar.norms',
          title: 'Norms',
          widthT: 120,
          minWidth: 120,
          editable: false,
          type: 'number1',
          format: valueFormat,
        },
        {
          field: 'mar.quantity',
          title: 'Quantity',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
        },
        {
          field: 'mar.amount',
          title: 'Amount',
          widthT: 120,
          minWidth: 120,
          type: 'number',
          format: valueFormatTwoDigits,
          hidden: true,
        },
        {
          field: 'mar.price',
          title: 'Price',
          widthT: 120,
          minWidth: 120,
          editable: true,
          type: 'number1',
          format: valueFormatTwoDigits,
          hidden: true,
        },
      ],
    },
    // {
    //   field: 'remarks',
    //   title: 'Remarks',
    //   widthT: 250,
    //   type: 'textarea',
    //   editable: false,
    //   minWidth: 250,
    // },
  ]

  const [rows, setRows] = useState([])
  const [originalRows, setOriginalRows] = useState([])
  const [calculationLoading, setCaculationLoading] = useState(false)
  const [aopCalaculation, setAopCalaculation] = useState([])

  useEffect(() => {
    if (PLANT_ID && AOP_YEAR && lowerSiteName === 'nmd') {
      getIsReleased()
      fetchNormsData()
      setModifiedCells({})
    }
  }, [PLANT_ID, AOP_YEAR, lowerSiteName])

  const fetchNormsData = async () => {
    const fetchId = ++fetchIdRef.current
    setFetchLoading(true)
    setRows([])
    setAopCalaculation([])
    try {
      const res = await UtilityPlantApiServiceV2.getNormBasedUtilityBudget(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )

      if (fetchId !== fetchIdRef.current) return

      if (res?.data?.list?.length === 0) {
        setRows([])
        setSnackbarOpen(true)
        setSnackbarData({ message: 'No data found', severity: 'info' })
        return
      }
      let tempRes = res?.data?.list?.map((item, index) => {
        return {
          ...item,
          id: item.id || index + 1,
          remarks: item.remarks || '',
        }
      })

      setRows(tempRes)
      setCalculateBtnEnabled(res?.data?.aopCalculation?.length > 0)
      setOriginalRows(tempRes)
      setAopCalaculation(res?.data?.aopCalculation || [])
    } catch (error) {
      if (fetchId !== fetchIdRef.current) return
      console.error('Error fetching fixed consumption data:', error)
      setSnackbarOpen(true)
      setSnackbarData({ message: 'Error fetching data', severity: 'error' })
    } finally {
      if (fetchId === fetchIdRef.current) {
        setFetchLoading(false)
      }
    }
  }

  // Permissions (adjust as needed)
  const permissions = useMemo(() => {
    return {
      showAction: true,
      addButton: false,
      deleteButton: false,
      editButton: true,
      saveBtn: false,
      allAction: true,
      showTitleNameBusiness: true,
      titleName: screenTitle?.title,
      showImport: false,
      showTitle: true,
      showCalculate: true,
      enableCalculate: calculateBtnEnabled,
      showExport: true,
      ExcelName: `Norms - ${AOP_YEAR}`,
      showReleaseBtn: true,
      isReleaseDisabled: isReleaseDisabled || calculateBtnEnabled,
      note:
        aopCalaculation?.length > 0
          ? ' Please calculate again there are some utilities updated.'
          : '',
    }
  }, [calculateBtnEnabled, isReleaseDisabled, aopCalaculation])

  const getIsReleased = async () => {
    if (!PLANT_ID || !AOP_YEAR) return

    try {
      const response = await ReleaseAPIService.getReleaseAOPStatus(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )

      // If response has data, disable the button (already released)
      // If no data, enable the button (not yet released)
      if (response?.data && Object.keys(response.data).length > 0) {
        setIsReleaseDisabled(true)
      } else {
        setIsReleaseDisabled(false)
      }
    } catch (error) {
      console.error('Error fetching release status:', error)
    }
  }

  const handleRelease = () => {
    setOpenReleaseDialogBox(true)
  }

  const closeReleaseDialogBox = () => {
    setOpenReleaseDialogBox(false)
  }

  const submitConfirmation = async () => {
    setOpenReleaseDialogBox(false)
    setLoading(true)
    try {
      const response = await ReleaseAPIService.releaseAOPReport(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )

      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Released Successfully!',
        severity: 'success',
      })
      setIsReleaseDisabled(true)
      let isReleased = 1
      dispatch(setIsReleased({ isReleased }))
    } catch (error) {
      console.error('Error releasing report:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Release Failed!',
        severity: 'error',
      })
    } finally {
      setLoading(false)
    }
  }

  // Calculate Norms data via API
  const handleCalculate = async () => {
    setCaculationLoading(true)
    try {
      const res = await UtilityPlantApiServiceV2.calculateNormsData(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )

      if (res) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: 'Calculation completed successfully!',
          severity: 'success',
        })
        // Refresh the data after calculation
        await fetchNormsData()
      }
    } catch (error) {
      console.error('Error calculating norms data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Error during calculation. Please try again.',
        severity: 'error',
      })
    } finally {
      setCaculationLoading(false)
    }
  }

  // Save handler with API call
  const saveChanges = async () => {
    setLoading(true)
    const modifiedData = Object.values(modifiedCells)
    if (modifiedData.length == 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No Records to Save!',
        severity: 'info',
      })
      setLoading(false)
      return
    }

    var rawData = Object.values(modifiedCells)
    const data = rawData.filter((row) => row.inEdit)
    if (data.length == 0) {
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'No Records to Save!',
        severity: 'info',
      })
      setLoading(false)
      return
    }

    // Custom validation: If any row data is updated, remarks must be filled and different from original
    const fieldsToCheck = [
      'apr.norms',
      'apr.price',
      'may.norms',
      'may.price',
      'jun.norms',
      'jun.price',
      'jul.norms',
      'jul.price',
      'aug.norms',
      'aug.price',
      'sep.norms',
      'sep.price',
      'oct.norms',
      'oct.price',
      'nov.norms',
      'nov.price',
      'dec.norms',
      'dec.price',
      'jan.norms',
      'jan.price',
      'feb.norms',
      'feb.price',
      'mar.norms',
      'mar.price',
    ]
    const validationError = validateNestedRowDataWithRemarks(
      data,
      originalRows,
      fieldsToCheck,
      'generatingPlantName',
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

    const payload = modifiedData
    const tempPayload = payload?.map((item) => {
      const { normHeaderId, id, inEdit, ...rest } = item
      return {
        ...rest,
        normsHeaderFkId: normHeaderId,
      }
    })

    try {
      // Transform modifiedCells into the format expected by the API

      console.log('payload', tempPayload)

      // Call the API to save changes
      // NOTE: Update this API call to expect nested format when ready
      const response = await UtilityPlantApiServiceV2.saveNormsData(
        keycloak,
        tempPayload, // Now sending nested format: { apr: { norms, quantity, ... } }
        AOP_YEAR,
      )

      // Update the local state with the saved data
      // setRows(updatedRows)
      setModifiedCells({})
      setSnackbarOpen(true)
      setSnackbarData({
        message: `Successfully saved ${modifiedData.length} changes!`,
        severity: 'success',
      })
    } catch (error) {
      console.error('Error saving plant requirement data:', error)
      setSnackbarOpen(true)
      setSnackbarData({
        message: 'Failed to save changes. Please try again.',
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
      const response = await UtilityPlantApiServiceV2.saveNormsExcel(
        file,
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )

      if (response?.code === 200) {
        setSnackbarOpen(true)
        setSnackbarData({
          message: response?.message || 'Excel file imported successfully!',
          severity: 'success',
        })
        // Refresh data after import
        await fetchNormsData()
      } else if (response?.code === 400 && response?.data) {
        // Handle error response with Excel file download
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
          link.download = `Norms_Errors_${new Date().getTime()}.xlsx`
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
          // Refresh data after import
          await fetchNormsData()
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
      await UtilityPlantApiServiceV2.exportNormsExcel(
        keycloak,
        PLANT_ID,
        AOP_YEAR,
      )
      setSnackbarData({
        message: 'Excel download completed successfully!',
        severity: 'success',
      })
    } catch (error) {
      console.error('Error exporting Norms data:', error)
      setSnackbarData({
        message: 'Excel download failed. Please try again.',
        severity: 'error',
      })
    }
  }

  // Handle remark cell click
  const handleRemarkCellClick = (row) => {
    setCurrentRemark(row.remarks || '')
    setCurrentRowId(row.id)
    setRemarkDialogOpen(true)
  }

  const renderBySite = () => {
    switch (lowerSiteName) {
      case 'jmd':
        return <NormsJMD />

      case 'dmd':
      case 'hmd':
      case 'vmd':
      case 'pmd':
        return <NormsDMD />
      case 'nmd':
      default:
        return (
          <NestedKendoTable
            columns={nestedColumns}
            rows={rows}
            setRows={setRows}
            handleCalculate={handleCalculate}
            modifiedCells={modifiedCells}
            setModifiedCells={setModifiedCells}
            title='Norms'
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
            customHeight={80}
            groupBy={['generatingPlantName']}
            handleRelease={handleRelease}
            isReleaseDisabled={isReleaseDisabled || calculateBtnEnabled}
          />
        )
    }
  }

  if (!IS_CPP) return null

  return (
    <Box>
      <LoaderBackdrop
        open={fetchLoading || calculationLoading || !!loading}
        showMessage={calculationLoading}
        message='Your data is being processed. This may take a few moments—thank you for your patience.'
      />

      {renderBySite()}

      <ReleaseDialog
        openReleaseDialogBox={openReleaseDialogBox}
        closeReleaseDialogBox={closeReleaseDialogBox}
        submitConfirmation={submitConfirmation}
      />
    </Box>
  )
}

export default Norms
