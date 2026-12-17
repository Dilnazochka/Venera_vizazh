// Единственное место, где интерфейс обращается к серверу
const KEY = 'venera-session'

export function loadSession() {
  try { return JSON.parse(localStorage.getItem(KEY)) } catch { return null }
}
export function saveSession(session) {
  if (session) localStorage.setItem(KEY, JSON.stringify(session))
  else localStorage.removeItem(KEY)
}

export async function api(path, { method = 'GET', body } = {}) {
  const token = loadSession()?.token
  const isForm = body instanceof FormData // форма с файлом
  let response
  try {
    response = await fetch('/api' + path, {
      method,
      headers: {
        ...(body && !isForm && { 'Content-Type': 'application/json' }),
        ...(token && { Authorization: 'Bearer ' + token }),
      },
      body: isForm ? body : body && JSON.stringify(body),
    })
  } catch {
    throw new Error('Нет связи с сервером. Проверьте интернет и попробуйте ещё раз')
  }
  const text = await response.text()
  let data = null
  try { data = text ? JSON.parse(text) : null } catch { /* ответ не в формате JSON */ }
  if (response.ok) return data

  // Срок входа истёк: просим войти заново
  if (response.status === 401 && token && path !== '/auth/login') window.dispatchEvent(new Event('session-expired'))
  const error = new Error(data?.message
    || (response.status === 401 ? 'Войдите, чтобы продолжить' : 'Сервер не ответил. Попробуйте ещё раз через минуту'))
  error.status = response.status
  error.alternatives = data?.alternatives || []
  throw error
}
