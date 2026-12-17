import { useState } from 'react'
import { ErrorBox, Loading, Status } from '../../components/ui'
import { dateTime, price } from '../../format'
import { useLoad } from '../../useLoad'

function History({ id }) {
  const { data, error } = useLoad(`/admin/customers/${id}/bookings`)
  if (error) return <ErrorBox error={error} />
  if (!data) return <Loading />
  if (!data.length) return <p className="muted">Записей ещё не было.</p>
  return data.map((b) => <p key={b.id} className="history">{dateTime(b.startAt)}, {b.service}, {b.employee}, {price(b.priceFrom, b.priceTo)} <Status value={b.status} /></p>)
}

export default function AdminCustomers() {
  const [q, setQ] = useState('')
  const [open, setOpen] = useState(null)
  const { data, error } = useLoad('/admin/customers?q=' + encodeURIComponent(q))
  return (
    <>
      <h1>Клиенты</h1>
      <input className="search" type="search" placeholder="Имя или телефон" aria-label="Поиск клиента" value={q} onChange={(e) => setQ(e.target.value)} />
      <ErrorBox error={error} />
      {data?.length === 0 && <p className="muted">Никого не нашли.</p>}
      {data?.map((c) => (
        <article className="card" key={c.id}>
          <div className="card-head"><h3>{c.name}</h3><span>{c.phone}</span></div>
          <button type="button" className="link" aria-expanded={open === c.id} onClick={() => setOpen(open === c.id ? null : c.id)}>История посещений</button>
          {open === c.id && <History id={c.id} />}
        </article>
      ))}
    </>
  )
}
