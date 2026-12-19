import React, { useState, useEffect, useMemo } from 'react'
import {
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  TextField,
  Autocomplete,
  Button,
  Box,
  Grid,
  Typography,
} from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import { getRoleName } from 'services/role-service'
import { InputApiService } from 'components/aop-phase-two/services/cpp/jmd/inputApiService'
import { UtilityPlantApiServiceV2 } from 'components/aop-phase-two/services/cpp/jmd/utilityPlantApiServiceV2'
import { SaveIcon as SaveImageIcon } from 'assets/images/icons'

const INITIAL_FORM_DATA = {
  cppPlant: '',
  procurementPlant: '',
  utilityPlant: '',
  utilityNormId: '',
  utilityCostCenter: '',
  materialCostCenter: '',
  name: '',
  displayName: '',
  sapCode: '',
  uom: 'MW',
}

const INITIAL_FORM_ERROR = {
  cppPlant: { isError: false, errorMessage: '' },
  procurementPlant: { isError: false, errorMessage: '' },
  utilityPlant: { isError: false, errorMessage: '' },
  utilityNormId: { isError: false, errorMessage: '' },
  utilityCostCenter: { isError: false, errorMessage: '' },
  materialCostCenter: { isError: false, errorMessage: '' },
  name: { isError: false, errorMessage: '' },
  displayName: { isError: false, errorMessage: '' },
  sapCode: { isError: false, errorMessage: '' },
  uom: { isError: false, errorMessage: '' },
}

// Fields that are required for form submission
const REQUIRED_FIELDS = [
  'cppPlant',
  'procurementPlant',
  'utilityPlant',
  'utilityNormId',
  'utilityCostCenter',
  'materialCostCenter',
  'name',
  'sapCode',
  'uom',
]

// Human-readable labels for each field
const FIELD_LABELS = {
  cppPlant: 'CPP Plant',
  procurementPlant: 'Procurement Plant',
  utilityPlant: 'Utility Plant',
  utilityNormId: 'Utility Norm',
  utilityCostCenter: 'Utility Cost Center',
  materialCostCenter: 'Material Cost Center',
  name: 'Name',
  displayName: 'Display Name',
  sapCode: 'SAP Code',
  uom: 'UOM',
}

// UUIDs from different sources (Redux plant list vs SQL-backed APIs) can
// differ in casing — compare ids case-insensitively everywhere.
const sameId = (a, b) =>
  a != null && b != null && String(a).toLowerCase() === String(b).toLowerCase()

// Cost center option label: "Name - CODE (PlantName)"
const costCenterLabel = (option) => {
  const nameCode = [option.label, option.code].filter(Boolean).join(' - ')
  return option.plantName ? `${nameCode} (${option.plantName})` : nameCode
}

const AddSourceDialog = ({ open, onClose, onSuccess, editRowData = null }) => {
  const keycloak = useSession()
  const isEditMode = !!editRowData

  const [formData, setFormData] = useState(INITIAL_FORM_DATA)
  const [formError, setFormError] = useState(INITIAL_FORM_ERROR)
  const [isButtonDisabled, setIsButtonDisabled] = useState(false)
  const [submitError, setSubmitError] = useState('')
  const [procurementPlantOptions, setProcurementPlantOptions] = useState([])
  const [utilityPlantOptions, setUtilityPlantOptions] = useState([])
  const [costCenterOptions, setCostCenterOptions] = useState([])
  const [utilityNormParameters, setUtilityNormParameters] = useState([])

  // Read plant list, year, and role flags from the global store
  const { jmdSelectedPlants, year, oldYear, isReleased } = useSelector(
    (state) => state.dataGridStore,
  )

  const IS_OLD_YEAR = oldYear?.oldYear
  const IS_RELEASED = isReleased
  const READ_ONLY = getRoleName(keycloak, IS_OLD_YEAR, IS_RELEASED)
  const AOP_YEAR = year?.selectedYear

  const cppPlantOptions = useMemo(() => {
    const options = (jmdSelectedPlants || []).map((plant) => ({
      value: plant.id,
      label: plant.name || plant.id,
    }))
    if (isEditMode && editRowData?.cppPlantFkId) {
      if (!options.find((o) => sameId(o.value, editRowData.cppPlantFkId))) {
        options.push({
          value: editRowData.cppPlantFkId,
          label: editRowData.plantName || editRowData.cppPlantFkId,
        })
      }
    }
    return options
  }, [jmdSelectedPlants, isEditMode, editRowData])

  // Fetch utility plants and cost centers from the CPPPlantFuelSourceMapping
  // plant cluster of the selected CPP plant — same cross-plant source as the
  // Fixed Consumption dialog (e.g. C2 -> DTA, DTA-PCG; SEZ -> SEZ-PCG).
  // The same plant list powers both Procurement Plant and Utility Plant
  // dropdowns (cross-plant selection). Utility norm parameters are fetched
  // separately via getNormParameters (same API as SR Mapping screen).
  useEffect(() => {
    const fetchPlantOptions = async () => {
      if (!formData.cppPlant) {
        setProcurementPlantOptions([])
        setUtilityPlantOptions([])
        setCostCenterOptions([])
        setUtilityNormParameters([])
        return
      }
      try {
        const response =
          await UtilityPlantApiServiceV2.getFixedConsumptionPlantOptions(
            keycloak,
            formData.cppPlant,
          )
        if (response && response.data) {
          const data = response.data

          // ── Plant options (cross-plant) — shared by procurement + utility ──
          const plantOpts = (data.plants || []).map((plant) => ({
            value: plant.plantId,
            label: plant.plantName || plant.plantCode || plant.plantId,
            code: plant.plantCode || '',
            mainPlantName: plant.mainPlantName || '',
          }))

          // In edit mode, ensure existing plant selections are present
          if (isEditMode) {
            // Procurement plant fallback
            if (
              editRowData?.importPlantFkId &&
              !plantOpts.find((o) =>
                sameId(o.value, editRowData.importPlantFkId),
              )
            ) {
              plantOpts.push({
                value: editRowData.importPlantFkId,
                label:
                  editRowData.procurementPlant || editRowData.importPlantFkId,
                code: '',
                mainPlantName: '',
              })
            }
            // Utility plant fallback
            if (
              editRowData?.utilityPlantId &&
              !plantOpts.find((o) =>
                sameId(o.value, editRowData.utilityPlantId),
              )
            ) {
              plantOpts.push({
                value: editRowData.utilityPlantId,
                label:
                  editRowData.utilityPlantName || editRowData.utilityPlantId,
                code: '',
                mainPlantName: '',
              })
            }
          }

          // Set both dropdowns to the same cross-plant options
          setProcurementPlantOptions(plantOpts)
          setUtilityPlantOptions(plantOpts)

          // Default-select utility plant if none selected yet
          if (plantOpts.length > 0) {
            setFormData((prev) => ({
              ...prev,
              utilityPlant: prev.utilityPlant || plantOpts[0].value,
            }))
          }

          // ── Cost center options (cross-plant) ──
          const ccOpts = (data.costCenters || []).map((cc) => ({
            value: cc.id,
            label: cc.costCenterName || cc.id,
            code: cc.costCenterCode || '',
            plantName: cc.cppPlantName || '',
          }))

          // In edit mode, ensure existing cost center selections are present
          if (isEditMode) {
            const extras = []
            if (
              editRowData?.utilityCostCenterId &&
              !ccOpts.find((o) =>
                sameId(o.value, editRowData.utilityCostCenterId),
              )
            ) {
              extras.push({
                value: editRowData.utilityCostCenterId,
                label:
                  editRowData.utilityCostCenterName ||
                  editRowData.utilityCostCenterId,
              })
            }
            if (
              editRowData?.materialCostCenterId &&
              !ccOpts.find((o) =>
                sameId(o.value, editRowData.materialCostCenterId),
              )
            ) {
              extras.push({
                value: editRowData.materialCostCenterId,
                label:
                  editRowData.materialCostCenterName ||
                  editRowData.materialCostCenterId,
              })
            }
            ccOpts.push(...extras)
          }
          setCostCenterOptions(ccOpts)
        }
      } catch (error) {
        console.error('Error fetching plant options:', error)
      }
    }

    fetchPlantOptions()
  }, [formData.cppPlant, keycloak, isEditMode, editRowData])

  // Fetch norm parameters for ALL plants linked to the CPP plant —
  // uses the same getNormParameters API as the SR Mapping screen.
  // The API takes the CPP plant ID and returns norms for all sub-plants
  // (via SourceName / CPPProcessPlantsMapping). The utilityNormOptions
  // useMemo filters by plantFkId = selected utilityPlant + normTypeFkId = 1.
  useEffect(() => {
    const fetchNormParameters = async () => {
      if (!formData.cppPlant) {
        setUtilityNormParameters([])
        return
      }
      try {
        const response = await UtilityPlantApiServiceV2.getNormParameters(
          keycloak,
          formData.cppPlant,
        )
        if (response && response.data) {
          const normOpts = (response.data || []).map((np) => ({
            value: np.id || np.displayName || np.name,
            label: np.displayName || np.name,
            sapMaterialCode: np.sapMaterialCode || '',
            uom: np.uom || '',
            plantFkId: np.plantFkId || '',
            normTypeFkId: np.normTypeFkId || '',
          }))
          setUtilityNormParameters(normOpts)
        }
      } catch (error) {
        console.error('Error fetching norm parameters:', error)
        setUtilityNormParameters([])
      }
    }

    fetchNormParameters()
  }, [formData.cppPlant, keycloak])

  // Utility norm options: filter norm parameters by
  // NormType_FK_Id = 1 AND Plant_FK_Id = selected utilityPlant
  const utilityNormOptions = useMemo(() => {
    if (!formData.utilityPlant) return []
    const options = utilityNormParameters.filter(
      (np) =>
        np.normTypeFkId === 1 &&
        sameId(np.plantFkId, formData.utilityPlant),
    )
    // In edit mode, ensure the existing utility norm is present
    if (
      isEditMode &&
      editRowData?.utilityNormParameterFkId &&
      !options.find((o) =>
        sameId(o.value, editRowData.utilityNormParameterFkId),
      )
    ) {
      options.push({
        value: editRowData.utilityNormParameterFkId,
        label:
          editRowData.utilityName ||
          editRowData.utilityNormParameterFkId,
        sapMaterialCode: editRowData.utilityCode || '',
        uom: '',
        plantFkId: editRowData.utilityPlantId || '',
        normTypeFkId: 1,
      })
    }
    return options
  }, [utilityNormParameters, formData.utilityPlant, isEditMode, editRowData])

  // Reset / pre-populate form whenever the dialog opens
  useEffect(() => {
    if (open) {
      if (editRowData) {
        // Edit mode — pre-fill with the row's existing source fields
        setFormData({
          cppPlant: editRowData.cppPlantFkId || '',
          procurementPlant: editRowData.importPlantFkId || '',
          utilityPlant: editRowData.utilityPlantId || '',
          utilityNormId: editRowData.utilityNormParameterFkId || '',
          utilityCostCenter: editRowData.utilityCostCenterId || '',
          materialCostCenter: editRowData.materialCostCenterId || '',
          name: editRowData.materialName || '',
          displayName: editRowData.materialDisplayName || '',
          sapCode: editRowData.materialCode || '',
          uom: editRowData.uom || '',
        })
      } else {
        // Add mode — blank form
        setFormData(INITIAL_FORM_DATA)
      }
      setFormError(INITIAL_FORM_ERROR)
      setIsButtonDisabled(false)
      setSubmitError('')
    }
  }, [open, editRowData])

  const handleFieldChange = (field, value) => {
    setFormData((prev) => {
      const updates = { [field]: value }

      // Reset dependent fields when CPP plant changes — the plant-scoped
      // dropdowns (procurement/utility plants, cost centers) are refetched,
      // so stale ids from the previous plant must not linger in formData.
      if (field === 'cppPlant') {
        updates.procurementPlant = ''
        updates.utilityPlant = ''
        updates.utilityNormId = ''
        updates.utilityCostCenter = ''
        updates.materialCostCenter = ''
      } else if (field === 'utilityPlant') {
        // Reset utility norm when utility plant changes — norm options are
        // filtered by the selected utility plant
        updates.utilityNormId = ''
      }

      return { ...prev, ...updates }
    })
    // Clear error for the changed field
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

    REQUIRED_FIELDS.forEach((field) => {
      const value = formData[field]
      if (!value || value.toString().trim() === '') {
        newErrors[field] = {
          isError: true,
          errorMessage: `${FIELD_LABELS[field]} is required`,
        }
        isValid = false
      }
    })

    setFormError(newErrors)
    return isValid
  }

  // ── API handler ─────────────────────────────────────────────────────────

  const handleSave = async () => {
    if (!validateForm()) return

    setIsButtonDisabled(true)
    try {
      const sourceData = {
        cppPlant: formData.cppPlant,
        procurementPlant: formData.procurementPlant,
        utilityPlant: formData.utilityPlant,
        utilityNormId: formData.utilityNormId,
        utilityCostCenter: formData.utilityCostCenter || null,
        materialCostCenter: formData.materialCostCenter || null,
        name: formData.name,
        displayName: formData.displayName,
        sapCode: formData.sapCode,
        uom: formData.uom,
      }

      if (isEditMode) {
        // Update existing source (V2 — user-selected utility norm)
        await InputApiService.updateSourceV2(
          keycloak,
          editRowData.normParameterFkId,
          {
            procurementPlant: formData.procurementPlant,
            utilityPlant: formData.utilityPlant,
            utilityNormId: formData.utilityNormId,
            utilityCostCenter: formData.utilityCostCenter || null,
            materialCostCenter: formData.materialCostCenter || null,
            name: formData.name,
            displayName: formData.displayName,
            sapCode: formData.sapCode,
            uom: formData.uom,
          },
        )
      } else {
        // Add new source (V2 — user-selected utility norm)
        await InputApiService.addSourceV2(keycloak, {
          ...sourceData,
          aopYear: AOP_YEAR,
        })
      }

      onClose()
      if (onSuccess) onSuccess()
    } catch (error) {
      console.error(
        isEditMode ? 'Error updating source:' : 'Error adding source:',
        error,
      )
      setSubmitError(
        isEditMode
          ? 'Failed to update source. Please try again.'
          : 'Failed to add source. Please try again.',
      )
    } finally {
      setIsButtonDisabled(false)
    }
  }

  const handleCancel = () => {
    onClose()
  }

  return (
    <Dialog open={open} onClose={handleCancel} maxWidth='sm' fullWidth>
      <DialogTitle sx={{ borderBottom: '1px solid #ccc' }}>
        <Typography variant='h4' className='dialog-title'>
          {isEditMode ? 'Edit Source' : 'Add Source'}
        </Typography>
      </DialogTitle>
      <DialogContent dividers>
        <Box sx={{ mt: 2 }}>
          {submitError && (
            <Typography color='error' variant='body2' sx={{ mb: 2 }}>
              {submitError}
            </Typography>
          )}
          <Grid container spacing={2}>
            {/* CPP Plant — autocomplete */}
            <Grid item xs={12}>
              <Autocomplete
                fullWidth
                size='small'
                options={cppPlantOptions}
                getOptionLabel={(option) => option.label}
                value={
                  cppPlantOptions.find((o) =>
                    sameId(o.value, formData.cppPlant),
                  ) || null
                }
                onChange={(e, newValue) =>
                  handleFieldChange('cppPlant', newValue?.value || '')
                }
                disabled={isEditMode}
                renderInput={(params) => (
                  <TextField
                    {...params}
                    label={FIELD_LABELS.cppPlant}
                    required
                    error={formError.cppPlant.isError}
                    helperText={formError.cppPlant.errorMessage}
                  />
                )}
              />
            </Grid>

            {/* Sender group */}
            <Grid item xs={12}>
              <Typography
                variant='h4'
                sx={{ fontWeight: 600, display: 'block' }}
              >
                Sender
              </Typography>
            </Grid>

            {/* Procurement Plant — autocomplete */}
            <Grid item xs={12}>
              <Autocomplete
                fullWidth
                size='small'
                options={procurementPlantOptions}
                getOptionLabel={(option) =>
                  option.mainPlantName
                    ? `${option.label} (${option.mainPlantName})`
                    : option.label
                }
                value={
                  procurementPlantOptions.find((o) =>
                    sameId(o.value, formData.procurementPlant),
                  ) || null
                }
                onChange={(e, newValue) =>
                  handleFieldChange('procurementPlant', newValue?.value || '')
                }
                disabled={isEditMode}
                renderInput={(params) => (
                  <TextField
                    {...params}
                    label={FIELD_LABELS.procurementPlant}
                    required
                    error={formError.procurementPlant.isError}
                    helperText={formError.procurementPlant.errorMessage}
                  />
                )}
              />
            </Grid>

            {/* Name */}
            <Grid item xs={12}>
              <TextField
                fullWidth
                label={FIELD_LABELS.name}
                value={formData.name}
                onChange={(e) => handleFieldChange('name', e.target.value)}
                error={formError.name.isError}
                helperText={formError.name.errorMessage}
                required
                size='small'
                autoFocus
                disabled={isEditMode}
              />
            </Grid>

            {/* Display Name */}
            <Grid item xs={12}>
              <TextField
                fullWidth
                label={FIELD_LABELS.displayName}
                value={formData.displayName}
                onChange={(e) =>
                  handleFieldChange('displayName', e.target.value)
                }
                error={formError.displayName.isError}
                helperText={formError.displayName.errorMessage}
                size='small'
                disabled={isEditMode}
              />
            </Grid>

            {/* SAP Code */}
            <Grid item xs={12}>
              <TextField
                fullWidth
                label={FIELD_LABELS.sapCode}
                value={formData.sapCode}
                onChange={(e) => handleFieldChange('sapCode', e.target.value)}
                error={formError.sapCode.isError}
                helperText={formError.sapCode.errorMessage}
                required
                size='small'
                disabled={isEditMode}
              />
            </Grid>

            {/* UOM */}
            <Grid item xs={12}>
              <TextField
                fullWidth
                label={FIELD_LABELS.uom}
                value={formData.uom}
                onChange={(e) => handleFieldChange('uom', e.target.value)}
                error={formError.uom.isError}
                helperText={formError.uom.errorMessage}
                required
                size='small'
                disabled={isEditMode}
              />
            </Grid>

            {/* Material Cost Center — autocomplete (optional) */}
            <Grid item xs={12}>
              <Autocomplete
                fullWidth
                size='small'
                options={costCenterOptions}
                getOptionLabel={costCenterLabel}
                value={
                  costCenterOptions.find((o) =>
                    sameId(o.value, formData.materialCostCenter),
                  ) || null
                }
                onChange={(e, newValue) =>
                  handleFieldChange('materialCostCenter', newValue?.value || '')
                }
                renderInput={(params) => (
                  <TextField
                    {...params}
                    label={FIELD_LABELS.materialCostCenter}
                    required
                    error={formError.materialCostCenter.isError}
                    helperText={formError.materialCostCenter.errorMessage}
                  />
                )}
              />
            </Grid>

            {/* Receiver group */}
            <Grid item xs={12}>
              <Typography
                variant='h4'
                sx={{ fontWeight: 600, display: 'block' }}
              >
                Receiver
              </Typography>
            </Grid>

            {/* Utility Plant — autocomplete */}
            <Grid item xs={12}>
              <Autocomplete
                fullWidth
                size='small'
                options={utilityPlantOptions}
                getOptionLabel={(option) =>
                  option.mainPlantName
                    ? `${option.label} (${option.mainPlantName})`
                    : option.label
                }
                value={
                  utilityPlantOptions.find((o) =>
                    sameId(o.value, formData.utilityPlant),
                  ) || null
                }
                onChange={(e, newValue) =>
                  handleFieldChange('utilityPlant', newValue?.value || '')
                }
                disabled={isEditMode}
                renderInput={(params) => (
                  <TextField
                    {...params}
                    label={FIELD_LABELS.utilityPlant}
                    required
                    error={formError.utilityPlant.isError}
                    helperText={formError.utilityPlant.errorMessage}
                  />
                )}
              />
            </Grid>

            {/* Utility Norm — autocomplete (NormType=1, filtered by utilityPlant) */}
            <Grid item xs={12}>
              <Autocomplete
                fullWidth
                size='small'
                options={utilityNormOptions}
                getOptionLabel={(option) =>
                  option.sapMaterialCode
                    ? `${option.label} (${option.sapMaterialCode})`
                    : option.label
                }
                value={
                  utilityNormOptions.find((o) =>
                    sameId(o.value, formData.utilityNormId),
                  ) || null
                }
                onChange={(e, newValue) =>
                  handleFieldChange('utilityNormId', newValue?.value || '')
                }
                disabled={isEditMode || !formData.utilityPlant}
                renderInput={(params) => (
                  <TextField
                    {...params}
                    label={FIELD_LABELS.utilityNormId}
                    required
                    error={formError.utilityNormId.isError}
                    helperText={
                      formError.utilityNormId.errorMessage ||
                      (!formData.utilityPlant
                        ? 'Select a utility plant first'
                        : utilityNormOptions.length === 0
                          ? 'No utility norms found for this plant'
                          : '')
                    }
                  />
                )}
              />
            </Grid>

            {/* Utility Cost Center — autocomplete (optional) */}
            <Grid item xs={12}>
              <Autocomplete
                fullWidth
                size='small'
                options={costCenterOptions}
                getOptionLabel={costCenterLabel}
                value={
                  costCenterOptions.find((o) =>
                    sameId(o.value, formData.utilityCostCenter),
                  ) || null
                }
                onChange={(e, newValue) =>
                  handleFieldChange('utilityCostCenter', newValue?.value || '')
                }
                renderInput={(params) => (
                  <TextField
                    {...params}
                    label={FIELD_LABELS.utilityCostCenter}
                    required
                    error={formError.utilityCostCenter.isError}
                    helperText={formError.utilityCostCenter.errorMessage}
                  />
                )}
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
          disabled={isButtonDisabled || READ_ONLY}
          className='btn-save'
          startIcon={
            <Box component='img' src={SaveImageIcon} className='w16-icon' />
          }
        >
          {isButtonDisabled
            ? isEditMode
              ? 'Updating...'
              : 'Saving...'
            : isEditMode
              ? 'Update'
              : 'Save'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}

export default AddSourceDialog
