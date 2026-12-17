import { useState } from 'react'
import { Link, Navigate, useSearchParams } from 'react-router-dom'
import { api } from '../api'
import { homeOf, useAuth } from '../auth'
import { ErrorBox, Field } from '../components/ui'

function useForm(path) {
  const { user, signIn } = useAuth()
  const [params] = useSearchParams()
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const next = params.get('next')
  // Переходим только внутри сайта: //другой-сайт сюда не пройдёт
  const target = next && /^\/(?![/\\])/.test(next) ? next : null

  async function submit(e) {
    e.preventDefault()
    setBusy(true); setError(null)
    try { signIn(await api(path, { method: 'POST', body: Object.fromEntries(new FormData(e.target)) })) }
    catch (err) { setError(err); setBusy(false) }
  }
  const query = target ? '?next=' + encodeURIComponent(target) : ''
  return { submit, error, busy, query, redirect: user && <Navigate to={target ?? homeOf(user)} replace /> }
}

export function Login() {
  const f = useForm('/auth/login')
  return f.redirect || (
    <section className="page narrow">
      <h1>Вход</h1>
      <form onSubmit={f.submit}>
        <Field label="Email"><input name="email" type="email" autoComplete="email" required /></Field>
        <Field label="Пароль"><input name="password" type="password" autoComplete="current-password" required /></Field>
        <ErrorBox error={f.error} />
        <button className="button" disabled={f.busy}>Войти</button>
      </form>
      <p>Впервые у нас? <Link to={'/register' + f.query}>Зарегистрироваться</Link></p>
    </section>
  )
}

export function Register() {
  const f = useForm('/auth/register')
  return f.redirect || (
    <section className="page narrow">
      <h1>Регистрация</h1>
      <form onSubmit={f.submit}>
        <Field label="Имя"><input name="name" autoComplete="name" maxLength="120" required /></Field>
        <Field label="Телефон" hint="Салон позвонит, если нужно уточнить запись"><input name="phone" type="tel" autoComplete="tel" required /></Field>
        <Field label="Email"><input name="email" type="email" autoComplete="email" required /></Field>
        <Field label="Пароль" hint="Не меньше 8 символов"><input name="password" type="password" autoComplete="new-password" minLength="8" required /></Field>
        <ErrorBox error={f.error} />
        <button className="button" disabled={f.busy}>Зарегистрироваться</button>
      </form>
      <p>Уже есть аккаунт? <Link to={'/login' + f.query}>Войти</Link></p>
    </section>
  )
}
