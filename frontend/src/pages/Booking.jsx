import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../auth'
import SlotPicker from '../components/SlotPicker'
import { ErrorBox, Loading } from '../components/ui'
import { dateTime, duration, price } from '../format'
import { lowestPrice, offer } from '../offers'
import { SALON } from '../salon'
import { useLoad } from '../useLoad'

// Выбор хранится в sessionStorage, чтобы не пропасть, пока гость входит или регистрируется
const KEY = 'venera-draft'
function firstDraft(params) {
  if (params.has('service') || params.has('master'))
    return { service: Number(params.get('service')) || null, master: Number(params.get('master')) || null }
  try { return JSON.parse(sessionStorage.getItem(KEY)) ?? {} } catch { return {} }
}

export default function Booking() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const { user } = useAuth()
  const [draft, setDraft] = useState(() => firstDraft(params))
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [version, setVersion] = useState(0)
  const [done, setDone] = useState(null)
  const services = useLoad('/services')
  const masters = useLoad('/employees')

  useEffect(() => { if (!done) sessionStorage.setItem(KEY, JSON.stringify(draft)) }, [draft, done])

  if (services.error || masters.error) return <section className="page"><ErrorBox error={services.error || masters.error} /></section>
  if (!services.data || !masters.data) return <section className="page"><Loading /></section>

  if (done) return (
    <section className="page narrow">
      <h1>Запись создана</h1>
      <p><b>{done.service}</b><br />{dateTime(done.startAt)}<br />Мастер {done.employee}<br />{price(done.priceFrom, done.priceTo)}</p>
      <p>Салон проверит запись и подтвердит её. Статус виден в разделе «Мои записи».</p>
      <Link className="button" to="/my">Мои записи</Link>
    </section>
  )

  const master = masters.data.find((m) => m.id === draft.master)
  const serviceList = master ? services.data.filter((s) => offer(master, s.id)) : services.data
  const service = serviceList.find((s) => s.id === draft.service)
  const masterList = service ? masters.data.filter((m) => offer(m, service.id)) : masters.data
  const total = service && (master ? offer(master, service.id) : lowestPrice(masters.data, service.id))
  const extra = draft.startAt ? draft.surcharge ?? 0 : 0
  const priceText = (p) => (p ? price(p.priceFrom, p.priceTo) + ', ' : '')
  // requestKey меняется вместе с выбором: повторный клик не создаст вторую запись
  const choose = (change) => { setError(null); setDraft((d) => ({ ...d, ...change, key: crypto.randomUUID() })) }

  async function confirm() {
    if (!user) return navigate('/login?next=/booking')
    setBusy(true); setError(null)
    try {
      const booking = await api('/bookings', { method: 'POST', body: {
        serviceId: service.id, employeeId: master.id, startAt: draft.startAt, comment: draft.comment, requestKey: draft.key } })
      sessionStorage.removeItem(KEY)
      setDone(booking)
    } catch (e) {
      if (e.status === 409) { choose({ startAt: null }); setVersion((v) => v + 1) }
      setError(e)
    }
    setBusy(false)
  }

  return (
    <section className="page booking">
      <div>
        <h1>Запись</h1>
        <div className="step">
          <h2>Услуга</h2>
          <div className="options">
            {serviceList.map((s) => (
              <button type="button" key={s.id} aria-pressed={s.id === service?.id} onClick={() => choose({ service: s.id, startAt: null })}>
                <b>{s.name}</b><span>{priceText(master ? offer(master, s.id) : lowestPrice(masters.data, s.id))}{duration(s.durationMin)}</span>
              </button>
            ))}
          </div>
        </div>
        <div className="step">
          <h2>Мастер</h2>
          {masterList.length === 0 && <p className="muted">Эту услугу сейчас никто не выполняет. Выберите другую.</p>}
          <div className="options">
            {[...masterList].sort((a, b) => a.byRequest - b.byRequest).map((m) => (
              <button type="button" key={m.id} aria-pressed={m.id === master?.id} onClick={() => choose({ master: m.id === master?.id ? null : m.id, startAt: null })}>
                <b>{m.name}</b><span>{m.specialization}{service && ', ' + price(offer(m, service.id).priceFrom, offer(m, service.id).priceTo)}</span>
              </button>
            ))}
          </div>
          {master && <button type="button" className="link" onClick={() => choose({ master: null, service: null, startAt: null })}>Показать всех мастеров и услуги</button>}
        </div>
        <div className="step">
          <h2>Дата и время</h2>
          {master?.byRequest
            ? <p>{master.name} работает без расписания, время согласуют лично. <a href={SALON.whatsapp} target="_blank" rel="noreferrer">Написать в WhatsApp</a></p>
            : service && master
            ? <SlotPicker key={service.id + '-' + master.id} version={version} value={draft.startAt} onChange={(slot) => choose({ startAt: slot?.startAt ?? null, surcharge: slot?.surcharge ?? 0 })}
                slotsPath={(d) => `/availability?serviceId=${service.id}&employeeId=${master.id}&date=${d}`} />
            : <p className="muted">Сначала выберите услугу и мастера.</p>}
        </div>
      </div>

      <aside className="summary">
        <h2>Ваша запись</h2>
        <dl>
          <dt>Услуга</dt><dd>{service?.name ?? 'не выбрана'}</dd>
          <dt>Мастер</dt><dd>{master?.name ?? 'не выбран'}</dd>
          <dt>Время</dt><dd>{draft.startAt ? dateTime(draft.startAt) : 'не выбрано'}</dd>
          {total && <><dt>Стоимость</dt><dd className="total">{price(total.priceFrom + extra, total.priceTo && total.priceTo + extra)}
            {extra > 0 && <small>включая {extra} сом за раннее время</small>}</dd></>}
        </dl>
        <label className="field"><span>Пожелания (необязательно)</span>
          <textarea rows="3" maxLength="500" value={draft.comment ?? ''} onChange={(e) => setDraft({ ...draft, comment: e.target.value })} /></label>
        <ErrorBox error={error} />
        {error?.alternatives?.length > 0 && (
          <div><p>Ближайшее свободное время:</p><div className="slots">
            {error.alternatives.map((a) => <button type="button" className="slot" key={a.startAt} onClick={() => choose(a)}>{dateTime(a.startAt)}{a.surcharge > 0 && ` +${a.surcharge} сом`}</button>)}
          </div></div>
        )}
        {user && user.role !== 'CLIENT'
          ? <p className="muted">Вы вошли как сотрудник. Записаться может только клиент.</p>
          : <button type="button" className="button" disabled={!service || !master || !draft.startAt || busy} onClick={confirm}>
              {user ? 'Подтвердить запись' : 'Войти и записаться'}</button>}
      </aside>
    </section>
  )
}
