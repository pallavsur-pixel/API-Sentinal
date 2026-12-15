import { describe, expect, it } from 'vitest'
import { formatDate, formatDuration, formatInterval, formatResponseTime, statusLabel } from './format'

describe('display formatters', () => {
  it('formats intervals in readable units', () => {
    expect(formatInterval(30)).toBe('30 sec')
    expect(formatInterval(300)).toBe('5 min')
    expect(formatInterval(3600)).toBe('1 hr')
  })

  it('formats response times and durations safely', () => {
    expect(formatResponseTime(123.4)).toBe('123 ms')
    expect(formatResponseTime(null)).toBe('—')
    expect(formatDuration(3_720_000)).toBe('1h 2m')
    expect(formatDuration(null)).toBe('Ongoing')
  })

  it('handles missing dates and unknown statuses', () => {
    expect(formatDate('invalid')).toBe('—')
    expect(formatDate(null)).toBe('—')
    expect(statusLabel(undefined)).toBe('UNKNOWN')
  })
})
