import { expect, test } from '@playwright/test'

async function openQuote(page, recipient = 'DEMO-002') {
  await page.goto('/')
  await page.getByRole('button', { name: 'Demo nadawca' }).click()
  await page.getByRole('button', { name: 'Zaloguj się', exact: true }).click()
  await expect(page.getByLabel('Saldo dostępne')).toBeVisible()
  await page.getByLabel('Konto odbiorcy').fill(recipient)
  await page.getByLabel('Kwota (PLN)').fill('10,00')
  await page.getByRole('button', { name: 'Podgląd przelewu' }).click()
  await expect(page.getByRole('region', { name: 'Podgląd przelewu' })).toBeVisible()
}

test('retries the same payment after its committed response is lost', async ({ page }) => {
  await openQuote(page)
  const keys = []
  const bodies = []
  let firstStatus
  await page.route('**/api/v1/transactions', async route => {
    keys.push(route.request().headers()['idempotency-key'])
    bodies.push(route.request().postData())
    if (keys.length === 2) return route.fulfill({
      status: 503,
      contentType: 'application/problem+json',
      json: { code: 'EXCHANGE_RATE_UNAVAILABLE', detail: 'No eligible rate table' },
    })
    if (keys.length > 2) return route.continue()
    const original = await route.fetch()
    firstStatus = original.status()
    await route.abort()
  })
  await page.getByRole('button', { name: 'Wykonaj przelew' }).click()
  await expect(page.getByRole('alert')).toContainText('Nie udało się potwierdzić wyniku')
  expect(firstStatus).toBe(201)
  await expect(page.getByRole('button', { name: 'Zmień dane' })).toBeDisabled()
  await expect(page.getByRole('button', { name: 'Utwórz konto' })).toBeDisabled()
  const unavailable = page.waitForResponse(item => item.url().endsWith('/api/v1/transactions') && item.status() === 503)
  await page.getByRole('button', { name: 'Ponów ten sam przelew' }).click()
  await unavailable
  await expect(page.getByRole('button', { name: 'Ponów ten sam przelew' })).toBeEnabled()
  await expect(page.getByRole('button', { name: 'Zmień dane' })).toBeDisabled()
  const response = page.waitForResponse(item => item.url().endsWith('/api/v1/transactions'))
  await page.getByRole('button', { name: 'Ponów ten sam przelew' }).click()
  const retry = await response
  expect(retry.status()).toBe(200)
  expect(keys[0]).toBeTruthy()
  expect(keys).toEqual([keys[0], keys[0], keys[0]])
  expect(bodies).toEqual([bodies[0], bodies[0], bodies[0]])
  const { id } = await retry.json()
  await expect(page.getByRole('status')).toContainText('Przelew nr ' + id + ' został zapisany')
  const rows = page.getByRole('region', { name: 'Dziennik księgowy' }).getByRole('cell', { name: '#' + id, exact: true })
  await expect(rows).toHaveCount(1)
})

test('drops a stale quote based on the error code, not English message text', async ({ page }) => {
  test.skip(process.env.FINTRACK_TEST_FX !== 'true', 'Needs an available NBP rate table in the demo database')
  await openQuote(page, 'DEMO-GBP')
  await page.route('**/api/v1/transactions', route => route.fulfill({
    status: 409,
    contentType: 'application/problem+json',
    json: { code: 'EXCHANGE_RATE_CHANGED', detail: 'The wording is deliberately different' },
  }))
  await page.getByRole('button', { name: 'Wykonaj przelew' }).click()
  await expect(page.getByRole('alert')).toContainText('Kurs NBP się zmienił')
  await expect(page.getByRole('region', { name: 'Podgląd przelewu' })).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'Podgląd przelewu' })).toBeEnabled()
  await expect(page.getByLabel('Konto odbiorcy')).toBeEditable()
})

test('unlocks a rejected confirmation when NBP rates are unavailable', async ({ page }) => {
  test.skip(process.env.FINTRACK_TEST_FX !== 'true', 'Needs an available initial NBP table')
  await openQuote(page, 'DEMO-GBP')
  await page.route('**/api/v1/transactions', route => route.fulfill({
    status: 503,
    contentType: 'application/problem+json',
    json: { code: 'EXCHANGE_RATE_UNAVAILABLE', detail: 'No eligible rate table' },
  }))
  await page.getByRole('button', { name: 'Wykonaj przelew' }).click()
  await expect(page.getByRole('alert')).toContainText('Przelew nie został zapisany')
  await expect(page.getByRole('region', { name: 'Podgląd przelewu' })).toHaveCount(0)
  await expect(page.getByRole('button', { name: 'Ponów ten sam przelew' })).toHaveCount(0)
  await expect(page.getByLabel('Konto odbiorcy')).toBeEditable()
  await expect(page.getByLabel('Kwota (PLN)')).toHaveValue('10,00')
})
