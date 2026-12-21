# Pulse — morning service review

Requires Node.js 20+ and a modern browser. No install, database or API keys.

    node server.mjs

Open http://127.0.0.1:3000 and use Reset to restore October 1–30, 2026.
Run tests with `node --test test.mjs`. The server binds to loopback by default.

## First decision

Inspect **search** first. Its traffic-weighted failure rate went from 0.84% on
October 17–23 to 2.70% on October 24–30. Select search and focus the bars
to inspect individual days. This is a triage signal, not a diagnosis.

## How it works

The server reads the supplied service-usage.json snapshot once. GET /api/usage
returns cleaned rows and full-snapshot notes. Optional query parameters include
service, from and to, e.g. `/api/usage?service=search&from=2026-10-17&to=2026-10-23`.
The page fetches once and filters locally because the dataset is small.
Search matches service or region. Dates include both endpoints.

- Error rate = total errors / total requests. Comparing equal-length windows
  (up to seven days each), flag the biggest increase of at least 0.10 percentage
  points, using unrounded rates. Skip services missing a comparison day.
- Peak latency is the largest reported daily p95, not a combined percentile.
  Two unavailable values stay missing. Negative spend may be a credit or an
  error, so exclude it from known spend but retain the traffic.
- Use date, normalized service and region as a key. Drop the October 12
  duplicate. On October 19 keep the canonical payments-api row and quarantine
  the conflicting Payments-API row. Web-gateway has a gap that day, but there
  is no proof the conflicting row belongs there. No readings are invented.
- 241 source records become 239 readings, 44,229,319 requests and $16,713.25
  known spend. The expandable quality log covers the full snapshot.

## Scope

This is an offline snapshot viewer. With more time, add a reconciliation view
so an operator can compare conflicting rows with their upstream records.

Codex generated the implementation, tests and documentation from the exercise
brief and supplied JSON. No external dependencies or credentials are required.
