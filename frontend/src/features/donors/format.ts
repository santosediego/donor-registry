import type { Donor } from '../../api/donors'

// Display only: the server keeps and sends digits. Nothing is ever cut or made up: a value without the
// expected size is shown as it came
const EMPTY = '—'

export function orDash(value: string | null): string {
  return value || EMPTY
}

export function formatCpf(cpf: string): string {
  return /^\d{11}$/.test(cpf) ? cpf.replace(/(\d{3})(\d{3})(\d{3})(\d{2})/, '$1.$2.$3-$4') : orDash(cpf)
}

export function formatPhone(phone: string): string {
  return /^\d{10,11}$/.test(phone) ? phone.replace(/(\d{2})(\d{4,5})(\d{4})/, '($1) $2-$3') : orDash(phone)
}

// The API sends the short code; these two codes say nothing to a person
const BLOOD_TYPE_NAMES: Record<string, string> = { 'FO-': 'Falso O-', SD: 'Sangue dourado' }

export function formatBloodType(bloodType: Donor['bloodType']): string {
  return (bloodType && BLOOD_TYPE_NAMES[bloodType]) || orDash(bloodType)
}

// By what a person sees as one character: an emoji or a letter with its accent is never cut in two
const graphemes = new Intl.Segmenter('pt-BR', { granularity: 'grapheme' })

/** The first character of each of the first two words, in capitals. */
export function initials(name: string): string {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((word) => [...graphemes.segment(word)][0].segment.toLocaleUpperCase('pt-BR'))
    .join('')
}

/** 1002 is 1.002. */
export const formatNumber = (value: number) => value.toLocaleString('pt-BR')
