import { describe, expect, it } from 'vitest'
import { formatBloodType, formatCpf, formatPhone, initials, orDash } from './format'

describe('formatCpf', () => {
  it.each([
    ['70000000078', '700.000.000-78'],
    ['7000000007', '7000000007'],
    ['700000000780', '700000000780'],
    ['700.000.000-78', '700.000.000-78'],
    ['', '—'],
  ])('shows %j as %j', (cpf, shown) => {
    expect(formatCpf(cpf)).toBe(shown)
  })
})

describe('formatPhone', () => {
  it.each([
    ['3432000000', '(34) 3200-0000'],
    ['34900000101', '(34) 90000-0101'],
    ['349000001', '349000001'],
    ['349000001012', '349000001012'],
    ['ramal 12', 'ramal 12'],
    ['', '—'],
  ])('shows %j as %j', (phone, shown) => {
    expect(formatPhone(phone)).toBe(shown)
  })
})

describe('formatBloodType and orDash', () => {
  it.each([
    ['O+', 'O+'],
    ['AB-', 'AB-'],
    ['FO-', 'Falso O-'],
    ['SD', 'Sangue dourado'],
    [null, '—'],
  ])('shows the blood type %j as %j', (bloodType, shown) => {
    expect(formatBloodType(bloodType)).toBe(shown)
  })

  it.each([
    [null, '—'],
    ['', '—'],
    ['MG-10.000.000', 'MG-10.000.000'],
  ])('shows %j as %j', (value, shown) => {
    expect(orDash(value)).toBe(shown)
  })
})

describe('initials', () => {
  it.each([
    ['Helena Duarte Campos', 'HD'],
    ['Cleópatra', 'C'],
    ['  maria   da  silva  ', 'MD'],
    ['Ágatha élida', 'ÁÉ'],
    // The accent typed as a mark of its own stays with its letter
    ['A\u0301gatha', 'A\u0301'],
    ['👩‍🚀 Silva', '👩‍🚀S'],
    ['<img src=x>', '<S'],
    ['', ''],
  ])('takes %j as %j', (name, expected) => {
    expect(initials(name)).toBe(expected)
  })
})
