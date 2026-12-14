import React, { useState } from 'react'
import ImportPowerGrid from './ImportPowerGrid'
import { Box, Stack } from '@mui/material/index'
import ProcessUnitGrid from './ProcessUnitGrid'

const ImportPower = () => {
  const [importData, setImportData] = useState([])
  const [allocationRefreshKey, setAllocationRefreshKey] = useState(0)
  return (
    <Box>
      <Stack sx={{ mt: 2, mb: 4 }}>
        <ImportPowerGrid
          setImportData={setImportData}
          onSourceDeleted={() => setAllocationRefreshKey((k) => k + 1)}
        />
      </Stack>
      <Stack sx={{ mt: 2, mb: 4 }}>
        <ProcessUnitGrid
          importData={importData}
          refreshKey={allocationRefreshKey}
        />
      </Stack>
    </Box>
  )
}

export default ImportPower
