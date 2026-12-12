import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { HashRouter } from 'react-router-dom'
import { registerSW } from 'virtual:pwa-register'
import App from './App'
import { ErrorBoundary } from './components/ErrorBoundary'
import { StoreProvider } from './lib/store'
import { selectSpace } from './lib/db'
import './styles.css'
import './android.css'
import './desktop.css'

registerSW({ immediate: true })

// Pick the saved space before the first read, so each space opens its own data.
selectSpace(localStorage.getItem('cbl:space') ?? '')

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ErrorBoundary>
      <StoreProvider>
        <HashRouter>
          <App />
        </HashRouter>
      </StoreProvider>
    </ErrorBoundary>
  </StrictMode>,
)
