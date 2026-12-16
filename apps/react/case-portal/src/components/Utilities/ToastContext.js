import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from 'react'
import { Box } from '@mui/material'
import { StyledAlert, ProgressBar } from './toastStyles'

export const ToastContext = createContext(null)

const StackedToast = ({ toast, onDismiss }) => {
  const { id, message, severity = 'info', duration = 4000, autoHide = true } =
    toast
  const onCloseRef = useRef(toast.onClose)
  onCloseRef.current = toast.onClose

  useEffect(() => {
    if (!autoHide) return undefined
    const timer = setTimeout(() => {
      onDismiss(id)
      onCloseRef.current?.()
    }, duration)
    return () => clearTimeout(timer)
  }, [id, duration, autoHide])

  const handleClose = () => {
    onDismiss(id)
    onCloseRef.current?.()
  }

  return (
    <StyledAlert onClose={handleClose} severity={severity} elevation={6}>
      {message}
      <ProgressBar severity={severity} duration={duration} />
    </StyledAlert>
  )
}

const ToastStack = () => {
  const { toasts, remove } = useContext(ToastContext)

  if (!toasts.length) return null

  return (
    <Box
      sx={{
        position: 'fixed',
        top: '10px',
        right: '10px',
        zIndex: 9999,
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'flex-end',
        gap: '8px',
      }}
    >
      {toasts.map((toast) => (
        <StackedToast key={toast.id} toast={toast} onDismiss={remove} />
      ))}
    </Box>
  )
}

export const ToastProvider = ({ children }) => {
  const [toasts, setToasts] = useState([])

  const upsert = useCallback((toast) => {
    setToasts((prev) => {
      const index = prev.findIndex((t) => t.id === toast.id)

      if (index === -1) {
        return [...prev, toast]
      }

      const existing = prev[index]

      const isUnchanged =
        existing.message === toast.message &&
        existing.severity === toast.severity &&
        existing.duration === toast.duration &&
        existing.autoHide === toast.autoHide

      if (isUnchanged) {
        return prev
      }

      const next = [...prev]
      next[index] = toast

      return next
    })
  }, [])

  const remove = useCallback((id) => {
    setToasts((prev) => {
      if (!prev.some((t) => t.id === id)) {
        return prev
      }

      return prev.filter((t) => t.id !== id)
    })
  }, [])

  const value = useMemo(
    () => ({ toasts, upsert, remove }),
    [toasts, upsert, remove],
  )

  return (
    <ToastContext.Provider value={value}>
      {children}
      <ToastStack />
    </ToastContext.Provider>
  )
}

export const useToast = () => useContext(ToastContext)
