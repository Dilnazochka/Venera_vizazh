import { useEffect, useState } from 'react'
import { api } from '../api'
import { useLoad } from '../useLoad'
import { ErrorBox } from './ui'

/** Подключение уведомлений в Telegram. Не показывается, если в салоне бот не настроен. */
export default function TelegramConnect() {
  const { data, reload } = useLoad('/telegram')
  const [error, setError] = useState(null)
  const [waiting, setWaiting] = useState(false)
  // Пока человек открывает бота, проверяем, подключился ли он
  useEffect(() => {
    if (!waiting || data?.linked) return
    const t = setInterval(reload, 3000)
    return () => clearInterval(t)
  }, [waiting, data, reload])
  if (!data?.enabled) return null

  async function connect() {
    setError(null)
    const tab = window.open('', '_blank') // открываем вкладку сразу, иначе браузер может её заблокировать
    try {
      const { url } = await api('/telegram/link', { method: 'POST' })
      if (tab) tab.location = url
      else window.location.href = url
      setWaiting(true)
    } catch (e) { tab?.close(); setError(e) }
  }
  async function disconnect() {
    try { await api('/telegram/link', { method: 'DELETE' }); setWaiting(false); reload() } catch (e) { setError(e) }
  }
  return (
    <div className="telegram">
      {data.linked
        ? <><span>Уведомления о записях приходят в Telegram.</span><button type="button" className="link" onClick={disconnect}>Отключить</button></>
        : <><span>{waiting ? 'В Telegram нажмите «Запустить» или Start. Подключение появится здесь само.' : 'Получайте подтверждения и изменения записей в Telegram.'}</span>
            <button type="button" className="button ghost small" onClick={connect}>{waiting ? 'Открыть Telegram ещё раз' : 'Подключить Telegram'}</button></>}
      <ErrorBox error={error} />
    </div>
  )
}
