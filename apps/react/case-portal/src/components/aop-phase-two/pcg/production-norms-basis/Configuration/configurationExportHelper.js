export const mapSelectionForExport = (rows = []) =>
  rows.map((row) => ({
    ...row,
    selection: row.hideCheckbox ? 'N/A' : 'Yes',
  }))

export const exportConfigurationGridExcel = ({
  excelExportRef,
  columns,
  showSnackbar,
}) => {
  if (!excelExportRef?.current) return
  showSnackbar('Excel download started!')
  try {
    const options = excelExportRef.current.workbookOptions()
    const border = { size: 1, color: '#000000' }
    options?.sheets?.forEach((sheet) => {
      sheet.columns = columns.map((c) => ({
        width: c.widthT || c.minWidth || 120,
      }))
      sheet.rows?.forEach((row, rIdx) => {
        row.cells?.forEach((cell) => {
          cell.borderTop = border
          cell.borderBottom = border
          cell.borderLeft = border
          cell.borderRight = border
          if (rIdx === 0 || row.type === 'header') {
            cell.bold = true
            cell.background = '#DFDFDF'
            cell.color = '#000000'
            cell.textAlign = 'center'
          }
        })
      })
    })
    excelExportRef.current.save(options)
    showSnackbar('Excel download completed successfully!', 'success')
  } catch (error) {
    showSnackbar('Excel download failed. Please try again.', 'error')
  }
}
