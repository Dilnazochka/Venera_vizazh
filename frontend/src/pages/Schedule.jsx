import TelegramConnect from '../components/TelegramConnect'
import { ErrorBox, Loading, Status } from '../components/ui'
import { day, time } from '../format'
import { useLoad } from '../useLoad'

/** Кабинет мастера: свои записи начиная с сегодняшнего дня. */
export default function Schedule() {
  const { data, error } = useLoad('/bookings/my')
  const days = Object.entries(Object.groupBy(data?.filter((b) => b.status !== 'CANCELLED') ?? [], (b) => day(b.startAt)))
  return (
    <section className="page">
      <h1>Моё расписание</h1>
      <TelegramConnect />
      <ErrorBox error={error} />
      {!data && !error && <Loading />}
      {data && days.length === 0 && <p className="muted">Записей пока нет.</p>}
      {days.map(([title, list]) => (
        <div key={title} className="group">
          <h2>{title}</h2>
          {list.map((b) => (
            <article className="card" key={b.id}>
              <div className="card-head"><h3>{time(b.startAt)}–{time(b.endAt)}, {b.service}</h3><Status value={b.status} /></div>
              <p>Клиент: {b.customer}</p>
              {b.comment && <p className="muted">Пожелания: {b.comment}</p>}
            </article>
          ))}
        </div>
      ))}
    </section>
  )
}
