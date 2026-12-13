import React, { useCallback, useState } from 'react'
import AuthScreen from './AuthScreen.jsx'
import Dashboard from './Dashboard.jsx'
import { useTheme, ThemeControl } from './theme.jsx'

export default function App() {
  const [session, setSession] = useState(null)
  const [message, setMessage] = useState('')
  const theme = <ThemeControl {...useTheme()} />
  const logout = useCallback((reason = '') => {
    setSession(null)
    setMessage(reason)
  }, [])

  if (session) return <Dashboard session={session} onLogout={logout} theme={theme} />
  return <AuthScreen theme={theme} message={message} onLogin={data => { setMessage(''); setSession(data) }} />
}
