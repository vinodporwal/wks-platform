import CheckCircleIcon from '@mui/icons-material/CheckCircle'
import ExpandLessIcon from '@mui/icons-material/ExpandLess'
import ExpandMoreIcon from '@mui/icons-material/ExpandMore'
import PersonOutlineIcon from '@mui/icons-material/PersonOutline'
import RadioButtonUncheckedIcon from '@mui/icons-material/RadioButtonUnchecked'
import TuneIcon from '@mui/icons-material/Tune'
import {
  Avatar,
  Box,
  Button,
  Chip,
  Collapse,
  Stack,
  TextField,
  ToggleButton,
  ToggleButtonGroup,
  Typography,
} from '@mui/material'
import PlantScreensSection from './PlantScreensSection'
import { getInitials, verticalHasValidCustomSelection } from './grantAccessUtils'

const Step2AccessConfig = ({
  selectedUsers,
  selectedVerticalObjects,
  verticalMetaMap,
  customModeByVertical,
  setVerticalMode,
  siteSelections,
  plantSelections,
  screenSelections,
  expandedSites,
  setExpandedSites,
  expandedPlants,
  setExpandedPlants,
  collapsedGroups,
  setCollapsedGroups,
  siteFilters,
  setSiteFilters,
  plantFilters,
  setPlantFilters,
  screenFilters,
  setScreenFilters,
  screensByPlant,
  loadingPlantIds,
  effectiveYearForView,
  toggleSiteInVertical,
  handleToggleAllSitesInVertical,
  togglePlantInSite,
  handleToggleAllPlantsInSite,
  toggleScreenInPlant,
  toggleGroupScreensInPlant,
  handleSelectAllScreensForPlant,
}) => {
  return (
    <Box sx={{ p: 2 }}>
      {/* Target Users Banner */}
      <Box
        sx={{
          mb: 1.5,
          px: 1.5,
          py: 1,
          borderRadius: '10px',
          border: '2px solid #cbd5e1',
          bgcolor: '#f8fafc',
          display: 'flex',
          alignItems: 'center',
          flexWrap: 'wrap',
          gap: 1,
        }}
      >
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.6 }}>
          <PersonOutlineIcon sx={{ fontSize: 17, color: '#475569' }} />
          <Typography
            sx={{ fontSize: '0.76rem', fontWeight: 700, color: '#334155' }}
          >
            Assigning access to:
          </Typography>
        </Box>
        <Stack direction='row' flexWrap='wrap' gap={0.65}>
          {selectedUsers.map((user) => (
            <Chip
              key={user.id}
              size='small'
              avatar={
                <Avatar
                  sx={{
                    bgcolor: '#2563eb !important',
                    color: '#ffffff !important',
                    fontSize: '0.62rem !important',
                    fontWeight: 700,
                  }}
                >
                  {getInitials(user)}
                </Avatar>
              }
              label={user.username}
              sx={{
                height: 23,
                borderRadius: '6px',
                bgcolor: '#eff6ff',
                color: '#1e3a8a',
                fontWeight: 600,
                fontSize: '0.73rem',
                border: '1px solid #bfdbfe',
              }}
            />
          ))}
        </Stack>
      </Box>

      <Stack spacing={1.5}>
        {selectedVerticalObjects.map((vertical, vIdx) => {
          const isCustom = Boolean(customModeByVertical[vertical.id])
          const validSites = (vertical?.sites || []).filter(
            (s) => (s.plants || []).length > 0,
          )
          const vSelectedSiteIds = siteSelections[vertical.id] || []
          const allSitesInV =
            validSites.length > 0 &&
            vSelectedSiteIds.length === validSites.length
          const meta = verticalMetaMap[vertical.id] || {
            siteCount: 0,
            plantCount: 0,
          }
          const isCustomValid =
            !isCustom ||
            verticalHasValidCustomSelection({
              verticalId: vertical.id,
              siteSelections,
              plantSelections,
              screenSelections,
            })

          const siteQuery = (siteFilters[vertical.id] || '')
            .trim()
            .toLowerCase()
          const filteredSites = siteQuery
            ? validSites.filter((s) =>
                (s.displayName || s.name || '')
                  .toLowerCase()
                  .includes(siteQuery),
              )
            : validSites

          return (
            <Box
              key={vertical.id}
              sx={{
                borderRadius: '10px',
                border: '2px solid #94a3b8',
                bgcolor: '#ffffff',
                overflow: 'hidden',
              }}
            >
              {/* Vertical Header (Subtle slate-blue) */}
              <Box
                sx={{
                  px: 1.5,
                  py: 0.9,
                  bgcolor: '#eff6ff',
                  borderBottom: isCustom ? '2px solid #cbd5e1' : 'none',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  flexWrap: 'wrap',
                  gap: 1,
                }}
              >
                <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.85 }}>
                  <Chip
                    size='small'
                    label='VERTICAL'
                    sx={{
                      height: 17,
                      fontSize: '0.58rem',
                      fontWeight: 700,
                      bgcolor: '#dbeafe',
                      color: '#1e40af',
                      '& .MuiChip-label': { px: 0.65 },
                    }}
                  />
                  <Typography
                    sx={{
                      fontWeight: 700,
                      fontSize: '0.84rem',
                      color: '#0f172a',
                    }}
                  >
                    {`${vIdx + 1}. ${vertical.displayName || vertical.name}`}
                  </Typography>
                  <Chip
                    size='small'
                    label={
                      isCustom
                        ? isCustomValid
                          ? `${vSelectedSiteIds.length}/${validSites.length} Sites`
                          : 'Select site, plant & screen'
                        : `All ${meta.siteCount} Sites • ${meta.plantCount} Plants • All Screens`
                    }
                    sx={{
                      height: 19,
                      fontSize: '0.67rem',
                      fontWeight: 600,
                      bgcolor: isCustom
                        ? isCustomValid
                          ? '#ffffff'
                          : '#fef3c7'
                        : '#ecfdf5',
                      color: isCustom
                        ? isCustomValid
                          ? '#1e40af'
                          : '#b45309'
                        : '#047857',
                      border: '1px solid #e2e8f0',
                    }}
                  />
                </Box>

                <ToggleButtonGroup
                  size='small'
                  exclusive
                  value={isCustom ? 'custom' : 'all'}
                  onChange={(e, val) => setVerticalMode(vertical, val)}
                  sx={{
                    bgcolor: '#ffffff',
                    borderRadius: '7px',
                    '& .MuiToggleButton-root': {
                      textTransform: 'none',
                      fontSize: '0.7rem',
                      fontWeight: 600,
                      px: 1.1,
                      py: 0.25,
                      borderColor: '#cbd5e1',
                    },
                    '& .Mui-selected': {
                      bgcolor: '#2563eb !important',
                      color: '#ffffff !important',
                    },
                  }}
                >
                  <ToggleButton value='all'>All Sites &amp; Screens</ToggleButton>
                  <ToggleButton value='custom'>
                    <TuneIcon sx={{ fontSize: 13, mr: 0.4 }} />
                    Customize
                  </ToggleButton>
                </ToggleButtonGroup>
              </Box>

              {/* Sites Section inside Vertical */}
              {isCustom && (
                <Box sx={{ p: 1.25, bgcolor: '#f8fafc' }}>
                  <Box
                    sx={{
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      flexWrap: 'wrap',
                      gap: 1,
                      mb: 1,
                    }}
                  >
                    <Typography
                      sx={{
                        fontSize: '0.72rem',
                        fontWeight: 700,
                        color: '#475569',
                        textTransform: 'uppercase',
                      }}
                    >
                      {`Sites (${vSelectedSiteIds.length}/${validSites.length})`}
                    </Typography>
                    <Stack direction='row' spacing={1} alignItems='center'>
                      {validSites.length > 6 && (
                        <TextField
                          size='small'
                          value={siteFilters[vertical.id] || ''}
                          onChange={(e) =>
                            setSiteFilters((prev) => ({
                              ...prev,
                              [vertical.id]: e.target.value,
                            }))
                          }
                          placeholder='Filter sites...'
                          sx={{
                            width: 170,
                            '& .MuiOutlinedInput-root': {
                              height: 26,
                              borderRadius: '6px',
                              bgcolor: '#ffffff',
                              fontSize: '0.74rem',
                            },
                          }}
                        />
                      )}
                      {validSites.length > 1 && (
                        <Button
                          size='small'
                          onClick={() =>
                            handleToggleAllSitesInVertical(vertical)
                          }
                          sx={{
                            textTransform: 'none',
                            fontSize: '0.71rem',
                            fontWeight: 600,
                            color: '#2563eb',
                            minWidth: 'auto',
                            py: 0,
                          }}
                        >
                          {allSitesInV ? 'Clear Sites' : 'Select All Sites'}
                        </Button>
                      )}
                    </Stack>
                  </Box>

                  <Box sx={{ maxHeight: 380, overflowY: 'auto', pr: 0.5 }}>
                    <Stack spacing={0.9}>
                      {filteredSites.map((siteObj) => {
                        const isSiteSelected = vSelectedSiteIds.includes(
                          siteObj.id,
                        )
                        const siteKey = `${vertical.id}::${siteObj.id}`
                        const isSiteExpanded =
                          isSiteSelected && Boolean(expandedSites[siteKey])
                        const sitePlants = siteObj.plants || []
                        const selectedPlantIdsForSite =
                          plantSelections[vertical.id]?.[siteObj.id] || []
                        const allPlantsInSite =
                          sitePlants.length > 0 &&
                          selectedPlantIdsForSite.length === sitePlants.length

                        const plantQuery = (plantFilters[siteKey] || '')
                          .trim()
                          .toLowerCase()
                        const filteredPlants = plantQuery
                          ? sitePlants.filter((p) =>
                              (p.displayName || p.name || '')
                                .toLowerCase()
                                .includes(plantQuery),
                            )
                          : sitePlants

                        return (
                          <Box
                            key={siteKey}
                            sx={{
                              borderRadius: '8px',
                              border: '2px solid',
                              borderColor: isSiteSelected
                                ? '#60a5fa'
                                : '#cbd5e1',
                              bgcolor: '#ffffff',
                            }}
                          >
                            {/* Site Header (Subtle ice-blue) */}
                            <Box
                              sx={{
                                px: 1.25,
                                py: 0.65,
                                bgcolor: isSiteSelected ? '#f0f9ff' : '#f8fafc',
                                borderBottom: isSiteExpanded
                                  ? '2px solid #cbd5e1'
                                  : 'none',
                                borderRadius: isSiteExpanded
                                  ? '6px 6px 0 0'
                                  : '6px',
                                display: 'flex',
                                alignItems: 'center',
                                justifyContent: 'space-between',
                                gap: 1,
                              }}
                            >
                              <Box
                                onClick={() =>
                                  toggleSiteInVertical(vertical.id, siteObj)
                                }
                                role='button'
                                tabIndex={0}
                                onKeyDown={(e) => {
                                  if (e.key === 'Enter' || e.key === ' ') {
                                    e.preventDefault()
                                    toggleSiteInVertical(vertical.id, siteObj)
                                  }
                                }}
                                sx={{
                                  display: 'flex',
                                  alignItems: 'center',
                                  gap: 0.75,
                                  cursor: 'pointer',
                                  userSelect: 'none',
                                  flex: 1,
                                  minWidth: 0,
                                }}
                              >
                                {isSiteSelected ? (
                                  <CheckCircleIcon
                                    sx={{
                                      fontSize: 16,
                                      color: '#0284c7',
                                      flexShrink: 0,
                                    }}
                                  />
                                ) : (
                                  <RadioButtonUncheckedIcon
                                    sx={{
                                      fontSize: 16,
                                      color: '#94a3b8',
                                      flexShrink: 0,
                                    }}
                                  />
                                )}
                                <Chip
                                  size='small'
                                  label='SITE'
                                  sx={{
                                    height: 16,
                                    fontSize: '0.57rem',
                                    fontWeight: 700,
                                    bgcolor: '#e0f2fe',
                                    color: '#0369a1',
                                    '& .MuiChip-label': { px: 0.6 },
                                  }}
                                />
                                <Typography
                                  sx={{
                                    fontSize: '0.79rem',
                                    fontWeight: 700,
                                    color: '#0f172a',
                                  }}
                                >
                                  {siteObj.displayName || siteObj.name}
                                </Typography>
                                <Typography
                                  sx={{ fontSize: '0.7rem', color: '#64748b' }}
                                >
                                  {isSiteSelected
                                    ? `(${selectedPlantIdsForSite.length}/${sitePlants.length} Plants)`
                                    : `(${sitePlants.length} Plant${sitePlants.length === 1 ? '' : 's'})`}
                                </Typography>
                              </Box>

                              {isSiteSelected && (
                                <Stack
                                  direction='row'
                                  spacing={0.5}
                                  alignItems='center'
                                >
                                  {sitePlants.length > 1 && (
                                    <Button
                                      size='small'
                                      onClick={() =>
                                        handleToggleAllPlantsInSite(
                                          vertical.id,
                                          siteObj,
                                        )
                                      }
                                      sx={{
                                        textTransform: 'none',
                                        fontSize: '0.69rem',
                                        fontWeight: 600,
                                        color: '#0284c7',
                                        minWidth: 'auto',
                                        py: 0,
                                        px: 0.75,
                                      }}
                                    >
                                      {allPlantsInSite
                                        ? 'Clear Plants'
                                        : 'All Plants'}
                                    </Button>
                                  )}
                                  <Button
                                    size='small'
                                    onClick={() =>
                                      setExpandedSites((prev) => ({
                                        ...prev,
                                        [siteKey]: !isSiteExpanded,
                                      }))
                                    }
                                    sx={{
                                      minWidth: 26,
                                      p: 0.25,
                                      color: '#475569',
                                    }}
                                  >
                                    {isSiteExpanded ? (
                                      <ExpandLessIcon sx={{ fontSize: 18 }} />
                                    ) : (
                                      <ExpandMoreIcon sx={{ fontSize: 18 }} />
                                    )}
                                  </Button>
                                </Stack>
                              )}
                            </Box>

                            {/* Plants inside expanded Site */}
                            <Collapse in={isSiteExpanded} unmountOnExit>
                              <Box
                                sx={{
                                  px: 1.25,
                                  pb: 1.15,
                                  pt: 0.75,
                                  bgcolor: '#fafbfc',
                                }}
                              >
                                {sitePlants.length > 6 && (
                                  <TextField
                                    size='small'
                                    value={plantFilters[siteKey] || ''}
                                    onChange={(e) =>
                                      setPlantFilters((prev) => ({
                                        ...prev,
                                        [siteKey]: e.target.value,
                                      }))
                                    }
                                    placeholder='Filter plants...'
                                    sx={{
                                      mb: 0.85,
                                      width: 220,
                                      '& .MuiOutlinedInput-root': {
                                        height: 26,
                                        borderRadius: '6px',
                                        bgcolor: '#ffffff',
                                        fontSize: '0.73rem',
                                      },
                                    }}
                                  />
                                )}

                                <Box
                                  sx={{
                                    maxHeight: 300,
                                    overflowY: 'auto',
                                    pl: 1,
                                    borderLeft: '2px solid #93c5fd',
                                  }}
                                >
                                  <Stack spacing={0.85}>
                                    {filteredPlants.map((plantObj) => {
                                      const isPlantSelected =
                                        selectedPlantIdsForSite.includes(
                                          plantObj.id,
                                        )
                                      const plantKey = `${vertical.id}::${siteObj.id}::${plantObj.id}`
                                      const isPlantExpanded =
                                        isPlantSelected &&
                                        Boolean(expandedPlants[plantKey])

                                      const plantEntry =
                                        screensByPlant[effectiveYearForView]?.[
                                          plantObj.id
                                        ]
                                      const screenGroups =
                                        plantEntry?.groups || []
                                      const totalScreensCount =
                                        plantEntry?.flat?.length || 0
                                      const isPlantLoading = Boolean(
                                        loadingPlantIds[plantObj.id],
                                      )
                                      const selectedPlantScreens =
                                        screenSelections[vertical.id]?.[
                                          siteObj.id
                                        ]?.[plantObj.id] || []
                                      const allPlantScreensSelected =
                                        totalScreensCount > 0 &&
                                        selectedPlantScreens.length ===
                                          totalScreensCount

                                      return (
                                        <Box
                                          key={plantKey}
                                          sx={{
                                            borderRadius: '8px',
                                            border: '2px solid',
                                            borderColor: isPlantSelected
                                              ? '#94a3b8'
                                              : '#cbd5e1',
                                            bgcolor: '#ffffff',
                                          }}
                                        >
                                          {/* Plant Row (Subtle cool-gray) */}
                                          <Box
                                            sx={{
                                              px: 1,
                                              py: 0.55,
                                              bgcolor: isPlantSelected
                                                ? '#f1f5f9'
                                                : '#f8fafc',
                                              borderBottom: isPlantExpanded
                                                ? '2px solid #cbd5e1'
                                                : 'none',
                                              borderRadius: isPlantExpanded
                                                ? '6px 6px 0 0'
                                                : '6px',
                                              display: 'flex',
                                              alignItems: 'center',
                                              justifyContent: 'space-between',
                                              gap: 1,
                                            }}
                                          >
                                            <Box
                                              onClick={() =>
                                                togglePlantInSite(
                                                  vertical.id,
                                                  siteObj.id,
                                                  plantObj.id,
                                                )
                                              }
                                              role='button'
                                              tabIndex={0}
                                              onKeyDown={(e) => {
                                                if (
                                                  e.key === 'Enter' ||
                                                  e.key === ' '
                                                ) {
                                                  e.preventDefault()
                                                  togglePlantInSite(
                                                    vertical.id,
                                                    siteObj.id,
                                                    plantObj.id,
                                                  )
                                                }
                                              }}
                                              sx={{
                                                display: 'flex',
                                                alignItems: 'center',
                                                gap: 0.7,
                                                cursor: 'pointer',
                                                userSelect: 'none',
                                                flex: 1,
                                              }}
                                            >
                                              {isPlantSelected ? (
                                                <CheckCircleIcon
                                                  sx={{
                                                    fontSize: 15,
                                                    color: '#2563eb',
                                                  }}
                                                />
                                              ) : (
                                                <RadioButtonUncheckedIcon
                                                  sx={{
                                                    fontSize: 15,
                                                    color: '#94a3b8',
                                                  }}
                                                />
                                              )}
                                              <Chip
                                                size='small'
                                                label='PLANT'
                                                sx={{
                                                  height: 15,
                                                  fontSize: '0.56rem',
                                                  fontWeight: 700,
                                                  bgcolor: '#e2e8f0',
                                                  color: '#334155',
                                                  '& .MuiChip-label': {
                                                    px: 0.55,
                                                  },
                                                }}
                                              />
                                              <Typography
                                                sx={{
                                                  fontSize: '0.77rem',
                                                  fontWeight: 700,
                                                  color: '#0f172a',
                                                }}
                                              >
                                                {plantObj.displayName ||
                                                  plantObj.name}
                                              </Typography>
                                              {isPlantSelected && (
                                                <Chip
                                                  size='small'
                                                  label={
                                                    totalScreensCount > 0
                                                      ? `${selectedPlantScreens.length}/${totalScreensCount} Screens`
                                                      : `${selectedPlantScreens.length} Screens`
                                                  }
                                                  sx={{
                                                    height: 17,
                                                    fontSize: '0.65rem',
                                                    fontWeight: 600,
                                                    bgcolor:
                                                      selectedPlantScreens.length >
                                                      0
                                                        ? '#ecfdf5'
                                                        : '#ffffff',
                                                    color:
                                                      selectedPlantScreens.length >
                                                      0
                                                        ? '#047857'
                                                        : '#475569',
                                                  }}
                                                />
                                              )}
                                            </Box>

                                            {isPlantSelected && (
                                              <Stack
                                                direction='row'
                                                spacing={0.5}
                                                alignItems='center'
                                              >
                                                <Button
                                                  size='small'
                                                  onClick={() =>
                                                    handleSelectAllScreensForPlant(
                                                      vertical.id,
                                                      siteObj.id,
                                                      plantObj.id,
                                                    )
                                                  }
                                                  sx={{
                                                    textTransform: 'none',
                                                    fontSize: '0.68rem',
                                                    fontWeight: 600,
                                                    color: '#2563eb',
                                                    minWidth: 'auto',
                                                    py: 0,
                                                    px: 0.75,
                                                  }}
                                                >
                                                  {allPlantScreensSelected
                                                    ? 'Clear Screens'
                                                    : 'All Screens'}
                                                </Button>
                                                <Button
                                                  size='small'
                                                  onClick={() =>
                                                    setExpandedPlants(
                                                      (prev) => ({
                                                        ...prev,
                                                        [plantKey]:
                                                          !isPlantExpanded,
                                                      }),
                                                    )
                                                  }
                                                  sx={{
                                                    minWidth: 24,
                                                    p: 0.2,
                                                    color: '#475569',
                                                  }}
                                                >
                                                  {isPlantExpanded ? (
                                                    <ExpandLessIcon
                                                      sx={{ fontSize: 17 }}
                                                    />
                                                  ) : (
                                                    <ExpandMoreIcon
                                                      sx={{ fontSize: 17 }}
                                                    />
                                                  )}
                                                </Button>
                                              </Stack>
                                            )}
                                          </Box>

                                          {/* Screen Groups & Screens inside Plant */}
                                          <Collapse
                                            in={isPlantExpanded}
                                            unmountOnExit
                                          >
                                            <Box
                                              sx={{
                                                px: 1.25,
                                                pb: 1,
                                                pt: 0.75,
                                                bgcolor: '#ffffff',
                                                borderRadius: '0 0 6px 6px',
                                              }}
                                            >
                                              <PlantScreensSection
                                                verticalId={vertical.id}
                                                siteId={siteObj.id}
                                                plantId={plantObj.id}
                                                plantKey={plantKey}
                                                screenGroups={screenGroups}
                                                totalScreensCount={
                                                  totalScreensCount
                                                }
                                                isPlantLoading={isPlantLoading}
                                                selectedPlantScreens={
                                                  selectedPlantScreens
                                                }
                                                screenFilter={
                                                  screenFilters[plantKey] || ''
                                                }
                                                onScreenFilterChange={(
                                                  k,
                                                  val,
                                                ) =>
                                                  setScreenFilters((prev) => ({
                                                    ...prev,
                                                    [k]: val,
                                                  }))
                                                }
                                                collapsedGroups={
                                                  collapsedGroups
                                                }
                                                onToggleGroupCollapse={(
                                                  gKey,
                                                ) =>
                                                  setCollapsedGroups(
                                                    (prev) => ({
                                                      ...prev,
                                                      [gKey]: !prev[gKey],
                                                    }),
                                                  )
                                                }
                                                onToggleGroupScreens={
                                                  toggleGroupScreensInPlant
                                                }
                                                onToggleScreen={
                                                  toggleScreenInPlant
                                                }
                                              />
                                            </Box>
                                          </Collapse>
                                        </Box>
                                      )
                                    })}
                                  </Stack>
                                </Box>
                              </Box>
                            </Collapse>
                          </Box>
                        )
                      })}
                    </Stack>
                  </Box>
                </Box>
              )}
            </Box>
          )
        })}
      </Stack>
    </Box>
  )
}

export default Step2AccessConfig
