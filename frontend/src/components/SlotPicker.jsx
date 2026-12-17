import { useState } from 'react'
import { isoDay, noon, plusDays, time } from '../format'
import { useLoad } from '../useLoad'
import { ErrorBox, Loading } from './ui'

const weekday = new Intl.DateTimeFormat('ru-RU', { weekday: 'short', timeZone: 'Asia/Bishkek' })
const dayMonth = new Intl.DateTimeFormat('ru-RU', { day: 'numeric', month: 'short', timeZone: 'Asia/Bishkek' })
const LAST_DAY = 60 // столько же, сколько booking-days-ahead на сервере

/** Выбор дня и свободного времени. slotsPath(date) возвращает адрес, по которому сервер отдаёт слоты. */
export default function SlotPicker({ slotsPath, value, onChange, version = 0 }) {
  const today = isoDay()
  const [offset, setOffset] = useState(0)
  const [date, setDate] = useState(value ? isoDay(value) : plusDays(today, 1))
  const path = slotsPath(date)
  const { data: slots, error } = useLoad(path + (path.includes('?') ? '&' : '?') + 'v=' + version)
  const days = Array.from({ length: 7 }, (_, i) => offset + i).filter((i) => i <= LAST_DAY).map((i) => plusDays(today, i))

  return (
    <div>
      <div className="days">
        <button type="button" className="arrow" aria-label="Предыдущие дни" disabled={offset === 0} onClick={() => setOffset(offset - 7)}>←</button>
        <div className="days-list">
          {days.map((d) => (
            <button type="button" key={d} className="day" aria-pressed={d === date} onClick={() => { setDate(d); onChange(null) }}>
              <small>{d === today ? 'сегодня' : weekday.format(noon(d))}</small>{dayMonth.format(noon(d))}
            </button>
          ))}
        </div>
        <button type="button" className="arrow" aria-label="Следующие дни" disabled={offset + 7 > LAST_DAY} onClick={() => setOffset(offset + 7)}>→</button>
      </div>
      <ErrorBox error={error} />
      {!slots && !error && <Loading />}
      {slots?.length === 0 && <p className="muted">На этот день свободного времени нет. Выберите другой день.</p>}
      <div className="slots">
        {slots?.map((s) => <button type="button" key={s} className="slot" aria-pressed={s === value} onClick={() => onChange(s)}>{time(s)}</button>)}
      </div>
    </div>
  )
}
