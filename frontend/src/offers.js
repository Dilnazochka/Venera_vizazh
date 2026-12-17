// У каждого мастера своя цена за услугу: master.offers = [{ serviceId, priceFrom, priceTo }]
export const offer = (master, serviceId) => master?.offers.find((o) => o.serviceId === serviceId)

/** Цена услуги для прайса: самая низкая среди мастеров. exact: у всех одинаковая. */
export function lowestPrice(masters, serviceId) {
  const list = masters.map((m) => offer(m, serviceId)).filter(Boolean)
  if (!list.length) return null
  const min = Math.min(...list.map((o) => o.priceFrom))
  const exact = list.every((o) => o.priceFrom === min && o.priceTo === min)
  return { priceFrom: min, priceTo: exact ? min : null }
}
