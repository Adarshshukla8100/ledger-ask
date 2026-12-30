# LedgerAsk

Ask questions about your bank transactions in plain English.

> How much did I spend on food last month?
> Show payments above ₹5,000 to Amazon

Claude works out which Java method to call. Java does the lookup and the arithmetic, and the page shows each
lookup next to the answer so the figures can be checked.

The page also has a monthly spending chart, your recent questions, and a transaction list you can filter by date, category or merchant and download as CSV.

![LedgerAsk answering questions in demo mode, next to a spending chart and transaction list](docs/screenshot.png)

All customers and transactions in this project are made up.

## Run it

You need Java 25. No API key is needed for demo mode, which uses simple keyword matching instead of AI.

    ./mvnw spring-boot:run

Open http://localhost:8090 and log in with a demo customer: `asha` / `asha-demo` or `ravi` / `ravi-demo`.

For real AI answers, set `ANTHROPIC_API_KEY` and use the `claude` profile (each question costs a little):

    ./mvnw spring-boot:run -Dspring-boot.run.profiles=claude

`LEDGERASK_MODEL` changes the model. The default is `claude-opus-5-6`.

## How it works

    question -> AskController -> AskService -> Assistant (Claude or demo)
                                    |               |
                                 AuditLog      LedgerTools -> LedgerService -> database

- **The AI can't choose the customer.** `LedgerTools` is created per question and tied to the logged-in user. It
  has no customer parameter, so no wording of a question can reach someone else's data.
- **Read-only.** The AI has three lookups: balances, total spent and find transactions. None changes data.
- **Exact money.** Amounts are `BigDecimal`, and totals are added up by the database, not by the AI.
- **Audit log.** Every question is saved with the lookups it ran and whether it was answered. See `/api/audit`.
- **Incomplete replies are rejected.** If Claude stops early, the customer gets an error, not half an answer.

## Use it from another AI app (MCP)

LedgerAsk is also a [Model Context Protocol](https://modelcontextprotocol.io) server, so an AI app such as Claude Code
can call the same three read-only lookups. LedgerAsk needs no API key for this, because the other app brings the AI.

With LedgerAsk running, in Git Bash, macOS or Linux (this uses the demo customer `asha`):

    claude mcp add --transport http ledger-ask http://localhost:8090/mcp \
      --header "Authorization: Basic $(printf 'asha:asha-demo' | base64)"

Then ask Claude Code: *Using ledger-ask, how much did I spend on food last month?*

Every request needs the customer's login, no tool accepts a customer name, and each call is in the audit log. A
username and password is fine for a demo on one computer. A public server should use HTTPS and OAuth 2 instead.

## API

Browse and try every endpoint at http://localhost:8090/swagger-ui/index.html after logging in.

Except for the health check, all endpoints need a login and only return the logged-in customer's data.

| Endpoint | What it does |
|---|---|
| `POST /api/ask` | Answers `{"question": "..."}` |
| `GET /api/accounts` | Balances |
| `GET /api/transactions` | Filters: `from`, `to`, `category`, `direction`, `merchant`, `minAmount` |
| `GET /api/spending` | Spending per category for one `month`, such as `2026-11`. The default is last month |
| `GET /api/me` | The logged-in username |
| `GET /api/audit` | The customer's last 20 questions |
| `POST /mcp` | MCP server for AI apps |
| `GET /actuator/health` | `UP` or `DOWN`. Logged-in users also see details, such as the database |

## Tests

    ./mvnw test

The Claude tests run the real Spring AI client against a local stand-in server, so they need no key and cost nothing.
They check the tool-calling round trip, not the quality of Claude's answers.

## Limits

- The database is in memory, so data resets on restart.
- There is no limit on how many questions a customer can ask, so don't put the `claude` profile on the internet as is.
- In `claude` mode, the question and the lookup results are sent to Anthropic's API.

## Tech

Java 25, Spring Boot, Spring AI, MCP, OpenAPI (Swagger), Actuator, Spring Security, Spring Data JPA, Flyway, H2, JUnit, GitHub Actions
