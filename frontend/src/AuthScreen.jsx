import React, { useState } from 'react'
import { api, errorMessage } from './api.js'
import Brand from './Brand.jsx'

export default function AuthScreen({ onLogin, message, theme }) {
  const [register, setRegister] = useState(false)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [feedback, setFeedback] = useState(null)
  const [working, setWorking] = useState(false)

  async function submit(event) {
    event.preventDefault()
    if (working) return
    const form = new FormData(event.currentTarget)
    setWorking(true)
    setFeedback(null)
    try {
      if (register) {
        await api('/auth/register', { method: 'POST', body: {
          name: form.get('name'), surname: form.get('surname'), email, password,
        } })
        setRegister(false)
        setPassword('')
        setFeedback({ success: true, text: 'Utworzono użytkownika. Możesz się zalogować.' })
      } else {
        const { accessToken, expiresIn } = await api('/auth/login', { method: 'POST', body: { email, password } })
        onLogin({ token: accessToken, email: email.trim().toLowerCase(), expiresAt: Date.now() + expiresIn * 1000 })
      }
    } catch (error) {
      setFeedback({ success: false, text: errorMessage(error) })
    } finally {
      setWorking(false)
    }
  }

  function fillDemo(role) {
    setEmail(role + '@fintrack.test')
    setPassword('FinTrackDemo123!')
    setFeedback(null)
  }

  return <main className="auth-page">
    <section className="intro" aria-labelledby="intro-title">
      <div className="intro-header"><Brand />{theme}</div>
      <div>
        <p className="eyebrow">Symulator bankowy</p>
        <h1 id="intro-title">Przelewy między kontami</h1>
        <p>Zobacz, jak pojedynczy przelew zmienia dwa salda i zostawia dwa powiązane wpisy w dzienniku.</p>
      </div>
      <p className="intro-note">Projekt inżynierski · Operacje nie dotyczą prawdziwych pieniędzy.</p>
    </section>
    <section className="auth-panel" aria-labelledby="form-title">
      <form className="auth-form" onSubmit={submit}>
        <p className="eyebrow">Panel użytkownika</p>
        <h2 id="form-title">{register ? 'Zarejestruj się' : 'Zaloguj się'}</h2>
        {message && <p className="notice" role="status">{message}</p>}
        {feedback && <p className={feedback.success ? 'notice' : 'notice error'} role={feedback.success ? 'status' : 'alert'}>{feedback.text}</p>}
        {register && <div className="form-grid">
          <label>Imię<input name="name" autoComplete="given-name" maxLength="100" required /></label>
          <label>Nazwisko<input name="surname" autoComplete="family-name" maxLength="100" required /></label>
        </div>}
        <label>Adres e-mail<input type="email" autoComplete="username" value={email} onChange={event => setEmail(event.target.value)} required /></label>
        <label>Hasło<input type="password" autoComplete={register ? 'new-password' : 'current-password'} value={password}
          onChange={event => setPassword(event.target.value)} minLength={register ? 12 : undefined} required /></label>
        <button className="primary" type="submit" disabled={working}>
          {working ? 'Trwa weryfikacja…' : register ? 'Zarejestruj się' : 'Zaloguj się'}
        </button>
        <button className="text-button" type="button" disabled={working}
          onClick={() => { setRegister(!register); setFeedback(null); setPassword('') }}>
          {register ? 'Wróć do logowania' : 'Załóż użytkownika'}
        </button>
        {!register && <div className="demo-options">
          <p>Wypełnij danymi z profilu demo</p>
          <button type="button" className="secondary" disabled={working} onClick={() => fillDemo('sender')}>Demo nadawca</button>
          <button type="button" className="secondary" disabled={working} onClick={() => fillDemo('recipient')}>Demo odbiorca</button>
        </div>}
      </form>
    </section>
  </main>
}
