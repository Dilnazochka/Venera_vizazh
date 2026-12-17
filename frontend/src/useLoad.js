import { useCallback, useEffect, useState } from 'react'
import { api } from './api'

/** Загружает данные при открытии страницы. path = null: ничего не загружать. */
export function useLoad(path) {
  const [state, setState] = useState({ path: null, data: null, error: null })
  const [version, setVersion] = useState(0)
  useEffect(() => {
    if (!path) return
    let current = true // ответ на старый запрос не должен заменить новый
    api(path).then(
      (data) => current && setState({ path, data, error: null }),
      (error) => current && setState({ path, data: null, error }),
    )
    return () => { current = false }
  }, [path, version])
  const reload = useCallback(() => setVersion((v) => v + 1), [])
  const fresh = state.path === path
  return { data: fresh ? state.data : null, error: fresh ? state.error : null, reload }
}
