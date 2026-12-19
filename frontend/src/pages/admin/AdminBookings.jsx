import { useState } from 'react'
import { api } from '../../api'
import SlotPicker from '../../components/SlotPicker'
import { ErrorBox, Field, Loading, Status } from '../../components/ui'
import { dateTime, day, isoDay, plusDays, price, time } from '../../format'
import { SALON } from '../../salon'
import { offer } from '../../offers'
import { useLoad } from '../../useLoad'

function PhoneBooking({ onDone }) {
  const services = useLoad('/services').data ?? []
  const masters = useLoad('/employees').data ?? []
  const [service, setService] = useState('')
  const [master, setMaster] = useState('')
  const [slot, setSlot] = useState(null)
  const [key, setKey] = useState(() => crypto.randomUUID())
  const [version, setVersion] = useState(0)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const fit = masters.filter((m) => offer(m, Number(service)))

  async function submit(e) {
    e.preventDefault()
    const form = Object.fromEntries(new FormData(e.target))
    setBusy(true); setError(null)
    try {
      await api('/admin/bookings', { method: 'POST', body: { name: form.name, phone: form.phone,
        booking: { serviceId: Number(service), employeeId: Number(master), startAt: slot.startAt, comment: form.comment, requestKey: key } } })
      onDone()
    } catch (err) {
      setError(err)
      if (err.status === 409) { setSlot(null); setKey(crypto.randomUUID()); setVersion((v) => v + 1) }
      setBusy(false)
    }
  }
  return (
    <form className="card" onSubmit={submit}>
      <h2>Записать клиента</h2>
      <div className="form-row">
        <Field label="Имя клиента"><input name="name" maxLength="120" required /></Field>
        <Field label="Телефон"><input name="phone" type="tel" required /></Field>
        <Field label="Услуга"><select value={service} required onChange={(e) => { setService(e.target.value); setMaster(''); setSlot(null) }}>
          <option value="">Выберите</option>{services.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}</select></Field>
        <Field label="Мастер"><select value={master} required disabled={!service} onChange={(e) => { setMaster(e.target.value); setSlot(null) }}>
          <option value="">Выберите</option>{fit.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}</select></Field>
      </div>
      {service && master && <SlotPicker key={service + '-' + master} version={version} value={slot?.startAt} onChange={setSlot}
        slotsPath={(d) => `/admin/availability?serviceId=${service}&employeeId=${master}&date=${d}`} />}
      <Field label="Комментарий"><input name="comment" maxLength="500" /></Field>
      <ErrorBox error={error} />
      <button className="button" disabled={!slot || busy}>Создать запись</button>
    </form>
  )
}

/** Ссылка на чат с клиентом с готовым текстом подтверждения. Номер 0555 123 456 превращается в 996555123456 */
function whatsapp(b) {
  let digits = b.phone.replace(/\D/g, '')
  if (digits.startsWith('0')) digits = '996' + digits.slice(1)
  else if (digits.length === 9) digits = '996' + digits
  const text = `Здравствуйте, ${b.customer}! Ваша запись в Venera Vizazh подтверждена: ${b.service}, ${dateTime(b.startAt)}, мастер ${b.employee}, ${price(b.priceFrom, b.priceTo)}. Ждём вас по адресу ${SALON.address}.`
  return `https://wa.me/${digits}?text=${encodeURIComponent(text)}`
}

export default function AdminBookings() {
  const [from, setFrom] = useState(isoDay())
  const [adding, setAdding] = useState(false)
  const [error, setError] = useState(null)
  const to = plusDays(from, 6)
  const { data, error: loadError, reload } = useLoad(`/admin/bookings?from=${from}&to=${to}`)
  const days = Object.entries(Object.groupBy(data ?? [], (b) => day(b.startAt)))

  async function setStatus(b, status) {
    if (status === 'CANCELLED' && !window.confirm(`Отменить запись: ${b.customer}, ${b.service}?`)) return
    setError(null)
    try { await api(`/admin/bookings/${b.id}/status`, { method: 'PATCH', body: { status } }) } catch (e) { setError(e) }
    reload()
  }
  return (
    <>
      <div className="title-row"><h1>Записи</h1>
        <button type="button" className="button" onClick={() => setAdding(!adding)}>{adding ? 'Закрыть форму' : 'Записать клиента'}</button></div>
      {adding && <PhoneBooking onDone={() => { setAdding(false); reload() }} />}
      <div className="week">
        <button type="button" className="arrow" aria-label="Неделей раньше" onClick={() => setFrom(plusDays(from, -7))}>←</button>
        <input type="date" aria-label="Показать неделю с даты" value={from} onChange={(e) => e.target.value && setFrom(e.target.value)} />
        <button type="button" className="arrow" aria-label="Неделей позже" onClick={() => setFrom(plusDays(from, 7))}>→</button>
        <span className="muted">показаны 7 дней</span>
      </div>
      <ErrorBox error={error || loadError} />
      {!data && !loadError && <Loading />}
      {data?.length === 0 && <p className="muted">На эти дни записей нет.</p>}
      {days.map(([title, list]) => (
        <div key={title} className="group">
          <h2>{title}</h2>
          <div className="table-wrap"><table>
            <thead><tr><th>Время</th><th>Клиент</th><th>Услуга и мастер</th><th>Цена</th><th>Статус</th><th><span className="sr">Действия</span></th></tr></thead>
            <tbody>{list.map((b) => (
              <tr key={b.id}>
                <td className="nowrap"><b>{time(b.startAt)}</b>–{time(b.endAt)}</td>
                <td>{b.customer}<small>{b.phone}</small>{b.status === 'CONFIRMED' && <a href={whatsapp(b)} target="_blank" rel="noreferrer">WhatsApp</a>}</td>
                <td>{b.service}<small>{b.employee}{b.comment && '. ' + b.comment}</small></td>
                <td className="nowrap">{price(b.priceFrom, b.priceTo)}{b.surcharge > 0 && <small>раннее время +{b.surcharge}</small>}</td>
                <td><Status value={b.status} /></td>
                <td className="row-actions">
                  {b.status === 'PENDING' && <button type="button" className="button small" onClick={() => setStatus(b, 'CONFIRMED')}>Подтвердить</button>}
                  {b.status === 'CONFIRMED' && new Date(b.startAt) < new Date() && <>
                    <button type="button" className="button small" onClick={() => setStatus(b, 'COMPLETED')}>Завершить</button>
                    <button type="button" className="link" onClick={() => setStatus(b, 'NO_SHOW')}>Не пришёл</button></>}
                  {b.canChange && <button type="button" className="link" onClick={() => setStatus(b, 'CANCELLED')}>Отменить</button>}
                </td>
              </tr>))}
            </tbody>
          </table></div>
        </div>
      ))}
    </>
  )
}
