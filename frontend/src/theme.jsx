import React, { useEffect, useState } from 'react'

const STORAGE_KEY = 'fintrack.theme'
const preference = window.matchMedia('(prefers-color-scheme: dark)')

function readChoice() {
  try {
    const saved = window.localStorage.getItem(STORAGE_KEY)
    if (saved === 'light' || saved === 'dark') return saved
  } catch {
    // The theme also works when storage is disabled.
  }
  return 'system'
}

function apply(choice) {
  const resolved = choice === 'system' ? (preference.matches ? 'dark' : 'light') : choice
  document.documentElement.dataset.theme = resolved
}

const initialChoice = readChoice()
apply(initialChoice)

export function useTheme() {
  const [choice, setChoice] = useState(initialChoice)
  useEffect(() => {
    if (choice !== 'system') return
    const update = () => apply('system')
    preference.addEventListener('change', update)
    update()
    return () => preference.removeEventListener('change', update)
  }, [choice])

  function changeTheme(value) {
    apply(value)
    setChoice(value)
    try {
      if (value === 'system') window.localStorage.removeItem(STORAGE_KEY)
      else window.localStorage.setItem(STORAGE_KEY, value)
    } catch {
      // Keep using the selected theme for this page.
    }
  }

  return { choice, changeTheme }
}

export function ThemeControl({ choice, changeTheme }) {
  return <label className="theme-control">
    <span>Motyw</span>
    <select value={choice} onChange={event => changeTheme(event.target.value)}>
      <option value="system">Systemowy</option>
      <option value="light">Jasny</option>
      <option value="dark">Ciemny</option>
    </select>
  </label>
}
