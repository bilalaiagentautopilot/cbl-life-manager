import { useEffect, useRef } from 'react'
import type { IconName } from '../components/Icon'

/**
 * The main action of the open screen. Wide screens show it in the page title
 * bar, so the phone's floating + button is not needed there.
 */
export interface PageAction {
  label: string
  icon: IconName
  onClick: () => void
}

type Listener = (action: PageAction | null) => void

const stack: { id: number; action: PageAction }[] = []
const listeners = new Set<Listener>()
let seq = 0

function top(): PageAction | null {
  return stack.length ? stack[stack.length - 1].action : null
}

function emit(): void {
  const action = top()
  for (const fn of listeners) fn(action)
}

export function usePageAction(action: PageAction | null): void {
  const id = useRef(0)
  if (!id.current) id.current = ++seq
  const latest = useRef(action)
  latest.current = action
  const label = action?.label ?? ''
  const icon = action?.icon ?? ''

  useEffect(() => {
    const key = id.current
    const remove = () => {
      const index = stack.findIndex((item) => item.id === key)
      if (index >= 0) {
        stack.splice(index, 1)
        emit()
      }
    }
    remove()
    const current = latest.current
    if (current) {
      stack.push({
        id: key,
        action: {
          label: current.label,
          icon: current.icon,
          // Always call the newest handler, so the button never reads old state.
          onClick: () => latest.current?.onClick(),
        },
      })
      emit()
    }
    return remove
  }, [label, icon])
}

export function subscribePageAction(fn: Listener): () => void {
  listeners.add(fn)
  fn(top())
  return () => {
    listeners.delete(fn)
  }
}
