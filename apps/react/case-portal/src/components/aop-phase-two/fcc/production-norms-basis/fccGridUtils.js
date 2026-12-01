import { convertFromScientificNotation } from 'components/aop-phase-two/common/commonUtilityFunctions'

/**
 * Normalize array payloads from either direct arrays or { data } / { data: { Data } } wrappers.
 *
 * @param {*} response - API response payload
 * @returns {Array} Normalized row array
 */
export function extractRowsList(response) {
  if (Array.isArray(response)) return response
  if (Array.isArray(response?.data)) return response.data
  if (Array.isArray(response?.data?.Data)) return response.data.Data
  if (Array.isArray(response?.data?.data)) return response.data.data
  return []
}

/**
 * Convert empty or invalid values to null; preserve finite numbers including 0.
 *
 * @param {*} val - Raw cell or API value
 * @returns {number|null} Parsed number or null
 */
export function toNullableNumber(val) {
  if (val === null || val === undefined || String(val).trim() === '') {
    return null
  }
  const num = Number(val)
  return Number.isFinite(num) ? num : null
}

/**
 * Convert a numeric cell value to a string for non-nullable DB columns,
 * falling back to '0' for null, undefined, empty string, or non-finite values.
 *
 * @param {*} val - Raw cell or API value
 * @returns {string} Numeric string (defaults to '0')
 */
export function toZeroOrNumberString(val) {
  const num = toNullableNumber(val)
  return num !== null ? String(num) : '0'
}

/**
 * Match FCC-1 plant names across case, whitespace, and separator variations
 * (e.g. 'fcc-1', 'FCC-1', 'FCC 1', 'fcc1', 'fcc_1').
 *
 * @param {string} plantName - Selected plant name
 * @returns {boolean} True when plant corresponds to FCC-1
 */
export function isFcc1PlantName(plantName) {
  const normalized = String(plantName || '')
    .trim()
    .toLowerCase()
    .replace(/[\s_\-\u2013\u2014]+/g, '')
  return normalized === 'fcc1'
}

/**
 * Parse SQL bit / boolean / string flags safely.
 *
 * @param {*} val - Flag value (1, 0, true, false, '1', '0', 'true', 'false')
 * @param {boolean} [defaultValue=true] - Fallback when undefined or null
 * @returns {boolean} Normalized boolean flag
 */
export function isFlagEnabled(val, defaultValue = true) {
  if (val === undefined || val === null) return defaultValue
  if (typeof val === 'boolean') return val
  if (typeof val === 'number') return val !== 0
  const normalized = String(val).trim().toLowerCase()
  if (normalized === 'false' || normalized === '0') return false
  if (normalized === 'true' || normalized === '1') return true
  return defaultValue
}

/**
 * Check whether an API save response indicates success.
 *
 * @param {*} res - Save API response
 * @returns {boolean} True when save succeeded
 */
export function isSaveSuccess(res) {
  return (
    res?.code === 200 ||
    res?.status === 200 ||
    res?.success === true ||
    res?.message?.toLowerCase().includes('success')
  )
}

/**
 * Format numeric cell values using a Kendo format string like '{0:0.00}'.
 *
 * @param {*} value - Raw numeric value
 * @param {string} [format='{0:0.00}'] - Kendo format pattern
 * @returns {string} Display string or empty string when nullish
 */
export function formatGridNumber(value, format = '{0:0.00}') {
  if (value === null || value === undefined || value === '') return ''
  const num = Number(value)
  if (Number.isNaN(num)) return String(value)

  const match = String(format || '').match(/\{0:0+\.(0+)\}/)
  if (match) {
    return num.toFixed(match[1].length)
  }

  return convertFromScientificNotation(value) ?? String(value)
}
