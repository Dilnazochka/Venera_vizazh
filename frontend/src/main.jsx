import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import '@fontsource-variable/golos-text'
import '@fontsource-variable/alumni-sans'
import './styles.css'
import { AuthProvider } from './auth'
import App from './App'

createRoot(document.getElementById('root')).render(
  <StrictMode><BrowserRouter><AuthProvider><App /></AuthProvider></BrowserRouter></StrictMode>,
)
