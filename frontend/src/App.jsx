import React, { useCallback, useState } from 'react'
import AuthScreen from './AuthScreen.jsx'
import Dashboard from './Dashboard.jsx'

export default function App() {
  const [session, setSession] = useState(null)
  const [message, setMessage] = useState('')
  const logout = useCallback((reason = '') => {
    setSession(null)
    setMessage(reason)
  }, [])

  if (session) return <Dashboard session={session} onLogout={logout} />
  return <AuthScreen message={message} onLogin={data => { setMessage(''); setSession(data) }} />
}
