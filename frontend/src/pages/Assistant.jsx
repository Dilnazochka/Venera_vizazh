import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { useAuth } from '../auth'
import { ErrorBox } from '../components/ui'
import { dateTime, duration, price } from '../format'
import { useLoad } from '../useLoad'

const HELLO = 'Здравствуйте! Напишите, что хотите сделать и когда. Я проверю свободное время.'
const EXAMPLES = ['Хочу свадебный макияж в субботу днём', 'Сколько стоит вечерний макияж?', 'Какие есть причёски?']

/** Карточка записи из чата. Данные пришли с сервера, запись создаётся только после нажатия кнопки. */
function DraftCard({ draft, onChanged }) {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [key] = useState(() => crypto.randomUUID())
  const [state, setState] = useState('ready') // ready | busy | done | failed
  const [error, setError] = useState(null)

  async function confirm() {
    if (!user) {
      // Гость входит, а выбор ждёт его на странице записи
      sessionStorage.setItem('venera-draft', JSON.stringify({ service: draft.serviceId, master: draft.employeeId, startAt: draft.startAt, surcharge: draft.surcharge, key }))
      return navigate('/login?next=/booking')
    }
    setState('busy'); setError(null)
    try {
      await api('/bookings', { method: 'POST', body: { serviceId: draft.serviceId, employeeId: draft.employeeId, startAt: draft.startAt, requestKey: key } })
      setState('done')
      onChanged('Запись создана и ждёт подтверждения салона.')
    } catch (e) {
      setError(e)
      setState(e.status === 409 ? 'failed' : 'ready')
    }
  }
  return (
    <div className="draft">
      <b>{draft.service}</b>
      <span>{dateTime(draft.startAt)}, {duration(draft.durationMin)}</span>
      <span>Мастер {draft.employee}</span>
      <b>{price(draft.priceFrom, draft.priceTo)}</b>
      {draft.surcharge > 0 && <small>включая {draft.surcharge} сом за раннее время</small>}
      <ErrorBox error={error} />
      {state === 'done' && <Link to="/my">Открыть мои записи</Link>}
      {state === 'failed' && <span>Напишите другое время или <Link to="/booking">выберите его в расписании</Link>.</span>}
      {(state === 'ready' || state === 'busy') && (user && user.role !== 'CLIENT'
        ? <span className="muted">Вы вошли как сотрудник. Записаться может только клиент.</span>
        : <button type="button" className="button" disabled={state === 'busy'} onClick={confirm}>{user ? 'Подтвердить запись' : 'Войти и записаться'}</button>)}
    </div>
  )
}

export default function Assistant() {
  const status = useLoad('/assistant')
  const [messages, setMessages] = useState([])
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const end = useRef(null)
  useEffect(() => { if (messages.length) end.current?.scrollIntoView({ block: 'nearest' }) }, [messages, busy, error])

  async function send(value) {
    const question = value.trim()
    if (!question || busy) return
    const history = [...messages, { role: 'user', text: question }]
    setMessages(history); setText(''); setBusy(true); setError(null)
    try {
      const answer = await api('/assistant/messages', { method: 'POST', body: {
        messages: history.slice(-12).map((m) => ({ role: m.role, text: m.text.slice(0, 1000) })) } })
      setMessages([...history, { role: 'assistant', text: answer.text, draft: answer.draft }])
    } catch (e) {
      setMessages(messages); setText(question) // вопрос возвращается в поле, чтобы не набирать снова
      setError(e)
    }
    setBusy(false)
  }

  if (status.error || status.data?.enabled === false) return (
    <section className="page narrow">
      <h1>AI-помощник</h1>
      <p>Помощник сейчас недоступен. Записаться можно обычным способом.</p>
      <Link className="button" to="/booking">Выбрать время</Link>
    </section>
  )
  return (
    <section className="page chat">
      <div className="title-row"><h1>AI-помощник</h1><Link to="/booking">Записаться без помощника</Link></div>
      <div className="messages" aria-live="polite">
        <p className="msg">{HELLO}</p>
        {messages.map((m, i) => (
          <div key={i} className={m.role === 'user' ? 'msg mine' : 'msg'}>
            <p>{m.text}</p>
            {m.draft && <DraftCard draft={m.draft} onChanged={(t) => setMessages((list) => [...list, { role: 'assistant', text: t }])} />}
          </div>
        ))}
        {busy && <p className="msg muted">Проверяю…</p>}
        <div ref={end} />
      </div>
      {messages.length === 0 && <div className="slots">{EXAMPLES.map((e) => <button type="button" className="slot" key={e} onClick={() => send(e)}>{e}</button>)}</div>}
      <ErrorBox error={error} />
      <form className="ask" onSubmit={(e) => { e.preventDefault(); send(text) }}>
        <input aria-label="Ваше сообщение" placeholder="Например: укладка завтра после обеда" maxLength="1000" value={text} onChange={(e) => setText(e.target.value)} />
        <button className="button" disabled={busy || !text.trim()}>Отправить</button>
      </form>
      <p className="muted">Отвечает искусственный интеллект, он может ошибаться. Сообщения обрабатывает внешний AI-сервис: не пишите телефон, адрес и другие личные данные.</p>
    </section>
  )
}
