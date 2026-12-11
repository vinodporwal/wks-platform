import React, { useState, useEffect, useMemo } from 'react'
import {
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  Button,
  Box,
  Grid,
  MenuItem,
  Typography,
} from '@mui/material'
import { SaveIcon as SaveImageIcon } from 'assets/images/icons'
import { useSelector } from 'react-redux'
import { getMonthlyMaxMap, getHoursInMonth } from '../processUnitDemand'

const MONTH_FIELDS = [
  'apr',
  'may',
  'jun',
  'jul',
  'aug',
  'sep',
  'oct',
  'nov',
  'dec',
  'jan',
  'feb',
  'mar',
]

const MONTH_LABELS = {
  apr: 'Apr',
  may: 'May',
  jun: 'Jun',
  jul: 'Jul',
  aug: 'Aug',
  sep: 'Sep',
  oct: 'Oct',
  nov: 'Nov',
  dec: 'Dec',
  jan: 'Jan',
  feb: 'Feb',
  mar: 'Mar',
}

const INITIAL_FORM_DATA = {
  sourceId: '',
  procurementPlant: '',
  utility: '',
  utilityCode: '',
  material: '',
  materialCode: '',
  uom: '',
  processUnit: '',
  processPlantName: '',
  processPlantCode: '',
  cppPlantId: '',
  normParameterFkId: '',
  aopYear: '',
  remarks: '',
  ...MONTH_FIELDS.reduce((acc, m) => ({ ...acc, [m]: '' }), {}),
}

const INITIAL_FORM_ERROR = {
  cppPlantId: { isError: false, errorMessage: '' },
  sourceId: { isError: false, errorMessage: '' },
  processUnit: { isError: false, errorMessage: '' },
}

const FIELD_LABELS = {
  cppPlantId: 'CPP Plant',
  sourceId: 'Source',
  processUnit: 'Process Unit',
  remarks: 'Remarks',
}

const AddProcessUnitDialog = ({
  open,
  onClose,
  onSuccess,
  editRowData = null,
  sourceRows = [],
  plantRequirementData = [],
  demandKwh = {},
  opHoursBySource = {},
  financialYear = '',
  existingRows = [],
}) => {
  const isEditMode = !!editRowData

  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { year, jmdSelectedPlants } = dataGridStore

  const AOP_YEAR = year?.selectedYear

  const [formData, setFormData] = useState(INITIAL_FORM_DATA)
  const [formError, setFormError] = useState(INITIAL_FORM_ERROR)
  const [isButtonDisabled, setIsButtonDisabled] = useState(false)

  const sameId = (a, b) =>
    a != null && b != null && String(a).toLowerCase() === String(b).toLowerCase()

  // CPP Plant options — same source as AddSourceDialog (jmdSelectedPlants)
  const cppPlantOptions = useMemo(() => {
    const options = (jmdSelectedPlants || []).map((plant) => ({
      value: plant.id,
      label: plant.name || plant.id,
    }))
    // Fallback: keep the current CPP plant selectable even when it is not in
    // jmdSelectedPlants (edit mode, or a source whose plant is outside the
    // current multi-plant selection). Label resolved via the source row's
    // plantName (CPP plant display name from the API).
    const currentPlantId = isEditMode
      ? editRowData?.cppPlantId
      : formData.cppPlantId
    if (currentPlantId && !options.find((o) => sameId(o.value, currentPlantId))) {
      const sourceId = isEditMode
        ? editRowData?.sourceId
        : formData.sourceId
      const sourceRow = (sourceRows || []).find((r) =>
        sameId(r.id, sourceId),
      )
      options.push({
        value: currentPlantId,
        label: sourceRow?.plantName || currentPlantId,
      })
    }
    return options
  }, [
    jmdSelectedPlants,
    isEditMode,
    editRowData,
    formData.cppPlantId,
    formData.sourceId,
    sourceRows,
  ])

  // Sources are filtered to the selected CPP plant — prevents cross-plant
  // allocation when multiple JMD plants (e.g. DTA + SEZ) are selected
  const sourceOptions = useMemo(() => {
    return (sourceRows || [])
      .filter(
        (row) =>
          !formData.cppPlantId ||
          sameId(row.cppPlantFkId, formData.cppPlantId),
      )
      .map((row) => ({
        value: row.id,
        label: `${row.procurementPlant} — ${row.utility} / ${row.material}`,
        procurementPlant: row.procurementPlant,
        utility: row.utility,
        utilityCode: row.utilityCode || '',
        material: row.material,
        materialCode: row.materialCode || '',
        uom: row.uom,
        // FK fields available on the source row (importedPowerPlans API response)
        cppPlantFkId: row.cppPlantFkId || '', // → CPPPlant_FK_ID
        normParameterFkId: row.normParameterFkId || '', // → NormParameter_FK_Id
      }))
  }, [sourceRows, formData.cppPlantId])

  const processUnitOptions = useMemo(() => {
    const seen = new Set()
    const options = []
    plantRequirementData.forEach((item) => {
      // CPP-plant scoping via parentPlantId — the demand row's cppPlantId is a
      // plant code (e.g. "36H1"), while parentPlantId is the CPP plant UUID
      // matching jmdSelectedPlants / CPPImportPower.cppPlantFkId.
      // Rows without a parentPlantId can't be attributed — they are kept.
      if (
        formData.cppPlantId &&
        item.parentPlantId &&
        !sameId(item.parentPlantId, formData.cppPlantId)
      ) {
        return
      }
      const key = item.processPlant
      if (key && !seen.has(key)) {
        seen.add(key)
        options.push({
          value: item.processPlant,
          label: item.processPlant,
          processPlantName: item.processPlant,
          processPlantCode: item.processPlantCode || '',
        })
      }
    })
    return options
  }, [plantRequirementData, formData.cppPlantId])

  const allocatedProcessUnitsForSource = useMemo(() => {
    const sourceId = formData.sourceId
    if (!sourceId) return new Set()
    const dataRows = existingRows.filter((row) => !row.isTotal)
    return new Set(
      dataRows
        .filter((row) => row.sourceId === sourceId)
        .map((row) => row.processUnit),
    )
  }, [formData.sourceId, existingRows])

  const remainingBalanceBySource = useMemo(() => {
    const sourceId = formData.sourceId
    if (!sourceId) return {}
    const source = sourceRows.find((s) => s.id === sourceId)
    if (!source) return {}
    const dataRows = existingRows.filter((row) => !row.isTotal)
    const allocatedByMonth = {}
    MONTH_FIELDS.forEach((m) => {
      allocatedByMonth[m] = dataRows
        .filter((row) => row.sourceId === sourceId)
        .reduce((sum, row) => sum + (parseFloat(row[m]) || 0), 0)
    })
    const remaining = {}
    MONTH_FIELDS.forEach((m) => {
      const sourceQty = parseFloat(source[m]) || 0
      remaining[m] = Math.max(0, sourceQty - allocatedByMonth[m])
    })
    return remaining
  }, [formData.sourceId, sourceRows, existingRows])

  // Max MW per month for the selected process unit + source.
  // Uses the source's operational hours (fallback: full calendar hours).
  const maxPossibleByProcessUnit = useMemo(
    () =>
      getMonthlyMaxMap(
        demandKwh,
        opHoursBySource,
        formData.processUnit,
        formData.sourceId,
        financialYear,
      ),
    [
      demandKwh,
      opHoursBySource,
      formData.processUnit,
      formData.sourceId,
      financialYear,
    ],
  )

  // True when the selected source has operational hours that differ from
  // full calendar hours (i.e. shutdown/operational hours were updated)
  const sourceOpHoursUpdated = useMemo(() => {
    const srcHours = opHoursBySource?.[formData.sourceId]
    if (!srcHours) return false
    return MONTH_FIELDS.some((m) => {
      const opHrs = parseFloat(srcHours[m]) || 0
      const calendarHrs = getHoursInMonth(m, financialYear)
      return opHrs > 0 && Math.abs(opHrs - calendarHrs) > 0.01
    })
  }, [opHoursBySource, formData.sourceId, financialYear])

  useEffect(() => {
    if (open) {
      if (editRowData) {
        setFormData({
          sourceId: editRowData.sourceId || '',
          procurementPlant: editRowData.procurementPlant || '',
          utility: editRowData.utility || '',
          utilityCode: editRowData.utilityCode || '',
          material: editRowData.material || '',
          materialCode: editRowData.materialCode || '',
          uom: editRowData.uom || '',
          processUnit: editRowData.processUnit || '',
          processPlantName: editRowData.processPlantName || '',
          processPlantCode: editRowData.processPlantCode || '',
          cppPlantId: editRowData.cppPlantId || '',
          normParameterFkId: editRowData.normParameterFkId || '',
          aopYear: editRowData.aopYear || '',
          remarks: editRowData.remarks || '',
          ...MONTH_FIELDS.reduce(
            (acc, m) => ({ ...acc, [m]: editRowData[m] ?? '' }),
            {},
          ),
        })
      } else {
        setFormData({
          ...INITIAL_FORM_DATA,
          // Auto-select when only one CPP plant is selected
          cppPlantId:
            jmdSelectedPlants?.length === 1 ? jmdSelectedPlants[0].id : '',
        })
      }
      setFormError(INITIAL_FORM_ERROR)
      setIsButtonDisabled(false)
    }
  }, [open, editRowData, jmdSelectedPlants])

  const handleFieldChange = (field, value) => {
    setFormData((prev) => {
      const next = { ...prev, [field]: value }
      if (field === 'cppPlantId') {
        // Changing the CPP plant invalidates the source/process-unit
        // selection and any auto-filled monthly values
        next.sourceId = ''
        next.procurementPlant = ''
        next.utility = ''
        next.utilityCode = ''
        next.material = ''
        next.materialCode = ''
        next.uom = ''
        next.normParameterFkId = ''
        next.processUnit = ''
        next.processPlantName = ''
        next.processPlantCode = ''
        MONTH_FIELDS.forEach((m) => {
          next[m] = ''
        })
      }
      if (field === 'sourceId') {
        const selected = sourceOptions.find((o) => o.value === value)
        if (selected) {
          next.procurementPlant = selected.procurementPlant
          next.utility = selected.utility
          next.utilityCode = selected.utilityCode
          next.material = selected.material
          next.materialCode = selected.materialCode
          next.uom = selected.uom
          // Capture FK fields from source row — correct per-row for JMD multi-plant.
          // Use the canonical cppPlantOptions value so the Select display
          // matches (API returns lowercase UUIDs, options may be uppercase).
          const matchingPlant = cppPlantOptions.find((o) =>
            sameId(o.value, selected.cppPlantFkId),
          )
          next.cppPlantId = matchingPlant
            ? matchingPlant.value
            : selected.cppPlantFkId // → CPPPlant_FK_ID
          next.normParameterFkId = selected.normParameterFkId // → NormParameter_FK_Id
        }
      }
      if (field === 'processUnit') {
        // Capture processPlantName and processPlantCode from the selected option
        const selectedOption = processUnitOptions.find((o) => o.value === value)
        next.processPlantName = selectedOption?.processPlantName || ''
        next.processPlantCode = selectedOption?.processPlantCode || ''
        // Note: cppPlantId comes from the source selection above, not from processUnit

        const maxVals = getMonthlyMaxMap(
          demandKwh,
          opHoursBySource,
          value,
          next.sourceId,
          financialYear,
        )
        if (maxVals) {
          MONTH_FIELDS.forEach((m) => {
            const maxPossible = maxVals[m]
            const remaining = remainingBalanceBySource[m] || 0
            const defaultVal = Math.min(maxPossible, remaining)
            next[m] = Math.round(defaultVal * 100) / 100
          })
        }
      }
      return next
    })
    if (formError[field]?.isError) {
      setFormError((prev) => ({
        ...prev,
        [field]: { isError: false, errorMessage: '' },
      }))
    }
  }

  const validateForm = () => {
    let isValid = true
    const newErrors = { ...INITIAL_FORM_ERROR }

    if (!formData.cppPlantId) {
      newErrors.cppPlantId = {
        isError: true,
        errorMessage: `${FIELD_LABELS.cppPlantId} is required`,
      }
      isValid = false
    }
    if (!formData.sourceId) {
      newErrors.sourceId = {
        isError: true,
        errorMessage: `${FIELD_LABELS.sourceId} is required`,
      }
      isValid = false
    }
    if (!formData.processUnit) {
      newErrors.processUnit = {
        isError: true,
        errorMessage: `${FIELD_LABELS.processUnit} is required`,
      }
      isValid = false
    }

    const maxVals = maxPossibleByProcessUnit
    if (maxVals) {
      MONTH_FIELDS.forEach((m) => {
        const val = Math.round((parseFloat(formData[m]) || 0) * 100) / 100
        if (val > maxVals[m] + 0.01) {
          isValid = false
        }
      })
    }

    setFormError(newErrors)
    return isValid
  }

  const handleSave = () => {
    if (!validateForm()) return

    setIsButtonDisabled(true)
    try {
      const payload = {
        id: isEditMode ? editRowData.id : null,
        cppPlantId: formData.cppPlantId, // → CPPPlant_FK_ID   (from source row)
        sourceId: formData.sourceId, // → ImportPower_FK_ID
        normParameterFkId: formData.normParameterFkId, // → NormParameter_FK_Id (from source row)
        processPlantName: formData.processPlantName,
        processPlantCode: formData.processPlantCode,
        procurementPlant: formData.procurementPlant,
        utility: formData.utility,
        utilityCode: formData.utilityCode,
        material: formData.material,
        materialCode: formData.materialCode,
        uom: formData.uom,
        processUnit: formData.processUnit,
        aopYear: AOP_YEAR,
        remarks: formData.remarks,
        ...MONTH_FIELDS.reduce(
          (acc, m) => ({ ...acc, [m]: parseFloat(formData[m]) || 0 }),
          {},
        ),
      }

      onClose()
      if (onSuccess) onSuccess(payload)
    } catch (error) {
      console.error('Error saving process unit allocation:', error)
    } finally {
      setIsButtonDisabled(false)
    }
  }

  const handleCancel = () => {
    onClose()
  }

  return (
    <Dialog open={open} onClose={handleCancel} maxWidth='md' fullWidth>
      <DialogTitle sx={{ borderBottom: '1px solid #ccc' }}>
        <Typography variant='h5' className='dialog-title'>
          {isEditMode
            ? 'Edit Process Unit Allocation'
            : 'Add Process Unit Allocation'}
        </Typography>
      </DialogTitle>
      <DialogContent dividers>
        <Box sx={{ mt: 2 }}>
          <Grid container spacing={2}>
            <Grid item xs={12}>
              <TextField
                select
                fullWidth
                label='CPP Plant'
                value={formData.cppPlantId}
                onChange={(e) =>
                  handleFieldChange('cppPlantId', e.target.value)
                }
                error={formError.cppPlantId.isError}
                helperText={formError.cppPlantId.errorMessage}
                required
                size='small'
                disabled={isEditMode}
              >
                {cppPlantOptions.map((option) => (
                  <MenuItem key={option.value} value={option.value}>
                    {option.label}
                  </MenuItem>
                ))}
              </TextField>
            </Grid>

            <Grid item xs={12}>
              <TextField
                select
                fullWidth
                label={FIELD_LABELS.sourceId}
                value={formData.sourceId}
                onChange={(e) => handleFieldChange('sourceId', e.target.value)}
                error={formError.sourceId.isError}
                helperText={formError.sourceId.errorMessage}
                required
                size='small'
                // Dependent on CPP Plant — enabled only after a plant is selected
                disabled={isEditMode || !formData.cppPlantId}
              >
                {sourceOptions.map((option) => (
                  <MenuItem key={option.value} value={option.value}>
                    {option.label}
                  </MenuItem>
                ))}
              </TextField>
            </Grid>

            <Grid item xs={6}>
              <TextField
                fullWidth
                label='Plant'
                value={formData.procurementPlant}
                size='small'
                disabled
              />
            </Grid>

            <Grid item xs={6}>
              <TextField
                fullWidth
                label='UOM'
                value={formData.uom}
                size='small'
                disabled
              />
            </Grid>

            <Grid item xs={12}>
              <TextField
                select
                fullWidth
                label={FIELD_LABELS.processUnit}
                value={formData.processUnit}
                onChange={(e) =>
                  handleFieldChange('processUnit', e.target.value)
                }
                error={formError.processUnit.isError}
                helperText={formError.processUnit.errorMessage}
                required
                size='small'
                // Dependent on CPP Plant — enabled only after a plant is selected
                disabled={!formData.cppPlantId}
              >
                {processUnitOptions.map((option) => {
                  const isAllocated = allocatedProcessUnitsForSource.has(
                    option.value,
                  )
                  const isEditingSameRow =
                    isEditMode && editRowData.processUnit === option.value
                  const isDisabled = isAllocated && !isEditingSameRow
                  return (
                    <MenuItem
                      key={option.value}
                      value={option.value}
                      disabled={isDisabled}
                    >
                      {option.label}
                      {isDisabled ? ' (Already allocated)' : ''}
                    </MenuItem>
                  )
                })}
              </TextField>
            </Grid>

            <Grid item xs={12}>
              <Typography variant='caption' color='error'>
                Note: Max values are the process unit&apos;s monthly Power_Dis
                demand (kWh) converted to average MW (kWh ÷ 1000 ÷ hours in
                month). Monthly quantities cannot exceed the Max shown for that
                month.
              </Typography>
            </Grid>

            {sourceOpHoursUpdated && (
              <Grid item xs={12}>
                <Typography variant='caption' color='warning.main'>
                  Warning: Operational hours for the selected power source
                  have been updated. Max values above are calculated using
                  these operational hours instead of full calendar hours.
                </Typography>
              </Grid>
            )}

            {MONTH_FIELDS.map((m) => {
              const maxVal = maxPossibleByProcessUnit?.[m]
              const currentVal =
                Math.round((parseFloat(formData[m]) || 0) * 100) / 100
              const isError = maxVal !== undefined && currentVal > maxVal + 0.01
              return (
                <Grid item xs={3} key={m}>
                  <TextField
                    fullWidth
                    type='number'
                    label={MONTH_LABELS[m]}
                    value={formData[m]}
                    onChange={(e) => handleFieldChange(m, e.target.value)}
                    size='small'
                    error={isError}
                    helperText={
                      maxVal !== undefined
                        ? `Max: ${maxVal.toFixed(2)} MW${isError ? ' — Exceeded!' : ''}`
                        : ''
                    }
                  />
                </Grid>
              )
            })}

            <Grid item xs={12}>
              <TextField
                fullWidth
                label={FIELD_LABELS.remarks}
                value={formData.remarks}
                onChange={(e) => handleFieldChange('remarks', e.target.value)}
                size='small'
              />
            </Grid>
          </Grid>
        </Box>
      </DialogContent>
      <DialogActions>
        <Button
          onClick={handleCancel}
          color='secondary'
          disabled={isButtonDisabled}
          className='btn-no'
        >
          Cancel
        </Button>
        <Button
          onClick={handleSave}
          variant='contained'
          disabled={isButtonDisabled}
          className='btn-save'
          startIcon={
            <Box component='img' src={SaveImageIcon} className='w16-icon' />
          }
        >
          {isButtonDisabled ? 'Saving...' : 'Save'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}

export default AddProcessUnitDialog
