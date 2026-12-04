# Static page regeneration

Quantum stores the job. This Node service renders the published pages and writes the HTML. The admin button **Regenerate Cached Pages** starts a job. A normal CMS edit does not rebuild React and does not restart Docker.

Generated files:

- `/var/www/quantum/public/index.html` for the homepage slug `home`
- `/var/www/quantum/public/{slug}/index.html` for every other published page

Rendering always starts from `/var/www/quantum/public/app-shell.html`. The service does not delete old routes or the `assets/` and `static/` directories.

## Where the files are

| What | Path |
| --- | --- |
| Compose file | `/opt/apps/compose.yaml` |
| Secrets | `/opt/docker-configs/.env` |
| Renderer source | `/opt/apps/quantum-prerender` |
| Quantum JAR | `/opt/apps/quantum/application.jar` |
| Public HTML | `/var/www/quantum/public` |
| Container names | `quantum-prerender`, `gossamer-quantum` |

The Dockerfile in the renderer directory must be named `Dockerfile`. `DockerFile` is a different file on Linux, and Compose will not see it.

Every `docker compose` command below needs both `--env-file` and `-f`. Without the env file, Compose reports missing secrets for Quantum, Cedar, and Resonance even when only the renderer is being built.

## Change the renderer

From the development machine:

```bash
rsync -av \
  --exclude node_modules \
  --exclude test \
  ~/workspace/java/gossamercms-pages/gossamercms-static-renderer/ \
  vpsadmin@162.35.22.137:/tmp/quantum-prerender/
```

On the server, as root:

```bash
cp -a /tmp/quantum-prerender/. /opt/apps/quantum-prerender/
ls -la /opt/apps/quantum-prerender
docker compose \
  --env-file /opt/docker-configs/.env \
  -f /opt/apps/compose.yaml \
  up -d --no-deps --build quantum-prerender
docker inspect --format '{{.State.Health.Status}}' quantum-prerender
```

`healthy` means the process is up. It has no published port. Use **Regenerate Cached Pages** to run a job.

## Change the Quantum JAR

Install the CMS module before packaging Quantum. The static-generation tables and the admin API are in `gossamercms-cms`.

```bash
cd ~/workspace/java/gossamercms-pages
mvn clean install -DskipTests
cd ~/workspace/java/quantum
mvn clean package -DskipTests
rsync -avz --progress \
  target/quantum-0.0.1-SNAPSHOT.jar \
  vpsadmin@162.35.22.137:/tmp/quantum-0.0.1-SNAPSHOT.jar
```

On the server, as root:

```bash
cp -a /opt/apps/quantum/application.jar \
  /opt/apps/quantum/application.jar.backup-$(date +%Y%m%d-%H%M%S)
cp /tmp/quantum-0.0.1-SNAPSHOT.jar /opt/apps/quantum/application.jar
docker compose \
  --env-file /opt/docker-configs/.env \
  -f /opt/apps/compose.yaml \
  build quantum
docker compose \
  --env-file /opt/docker-configs/.env \
  -f /opt/apps/compose.yaml \
  up -d --no-deps --force-recreate quantum
```

Flyway runs as Quantum starts. Confirm the health endpoint:

```bash
curl -sS https://www.quantumunit.com/api1.0/actuator/health
```

## Change compose or the token

Edit `/opt/apps/compose.yaml`. Do not edit `/opt/docker-configs/compose.yaml`.

The renderer service is `quantum-prerender`. Its environment points the callbacks at the Quantum service:

```yaml
CMS_API_URL: "http://quantum:8080/api1.0"
CALLBACK_BASE_URL: "http://quantum:8080/api1.0"
```

Use port `8080` on the Docker network. The host port `8081` is not reachable under that name.

The Quantum service in the same file needs its own copies of these variables. Putting them only on `quantum-prerender` does not configure Quantum:

```yaml
STATIC_GENERATION_TOKEN: ${STATIC_GENERATION_TOKEN}
STATIC_GENERATION_WORKER_URL: http://quantum-prerender:8095
STATIC_GENERATION_PUBLIC_ORIGIN: https://quantumunit.com
```

The token value belongs in `/opt/docker-configs/.env`:

```text
STATIC_GENERATION_TOKEN=<long random value>
```

The same value must be on both services. After changing either compose or that env file, recreate both containers:

```bash
docker compose \
  --env-file /opt/docker-configs/.env \
  -f /opt/apps/compose.yaml \
  up -d --no-deps --build quantum-prerender
docker compose \
  --env-file /opt/docker-configs/.env \
  -f /opt/apps/compose.yaml \
  up -d --no-deps --force-recreate quantum
```

## Change the public site

Deploy a new public build to `/var/www/quantum/public` when React code, assets, or the shell change. The build must include `app-shell.html`. Keep the directory owned by `webdeploy` (`1000:983`); the renderer runs as that user and will not update directories it cannot write, such as `seo-test`.

A content-only CMS change does not need a new public build. Use **Regenerate Cached Pages**.

## Stop the renderer

This leaves the existing HTML in place:

```bash
docker compose \
  --env-file /opt/docker-configs/.env \
  -f /opt/apps/compose.yaml \
  stop quantum-prerender
```

To return to the previous Quantum application, restore `/opt/apps/quantum/application.jar.backup-*` and recreate the Quantum container with the commands above. Leave the `cms_static_generation_jobs` and `cms_static_generation_results` tables in place.

## Local development

```bash
cd gossamercms-static-renderer
npm install
STATIC_GENERATION_TOKEN=dev-token \
PUBLIC_ROOT=/absolute/path/to/the/public/build \
CMS_API_URL=http://127.0.0.1:8080/api1.0 \
CALLBACK_BASE_URL=http://127.0.0.1:8080/api1.0 \
PUBLIC_ORIGIN=https://quantumunit.com \
npm start
```

`PUBLIC_ROOT` must contain `app-shell.html`. Quantum's local default token is `dev-token`, and its default worker URL is `http://127.0.0.1:8095`.
