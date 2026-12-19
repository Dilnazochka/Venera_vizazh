import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import TelegramConnect from '../components/TelegramConnect'
import SlotPicker from '../components/SlotPicker'
import { ErrorBox, Loading, Status } from '../components/ui'
import { dateTime, price } from '../format'
import { useLoad } from '../useLoad'

function BookingCard({ b, reload }) {
  const [mode, setMode] = useState(null) // null | 'move' | 'cancel'
  const [slot, setSlot] = useState(null)
  const [version, setVersion] = useState(0)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const open = (m) => { setMode(m); setSlot(null); setError(null) }

  async function send(action, body) {
    setBusy(true); setError(null)
    try { await api(`/bookings/${b.id}/${action}`, { method: 'PATCH', body }); setMode(null); reload() }
    catch (e) { setError(e); setSlot(null); setVersion((v) => v + 1) }
    setBusy(false)
  }
  return (
    <article className="card">
      <div className="card-head"><h3>{b.service}</h3><Status value={b.status} /></div>
      <p>{dateTime(b.startAt)}, мастер {b.employee}, {price(b.priceFrom, b.priceTo)}</p>
      {b.comment && <p className="muted">Пожелания: {b.comment}</p>}
      {b.canChange && !mode && (
        <div className="actions">
          <button type="button" className="button ghost" onClick={() => open('move')}>Перенести</button>
          <button type="button" className="link" onClick={() => open('cancel')}>Отменить запись</button>
        </div>
      )}
      {mode === 'move' && <SlotPicker version={version} value={slot?.startAt} onChange={setSlot} slotsPath={(d) => `/bookings/${b.id}/slots?date=${d}`} />}
      <ErrorBox error={error} />
      {mode === 'move' && slot && slot.surcharge !== b.surcharge && <p>{slot.surcharge > 0 ? `Доплата за раннее время: ${slot.surcharge} сом.` : 'Доплаты за раннее время не будет.'}</p>}
      {mode === 'move' && (
        <div className="actions">
          <button type="button" className="button" disabled={!slot || busy} onClick={() => send('reschedule', { startAt: slot.startAt })}>Сохранить новое время</button>
          <button type="button" className="link" onClick={() => open(null)}>Не переносить</button>
        </div>
      )}
      {mode === 'cancel' && (
        <div className="actions">
          <span>Точно отменить? Время станет доступно другим.</span>
          <button type="button" className="button danger" disabled={busy} onClick={() => send('cancel')}>Отменить запись</button>
          <button type="button" className="link" onClick={() => open(null)}>Оставить</button>
        </div>
      )}
    </article>
  )
}

export default function MyBookings() {
  const { data, error, reload } = useLoad('/bookings/my')
  const isOpen = (b) => ['PENDING', 'CONFIRMED'].includes(b.status) && new Date(b.endAt) > new Date()
  const coming = data?.filter(isOpen).reverse() ?? []
  const past = data?.filter((b) => !isOpen(b)) ?? []
  return (
    <section className="page">
      <div className="title-row"><h1>Мои записи</h1><Link className="button" to="/booking">Новая запись</Link></div>
      <TelegramConnect />
      <ErrorBox error={error} />
      {!data && !error && <Loading />}
      {data && coming.length === 0 && <p className="muted">Предстоящих записей нет.</p>}
      {coming.map((b) => <BookingCard key={b.id} b={b} reload={reload} />)}
      {past.length > 0 && <><h2>История</h2>{past.map((b) => <BookingCard key={b.id} b={{ ...b, canChange: false }} reload={reload} />)}</>}
    </section>
  )
}
