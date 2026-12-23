import React, { useState } from 'react'
import NormsQtyCostReportMonthly from './NormsQtyCostReportMonthly'
import NormsQtyCostReportAnnual from './NormsQtyCostReportAnnual'

const QtyCostReportBMD = () => {
  const [refreshKey, setRefreshKey] = useState(0)

  return (
    <div>
      <NormsQtyCostReportMonthly
        onCalculateSuccess={() => setRefreshKey((k) => k + 1)}
      />
      <NormsQtyCostReportAnnual refreshKey={refreshKey} />
    </div>
  )
}

export default QtyCostReportBMD
