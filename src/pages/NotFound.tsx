import { Link } from 'react-router-dom'
import { Icon } from '../components/Icon'

export default function NotFound() {
  return (
    <div className="screen">
      <div className="card">
        <div className="empty">
          <span className="empty-icon">
            <Icon name="search" size={24} />
          </span>
          <b>This page is not here</b>
          <span>The link may be old, or it was typed by hand. Your data is untouched.</span>
          <Link className="btn btn-primary btn-sm" to="/">
            Back to Home
          </Link>
        </div>
      </div>
    </div>
  )
}
