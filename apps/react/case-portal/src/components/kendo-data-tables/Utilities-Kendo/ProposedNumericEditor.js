import { useState, useEffect, useRef } from 'react'
import { InputBase } from '@mui/material'

export const ProposedNumericEditor = ({
  dataItem,
  field,
  onChange,
  maxLength,
}) => {
  const initialValue = dataItem[field] ?? ''
  const [localValue, setLocalValue] = useState(initialValue)
  const inputRef = useRef(null)

  // Focus on mount and put the caret at the end
  useEffect(() => {
    const el = inputRef.current
    if (el) {
      el.focus()
      const len = el.value.length
      el.setSelectionRange(len, len)
    }
  }, [])

  const handleChange = (e) => {
    const val = e.target.value
    // Allow positive/negative numbers, decimals, and a leading sign (+/-)
    if (val === '' || /^[-+]?\d*(\.\d*)?$/.test(val)) {
      setLocalValue(val)
    }
  }

  const commit = () => {
    if (String(localValue) !== String(initialValue)) {
      onChange({ dataItem, field, value: localValue })
    }
  }

  const handleKeyDown = (e) => {
    if (e.key === 'Enter') {
      commit()
    }
  }

  return (
    <InputBase
      value={localValue}
      onChange={handleChange}
      onBlur={commit}
      onKeyDown={handleKeyDown}
      inputRef={inputRef}
      autoComplete='off'
      inputProps={{ maxLength, inputMode: 'decimal' }}
      className='input-editor'
    />
  )
}

export default ProposedNumericEditor
