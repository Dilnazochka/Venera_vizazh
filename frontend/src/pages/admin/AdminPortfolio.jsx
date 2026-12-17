import { useState } from 'react'
import { api } from '../../api'
import AdminPhoto from '../../components/AdminPhoto'
import { ErrorBox, Field, Loading } from '../../components/ui'
import { offer } from '../../offers'
import { useLoad } from '../../useLoad'

const CONSENT = 'Человек на фото согласен на публикацию'

function AddPhoto({ masters, services, onDone }) {
  const [master, setMaster] = useState('')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const chosen = masters.find((m) => m.id === Number(master))
  async function submit(e) {
    e.preventDefault()
    const body = new FormData(e.target)
    body.set('consent', body.has('consent'))
    setBusy(true); setError(null)
    try { await api('/admin/portfolio', { method: 'POST', body }); onDone() } catch (err) { setError(err); setBusy(false) }
  }
  return (
    <form className="card" onSubmit={submit}>
      <h2>Новое фото</h2>
      <div className="form-row">
        <Field label="Фото, до 10 МБ"><input type="file" name="photo" accept="image/jpeg,image/png" required /></Field>
        <Field label="Мастер"><select name="employeeId" value={master} onChange={(e) => setMaster(e.target.value)} required>
          <option value="">Выберите</option>{masters.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}</select></Field>
        <Field label="Услуга"><select name="serviceId" required disabled={!chosen}>
          {services.filter((s) => offer(chosen, s.id)).map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}</select></Field>
      </div>
      <label className="check"><input type="checkbox" name="consent" /> {CONSENT}</label>
      <p className="muted">Без согласия фото сохранится, но на сайте его не будет.</p>
      <ErrorBox error={error} />
      <button className="button" disabled={busy}>Загрузить фото</button>
    </form>
  )
}

function Work({ p, master, service, reload }) {
  const [consent, setConsent] = useState(p.visible)
  const [error, setError] = useState(null)
  const run = async (method, body) => {
    setError(null)
    try { await api('/admin/portfolio/' + p.id, { method, body }); reload() } catch (e) { setError(e) }
  }
  return (
    <article className="card work">
      <AdminPhoto id={p.id} alt={'Работа мастера ' + master?.name} />
      <div><b>{master?.name}</b><small>{service?.name}</small></div>
      {p.visible
        ? <><span>Опубликовано</span><button type="button" className="link" onClick={() => run('PATCH', { visible: false, consent: true })}>Скрыть с сайта</button></>
        : <><label className="check"><input type="checkbox" checked={consent} onChange={() => setConsent(!consent)} /> {CONSENT}</label>
            <button type="button" className="button small" disabled={!consent} onClick={() => run('PATCH', { visible: true, consent: true })}>Опубликовать</button></>}
      <button type="button" className="link" onClick={() => window.confirm('Удалить фото? Вернуть его будет нельзя.') && run('DELETE')}>Удалить</button>
      <ErrorBox error={error} />
    </article>
  )
}

export default function AdminPortfolio() {
  const { data, error, reload } = useLoad('/admin/portfolio')
  const masters = useLoad('/admin/employees').data ?? []
  const services = useLoad('/admin/services').data ?? []
  const [adding, setAdding] = useState(false)
  return (
    <>
      <div className="title-row"><h1>Портфолио</h1><button type="button" className="button" onClick={() => setAdding(!adding)}>{adding ? 'Закрыть форму' : 'Добавить фото'}</button></div>
      {adding && <AddPhoto masters={masters} services={services} onDone={() => { setAdding(false); reload() }} />}
      <ErrorBox error={error} />
      {!data && !error && <Loading />}
      {data?.length === 0 && <p className="muted">Фотографий пока нет.</p>}
      <div className="works">{data?.map((p) => <Work key={p.id + '-' + p.visible} p={p} reload={reload}
        master={masters.find((m) => m.id === p.employeeId)} service={services.find((s) => s.id === p.serviceId)} />)}</div>
    </>
  )
}
