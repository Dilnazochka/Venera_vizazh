import { NavLink, Route, Routes } from 'react-router-dom'
import AdminBookings from './AdminBookings'
import AdminCustomers from './AdminCustomers'
import AdminMasters from './AdminMasters'
import AdminPortfolio from './AdminPortfolio'
import AdminServices from './AdminServices'

export default function Admin() {
  return (
    <section className="page">
      <nav className="tabs">
        <NavLink to="/admin" end>Записи</NavLink>
        <NavLink to="/admin/customers">Клиенты</NavLink>
        <NavLink to="/admin/services">Услуги</NavLink>
        <NavLink to="/admin/masters">Мастера и графики</NavLink>
        <NavLink to="/admin/portfolio">Портфолио</NavLink>
      </nav>
      <Routes>
        <Route index element={<AdminBookings />} />
        <Route path="customers" element={<AdminCustomers />} />
        <Route path="services" element={<AdminServices />} />
        <Route path="portfolio" element={<AdminPortfolio />} />
        <Route path="masters" element={<AdminMasters />} />
      </Routes>
    </section>
  )
}
