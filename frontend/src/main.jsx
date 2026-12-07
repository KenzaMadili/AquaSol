import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import '@fontsource-variable/inter'
import '@fontsource-variable/newsreader/opsz.css'
import './index.css'
import './components/ui/ui.css'
import App from './App.jsx'
import { initTheme } from './components/ui/theme'

initTheme()

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
