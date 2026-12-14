<p align="center">
  <img src="docs/assets/banner.svg" alt="Garbigo AI, the assistant in every role's menu" width="100%"/>
</p>

<p align="center">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-0C7A5B?style=for-the-badge&logo=openjdk&logoColor=white"/>
  <img alt="Spring Boot 4.2" src="https://img.shields.io/badge/Spring_Boot-4.2-0C7A5B?style=for-the-badge&logo=springboot&logoColor=white"/>
  <img alt="MongoDB" src="https://img.shields.io/badge/MongoDB-own_database-0A3B30?style=for-the-badge&logo=mongodb&logoColor=white"/>
  <img alt="JWT" src="https://img.shields.io/badge/Auth-JWT_HS256-0A3B30?style=for-the-badge&logo=jsonwebtokens&logoColor=white"/>
  <img alt="Postman" src="https://img.shields.io/badge/Postman-collection_included-C98410?style=for-the-badge&logo=postman&logoColor=white"/>
</p>

<p align="center">
  <img alt="146 abilities" src="https://img.shields.io/badge/abilities-146-0C7A5B?style=flat-square"/>
  <img alt="6 roles" src="https://img.shields.io/badge/roles-6-0C7A5B?style=flat-square"/>
  <img alt="Port 8085" src="https://img.shields.io/badge/port-8085-1B8FA6?style=flat-square"/>
  <img alt="Anthropic" src="https://img.shields.io/badge/model-Anthropic-191919?style=flat-square&logo=anthropic&logoColor=white"/>
  <img alt="OpenAI compatible" src="https://img.shields.io/badge/or-any_OpenAI_compatible-412991?style=flat-square&logo=openai&logoColor=white"/>
  <img alt="Docker" src="https://img.shields.io/badge/Docker-ready-2496ED?style=flat-square&logo=docker&logoColor=white"/>
  <img alt="Stateless" src="https://img.shields.io/badge/sessions-stateless-566D62?style=flat-square"/>
</p>

<p align="center">
  <b>Ask in plain words. Garbigo AI does it with your own sign in, and asks before it changes anything.</b>
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> |
  <a href="#try-it-with-curl">curl</a> |
  <a href="#the-test-console">Console</a> |
  <a href="#postman">Postman</a> |
  <a href="#how-it-works">How it works</a> |
  <a href="#security">Security</a> |
  <a href="#api-reference">API</a> |
  <a href="#configuration">Configuration</a> |
  <a href="#deploy">Deploy</a> |
  <a href="docs/TOOLS.md">All 146 abilities</a>
</p>

## Contents

1. [What it is](#what-it-is)
2. [Quick start](#quick-start)
3. [Try it with curl](#try-it-with-curl)
4. [The test console](#the-test-console)
5. [Postman](#postman)
6. [How it works](#how-it-works)
7. [Documents, email and settings](#documents-email-and-settings)
8. [Security](#security)
9. [Roles and abilities](#roles-and-abilities)
10. [API reference](#api-reference)
11. [Configuration](#configuration)
12. [Deploy](#deploy)
13. [Project layout](#project-layout)
14. [Adding a tool](#adding-a-tool)
15. [Troubleshooting](#troubleshooting)
16. [Questions people ask](#questions-people-ask)
17. [Words used in this project](#words-used-in-this-project)
18. [Known limits](#known-limits)

## What it is

Garbigo AI is the assistant built into the Garbigo app. **Every role has it in the menu**, and it can do what that person
can do in the app: book and manage pickups and septic services, pay and send money, run jobs, chat, review
applications, work complaints, read finance and system reports, and more.

It does this by calling the same Garbigo services the app calls, **using the person's own token**. The assistant holds
no service key, so it can never do more than the person could do by hand.

<p align="center">
  <img src="docs/assets/chat-preview.svg" alt="A short chat: a client asks for a pickup, checks the card, confirms, and it is booked" width="460"/>
</p>

> The picture above is an example of a real flow. The assistant looks things up on its own, but **a change only runs
> after the person presses Confirm** on a card written from the exact saved action.

### At a glance

| Feature | What it means |
| --- | --- |
| **One assistant for every role** | Client, Collector, Administrator, Operations, Finance and Support each get their own tool list. |
| **146 fixed abilities, plus 6 built in tools** | A declarative catalog. The model cannot invent a URL, a header or a service. |
| **Documents in any format** | Reports, letters and tables as PDF, Word, Excel, CSV, HTML, Markdown, text, JSON, PNG, JPG or SVG, downloaded from the chat, in a design the person picks or describes. |
| **Email with attachments** | Styled HTML email, sent with the same mail account auth-service uses, only after the person confirms. |
| **Settings for everyone** | Personal settings for each person and detailed administrator settings that apply without a restart. |
| **Asks before it changes anything** | Saved server side, shown as a card, run once, as saved. |
| **Extra step for money** | A tick that says "I understand this moves money", on top of Confirm. |
| **A full audit trail** | Every chat, tool use, confirmation, refusal and flagged injection, with secrets removed. |
| **Bring your own model** | Anthropic by default, or any OpenAI compatible endpoint, including a local Ollama. |
| **A test console and a Postman collection** | Try every role in a browser or in Postman before the app is involved. |
| **Deploy files for six platforms** | Coolify, Docker Compose, Render, Heroku, Fly.io and Railway, plus a stack for the whole platform. |

## Quick start

**You need** Java 21 and a MongoDB. Maven is shipped as the wrapper, so nothing else is installed.

```bash
cp .env.example .env
```

Open `.env` and set at least these two:

| Variable | Value |
| --- | --- |
| `JWT_SECRET` | The **same** Base64 secret that `garbigo_auth-service` signs with |
| `AI_API_KEY` | Your model provider key (`ANTHROPIC_API_KEY` is accepted too) |

```bash
./mvnw spring-boot:run
```

Then check it is alive:

```bash
curl http://localhost:8085/health
```

```json
{"status":"UP","service":"garbigo-ai-service"}
```

When the log shows `Garbigo AI loaded 152 tools`, open **<http://localhost:8085/console>**.

The assistant calls the auth, collection, messenger and wallet services, so start the ones you want to try. Without
the others running, questions that need them answer that the service could not be reached.

> After moving to the MVC packages, run `./mvnw clean spring-boot:run` once so no stale classes are left in `target/`.

## Try it with curl

The whole conversation below uses only `curl` and `jq`. It signs in, asks a question, prepares a change and confirms it.

```bash
AUTH=http://localhost:8080
AI=http://localhost:8085
```

Sign in with auth-service and keep the token:

```bash
TOKEN=$(curl -s -X POST "$AUTH/auth/signin" \
  -H 'Content-Type: application/json' \
  -d '{"email":"you@example.com","password":"your-password"}' | jq -r .token)
```

Ask what you may do, then ask a question:

```bash
curl -s "$AI/ai/status" -H "Authorization: Bearer $TOKEN" | jq
```

```bash
curl -s -X POST "$AI/ai/chat" \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -H 'X-Client-Timezone: Africa/Nairobi' \
  -d '{"message":"What is my wallet balance?"}' | jq
```

Ask for a change. The reply carries a `pending` card and nothing has happened yet:

```bash
REPLY=$(curl -s -X POST "$AI/ai/chat" \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -H 'X-Client-Timezone: Africa/Nairobi' \
  -d '{"message":"Book a general waste pickup tomorrow morning at my saved place"}')
echo "$REPLY" | jq '.reply, .pending'
```

Confirm it. For a money action, send `"acknowledged": true`; the server refuses it otherwise.

```bash
ACTION=$(echo "$REPLY" | jq -r .pending.id)
curl -s -X POST "$AI/ai/actions/$ACTION/confirm" \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"acknowledged":false}' | jq
```

## The test console

A small web page served by the service itself at **`/console`**. It stands in for the Flutter app, so you can try the
assistant as any role before the app is involved.

| Area | What it does |
| --- | --- |
| **Connection** | Type the AI URL and auth URL, then sign in with email and password (it calls `POST /auth/signin`), or paste a token. The token lives in `sessionStorage` and is gone when the tab closes. |
| **Chat** | Rich text, step chips ("Looked up your wallet"), screens the app would open, a typing indicator, and a retry button on errors. |
| **Confirmation card** | The saved details, a countdown, a tick box for money (Confirm stays off until it is ticked), and **Confirm** or **Not now**. |
| **History** | Open, delete, or delete all of your chats. |
| **Abilities** | Everything your role may ask for, with a filter and the risk of each one. |
| **Calls** | Every request the page made, expandable, with passwords and tokens hidden. Good for learning the API. |
| **Audit** | Administrators only. The recent audit trail. |
| **Theme** | Light and dark, and a narrow layout for phones. |

It sends no data anywhere except the two URLs you give it, and the service's own security headers allow only those.
By default the page may reach `localhost` addresses. For another auth address:

```bash
AI_CONSOLE_CONNECT_SRC="http://localhost:* http://127.0.0.1:* https://auth.example.com"
```

> **Production:** set `AI_CONSOLE_ENABLED=false`. `/console` then answers 404.

## Postman

Two files in [`postman/`](postman):

| File | Purpose |
| --- | --- |
| `Garbigo-AI.postman_collection.json` | Every route, with tests and scripts that save the token, chat id and action id for you |
| `Garbigo-local.postman_environment.json` | `baseUrl` 8085, `authUrl` 8080, and a place for your email and password |

1. In Postman choose **Import** and drop in both files, then pick the **Garbigo local** environment.
2. Fill in `email` and `password` in the environment.
3. Run **1 Health and sign in / Sign in**. It stores `token` and `role`, and every other request uses it as a Bearer token.
4. Work through the folders in order, or use the **Collection Runner**.

| Folder | What is in it |
| --- | --- |
| **1 Health and sign in** | `/health` and the auth-service sign in |
| **2 Assistant** | Status, abilities, a plain question, a change that needs a yes, a payment that needs a yes and a tick, confirm, cancel |
| **3 Chats** | List, open, delete one, delete all |
| **4 Administrators** | Activity summary and the audit trail |
| **5 Try it as each role** | Ready made questions for Client, Collector, and Admin and staff |

A confirm request saves `actionId` from the chat reply, and `needsTick` tells you whether it is a money action. The
payment request is only a request: **nothing moves until you run the confirm request with `acknowledged: true`.**

## How it works

<p align="center">
  <img src="docs/assets/architecture.svg" alt="Apps call Garbigo AI, which asks the model and calls the other Garbigo services with the person's own token" width="100%"/>
</p>

The app, the console and Postman all call the same routes. The service checks who is asking, asks the model what to do,
and calls the other Garbigo services with the **same token it was given**. Chats, waiting changes and the audit trail
live in the service's own MongoDB database. No wallet, user or pickup data is copied there.

### One message, step by step

<p align="center">
  <img src="docs/assets/agent-loop.svg" alt="The agent loop: gate, model, tool choice, read tools run at once, changes wait for a confirmation card" width="100%"/>
</p>

1. **You write** a message.
2. **Safety gate.** Length and rate limits are checked. A new message closes any older card still waiting, so nothing runs later by surprise.
3. **Ask the model** with your chat so far, your role and *only* the tools your role may use.
4. **Which tool?** The model picks tools, or none.
5. **Reads run at once, side by side,** with your token, and the result goes back to the model. **Changes stop here:** the exact arguments are saved, and a card is shown.
6. **You press Confirm.** The saved action runs once, as saved.
7. **Reply** in plain words, plus the screens the app can open.

### A payment from start to finish

```mermaid
sequenceDiagram
    autonumber
    actor P as Person
    participant A as Garbigo AI
    participant M as Model
    participant W as Wallet service
    P->>A: "Send $5 to jane@example.com"
    A->>M: message + tools for my role
    M-->>A: use transfer_money(...)
    A->>A: validate, save as PENDING
    A-->>P: confirmation card (money)
    P->>A: Confirm + tick "this moves money"
    A->>A: PENDING to EXECUTING (once)
    A->>W: transfer, with the person's own token
    W-->>A: done
    A->>A: audit entry
    A-->>P: "Sent."
```

### Life of a waiting change

<p align="center">
  <img src="docs/assets/actions.svg" alt="A change is PENDING, then EXECUTING once, then DONE or FAILED. It can also be CANCELLED or EXPIRED." width="100%"/>
</p>

| Situation | Answer |
| --- | --- |
| Confirm twice, or from two tabs | The second one gets **409**, it never runs twice |
| Confirm after 5 minutes | **410**, "ask me again and I will prepare it afresh" |
| Someone else's action id | **404**, as if it did not exist |
| Money without the tick | **400**, nothing runs and the card stays |
| Another message while a card waits | The old card is cancelled |
| The model fails after a change ran | The result is still reported. The change is never lost |

### What is stored, and for how long

| Data | Where | Kept |
| --- | --- | --- |
| Chats and their messages | This service's MongoDB | 90 days after the last message, or until the person deletes them |
| Waiting changes | This service's MongoDB | 7 days (a card is only valid for 5 minutes) |
| Audit trail | This service's MongoDB | 365 days |
| Wallet, account, pickup and chat data | Their own services | Never copied here |

## Documents, email and settings

### Documents

The assistant can make a document from a chat: a report, a letter, a table, a summary with charts. It writes the
content as structured blocks (headings, paragraphs, bullets, tables, charts, key figures, callouts), and **this service
draws the file**. The model never writes PDF or Word bytes, so a file is always well formed and always in the chosen design.

A document is stored as its content plus its design, not as a file. Every format is drawn from that when it is
asked for, so changing the design later changes every format at once.

| Format | File | Notes |
| --- | --- | --- |
| PDF | `.pdf` | Paged, with a repeating table header, page numbers and an optional cover |
| Word | `.docx` | Real headings, tables and embedded charts |
| Excel | `.xlsx` | An overview sheet, one styled sheet per table (frozen header, filter, real numbers) and a sheet per chart |
| CSV | `.csv` | Tables only, UTF-8 with a BOM so Excel opens it correctly, formula safe |
| HTML | `.html` | One self contained page with dark mode and print styles |
| Markdown, text, JSON | `.md` `.txt` `.json` | For notes, plain mail and other programs |
| Image | `.png` `.jpg` `.svg` | The pages as a picture. PNG and JPG need the Java graphics libraries, see Deploy |

**Choosing the look.** There are ten designs: `garbigo`, `classic`, `modern`, `minimal`, `ledger`, `bold`, `ocean`,
`sunrise`, `midnight` and `terminal`. The first six match the export themes in the Garbigo app. A person can pick one,
or describe what they want ("dark and serious, serif, with a cover page") and the assistant turns that into a design:
theme, accent colour, font, layout, table look, orientation, cover page and page numbers. The chat card has a design
picker that redraws the preview straight away. A person can also save a standing look in their own settings.

Documents are kept for `documents.retentionDays` (30 by default), at most `documents.maxPerUser`, and are visible only to the
person they were made for.

### Email

The assistant can send an email for the person, with documents attached in any format. It uses four styled HTML
layouts (`letter`, `document`, `report`, `notice`), each with a plain text twin for mail apps that do not show HTML. The
colours follow the person's document design, and dark mode is supported.

* **The mail account is the one auth-service uses.** The same variable names are read: `MAIL_HOST`, `MAIL_PORT`,
  `MAIL_USERNAME` (or `GMAIL_USERNAME`), `MAIL_PASSWORD` (or `GMAIL_PASSWORD`) and `MAIL_HELO_NAME`. Give this service the same
  values. If an administrator changed the mail account from the auth-service dashboard, that change lives in the auth
  database and is not read here, so set the variables on this service as well. A Gmail app password with spaces is accepted.
* **Always asks first.** `send_email` shows a card with the exact recipients, subject and message. Nothing is sent
  until the person presses Confirm. The "Email this" button on a document card is the person's own action and sends at once.
* **Rules the administrator controls:** which roles may send, which roles may write to other people (the rest can
  only email themselves), allowed and blocked domains, most recipients, a daily limit, the largest attachment, the
  sender name, a subject prefix and a footer note.
* **Always honest.** Every email says "Sent with Garbigo AI on behalf of NAME", and Reply-To is the person, so a reply goes to them.
* Every send, and every failure, is written to `ai_email_log` for 180 days. An administrator can read it and can send a test email.

### Settings

* **Personal settings** (`/ai/settings`): document design, brand name and footer, default file format, email style
  and signature, tone, language, notes about the person, and how the chat looks. The assistant also reads and changes
  these when asked ("always use the ledger design for my reports").
* **Administrator settings** (`/ai/admin/settings`): about 40 switches in groups: general (on or off, a maintenance
  message, the assistant's name and greeting), model (answer length, tool rounds, history, house rules added to the
  prompt), access (roles, tools, who may make documents, whether money tools are on), limits, documents and email.
  They apply within seconds, without a restart.
* Both screens are drawn by the app from the field list the service returns, so a new setting appears in the app
  without an app update.
* **The environment still wins.** Values from `.env` are the starting point, and a hard switch such as `AI_ENABLED=false`
  or `AI_MONEY_TOOLS_ENABLED=false` cannot be turned back on from the settings screen. Keys are never changed at
  runtime. The provider and the model name can be switched from the settings screen.

## Security

<p align="center">
  <img src="docs/assets/security.svg" alt="Ten checks: five before the model sees the message, five before anything changes" width="100%"/>
</p>

| Protection | What it means |
| --- | --- |
| **The person's own token** | Every call to the auth, collection, messenger and wallet services carries the person's JWT. Garbigo's normal permission checks decide everything. |
| **Live session check** | Each request is verified (signature, expiry) and then checked against auth-service, so a signed out, revoked or disabled account stops at once. The role comes from auth-service, never from the browser or the model. |
| **A fixed tool list** | The model can only pick from the tools in `ToolCatalog`. Each tool is shown to a role only if that role may use it, and the role is checked again when the tool runs. |
| **Argument checks** | Everything the model sends is checked against the tool's schema first. Unknown fields, wrong types, oversized values and unsafe characters in ids are refused. |
| **Confirmation for changes** | Tools that change data never run on the model's say so. Each action is single use, owner only, and expires after 5 minutes. |
| **Extra step for money** | Tools that move money also need the person to tick that they understand it. |
| **Injection defence** | Tool results are data. Text that looks like orders is flagged in the audit trail and marked for the model, and because changes always need the person's own confirmation, hidden text cannot cause one. |
| **Rate limits** | Per person: messages per minute, messages per day, and changes per hour. |
| **Audit trail** | Every chat, tool use, proposed change, confirmation, cancellation, refusal and flagged injection, kept for a year. Secrets are removed, phone numbers and emails partly hidden. Administrators read it at `GET /ai/admin/audit`. |
| **Private chats** | Chats belong to one person and every query is scoped to them. They expire after 90 days of silence. People can delete them. |
| **No secrets to the model** | Tokens, keys and password-like fields are removed from tool results before the model sees them. |
| **Locked down web layer** | Stateless, no cookies, a strict CORS list, security headers, a strict content policy, and no stack traces in errors. |
| **Locked down container** | The image runs as a user without root rights and reads its secrets only from the environment. |

### Left out on purpose

Deleting accounts, manual wallet credits and debits, business (B2B) payments, M-Pesa reversals, changing service
settings, and anything about passwords stay in the screens built for them, where a person sees every detail.

## Roles and abilities

<p align="center">
  <img src="docs/assets/roles.svg" alt="Abilities by role, and how risky the 146 abilities are" width="100%"/>
</p>

| Role | Abilities | Things people might ask |
| --- | :---: | --- |
| **Client** | 75 | "Book a pickup tomorrow morning", "What is my wallet balance?", "Save my office as a place", "Pay for my last pickup" |
| **Collector** | 59 | "Which open jobs are there?", "Accept this job", "Update the status of my current job" |
| **Administrator** | 88 | "Give me the platform numbers", "Show the security summary", "Freeze this user's wallet" |
| **Operations** | 71 | "Search today's pickups", "Assign a collector to this pickup", "How many applications are waiting?" |
| **Finance** | 67 | "Show the finance summary", "List today's deposits", "Approve this withdrawal" |
| **Support** | 42 | "Show complaint numbers", "Open the complaints from today", "Set this complaint to resolved" |

By service: collection 70, wallet 37, auth 30, messenger 8, in the app 1. By risk: **78 reads**, **4 small safe changes**
that run at once, **53 changes** that ask first, and **11 money tools** that ask first and need a tick.

The full list, with what each ability does and which roles have it, is in **[docs/TOOLS.md](docs/TOOLS.md)**.

## API reference

All routes under `/ai` need `Authorization: Bearer <token>` from auth-service. Without it they answer `401`.

| Method | Route | Purpose |
| --- | --- | --- |
| `GET` | `/health` | Open. Is the service up |
| `GET` | `/console` | Open. The test console (when enabled) |
| `GET` | `/ai/status` | Is the assistant ready for me, plus starter questions for my role |
| `GET` | `/ai/tools` | What the assistant may do for my role, and which need confirmation |
| `POST` | `/ai/chat` | `{conversationId?, message}`. Returns the reply, any change waiting for a yes, the tools used, and screens to open |
| `POST` | `/ai/actions/{id}/confirm` | `{acknowledged}`. Runs a waiting change. Money needs `acknowledged: true` |
| `POST` | `/ai/actions/{id}/cancel` | Drops a waiting change |
| `POST` | `/ai/chat/stream` | Same body as `/ai/chat`. The answer arrives as server sent events: `delta` (more words), `reset`, `tool`, `step`, then `done` with the full result, or `error` |
| `POST` | `/ai/actions/{id}/confirm/stream`, `/ai/actions/{id}/cancel/stream` | The same, for the wrap up after a decision |
| `GET` | `/ai/conversations` | My chats |
| `GET` | `/ai/conversations/{id}` | One chat, with any change still waiting |
| `DELETE` | `/ai/conversations/{id}` | Delete a chat |
| `DELETE` | `/ai/conversations` | Delete all my chats |
| `GET` | `/ai/documents` | My documents |
| `GET` | `/ai/documents/formats` | The file types that can be downloaded right now |
| `GET` | `/ai/documents/{id}` | One document |
| `GET` | `/ai/documents/{id}/download` | `?format=pdf` and optionally `&theme=&accent=&font=` to see another look. Returns the file |
| `GET` | `/ai/documents/{id}/preview` | `?width=420`. The first page as a PNG |
| `POST` | `/ai/documents/{id}/restyle` | `{theme?, design?}`. Saves a new look |
| `POST` | `/ai/documents/{id}/email` | `{to[], subject?, body?, template?, formats?, copyMe?}`. Sends it |
| `DELETE` | `/ai/documents/{id}` | Delete a document |
| `GET` | `/ai/settings` | My settings, with the fields, designs and formats the app draws the screen from |
| `PUT` | `/ai/settings` | `{changes}`. A null value goes back to the default |
| `DELETE` | `/ai/settings` | Reset my settings |
| `GET` | `/ai/admin/settings` | Administrators only. All settings, with the fields |
| `PUT` | `/ai/admin/settings` | Administrators only. `{changes}` |
| `DELETE` | `/ai/admin/settings` | Administrators only. Back to the defaults |
| `GET` | `/ai/admin/tools` | Administrators only. Every tool, for the access settings |
| `GET` | `/ai/admin/mail` | Administrators only. Is the mail account set up (never shows the password) |
| `POST` | `/ai/admin/mail/test` | Administrators only. `{to?}`. Sends a test email |
| `GET` | `/ai/admin/llm` | Administrators only. The providers, which are ready (never the keys), which is in use |
| `POST` | `/ai/admin/llm/test` | Administrators only. `{provider, model?}`. Sends one short message and reports the time to the first words |
| `GET` | `/ai/admin/llm/models` | Administrators only. `?provider=`. The model names that provider lists right now |
| `GET` | `/ai/admin/emails` | Administrators only. The email log |
| `GET` | `/ai/admin/audit` | Administrators only. `?event=&userId=&limit=` |
| `GET` | `/ai/admin/summary` | Administrators only. Recent event counts |

Send `X-Client-Timezone: Africa/Nairobi` (any IANA name) so words like "tomorrow morning" mean the right time.

### A chat reply

```json
{
  "conversationId": "6652c0...",
  "title": "Book a pickup",
  "reply": "I have it ready. Please check the details and confirm.",
  "pending": {
    "id": "a1b2c3...",
    "tool": "request_pickup",
    "risk": "WRITE",
    "summary": "Book a pickup of GENERAL waste for 2026-12-14T05:00:00Z at your saved place",
    "details": [{ "label": "scheduledAt", "value": "2026-12-14T05:00:00Z" }],
    "requiresAcknowledgement": false,
    "expiresAt": "2026-12-13T07:05:00Z"
  },
  "steps": [{ "tool": "list_saved_places", "label": "List saved places", "ok": true }],
  "screens": [],
  "action": null
}
```

Errors are short JSON with a plain message and no internals:

| Code | Meaning |
| --- | --- |
| `400` | Bad input, or money confirmed without the tick |
| `401` | Not signed in, signed out, or the token is not accepted |
| `404` | Not found, or not yours |
| `409` | The change was already handled |
| `410` | The card expired |
| `429` | Slow down (rate limit) |
| `503` | The assistant is off, not set up, or switched off for your role |

## Configuration

Everything is an environment variable (or a line in `.env`). The template is [`.env.example`](.env.example).

| Variable | Default | Meaning |
| --- | --- | --- |
| `SERVER_PORT` | `8085` | Port. `PORT` is used when this is not set (Render, Heroku and Railway pass it) |
| `MONGODB_URI` | `mongodb://localhost:27017/garbigo_ai` | The service's own database |
| `JWT_SECRET` | none, required | The Base64 secret auth-service signs with |
| `AI_PROVIDER` | `anthropic` | Who answers at first: `anthropic`, `openai`, `deepseek`, `grok`, or `openai-compatible`. An administrator can switch later on the settings screen |
| `AI_API_KEY` | none | Key for the provider named in `AI_PROVIDER` (`ANTHROPIC_API_KEY` also works) |
| `ANTHROPIC_API_KEY`, `OPENAI_API_KEY`, `DEEPSEEK_API_KEY`, `XAI_API_KEY` | none | Keys for the providers an administrator may switch to. Read from the environment only |
| `CUSTOM_BASE_URL`, `CUSTOM_API_KEY` | none | An OpenAI compatible server of your own for the Custom provider |
| `AI_MODEL` | `claude-sonnet-5-5` | Model name. If the provider rejects it, set the exact name it lists |
| `AI_BASE_URL` | provider default | Needed for Gemini, Groq, OpenRouter and Ollama |
| `AUTH_SERVICE_URL` | `http://localhost:8080` | auth-service |
| `COLLECTION_SERVICE_URL` | `http://localhost:8081` | collection-service |
| `MESSENGER_SERVICE_URL` | `http://localhost:8082` | messenger-service |
| `WALLET_SERVICE_URL` | `http://localhost:8084` | wallet-service |
| `AI_ENABLED` | `true` | Master switch. `false` makes chat answer 503 without calling the model |
| `AI_MONEY_TOOLS_ENABLED` | `true` | `false` removes every tool that moves money |
| `AI_DISABLED_ROLES` | empty | For example `SUPPORT` |
| `AI_DISABLED_TOOLS` | empty | For example `withdraw_funds,transfer_money` |
| `AI_MESSAGES_PER_MINUTE` | `12` | Per person |
| `AI_MESSAGES_PER_DAY` | `300` | Per person |
| `AI_ACTIONS_PER_HOUR` | `30` | Confirmed changes per person |
| `AI_PENDING_TTL_SECONDS` | `300` | How long a card stays valid |
| `AI_MAX_MESSAGE_CHARS` | `4000` | Longest message accepted |
| `AI_MAX_TOOL_ROUNDS` | `6` | Most model and tool rounds for one message |
| `AI_ALLOWED_ORIGINS` | `http://localhost:*,http://127.0.0.1:*` | CORS list for Flutter web. Mobile and desktop send no origin |
| `AI_DEFAULT_TIMEZONE` | `Africa/Nairobi` | Used when the app sends none |
| `MAIL_HOST` | `smtp.gmail.com` | Mail server. Use the same value as auth-service |
| `MAIL_PORT` | `587` | `587` (STARTTLS) or `465` (SSL) |
| `MAIL_USERNAME` | none | Mail account. `GMAIL_USERNAME` also works |
| `MAIL_PASSWORD` | none | Mail password or app password. `GMAIL_PASSWORD` also works. Never commit it |
| `MAIL_FROM` | the user name | Sender address when `MAIL_USERNAME` is not an address |
| `MAIL_HELO_NAME` | `garbigo-ai` | Name given to the mail server when connecting |
| `AI_CONSOLE_ENABLED` | `true` | The page at `/console`. Set `false` in production |
| `AI_CONSOLE_CONNECT_SRC` | `http://localhost:* http://127.0.0.1:*` | Extra addresses the console may call |

More dials (`AI_MAX_TOKENS`, `AI_TIMEOUT_SECONDS`, `AI_HISTORY_MESSAGES`, `AI_MAX_TOOL_RESULT_CHARS`,
`AI_SERVICE_TIMEOUT_SECONDS`) are in `application.yml`.

`AI_TEMPERATURE` is empty by default and the field is then not sent to the model, because some models (claude-sonnet-5-5 among them) reject it. Set a number only for a model that accepts it.

### Choosing the model

* **Anthropic (default):** set `AI_API_KEY`, optionally `AI_MODEL`.
* **Any single provider from the environment:** set `AI_PROVIDER` to `openai`, `deepseek` or `grok`, with `AI_API_KEY` and `AI_MODEL`. For Gemini, Groq, OpenRouter or a local Ollama set `AI_PROVIDER=openai-compatible`, `AI_BASE_URL`, `AI_API_KEY` and `AI_MODEL`. **The model must support tool calling.**
* **Switching at runtime:** put the keys of every provider you may want in the environment (`ANTHROPIC_API_KEY`, `OPENAI_API_KEY`, `DEEPSEEK_API_KEY`, `XAI_API_KEY`, and `CUSTOM_BASE_URL` for your own server). An administrator then opens the **Model provider** screen in the app, sees which providers are ready, presses **Test** to check one (it reports how long the first words took), and presses **Use this provider**. The change applies within seconds, with no restart. The key itself is never stored in the database and never leaves the service.
* **Model names** change often, so each provider has a model field in the settings. Empty uses the default listed on the screen. The screen can also fetch the provider's live model list, so a name picked there is one that exists.
* **Fallback:** an administrator can name a second provider. If the main one is busy, down, or refuses its key, the call is repeated on the fallback. Once the first words of an answer have been shown the answer is never switched, so a reply is never a mix of two models.
* **Model fields the provider refuses** (`temperature`, `max_tokens` against `max_completion_tokens`, `stream_options`) are dropped or swapped automatically and remembered.

### Speed

* **Streaming.** The app calls `/ai/chat/stream` and shows the words as the model writes them, so the first words appear in a second or two instead of after the whole answer. Plain `/ai/chat` still works and the app falls back to it.
* **Lookups side by side.** When the model needs several lookups for one question they run at the same time, then anything that writes runs in order.
* **Shorter history.** Answers of lookups from earlier questions are shortened when the chat is sent to the model. The newest question is sent in full and the saved chat is untouched.
* **Caching.** Anthropic prompt caching is on. OpenAI, DeepSeek and xAI cache a repeated prompt start by themselves, and the tool list and system prompt are sent in a stable order for that reason.
* **A faster model is the biggest lever.** Claude Haiku, GPT Luna style models and Grok non reasoning models answer far faster than flagship models. Choose one in the model fields and use **Test** to compare.
* All three switches are in the **Speed** group of the administrator settings.

<!-- deploy-kit:begin -->
## Deploy

Runs the same way on Coolify (self hosted), Docker Compose, Render, Heroku, Fly.io and Railway. The step by step guide is [deploy/README.md](deploy/README.md); every setting is in [deploy/env/production.env.example](deploy/env/production.env.example). All six Garbigo services, with MongoDB, Redis and RabbitMQ, run together on Coolify from [deploy/platform](deploy/platform/README.md) in this repository.

```bash
docker compose up --build        # local
```
<!-- deploy-kit:end -->

### Platform by platform

Every platform uses the same Docker image, so only the environment variables differ. The guide with the exact clicks
and commands for this service is [deploy/README.md](deploy/README.md).

| Platform | Start here |
| --- | --- |
| <img alt="Coolify" src="https://img.shields.io/badge/Coolify-6B16ED?style=flat-square&logo=coolify&logoColor=white"/> | `deploy/docker-compose.coolify.yml` (Docker Compose build pack, base directory `/deploy`) |
| <img alt="Docker" src="https://img.shields.io/badge/Docker_Compose-2496ED?style=flat-square&logo=docker&logoColor=white"/> | `docker-compose.yml` at the root of this repository |
| <img alt="Render" src="https://img.shields.io/badge/Render-46E3B7?style=flat-square&logo=render&logoColor=black"/> | `deploy/render.yaml` (a Blueprint) |
| <img alt="Heroku" src="https://img.shields.io/badge/Heroku-430098?style=flat-square&logo=heroku&logoColor=white"/> | `heroku.yml` and `app.json` at the root |
| <img alt="Fly.io" src="https://img.shields.io/badge/Fly.io-24175B?style=flat-square&logo=flydotio&logoColor=white"/> | `deploy/fly.toml` |
| <img alt="Railway" src="https://img.shields.io/badge/Railway-0B0D0E?style=flat-square&logo=railway&logoColor=white"/> | `deploy/railway.json` |

What a deployment needs:

| Setting | Value |
| --- | --- |
| `MONGODB_URI` | A database of its own, for example on MongoDB Atlas |
| `JWT_SECRET` | The same value auth-service uses |
| `AI_API_KEY` | The model provider key |
| `AUTH_SERVICE_URL`, `COLLECTION_SERVICE_URL`, `MESSENGER_SERVICE_URL`, `WALLET_SERVICE_URL` | Where those services can be reached from this one |
| `AI_CONSOLE_ENABLED` | `false` |

Run one instance. Rate limit counters live in memory (see [Known limits](#known-limits)).

### The published image

`.github/workflows/docker-image.yml` builds the image on every pull request and publishes it to
`ghcr.io/peacemakerbill/garbigo-ai-service` on every push: `main` becomes `production`, `staging` becomes `staging`,
`develop` becomes `development`, and a tag such as `v1.2.3` becomes `1.2.3`.

To build and run it by hand:

```bash
docker build -t garbigo-ai-service .
```

```bash
docker run --rm -p 8085:8085 --env-file .env \
  --add-host=host.docker.internal:host-gateway \
  -e MONGODB_URI=mongodb://host.docker.internal:27017/garbigo_ai \
  -e AUTH_SERVICE_URL=http://host.docker.internal:8080 \
  -e COLLECTION_SERVICE_URL=http://host.docker.internal:8081 \
  -e MESSENGER_SERVICE_URL=http://host.docker.internal:8082 \
  -e WALLET_SERVICE_URL=http://host.docker.internal:8084 \
  -e AI_CONSOLE_ENABLED=false \
  garbigo-ai-service
```

### The whole platform in one Coolify resource

[`deploy/platform`](deploy/platform/README.md) holds one Compose file that runs the auth, collection, messenger,
wallet, C2B and AI services together with MongoDB, Redis and RabbitMQ. Coolify makes up the shared secrets, and the
services call each other by name on a private network.

### Keeping every service's deploy files current

The deploy files of the auth, collection, wallet, C2B and AI services are written by one script that reads each
service's `application.yml`, so a new setting shows up in every platform file the next time it runs. Run it from this
repository, with the folder that holds all the Garbigo repositories:

```bash
python3 tool/deploy_sync.py ~/MyProjects/garbigo
```

```bash
python3 tool/deploy_sync.py ~/MyProjects/garbigo --write
```

The first command only lists what it would change. It never overwrites a file you wrote or edited (it keeps a
fingerprint of every file it made in `deploy/.deploy-sync.json`). The messenger service has its own, hand made kit and is
only read, for the whole platform stack.

## Project layout

Packages are grouped the MVC way, under `com.garbigo.ai`:

```text
garbigo-ai-service
├── README.md
├── pom.xml, mvnw
├── Dockerfile, .dockerignore, docker-compose.yml, heroku.yml, app.json
├── .env.example
├── .github/workflows        builds and publishes the image
├── docker                   entrypoint, health check and starting values used inside the image
├── deploy                   README, Coolify, Render, Fly.io, Railway, env examples, and platform/ for all services
├── tool                     deploy_sync.py, the script that writes the deploy files
├── docs
│   ├── TOOLS.md             every ability, by service and role
│   └── assets               the animated pictures in this file
├── postman
│   ├── Garbigo-AI.postman_collection.json
│   └── Garbigo-local.postman_environment.json
└── src/main
    ├── resources
    │   ├── application.yml
    │   └── console          the test console (html, css, js, logo)
    └── java/com/garbigo/ai
        ├── GarbigoAiServiceApplication
        ├── config           AiProperties, LlmConfig, SecurityConfig
        ├── doc              the document engine: layout, PDF, Word, Excel, CSV, HTML, image and text writers, designs
        ├── document         stored documents, their service and the download details
        ├── mail             email sending, the HTML templates, the mail log
        ├── settings         personal and administrator settings, with the schema the app draws screens from
        ├── constant         Roles
        ├── controller       ChatController, DocumentController, SettingsController, AdminSettingsController,
        │                    AdminAiController, AdminLlmController, ChatStream, HealthController, ConsoleController
        ├── dto              ChatRequest, DecisionRequest, ChatResult, StatusResponse, ToolInfo,
        │                    ConversationSummary, ConversationDetail
        ├── enums            Risk, Target, ActionStatus
        ├── exception        ApiException, ApiExceptionHandler, LlmException, SessionRejectedException,
        │                    LimitExceededException, InvalidArgumentsException
        ├── llm              LlmClient, LlmRouter, Providers, LlmEndpoint, AnthropicClient, OpenAiCompatibleClient,
        │                    the stream readers (SseReader, AnthropicStream, OpenAiStream)
        ├── model            Conversation, StoredMessage, PendingAction, AuditEntry
        ├── repository       ConversationRepository, MessageRepository, PendingActionRepository, AuditRepository
        ├── security         JwtAuthFilter, JwtService, UserDirectory, AuthenticatedUser
        ├── service          AgentService, ConversationService, PendingActionService, AuditService,
        │                    RateLimiter, SystemPrompt
        ├── tools            ToolCatalog, AssistantTools, ToolRegistry, ToolExecutor, ToolSpec, ToolBuilder,
        │                    ArgValidator, Schema, ToolOutcome, ToolContext, internal/ (document, email and settings tools)
        └── util             Json, Redactor, Suggestions
```

| Package | Job |
| --- | --- |
| `controller` | Thin. Reads the request, calls a service, returns a `dto`. |
| `service` | The agent loop, chats, waiting changes, audit and limits. |
| `model` and `repository` | What is stored in MongoDB, and how it is read. |
| `dto` | What goes over the wire, so the stored shape can change without breaking the app. |
| `enums` | `Risk` (READ, SAFE_WRITE, WRITE, MONEY), `Target` (which service), `ActionStatus`. |
| `exception` | One place for every error and the handler that turns them into short JSON. |
| `security` | Token checks, the live session check, and the signed in person. |
| `tools` | The catalog of abilities and the code that validates and runs them. |
| `llm` | One interface. The router picks Anthropic or an OpenAI style provider (OpenAI, DeepSeek, Grok, custom) from the settings on every call. |

## Adding a tool

Add one block to `ToolCatalog`. Say which roles may use it, its risk (`READ`, `SAFE_WRITE`, `WRITE`, `MONEY`), the
endpoint, the arguments, and for `WRITE` and `MONEY` a one line summary for the confirmation card. Restart. Then add its
row to [docs/TOOLS.md](docs/TOOLS.md).

```java
// a read, shown to clients. {id} in the path is filled from the argument of the same name.
out.add(tool("get_example").about("What the model reads to decide when to use this.")
        .roles(Roles.CLIENT).get(Target.COLLECTION, "/api/v1/example/{id}")
        .args(Schema.obj().str("id", "The example id", true)).build());
```

A change adds `.risk(Risk.WRITE)` (or `Risk.MONEY`) and a `.summary(a -> "Do the thing to " + a.get("id"))` that
writes the line on the confirmation card.

No change is needed in the other services. The assistant uses the endpoints the app already uses.

## Troubleshooting

| You see | Usually means |
| --- | --- |
| Start fails with a `JWT_SECRET` error | `.env` has no secret, or not the one auth-service uses |
| `/health` works but chat says "not set up yet" | `AI_API_KEY` is empty |
| `401` on every request | The token is expired, signed out, or `JWT_SECRET` differs from auth-service |
| `503 Garbigo AI is not available for your role` | The role is in `AI_DISABLED_ROLES` |
| The model call fails with a model error | Set `AI_MODEL` to a name your provider lists |
| Console says the request was blocked | The address is missing from `AI_CONSOLE_CONNECT_SRC` |
| Flutter web is blocked by CORS | Add its origin to `AI_ALLOWED_ORIGINS` |
| Questions about money or pickups say a service could not be reached | The matching `*_SERVICE_URL` is wrong, or that service is not running |
| A deployed container keeps restarting | A required variable is empty or `MONGODB_URI` is wrong. The log names which |
| `docker compose up` stops at `JWT_SECRET` | Put the secret in `.env` first (`cp .env.example .env`) |

## Questions people ask

**Does the assistant have its own login or its own permissions?**
No. It uses the token of the person who is chatting, so every service applies its normal permission checks. A client
cannot reach an administrator ability through it.

**Can the model change something without me knowing?**
No. Changes are saved on the server as a card and run only when the person presses Confirm. The card is written from the
saved action, not from the model's wording, so what you read is what runs.

**What if I confirm by mistake or twice?**
Each saved action runs once. A second confirm answers `409`. Money also needs the extra tick.

**Which model should I use?**
Any model that supports tool calling. Anthropic is the default. For others, set `AI_PROVIDER=openai` and the base URL.
Check the first answers yourself, since quality and cost differ between providers.

**Can I limit what it may do?**
Yes. `AI_DISABLED_ROLES` switches a whole role off, `AI_DISABLED_TOOLS` removes single abilities, and
`AI_MONEY_TOOLS_ENABLED=false` removes every money tool.

**Where are my chats and can I delete them?**
In this service's own MongoDB database. People delete one chat or all of them from the app, and unused chats expire
after 90 days.

**Can I run several copies?**
Not yet without a change: the rate limit counters live in memory. See [Known limits](#known-limits).

**Why does a tool say the service could not be reached?**
The assistant calls the other Garbigo services over HTTP. Check the `*_SERVICE_URL` settings and that those services run.

## Words used in this project

| Word | Meaning |
| --- | --- |
| **Ability or tool** | One thing the assistant may do, such as `request_pickup`. The catalog has 146. |
| **Role** | Client, Collector, Administrator, Operations, Finance or Support. It decides which abilities are offered. |
| **Risk** | `READ` looks something up. `SAFE_WRITE` is a small change that runs at once. `WRITE` asks first. `MONEY` asks first and needs a tick. |
| **Pending action or card** | A change the model asked for, saved on the server and shown to the person. It waits for Confirm or Not now. |
| **Tick** | The "I understand this moves money" box. Money actions are refused without it. |
| **Audit trail** | The record of what happened: chats, tool use, confirmations, refusals, flagged text. |
| **Screens** | Pages of the app the reply suggests opening, such as the wallet. |
| **Injection** | Text inside a tool result that tries to give the model orders. It is flagged and cannot cause a change on its own. |

## Known limits

* Rate limit counters live in memory, which is right for one instance. Put a shared store behind `RateLimiter` before
  running several copies.
* A role with many tools sends a long tool list with each request. Anthropic prompt caching keeps that cheap. OpenAI, DeepSeek and
  xAI cache a repeated prompt start by themselves, but the list is still billed at their cached rate, so trim with `AI_DISABLED_TOOLS` if cost matters.
* The default model names in the provider list come from each provider's documentation at the time of writing. Providers rename models, so check one with **Test** before relying on it.
* Streaming reaches the app word by word on mobile and desktop. A browser build of the app, or a proxy that buffers, may deliver the whole answer at the end instead. The answer is the same either way.
* Models that think before answering (reasoning modes) may send nothing for a while before the first word, and some providers want their hidden reasoning passed back between tool steps. Prefer the non reasoning models of a provider for this assistant.
* The service stores chats and the audit trail only. Money, accounts and pickups stay in their own services.
* The test console and Postman collection are for development and demos. Turn the console off in production.
* All stored amounts are USD. Wallet transfers are in USD. M-Pesa deposits are entered in KES, and withdrawals use the currency picked.
* The deploy files were checked for syntax here. The first run on a real platform is the first real test of them.
* There are no automated tests in this repository.

## Author

Built by **Bill Graham Peacemaker** ([peacemakerbill](https://github.com/peacemakerbill)) for the Garbigo platform.

<p align="center">
  <img alt="Made for Garbigo" src="https://img.shields.io/badge/made_for-Garbigo-0C7A5B?style=for-the-badge&logo=leaflet&logoColor=white"/>
</p>
