import React, { useCallback, useMemo, useRef, useState } from 'react'
import { Stack } from '@mui/material'
import { useSelector } from 'react-redux'
import { useSession } from 'SessionStoreContext'
import { useDebounce } from 'hooks/useDebounce'
import { InputApiService } from 'components/aop-phase-two/services/cpp/jmd/inputApiService'
import PowerAssetCapacity from './PowerAssetCapacity'
import SteamAssetCapacity from './SteamAssetCapacity'

const AssetCapacity = () => {
  const keycloak = useSession()
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { plantObject, year, jmdSelectedPlants } = dataGridStore
  const AOP_YEAR = year?.selectedYear
  const PLANT_ID_LIST = useMemo(
    () => jmdSelectedPlants?.map((plant) => plant.id) || [plantObject?.id],
    [jmdSelectedPlants, plantObject?.id],
  )

  const [powerRows, setPowerRows] = useState([])
  const [steamRows, setSteamRows] = useState([])
  const [powerOpHoursByAsset, setPowerOpHoursByAsset] = useState({})
  const [steamOpHoursByAsset, setSteamOpHoursByAsset] = useState({})
  const [loading, setLoading] = useState(false)
  const fetchInProgressRef = useRef(false)

  // Keyed by assetFkId so grids can check monthly operational hours
  // when Man. Load is set to 1.
  const toOpHoursMap = (list) => {
    const map = {}
    ;(list || []).forEach((record) => {
      if (record?.assetFkId) map[record.assetFkId] = record
    })
    return map
  }

  const fetchAssetCapacityData = useCallback(async () => {
    if (!PLANT_ID_LIST?.length || !AOP_YEAR) return
    if (fetchInProgressRef.current) return
    fetchInProgressRef.current = true
    setLoading(true)
    try {
      const [capRes, opRes] = await Promise.all([
        InputApiService.getAssetCapacities(
          keycloak,
          PLANT_ID_LIST,
          AOP_YEAR,
        ),
        InputApiService.getOperationHoursData(
          keycloak,
          PLANT_ID_LIST,
          AOP_YEAR,
        ),
      ])
      setPowerRows(capRes?.data?.PowerAssetCapacities ?? [])
      setSteamRows(capRes?.data?.SteamAssetCapacities ?? [])
      setPowerOpHoursByAsset(
        toOpHoursMap([
          ...(opRes?.data?.PowerOperationalHours || []),
          ...(opRes?.data?.ImportOperationalHours || []),
        ]),
      )
      setSteamOpHoursByAsset(
        toOpHoursMap(opRes?.data?.SteamOperationalHours || []),
      )
    } catch (error) {
      console.error('Error fetching asset capacity data:', error)
      setPowerRows([])
      setSteamRows([])
    } finally {
      setLoading(false)
      fetchInProgressRef.current = false
    }
  }, [keycloak, PLANT_ID_LIST, AOP_YEAR])

  useDebounce(
    () => {
      fetchAssetCapacityData()
    },
    1000,
    [PLANT_ID_LIST, AOP_YEAR, fetchAssetCapacityData],
  )
  return (
    <Stack>
      <Stack sx={{ mb: 2 }}>
        <PowerAssetCapacity
          initialRows={powerRows}
          onRefresh={fetchAssetCapacityData}
          externalLoading={loading}
          opHoursByAsset={powerOpHoursByAsset}
        />
      </Stack>
      <Stack>
        <SteamAssetCapacity
          initialRows={steamRows}
          onRefresh={fetchAssetCapacityData}
          externalLoading={loading}
          opHoursByAsset={steamOpHoursByAsset}
        />
      </Stack>
    </Stack>
  )
}

export default AssetCapacity
