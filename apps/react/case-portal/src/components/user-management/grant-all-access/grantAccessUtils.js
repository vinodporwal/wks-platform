import { DataService } from 'services/DataService'
import i18n from '../../../i18n'

export const extractGroupedScreens = (nodes) => {
  const flatSet = new Set()
  const groupMap = new Map()

  const recurse = (list, currentGroup = 'general') => {
    if (!Array.isArray(list)) return
    for (const node of list) {
      if (node.type === 'item' && node.url && node.title) {
        flatSet.add(node.title)
        if (!groupMap.has(currentGroup)) {
          groupMap.set(currentGroup, new Set())
        }
        groupMap.get(currentGroup).add(node.title)
      } else if (Array.isArray(node.children)) {
        const nextGroup = node.title || currentGroup
        recurse(node.children, nextGroup)
      }
    }
  }

  recurse(nodes)

  const groups = Array.from(groupMap.entries()).map(([groupTitle, set]) => ({
    groupTitle,
    screens: Array.from(set),
  }))

  return {
    flat: Array.from(flatSet),
    groups,
  }
}

export const getLabel = (key) => {
  if (!key) return ''
  if (key === 'general') return 'Screens'
  const translated = i18n.t(key)
  if (
    typeof translated !== 'string' ||
    translated.includes('returned an object instead of string')
  ) {
    return key
  }
  return translated
}

export const collectPlantIdsForVerticals = (verticalIds, plantSiteData) => {
  const plantIds = new Set()
  verticalIds.forEach((verticalId) => {
    const vertical = plantSiteData.find((v) => v.id === verticalId)
    const sites = vertical?.sites || []
    sites.forEach((siteObj) => {
      const plants = siteObj.plants || []
      plants.forEach((plantObj) => {
        if (plantObj?.id) {
          plantIds.add(plantObj.id)
        }
      })
    })
  })
  return Array.from(plantIds)
}

export const fetchPlantScreensMap = async ({
  plantIds,
  existingScreensByPlant = {},
  keycloak,
  aopYear,
  concurrency = 8,
}) => {
  const missingPlantIds = Array.from(new Set(plantIds)).filter(
    (pid) => pid && !existingScreensByPlant[pid],
  )
  if (missingPlantIds.length === 0) {
    return {}
  }

  const fetched = {}
  let nextIndex = 0
  const workerCount = Math.min(concurrency, missingPlantIds.length)

  const worker = async () => {
    while (nextIndex < missingPlantIds.length) {
      const pid = missingPlantIds[nextIndex++]
      const response = await DataService.getPlantScreenMapping(
        keycloak,
        pid,
        aopYear,
      )
      const nodes = response?.data || []
      fetched[pid] = extractGroupedScreens(nodes)
    }
  }

  await Promise.all(Array.from({ length: workerCount }, () => worker()))
  return fetched
}

export const getInitials = (user) => {
  const first = user?.firstName?.[0] || ''
  const last = user?.lastName?.[0] || ''
  if (first || last) return `${first}${last}`.toUpperCase()
  return (user?.username?.slice(0, 2) || 'U').toUpperCase()
}

export const getUserSubtitle = (user) => {
  const fullName = [user?.firstName, user?.lastName].filter(Boolean).join(' ')
  if (fullName && user?.email) return `${fullName} • ${user.email}`
  return fullName || user?.email || ''
}

export const verticalHasValidCustomSelection = ({
  verticalId,
  siteSelections,
  plantSelections,
  screenSelections,
}) => {
  const vSites = siteSelections[verticalId] || []
  return vSites.some((sId) => {
    const sPlants = plantSelections[verticalId]?.[sId] || []
    return sPlants.some(
      (pId) => (screenSelections[verticalId]?.[sId]?.[pId] || []).length > 0,
    )
  })
}

export const buildGrantAccessPayload = ({
  selectedUsers,
  selectedVerticals,
  allVerticalsSelected,
  customModeByVertical,
  plantSiteData,
  mergedScreensByPlant,
  siteSelections,
  plantSelections,
  screenSelections,
}) => {
  const userIds = Array.from(
    new Set(selectedUsers.map((user) => user.id).filter(Boolean)),
  )

  const plantsPayload = selectedVerticals
    .map((verticalId) => {
      const vertical = plantSiteData.find((v) => v.id === verticalId)
      const isFullAccess =
        allVerticalsSelected || !customModeByVertical[verticalId]

      if (isFullAccess) {
        const sites = (vertical?.sites || [])
          .map((siteObj) => {
            const plants = (siteObj.plants || []).map((plantObj) => ({
              plantId: plantObj.id,
              screens: mergedScreensByPlant[plantObj.id]?.flat || [],
              permission: [],
            }))
            return { siteId: siteObj.id, plants }
          })
          .filter((s) => s.plants.length > 0)
        return { verticalId, sites }
      }

      const selectedSiteIds = new Set(siteSelections[verticalId] || [])
      const sites = (vertical?.sites || [])
        .filter((siteObj) => selectedSiteIds.has(siteObj.id))
        .map((siteObj) => {
          const selectedPlantIdsSet = new Set(
            plantSelections[verticalId]?.[siteObj.id] || [],
          )
          const plants = (siteObj.plants || [])
            .filter((plantObj) => selectedPlantIdsSet.has(plantObj.id))
            .map((plantObj) => ({
              plantId: plantObj.id,
              screens:
                screenSelections[verticalId]?.[siteObj.id]?.[plantObj.id] || [],
              permission: [],
            }))
            .filter((p) => p.screens.length > 0)

          return { siteId: siteObj.id, plants }
        })
        .filter((s) => s.plants.length > 0)

      return { verticalId, sites }
    })
    .filter((v) => v.sites.length > 0)

  return {
    role: 'cts_head',
    userIds,
    attributes: {
      plants: plantsPayload,
    },
  }
}
