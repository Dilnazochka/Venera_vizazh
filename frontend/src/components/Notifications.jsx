import { useEffect, useState } from 'react'
import { api } from '../api'
import { dateTime } from '../format'
import { useLoad } from '../useLoad'

export default function Notifications() {
  const { data, reload } = useLoad('/notifications')
  const [open, setOpen] = useState(false)
  useEffect(() => { const t = setInterval(reload, 30000); return () => clearInterval(t) }, [reload])
  const unread = data?.filter((n) => !n.read).length ?? 0

  function toggle() {
    if (open && unread) api('/notifications/read', { method: 'POST' }).then(reload, () => {})
    setOpen(!open)
  }
  return (
    <div className="bell">
      <button type="button" className="link" aria-expanded={open} onClick={toggle}>
        Уведомления{unread > 0 && <b className="badge">{unread}</b>}
      </button>
      {open && (
        <div className="bell-list">
          {!data?.length && <p className="muted">Уведомлений пока нет</p>}
          {data?.map((n) => <p key={n.id} className={n.read ? '' : 'unread'}>{n.text}<small>{dateTime(n.createdAt)}</small></p>)}
        </div>
      )}
    </div>
  )
}
