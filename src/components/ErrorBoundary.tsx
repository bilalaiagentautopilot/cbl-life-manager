import { Component, type ErrorInfo, type ReactNode } from 'react'
import { Icon } from './Icon'

interface Props {
  children: ReactNode
}

interface State {
  error: Error | null
}

/** Keeps a render error from turning the whole app into a white screen. */
export class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null }

  static getDerivedStateFromError(error: Error): State {
    return { error }
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('CBL Life Manager crashed', error, info.componentStack)
  }

  render() {
    const { error } = this.state
    if (!error) return this.props.children
    return (
      <div className="app" style={{ display: 'grid', placeItems: 'center', minHeight: '100dvh' }}>
        <div className="empty" style={{ padding: 24 }}>
          <span className="empty-icon" style={{ width: 64, height: 64, borderRadius: 22 }}>
            <Icon name="alert" size={28} />
          </span>
          <b>Something broke on this screen</b>
          <span>
            Your data is still safe on this phone. Reload to keep going — if it happens again, export
            a backup first.
          </span>
          <div style={{ display: 'flex', gap: 8, marginTop: 6 }}>
            <button className="btn btn-primary" onClick={() => window.location.reload()}>
              Reload the app
            </button>
            <button
              className="btn btn-soft"
              onClick={() => {
                window.location.hash = '#/'
                this.setState({ error: null })
              }}
            >
              Go home
            </button>
          </div>
          <span className="tiny" style={{ marginTop: 8 }}>
            {error.message}
          </span>
        </div>
      </div>
    )
  }
}

export default ErrorBoundary
