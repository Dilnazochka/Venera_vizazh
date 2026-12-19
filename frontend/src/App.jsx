import { useEffect } from 'react'
import { Link, Navigate, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router-dom'
import { homeOf, useAuth } from './auth'
import Notifications from './components/Notifications'
import Admin from './pages/admin/Admin'
import Assistant from './pages/Assistant'
import Booking from './pages/Booking'
import Home from './pages/Home'
import { Login, Register } from './pages/Login'
import MyBookings from './pages/MyBookings'
import Schedule from './pages/Schedule'

/** Страница только для указанной роли. Настоящую проверку прав делает сервер. */
function Only({ role, children }) {
  const { user } = useAuth()
  const { pathname } = useLocation()
  if (!user) return <Navigate to={'/login?next=' + encodeURIComponent(pathname)} replace />
  return user.role === role ? children : <Navigate to={homeOf(user)} replace />
}

const CABINET = { CLIENT: 'Мои записи', MASTER: 'Расписание', ADMIN: 'Управление' }

export default function App() {
  const { user, signOut } = useAuth()
  const navigate = useNavigate()
  const { pathname, hash, search } = useLocation()
  useEffect(() => {
    if (hash) document.getElementById(hash.slice(1))?.scrollIntoView()
    else window.scrollTo(0, 0)
  }, [pathname, hash])

  return (
    <>
      <header className="header">
        <Link to="/" className="logo">Venera Vizazh</Link>
        <nav>
          <Link to="/#works">Работы</Link>
          <Link to="/#services">Цены</Link>
          <Link to="/#masters">Мастера</Link>
          <NavLink to="/assistant">AI-помощник</NavLink>
          {user
            ? <>
                <NavLink to={homeOf(user)}>{CABINET[user.role]}</NavLink>
                {user.role !== 'ADMIN' && <Notifications key={user.id} />}
                <button type="button" className="link" onClick={() => { signOut(); navigate('/') }}>Выйти</button>
              </>
            : <NavLink to="/login">Войти</NavLink>}
        </nav>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/booking" element={<Booking key={search} />} />
          <Route path="/assistant" element={<Assistant />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/my" element={<Only role="CLIENT"><MyBookings /></Only>} />
          <Route path="/schedule" element={<Only role="MASTER"><Schedule /></Only>} />
          <Route path="/admin/*" element={<Only role="ADMIN"><Admin /></Only>} />
          <Route path="*" element={<section className="page"><h1>Такой страницы нет</h1><Link to="/">На главную</Link></section>} />
        </Routes>
      </main>
    </>
  )
}
