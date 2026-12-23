# Kharido implementation report

## Original application and upgrade strategy

The original Java 21 and Spring Boot 3.5.16 application used Spring JDBC, four tables, React 19 and a single drawer-driven screen. It supported BCrypt login, CSRF, simple recommendations, transactional ordering and stock restoration. Browser-only storage was cleared at logout. Checkout simulated payment, orders had limited states, and the schema could not distinguish a hold from a sale.

The upgrade retains this application, its data, account hashes, product IDs, Spring sessions, inventory locking strategy, local intent classifier and optional Ollama connection. Versioned migrations extend the original model. Source modules separate catalog, accounts, payment adapter, orders, invoice generation, notification delivery and the responsive React experience.

## What works

| Area | Implementation and scope |
|---|---|
| Storefront | Responsive light and dark layouts, custom Kharido mark, three campaign banners, live flash-deal countdown, categories, filters, autocomplete, sorting, comparison and recently viewed rails. New stores start with 50 listings. |
| Product detail | Gallery where assets exist, SKU labels and quantities, specifications, recommendations, rating breakdown by review sentiment and delivery estimate. Cart quantities and prices are rechecked on the server. Some items offer a single photo or option. |
| Shopping | Guest storage merges into the signed-in database basket and wishlist. Option changes, move from wishlist, Buy now, multiple addresses, coupon eligibility, rewards and delivery estimates are implemented. |
| Accounts | Registration, sign-in, profile, in-app notifications, customer and staff authorization, referrals and password reset. SMTP, Google and SMS require configuration. |
| Orders | Customer-scoped history and detail, printable PDF download, event timeline, live refresh, cancellations, delivered-purchase reviews, return requests, receipt-based COD refunds and test gateway refunds. |
| Payments | COD and an opt-in Razorpay test adapter with server-created provider orders, signed callbacks, provider fetch, verified webhooks, replay protection and refund reconciliation. Provider availability determines which hosted instruments appear. No credentials are embedded. |
| Inventory | Customer retry key, server-generated order UUID, product locks in ascending order and conditional stock updates within one JDBC transaction. Pending online holds expire after 15 minutes. Expiry, cancellation and failed payment restore availability once. Late captures enter refund review. |
| Discovery | Local text ranking and inferred category, budget bounds, approximate token matching, optional semantic reranking with Ollama, generated explanations with local fallback and recent-history personalization. Co-purchases come from order data. Unavailable methods fall back to explicitly labeled related items. |
| Reviews | Extractive summaries rank representative positive and negative comments by repeated vocabulary. Four and five stars are positive, one and two are negative. Seed reviews are labeled. Only delivered buyers can submit verified reviews. |
| Administration | Customer access controls, customer order search, order transitions, stock, bulk archival and restoration, upload validation and image re-encoding, taxonomy management, coupon and campaign settings. Archival preserves references and returns. |
| Analytics | Delivered revenue and average value, recent sales chart, repeat buyers, stock, status counts and bestsellers. The seven-day forecast weights the latest week at 70% and the preceding three-week mean at 30%. No historical orders means no sales forecast. |
| Engineering | H2 and PostgreSQL, four Flyway migrations, Redis trend caching, WebSocket invalidations, scheduled expiry and notifications, local rate limits, optional structured logs, OpenAPI, Docker and CI. |

## Verification evidence

- Java release build completed with 12 passing tests, zero failures, zero skipped. Four tests used local gateway fixtures. See [test cases](TESTING.md).
- A separate copy of the original H2 database migrated successfully through the marketplace and catalog migrations. A new H2 installation and PostgreSQL 17 both applied the final index migration.
- The packaged app passed a Chromium run against PostgreSQL and Redis covering registration, checkout, invoice PDF, cancellation, delivery, rating, return, manual refund recording and inventory image management. The Redis trend key contained the viewed product IDs.
- Additional browser checks exercised category creation, coupon creation, sorting, filters, gallery and dark mode. Desktop, tablet and mobile checks included 1440, 820, 390 and 360 px widths.
- The small Docker runtime image started and served the storefront and a 20-item API page. Compose configuration validated. This workspace ran out of Docker layer space while unpacking Maven for the full multi-stage build, so that build and full Compose start remain unverified.
- No external payment, message, Google identity, hosted CI job or cloud deployment was executed. No throughput, recommendation accuracy or production readiness claim is made.

## Limits to address before real commerce

1. Test keys only. No live settlements, bank transfers, carrier APIs or real shipments. A staff action records COD collection and a reference records an external refund. Test real provider timing, dispute handling, recovery and reconciliation before accepting money.
2. Shipping uses a ₹999 threshold after rewards and a ₹59 fee. The displayed tax is an illustrative inclusive 18% estimate. The PDF is a portfolio receipt using a Latin font, not a compliant GST document. Replace the sample tax, invoice, PIN and delivery rules with authoritative services.
3. Single-instance sessions, socket broadcasting and scheduled jobs assume one server. Add identity verification, production rate limits, shared job coordination, robust retry and reconciliation, monitoring and load tests before scaling. Promotional timers reflect database deadlines and local device time. Checkout uses server pricing.
4. Full catalog loading supports client filtering for this sample size. The API also offers paginated reads. At scale move filtering, vector indexing and reporting to dedicated queries and use object storage for images. Per-product variant prices are shared. No separate SKU price overrides are present.
5. Generative AI, embeddings and messaging are optional. Local classification uses a small English vocabulary. Review summaries are extractive. Forecasting is a transparent baseline. There is no guarantee of relevance or forecast accuracy.
6. Keep the store private for a demonstration. Replace sample data, obtain image permissions and review security, fraud, privacy, tax and payment requirements before public operation.
