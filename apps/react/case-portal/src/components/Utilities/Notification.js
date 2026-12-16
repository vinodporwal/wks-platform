import React, { useContext, useEffect, useId, useRef } from 'react'
import Snackbar from '@mui/material/Snackbar'
import { StyledAlert, ProgressBar } from './toastStyles'
import { ToastContext } from './ToastContext'

const Notification = ({
  open,
  message = 'Action completed',
  severity = 'info',
  duration = 4000,
  onClose,
  autoHide = true,
}) => {
  const toastCtx = useContext(ToastContext)
  const upsert = toastCtx?.upsert
  const removeToast = toastCtx?.remove
  const id = useId()
  const onCloseRef = useRef(onClose)
  onCloseRef.current = onClose

  // When rendered inside a ToastProvider, forward this notification into the
  // shared vertical stack instead of rendering its own Snackbar.
  // NOTE: depend on the stable upsert/remove fns — toastCtx identity changes
  // on every toast update and would cause an infinite render loop.
  useEffect(() => {
    if (!upsert) return
    if (open) {
      upsert({
        id,
        message,
        severity,
        duration,
        autoHide,
        onClose: () => onCloseRef.current?.(),
      })
    } else {
      removeToast(id)
    }
  }, [upsert, removeToast, open, id, message, severity, duration, autoHide])

  useEffect(() => {
    return () => removeToast?.(id)
  }, [removeToast, id])

  if (toastCtx) return null

  return (
    <Snackbar
      open={open}
      autoHideDuration={autoHide ? duration : null}
      onClose={onClose}
      anchorOrigin={{ vertical: 'top', horizontal: 'right' }}
      sx={{
        top: '0px !important',
        right: '10px !important',
        zIndex: 9999,
      }}
    >
      <StyledAlert
        onClose={onClose}
        severity={severity}
        // Important: this prevents the default MUI transition so our custom one works
        TransitionProps={{ enter: false, exit: false }}
      >
        {message}
        {/* Adds the animated timer bar at the bottom */}
        <ProgressBar severity={severity} duration={duration} />
      </StyledAlert>
    </Snackbar>
  )
}

export default Notification
