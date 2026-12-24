import { ProductionTabApiService } from 'components/aop-phase-two/services/common/productionTabApiService'
import PIMSThroughputTab from './PIMSThroughput'

export const DEFAULT_PIMS_THROUGHPUT_VARIANT = {
  key: 'default',
  Component: PIMSThroughputTab,
  config: {
    apiService: ProductionTabApiService,
    groupBy: ['normParameterType'],
    decimals: 5,
    nameField: 'displayName',
    uomField: 'uom',
    valueField: 'attributeValue',
    requireDatesOnSave: true,
    triggerNormCalculationOnSave: false,
    excelPageName: 'Production_Norms_Basis_PIMS_Throughput',
    getColumns: null,
    getPermissions: null,
    formatRow: null,
    buildSavePayload: (modifiedData = []) =>
      modifiedData
        .filter((row) => row?.inEdit)
        .map((row) => ({
          id: row.idFromApi || row.normParameterId,
          normParameterId: row.normParameterId || null,
          name: row.name || row.displayName || '',
          displayName: row.displayName || '',
          uom: row.uom || '',
          attributeValue:
            row.attributeValue !== null && row.attributeValue !== undefined
              ? String(row.attributeValue)
              : '',
          remarks: row.remarks || '',
          type: row.type || null,
          normParameterType: row.normParameterType || null,
          displayOrder: row.displayOrder ?? null,
        })),
    validateRows: null,
  },
}

export const PIMS_THROUGHPUT_VARIANTS = [
  {
    key: 'crude-pcg',
    match: { vertical: ['crude', 'pcg'] },
    Component: PIMSThroughputTab,
    config: {
      ...DEFAULT_PIMS_THROUGHPUT_VARIANT.config,
      apiService: ProductionTabApiService,
    },
  },
  
]

