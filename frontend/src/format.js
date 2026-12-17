// Всё время показываем по Бишкеку, даже если клиент открыл сайт из другой страны
const timeZone = 'Asia/Bishkek'
const fmt = (options) => new Intl.DateTimeFormat('ru-RU', { timeZone, ...options })
const timeFmt = fmt({ hour: '2-digit', minute: '2-digit' })
const dayFmt = fmt({ weekday: 'short', day: 'numeric', month: 'long' })
const isoFmt = new Intl.DateTimeFormat('en-CA', { timeZone })

export const time = (v) => timeFmt.format(new Date(v))
export const day = (v) => dayFmt.format(new Date(v))
export const dateTime = (v) => `${day(v)}, ${time(v)}`
export const isoDay = (v = Date.now()) => isoFmt.format(new Date(v)) // 2026-12-17
export const plusDays = (iso, n) => isoDay(new Date(iso + 'T12:00:00+06:00').getTime() + n * 864e5)
export const noon = (iso) => new Date(iso + 'T12:00:00+06:00')

const number = new Intl.NumberFormat('ru-RU')
// to = null значит «от ... сом»
export const price = (from, to) => to == null ? `от ${number.format(from)} сом` :
  (from === to ? number.format(from) : `${number.format(from)}–${number.format(to)}`) + ' сом'
export const duration = (min) => {
  const h = Math.floor(min / 60), m = min % 60
  return [h && `${h} ч`, m && `${m} мин`].filter(Boolean).join(' ')
}
export const years = (n) => {
  const d = n % 10, h = n % 100
  return `${n} ${d === 1 && h !== 11 ? 'год' : d >= 2 && d <= 4 && (h < 12 || h > 14) ? 'года' : 'лет'}`
}
export const STATUS = {
  PENDING: 'Ожидает подтверждения', CONFIRMED: 'Подтверждена', COMPLETED: 'Завершена',
  NO_SHOW: 'Клиент не пришёл', CANCELLED: 'Отменена',
}
