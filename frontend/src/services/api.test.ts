import { describe, expect, it } from 'vitest'
import type { AxiosError } from 'axios'
import { getApiError } from './api'

describe('getApiError', () => {
  it('preserves a plain-text CORS rejection instead of calling it a permissions failure', () => {
    const error = {
      isAxiosError: true,
      response: { status: 403, data: 'Invalid CORS request' },
    } as AxiosError

    expect(getApiError(error)).toBe('Invalid CORS request')
  })

  it('uses the safe server message for a duplicate registration response', () => {
    const error = {
      isAxiosError: true,
      response: { status: 409, data: { message: 'An account with this email already exists.' } },
    } as AxiosError

    expect(getApiError(error)).toBe('An account with this email already exists.')
  })
})
