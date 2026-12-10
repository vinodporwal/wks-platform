const INVALID_SHEET_CHARS_RE = /[\\/?*[\]:]/g

/**
 * Sanitizes a string for use as an Excel worksheet title (max 31 chars).
 */
export function sanitizeSheetName(name = '', fallback = 'Sheet') {
  let s = String(name || '')
    .replace(INVALID_SHEET_CHARS_RE, ' ')
    .trim()
  if (s.length === 0) s = fallback
  if (s.length > 31) s = s.slice(0, 31)
  return s
}

/**
 * Normalizes a cell value for Kendo ExcelExport workbook serialization.
 */
export function normalizeCellValue(v) {
  if (v === undefined || v === null) return ''
  if (v instanceof Date) return v
  if (typeof v === 'object') {
    try {
      return JSON.stringify(v)
    } catch {
      return String(v)
    }
  }
  return v
}

/**
 * Builds Kendo ExcelExport workbook options ({ sheets }) with consistent UI styling:
 * - 1px black borders on all header and data cells
 * - Bold headers with #D9D9D9 background
 * - Auto-calculated column widths (min 60px, fixed 100px for date columns)
 */
export function buildStyledExcelWorkbook(gridNames = [], dataMap = {}) {
  const borderSide = { size: 1, color: '#000000' }

  const borderProps = {
    borderBottom: borderSide,
    borderTop: borderSide,
    borderLeft: borderSide,
    borderRight: borderSide,
  }

  const headerStyle = {
    background: '#D9D9D9',
    bold: true,
    ...borderProps,
  }

  const dataCellStyle = {
    ...borderProps,
  }

  const sheets = gridNames
    .map((gridName, idx) => {
      const d = dataMap[gridName] || { rows: [], columns: [] }
      const cols = d.columns || []
      const rows = d.rows || []
      if (!cols.length && !rows.length) return null

      const colWidths = cols.map((c) => {
        const headerText = String(c.title || c.field || '')
        let maxLen = headerText.length

        rows.forEach((r) => {
          const cellVal = normalizeCellValue(r?.[c.field])
          const cellLen = String(cellVal ?? '').length
          if (cellLen > maxLen) maxLen = cellLen
        })

        return Math.max(maxLen * 8 + 16, 60)
      })

      const sheetColumns = cols.map((c, i) => ({
        width: c.type === 'date' ? 100 : colWidths[i],
        title: c.title || c.field || '',
      }))

      const headerRow = {
        cells: cols.map((c) => ({
          value: c.title || c.field || '',
          ...headerStyle,
        })),
      }

      const dataRows = rows.map((r) => ({
        cells: cols.map((c) => ({
          value: normalizeCellValue(r?.[c.field]),
          ...dataCellStyle,
        })),
      }))

      return {
        title: sanitizeSheetName(gridName, `Sheet${idx + 1}`),
        columns: sheetColumns,
        rows: [headerRow, ...dataRows],
      }
    })
    .filter(Boolean)

  return sheets.length ? { sheets } : null
}
