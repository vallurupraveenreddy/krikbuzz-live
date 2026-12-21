import { describe, it, expect } from 'vitest'
import { mergeBalls, hasGap, backoff } from './balls'

describe('ball helpers', () => {
  it('dedupes and sorts by seq', () => {
    const out = mergeBalls([{ seq: 2 }, { seq: 1 }], [{ seq: 2 }, { seq: 3 }])
    expect(out.map((b) => b.seq)).toEqual([1, 2, 3])
  })
  it('detects a gap only when a seq is skipped', () => {
    expect(hasGap(5, 6)).toBe(false)
    expect(hasGap(5, 8)).toBe(true)
    expect(hasGap(0, 8)).toBe(false)
  })
  it('backs off exponentially with a cap', () => {
    expect([0, 1, 2, 3].map(backoff)).toEqual([1000, 2000, 4000, 8000])
    expect(backoff(10)).toBe(15000)
  })
})
