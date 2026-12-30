import AdminPanelSettingsOutlinedIcon from '@mui/icons-material/AdminPanelSettingsOutlined'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import ArrowForwardIcon from '@mui/icons-material/ArrowForward'
import RestartAltIcon from '@mui/icons-material/RestartAlt'
import SaveOutlinedIcon from '@mui/icons-material/SaveOutlined'
import VerifiedUserOutlinedIcon from '@mui/icons-material/VerifiedUserOutlined'
import { Box, Button, Chip, Paper, Stack, Typography } from '@mui/material'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import Notification from 'components/Utilities/Notification'
import Config from 'consts/index'
import { useEffect, useMemo, useRef, useState } from 'react'
import { useSelector } from 'react-redux'
import { DataService } from 'services/DataService'
import Step1UsersAndVerticals from './grant-all-access/Step1UsersAndVerticals'
import Step2AccessConfig from './grant-all-access/Step2AccessConfig'
import {
  buildGrantAccessPayload,
  collectPlantIdsForVerticals,
  fetchPlantScreensMap,
  verticalHasValidCustomSelection,
} from './grant-all-access/grantAccessUtils'

const GrantAllAccess = ({ keycloak, plantSiteData = [] }) => {
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const aopYear =
    dataGridStore?.year?.selectedYear || localStorage.getItem('year') || ''

  const [activePage, setActivePage] = useState(1)
  const [selectedUsers, setSelectedUsers] = useState([])
  const [inputValue, setInputValue] = useState('')
  const [searchOptions, setSearchOptions] = useState([])
  const [searchLoading, setSearchLoading] = useState(false)
  const [open, setOpen] = useState(false)

  const [selectedVerticals, setSelectedVerticals] = useState([])
  const [verticalFilter, setVerticalFilter] = useState('')

  const [customModeByVertical, setCustomModeByVertical] = useState({})
  const [siteSelections, setSiteSelections] = useState({})
  const [plantSelections, setPlantSelections] = useState({})
  const [screenSelections, setScreenSelections] = useState({})

  const [expandedSites, setExpandedSites] = useState({})
  const [expandedPlants, setExpandedPlants] = useState({})
  const [collapsedGroups, setCollapsedGroups] = useState({})
  const [siteFilters, setSiteFilters] = useState({})
  const [plantFilters, setPlantFilters] = useState({})
  const [screenFilters, setScreenFilters] = useState({})

  const [screensByPlant, setScreensByPlant] = useState({})
  const [loadingPlantIds, setLoadingPlantIds] = useState({})
  const [resolvedYear, setResolvedYear] = useState(aopYear)
  const [saving, setSaving] = useState(false)
  const [snackbarOpen, setSnackbarOpen] = useState(false)
  const [snackbarData, setSnackbarData] = useState({
    message: '',
    severity: 'info',
  })

  const searchAbortControllerRef = useRef(null)
  const searchDebounceRef = useRef(null)
  const latestSearchQueryRef = useRef('')

  const cancelPendingUserSearch = () => {
    if (searchDebounceRef.current) {
      clearTimeout(searchDebounceRef.current)
      searchDebounceRef.current = null
    }
    if (searchAbortControllerRef.current) {
      searchAbortControllerRef.current.abort()
      searchAbortControllerRef.current = null
    }
  }

  useEffect(() => {
    return () => cancelPendingUserSearch()
  }, [])

  useEffect(() => {
    if (aopYear) {
      setResolvedYear(aopYear)
    }
  }, [aopYear])

  const verticalMetaMap = useMemo(() => {
    const map = {}
    plantSiteData.forEach((vertical) => {
      const validSites = (vertical?.sites || []).filter(
        (s) => (s.plants || []).length > 0,
      )
      const plantCount = validSites.reduce(
        (sum, s) => sum + (s.plants || []).length,
        0,
      )
      map[vertical.id] = {
        siteCount: validSites.length,
        plantCount,
      }
    })
    return map
  }, [plantSiteData])

  const filteredVerticals = useMemo(() => {
    const query = verticalFilter.trim().toLowerCase()
    if (!query) return plantSiteData
    return plantSiteData.filter((v) =>
      (v.displayName || v.name || '').toLowerCase().includes(query),
    )
  }, [plantSiteData, verticalFilter])

  const allVerticalsSelected =
    plantSiteData.length > 0 &&
    selectedVerticals.length === plantSiteData.length

  useEffect(() => {
    if (allVerticalsSelected && activePage === 2) {
      setActivePage(1)
    }
  }, [allVerticalsSelected, activePage])

  const expandedCustomPlantIds = useMemo(() => {
    if (allVerticalsSelected) return []
    const ids = new Set()
    Object.entries(expandedPlants).forEach(([key, isExpanded]) => {
      if (!isExpanded) return
      const [vId, , pId] = key.split('::')
      if (selectedVerticals.includes(vId) && customModeByVertical[vId] && pId) {
        ids.add(pId)
      }
    })
    return Array.from(ids)
  }, [
    allVerticalsSelected,
    expandedPlants,
    selectedVerticals,
    customModeByVertical,
  ])

  const ensurePlantScreensLoaded = async (plantIds) => {
    if (!keycloak || plantIds.length === 0) return null
    let effectiveYear = aopYear || resolvedYear
    if (!effectiveYear) {
      const years = await DataService.getAopyears(keycloak)
      effectiveYear =
        years?.find((item) => item.currentYear == 1)?.AOPYear || ''
      if (effectiveYear) {
        setResolvedYear(effectiveYear)
      }
    }
    if (!effectiveYear) return null

    const cachedForYear = screensByPlant[effectiveYear] || {}
    const missingIds = plantIds.filter((pid) => pid && !cachedForYear[pid])
    if (missingIds.length === 0) {
      return { effectiveYear, map: cachedForYear }
    }

    setLoadingPlantIds((prev) => {
      const next = { ...prev }
      missingIds.forEach((pid) => {
        next[pid] = true
      })
      return next
    })

    try {
      const newlyFetched = await fetchPlantScreensMap({
        plantIds: missingIds,
        existingScreensByPlant: cachedForYear,
        keycloak,
        aopYear: effectiveYear,
      })
      const merged = { ...cachedForYear, ...newlyFetched }
      if (Object.keys(newlyFetched).length > 0) {
        setScreensByPlant((prev) => ({
          ...prev,
          [effectiveYear]: {
            ...(prev[effectiveYear] || {}),
            ...newlyFetched,
          },
        }))
      }
      return { effectiveYear, map: merged }
    } finally {
      setLoadingPlantIds((prev) => {
        const next = { ...prev }
        missingIds.forEach((pid) => {
          delete next[pid]
        })
        return next
      })
    }
  }

  useEffect(() => {
    if (expandedCustomPlantIds.length === 0) return
    ensurePlantScreensLoaded(expandedCustomPlantIds).catch((err) => {
      console.error('Failed to fetch plant screens:', err)
    })
  }, [expandedCustomPlantIds])

  const effectiveYearForView = aopYear || resolvedYear

  const allSelectedVerticalsValid = useMemo(() => {
    if (selectedVerticals.length === 0) return false
    if (allVerticalsSelected) return true
    return selectedVerticals.every(
      (vId) =>
        !customModeByVertical[vId] ||
        verticalHasValidCustomSelection({
          verticalId: vId,
          siteSelections,
          plantSelections,
          screenSelections,
        }),
    )
  }, [
    selectedVerticals,
    allVerticalsSelected,
    customModeByVertical,
    siteSelections,
    plantSelections,
    screenSelections,
  ])

  const selectedSummary = useMemo(() => {
    let siteCount = 0
    let plantCount = 0
    selectedVerticals.forEach((vId) => {
      if (allVerticalsSelected || !customModeByVertical[vId]) {
        const meta = verticalMetaMap[vId]
        if (meta) {
          siteCount += meta.siteCount
          plantCount += meta.plantCount
        }
      } else {
        const vSites = siteSelections[vId] || []
        siteCount += vSites.length
        vSites.forEach((sId) => {
          plantCount += (plantSelections[vId]?.[sId] || []).length
        })
      }
    })
    return { siteCount, plantCount }
  }, [
    selectedVerticals,
    allVerticalsSelected,
    customModeByVertical,
    verticalMetaMap,
    siteSelections,
    plantSelections,
  ])

  const handleSearchChange = (value) => {
    latestSearchQueryRef.current = value
    cancelPendingUserSearch()

    if (value.trim().length <= 2) {
      setSearchOptions([])
      setSearchLoading(false)
      return
    }

    setSearchLoading(true)
    searchDebounceRef.current = setTimeout(async () => {
      const controller = new AbortController()
      searchAbortControllerRef.current = controller

      try {
        const url = `${Config.CaseEngineUrl}/task/users/search?search=${encodeURIComponent(value)}`
        const resp = await fetch(url, {
          method: 'GET',
          headers: {
            Accept: 'application/json',
            'Content-Type': 'application/json',
            Authorization: `Bearer ${keycloak.token}`,
          },
          signal: controller.signal,
        })

        if (!resp.ok) {
          throw new Error(`API Error: ${resp.status} ${resp.statusText}`)
        }

        const res = await resp.json()
        if (
          !controller.signal.aborted &&
          latestSearchQueryRef.current === value
        ) {
          setSearchOptions(res?.data || [])
        }
      } catch (err) {
        if (err?.name === 'AbortError') {
          return
        }
        console.error('Search user API failed:', err)
      } finally {
        if (searchAbortControllerRef.current === controller) {
          searchAbortControllerRef.current = null
          setSearchLoading(false)
        }
      }
    }, 250)
  }

  const toggleVertical = (verticalId) => {
    setSelectedVerticals((prev) =>
      prev.includes(verticalId)
        ? prev.filter((id) => id !== verticalId)
        : [...prev, verticalId],
    )
  }

  const handleToggleAllVerticals = () => {
    setSelectedVerticals(
      allVerticalsSelected ? [] : plantSiteData.map((v) => v.id),
    )
  }

  const setVerticalMode = (vertical, mode) => {
    if (!mode) return
    setCustomModeByVertical((prev) => ({
      ...prev,
      [vertical.id]: mode === 'custom',
    }))
  }

  const toggleSiteInVertical = (verticalId, siteObj) => {
    const siteId = siteObj.id
    const currentSites = siteSelections[verticalId] || []
    const isRemoving = currentSites.includes(siteId)

    setSiteSelections((prev) => ({
      ...prev,
      [verticalId]: isRemoving
        ? (prev[verticalId] || []).filter((id) => id !== siteId)
        : [...(prev[verticalId] || []), siteId],
    }))

    const siteKey = `${verticalId}::${siteId}`
    if (!isRemoving) {
      setExpandedSites((prev) => ({ ...prev, [siteKey]: true }))
      const plants = siteObj.plants || []
      if (plants.length === 1) {
        const pId = plants[0].id
        setPlantSelections((prev) => ({
          ...prev,
          [verticalId]: {
            ...(prev[verticalId] || {}),
            [siteId]: [pId],
          },
        }))
        setExpandedPlants((prev) => ({
          ...prev,
          [`${verticalId}::${siteId}::${pId}`]: true,
        }))
      }
    } else {
      setExpandedSites((prev) => ({ ...prev, [siteKey]: false }))
    }
  }

  const handleToggleAllSitesInVertical = (vertical) => {
    const validSites = (vertical?.sites || []).filter(
      (s) => (s.plants || []).length > 0,
    )
    const currentSites = siteSelections[vertical.id] || []
    const allSelected =
      validSites.length > 0 && currentSites.length === validSites.length

    setSiteSelections((prev) => ({
      ...prev,
      [vertical.id]: allSelected ? [] : validSites.map((s) => s.id),
    }))
  }

  const togglePlantInSite = (verticalId, siteId, plantId) => {
    const currentPlants = plantSelections[verticalId]?.[siteId] || []
    const isRemoving = currentPlants.includes(plantId)

    setPlantSelections((prev) => ({
      ...prev,
      [verticalId]: {
        ...(prev[verticalId] || {}),
        [siteId]: isRemoving
          ? currentPlants.filter((id) => id !== plantId)
          : [...currentPlants, plantId],
      },
    }))

    const plantKey = `${verticalId}::${siteId}::${plantId}`
    setExpandedPlants((prev) => ({ ...prev, [plantKey]: !isRemoving }))
  }

  const handleToggleAllPlantsInSite = (verticalId, siteObj) => {
    const plants = siteObj.plants || []
    const currentPlants = plantSelections[verticalId]?.[siteObj.id] || []
    const allSelected =
      plants.length > 0 && currentPlants.length === plants.length

    setPlantSelections((prev) => ({
      ...prev,
      [verticalId]: {
        ...(prev[verticalId] || {}),
        [siteObj.id]: allSelected ? [] : plants.map((p) => p.id),
      },
    }))
  }

  const toggleScreenInPlant = (verticalId, siteId, plantId, screenKey) => {
    const currentScreens =
      screenSelections[verticalId]?.[siteId]?.[plantId] || []
    const isRemoving = currentScreens.includes(screenKey)

    setScreenSelections((prev) => ({
      ...prev,
      [verticalId]: {
        ...(prev[verticalId] || {}),
        [siteId]: {
          ...(prev[verticalId]?.[siteId] || {}),
          [plantId]: isRemoving
            ? currentScreens.filter((s) => s !== screenKey)
            : [...currentScreens, screenKey],
        },
      },
    }))
  }

  const toggleGroupScreensInPlant = (
    verticalId,
    siteId,
    plantId,
    groupScreens,
  ) => {
    const currentScreens =
      screenSelections[verticalId]?.[siteId]?.[plantId] || []
    const currentSet = new Set(currentScreens)
    const allInGroupSelected =
      groupScreens.length > 0 && groupScreens.every((s) => currentSet.has(s))

    let nextScreens
    if (allInGroupSelected) {
      const groupSet = new Set(groupScreens)
      nextScreens = currentScreens.filter((s) => !groupSet.has(s))
    } else {
      groupScreens.forEach((s) => currentSet.add(s))
      nextScreens = Array.from(currentSet)
    }

    setScreenSelections((prev) => ({
      ...prev,
      [verticalId]: {
        ...(prev[verticalId] || {}),
        [siteId]: {
          ...(prev[verticalId]?.[siteId] || {}),
          [plantId]: nextScreens,
        },
      },
    }))
  }

  const handleSelectAllScreensForPlant = async (
    verticalId,
    siteId,
    plantId,
  ) => {
    const result = await ensurePlantScreensLoaded([plantId])
    const allFlat = result?.map?.[plantId]?.flat || []
    const currentScreens =
      screenSelections[verticalId]?.[siteId]?.[plantId] || []
    const allSelected =
      allFlat.length > 0 && currentScreens.length === allFlat.length

    setScreenSelections((prev) => ({
      ...prev,
      [verticalId]: {
        ...(prev[verticalId] || {}),
        [siteId]: {
          ...(prev[verticalId]?.[siteId] || {}),
          [plantId]: allSelected ? [] : [...allFlat],
        },
      },
    }))
  }

  const handleReset = () => {
    cancelPendingUserSearch()
    setActivePage(1)
    setSelectedUsers([])
    setInputValue('')
    setSearchOptions([])
    setSearchLoading(false)
    setSelectedVerticals([])
    setVerticalFilter('')
    setCustomModeByVertical({})
    setSiteSelections({})
    setPlantSelections({})
    setScreenSelections({})
    setExpandedSites({})
    setExpandedPlants({})
    setCollapsedGroups({})
    setSiteFilters({})
    setPlantFilters({})
    setScreenFilters({})
  }

  const handleSave = async () => {
    if (selectedUsers.length === 0 || selectedVerticals.length === 0) {
      setSnackbarData({
        message: 'Please select at least one user and one vertical.',
        severity: 'warning',
      })
      setSnackbarOpen(true)
      return
    }

    if (!allSelectedVerticalsValid) {
      setSnackbarData({
        message:
          'Please select at least one site, plant, and screen for each customized vertical.',
        severity: 'warning',
      })
      setSnackbarOpen(true)
      return
    }

    setSaving(true)
    try {
      let effectiveYear = aopYear || resolvedYear
      if (!effectiveYear) {
        const years = await DataService.getAopyears(keycloak)
        effectiveYear =
          years?.find((item) => item.currentYear == 1)?.AOPYear || ''
      }

      if (!effectiveYear) {
        throw new Error('AOP Year is not available')
      }

      const fullAccessVerticalIds = allVerticalsSelected
        ? selectedVerticals
        : selectedVerticals.filter((vId) => !customModeByVertical[vId])

      let mergedScreensByPlant = screensByPlant[effectiveYear] || {}

      if (fullAccessVerticalIds.length > 0) {
        const plantIds = collectPlantIdsForVerticals(
          fullAccessVerticalIds,
          plantSiteData,
        )
        const newlyFetched = await fetchPlantScreensMap({
          plantIds,
          existingScreensByPlant: mergedScreensByPlant,
          keycloak,
          aopYear: effectiveYear,
        })

        if (Object.keys(newlyFetched).length > 0) {
          mergedScreensByPlant = {
            ...mergedScreensByPlant,
            ...newlyFetched,
          }
          setScreensByPlant((prev) => ({
            ...prev,
            [effectiveYear]: {
              ...(prev[effectiveYear] || {}),
              ...newlyFetched,
            },
          }))
        }
      }

      const payload = buildGrantAccessPayload({
        selectedUsers,
        selectedVerticals,
        allVerticalsSelected,
        customModeByVertical,
        plantSiteData,
        mergedScreensByPlant,
        siteSelections,
        plantSelections,
        screenSelections,
      })

      const res = await DataService.updateUserPlants(keycloak, payload)
      if (res?.status !== 200) {
        throw new Error('Failed to update user')
      }

      setSnackbarData({
        message: 'User Access Granted successfully!',
        severity: 'success',
      })
      setSnackbarOpen(true)
      handleReset()
    } catch (error) {
      console.error('Grant all access failed:', error)
      setSnackbarData({
        message: 'Failed to update user. Please try again.',
        severity: 'error',
      })
      setSnackbarOpen(true)
    } finally {
      setSaving(false)
    }
  }

  const selectedVerticalObjects = useMemo(
    () =>
      selectedVerticals
        .map((vId) => plantSiteData.find((v) => v.id === vId))
        .filter(Boolean),
    [selectedVerticals, plantSiteData],
  )

  return (
    <Paper
      elevation={0}
      sx={{
        borderRadius: '12px',
        border: '1px solid #e2e8f0',
        bgcolor: '#ffffff',
        boxShadow: '0 4px 20px rgba(15, 23, 42, 0.04)',
        overflow: 'hidden',
      }}
    >
      <LoaderBackdrop open={saving} />

      {/* Header with 2-Page Indicator */}
      <Box
        sx={{
          px: 2,
          py: 1.25,
          background: 'linear-gradient(135deg, #f8fafc 0%, #eff6ff 100%)',
          borderBottom: '1px solid #e2e8f0',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          flexWrap: 'wrap',
          gap: 1,
        }}
      >
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.25 }}>
          <Box
            sx={{
              width: 32,
              height: 32,
              borderRadius: '8px',
              bgcolor: '#dbeafe',
              color: '#2563eb',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            <AdminPanelSettingsOutlinedIcon sx={{ fontSize: 18 }} />
          </Box>
          <Box>
            <Typography
              sx={{
                fontWeight: 700,
                fontSize: '0.92rem',
                color: '#0f172a',
                lineHeight: 1.2,
              }}
            >
              Grant All Access
            </Typography>
            <Typography sx={{ fontSize: '0.72rem', color: '#64748b' }}>
              {activePage === 1
                ? 'Page 1 of 2: Select Users & Verticals'
                : 'Page 2 of 2: Configure Sites, Plants & Screens'}
            </Typography>
          </Box>
        </Box>

        <Stack direction='row' spacing={0.75} flexWrap='wrap' useFlexGap>
          <Chip
            size='small'
            label='1. Users & Verticals'
            onClick={() => setActivePage(1)}
            sx={{
              height: 22,
              fontWeight: 700,
              fontSize: '0.71rem',
              cursor: 'pointer',
              bgcolor: activePage === 1 ? '#2563eb' : '#e2e8f0',
              color: activePage === 1 ? '#ffffff' : '#475569',
            }}
          />
          {!allVerticalsSelected && (
            <Chip
              size='small'
              label='2. Sites, Plants & Screens'
              onClick={() => {
                if (selectedUsers.length > 0 && selectedVerticals.length > 0) {
                  setActivePage(2)
                }
              }}
              sx={{
                height: 22,
                fontWeight: 700,
                fontSize: '0.71rem',
                cursor:
                  selectedUsers.length > 0 && selectedVerticals.length > 0
                    ? 'pointer'
                    : 'default',
                bgcolor: activePage === 2 ? '#2563eb' : '#e2e8f0',
                color: activePage === 2 ? '#ffffff' : '#475569',
              }}
            />
          )}
        </Stack>
      </Box>

      {/* Page 1: Users & Verticals */}
      {activePage === 1 && (
        <Step1UsersAndVerticals
          selectedUsers={selectedUsers}
          setSelectedUsers={setSelectedUsers}
          inputValue={inputValue}
          setInputValue={setInputValue}
          searchOptions={searchOptions}
          setSearchOptions={setSearchOptions}
          searchLoading={searchLoading}
          setSearchLoading={setSearchLoading}
          open={open}
          setOpen={setOpen}
          handleSearchChange={handleSearchChange}
          cancelPendingUserSearch={cancelPendingUserSearch}
          plantSiteData={plantSiteData}
          filteredVerticals={filteredVerticals}
          selectedVerticals={selectedVerticals}
          verticalFilter={verticalFilter}
          setVerticalFilter={setVerticalFilter}
          verticalMetaMap={verticalMetaMap}
          allVerticalsSelected={allVerticalsSelected}
          toggleVertical={toggleVertical}
          handleToggleAllVerticals={handleToggleAllVerticals}
        />
      )}

      {/* Page 2: Vertical > Site > Plant > Screen Groups > Screens */}
      {activePage === 2 && !allVerticalsSelected && (
        <Step2AccessConfig
          selectedUsers={selectedUsers}
          selectedVerticalObjects={selectedVerticalObjects}
          verticalMetaMap={verticalMetaMap}
          customModeByVertical={customModeByVertical}
          setVerticalMode={setVerticalMode}
          siteSelections={siteSelections}
          plantSelections={plantSelections}
          screenSelections={screenSelections}
          expandedSites={expandedSites}
          setExpandedSites={setExpandedSites}
          expandedPlants={expandedPlants}
          setExpandedPlants={setExpandedPlants}
          collapsedGroups={collapsedGroups}
          setCollapsedGroups={setCollapsedGroups}
          siteFilters={siteFilters}
          setSiteFilters={setSiteFilters}
          plantFilters={plantFilters}
          setPlantFilters={setPlantFilters}
          screenFilters={screenFilters}
          setScreenFilters={setScreenFilters}
          screensByPlant={screensByPlant}
          loadingPlantIds={loadingPlantIds}
          effectiveYearForView={effectiveYearForView}
          toggleSiteInVertical={toggleSiteInVertical}
          handleToggleAllSitesInVertical={handleToggleAllSitesInVertical}
          togglePlantInSite={togglePlantInSite}
          handleToggleAllPlantsInSite={handleToggleAllPlantsInSite}
          toggleScreenInPlant={toggleScreenInPlant}
          toggleGroupScreensInPlant={toggleGroupScreensInPlant}
          handleSelectAllScreensForPlant={handleSelectAllScreensForPlant}
        />
      )}

      {/* Scope preview bar */}
      {selectedUsers.length > 0 && allSelectedVerticalsValid && (
        <Box
          sx={{
            mx: 2,
            mb: 1.5,
            px: 1.5,
            py: 0.85,
            borderRadius: '8px',
            bgcolor: '#f0fdf4',
            border: '1px solid #bbf7d0',
            display: 'flex',
            alignItems: 'center',
            gap: 1,
          }}
        >
          <VerifiedUserOutlinedIcon sx={{ fontSize: 17, color: '#16a34a' }} />
          <Typography
            sx={{ fontSize: '0.76rem', color: '#166534', fontWeight: 500 }}
          >
            Ready to grant access for{' '}
            <strong>
              {selectedUsers.length} user{selectedUsers.length === 1 ? '' : 's'}
            </strong>{' '}
            across{' '}
            <strong>
              {selectedVerticals.length} vertical
              {selectedVerticals.length === 1 ? '' : 's'}
            </strong>{' '}
            ({selectedSummary.siteCount} site
            {selectedSummary.siteCount === 1 ? '' : 's'},{' '}
            {selectedSummary.plantCount} plant
            {selectedSummary.plantCount === 1 ? '' : 's'}).
          </Typography>
        </Box>
      )}

      {/* Footer */}
      <Box
        sx={{
          px: 2,
          py: 1.25,
          bgcolor: '#f8fafc',
          borderTop: '1px solid #e2e8f0',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 1,
        }}
      >
        <Box>
          {activePage === 2 && (
            <Button
              variant='outlined'
              size='small'
              startIcon={<ArrowBackIcon sx={{ fontSize: 16 }} />}
              onClick={() => setActivePage(1)}
              disabled={saving}
              sx={{
                textTransform: 'none',
                borderRadius: '8px',
                borderColor: '#cbd5e1',
                color: '#475569',
                fontWeight: 600,
                fontSize: '0.78rem',
                px: 1.75,
              }}
            >
              Back
            </Button>
          )}
        </Box>

        <Stack direction='row' spacing={1}>
          <Button
            variant='outlined'
            size='small'
            startIcon={<RestartAltIcon sx={{ fontSize: 16 }} />}
            onClick={handleReset}
            disabled={
              saving || (!selectedUsers.length && !selectedVerticals.length)
            }
            sx={{
              textTransform: 'none',
              borderRadius: '8px',
              borderColor: '#cbd5e1',
              color: '#475569',
              fontWeight: 600,
              fontSize: '0.78rem',
              px: 1.75,
            }}
          >
            Reset
          </Button>

          {activePage === 1 && !allVerticalsSelected ? (
            <Button
              variant='contained'
              size='small'
              endIcon={<ArrowForwardIcon sx={{ fontSize: 16 }} />}
              onClick={() => setActivePage(2)}
              disabled={!selectedUsers.length || !selectedVerticals.length}
              sx={{
                textTransform: 'none',
                borderRadius: '8px',
                bgcolor: '#2563eb',
                fontWeight: 600,
                fontSize: '0.78rem',
                px: 2.25,
                boxShadow: '0 2px 6px rgba(37, 99, 235, 0.25)',
                '&:hover': { bgcolor: '#1d4ed8' },
              }}
            >
              Next: Configure Access
            </Button>
          ) : (
            <Button
              variant='contained'
              size='small'
              startIcon={<SaveOutlinedIcon sx={{ fontSize: 16 }} />}
              onClick={handleSave}
              disabled={
                saving || !selectedUsers.length || !selectedVerticals.length
              }
              sx={{
                textTransform: 'none',
                borderRadius: '8px',
                bgcolor: '#2563eb',
                fontWeight: 600,
                fontSize: '0.78rem',
                px: 2.25,
                boxShadow: '0 2px 6px rgba(37, 99, 235, 0.25)',
                '&:hover': { bgcolor: '#1d4ed8' },
              }}
            >
              Save
            </Button>
          )}
        </Stack>
      </Box>

      <Notification
        open={snackbarOpen}
        message={snackbarData?.message || ''}
        severity={snackbarData?.severity || 'info'}
        onClose={() => setSnackbarOpen(false)}
      />
    </Paper>
  )
}

export default GrantAllAccess
