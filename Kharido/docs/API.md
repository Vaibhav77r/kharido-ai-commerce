# Kharido API

Run the app and open [Swagger UI](http://localhost:8080/docs) or the [OpenAPI JSON](http://localhost:8080/v3/api-docs). The bundled [schema snapshot](openapi.json) uses the development server as a relative origin. Paths below are relative to `/api`.

## Identity and requests

Use a same-origin browser session. GET `/session` creates a cookie and supplies a masked CSRF token. Send that cookie and the token in `X-CSRF-TOKEN` on POST requests, including sign-in. Refresh the session response after login or logout. The provider webhook uses a separate signature and is the only CSRF exclusion. Send JSON unless an endpoint says otherwise. Use rolling test data, not real addresses.

```js
// Run in the console on your own local Kharido page.
const session = await fetch('/api/session').then(r => r.json())
const ask = await fetch('/api/advice', {
  method: 'POST',
  headers: {'Content-Type':'application/json','X-CSRF-TOKEN':session.token},
  body: JSON.stringify({query:'laptop for programming under ₹60,000'})
})
console.log(await ask.json())
```

The API uses 400 for invalid data, 401 for missing or invalidated sessions, 403 for access or signature failures, 404 for unknown orders, 409 for stock conflicts or duplicate registrations, 429 for local throttling and 502 for payment provider transport errors. CSRF errors may have an empty body. Treat a timeout after POST as indeterminate. Retry with the original order key.

| Method and path | Scope | Purpose or input |
|---|---|---|
| GET /session | Public | email, role flags, token and provider availability |
| POST /register | Public | email, password, optional referral |
| POST /login | Public | email and password, or username admin and bootstrap password |
| POST /signout | Session | Invalidate server session |
| POST /google | Public | Google Identity Services ID credential in credential |
| POST /reset | Public, SMTP required | First email, then token and new password |
| GET /products | Public | Active items and options. Supply page starting at 0 and size 1–100 for pagination |
| GET /products/{id}/reviews | Public | Rating, author, text and verified flag |
| POST /products/{id}/reviews | Delivered buyer | stars 1–5 and body up to 800 characters. Replaces own review |
| GET /offers | Public | Active coupons with minimum spends and expiry |
| GET /images/{key} | Public | Validated uploaded image as PNG |
| GET /together/{id} | Public | Up to five co-purchased product IDs |
| GET /trends | Public | Product IDs ranked by distinct visitors in the last seven days |
| POST /advice | Public | query up to 399 characters. Returns answer, mode and picks |
| GET /me | Customer | Profile, saved data, notifications, recent visits, purchases and masked payment references |
| POST /me | Customer | name and optional mobile string, e.g. an opted-in +91 number |
| POST /addresses | Customer | label, location, pin, phone and optional existing id |
| POST /addresses/{id}/delete | Customer | Delete only an address belonging to this account |
| POST /saved | Customer | Replace lines and likes. Likes are product IDs |
| POST /visit/{id} | Customer | Store most recent viewing time |
| POST /seen | Customer | Mark own notifications as read |
| POST /quote | Customer | Server-computed totals for lines, coupon and points |
| POST /orders | Customer | Create or replay checkout. Returns server order id |
| GET /orders | Customer or staff | Personal orders or staff-wide list with nested lines and events |
| GET /orders/{id} | Owner or staff | Full receipt, payment and event history |
| GET /orders/{id}/invoice | Owner or staff | PDF for a non-pending order |
| POST /orders/{id} | Owner or staff | status. Owner may cancel before shipment. Staff advance one step or accept a requested return |
| POST /orders/{id}/return | Owner | reason for a delivered order |
| POST /orders/{id}/payment | Owner | Start or reuse a pending Razorpay order. Returns order_id, public key, amount in paise and currency |
| POST /orders/{id}/verify | Owner | razorpay_order_id, razorpay_payment_id and razorpay_signature |
| POST /payments/webhook | Provider | Original request bytes, X-Razorpay-Signature and X-Razorpay-Event-Id |
| GET /admin | Staff | Full catalog including archived products, taxonomy, customers and coupons |
| POST /admin/products | Staff | name, category, brand, details, specs, price, mrp, deadline, images, variants and optional id |
| POST /admin/images | Staff | multipart field file. JPEG or PNG up to 3 MB and 8 megapixels |
| POST /stock/{id} | Staff | stock for a single-option product. Edit multi-option stock through products |
| POST /admin/taxonomy | Staff | type brand or category, name, optional rename. Empty rename deletes an unused entry |
| POST /admin/bulk | Staff | ids, action Archive, Restore, Sale or End sale, optional deadline in UTC ISO format |
| POST /admin/coupons | Staff | code, percent, minimum, expires, active |
| POST /admin/refunds/{id} | Staff | Empty object for Razorpay, or reason holding an external receipt for COD |
| POST /admin/access | Bootstrap admin | email, active, staff and optional role (CUSTOMER, STAFF, SELLER). Invalidates previous sessions |
| GET /health | Public | Live readiness check (DB, Redis, AI provider, storage, payments, uptime) |
| POST /newsletter | Public | Subscribe email to deal alerts |
| POST /verify-email | Customer | Verify account email with token (when mail provider configured) |
| POST /resend-verification | Customer | Send a fresh 24-hour email verification code |
| GET /products/{id} | Public | Single active product detail with variants and imagery |
| GET /products/{id}/summary | Public | Star histogram, sentiment distribution, pro/con keyword tags & summary |
| POST /products/{id}/reviews/{reviewId}/helpful | Public | Increment helpful vote count |
| GET /advice/status | Public | Active AI provider status (no secrets exposed) |
| POST /advice/compare | Public | ids (2–4 product IDs). Returns comparison verdict and category winners |
| POST /orders/{id}/reorder | Owner | Merge active in-stock items from a previous order back into cart |
| POST /admin/orders/{id}/shipping | Staff | carrier, trackingNumber and optional estimatedDelivery |
| GET /admin/orders/export | Staff | Formula-safe CSV export of all orders |
| GET /admin/transactions | Staff | Payment transaction ledger across COD, Razorpay & refunds |
| GET /admin/analytics | Staff | days (7 or 30). KPIs, daily series, category revenue & queue counts |
| GET /admin/low-stock | Staff | Active products at or below low-stock threshold |
| GET /admin/reviews | Staff | Recent reviews across catalog for moderation |
| POST /admin/reviews/{id} | Staff | action: hide, show or delete |
| GET /admin/abandoned-carts | Staff | Active member baskets with value & reminder counts |
| POST /admin/abandoned-carts/remind | Staff | email. Sends email if configured or logs skipped reminder |
| GET /admin/audit | Staff | Persistent security and admin audit trail |
| GET /admin/integrations | Staff | Boolean configuration status for external services (no secrets exposed) |

## Checkout example

Use a freshly generated UUID per logical purchase. Get current price and option labels from the catalog. Send the same lines, method, coupon and points to POST /quote, then include its total as expected when placing the order. The example uses the original keyboard listing on fresh defaults while the welcome coupon is active.

```json
{
  "key": "29efd128-8438-44ad-8eac-847711211c35",
  "lines": [{"product": 5, "label": "Standard", "qty": 1}],
  "address": "Home, 123 Sample Road, Example City, 400001",
  "method": "COD",
  "coupon": "KHARIDO10",
  "points": 0,
  "expected": 1980
}
```

Use method Razorpay for configured online test payments. A repeated key for the same owner returns the original ID, even if the body changes. A basket change must get a fresh key. All stored amounts are whole INR. Only Razorpay requests use paise.

## Lifecycle

Pending → Confirmed → Processing → Packed → Shipped → Out for Delivery → Delivered

COD starts at Confirmed with money due. A Razorpay order remains Pending until a server-verified capture. Cancellation is allowed through Packed. A paid cancellation moves through Cancelled into Refund Initiated. A delivered return is a request until staff receive it, then stock is restored and refund processing can begin. Refunded is terminal.

The same-origin WebSocket at `/updates` sends the string `refresh` after order commits. No order data travels in the broadcast. Clients re-fetch permitted resources and poll every 45 seconds as a fallback.
