import { useState } from 'react'
import { api } from '../../api'
import { ErrorBox, Field, Loading } from '../../components/ui'
import { duration, price } from '../../format'
import { useLoad } from '../../useLoad'

const EMPTY = { category: '', name: '', description: '', priceFrom: '', priceTo: '', durationMin: 60, active: true }

function ServiceForm({ service, categories, onDone, onClose }) {
  const [error, setError] = useState(null)
  async function submit(e) {
    e.preventDefault()
    const f = Object.fromEntries(new FormData(e.target))
    const body = { ...f, priceFrom: Number(f.priceFrom), priceTo: Number(f.priceTo || f.priceFrom), durationMin: Number(f.durationMin), active: 'active' in f }
    try { await api('/admin/services' + (service.id ? '/' + service.id : ''), { method: service.id ? 'PUT' : 'POST', body }); onDone() }
    catch (err) { setError(err) }
  }
  return (
    <form className="card" onSubmit={submit}>
      <h2>{service.id ? service.name : 'Новая услуга'}</h2>
      <div className="form-row">
        <Field label="Название"><input name="name" defaultValue={service.name} maxLength="150" required /></Field>
        <Field label="Категория"><input name="category" list="categories" defaultValue={service.category} maxLength="100" required /></Field>
        <datalist id="categories">{categories.map((c) => <option key={c} value={c} />)}</datalist>
        <Field label="Цена от, сом"><input name="priceFrom" type="number" min="0" defaultValue={service.priceFrom} required /></Field>
        <Field label="Цена до, сом"><input name="priceTo" type="number" min="0" defaultValue={service.priceTo} placeholder="если отличается" /></Field>
        <Field label="Длительность, мин"><input name="durationMin" type="number" min="5" max="720" defaultValue={service.durationMin} required /></Field>
      </div>
      <Field label="Описание"><textarea name="description" rows="2" defaultValue={service.description} /></Field>
      <label className="check"><input type="checkbox" name="active" defaultChecked={service.active} /> Показывать на сайте</label>
      <ErrorBox error={error} />
      <div className="actions"><button className="button">Сохранить услугу</button><button type="button" className="link" onClick={onClose}>Закрыть</button></div>
    </form>
  )
}

export default function AdminServices() {
  const { data, error, reload } = useLoad('/admin/services')
  const [edit, setEdit] = useState(null)
  return (
    <>
      <div className="title-row"><h1>Услуги</h1><button type="button" className="button" onClick={() => setEdit(EMPTY)}>Добавить услугу</button></div>
      {edit && <ServiceForm key={edit.id ?? 'new'} service={edit} categories={[...new Set(data?.map((s) => s.category))]}
        onClose={() => setEdit(null)} onDone={() => { setEdit(null); reload() }} />}
      <ErrorBox error={error} />
      {!data && !error && <Loading />}
      {data && <div className="table-wrap"><table>
        <thead><tr><th>Услуга</th><th>Цена</th><th>Длительность</th><th>На сайте</th><th><span className="sr">Действия</span></th></tr></thead>
        <tbody>{data.map((s) => (
          <tr key={s.id}><td>{s.name}<small>{s.category}</small></td><td className="nowrap">{price(s.priceFrom, s.priceTo)}</td>
            <td className="nowrap">{duration(s.durationMin)}</td><td>{s.active ? 'Да' : 'Нет'}</td>
            <td><button type="button" className="link" onClick={() => { setEdit(s); window.scrollTo(0, 0) }}>Изменить</button></td></tr>))}
        </tbody></table></div>}
    </>
  )
}
