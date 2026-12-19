import React, { useMemo } from 'react'
import { Box } from '@mui/material'
import ConfigurationRange from './ConfigurationRange'
import ConfigurationLimit from './ConfigurationLimit'
import { useSelector } from 'react-redux'
import ConfigurationRangePsa from './ConfigurationRangePsa'
import ConfigurationRangeAGR  from './ConfigurationRangeAGR'

const Configuration = (props) => {
  // const { plantObject, verticalObject, siteObject } = useSelector((state) => state.dataGridStore)
  const { plantObject, year, verticalObject, siteObject } = useSelector((state) => state.dataGridStore)
  const vertical = verticalObject?.name?.toLowerCase()?.trim()
  const site = siteObject?.name?.toLowerCase()?.trim()
  const plant = plantObject?.name?.toLowerCase()?.trim()
  const IS_PCG_DTA_PSA = vertical === 'pcg' && site === 'dta' && plant === 'psa'
  const IS_PCG_SEZ_PSA = vertical === 'pcg' && site === 'sez' && plant === 'psa'

  const IS_AGR_PLANT = useMemo(() => {
    if (['dta', 'sez'].includes(site) && ['agr shifted', 'agr unshifted'].includes(plant)) {
      return true
    }
    return false;
  }, [site, plant])

  return (
    <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2 }}>
      {IS_PCG_DTA_PSA || IS_PCG_SEZ_PSA ? (
        <ConfigurationRangePsa/>
      ) : IS_AGR_PLANT ? (
        <ConfigurationRangeAGR />
      ) : (
        <ConfigurationRange/>
      )}
      {/* <ConfigurationLimit /> */}
    </Box>
  )
}

export default Configuration