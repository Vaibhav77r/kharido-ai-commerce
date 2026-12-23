# Kharido — AI-Powered E-Commerce & Order Management Platform

A production-structured, full-stack marketplace built with **Java 21, Spring Boot 3.5, Spring JDBC, Flyway, PostgreSQL / H2, Redis, WebSockets, Apache PDFBox, React 19, and Vite 7**.

> **Demo Notice:** This platform runs in sandbox/demonstration mode. Payments strictly accept Razorpay **test** keys (`rzp_test_`) and cannot settle live charges or ship physical goods.

![Kharido homepage](storefront.png)

[Mobile view](docs/mobile.png) · [Admin console](docs/admin.png) · [API reference](docs/API.md) · [Deployment guide](docs/DEPLOY.md) · [Feature report](docs/REPORT.md) · [Test plan](docs/TESTING.md)

---

## Key Features

### Modern Storefront & Design System
- Two-tier **Obsidian Navy & Kharido Blaze Orange** navigation bar with integrated category-scoped search, live product autocomplete, sticky Mega Menu, and dark/light theme switch.
- Full-bleed hero carousel paired with a **4-card Bento category grid**, active coupon ribbon (click to copy), Flash Deals countdown timer, Shop-by-Category tiles, curated department spotlights, and multi-column footer with live newsletter signup.
- Rich **skeleton loading grids**, React **Error Boundary**, code-split **lazy-loaded Admin console**, smooth micro-interactions, and an ergonomic **mobile bottom navigation bar**.

### Complete End-to-End Shopping
- Product discovery across categories, subcategories, brands, price bounds, ratings, flash deals, sorting, and fuzzy typo-tolerant search.
- Product detail pages with image gallery, **click-to-zoom lightbox**, variant pills, live low-stock warnings, delivery PIN estimator, coupon preview, structured specification table, and frequently bought together recommendations.
- **Persistent Cart & Wishlist** (guest local storage merges cleanly on sign-in), free-delivery progress bar, Save for Later, and Move to Cart.
- **Multi-step Checkout** with visual stepper, multiple saved delivery addresses, **Standard vs Express shipping selection**, coupon engine (with percentage, minimum spend, max discount cap & usage limits), loyalty points redemption, Cash on Delivery, and **Razorpay Test Mode** integration.

### Real Payment Gateway Integration (Razorpay Test Mode)
- Server-side order creation (`/api/orders/{id}/payment`), client checkout callback signature verification (`/api/orders/{id}/verify`), and provider fetch validation (status, amount in paise, currency, order ID).
- Signed webhook reconciliation (`/api/payments/webhook`) with idempotency log (`webhook_log`).
- Dedicated **Payment Transactions Ledger** (`payments` table) recording orders, captures, failures, expirations, and refunds.
- Strictly rejects live API keys (`rzp_live_`) — only `rzp_test_` keys are accepted.

### Order Management & Fulfillment
- Full lifecycle: `Pending → Confirmed → Processing → Packed → Shipped → Out for Delivery → Delivered` plus `Cancelled`, `Return requested`, `Refund Initiated`, and `Refunded`.
- **Order Tracking Timeline** with exact event timestamps, estimated delivery dates, carrier & tracking numbers, **One-Click Reorder**, and **styled Tax Invoice PDF generation** via Apache PDFBox.

### AI-Powered Commerce Features
- **AI Shopping Assistant (`/api/advice`)**: Multi-provider backend supporting **Google Gemini** (`GEMINI_API_KEY`), **OpenAI-compatible APIs** (`OPENAI_API_KEY`), **Ollama** (`OLLAMA_URL`), with automatic transparent fallback to **Hybrid TF-IDF + Naive Bayes + Damerau-Levenshtein fuzzy search + budget parsing**.
- **AI Product Comparison (`/api/advice/compare`)**: Side-by-side matrix highlighting Best Value, Top Rated, and Lowest Price with LLM-powered verdict when configured.
- **Review Sentiment Analysis & Summarization (`/api/products/{id}/summary`)**: Star breakdown histogram, positive/neutral/negative sentiment classification, extracted pro/con keyword tags, verified buyer filtering, and helpful votes.
- **Personalized Recommendations**: Client + server co-purchase (`order_lines`) and recency-weighted browsing similarity ranking.

### Executive Operations Console (`/admin`)
- Collapsible sidebar navigation with live **KPI Cards**, **interactive SVG Revenue & Orders Area Chart** (7d / 30d), Category Revenue bars, Order Status distribution, and **7-Day Demand Forecast**.
- Full management modules: **Inventory** (bulk Archive/Restore/configurable % Flash Sale + Cloudinary or DB image upload), **Orders** (status transitions, carrier tracking & CSV export), **Payment Transactions Ledger**, **Review Moderation**, **Abandoned Carts Recovery**, **Customers & RBAC** (`CUSTOMER`, `STAFF`, `SELLER`, `ADMIN`), **Taxonomy**, **Enhanced Coupons**, **Audit Logs**, and **System Integrations & Health**.

### Security & Production Engineering
- BCrypt password hashing, constant-time `ADMIN_PASSWORD` verification (`MessageDigest.isEqual`), CSRF protection, session revision invalidation on role change or password reset, email verification workflow (when SMTP/Resend configured), and security headers (`CSP`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`, `X-Content-Type-Options`).
- Bounded sliding-window per-IP rate limiter emitting `X-RateLimit-*` headers and CSV formula-injection protection.
- Persistent `audit_logs` table for security and admin events, plus `/api/health` readiness endpoint.

---

## Quick Start (Windows PowerShell)

```powershell
# 1. Build frontend into Spring static resources
cd web
npm ci
npx vite build --outDir ../src/main/resources/static --emptyOutDir
cd ..

# 2. Run tests & package JAR
mvn clean package

# 3. Start the server (set ADMIN_PASSWORD to unlock /#admin)
$env:ADMIN_PASSWORD = 'replace-with-strong-password-12+'
java -jar target/kharido-1.0.jar
```

Open [http://localhost:8080](http://localhost:8080) · Swagger UI: [http://localhost:8080/docs](http://localhost:8080/docs) · Health: [http://localhost:8080/api/health](http://localhost:8080/api/health)

### Quick Start (macOS / Linux)

```sh
sh build.sh
export ADMIN_PASSWORD='replace-with-strong-password-12+'
java -jar target/kharido-1.0.jar
```

### Docker Compose (PostgreSQL 17 + Redis 7)

```sh
cp .env.example .env
# Edit .env with unique DB_PASSWORD and ADMIN_PASSWORD (plus any optional API keys)
docker compose up --build
```

---

## Architecture

![Kharido system architecture](docs/architecture.svg)

| Layer | Technology |
|---|---|
| Frontend | React 19, Vite 7, Lucide Icons, local Inter & Plus Jakarta Sans Variable fonts |
| Backend | Java 21, Spring Boot 3.5.16, Spring JDBC, Spring Security, WebSockets |
| Database | PostgreSQL 17 (production / Compose), H2 PostgreSQL-mode (local zero-config), Flyway `V1`–`V5` |
| Caching | Redis 7 (optional trending rankings cache via `REDIS_URL`) |
| Payments | Razorpay Test Mode SDK + server-side HMAC-SHA256 verification + webhooks |
| AI | Gemini / OpenAI-compatible / Ollama + local TF-IDF, Naive Bayes & fuzzy search fallback |
| Email / Storage | Resend API or SMTP STARTTLS, optional Cloudinary image uploads, optional Twilio SMS |
| PDF & API Docs | Apache PDFBox 3.0.5, SpringDoc OpenAPI / Swagger UI 2.8.13 |

---

## Database Schema Migrations

Flyway applies versioned migrations automatically:
- `V1__original.sql` — Initial schema and 12 core listings
- `V2__marketplace.sql` — Accounts, addresses, variants, photos, reviews, coupons, orders, events, webhook log
- `V3__assortment.sql` — Expanded 50-product catalog with images, variants & sample reviews
- `V4__reporting_indexes.sql` — Performance & reporting indexes
- `V5__platform_upgrade.sql` — Roles & email verification, subcategories, configurable flash sale %, payment transaction ledger (`payments`), persistent `audit_logs`, abandoned cart reminders, review sentiment & moderation, enhanced coupons, newsletter subscribers

![Database relationships](docs/schema.svg)

---

## Testing

```powershell
mvn test
```

- `StoreTest` (8 tests): concurrency race for final stock unit, idempotent retries, rollback, intent classification, budget search, CSRF & session revocation, snapshots & pricing verification
- `PaymentTest` (4 tests): HMAC signature validation, replay protection, paid cancellation & refunds, webhook failure replay, reservation expiry then late capture, amount mismatch rejection
- `PlatformTest` (4 tests): `/api/health`, newsletter signup & dedupe, review sentiment summary & AI compare, Express shipping & coupon `max_discount` cap, PDF invoice generation, one-click reorder, shipping tracking, analytics, payment ledger, audit logs, CSV export, review moderation, and loyalty points clamping
- `tests/browser.py`: End-to-end Playwright Chromium workflow across desktop & mobile viewports

---

## External Credentials & Configuration

See [.env.example](.env.example) and [docs/DEPLOY.md](docs/DEPLOY.md) for full configuration instructions covering:
- `RAZORPAY_KEY_ID` (`rzp_test_...`), `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`
- `GEMINI_API_KEY` or `OPENAI_API_KEY` (+ optional `OPENAI_BASE_URL` / `OPENAI_MODEL`) or `OLLAMA_URL`
- `RESEND_API_KEY` or `SMTP_*`
- `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`
- `GOOGLE_CLIENT_ID`
- `TWILIO_SID`, `TWILIO_TOKEN`, `TWILIO_FROM`
- `REDIS_URL`

---

## Deployment

- **Full-stack container**: `docker compose up --build -d` (PostgreSQL 17 + Redis 7 + App)
- **Cloud hosting**: Deploy the JAR/container to Render, Railway, Fly.io, or AWS ECS with Managed PostgreSQL and Redis; configure `SECURE_COOKIES=true` and `LOG_FORMAT=ecs` behind HTTPS.
- **CI/CD**: GitHub Actions workflow in `.github/workflows/build.yml` runs Maven build, PostgreSQL + Redis service containers, Playwright E2E test, and optional GHCR image push.
