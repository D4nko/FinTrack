export async function api(path, { method = 'GET', body, token, key, signal } = {}) {
  const headers = { Accept: 'application/json' }
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = 'Bearer ' + token
  if (key) headers['Idempotency-Key'] = key

  const response = await fetch('/api/v1' + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
    signal,
    credentials: 'omit',
    cache: 'no-store',
  })
  let payload = null
  if ((response.headers.get('content-type') ?? '').includes('json')) payload = parseApiJson(await response.text())
  if (!response.ok) {
    const error = new Error(payload?.detail ?? 'Nie udało się wykonać żądania.')
    error.status = response.status
    error.code = payload?.code
    throw error
  }
  return payload
}

export function parseApiJson(text) {
  // Retain original decimal text instead of displaying a rounded JavaScript double.
  return JSON.parse(text, (key, value, context) =>
    ['amount', 'balance', 'targetAmount', 'exchangeRate', 'sourcePlnRate', 'targetPlnRate'].includes(key) && typeof value === 'number'
      ? context?.source ?? (Math.abs(value) < 1e12 ? String(value) : null)
      : value
  )
}

export function formatMoney(value, currency = 'PLN') {
  const input = /^(\d+)(?:\.(\d{1,2}))?$/.exec(String(value))
  if (!input) return 'Kwota niedostępna'
  return input[1].replace(/\B(?=(\d{3})+(?!\d))/g, '\u00a0') + ',' + (input[2] ?? '').padEnd(2, '0') + '\u00a0' + (currency === 'PLN' ? 'zł' : currency)
}

export function transferAmount(value) {
  const match = /^(\d{1,17})(?:[,.](\d{1,2}))?$/.exec(value.trim())
  if (!match) return null
  const whole = match[1].replace(/^0+(?=\d)/, '')
  const cents = (match[2] ?? '').padEnd(2, '0')
  return whole === '0' && cents === '00' ? null : whole + '.' + cents
}

export function errorMessage(error) {
  if (error.status === 401) return 'Nieprawidłowy e-mail lub hasło, albo sesja wygasła.'
  const pl = {
    'No recent NBP exchange rates are available': 'Nie ma aktualnej tabeli NBP. Spróbuj ponownie później.',
    'The exchange rate changed; request a new quote': 'Kurs NBP się zmienił. Sprawdź podgląd ponownie.',
    'Converted amount is outside the allowed range': 'Po przeliczeniu kwota jest za mała lub przekracza limit.',
    'Insufficient balance': 'Na koncie nie ma wystarczających środków.',
    'Sender account not found': 'Nie znaleziono Twojego konta nadawcy.',
    'Account not found': 'Nie znaleziono wskazanego konta.',
    'Email is already registered': 'Ten adres e-mail jest już zarejestrowany.',
    'Sender and recipient accounts must be different': 'Wybierz inne konto odbiorcy.',
    'Idempotency-Key already used for a different transfer': 'Ten klucz należy już do innego przelewu.',
  }
  if (pl[error.message]) return pl[error.message]
  if (!error.status) return 'Brak połączenia z API. Sprawdź, czy backend FinTrack jest uruchomiony.'
  return error.message
}
