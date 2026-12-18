import { describe, it, expect } from 'vitest'
import {
  fmtMoney,
  fmtQty,
  fmtPrice,
  fmtPercent,
  fmtDate,
  fmtDateTime
} from '@/utils/format'

describe('utils/format', () => {
  it('fmtMoney 千分位 + 两位小数', () => {
    expect(fmtMoney(1234.5)).toBe('1,234.50')
    expect(fmtMoney(0)).toBe('0.00')
    expect(fmtMoney(-9876543.321)).toBe('-9,876,543.32')
    expect(fmtMoney('1000')).toBe('1,000.00')
  })

  it('fmtMoney 空值返回 —', () => {
    expect(fmtMoney(null)).toBe('—')
    expect(fmtMoney(undefined)).toBe('—')
    expect(fmtMoney('')).toBe('—')
  })

  it('fmtQty 三位小数', () => {
    expect(fmtQty(3)).toBe('3.000')
    expect(fmtQty(12.3456)).toBe('12.346')
    expect(fmtQty(null)).toBe('—')
  })

  it('fmtPrice 四位小数', () => {
    expect(fmtPrice(12.3)).toBe('12.3000')
    expect(fmtPrice(0.0005)).toBe('0.0005')
    expect(fmtPrice(undefined)).toBe('—')
  })

  it('fmtPercent 一位小数，空值返回 —', () => {
    expect(fmtPercent(40)).toBe('40.0%')
    expect(fmtPercent(12.345)).toBe('12.3%')
    expect(fmtPercent(null)).toBe('—')
    expect(fmtPercent(undefined)).toBe('—')
  })

  it('fmtDateTime / fmtDate 格式化，空值返回 —', () => {
    expect(fmtDateTime('2026-12-18 08:05:09')).toBe('2026-12-18 08:05:09')
    expect(fmtDateTime('2026-12-18T08:05:09')).toBe('2026-12-18 08:05:09')
    expect(fmtDateTime(null)).toBe('—')
    expect(fmtDate('2026-12-18 08:05:09')).toBe('2026-12-18')
    expect(fmtDate('2026-12-18')).toBe('2026-12-18')
    expect(fmtDate('')).toBe('—')
  })
})
