import { Tooltip } from '@mui/material'
import WarningAmberIcon from '@mui/icons-material/WarningAmber'

const MONTH_PREFIXES = [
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

// Renders a warning icon when Man. Load = 1 is set for a month where the
// asset has 0 operational hours (complete shutdown). Lists months in tooltip.
const ManLoadWarningCell = ({
  dataItem,
  tdProps,
  opHoursByAsset = {},
  monthLabels = {},
}) => {
  const opRecord = dataItem?.assetFkId
    ? opHoursByAsset?.[dataItem.assetFkId]
    : null

  const zeroMonths = MONTH_PREFIXES.filter((prefix) => {
    const manLoad = Number(dataItem?.[`${prefix}ManLoad`])
    const opHrs = opRecord?.[prefix]
    return manLoad === 1 && opRecord && Number(opHrs ?? 0) === 0
  })

  return (
    <td
      {...tdProps}
      style={{
        ...tdProps?.style,
        textAlign: 'center',
        verticalAlign: 'middle',
      }}
    >
      {zeroMonths.length > 0 && (
        <Tooltip
          title={`Man. Load = 1 but 0 operational hours in: ${zeroMonths
            .map((prefix) => monthLabels[prefix] || prefix)
            .join(', ')}`}
          componentsProps={{
            tooltip: { sx: { fontSize: '1.2rem' } },
          }}
        >
          <WarningAmberIcon color='warning' fontSize='medium' />
        </Tooltip>
      )}
    </td>
  )
}

export default ManLoadWarningCell
