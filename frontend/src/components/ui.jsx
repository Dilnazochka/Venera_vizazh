import { STATUS } from '../format'

export const ErrorBox = ({ error }) => error ? <p className="error" role="alert">{error.message ?? error}</p> : null
export const Loading = () => <p className="muted" role="status">Загружаем…</p>
export const Status = ({ value }) => <span className={'status status-' + value.toLowerCase()}>{STATUS[value]}</span>

export function Field({ label, hint, children }) {
  return <label className="field"><span>{label}</span>{children}{hint && <small>{hint}</small>}</label>
}

// Оттенки «палетки» для услуг
const SHADES = [['#e8b4a6', '#c9705f', '#8c1c4a'], ['#d9a066', '#a3482e', '#3f1a33'], ['#f1d3cc', '#d98c9a', '#b14a6e'],
  ['#cdb3c9', '#8a5c86', '#4a1b3a'], ['#e7c79b', '#b5703f', '#6b2a22']]
export const Pans = ({ index }) => (
  <span className="pans" aria-hidden="true">{SHADES[index % SHADES.length].map((c) => <i key={c} style={{ background: c }} />)}</span>
)
