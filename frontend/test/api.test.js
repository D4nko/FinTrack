import test from 'node:test'
import assert from 'node:assert/strict'
import { transferAmount, parseApiJson, formatMoney } from '../src/api.js'

test('normalizes Polish and JSON-style decimal input without floating-point arithmetic', () => {
  assert.equal(transferAmount(' 0250,5 '), '250.50')
  assert.equal(transferAmount('99999999999999999.99'), '99999999999999999.99')
  assert.equal(transferAmount('0.01'), '0.01')
})

test('rejects zero, negative, exponent, excessive precision and oversized amount', () => {
  for (const invalid of ['0', '0,00', '-3', '1e3', '1.001', '100000000000000000', 'abc']) {
    assert.equal(transferAmount(invalid), null)
  }
})

test('keeps large server amounts exact when formatting the balance', () => {
  const data = parseApiJson('{"balance":99999999999999999.99,"content":[{"amount":250.50}]}')
  assert.equal(data.balance, '99999999999999999.99')
  assert.equal(formatMoney(data.balance), '99\u00a0999\u00a0999\u00a0999\u00a0999\u00a0999,99\u00a0zł')
  assert.equal(formatMoney(data.content[0].amount), '250,50\u00a0zł')
  const fx = parseApiJson('{"targetAmount":53.75,"exchangeRate":1.075000000000}')
  assert.equal(fx.exchangeRate, '1.075000000000')
  assert.equal(formatMoney(fx.targetAmount, 'USD'), '53,75\u00a0USD')
})
