import { expect, test } from '@playwright/test'

test('browser transfers money and shows both ledger entries without Docker', async ({ page }) => {
  await page.goto('/')
  await page.getByRole('button', { name: 'Demo nadawca' }).click()
  await page.getByRole('button', { name: 'Zaloguj się', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Panel finansowy' })).toBeVisible()
  await expect(page.getByLabel('Saldo dostępne')).toContainText(/1\s?000,00/)
  await page.getByLabel('Konto odbiorcy').fill('DEMO-002')
  await page.getByLabel('Kwota (PLN)').fill('250,00')
  await page.getByRole('button', { name: 'Wykonaj przelew' }).click()
  await expect(page.getByRole('status')).toContainText(/Przelew nr \d+ został zapisany/)
  await expect(page.getByLabel('Saldo dostępne')).toContainText('750,00')
  await expect(page.getByRole('region', { name: 'Dziennik księgowy' })).toContainText('Obciążenie')

  await page.getByRole('button', { name: 'Wyloguj' }).click()
  await page.setViewportSize({ width: 390, height: 844 })
  await page.getByRole('button', { name: 'Demo odbiorca' }).click()
  await page.getByRole('button', { name: 'Zaloguj się', exact: true }).click()
  await expect(page.getByLabel('Saldo dostępne')).toContainText('450,00')
  await expect(page.getByRole('region', { name: 'Dziennik księgowy' })).toContainText('Uznanie')
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390)
})
