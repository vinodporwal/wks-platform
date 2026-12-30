import ExpandLessIcon from '@mui/icons-material/ExpandLess'
import ExpandMoreIcon from '@mui/icons-material/ExpandMore'
import RadioButtonCheckedIcon from '@mui/icons-material/RadioButtonChecked'
import RadioButtonUncheckedIcon from '@mui/icons-material/RadioButtonUnchecked'
import {
  Box,
  Button,
  Chip,
  CircularProgress,
  Collapse,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { getLabel } from './grantAccessUtils'

const PlantScreensSection = ({
  verticalId,
  siteId,
  plantId,
  plantKey,
  screenGroups,
  totalScreensCount,
  isPlantLoading,
  selectedPlantScreens,
  screenFilter,
  onScreenFilterChange,
  collapsedGroups,
  onToggleGroupCollapse,
  onToggleGroupScreens,
  onToggleScreen,
}) => {
  const screenQuery = (screenFilter || '').trim().toLowerCase()

  if (isPlantLoading) {
    return (
      <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, py: 0.75 }}>
        <CircularProgress size={14} />
        <Typography sx={{ fontSize: '0.73rem', color: '#64748b' }}>
          Loading screens...
        </Typography>
      </Box>
    )
  }

  if (screenGroups.length === 0) {
    return (
      <Typography sx={{ fontSize: '0.73rem', color: '#94a3b8', py: 0.5 }}>
        No mapped screens found.
      </Typography>
    )
  }

  return (
    <Stack spacing={0.85}>
      {totalScreensCount > 8 && (
        <TextField
          size='small'
          value={screenFilter || ''}
          onChange={(e) => onScreenFilterChange(plantKey, e.target.value)}
          placeholder='Filter screens...'
          sx={{
            maxWidth: 230,
            '& .MuiOutlinedInput-root': {
              height: 26,
              borderRadius: '6px',
              bgcolor: '#ffffff',
              fontSize: '0.73rem',
            },
          }}
        />
      )}

      {screenGroups.map((grp) => {
        const matchingScreens = screenQuery
          ? grp.screens.filter((sKey) =>
              getLabel(sKey).toLowerCase().includes(screenQuery),
            )
          : grp.screens

        if (matchingScreens.length === 0) return null

        const groupKey = `${plantKey}::${grp.groupTitle}`
        const isGroupCollapsed = Boolean(collapsedGroups[groupKey])
        const selectedInGroup = matchingScreens.filter((s) =>
          selectedPlantScreens.includes(s),
        )
        const allInGroup = selectedInGroup.length === matchingScreens.length

        return (
          <Box
            key={groupKey}
            sx={{
              borderRadius: '8px',
              border: '2px solid #cbd5e1',
              bgcolor: '#ffffff',
              overflow: 'hidden',
            }}
          >
            {/* Screen Group Header (Subtle slate) */}
            <Box
              sx={{
                px: 1,
                py: 0.5,
                bgcolor: '#f1f5f9',
                borderBottom: isGroupCollapsed ? 'none' : '1px solid #e2e8f0',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                gap: 1,
              }}
            >
              <Box
                onClick={() => onToggleGroupCollapse(groupKey)}
                sx={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 0.6,
                  cursor: 'pointer',
                  userSelect: 'none',
                }}
              >
                {isGroupCollapsed ? (
                  <ExpandMoreIcon sx={{ fontSize: 16, color: '#475569' }} />
                ) : (
                  <ExpandLessIcon sx={{ fontSize: 16, color: '#475569' }} />
                )}
                <Chip
                  size='small'
                  label='GROUP'
                  sx={{
                    height: 16,
                    fontSize: '0.58rem',
                    fontWeight: 700,
                    bgcolor: '#e2e8f0',
                    color: '#334155',
                    '& .MuiChip-label': { px: 0.6 },
                  }}
                />
                <Typography
                  sx={{
                    fontSize: '0.74rem',
                    fontWeight: 700,
                    color: '#1e293b',
                  }}
                >
                  {getLabel(grp.groupTitle)}
                </Typography>
                <Typography sx={{ fontSize: '0.67rem', color: '#64748b' }}>
                  {`(${selectedInGroup.length}/${matchingScreens.length})`}
                </Typography>
              </Box>

              <Button
                size='small'
                onClick={() =>
                  onToggleGroupScreens(
                    verticalId,
                    siteId,
                    plantId,
                    matchingScreens,
                  )
                }
                sx={{
                  textTransform: 'none',
                  fontSize: '0.67rem',
                  fontWeight: 600,
                  color: '#2563eb',
                  minWidth: 'auto',
                  py: 0,
                  px: 0.6,
                }}
              >
                {allInGroup ? 'Clear' : 'Select All'}
              </Button>
            </Box>

            {/* Vertical Screen List */}
            <Collapse in={!isGroupCollapsed} unmountOnExit>
              <Stack
                divider={<Box sx={{ borderBottom: '1px solid #f1f5f9' }} />}
              >
                {matchingScreens.map((screenKey) => {
                  const isScreenSelected =
                    selectedPlantScreens.includes(screenKey)
                  return (
                    <Box
                      key={screenKey}
                      onClick={() =>
                        onToggleScreen(verticalId, siteId, plantId, screenKey)
                      }
                      role='button'
                      tabIndex={0}
                      onKeyDown={(e) => {
                        if (e.key === 'Enter' || e.key === ' ') {
                          e.preventDefault()
                          onToggleScreen(verticalId, siteId, plantId, screenKey)
                        }
                      }}
                      sx={{
                        px: 1.25,
                        py: 0.55,
                        bgcolor: isScreenSelected ? '#eff6ff' : '#ffffff',
                        cursor: 'pointer',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'space-between',
                        gap: 1,
                        userSelect: 'none',
                        '&:hover': {
                          bgcolor: isScreenSelected ? '#e0f2fe' : '#f8fafc',
                        },
                      }}
                    >
                      <Box
                        sx={{
                          display: 'flex',
                          alignItems: 'center',
                          gap: 0.75,
                        }}
                      >
                        {isScreenSelected ? (
                          <RadioButtonCheckedIcon
                            sx={{ fontSize: 15, color: '#2563eb' }}
                          />
                        ) : (
                          <RadioButtonUncheckedIcon
                            sx={{ fontSize: 15, color: '#94a3b8' }}
                          />
                        )}
                        <Typography
                          sx={{
                            fontSize: '0.75rem',
                            fontWeight: isScreenSelected ? 600 : 500,
                            color: isScreenSelected ? '#1e3a8a' : '#334155',
                          }}
                        >
                          {getLabel(screenKey)}
                        </Typography>
                      </Box>
                    </Box>
                  )
                })}
              </Stack>
            </Collapse>
          </Box>
        )
      })}
    </Stack>
  )
}

export default PlantScreensSection
