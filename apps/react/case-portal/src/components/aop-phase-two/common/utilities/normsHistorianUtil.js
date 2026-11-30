import { ProductionNormsApiService } from 'components/aop-phase-two/services/pcg/productionNormsApiService'

const PHASE_TWO_VERTICALS = ['crude', 'vgoht', 'hydrotreater', 'alkylation']

/**
 * Fetch StartDate and EndDate from configuration execution details and trigger
 * the Norms Historian API when plantName is "gasifier". Logs and swallows errors
 * so subsequent GET refreshes are not blocked.
 *
 * @param {Object} params
 * @param {Object} params.keycloak - Keycloak session object
 * @param {string} params.plantId - Plant ID
 * @param {string} params.aopYear - AOP Year
 * @param {string} [params.verticalName] - Vertical name
 * @param {string} [params.plantName] - Plant name
 * @returns {Promise<Object|null>} Norms Historian API response or null
 */
export async function callNormsHistorianAfterChange({
  keycloak,
  plantId,
  aopYear,
  verticalName,
  plantName,
}) {
  if (
    !keycloak ||
    !plantId ||
    !aopYear ||
    plantName?.trim()?.toLowerCase() !== 'gasifier'
  ) {
    return null
  }

  try {
    const configData =
      await ProductionNormsApiService.getConfigurationExecutionDetails(
        keycloak,
        plantId,
        aopYear,
      )

    if (configData?.code !== 200 || !Array.isArray(configData?.data)) {
      return null
    }

    const StartDate = configData.data.find(
      (d) => d.Name === 'StartDate',
    )?.AttributeValue
    const EndDate = configData.data.find(
      (d) => d.Name === 'EndDate',
    )?.AttributeValue

    if (!StartDate || !EndDate) {
      return null
    }

    const reportType = PHASE_TWO_VERTICALS.includes(verticalName?.toLowerCase())
      ? 'PlantWiseNormsHistorian'
      : 'NormsHistorian'

    return await ProductionNormsApiService.getProductionVolDataBasisPe(
      keycloak,
      reportType,
      StartDate,
      EndDate,
      null,
      plantId,
      aopYear,
    )
  } catch (error) {
    console.error('Error calling NormsHistorian API:', error)
    return null
  }
}
