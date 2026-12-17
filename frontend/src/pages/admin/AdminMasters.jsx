import { useState } from 'react'
import { api } from '../../api'
import { ErrorBox, Field, Loading } from '../../components/ui'
import { day, noon } from '../../format'
import { offer } from '../../offers'
import { useLoad } from '../../useLoad'

const WEEK = ['Понедельник', 'Вторник', 'Среда', 'Четверг', 'Пятница', 'Суббота', 'Воскресенье']
const hm = (t) => t?.slice(0, 5) ?? ''

function MasterForm({ master, services, onDone, onClose }) {
  const [error, setError] = useState(null)
  async function submit(e) {
    e.preventDefault()
    const data = new FormData(e.target)
    const body = { name: data.get('name'), specialization: data.get('specialization'), experienceYears: data.get('experienceYears') ? Number(data.get('experienceYears')) : null,
      active: data.has('active'), byRequest: data.has('byRequest'),
      offers: services.filter((s) => data.get('from' + s.id)).map((s) => ({ serviceId: s.id, priceFrom: Number(data.get('from' + s.id)),
        priceTo: data.has('open' + s.id) ? null : Number(data.get('from' + s.id)) })), email: data.get('email') || null, password: data.get('password') || null }
    try { await api('/admin/employees' + (master.id ? '/' + master.id : ''), { method: master.id ? 'PUT' : 'POST', body }); onDone() }
    catch (err) { setError(err) }
  }
  return (
    <form className="card" onSubmit={submit}>
      <h2>{master.id ? master.name : 'Новый мастер'}</h2>
      <div className="form-row">
        <Field label="Имя"><input name="name" defaultValue={master.name} maxLength="120" required /></Field>
        <Field label="Специализация"><input name="specialization" defaultValue={master.specialization} maxLength="200" required /></Field>
        <Field label="Опыт, лет"><input name="experienceYears" type="number" min="0" max="70" defaultValue={master.experienceYears} /></Field>
      </div>
      <fieldset className="prices"><legend>Услуги и цены</legend>
        <small>Если мастер не выполняет услугу, оставьте цену пустой.</small>
        {services.map((s) => {
          const o = master.offers && offer(master, s.id)
          return <div key={s.id}><label htmlFor={'from' + s.id}>{s.name}</label>
            <span><input id={'from' + s.id} name={'from' + s.id} type="number" min="0" defaultValue={o?.priceFrom} /> сом</span>
            <label className="check"><input type="checkbox" name={'open' + s.id} defaultChecked={o ? o.priceTo === null : false} /> цена «от»</label></div>
        })}
      </fieldset>
      <label className="check"><input type="checkbox" name="byRequest" defaultChecked={master.byRequest} /> Без расписания, запись только по договорённости</label>
      {!master.hasAccount && <div className="form-row">
        <Field label="Email для входа" hint="Можно добавить позже"><input name="email" type="email" autoComplete="off" /></Field>
        <Field label="Пароль для входа" hint="Не меньше 8 символов"><input name="password" type="password" minLength="8" autoComplete="new-password" /></Field>
      </div>}
      <label className="check"><input type="checkbox" name="active" defaultChecked={master.active ?? true} /> Принимает записи</label>
      <ErrorBox error={error} />
      <div className="actions"><button className="button">Сохранить мастера</button><button type="button" className="link" onClick={onClose}>Закрыть</button></div>
    </form>
  )
}

function WeekForm({ master, days }) {
  const [message, setMessage] = useState(null)
  const [error, setError] = useState(null)
  const [works, setWorks] = useState(() => WEEK.map((_, i) => days.some((d) => d.weekday === i + 1)))
  async function submit(e) {
    e.preventDefault()
    const f = new FormData(e.target)
    const body = WEEK.map((_, i) => i + 1).filter((n) => works[n - 1]).map((weekday) => ({ weekday,
      start: f.get('start' + weekday), end: f.get('end' + weekday), breakStart: f.get('bs' + weekday) || null, breakEnd: f.get('be' + weekday) || null }))
    setMessage(null); setError(null)
    try { await api(`/admin/employees/${master.id}/schedule`, { method: 'PUT', body }); setMessage('График сохранён') } catch (err) { setError(err) }
  }
  return (
    <form onSubmit={submit}>
      <h3>Рабочая неделя</h3>
      {WEEK.map((name, i) => {
        const n = i + 1, d = days.find((x) => x.weekday === n)
        return (
          <div className="week-row" key={n}>
            <label className="check"><input type="checkbox" checked={works[i]} onChange={() => setWorks(works.map((w, j) => (j === i ? !w : w)))} /> {name}</label>
            {works[i]
              ? <span className="times"><span><input type="time" name={'start' + n} aria-label={name + ', начало'} defaultValue={hm(d?.start) || '10:00'} required /> – <input type="time" name={'end' + n} aria-label={name + ', конец'} defaultValue={hm(d?.end) || '18:00'} required /></span>
                  <span>перерыв <input type="time" name={'bs' + n} aria-label={name + ', начало перерыва'} defaultValue={hm(d?.breakStart)} /> – <input type="time" name={'be' + n} aria-label={name + ', конец перерыва'} defaultValue={hm(d?.breakEnd)} /></span></span>
              : <span className="muted">выходной</span>}
          </div>)
      })}
      <ErrorBox error={error} />
      <div className="actions"><button className="button">Сохранить график</button>{message && <span role="status">{message}</span>}</div>
    </form>
  )
}

function TimeOff({ master }) {
  const base = `/admin/employees/${master.id}/time-off`
  const { data, reload } = useLoad(base)
  const [error, setError] = useState(null)
  async function add(e) {
    e.preventDefault()
    const form = e.target
    setError(null)
    try { await api(base, { method: 'POST', body: Object.fromEntries(new FormData(form)) }); form.reset(); reload() } catch (err) { setError(err) }
  }
  async function remove(id) {
    try { await api(base + '/' + id, { method: 'DELETE' }); reload() } catch (err) { setError(err) }
  }
  return (
    <div>
      <h3>Отпуск и отгулы</h3>
      {data?.map((t) => <p key={t.id}>{day(noon(t.from))} – {day(noon(t.to))}{t.reason && ', ' + t.reason} <button type="button" className="link" onClick={() => remove(t.id)}>Удалить</button></p>)}
      <form className="form-row" onSubmit={add}>
        <Field label="Первый день"><input type="date" name="from" required /></Field>
        <Field label="Последний день"><input type="date" name="to" required /></Field>
        <Field label="Причина"><input name="reason" maxLength="200" /></Field>
        <button className="button ghost">Добавить</button>
      </form>
      <ErrorBox error={error} />
    </div>
  )
}

function Plan({ master, onClose }) {
  const { data, error } = useLoad(`/admin/employees/${master.id}/schedule`)
  return (
    <div className="card">
      <div className="card-head"><h2>График: {master.name}</h2><button type="button" className="link" onClick={onClose}>Закрыть</button></div>
      <ErrorBox error={error} />
      {data ? <WeekForm master={master} days={data} /> : !error && <Loading />}
      <TimeOff master={master} />
      <p className="muted">Изменение графика не отменяет уже созданные записи. Проверьте их в разделе «Записи».</p>
    </div>
  )
}

export default function AdminMasters() {
  const { data, error, reload } = useLoad('/admin/employees')
  const services = useLoad('/admin/services').data ?? []
  const [open, setOpen] = useState(null) // { type: 'edit' | 'plan', master }
  const show = (type, master) => { setOpen({ type, master }); window.scrollTo(0, 0) }
  return (
    <>
      <div className="title-row"><h1>Мастера</h1><button type="button" className="button" onClick={() => show('edit', {})}>Добавить мастера</button></div>
      {open?.type === 'edit' && <MasterForm key={open.master.id ?? 'new'} master={open.master} services={services} onClose={() => setOpen(null)} onDone={() => { setOpen(null); reload() }} />}
      {open?.type === 'plan' && <Plan key={open.master.id} master={open.master} onClose={() => setOpen(null)} />}
      <ErrorBox error={error} />
      {!data && !error && <Loading />}
      {data?.map((m) => (
        <article className="card" key={m.id}>
          <div className="card-head"><h3>{m.name}</h3><span className="muted">{m.active ? 'Принимает записи' : 'Не принимает записи'}</span></div>
          <p>{m.specialization}. {services.filter((s) => offer(m, s.id)).map((s) => s.name).join(', ')}</p>
          <div className="actions">
            {m.byRequest ? <span>По договорённости</span> : <button type="button" className="button ghost" onClick={() => show('plan', m)}>График</button>}
            <button type="button" className="link" onClick={() => show('edit', m)}>Изменить</button>
          </div>
        </article>
      ))}
    </>
  )
}
