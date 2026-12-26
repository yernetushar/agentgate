import { useState } from 'react'

export default function NewClaim({ onDone }) {
  const [customerId, setCustomerId] = useState('')
  const [amount, setAmount] = useState('')

  const add = async () => {
    if (!customerId || !amount) return
    await fetch('/claims', { method: 'POST', body: new URLSearchParams({ customerId, amount }) })
    setAmount('')
    onDone()
  }

  return (
    <p>
      <input placeholder="Customer (C4)" value={customerId} onChange={e => setCustomerId(e.target.value)} />
      <input type="number" placeholder="Amount" value={amount} onChange={e => setAmount(e.target.value)} />
      <button onClick={add}>Add claim</button>
    </p>
  )
}
