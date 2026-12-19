import { useEffect, useMemo, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Icon } from '../components/Icon'
import { Empty, Sheet } from '../components/ui'
import { askConfirm } from '../components/Confirm'
import { useStore } from '../lib/store'
import { putFile } from '../lib/db'
import { compressImage, imageUrl } from '../lib/images'
import { scheduleFileCleanup } from '../lib/fileCleanup'
import { addDays, fullDate, relDay, timeLabel, todayKey } from '../lib/dates'
import { newId, remove, upsert } from '../lib/util'
import {
  blankMeet,
  blankPerson,
  daysSinceMeet,
  followUpDue,
  lastMeet,
  meetFileIds,
  needsReconnect,
  parseInterests,
  personFileIds,
  personText,
  sortMeets,
  sortPeople,
  type MeetSort,
} from '../lib/meets'
import type { MeetEntry, MeetImage, Person } from '../types'

const SORTS: { value: MeetSort; label: string }[] = [
  { value: 'recent', label: 'Newest meet first' },
  { value: 'oldest', label: 'Oldest meet first' },
  { value: 'followup', label: 'Follow-up date' },
  { value: 'name', label: 'Name A–Z' },
]

function daysLabel(days: number | null): string {
  if (days === null) return 'No meet yet'
  if (days <= 0) return 'Met today'
  if (days === 1) return 'Met yesterday'
  return `Met ${days} days ago`
}

function meetWhen(meet: MeetEntry): string {
  return [fullDate(meet.date), meet.time ? timeLabel(meet.time) : ''].filter(Boolean).join(' · ')
}

function StoredImage({
  fileId,
  alt,
  className,
  fallbackSize = 20,
}: {
  fileId: string
  alt: string
  className?: string
  fallbackSize?: number
}) {
  const [url, setUrl] = useState('')
  useEffect(() => {
    let alive = true
    setUrl('')
    // Shared cache: one URL per file, reused by cards, detail and thumbnails.
    void imageUrl(fileId).then((cached) => {
      if (cached && alive) setUrl(cached)
    })
    return () => {
      alive = false
    }
  }, [fileId])
  if (!url) {
    return (
      <span className="meet-img-empty">
        <Icon name="image" size={fallbackSize} />
      </span>
    )
  }
  return <img className={className} src={url} alt={alt} />
}

function Avatar({ person, size = 56 }: { person: Person; size?: number }) {
  if (person.photoId) {
    return (
      <span className="meet-avatar" style={{ width: size, height: size }}>
        <StoredImage fileId={person.photoId} alt={person.name} className="meet-avatar-img" />
      </span>
    )
  }
  return (
    <span className="meet-avatar meet-avatar-letter" style={{ width: size, height: size, fontSize: size * 0.4 }}>
      {(person.name.trim()[0] ?? '?').toUpperCase()}
    </span>
  )
}

export default function LastMeet() {
  const { state, update, toast } = useStore()
  const today = todayKey()
  const [query, setQuery] = useState('')
  const [sort, setSort] = useState<MeetSort>('recent')
  const [onlyDue, setOnlyDue] = useState(false)
  const [searchParams, setSearchParams] = useSearchParams()
  const linkedPerson = searchParams.get('person')
  const [openId, setOpenId] = useState<string | null>(linkedPerson)
  const [personDraft, setPersonDraft] = useState<Person | null>(null)
  const [meetDraft, setMeetDraft] = useState<{ personId: string; meet: MeetEntry } | null>(null)
  const people = state.people
  const openPerson = openId ? (people.find((person) => person.id === openId) ?? null) : null
  const meetOwner = meetDraft ? people.find((person) => person.id === meetDraft.personId) : null

  // A link from Search (or Home) opens one person straight away.
  useEffect(() => {
    if (linkedPerson) setOpenId(linkedPerson)
  }, [linkedPerson])

  const closeDetail = () => {
    setOpenId(null)
    if (linkedPerson) {
      const next = new URLSearchParams(searchParams)
      next.delete('person')
      setSearchParams(next, { replace: true })
    }
  }

  const list = useMemo(() => {
    const word = query.trim().toLowerCase()
    const matched = people.filter((person) => !word || personText(person).includes(word))
    const filtered = onlyDue
      ? matched.filter((person) => followUpDue(person, today) || needsReconnect(person, today))
      : matched
    return sortPeople(filtered, sort)
  }, [people, query, sort, onlyDue, today])

  const savePerson = (next: Person) => {
    const before = people.find((person) => person.id === next.id)
    // Photos the save drops are removed after the Undo window; a photo the save
    // adds is removed again if the user undoes the save.
    const beforeIds = new Set(before ? personFileIds(before) : [])
    const nextIds = new Set(personFileIds(next))
    const cancelCleanup = scheduleFileCleanup([...beforeIds].filter((id) => !nextIds.has(id)))
    const addedIds = [...nextIds].filter((id) => !beforeIds.has(id))
    update((draft) => {
      draft.people = upsert(draft.people, { ...next, updatedAt: Date.now() })
    })
    setPersonDraft(null)
    toast(before ? 'Person updated' : 'Person added', {
      label: 'Undo',
      run: () => {
        cancelCleanup()
        update((draft) => {
          draft.people = before ? upsert(draft.people, before) : remove(draft.people, next.id)
        })
        scheduleFileCleanup(addedIds)
      },
    })
  }

  const deletePerson = async (person: Person) => {
    const ok = await askConfirm({
      title: `Delete ${person.name || 'this person'}?`,
      body: 'Their photo and every meet in their history are removed from this device. You can undo for a few seconds right after.',
      confirmLabel: 'Delete person',
      danger: true,
    })
    if (!ok) return
    const cancelCleanup = scheduleFileCleanup(personFileIds(person))
    update((draft) => {
      draft.people = remove(draft.people, person.id)
    })
    closeDetail()
    toast(`${person.name || 'Person'} deleted`, {
      label: 'Undo',
      run: () => {
        cancelCleanup()
        update((draft) => {
          draft.people = upsert(draft.people, person)
        })
      },
    })
  }

  const saveMeet = (personId: string, meet: MeetEntry) => {
    const owner = people.find((person) => person.id === personId)
    const before = owner?.meets.find((item) => item.id === meet.id)
    const beforeIds = new Set(before ? meetFileIds(before) : [])
    const nextIds = new Set(meetFileIds(meet))
    const cancelCleanup = scheduleFileCleanup([...beforeIds].filter((id) => !nextIds.has(id)))
    const addedIds = [...nextIds].filter((id) => !beforeIds.has(id))
    update((draft) => {
      const target = draft.people.find((person) => person.id === personId)
      if (!target) return
      target.meets = upsert(target.meets, { ...meet, updatedAt: Date.now() })
      target.updatedAt = Date.now()
    })
    setMeetDraft(null)
    toast(before ? 'Meet updated' : 'Meet saved', {
      label: 'Undo',
      run: () => {
        cancelCleanup()
        update((draft) => {
          const target = draft.people.find((person) => person.id === personId)
          if (!target) return
          target.meets = before ? upsert(target.meets, before) : remove(target.meets, meet.id)
          target.updatedAt = Date.now()
        })
        scheduleFileCleanup(addedIds)
      },
    })
  }

  const deleteMeet = (personId: string, meet: MeetEntry) => {
    const cancelCleanup = scheduleFileCleanup(meetFileIds(meet))
    update((draft) => {
      const target = draft.people.find((person) => person.id === personId)
      if (!target) return
      target.meets = remove(target.meets, meet.id)
      target.updatedAt = Date.now()
    })
    setMeetDraft(null)
    toast('Meet deleted', {
      label: 'Undo',
      run: () => {
        cancelCleanup()
        update((draft) => {
          const target = draft.people.find((person) => person.id === personId)
          if (!target) return
          target.meets = upsert(target.meets, meet)
          target.updatedAt = Date.now()
        })
      },
    })
  }

  return (
    <div className={`screen meet-page${openPerson ? ' has-detail' : ''}`}>
      <div className="meet-toolbar">
        <div className="meet-search">
          <span className="meet-search-icon">
            <Icon name="search" size={18} />
          </span>
          <input
            className="input"
            style={{ paddingLeft: 42 }}
            placeholder="Search name, interest or topic"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            aria-label="Search people"
          />
        </div>
        <button className="btn btn-accent" onClick={() => setPersonDraft(blankPerson())} type="button">
          <Icon name="plus" size={17} /> Add person
        </button>
      </div>

      <div className="meet-filters">
        <select
          className="select"
          style={{ width: 'auto' }}
          value={sort}
          onChange={(event) => setSort(event.target.value as MeetSort)}
          aria-label="Sort people"
        >
          {SORTS.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
        <button
          className={`chip ${onlyDue ? 'on' : ''}`}
          onClick={() => setOnlyDue((value) => !value)}
          type="button"
        >
          Follow-up &amp; 30+ days
        </button>
        <span className="tiny">
          {people.length} {people.length === 1 ? 'person' : 'people'}
        </span>
      </div>

      <div className="meet-layout">
        <div className="meet-list-col">
          {list.length === 0 ? (
            <div className="card">
              <Empty
                icon="heart"
                title={
                  people.length === 0 ? 'No people yet' : 'No matching people'
                }
                hint={
                  people.length === 0
                    ? 'Tap Add person above. Keep their photo, interests, last topic and meet photos — all on this device.'
                    : 'Try a different word or clear the filter.'
                }
              />
            </div>
          ) : (
            <div className="meet-grid">
              {list.map((person) => {
                const last = lastMeet(person)
                const due = followUpDue(person, today)
                const stale = needsReconnect(person, today)
                return (
                  <button
                    key={person.id}
                    className={`meet-card ${openId === person.id ? 'on' : ''}`}
                    onClick={() => setOpenId(person.id)}
                    type="button"
                  >
                    <div className="meet-card-head">
                      <Avatar person={person} />
                      <div className="meet-card-id">
                        <p className="row-title">{person.name || 'Unnamed'}</p>
                        <p className="tiny">{person.bio || 'No bio yet'}</p>
                      </div>
                    </div>
                    {person.interests.length ? (
                      <div className="meet-tags">
                        {person.interests.slice(0, 4).map((interest) => (
                          <span className="badge tagbadge" key={interest}>
                            {interest}
                          </span>
                        ))}
                        {person.interests.length > 4 ? (
                          <span className="tiny">+{person.interests.length - 4}</span>
                        ) : null}
                      </div>
                    ) : null}
                    <div className="meet-card-foot">
                      <span className="tiny">
                        {last
                          ? `${last.date === today ? 'Today' : relDay(last.date)} · ${
                              last.topic || 'No topic'
                            }`
                          : 'No meet logged yet'}
                      </span>
                      <span className="meet-badges">
                        {due ? <span className="badge medium">Follow up</span> : null}
                        {stale && !due ? <span className="badge low">30+ days</span> : null}
                      </span>
                    </div>
                  </button>
                )
              })}
            </div>
          )}
        </div>

        {openPerson ? (
          <div className="meet-detail-col">
            <PersonDetail
              key={openPerson.id}
              person={openPerson}
              today={today}
              onClose={closeDetail}
              onEdit={() => setPersonDraft(openPerson)}
              onAddMeet={() => setMeetDraft({ personId: openPerson.id, meet: blankMeet(today) })}
              onEditMeet={(meet) => setMeetDraft({ personId: openPerson.id, meet })}
              onDeleteMeet={(meet) => deleteMeet(openPerson.id, meet)}
              onDelete={() => void deletePerson(openPerson)}
            />
          </div>
        ) : null}
      </div>

      {personDraft ? (
        <PersonEditor
          key={personDraft.id}
          person={personDraft}
          onClose={() => setPersonDraft(null)}
          onSave={savePerson}
        />
      ) : null}

      {meetDraft ? (
        <MeetEditor
          key={meetDraft.meet.id}
          ownerName={meetOwner?.name ?? ''}
          meet={meetDraft.meet}
          existing={Boolean(meetOwner?.meets.some((item) => item.id === meetDraft.meet.id))}
          onClose={() => setMeetDraft(null)}
          onSave={(meet) => saveMeet(meetDraft.personId, meet)}
          onDelete={() => deleteMeet(meetDraft.personId, meetDraft.meet)}
        />
      ) : null}
    </div>
  )
}

function PersonDetail({
  person,
  today,
  onClose,
  onEdit,
  onAddMeet,
  onEditMeet,
  onDeleteMeet,
  onDelete,
}: {
  person: Person
  today: string
  onClose: () => void
  onEdit: () => void
  onAddMeet: () => void
  onEditMeet: (meet: MeetEntry) => void
  onDeleteMeet: (meet: MeetEntry) => void
  onDelete: () => void
}) {
  const [viewImage, setViewImage] = useState<MeetImage | null>(null)
  const meets = sortMeets(person.meets)
  const last = meets[0] ?? null
  const days = daysSinceMeet(person, today)

  return (
    <section className="card meet-detail">
      <div className="meet-detail-head">
        <Avatar person={person} size={64} />
        <div className="meet-detail-id">
          <div className="section-head" style={{ marginTop: 0 }}>
            <h2 className="accenthead">{person.name || 'Unnamed'}</h2>
            <button className="icon-btn" onClick={onClose} aria-label="Close details" type="button">
              <Icon name="close" size={18} />
            </button>
          </div>
          <p className="tiny">{person.bio || 'No bio yet.'}</p>
          {person.interests.length ? (
            <div className="meet-tags">
              {person.interests.map((interest) => (
                <span className="badge tagbadge" key={interest}>
                  {interest}
                </span>
              ))}
            </div>
          ) : null}
        </div>
      </div>

      <div className="meet-summary">
        <div>
          <span className="tiny">Last meet</span>
          <b>{last ? meetWhen(last) : 'No meet yet'}</b>
        </div>
        <div>
          <span className="tiny">Last topic</span>
          <b>{last?.topic || '—'}</b>
        </div>
        <div>
          <span className="tiny">Since then</span>
          <b>{daysLabel(days)}</b>
        </div>
        <div>
          <span className="tiny">Next follow-up</span>
          <b>
            {person.followUp
              ? followUpDue(person, today)
                ? `${relDay(person.followUp)} — due`
                : relDay(person.followUp)
              : 'Not set'}
          </b>
        </div>
      </div>

      <div className="meet-detail-actions">
        <button className="btn btn-accent btn-sm" onClick={onAddMeet} type="button">
          <Icon name="plus" size={16} /> Add meet
        </button>
        <button className="btn btn-soft btn-sm" onClick={onEdit} type="button">
          <Icon name="edit" size={15} /> Edit person
        </button>
        <button className="btn btn-danger btn-sm" onClick={onDelete} type="button">
          <Icon name="trash" size={15} /> Delete
        </button>
      </div>

      <div className="section-head" style={{ marginTop: 16 }}>
        <h2 className="accenthead">Meet history</h2>
        <span className="tiny">
          {meets.length} {meets.length === 1 ? 'meet' : 'meets'}
        </span>
      </div>

      {meets.length === 0 ? (
        <p className="tiny" style={{ marginTop: 6 }}>
          No meets yet. Add the first one with the date, topic and photos.
        </p>
      ) : (
        <ol className="meet-timeline">
          {meets.map((meet) => (
            <li className="meet-entry" key={meet.id}>
              <span className="meet-dot" />
              <div className="meet-entry-body">
                <div className="meet-entry-head">
                  <span className="meet-entry-date">{meetWhen(meet)}</span>
                  <span className="meet-entry-actions">
                    <button
                      className="icon-btn"
                      onClick={() => onEditMeet(meet)}
                      aria-label="Edit meet"
                      type="button"
                    >
                      <Icon name="edit" size={16} />
                    </button>
                    <button
                      className="icon-btn"
                      style={{ color: 'var(--danger)' }}
                      onClick={() => onDeleteMeet(meet)}
                      aria-label="Delete meet"
                      type="button"
                    >
                      <Icon name="trash" size={16} />
                    </button>
                  </span>
                </div>
                {meet.topic ? <p className="meet-entry-topic">{meet.topic}</p> : null}
                {meet.notes ? <p className="meet-entry-notes">{meet.notes}</p> : null}
                {meet.images.length ? (
                  <div className="meet-photos">
                    {meet.images.map((image) => (
                      <button
                        key={image.id}
                        className="meet-photo"
                        onClick={() => setViewImage(image)}
                        type="button"
                        aria-label={`Open image ${image.name}`}
                      >
                        <StoredImage fileId={image.fileId} alt={image.name} className="meet-photo-img" fallbackSize={18} />
                      </button>
                    ))}
                  </div>
                ) : null}
              </div>
            </li>
          ))}
        </ol>
      )}

      <Sheet
        open={Boolean(viewImage)}
        title={viewImage?.name || 'Image'}
        onClose={() => setViewImage(null)}
        footer={
          <button className="btn btn-soft btn-block" onClick={() => setViewImage(null)} type="button">
            Close
          </button>
        }
      >
        {viewImage ? (
          <div className="meet-view-image">
            <StoredImage fileId={viewImage.fileId} alt={viewImage.name} className="meet-view-img" />
          </div>
        ) : null}
      </Sheet>
    </section>
  )
}

function PersonEditor({
  person,
  onClose,
  onSave,
}: {
  person: Person
  onClose: () => void
  onSave: (person: Person) => void
}) {
  const { toast } = useStore()
  const existing = Boolean(person.name)
  const [name, setName] = useState(person.name)
  const [bio, setBio] = useState(person.bio)
  const [interestText, setInterestText] = useState(person.interests.join(', '))
  const [followUp, setFollowUp] = useState(person.followUp)
  const [photoFile, setPhotoFile] = useState<File | null>(null)
  const [photoPreview, setPhotoPreview] = useState('')
  const [removePhoto, setRemovePhoto] = useState(false)
  const [busy, setBusy] = useState(false)
  const input = useRef<HTMLInputElement>(null)

  useEffect(() => {
    let url = ''
    let alive = true
    if (photoFile) {
      url = URL.createObjectURL(photoFile)
      setPhotoPreview(url)
    } else if (person.photoId && !removePhoto) {
      void imageUrl(person.photoId).then((cached) => {
        if (!cached || !alive) return
        setPhotoPreview(cached)
      })
    } else {
      setPhotoPreview('')
    }
    return () => {
      alive = false
      if (url) URL.revokeObjectURL(url)
    }
  }, [photoFile, person.photoId, removePhoto])

  const submit = async () => {
    const clean = name.trim()
    if (!clean) {
      toast('Add a name')
      return
    }
    if (busy) return
    setBusy(true)
    try {
      let photoId = removePhoto ? undefined : person.photoId
      let photoMime = removePhoto ? undefined : person.photoMime
      if (photoFile) {
        const id = newId()
        const saved = await compressImage(photoFile)
        await putFile(id, saved, saved.name || 'photo.jpg', saved.type || 'image/jpeg')
        photoId = id
        photoMime = saved.type || 'image/jpeg'
      }
      onSave({
        ...person,
        name: clean,
        bio: bio.trim(),
        interests: parseInterests(interestText),
        followUp,
        photoId,
        photoMime,
      })
    } catch {
      toast('Photo could not be saved')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Sheet
      open
      title={existing ? 'Edit person' : 'Add person'}
      onClose={onClose}
      footer={
        <button className="btn btn-primary btn-block" onClick={() => void submit()} disabled={busy} type="button">
          {busy ? 'Saving…' : existing ? 'Save changes' : 'Save person'}
        </button>
      }
    >
      <div className="meet-photo-edit">
        <span className="meet-avatar meet-avatar-letter" style={{ width: 76, height: 76, fontSize: 30, overflow: 'hidden' }}>
          {photoPreview ? (
            <img src={photoPreview} alt="Person photo" className="meet-avatar-img" />
          ) : (
            (name.trim()[0] ?? '?').toUpperCase()
          )}
        </span>
        <div className="meet-photo-btns">
          <button className="btn btn-soft btn-sm" onClick={() => input.current?.click()} type="button">
            <Icon name="camera" size={15} /> {photoPreview ? 'Change photo' : 'Add photo'}
          </button>
          {photoPreview ? (
            <button
              className="btn btn-soft btn-sm"
              type="button"
              onClick={() => {
                setPhotoFile(null)
                setRemovePhoto(true)
              }}
            >
              Remove
            </button>
          ) : null}
        </div>
        <input
          ref={input}
          type="file"
          accept="image/*"
          hidden
          onChange={(event) => {
            const file = event.target.files?.[0]
            if (file) {
              setPhotoFile(file)
              setRemovePhoto(false)
            }
            if (input.current) input.current.value = ''
          }}
        />
      </div>

      <div className="field">
        <label htmlFor="meet-name">Name</label>
        <input
          id="meet-name"
          className="input"
          placeholder="e.g. Ali"
          value={name}
          onChange={(event) => setName(event.target.value)}
          autoFocus
        />
      </div>

      <div className="field">
        <label htmlFor="meet-bio">Bio</label>
        <textarea
          id="meet-bio"
          className="textarea"
          style={{ minHeight: 84 }}
          placeholder="A line about this person — where you know them from, what they do"
          value={bio}
          onChange={(event) => setBio(event.target.value)}
        />
      </div>

      <div className="field">
        <label htmlFor="meet-interests">Interests</label>
        <input
          id="meet-interests"
          className="input"
          placeholder="cricket, food, business"
          value={interestText}
          onChange={(event) => setInterestText(event.target.value)}
        />
        <p className="tiny">Comma between interests.</p>
      </div>

      <div className="field">
        <label htmlFor="meet-followup">Next follow-up (optional)</label>
        <input
          id="meet-followup"
          type="date"
          className="input"
          value={followUp}
          onChange={(event) => setFollowUp(event.target.value)}
        />
        <p className="tiny">The app marks this person when the day arrives. Leave empty for none.</p>
      </div>
    </Sheet>
  )
}

function MeetEditor({
  ownerName,
  meet,
  existing,
  onClose,
  onSave,
  onDelete,
}: {
  ownerName: string
  meet: MeetEntry
  existing: boolean
  onClose: () => void
  onSave: (meet: MeetEntry) => void
  onDelete: () => void
}) {
  const { toast } = useStore()
  const [date, setDate] = useState(meet.date || todayKey())
  const [time, setTime] = useState(meet.time)
  const [topic, setTopic] = useState(meet.topic)
  const [notes, setNotes] = useState(meet.notes)
  const [keptImages, setKeptImages] = useState<MeetImage[]>(meet.images)
  const [newFiles, setNewFiles] = useState<File[]>([])
  const [previews, setPreviews] = useState<string[]>([])
  const [busy, setBusy] = useState(false)
  const input = useRef<HTMLInputElement>(null)

  useEffect(() => {
    const urls = newFiles.map((file) => URL.createObjectURL(file))
    setPreviews(urls)
    return () => {
      for (const url of urls) URL.revokeObjectURL(url)
    }
  }, [newFiles])

  const submit = async () => {
    if (!date) {
      toast('Pick a date')
      return
    }
    if (!topic.trim() && !notes.trim() && keptImages.length === 0 && newFiles.length === 0) {
      toast('Add a topic, a note or a photo')
      return
    }
    if (busy) return
    setBusy(true)
    try {
      const images: MeetImage[] = [...keptImages]
      for (const original of newFiles) {
        const fileId = newId()
        const file = await compressImage(original)
        await putFile(fileId, file, file.name || 'image.jpg', file.type || 'image/jpeg')
        images.push({
          id: newId(),
          name: file.name || 'Image',
          mime: file.type || 'image/jpeg',
          size: file.size,
          fileId,
        })
      }
      onSave({ ...meet, date, time, topic: topic.trim(), notes: notes.trim(), images })
    } catch {
      toast('Photos could not be saved')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Sheet
      open
      title={`${existing ? 'Edit meet' : 'Add meet'}${ownerName ? ` · ${ownerName}` : ''}`}
      onClose={onClose}
      footer={
        <>
          {existing ? (
            <button className="btn btn-danger btn-sm" onClick={onDelete} type="button" aria-label="Delete meet">
              <Icon name="trash" size={17} />
            </button>
          ) : null}
          <button className="btn btn-primary btn-block" onClick={() => void submit()} disabled={busy} type="button">
            {busy ? 'Saving…' : existing ? 'Save changes' : 'Save meet'}
          </button>
        </>
      }
    >
      <div className="meet-date-quick">
        {[
          { label: 'Today', value: todayKey() },
          { label: 'Yesterday', value: addDays(todayKey(), -1) },
        ].map((option) => (
          <button
            key={option.label}
            className={`chip ${date === option.value ? 'on' : ''}`}
            type="button"
            onClick={() => setDate(option.value)}
          >
            {option.label}
          </button>
        ))}
      </div>
      <div className="form-grid two">
        <div className="field">
          <label htmlFor="meet-date">Date</label>
          <input
            id="meet-date"
            type="date"
            className="input"
            value={date}
            onChange={(event) => setDate(event.target.value)}
          />
        </div>
        <div className="field">
          <label htmlFor="meet-time">Time</label>
          <input
            id="meet-time"
            type="time"
            className="input"
            value={time}
            onChange={(event) => setTime(event.target.value)}
          />
        </div>
      </div>

      <div className="field">
        <label htmlFor="meet-topic">Topic</label>
        <input
          id="meet-topic"
          className="input"
          placeholder="What did you talk about?"
          value={topic}
          onChange={(event) => setTopic(event.target.value)}
        />
      </div>

      <div className="field">
        <label htmlFor="meet-notes">Notes</label>
        <textarea
          id="meet-notes"
          className="textarea"
          style={{ minHeight: 84 }}
          placeholder="Anything to remember — promises, family news, next plan"
          value={notes}
          onChange={(event) => setNotes(event.target.value)}
        />
      </div>

      <div className="field">
        <label>Images</label>
        <div className="meet-photos">
          {keptImages.map((image) => (
            <div className="meet-photo meet-photo-keep" key={image.id}>
              <StoredImage fileId={image.fileId} alt={image.name} className="meet-photo-img" fallbackSize={18} />
              <button
                className="meet-photo-remove"
                type="button"
                aria-label={`Remove ${image.name}`}
                onClick={() => setKeptImages((list) => list.filter((item) => item.id !== image.id))}
              >
                <Icon name="close" size={11} />
              </button>
            </div>
          ))}
          {previews.map((url, index) => (
            <div className="meet-photo meet-photo-keep" key={`${url}-${index}`}>
              <img src={url} alt="New image" className="meet-photo-img" />
              <button
                className="meet-photo-remove"
                type="button"
                aria-label="Remove new image"
                onClick={() => setNewFiles((list) => list.filter((_, item) => item !== index))}
              >
                <Icon name="close" size={11} />
              </button>
            </div>
          ))}
          <button
            className="meet-photo meet-photo-add"
            type="button"
            onClick={() => input.current?.click()}
            aria-label="Add images"
          >
            <Icon name="plus" size={18} />
            <span className="tiny">Add</span>
          </button>
        </div>
        <input
          ref={input}
          type="file"
          accept="image/*"
          multiple
          hidden
          onChange={(event) => {
            const files = event.target.files ? Array.from(event.target.files) : []
            if (files.length) setNewFiles((list) => [...list, ...files])
            if (input.current) input.current.value = ''
          }}
        />
        <p className="tiny">Photos stay on this device. They are saved in your backup too.</p>
      </div>
    </Sheet>
  )
}
