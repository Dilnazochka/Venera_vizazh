import { STATUS } from '../format'

export const ErrorBox = ({ error }) => error ? <p className="error" role="alert">{error.message ?? error}</p> : null
export const Loading = () => <p className="muted" role="status">Загружаем…</p>
export const Status = ({ value }) => <span className={'status status-' + value.toLowerCase()}>{STATUS[value]}</span>

export function Field({ label, hint, children }) {
  return <label className="field"><span>{label}</span>{children}{hint && <small>{hint}</small>}</label>
}
