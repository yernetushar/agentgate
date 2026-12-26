import { useState } from 'react'
import RuleStudio from './RuleStudio.jsx'
import './RuleStudio.css'

const raw = window.fetch.bind(window)
const useAuth = Authorization => {
  window.fetch = (url, options = {}) =>
    raw(url, { ...options, headers: { ...options.headers, Authorization } })
}
if (sessionStorage.getItem('auth')) useAuth(sessionStorage.getItem('auth'))

export default function Login() {
  const [name, setName] = useState('')
  const [password, setPassword] = useState('')
  const [role, setRole] = useState(sessionStorage.getItem('role'))
  const [error, setError] = useState('')

  const signIn = async e => {
    e.preventDefault()
    const auth = 'Basic ' + btoa(`${name}:${password}`)
    const res = await raw('/me', { headers: { Authorization: auth } })
    if (!res.ok) return setError(res.status === 401 ? 'Wrong username or password.' : 'Backend is not reachable.')
    const newRole = await res.text()
    sessionStorage.setItem('auth', auth)
    sessionStorage.setItem('role', newRole)
    useAuth(auth)
    setRole(newRole)
  }

  if (role) return <RuleStudio role={role} />

  return (
    <form className="card login" onSubmit={signIn}>
      <h2>Lending Rule Engine</h2>
      <input aria-label="Username" placeholder="Username" value={name} onChange={e => setName(e.target.value)} />
      <input aria-label="Password" type="password" placeholder="Password" value={password} onChange={e => setPassword(e.target.value)} />
      <button>Sign in</button>
      {error && <p className="bad">{error}</p>}
    </form>
  )
}
