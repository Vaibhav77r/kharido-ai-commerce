# Run and deploy Kharido

## Configuration

Copy `.env.example` to `.env` for Docker Compose. The standalone JAR reads process environment variables. It does not parse .env files. Leave unused integrations unset. A fresh local store runs without external services.

| Variable | Purpose |
|---|---|
| ADMIN_PASSWORD | Enables the bootstrap username admin. Choose a unique password of 12–72 ASCII characters. Only this account can change member roles. |
| DB_URL, DB_USER, DB_PASSWORD | JDBC connection. Local H2 defaults to a file relative to the working directory. Compose sets PostgreSQL host and username. |
| SECURE_COOKIES | Set true behind HTTPS. Keep false for local HTTP. |
| LOG_FORMAT | Set ecs for structured application logs. |
| REDIS_URL | Optional trend cache. Example redis://localhost:6379. Use rediss for secure managed connections. |
| RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET, RAZORPAY_WEBHOOK_SECRET | Three distinct Razorpay test settings. Checkout only accepts an rzp_test_ key. |
| STRIPE_SECRET_KEY, STRIPE_WEBHOOK_SECRET | Stripe Test Mode (no Indian PAN required). Strictly accepts `sk_test_` keys and verifies `Stripe-Signature` HMAC-SHA256 webhooks at `/api/payments/stripe/webhook`. |
| OLLAMA_URL, OLLAMA_MODEL, EMBED_MODEL | Optional Ollama origin, generation model and embedding model. |
| GEMINI_API_KEY, GEMINI_MODEL | Optional Google Gemini API key (highest AI priority, defaults to `gemini-3.5-flash-lite`). |
| OPENAI_API_KEY, OPENAI_BASE_URL, OPENAI_MODEL | Optional OpenAI-compatible chat completions API (`gpt-4o-mini` default). |
| RESEND_API_KEY, RESEND_FROM | Optional Resend API email delivery (preferred over SMTP when set). |
| CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET | Optional Cloudinary image upload backend (falls back to database PNG storage). |
| GOOGLE_MAPS_API_KEY | Optional Google Geocoding API key for PIN code lookup (falls back to key-free India Post PIN lookup). |
| SHIPROCKET_EMAIL, SHIPROCKET_PASSWORD, SHIPROCKET_PICKUP_PIN | Optional Shiprocket API credentials for live courier serviceability & AWB tracking. |

## Local `.env` auto-loading

`EnvLoader` automatically reads `.env` from the working directory (or `Kharido/.env`) before Spring Boot starts. Real OS environment variables always take precedence over `.env` values.

## Live Razorpay webhooks on localhost

Use Cloudflare Tunnel (or ngrok) to expose your local port over HTTPS:

```sh
cloudflared tunnel --url http://localhost:9095
```

Copy the printed `https://...trycloudflare.com` URL and register `https://<tunnel>/api/payments/webhook` in the Razorpay Test Dashboard with events `payment.captured`, `payment.failed`, `refund.processed`, and `refund.failed`.

## One-click cloud deployment (Render)

1. Push the repository to GitHub (never commit `.env`).
2. In Render, choose **New → Blueprint** and select the repo — it reads [render.yaml](../render.yaml) to provision PostgreSQL, Redis/KeyValue, and the Docker web service.
3. Set `DB_URL` in JDBC format (`jdbc:postgresql://<host>:5432/kharido?sslmode=require`) and add any optional API keys (`GEMINI_API_KEY`, `RAZORPAY_KEY_*`, `RESEND_API_KEY`, `CLOUDINARY_*`, `SHIPROCKET_*`).
| GOOGLE_CLIENT_ID | Public Google Identity Services web client ID. |
| SMTP_HOST, SMTP_PORT, SMTP_USER, SMTP_PASSWORD, SMTP_FROM | Authenticated SMTP with required STARTTLS for reset codes and notifications. Port defaults to 587. |
| TWILIO_SID, TWILIO_TOKEN, TWILIO_FROM | Optional SMS for accounts that enter an opted-in +91 mobile number. |

## Docker Compose

1. Install Docker with the Compose plugin. Copy the environment template, set the admin and database passwords, then run the following from the project folder.

```sh
docker compose up --build -d
docker compose logs -f app
```

2. Visit [the store](http://localhost:8080). Run `docker compose down` to stop. The named PostgreSQL volume persists. Changing DB_PASSWORD after first initialization also requires a corresponding database password change.
3. To use an AI server from Compose, provide an address reachable inside the app container. Container localhost is the app itself.

## Razorpay test checkout

1. Use a Razorpay **test** account and generate its test key pair. Enable automatic capture. Keep both secrets in server configuration. The browser receives only the public key, provider order ID, currency and amount.
2. Configure a publicly reachable HTTPS webhook ending in `/api/payments/webhook`. Enable payment.captured, payment.failed, refund.processed and refund.failed. Use a unique webhook secret matching RAZORPAY_WEBHOOK_SECRET. Ensure the proxy preserves the raw body and X-Razorpay-Signature and X-Razorpay-Event-Id headers.
3. Restart the server. Sign in as a customer, select Razorpay test mode and reserve an order. Open the payment action on the resulting order. UPI, cards, net banking and wallets are selected within Razorpay. Availability depends on the test account, device and provider rules.
4. Use the provider's [test payment instruments](https://razorpay.com/docs/payments/payments/test-card-details/). Never enter a real card or UPI PIN. Verify the resulting status in both dashboards.
5. The backend validates the checkout signature against its stored provider order ID and fetches the payment. It requires the expected captured status, amount, order ID and INR currency. Signed webhooks can reconcile a closed browser. A client callback or modal dismissal alone cannot confirm payment. A valid failed event releases inventory. Abandoned holds expire after 15 minutes plus the scheduler interval.
6. Cancel a captured order or receive a return. Admins use **Process or check test refund** to request a full refund and reconcile it. Pending provider refunds remain unconfirmed until processed. For cash returns, first complete the refund outside Kharido, then record the actual receipt. The application does not send cash.

The system deliberately rejects live gateway keys. No real settlement is enabled. Provider token references are stored only when supplied in a verified payment. Kharido displays a masked reference. Reuse and consent are controlled by hosted checkout. There is no local card vault.

## Optional features

- **Ollama.** Start the service, pull a chat model with `ollama pull llama3.2:3b`, then `ollama pull nomic-embed-text`. Use OLLAMA_URL=http://localhost:11434, OLLAMA_MODEL=llama3.2:3b and EMBED_MODEL=nomic-embed-text. The embedding endpoint receives the question and catalog text. The generation prompt receives up to three live items. Do not include private details. Only use a trusted endpoint. The local ranker remains available on timeout.
- **Google.** Create a Google OAuth web client. Register the exact JavaScript origin, including the local port. Set GOOGLE_CLIENT_ID and restart. The server validates ID tokens via Google's tokeninfo endpoint and requires matching audience, issuer, expiry and a verified email. For high volume, migrate to the supported Google verification library and account linking with stable subject IDs.
- **Mail and SMS.** Verify your SMTP sender. Use authorized test recipients. Email reset codes expire after 15 minutes and are stored as hashes. Orders create in-app notifications immediately. The background job retries external delivery up to four times. A downstream failure can cause a duplicate notification. Configure Twilio only with a permitted sender and appropriate local consent and template approvals. External services may charge for delivery.

## Deployment checklist

- Build with `sh build.sh` or `docker build -t kharido .`. The application serves React and JSON on the same port, default 8080. Set PORT through `SERVER_PORT` if required by your host.
- Run **one** app instance behind an HTTPS reverse proxy with WebSocket support at /updates. Forward the correct origin and host. Protect the OpenAPI UI, restrict public ingress and set rate limits at the edge. Do not trust arbitrary forwarded headers. Use sticky or shared sessions and distributed event delivery before adding replicas.
- Use a private managed PostgreSQL database with backups and TLS, plus a restricted account. Supply secrets through the hosting platform. Enable SECURE_COOKIES and LOG_FORMAT=ecs. Configure a startup probe against GET /api/products?page=0&size=1. Never serve a writable project directory.
- Back up existing data before migrating. For H2 stop the app before copying data/store.mv.db. For PostgreSQL take a consistent snapshot. Flyway targets a clean database or the original four-table Kharido schema. Rehearse migrations on a copy. Roll back by restoring a matching backup and the previous JAR.
- CI runs Maven and a browser workflow with PostgreSQL and Redis. A manual GitHub Actions workflow dispatch also builds and publishes a revision-tagged image in GHCR. Check registry permissions first. Deployment to a specific host remains a separate operation.

## Smaller container build

If building all Java and Node stages inside Docker is too heavy, first run `sh build.sh` outside Docker. Alternatively put the downloaded Kharido.jar in a new target directory as kharido-1.0.jar. Build from the project root with the target directory as context.

```sh
docker build -f Dockerfile.runtime -t kharido:runtime target
docker run --rm -p 127.0.0.1:8080:8080 -e 'DB_URL=jdbc:h2:mem:demo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE' kharido:runtime
```

That example uses a disposable database. For persistent use, configure an external PostgreSQL connection. The runtime image uses a non-root account and exposes port 8080. Never rely on its temporary filesystem for order data.
