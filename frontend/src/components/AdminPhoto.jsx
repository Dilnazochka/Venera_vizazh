import { useEffect, useState } from 'react'
import { loadSession } from '../api'

/** Неопубликованное фото сервер отдаёт только администратору, поэтому загружаем его вместе с токеном. */
export default function AdminPhoto({ id, alt }) {
  const [src, setSrc] = useState(null)
  const [failed, setFailed] = useState(false)
  useEffect(() => {
    let url, current = true
    fetch(`/api/admin/portfolio/${id}/image`, { headers: { Authorization: 'Bearer ' + loadSession()?.token } })
      .then((r) => (r.ok ? r.blob() : Promise.reject()))
      .then((blob) => { if (current) { url = URL.createObjectURL(blob); setSrc(url) } })
      .catch(() => current && setFailed(true))
    return () => { current = false; if (url) URL.revokeObjectURL(url) }
  }, [id])
  if (failed) return <div className="photo-empty">Файл фото не найден в папке uploads</div>
  return src ? <img src={src} alt={alt} /> : <div className="photo-empty">Загружаем…</div>
}
