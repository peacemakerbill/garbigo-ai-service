# Deploying Garbigo AI

One service, one MongoDB, and the addresses of the other Garbigo services. Pick the platform you use.

| Platform | Folder | Start here |
| --- | --- | --- |
| **Coolify** | [`coolify/`](coolify) | Docker Compose build pack, file `/deploy/coolify/docker-compose.yaml` |
| **Render** | [`render/`](render) | Blueprint, path `deploy/render/render.yaml` |
| **Railway** | [`railway/`](railway) | Copy `railway.json` to the repository root, or set it as the config file |
| **Fly.io** | [`fly/`](fly) | `fly deploy --config deploy/fly/fly.toml --dockerfile Dockerfile` |
| **Docker Compose** | [`docker/`](docker) | Laptop or one server, with its own MongoDB |
| **Kubernetes** | [`kubernetes/`](kubernetes) | One file: config, deployment, service, ingress |

Every platform builds the root [`Dockerfile`](../Dockerfile). The service answers `GET /health` with
`{"status":"UP"}`, which is the health check path to use everywhere. It listens on `SERVER_PORT`, then `PORT`, then 8085.

## What you must set

The full list with comments is in [`.env.production.example`](.env.production.example).

| Variable | Why |
| --- | --- |
| `JWT_SECRET` | The same Base64 secret auth-service signs with. A different one makes every request a 401. |
| `AI_API_KEY` | Your model provider key. Without it chat answers "not set up yet". |
| `MONGODB_URI` | A MongoDB the service can write to. Atlas, a Coolify MongoDB, or your own. |
| `AUTH_SERVICE_URL`, `COLLECTION_SERVICE_URL`, `MESSENGER_SERVICE_URL`, `WALLET_SERVICE_URL` | Where the other services run. Use the private network address when the platform has one. |
| `AI_ALLOWED_ORIGINS` | Where the Flutter web app is served from. Mobile and desktop apps send no origin. |
| `AI_CONSOLE_ENABLED=false` | Turns the test page at `/console` off. |

## Before you go live

1. `JWT_SECRET` matches auth-service, and the four service addresses can be reached from where this runs.
2. `AI_CONSOLE_ENABLED=false` and `AI_ALLOWED_ORIGINS` lists only your real app.
3. Run **one instance**. Rate limit counters live in memory, so several copies would each count separately.
4. Use a plan that does not sleep. A sleeping service forgets nothing in MongoDB, but a cold start takes about a
   minute and the first message fails if the app times out.
5. Point the Flutter app's `AI_URL` at the new address.
6. Check it from your terminal:

```bash
bash deploy/scripts/smoke.sh https://ai.example.com
```

With a token from auth-service the script also checks the signed in routes:

```bash
read -rs -p "Token: " AI_TOKEN; echo
AI_TOKEN="$AI_TOKEN" bash deploy/scripts/smoke.sh https://ai.example.com
```

## Per platform notes

**Coolify.** Create the resource from the repository, choose the Docker Compose build pack and set the compose
location to `/deploy/coolify/docker-compose.yaml`. Fill in the variables Coolify lists. Add a MongoDB resource in
the same project and paste its internal URL into `MONGODB_URI`. If you prefer, choose the plain Dockerfile build pack
instead, set the port to 8085 and the health check path to `/health`.

**Render.** Create a Blueprint from the repository and point it at `deploy/render/render.yaml`, or copy that file to
the root as `render.yaml`. Render asks once for the values marked `sync: false`. Use a paid plan, and a MongoDB Atlas
URI, because Render has no managed MongoDB.

**Railway.** Copy `deploy/railway/railway.json` to the repository root. Add the variables in the service's Variables
tab. Railway sets `PORT` and the service follows it.

**Fly.io.** Run the commands in the header of `deploy/fly/fly.toml` from the repository root. Secrets go through
`fly secrets set`, never into the file.

**Docker Compose.** `cd deploy/docker`, copy `.env.example` from the repository root to `.env`, fill in the secret and
key, then `docker compose up -d --build`. The compose file starts its own MongoDB and reaches your other services
through `host.docker.internal`.

**Kubernetes.** Create the secret with the command in the header of the file, change the image name, the service
addresses and the ingress host, then `kubectl apply -f`. The container runs as user 10001 with a read only root
filesystem. Push the image to your own registry first, the one named in the file is a placeholder.

## Honest limits

These files were written to the platforms' documented formats and checked for valid YAML, JSON and TOML, and the
smoke script and the container health command were run against a stand in server. None of them has been deployed to the
real platforms yet. Expect to adjust a name or a region on first use.
