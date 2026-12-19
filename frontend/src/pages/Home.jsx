import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ErrorBox, Loading } from '../components/ui'
import { duration, price } from '../format'
import { lowestPrice } from '../offers'
import { SALON } from '../salon'
import { useLoad } from '../useLoad'

const photoUrl = (p) => `/api/portfolio/${p.id}/image`

/** Фото, которое прячется, если файл не загрузился. */
function Photo({ photo, alt, className }) {
  const [broken, setBroken] = useState(false)
  return broken ? null : <img className={className} src={photoUrl(photo)} alt={alt} loading="lazy" onError={() => setBroken(true)} />
}

export default function Home() {
  const services = useLoad('/services')
  const masters = useLoad('/employees')
  const portfolio = useLoad('/portfolio').data ?? []
  const people = masters.data ?? []
  const groups = Object.entries(Object.groupBy(services.data ?? [], (s) => s.category))
  const masterOf = (p) => people.find((m) => m.id === p.employeeId)
  const serviceOf = (p) => services.data?.find((s) => s.id === p.serviceId)

  return (
    <>
      <section className="cover">
        <h1 className="wordmark"><span>Venera</span> <span>Vizazh</span></h1>
        {portfolio.length > 0 && (
          <div className="cover-photos" aria-hidden="true">
            {portfolio.slice(0, 5).map((p) => <Photo key={p.id} photo={p} alt="" />)}
          </div>
        )}
        <div className="cover-text">
          <p>Макияж и причёски в Бишкеке. Выберите мастера и время, свободные часы видно сразу.</p>
          <div className="actions">
            <Link className="button big" to="/booking">Записаться</Link>
            <Link className="cover-link" to="/assistant">Спросить AI-помощника</Link>
          </div>
        </div>
      </section>

      {portfolio.length > 0 && (
        <section className="page" id="works">
          <h2 className="display">Работы</h2>
          <div className="gallery">
            {portfolio.map((p) => {
              const master = masterOf(p), service = serviceOf(p)
              if (!master || !service) return null
              return (
                <figure key={p.id}>
                  <Photo photo={p} alt={`${service.name}, мастер ${master.name}`} />
                  <figcaption><b>{master.name}</b><small>{service.name}</small>
                    {master.byRequest
                      ? <a href={SALON.whatsapp} target="_blank" rel="noreferrer">Написать в WhatsApp</a>
                      : <Link to={`/booking?service=${service.id}&master=${master.id}`}>Хочу такой образ</Link>}
                  </figcaption>
                </figure>
              )
            })}
          </div>
        </section>
      )}

      <section className="page" id="services">
        <h2 className="display">Цены</h2>
        <p className="muted">Указана самая низкая цена. У каждого мастера своя, её видно при записи.</p>
        <ErrorBox error={services.error} />
        {!services.data && !services.error && <Loading />}
        <div className="menu">
          {groups.map(([category, list]) => (
            <div key={category}>
              <h3>{category}</h3>
              <ul>
                {list.map((s) => {
                  const p = lowestPrice(people, s.id)
                  return (
                    <li key={s.id}>
                      <Link to={'/booking?service=' + s.id}>
                        <span className="menu-name">{s.name}<small>{duration(s.durationMin)}</small></span>
                        <span className="menu-price">{p && price(p.priceFrom, null)}</span>
                      </Link>
                    </li>)
                })}
              </ul>
            </div>
          ))}
        </div>
      </section>

      <section className="page" id="masters">
        <h2 className="display">Мастера</h2>
        <ErrorBox error={masters.error} />
        <div className="masters">
          {people.map((m) => {
            const cheapest = Math.min(...m.offers.map((o) => o.priceFrom))
            const inner = <>
              {/* Фото работ показывают клиенток, поэтому здесь первая буква имени, пока нет фото самих мастеров */}
              <span className="master-letter" aria-hidden="true">{m.name[0]}</span>
              <b>{m.name}</b>
              <small>{m.specialization}</small>
              <span>{m.byRequest ? 'Запись в WhatsApp' : `от ${new Intl.NumberFormat('ru-RU').format(cheapest)} сом`}</span>
            </>
            return m.byRequest
              ? <a key={m.id} className="master" href={SALON.whatsapp} target="_blank" rel="noreferrer">{inner}</a>
              : <Link key={m.id} className="master" to={'/booking?master=' + m.id}>{inner}</Link>
          })}
        </div>
      </section>
    </>
  )
}
