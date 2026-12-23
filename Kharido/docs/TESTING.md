# Verification guide

Use an isolated store and fictional data. Neither the browser test nor the Java payment tests need a real gateway account.

## Automated tests

1. Run `mvn test` from the Kharido directory with JDK 21. The suite starts disposable H2 databases in PostgreSQL compatibility mode. Flyway creates the tables and data.
2. Run `sh build.sh` or the Windows build commands in the README. Set ADMIN_PASSWORD in the terminal and start `java -jar target/kharido-1.0.jar` with a fresh working directory or separate database.
3. In a second terminal, set the same ADMIN_PASSWORD. Install Playwright and its Chromium browser, then run the browser scenario.

```sh
python -m pip install playwright
python -m playwright install chromium
python tests/browser.py
```

BASE_URL defaults to http://localhost:8080. CHROMIUM optionally points to an existing executable. Keep the initial coupon enabled and retain the sample listings for this scenario. It creates a new account and orders, writes a review, uploads an image and archives a test product. Never run it against a live store.

| Suite | Coverage |
|---|---|
| StoreTest | Race for the last unit, duplicate checkout, ownership and stock restoration, rollback, category inference, budget, session CSRF and account revocation, pricing and access, price mismatch |
| PaymentTest | Invalid then valid signed confirmation, replay, paid cancellation and refund, failed webhook replay, expired reservation followed by a capture, wrong amount |
| tests/browser.py | Search typo, advice, compare, wishlist, option and quantity changes, registration, login, address, coupon, COD, PDF response, cancellation, Buy now, staff transitions, review, return, refund receipt, mobile admin upload, edit and archive |

The payment tests use a Spring test-only gateway adapter. The adapter returns local fixtures for remote HTTP operations, but uses the same signature verification routine and business transactions. It is absent from the executable JAR. Real provider behavior needs a separate sandbox run.

## Manual checks

- **Concurrent carts.** Create an item with one option and one unit. Place it in two different accounts' carts. Submit both. Confirm that only one order can commit, the stock never drops below zero and cancellation restores exactly one unit.
- **Online holds.** With test keys, abandon checkout after creating a reservation. Watch reserved stock and let the scheduler expire it. Attempting to pay a cancelled order cannot reactivate it. A late captured transaction requires a refund. Verify the webhook delivery log at the provider.
- **Cash returns.** Deliver, request a return and acknowledge physical receipt as staff. Check a single restock and point reversal. Only record completed COD refunds after external payment.
- **Customer separation.** A customer cannot access another buyer's detail or invoice. Grant and then revoke a staff role with the bootstrap administrator. Reauthentication is required after a role change.
- **Catalog.** Create an image, category and brand, update a listing, change its stock and toggle a sale. Archive it and ensure historical orders still show the original name and price. Try an invalid file format. Uploads are limited to JPEG and PNG at most 3 MB and eight megapixels.
- **Responsive UI.** Check the 360 px, 390 px, 820 px and desktop layouts. Swipe category navigation and rails, toggle the theme and compare the product gallery with the selected variant.
- **External services.** Use a dedicated SMTP inbox, authorized Twilio receiver, Google test client and trusted Ollama instance. Inspect pending delivery events and server logs without logging provider secrets.
