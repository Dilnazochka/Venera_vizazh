import { Link } from 'react-router-dom'
import { ErrorBox, Loading, Pans } from '../components/ui'
import { duration, price, years } from '../format'
import { useLoad } from '../useLoad'

export default function Home() {
  const services = useLoad('/services')
  const masters = useLoad('/employees')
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
        <ErrorBox error={services.error} />
        {!services.data && !services.error && <Loading />}
        {groups.map(([category, list]) => (
          <div key={category} className="group">
            <h3>{category}</h3>
            <ul className="services">
              {list.map((s) => (
                <li key={s.id}>
                  <Pans index={index++} />
                  <div className="grow"><b>{s.name}</b><span className="muted">{s.description}</span></div>
                  <div className="cost"><b>{price(s.priceFrom, s.priceTo)}</b><span className="muted">{duration(s.durationMin)}</span></div>
                  <Link className="button ghost" to={'/booking?service=' + s.id} aria-label={'Записаться: ' + s.name}>Записаться</Link>
                </li>
              ))}
            </ul>
          </div>
        ))}
      </section>

      <section className="page" id="masters">
        <h2>Мастера</h2>
        <ErrorBox error={masters.error} />
        <div className="masters">
          {masters.data?.map((m) => (
            <article key={m.id}>
              <span className="avatar" aria-hidden="true">{m.name[0]}</span>
              <div>
                <h3>{m.name}</h3>
                <p>{m.specialization}, опыт {years(m.experienceYears)}</p>
                <p className="muted">{services.data?.filter((s) => m.serviceIds.includes(s.id)).map((s) => s.name).join(', ')}</p>
                <Link to={'/booking?master=' + m.id}>Записаться к мастеру</Link>
              </div>
            </article>
          ))}
        </div>
      </section>
    </>
  )
}
