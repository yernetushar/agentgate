import { useState } from 'react'
import App from './App.jsx'

const raw = window.fetch.bind(window)

export default function Login() {
  const [name, setName] = useState('')
  const [password, setPassword] = useState('')
  const [role, setRole] = useState(null)
  const [error, setError] = useState('')

  const signIn = async e => {
    e.preventDefault()
    const Authorization = 'Basic ' + btoa(`${name}:${password}`)
    const res = await raw('/me', { headers: { Authorization } })
    if (!res.ok) return setError(res.status === 401 ? 'Wrong username or password.' : 'Backend is not reachable.')
    // Credentials stay in memory only; a refresh signs you out
    window.fetch = (url, options = {}) =>
      raw(url, { ...options, headers: { ...options.headers, Authorization } })
    setRole(await res.text())
  }

  if (role) return <div className={`role-${role}`}><style>{'.role-USER li .row{display:none}'}</style><App /></div>

  return (
    <main>
      <form className="panel" onSubmit={signIn} style={{ maxWidth: 360, margin: '15vh auto', display: 'grid', gap: 12 }}>
        <h2>Sign in to AgentGate</h2>
        <input aria-label="Username" placeholder="Username" value={name} onChange={e => setName(e.target.value)} />
        <input aria-label="Password" type="password" placeholder="Password" value={password} onChange={e => setPassword(e.target.value)} />
        <button>Sign in</button>
        {error && <p className="error">{error}</p>}
      </form>
    </main>
  )
}
