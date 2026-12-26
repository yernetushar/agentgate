import { useEffect, useState } from 'react'

const call = async (url, options) => {
  const res = await fetch(url, options)
  const data = await res.json().catch(() => ({}))
  if (!res.ok) throw new Error(data.message || `Request failed (${res.status})`)
  return data
}
const formula = spec => spec.rules.map(r => {
  const when = r.when.map((c, i) => (c === '-' ? null : `${spec.inputs[i]} ${c}`)).filter(Boolean).join(' and ')
  return (when ? `When ${when}: ` : spec.rules.length > 1 ? 'Otherwise: ' : '') + r.then.join(', ')
})

export default function RuleStudio({ role }) {
  const [rules, setRules] = useState([])
  const [fields, setFields] = useState([])
  const [values, setValues] = useState({})
  const [outputs, setOutputs] = useState({})
  const [filter, setFilter] = useState('')
  const [open, setOpen] = useState(false)
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const [chat, setChat] = useState([{ who: 'bot', text: 'Tell me the rule you need, for example "EMI nikalo" or "DPD bucket". Type "fields" to see what I can use.' }])

  const [expected, setExpected] = useState({})
  const [pending, setPending] = useState('')

  const load = () => call('/rules').then(setRules).catch(e => say('bot', e.message))
  useEffect(() => { call('/catalog').then(setFields).catch(() => {}); load() }, [])
  const say = (who, message) => setChat(c => [...c, { who, text: message }])
  const sample = name => fields.find(f => f.name === name)?.sample ?? ''
  const valueOf = (id, name) => values[`${id}.${name}`] ?? sample(name)

  const test = async (rule, spec) => {
    try {
      const body = Object.fromEntries(spec.inputs.map(n => [n, Number(valueOf(rule.id, n))]))
      const { output, passed } = await call(`/rules/${rule.id}/test`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ values: body, expected: expected[rule.id] ?? '' }) })
      const shown = typeof output === 'object' ? Object.entries(output).map(([k, v]) => `${k}: ${v}`).join(', ') : String(output)
      setOutputs(o => ({ ...o, [rule.id]: shown + (passed === undefined ? '' : passed ? '  PASS' : '  FAIL') }))
      load()
    } catch (e) { setOutputs(o => ({ ...o, [rule.id]: e.message })) }
  }

  const act = async (url, method) => {
    try { await call(url, { method }) } catch (e) { setOpen(true); say('bot', e.message) }
    load()
  }

  const send = async e => {
    e.preventDefault()
    const request = text.trim()
    if (!request || busy) return
    setText('')
    say('me', request)
    if (/^(fields|entities)\??$/i.test(request)) {
      return say('bot', ['LOS', 'LMS', 'COLL'].map(m => `${m}: ${fields.filter(f => f.module === m).map(f => f.name).join(', ')}`).join('\n'))
    }
    setBusy(true)
    try {
      const rule = await call('/rules/draft', { method: 'POST', headers: { 'Content-Type': 'text/plain' }, body: pending ? `${pending}. ${request}`.slice(-300) : request })
      setPending('')
      say('bot', `Added "${rule.name}" to the grid as a draft. ${rule.explanation}`)
      load()
    } catch (err) {
      say('bot', err.message)
      setPending(err.message.endsWith('?') ? request : '')
    }
    setBusy(false)
  }

  const shown = rules.filter(r => r.name.toLowerCase().includes(filter.toLowerCase()))

  return (
    <>
      <header>
        <div><h1>Rule Engine</h1></div>
        <input aria-label="Search rules" placeholder="Search rules" value={filter} onChange={e => setFilter(e.target.value)} />
        <button className="ghost" onClick={() => { sessionStorage.clear(); location.reload() }}>Sign out</button>
      </header>

      <div className="card grid">
        <table>
          <thead><tr><th>Rule name</th><th>Formula</th><th>Field values</th><th>Output</th><th>Actions</th></tr></thead>
          <tbody>
            {shown.map(rule => {
              const spec = JSON.parse(rule.specJson)
              return (
                <tr key={rule.id}>
                  <td><b>{rule.name}</b><span className={`tag ${rule.status}`}>{rule.status}</span></td>
                  <td>
                    {formula(spec).map((line, i) => <code key={i}>{line}</code>)}
                    <small>{rule.explanation}</small>
                    <details><summary>DMN XML</summary><pre>{rule.dmnXml}</pre></details>
                  </td>
                  <td>
                    {spec.inputs.map(n => (
                      <label key={n}>{n}
                        <input type="number" value={valueOf(rule.id, n)} onChange={e => setValues(v => ({ ...v, [`${rule.id}.${n}`]: e.target.value }))} />
                      </label>
                    ))}
                  </td>
                  <td><strong>{outputs[rule.id] ?? '-'}</strong><small>{spec.outputs.join(', ')}</small>
                    <input aria-label="Expected value" placeholder="Expected value" value={expected[rule.id] ?? ''} onChange={e => setExpected(x => ({ ...x, [rule.id]: e.target.value }))} /></td>
                  <td className="actions">
                    <button onClick={() => test(rule, spec)}>Test</button>
                    {rule.status === 'DRAFT' && role === 'MANAGER' && rule.tested && <button className="ghost" onClick={() => act(`/rules/${rule.id}/activate`, 'POST')}>Activate</button>}
                    {rule.status === 'DRAFT' && <button className="ghost" onClick={() => act(`/rules/${rule.id}`, 'DELETE')}>Delete</button>}
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
        {!shown.length && <p className="empty">No rules yet. Open the assistant and ask for one.</p>}
      </div>

      {open && (
        <div className="card bot">
          <h2>Rule assistant</h2>
          <div className="messages" aria-live="polite">
            {chat.map((m, i) => <p key={i} className={m.who}>{m.text}</p>)}
            {busy && <Thinking />}
          </div>
          <form onSubmit={send}>
            <input aria-label="Message" autoFocus value={text} maxLength={300} placeholder="Describe a rule" onChange={e => setText(e.target.value)} />
            <button disabled={busy}>Send</button>
          </form>
        </div>
      )}
      <button className="fab" aria-label={open ? 'Close assistant' : 'Open assistant'} onClick={() => setOpen(!open)}>{open ? '\u00d7' : 'AI'}</button>
    </>
  )
}

function Thinking() {
  const [seconds, setSeconds] = useState(0)
  useEffect(() => {
    const timer = setInterval(() => setSeconds(s => s + 1), 1000)
    return () => clearInterval(timer)
  }, [])
  const step = seconds < 20 ? 'Understanding your request' : seconds < 60 ? 'Building the decision table' : 'Still working, this machine is slow'
  return (
    <p className="bot thinking" role="status">
      <span className="dots" aria-hidden="true"><i /><i /><i /></span>
      {step} <small aria-hidden="true">{seconds}s</small>
    </p>
  )
}
