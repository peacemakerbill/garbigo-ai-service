# Garbigo AI service

Garbigo AI is the assistant built into the Garbigo app. Every role has it in the menu, and it can do what the person
can do in the app: book and manage pickups and septic services, pay and send money, run jobs, chat, review
applications, work complaints, read finance and system reports, and more. It does this by calling the same Garbigo
services the app calls, using the person's own sign in. It can never do more than the person could do by hand.

Port **8085**. Spring Boot 4.2, Java 21, MongoDB. No other infrastructure is needed.

## How it stays safe

| Protection | What it means |
| --- | --- |
| The person's own token | Every call to the auth, collection, messenger and wallet services carries the person's JWT. The assistant holds no service key, so Garbigo's normal permission checks decide everything. |
| Live session check | Each request is verified (signature, expiry) and then checked against auth-service, so a signed out, revoked or disabled account stops at once. The role comes from auth-service, never from the browser or the model. |
| A fixed tool list | The model can only pick from the tools in `ToolCatalog`. It cannot invent a URL, a header or a service. Each tool is shown to a role only if that role may use it, and the role is checked again when the tool runs. |
| Argument checks | Everything the model sends is checked against the tool's schema first. Unknown fields, wrong types, oversized values and unsafe characters in ids are refused. |
| Confirmation for changes | Tools that change data never run on the model's say so. The service saves the exact arguments, the app shows a card written from those arguments, and nothing runs until the person presses Confirm. Each action is single use, owner only, and expires after 5 minutes. |
| Extra step for money | Tools that move money also need the person to tick that they understand it moves money. |
| Injection defence | Tool results are treated as data. The system prompt says so, text that looks like orders is flagged in the audit trail and marked for the model, and because changes always need the person's own confirmation, hidden text cannot cause one. |
| Rate limits | Per person: messages per minute, messages per day, and changes per hour. |
| Audit trail | Every chat, tool use, proposed change, confirmation, cancellation, refusal and flagged injection is recorded for a year. Secrets are removed and phone numbers and emails are partly hidden. Administrators read it at `GET /ai/admin/audit`. |
| Private chats | Chats belong to one person and every query is scoped to them. Chats expire after 90 days of silence. People can delete them. |
| No secrets to the model | Tokens, keys and password-like fields are removed from tool results before the model sees them. |
| Locked down web layer | Stateless, no cookies, strict CORS list, security headers, no stack traces in errors. |

### Left out on purpose

Deleting accounts, manual wallet credits and debits, business (B2B) payments, M-Pesa reversals, changing service
settings, and anything about passwords stay in the screens built for them, where a person sees every detail.

## Run it

```bash
cp .env.example .env
# fill in JWT_SECRET (the same one auth-service uses) and AI_API_KEY
./mvnw spring-boot:run
```

`./mvnw` downloads Maven for you, so nothing needs installing except Java 21 and MongoDB.

Check it:

```bash
curl http://localhost:8085/health
```

## Choosing the model

* **Anthropic (default):** set `AI_API_KEY`, optionally `AI_MODEL`.
* **Any OpenAI compatible endpoint:** set `AI_PROVIDER=openai`, `AI_BASE_URL`, `AI_API_KEY` and `AI_MODEL`.
  This covers OpenAI, Gemini, Groq, OpenRouter and a local Ollama. The model must support tool calling.

## API

All routes need `Authorization: Bearer <token>` from auth-service.

| Route | Purpose |
| --- | --- |
| `GET /ai/status` | Is the assistant ready for me, plus starter questions for my role |
| `GET /ai/tools` | What the assistant may do for my role, and which tools need confirmation |
| `POST /ai/chat` | `{conversationId?, message}`. Returns the reply, any change waiting for a yes, the tools used, and screens to open |
| `POST /ai/actions/{id}/confirm` | `{acknowledged}`. Runs a waiting change. Money needs `acknowledged: true` |
| `POST /ai/actions/{id}/cancel` | Drops a waiting change |
| `GET /ai/conversations` | My chats |
| `GET /ai/conversations/{id}` | One chat, with any change still waiting |
| `DELETE /ai/conversations/{id}` | Delete a chat |
| `DELETE /ai/conversations` | Delete all my chats |
| `GET /ai/admin/audit` | Administrators only. `?event=&userId=&limit=` |
| `GET /ai/admin/summary` | Administrators only. Recent event counts |

Send `X-Client-Timezone: Africa/Nairobi` (any IANA name) so words like "tomorrow morning" mean the right time.

## Switches

All in `.env`: `AI_ENABLED`, `AI_DISABLED_ROLES` (for example `SUPPORT`), `AI_DISABLED_TOOLS` (for example
`withdraw_funds,transfer_money`), `AI_MONEY_TOOLS_ENABLED=false` (removes every tool that moves money), and the rate
limit values listed in `.env.example`.

## Adding a tool

Add one block to `ToolCatalog`. Say which roles may use it, its risk (`READ`, `SAFE_WRITE`, `WRITE`, `MONEY`),
the endpoint, the arguments, and for `WRITE` and `MONEY` a one line summary for the confirmation card. Restart.

## Good to know

* Rate limit counters live in memory, which is right for one instance. Put a shared store behind `RateLimiter`
  before running several copies.
* No change is needed in the other services. The assistant uses the endpoints the app already uses.
* A role with many tools sends a long tool list with each request. Anthropic prompt caching keeps that cheap. Other
  providers charge for the full list, so trim with `AI_DISABLED_TOOLS` if cost matters.
