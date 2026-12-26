import { useEffect, useRef, useState } from 'react'
import './App.css'

const money = n => '₹' + Number(n).toLocaleString('en-IN')
const label = { PENDING: 'Pending', APPROVED: 'Approved', BLOCKED: 'Blocked', AWAITING_APPROVAL: 'Needs manager' }
const steps = ['Your request', 'AI agent', 'DMN gate', 'Audited result']

export default function App() {
  const [claims, setClaims] = useState([])
  const [logs, setLogs] = useState([])
  const [chat, setChat] = useState([{ who: 'ai', text: 'Tell me which claim to approve. Every action passes through the rule gate first.' }])
  const [msg, setMsg] = useState('')
  const [busy, setBusy] = useState(false)
  const [form, setForm] = useState({ customerId: '', amount: '' })
  const [error, setError] = useState('')
  const end = useRef(null)

  const load = async () => {
    try {
      const [c, l] = await Promise.all([fetch('/claims'), fetch('/audit')])
      if (!c.ok || !l.ok) throw new Error()
      setClaims(await c.json())
      setLogs(await l.json())
      setError('')
    } catch {
      setError('Cannot reach the backend. Start the Spring Boot app, then refresh.')
    }
  }
  useEffect(() => { load() }, [])
  useEffect(() => { end.current?.scrollIntoView({ block: 'nearest' }) }, [chat, busy])

  const say = (who, text) => setChat(c => [...c, { who, text }])

  const send = async (text = msg) => {
    if (!text.trim() || busy) return
    say('me', text)
    setMsg('')
    setBusy(true)
    try {
      const res = await fetch('/chat', { method: 'POST', headers: { 'Content-Type': 'text/plain' }, body: text })
      say('ai', res.ok ? await res.text() : `The request failed (${res.status}). Check the backend console.`)
    } catch {
      say('ai', 'I could not reach the backend.')
    }
    setBusy(false)
    load()
  }

  const review = async (id, action) => {
    await fetch(`/claims/${id}/${action}`, { method: 'POST' })
    load()
  }

  const addClaim = async e => {
    e.preventDefault()
    if (!form.customerId || !form.amount) return
    await fetch('/claims', { method: 'POST', body: new URLSearchParams(form) })
    setForm({ customerId: '', amount: '' })
    load()
  }

  const count = s => claims.filter(c => c.status === s).length
  const next = claims.find(c => c.status === 'PENDING')

  return (
    <>
      <div className="columns" aria-hidden="true">
        {Array.from({ length: 16 }, (_, i) => (
          <i key={i} style={{ height: `${30 + Math.abs(i - 7.5) * 8}%`, animationDelay: `${i * -0.6}s` }} />
        ))}
      </div>
      <main>
        <header>
          <b>AgentGate</b>
          <h1>AI proposes. Your rules decide.</h1>
          <p>{count('APPROVED')} approved, {count('AWAITING_APPROVAL')} waiting for a manager, {count('BLOCKED')} blocked</p>
        </header>

        <ol className={busy ? 'flow live' : 'flow'}>
          {steps.map((s, i) => <li key={s} style={{ animationDelay: `${i * 0.4}s` }}>{s}</li>)}
        </ol>
        {error && <p className="error">{error}</p>}

        <div className="grid">
          <section className="panel chat">
            <h2>Claims agent</h2>
            <div className="messages" aria-live="polite">
              {chat.map((m, i) => <p key={i} className={m.who}>{m.text}</p>)}
              {busy && <p className="ai typing">Agent is working<span>...</span></p>}
              <div ref={end} />
            </div>
            {next && <button className="chip" disabled={busy} onClick={() => send(`Please approve claim ${next.id}`)}>Approve claim {next.id}</button>}
            <div className="row">
              <input aria-label="Message" value={msg} placeholder="Ask the agent" onChange={e => setMsg(e.target.value)} onKeyDown={e => e.key === 'Enter' && send()} />
              <button disabled={busy} onClick={() => send()}>Send</button>
            </div>
          </section>

          <section className="panel">
            <h2>Claims</h2>
            <form className="row" onSubmit={addClaim}>
              <input aria-label="Customer" placeholder="Customer (C4)" value={form.customerId} onChange={e => setForm({ ...form, customerId: e.target.value })} />
              <input aria-label="Amount" type="number" min="1" placeholder="Amount" value={form.amount} onChange={e => setForm({ ...form, amount: e.target.value })} />
              <button>Add claim</button>
            </form>
            <ul>
              {claims.map(c => (
                <li key={c.id}>
                  <span>Claim {c.id}, {c.customerId}</span>
                  <strong>{money(c.amount)}</strong>
                  <em className={c.status}>{label[c.status] ?? c.status}</em>
                  {c.status === 'AWAITING_APPROVAL' && (
                    <div className="row">
                      <button onClick={() => review(c.id, 'approve')}>Approve</button>
                      <button className="ghost" onClick={() => review(c.id, 'reject')}>Reject</button>
                    </div>
                  )}
                </li>
              ))}
            </ul>
          </section>
        </div>

        <section className="panel">
          <h2>Audit trail</h2>
          <ul>
            {[...logs].reverse().map(l => (
              <li key={l.id}>
                <span>Claim {l.claimId}</span>
                <span className="muted">{l.reason}</span>
                <em className={l.decision}>{l.decision}</em>
              </li>
            ))}
          </ul>
        </section>
      </main>
    </>
  )
}