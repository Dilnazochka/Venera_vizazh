import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ErrorBox, Loading, Pans } from '../components/ui'
import { duration, price, years } from '../format'
import { lowestPrice, offer } from '../offers'
import { SALON } from '../salon'
import { useLoad } from '../useLoad'

function Work({ photo, master, service }) {
  const [broken, setBroken] = useState(false)
  if (broken || !master || !service) return null
  return (
    <figure>
      <img src={`/api/portfolio/${photo.id}/image`} alt={`${service.name}, мастер ${master.name}`} loading="lazy" onError={() => setBroken(true)} />
      <figcaption><b>{master.name}</b><small>{service.name}</small>
        {master.byRequest
          ? <a href={SALON.whatsapp} target="_blank" rel="noreferrer">Написать в WhatsApp</a>
          : <Link to={`/booking?service=${service.id}&master=${master.id}`}>Хочу такой образ</Link>}
      </figcaption>
    </figure>
  )
}

export default function Home() {
  const services = useLoad('/services')
  const masters = useLoad('/employees')
  const portfolio = useLoad('/portfolio').data ?? []
  const people = masters.data ?? []
  const groups = Object.entries(Object.groupBy(services.data ?? [], (s) => s.category))
  let index = 0

  return (
    <>
      <section className="hero">
        <div>
          <h1>Макияж и причёски к вашему дню</h1>
          <p>Выберите услугу, мастера и удобное время. Свободные часы видно сразу, звонить не нужно.</p>
          <div className="actions">
            <Link className="button big" to="/booking">Записаться</Link>
            <Link className="hero-link" to="/assistant">Спросить AI-помощника</Link>
          </div>
        </div>
        <div className="palette" aria-hidden="true">{Array.from({ length: 12 }, (_, i) => <i key={i} />)}</div>
      </section>

      <section className="page" id="services">
        <h2>Услуги и цены</h2>
        <p className="muted">Цена зависит от мастера.</p>
        <ErrorBox error={services.error} />
        {!services.data && !services.error && <Loading />}
        {groups.map(([category, list]) => (
          <div key={category} className="group">
            <h3>{category}</h3>
            <ul className="services">
              {list.map((s) => {
                const p = lowestPrice(people, s.id)
                return (
                  <li key={s.id}>
                    <Pans index={index++} />
                    <div className="grow"><b>{s.name}</b><span className="muted">{s.description}</span></div>
                    <div className="cost">{p && <b>{price(p.priceFrom, p.priceTo)}</b>}<span className="muted">{duration(s.durationMin)}</span></div>
                    <Link className="button ghost" to={'/booking?service=' + s.id} aria-label={'Записаться: ' + s.name}>Записаться</Link>
                  </li>)
              })}
            </ul>
          </div>
        ))}
      </section>

      {portfolio.length > 0 && (
        <section className="page" id="works">
          <h2>Работы мастеров</h2>
          <div className="gallery">{portfolio.map((p) => <Work key={p.id} photo={p}
            master={people.find((m) => m.id === p.employeeId)} service={services.data?.find((s) => s.id === p.serviceId)} />)}</div>
        </section>
      )}

      <section className="page" id="masters">
        <h2>Мастера</h2>
        <ErrorBox error={masters.error} />
        <div className="masters">
          {people.map((m) => (
            <article key={m.id}>
              <h3>{m.name}</h3>
              <p className="muted">{m.specialization}{m.experienceYears != null && `, опыт ${years(m.experienceYears)}`}</p>
              <dl>{services.data?.filter((s) => offer(m, s.id)).map((s) => {
                const o = offer(m, s.id)
                return <div key={s.id}><dt>{s.name}</dt><dd>{price(o.priceFrom, o.priceTo)}</dd></div>
              })}</dl>
              {m.byRequest
                ? <a href={SALON.whatsapp} target="_blank" rel="noreferrer">Запись по договорённости в WhatsApp</a>
                : <Link to={'/booking?master=' + m.id}>Записаться к мастеру</Link>}
            </article>
          ))}
        </div>
      </section>
    </>
  )
}
