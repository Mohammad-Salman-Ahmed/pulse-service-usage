# Pulse — morning service review

[Open the interactive demo](https://mohammad-salman-ahmed.github.io/pulse-service-usage/) · [Java source](src/main/java/com/pulse) · [JUnit tests](src/test/java/com/pulse/UsageTest.java)

GitHub Pages serves a snapshot exported from the Spring Boot API. The build runs the tests, starts the packaged app and saves its response for the demo. Run locally to query the API directly.

## Run locally

Run from the project root with JDK 17 and Maven 3.9 installed.

    mvn spring-boot:run

Open http://localhost:8080 and select a service or search by region. Reset restores
October 1–30, 2026. The first run downloads dependencies from Maven Central.
No database, Node.js or API keys are needed.

Run the JUnit tests with `mvn test`. To run a packaged build, use
`mvn package` followed by `java -jar target/pulse-1.0.0.jar`.

## First decision

Inspect **search** first. Its traffic-weighted failure rate went from 0.84% on
October 17–23 to 2.70% on October 24–30. Select search and focus the bars
to inspect individual days. This is a triage signal, not a diagnosis.

## How it works

Spring Boot serves index.html and the API on the same port. Maven copies the
dashboard and JSON file from the project root into the application jar.
UsageService loads service-usage.json once with Jackson, checks readings and
keeps an immutable snapshot. UsageController validates the date range and
asks the service for matching rows. UsageTest covers filtering, bad dates,
missing costs, duplicate records and totals. GET /api/usage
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

I asked Codex to replace the initial Node.js backend with Java 17 and Spring
Boot because Java is the stack I know. Codex wrote the implementation,
tests and documentation and ran the checks. The browser still uses plain
JavaScript for the chart and the interactive filters.
