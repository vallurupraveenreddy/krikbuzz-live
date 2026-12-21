/** Merge new balls into a list: sorted by seq, duplicates removed, capped length. */
export function mergeBalls(list, incoming, cap = 300) {
  const map = new Map(list.map((b) => [b.seq, b]))
  incoming.forEach((b) => map.set(b.seq, { ...map.get(b.seq), ...b }))
  return [...map.values()].sort((a, b) => a.seq - b.seq).slice(-cap)
}

/** True when a live ball skips ahead, which means we missed one and must resync over REST. */
export const hasGap = (lastSeq, seq) => lastSeq > 0 && seq > lastSeq + 1

/** Exponential backoff with a cap: 1s, 2s, 4s ... 15s. */
export const backoff = (attempt) => Math.min(15000, 1000 * 2 ** attempt)

export const ballLabel = (b) => (b.wicket ? 'W' : b.extraType === 'WIDE' ? 'Wd' : b.extraType === 'NO_BALL' ? 'Nb' : String(b.runs))
