import CheckCircleIcon from '@mui/icons-material/CheckCircle'
import RadioButtonUncheckedIcon from '@mui/icons-material/RadioButtonUnchecked'
import SearchIcon from '@mui/icons-material/Search'
import {
  Autocomplete,
  Avatar,
  Box,
  Button,
  Chip,
  CircularProgress,
  InputAdornment,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { getInitials, getUserSubtitle } from './grantAccessUtils'

const Step1UsersAndVerticals = ({
  selectedUsers,
  setSelectedUsers,
  inputValue,
  setInputValue,
  searchOptions,
  setSearchOptions,
  searchLoading,
  setSearchLoading,
  open,
  setOpen,
  handleSearchChange,
  cancelPendingUserSearch,
  plantSiteData,
  filteredVerticals,
  selectedVerticals,
  verticalFilter,
  setVerticalFilter,
  verticalMetaMap,
  allVerticalsSelected,
  toggleVertical,
  handleToggleAllVerticals,
}) => {
  return (
    <Box
      sx={{
        p: 2,
        display: 'grid',
        gridTemplateColumns: { xs: '1fr', md: '1fr 1.35fr' },
        gap: 1.5,
        alignItems: 'stretch',
      }}
    >
      {/* Step 1: Select Users */}
      <Box
        sx={{
          p: 1.5,
          borderRadius: '10px',
          border: '1px solid #bfdbfe',
          bgcolor: '#f8fafc',
          display: 'flex',
          flexDirection: 'column',
          gap: 1,
        }}
      >
        <Box
          sx={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
          }}
        >
          <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.85 }}>
            <Box
              sx={{
                width: 20,
                height: 20,
                borderRadius: '50%',
                bgcolor: '#2563eb',
                color: '#ffffff',
                fontSize: '0.68rem',
                fontWeight: 700,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
              }}
            >
              1
            </Box>
            <Typography
              sx={{ fontWeight: 700, fontSize: '0.84rem', color: '#1e293b' }}
            >
              Select Users
            </Typography>
          </Box>

          {selectedUsers.length > 0 && (
            <Button
              size='small'
              onClick={() => setSelectedUsers([])}
              sx={{
                textTransform: 'none',
                fontSize: '0.72rem',
                fontWeight: 600,
                color: '#64748b',
                minWidth: 'auto',
                py: 0,
                px: 0.75,
              }}
            >
              Clear
            </Button>
          )}
        </Box>

        <Autocomplete
          multiple
          disableCloseOnSelect
          open={open}
          onOpen={() => setOpen(true)}
          onClose={() => setOpen(false)}
          options={searchOptions}
          getOptionLabel={(opt) => opt?.username || ''}
          isOptionEqualToValue={(option, value) => option?.id === value?.id}
          filterOptions={(options) => {
            const selectedIds = new Set(selectedUsers.map((u) => u.id))
            return options.filter((opt) => !selectedIds.has(opt.id))
          }}
          value={selectedUsers}
          inputValue={inputValue}
          onInputChange={(e, newVal, reason) => {
            if (reason === 'input') {
              setInputValue(newVal)
              handleSearchChange(newVal)
            } else if (reason === 'clear') {
              cancelPendingUserSearch()
              setInputValue('')
              setSearchOptions([])
              setSearchLoading(false)
            }
          }}
          onChange={(e, newSel) => {
            cancelPendingUserSearch()
            setSelectedUsers(newSel)
            setInputValue('')
            setSearchLoading(false)
          }}
          loading={searchLoading}
          noOptionsText={
            inputValue.trim().length <= 2
              ? 'Type at least 3 characters to search'
              : 'No users found'
          }
          renderTags={() => null}
          renderOption={(props, option) => {
            const subtitle = getUserSubtitle(option)
            return (
              <li key={option.id} {...props}>
                <Box
                  sx={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: 1,
                    py: 0.15,
                  }}
                >
                  <Avatar
                    sx={{
                      width: 24,
                      height: 24,
                      fontSize: '0.66rem',
                      fontWeight: 700,
                      bgcolor: '#eff6ff',
                      color: '#2563eb',
                    }}
                  >
                    {getInitials(option)}
                  </Avatar>
                  <Box>
                    <Typography
                      sx={{
                        fontSize: '0.8rem',
                        fontWeight: 600,
                        color: '#0f172a',
                        lineHeight: 1.15,
                      }}
                    >
                      {option.username}
                    </Typography>
                    {subtitle && (
                      <Typography sx={{ fontSize: '0.68rem', color: '#64748b' }}>
                        {subtitle}
                      </Typography>
                    )}
                  </Box>
                </Box>
              </li>
            )
          }}
          renderInput={(params) => (
            <TextField
              {...params}
              size='small'
              placeholder='Search by username, name, or email...'
              variant='outlined'
              sx={{
                '& .MuiOutlinedInput-root': {
                  borderRadius: '8px',
                  bgcolor: '#ffffff',
                  fontSize: '0.8rem',
                },
              }}
              InputProps={{
                ...params.InputProps,
                startAdornment: (
                  <InputAdornment position='start' sx={{ ml: 0.25 }}>
                    <SearchIcon sx={{ fontSize: 16, color: '#94a3b8' }} />
                  </InputAdornment>
                ),
                endAdornment: (
                  <>
                    {searchLoading && (
                      <CircularProgress color='primary' size={14} />
                    )}
                    {params.InputProps.endAdornment}
                  </>
                ),
              }}
            />
          )}
        />

        <Box
          sx={{
            minHeight: 56,
            maxHeight: 120,
            overflowY: 'auto',
            p: 1,
            borderRadius: '8px',
            border: '1px dashed #cbd5e1',
            bgcolor: '#ffffff',
          }}
        >
          {selectedUsers.length === 0 ? (
            <Typography
              sx={{
                fontSize: '0.75rem',
                color: '#94a3b8',
                textAlign: 'center',
                py: 1,
              }}
            >
              No users selected yet.
            </Typography>
          ) : (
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
                  onDelete={() =>
                    setSelectedUsers((prev) =>
                      prev.filter((u) => u.id !== user.id),
                    )
                  }
                  sx={{
                    height: 24,
                    borderRadius: '6px',
                    bgcolor: '#eff6ff',
                    color: '#1e3a8a',
                    fontWeight: 600,
                    fontSize: '0.73rem',
                    border: '1px solid #bfdbfe',
                    '& .MuiChip-deleteIcon': {
                      fontSize: 15,
                      color: '#60a5fa',
                      '&:hover': { color: '#1d4ed8' },
                    },
                  }}
                />
              ))}
            </Stack>
          )}
        </Box>
      </Box>

      {/* Step 2: Select Verticals (Indigo tint) */}
      <Box
        sx={{
          p: 1.5,
          borderRadius: '10px',
          border: '1px solid #c7d2fe',
          bgcolor: '#eef2ff',
          display: 'flex',
          flexDirection: 'column',
          gap: 1,
        }}
      >
        <Box
          sx={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 1,
          }}
        >
          <Box sx={{ display: 'flex', alignItems: 'center', gap: 0.85 }}>
            <Box
              sx={{
                width: 20,
                height: 20,
                borderRadius: '50%',
                bgcolor: '#4338ca',
                color: '#ffffff',
                fontSize: '0.68rem',
                fontWeight: 700,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
              }}
            >
              2
            </Box>
            <Typography
              sx={{ fontWeight: 700, fontSize: '0.84rem', color: '#1e1b4b' }}
            >
              Select Verticals
            </Typography>
          </Box>

          <Stack direction='row' spacing={1} alignItems='center'>
            {plantSiteData.length > 6 && (
              <TextField
                size='small'
                value={verticalFilter}
                onChange={(e) => setVerticalFilter(e.target.value)}
                placeholder='Filter...'
                sx={{
                  width: 140,
                  '& .MuiOutlinedInput-root': {
                    height: 26,
                    borderRadius: '7px',
                    bgcolor: '#ffffff',
                    fontSize: '0.75rem',
                  },
                }}
              />
            )}
            <Button
              size='small'
              variant={allVerticalsSelected ? 'outlined' : 'text'}
              disabled={plantSiteData.length === 0}
              onClick={handleToggleAllVerticals}
              sx={{
                textTransform: 'none',
                fontSize: '0.72rem',
                fontWeight: 600,
                color: '#4338ca',
                borderColor: '#a5b4fc',
                borderRadius: '7px',
                px: 1,
                py: 0.15,
                minWidth: 'auto',
              }}
            >
              {allVerticalsSelected ? 'Clear All' : 'Select All'}
            </Button>
          </Stack>
        </Box>

        <Box
          sx={{
            minHeight: 90,
            maxHeight: 160,
            overflowY: 'auto',
            pr: 0.25,
          }}
        >
          {plantSiteData.length === 0 ? (
            <Box
              sx={{
                height: 90,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                gap: 1,
              }}
            >
              <CircularProgress size={16} />
              <Typography sx={{ fontSize: '0.76rem', color: '#4338ca' }}>
                Loading verticals...
              </Typography>
            </Box>
          ) : filteredVerticals.length === 0 ? (
            <Typography
              sx={{
                fontSize: '0.76rem',
                color: '#6366f1',
                textAlign: 'center',
                py: 2,
              }}
            >
              No matching verticals found.
            </Typography>
          ) : (
            <Stack direction='row' flexWrap='wrap' gap={0.75}>
              {filteredVerticals.map((vertical) => {
                const isSelected = selectedVerticals.includes(vertical.id)
                const meta = verticalMetaMap[vertical.id] || {
                  siteCount: 0,
                  plantCount: 0,
                }

                return (
                  <Box
                    key={vertical.id}
                    onClick={() => toggleVertical(vertical.id)}
                    role='button'
                    tabIndex={0}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter' || e.key === ' ') {
                        e.preventDefault()
                        toggleVertical(vertical.id)
                      }
                    }}
                    sx={{
                      px: 1.1,
                      py: 0.6,
                      borderRadius: '8px',
                      border: '1px solid',
                      borderColor: isSelected ? '#4338ca' : '#c7d2fe',
                      bgcolor: isSelected ? '#e0e7ff' : '#ffffff',
                      cursor: 'pointer',
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: 0.75,
                      userSelect: 'none',
                      transition: 'all 120ms ease',
                      '&:hover': {
                        borderColor: '#4338ca',
                      },
                    }}
                  >
                    {isSelected ? (
                      <CheckCircleIcon
                        sx={{ fontSize: 16, color: '#4338ca' }}
                      />
                    ) : (
                      <RadioButtonUncheckedIcon
                        sx={{ fontSize: 16, color: '#a5b4fc' }}
                      />
                    )}
                    <Typography
                      sx={{
                        fontSize: '0.77rem',
                        fontWeight: 600,
                        color: isSelected ? '#312e81' : '#1e293b',
                      }}
                    >
                      {vertical.displayName}
                    </Typography>
                    <Typography
                      sx={{
                        fontSize: '0.68rem',
                        color: isSelected ? '#4338ca' : '#64748b',
                      }}
                    >
                      {`(${meta.siteCount}S•${meta.plantCount}P)`}
                    </Typography>
                  </Box>
                )
              })}
            </Stack>
          )}
        </Box>
      </Box>
    </Box>
  )
}

export default Step1UsersAndVerticals
