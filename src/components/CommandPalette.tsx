import { useEffect, useMemo, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Icon } from './Icon'
import { PAGES } from '../lib/pages'

/**
 * Ctrl+K (or Cmd+K) opens a small list of every screen.
 * Type to filter, arrows to move, Enter to open, Esc to close.
 */
export function CommandPalette() {
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [query, setQuery] = useState('')
  const [cursor, setCursor] = useState(0)
  const field = useRef<HTMLInputElement>(null)

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault()
        setOpen((value) => !value)
      } else if (event.key === 'Escape') {
        setOpen(false)
      }
    }
    const onOpen = () => setOpen(true)
    window.addEventListener('keydown', onKey)
    window.addEventListener('cbl:palette', onOpen)
    return () => {
      window.removeEventListener('keydown', onKey)
      window.removeEventListener('cbl:palette', onOpen)
    }
  }, [])

  useEffect(() => {
    if (!open) return
    setQuery('')
    setCursor(0)
    const timer = window.setTimeout(() => field.current?.focus(), 30)
    return () => window.clearTimeout(timer)
  }, [open])

  const results = useMemo(() => {
    const word = query.trim().toLowerCase()
    if (!word) return PAGES
    return PAGES.filter((page) =>
      `${page.title} ${page.subtitle ?? ''} ${page.group}`.toLowerCase().includes(word),
    )
  }, [query])

  if (!open) return null

  const go = (path: string) => {
    setOpen(false)
    navigate(path)
  }

  return (
    <>
      <div className="palette-backdrop" onClick={() => setOpen(false)} />
      <div className="palette" role="dialog" aria-modal="true" aria-label="Go to a screen">
        <div className="palette-field">
          <Icon name="search" size={18} />
          <input
            ref={field}
            className="palette-input"
            placeholder="Go to a screen…"
            value={query}
            onChange={(event) => {
              setQuery(event.target.value)
              setCursor(0)
            }}
            onKeyDown={(event) => {
              if (event.key === 'ArrowDown') {
                event.preventDefault()
                setCursor((value) => Math.min(results.length - 1, value + 1))
              } else if (event.key === 'ArrowUp') {
                event.preventDefault()
                setCursor((value) => Math.max(0, value - 1))
              } else if (event.key === 'Enter' && results[cursor]) {
                event.preventDefault()
                go(results[cursor].path)
              }
            }}
            aria-label="Go to a screen"
          />
          <kbd className="palette-kbd">Esc</kbd>
        </div>
        <div className="palette-list" role="listbox">
          {results.length === 0 ? (
            <p className="tiny" style={{ padding: '14px 16px' }}>
              No screen has that name.
            </p>
          ) : (
            results.map((page, index) => (
              <button
                key={page.path}
                className={`palette-item ${index === cursor ? 'on' : ''}`}
                onMouseEnter={() => setCursor(index)}
                onClick={() => go(page.path)}
                role="option"
                aria-selected={index === cursor}
              >
                <span className="palette-group">{page.group}</span>
                <span style={{ flex: 1, textAlign: 'left' }}>
                  <b>{page.title}</b>
                  {page.subtitle ? <span className="tiny" style={{ display: 'block' }}>{page.subtitle}</span> : null}
                </span>
                <Icon name="chevron" size={15} />
              </button>
            ))
          )}
        </div>
        <p className="palette-foot">
          <kbd className="palette-kbd">Ctrl</kbd> + <kbd className="palette-kbd">K</kbd> opens this list
        </p>
      </div>
    </>
  )
}
