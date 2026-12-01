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
  if (val === null || val === undefined || val === '') return null
  const num = Number(val)
  return Number.isNaN(num) ? null : num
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
