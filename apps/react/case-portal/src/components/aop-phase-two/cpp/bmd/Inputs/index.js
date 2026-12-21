import { Box } from '@mui/material'
import { useSelector } from 'react-redux'
import AopTabs from 'components/AopTabs'
import LoaderBackdrop from 'components/Utilities/LoaderBackdrop'
import useConfigurationTabs from 'components/aop-phase-two/common/hooks/useConfigurationTabs'
import AopDesignBasis from './AopDesignBasis'
import InputNorms from './InputNorms'
import Prices from '../../common/Prices'

const InputsBMD = () => {
  const dataGridStore = useSelector((state) => state.dataGridStore)
  const { siteObject, verticalObject } = dataGridStore

  const lowerVertName = verticalObject?.name?.toLowerCase()
  const IS_CPP = lowerVertName === 'cpp'

  // Tab management via custom hook (type = 'Inputs')
  const { filteredTabs, tabIndex, setTabIndex, loading } =
    useConfigurationTabs('Inputs')

  // Get current tab display name
  const currentTabName = filteredTabs[tabIndex]?.name

  // Render tab content based on display name
  const renderTabContent = () => {
    if (!currentTabName) return null

    switch (currentTabName) {
      case 'AOP Design Basis':
        return <AopDesignBasis />
      case 'Norms':
      case 'Norms & Quantity':
        return <InputNorms />
      case 'Prices':
        return <Prices />
      default:
        return null
    }
  }

  if (!IS_CPP) return null

  return (
    <Box sx={{ p: 0 }}>
      <LoaderBackdrop open={!!loading} />

      {/* Tabs - sticky below StepperNav */}
      {filteredTabs.length > 0 && (
        <Box
          sx={{
            position: 'sticky',
            top: -1,
            zIndex: 10,
            backgroundColor: '#ffffff',
            borderBottom: 1,
            borderColor: 'divider',
            mb: 1,
          }}
        >
          <AopTabs
            tabIndex={tabIndex}
            setTabIndex={setTabIndex}
            tabs={filteredTabs.map((tab) => tab.name)}
          />
        </Box>
      )}

      {/* Tab Content */}
      <Box>{renderTabContent()}</Box>
    </Box>
  )
}

export default InputsBMD
