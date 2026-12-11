const MONTH_FIELDS = [
  'apr',
  'may',
  'jun',
  'jul',
  'aug',
  'sep',
  'oct',
  'nov',
  'dec',
  'jan',
  'feb',
  'mar',
]

export const getHoursInMonth = (month, fy) => {
  const monthToCalendarMap = {
    apr: 0,
    may: 1,
    jun: 2,
    jul: 3,
    aug: 4,
    sep: 5,
    oct: 6,
    nov: 7,
    dec: 8,
    jan: 9,
    feb: 10,
    mar: 11,
  }
  const idx = monthToCalendarMap[month]
  if (idx === undefined || !fy) return 720
  const startYear = parseInt(fy.split('-')[0], 10)
  const calendarYear = idx < 9 ? startYear : startYear + 1
  const monthNumbers = [3, 4, 5, 6, 7, 8, 9, 10, 11, 0, 1, 2]
  const monthNum = monthNumbers[idx]
  const daysInMonth = new Date(calendarYear, monthNum + 1, 0).getDate()
  return daysInMonth * 24
}

// Monthly Power_Dis kWh demand per process plant:
// { [processPlant]: { financialYear, apr: kwh, may: kwh, ... } }
export const buildProcessUnitDemandKwh = (plantRequirementData) => {
  const result = {}
  ;(plantRequirementData || [])
    .filter((item) => item.cppUtility === 'Power_Dis')
    .forEach((item) => {
      const key = item.processPlant
      if (!result[key]) {
        result[key] = { financialYear: item.financialYear }
        MONTH_FIELDS.forEach((m) => {
          result[key][m] = parseFloat(item[m]) || 0
        })
      }
    })
  return result
}

// Operational hours per import-power source:
// { [sourceId (= CPPImportPower.Id)]: { apr: hrs, may: hrs, ... } }
export const buildOpHoursBySource = (importOperationalHours) => {
  const result = {}
  ;(importOperationalHours || []).forEach((row) => {
    if (!row?.assetFkId) return
    const monthly = {}
    MONTH_FIELDS.forEach((m) => {
      monthly[m] = parseFloat(row[m]) || 0
    })
    result[row.assetFkId] = monthly
  })
  return result
}

// Prefer the source's operational hours; fall back to full calendar hours
export const resolveMonthHours = (
  opHoursBySource,
  sourceId,
  month,
  financialYear,
) => {
  const opHrs = opHoursBySource?.[sourceId]?.[month]
  return opHrs > 0 ? opHrs : getHoursInMonth(month, financialYear)
}

// Max allocatable MW = monthly kWh ÷ 1000 ÷ hours, rounded to 2 decimals
export const calcMaxMW = (demandRow, month, hours) => {
  const kwh = demandRow?.[month] || 0
  return kwh > 0 && hours > 0 ? Math.round((kwh / 1000 / hours) * 100) / 100 : 0
}

// { apr: mw, may: mw, ... } for a given process unit + source combination.
// Returns undefined when the process unit has no Power_Dis demand data.
export const getMonthlyMaxMap = (
  demandKwh,
  opHoursBySource,
  processUnit,
  sourceId,
  financialYear,
) => {
  const demandRow = demandKwh?.[processUnit]
  if (!demandRow) return undefined
  const fy = demandRow.financialYear || financialYear
  const result = {}
  MONTH_FIELDS.forEach((m) => {
    result[m] = calcMaxMW(
      demandRow,
      m,
      resolveMonthHours(opHoursBySource, sourceId, m, fy),
    )
  })
  return result
}
