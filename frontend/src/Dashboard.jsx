import React, { useCallback, useEffect, useRef, useState } from 'react'
import { api, errorMessage, transferAmount, formatMoney as money } from './api.js'
import Brand from './Brand.jsx'

const date = new Intl.DateTimeFormat('pl-PL', { dateStyle: 'short', timeStyle: 'short' })
const time = value => date.format(new Date(/[zZ]|[+-]\d\d:\d\d$/.test(value) ? value : value + 'Z'))

export default function Dashboard({ session, onLogout, theme }) {
  const { token, email, expiresAt } = session
  const [accounts, setAccounts] = useState([])
  const [newCurrency, setNewCurrency] = useState('PLN')
  const [preview, setPreview] = useState(null)
  const [history, setHistory] = useState([])
  const [ledger, setLedger] = useState([])
  const [account, setAccount] = useState('')
  const [recipient, setRecipient] = useState('')
  const [amount, setAmount] = useState('')
  const [message, setMessage] = useState(null)
  const [loading, setLoading] = useState(true)
  const [sending, setSending] = useState(false)
  const [awaitingConfirmation, setAwaitingConfirmation] = useState(false)
  const [creating, setCreating] = useState(false)
  const [revision, setRevision] = useState(0)
  const attempt = useRef(null)
  const inFlight = useRef(false)

  const fail = useCallback((error, unresolved = false) => {
    if (error.name === 'AbortError') return
    if (error.status === 401) {
      onLogout(unresolved
        ? 'Sesja wygasła. Po zalogowaniu sprawdź historię, zanim ponownie zlecisz przelew.'
        : 'Sesja wygasła. Zaloguj się ponownie.')
      return
    }
    setMessage({ error: true, text: errorMessage(error) })
  }, [onLogout])

  useEffect(() => {
    const timeout = setTimeout(() => onLogout(sending || awaitingConfirmation
      ? 'Sesja wygasła. Po zalogowaniu sprawdź historię, zanim ponownie zlecisz przelew.'
      : 'Sesja wygasła. Zaloguj się ponownie.'), Math.max(0, expiresAt - Date.now()))
    return () => clearTimeout(timeout)
  }, [expiresAt, onLogout, sending, awaitingConfirmation])

  useEffect(() => {
    const control = new AbortController()
    setLoading(true)
    const options = { token, signal: control.signal }
    Promise.all([api('/accounts?size=50&sort=id', options), api('/transactions/history?size=20', options)])
      .then(([own, transfers]) => {
        setAccounts(own.content)
        setHistory(transfers.content)
        setAccount(previous => own.content.some(item => item.accountNumber === previous) ? previous : own.content.find(item => item.currency === 'PLN')?.accountNumber ?? own.content[0]?.accountNumber ?? '')
      })
      .catch(fail)
      .finally(() => { if (!control.signal.aborted) setLoading(false) })
    return () => control.abort()
  }, [token, revision, fail])

  useEffect(() => {
    const control = new AbortController()
    setLedger([])
    if (account) {
      api('/accounts/' + encodeURIComponent(account) + '/ledger?size=20', { token, signal: control.signal })
        .then(page => setLedger(page.content)).catch(fail)
    }
    return () => control.abort()
  }, [account, token, revision, fail])

  async function createAccount() {
    setCreating(true)
    setMessage(null)
    try {
      const created = await api('/accounts', { method: 'POST', body: { currency: newCurrency }, token })
      setAccount(created.accountNumber)
      setPreview(null)
      setMessage({ text: 'Utworzono konto ' + created.currency + ' z saldem ' + money(created.balance, created.currency) + '.' })
      setRevision(value => value + 1)
    } catch (error) {
      fail(error)
    } finally {
      setCreating(false)
    }
  }

  async function sendTransfer(event) {
    event.preventDefault()
    if (inFlight.current) return
    const normalized = transferAmount(amount)
    if (!normalized || !recipient.trim() || !account) {
      setMessage({ error: true, text: 'Podaj konto odbiorcy i dodatnią kwotę z dokładnością do grosza.' })
      return
    }
    const input = { senderAccountNumber: account, recipientAccountNumber: recipient.trim(), amount: normalized }
    inFlight.current = true
    setSending(true)
    setMessage(null)
    let confirmationSent = false
    try {
      if (!preview) {
        setPreview(await api('/transactions/quote', { method: 'POST', body: input, token }))
        return
      }
      const body = { ...input, rateTableNumber: preview.rateTableNumber }
      const fingerprint = JSON.stringify(body)
      if (attempt.current?.fingerprint !== fingerprint) {
        attempt.current = { fingerprint, key: crypto.randomUUID() }
      }
      confirmationSent = true
      const transfer = await api('/transactions', { method: 'POST', body, token, key: attempt.current.key })
      if (!Number.isSafeInteger(transfer?.id) || transfer.id <= 0) throw new Error('Invalid transfer response')
      setAwaitingConfirmation(false)
      attempt.current = null
      setPreview(null)
      setMessage({ text: 'Przelew nr ' + transfer.id + ' został zapisany.' })
      setRecipient('')
      setAmount('')
      setRevision(value => value + 1)
    } catch (error) {
      const rateChanged = error.status === 409
        && (error.code === 'EXCHANGE_RATE_CHANGED' || error.message === 'The exchange rate changed; request a new quote')
      const rateUnavailable = error.status === 503 && error.code === 'EXCHANGE_RATE_UNAVAILABLE'
      if (rateUnavailable && !awaitingConfirmation) {
        attempt.current = null
        setPreview(null)
        setMessage({ error: true, text: 'Brak aktualnego kursu NBP dla tej pary. Zmień dane lub spróbuj później. Przelew nie został zapisany.' })
      } else if (confirmationSent && rateChanged) {
        attempt.current = null
        setAwaitingConfirmation(false)
        setPreview(null)
        setMessage({ error: true, text: 'Kurs NBP się zmienił. Sprawdź podgląd ponownie.' })
      } else if (confirmationSent && error.status !== 401
          && (awaitingConfirmation || !error.status || error.status === 408 || error.status >= 500)) {
        // Keep the submitted data and key together until the server confirms the result.
        setAwaitingConfirmation(true)
        setMessage({ error: true, text: 'Nie udało się potwierdzić wyniku. Ponów ten sam przelew lub sprawdź historię po ponownym zalogowaniu.' })
      } else {
        fail(error, confirmationSent && awaitingConfirmation)
      }
    } finally {
      inFlight.current = false
      setSending(false)
    }
  }

  const selected = accounts.find(item => item.accountNumber === account)
  return <>
    <header className="app-header">
      <Brand />
      <div className="session"><span className="session-email">{email}</span>{theme}<button className="secondary" onClick={() => onLogout(awaitingConfirmation || sending
        ? 'Przed ponownym zleceniem przelewu sprawdź, czy jest już w historii.'
        : '')}>Wyloguj</button></div>
    </header>
    <main className="shell">
      <section className="welcome">
        <p className="eyebrow">Symulacja bankowa</p><h1>Panel finansowy</h1>
        <p>Sprawdź salda swoich kont i prześledź zapis każdej operacji.</p>
      </section>
      {message && <p className={message.error ? 'notice error' : 'notice'} role={message.error ? 'alert' : 'status'}>{message.text}</p>}
      <div className="dashboard-grid">
        <section className="panel" aria-labelledby="accounts-title">
          <div className="section-title"><h2 id="accounts-title">Moje konta</h2></div>
          <div className="account-actions">
            <label>Waluta nowego konta<select value={newCurrency} disabled={creating}
                onChange={event => setNewCurrency(event.target.value)}>
              {['PLN', 'EUR', 'USD', 'GBP', 'CHF'].map(code => <option key={code}>{code}</option>)}
            </select></label>
            <button type="button" className="secondary" onClick={createAccount} disabled={creating || sending || awaitingConfirmation}>Utwórz konto</button>
          </div>
          {loading && accounts.length === 0 && <p className="muted" role="status">Ładowanie kont…</p>}
          {!loading && accounts.length === 0 && <p className="muted">Nie masz jeszcze konta. Utwórz je, aby rozpocząć.</p>}
          {selected && <div className="balance-card" aria-label="Saldo dostępne">
            <p>Saldo dostępne</p><strong>{money(selected.balance, selected.currency)}</strong><span>{selected.accountNumber}</span>
          </div>}
          {accounts.length > 1 && <label>Wyświetlane konto<select value={account} disabled={sending || awaitingConfirmation} onChange={event => { setAccount(event.target.value); setPreview(null) }}>
            {accounts.map(item => <option key={item.id} value={item.accountNumber}>{item.accountNumber} · {item.currency}</option>)}
          </select></label>}
        </section>

        <section className="panel" aria-labelledby="transfer-title">
          <div className="section-title"><h2 id="transfer-title">Nowy przelew</h2><span className="badge">{selected?.currency ?? "—"}</span></div>
          <form onSubmit={sendTransfer}>
            <label>Konto nadawcy<input value={account} readOnly placeholder="Najpierw utwórz konto" /></label>
            <div className="form-grid">
              <label>Konto odbiorcy<input value={recipient} readOnly={!!preview || sending} onChange={event => setRecipient(event.target.value)} maxLength="255" required /></label>
              <label>Kwota ({selected?.currency ?? "PLN"})<input value={amount} readOnly={!!preview || sending} onChange={event => setAmount(event.target.value)} inputMode="decimal" placeholder="0,00" required /></label>
            </div>
            {preview && <section className="quote-box" aria-label="Podgląd przelewu">
              <p>Obciążenie <strong>{money(preview.amount, preview.sourceCurrency)}</strong></p>
              <p>Uznanie <strong>{money(preview.targetAmount, preview.targetCurrency)}</strong></p>
              {preview.rateTableNumber && <small>Kurs NBP: 1 {preview.sourceCurrency} ={' '}
                {(String(preview.exchangeRate).includes('.') ? String(preview.exchangeRate).replace(/0+$/, '').replace(/\.$/, '') : String(preview.exchangeRate)).replace('.', ',')} {preview.targetCurrency}.
                Tabela {preview.rateTableNumber} z {preview.rateDate}.</small>}
            </section>}
            <button type="submit" className="primary" disabled={!selected || sending || creating}>
              {sending ? 'Proszę czekać…' : awaitingConfirmation ? 'Ponów ten sam przelew' : preview ? 'Wykonaj przelew' : 'Podgląd przelewu'}
            </button>
            {preview && <button type="button" className="secondary" disabled={sending || awaitingConfirmation} onClick={() => setPreview(null)}>Zmień dane</button>}
          </form>
        </section>
      </div>

      <section className="panel list-panel" aria-labelledby="history-title">
        <div className="section-title"><h2 id="history-title">Historia przelewów</h2><span className="muted">Ostatnie 20</span></div>
        {history.length === 0 ? <p className="muted">Brak przelewów do wyświetlenia.</p> :
          <div className="table-scroll"><table><thead><tr><th>Numer</th><th>Nadawca</th><th>Odbiorca</th><th>Data</th><th>Kwota</th></tr></thead>
          <tbody>{history.map(row => <tr key={row.id}><td>#{row.id}</td><td>{row.senderAccountNumber}</td><td>{row.recipientAccountNumber}</td>
            <td>{time(row.transactionDate)}</td><td>{money(row.amount, row.sourceCurrency)}{row.sourceCurrency !== row.targetCurrency && <> → {money(row.targetAmount, row.targetCurrency)}</>}</td></tr>)}</tbody></table></div>}
      </section>

      <section className="panel list-panel" aria-labelledby="ledger-title">
        <div className="section-title"><h2 id="ledger-title">Dziennik księgowy</h2><span className="muted">{account || 'Brak konta'}</span></div>
        {ledger.length === 0 ? <p className="muted">Brak wpisów na wybranym koncie.</p> :
          <div className="table-scroll"><table><thead><tr><th>Operacja</th><th>Przelew</th><th>Data</th><th>Kwota</th></tr></thead>
          <tbody>{ledger.map(row => <tr key={row.id}><td><span className={'badge ' + (row.direction === 'DEBIT' ? 'debit' : '')}>
            {row.direction === 'DEBIT' ? 'Obciążenie' : 'Uznanie'}</span></td><td>#{row.transferId}</td>
            <td>{time(row.transactionDate)}</td><td>{money(row.amount, row.currency)}</td></tr>)}</tbody></table></div>}
      </section>
    </main>
  </>
}
