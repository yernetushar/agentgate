# AgentGate

**AI proposes. Your rules decide.** A rule gate between an AI agent and business actions, shown on insurance claims with sample data.

```mermaid
flowchart LR
  U[User] --> A[AI agent: Ollama] --> G[Gate: Drools DMN]
  A --> R[(Policy RAG: pgvector)]
  G --> D[(Claims and audit: PostgreSQL)]
  M[Manager] --> D
```

## Features
- Deterministic decisions with a reason and audit trail
- Manager approval with maker-checker
- Policy answers with section citations
- Role based login, prompt filtering, rate limit
- Docker Compose, Prometheus, Grafana, GitHub Actions, local AI code review

## Run
1. Install Docker Desktop and Ollama, then `ollama pull qwen3.5:4b` and `ollama pull nomic-embed-text`
2. Copy `.env.example` to `.env` and set your own passwords
3. `docker compose up -d --build`
4. Open http://localhost:3000 (users: `clerk`, `manager`)

## Known limits
Two built-in users, no HTTPS, keyword based prompt filter. Not production ready.
