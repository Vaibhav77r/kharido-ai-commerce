import React, { useState, useEffect, useRef } from "react";
import {
  ArrowRight,
  Minus,
  Plus,
  Trash2,
  Truck,
  Check,
  MapPin,
  ShieldCheck,
  Bell,
  ChevronRight,
  Download,
  RefreshCw,
  Banknote,
  Lock,
  CreditCard,
  CheckCircle2,
  Mail,
  Copy,
  Zap,
  RotateCcw,
  Tag,
  Heart,
} from "lucide-react";
import {
  useShop,
  api,
  script,
  Sheet,
  Mini,
  StatusPill,
  form,
  keyOf,
  money,
  date,
  dateTime,
  Empty,
} from "./core";

export function Auth() {
  const { panel, session, open, busy, run, signed, toast } = useShop();
  const google = useRef();
  const [sent, S] = useState(false);
  const reset = panel === "Reset password";
  const register = panel === "Register";

  useEffect(() => {
    if (!session.google || reset) return;
    const mount = () => {
      if (!google.current) return;
      window.google.accounts.id.initialize({
        client_id: session.google,
        callback: ({ credential }) =>
          run(async () => {
            await api("google", { credential });
            await signed();
          }),
      });
      window.google.accounts.id.renderButton(google.current, {
        theme: "outline",
        size: "large",
      });
    };
    if (window.google) mount();
    else
      script("https://accounts.google.com/gsi/client")
        .then(mount)
        .catch(() => toast("Google sign-in unavailable", true));
  }, []);

  return (
    <Sheet title={panel}>
      <div className="authLead">
        <p>
          {reset
            ? "A one-time reset code will be sent to your account email."
            : register
              ? "Create your Kharido account to sync your cart, wishlist, rewards, and orders."
              : "Sign in to track orders, download invoices, and manage your account."}
        </p>
      </div>
      <form
        onSubmit={(e) => {
          const data = form(e);
          run(async () => {
            if (reset) {
              await api("reset", data);
              if (sent) {
                open("Sign in");
                toast("Password changed");
              } else {
                S(true);
                toast("If registered, check your inbox for a code.");
              }
              return;
            }
            await api(register ? "register" : "login", data);
            await signed();
          });
        }}
      >
        {!sent ? (
          <label>
            Email{!register && !reset ? " or admin username" : ""}
            <input
              name="email"
              type={register || reset ? "email" : "text"}
              autoComplete="username"
              required
              maxLength="150"
            />
          </label>
        ) : (
          <label>
            Reset code
            <input name="token" key="reset-code" required />
          </label>
        )}
        {(!reset || sent) && (
          <label>
            {reset ? "New password" : "Password"}
            <input
              type="password"
              name="password"
              autoComplete={register || reset ? "new-password" : "current-password"}
              required
              minLength="8"
              placeholder="At least 8 characters"
            />
          </label>
        )}
        {register && (
          <label>
            Referral code (optional)
            <input name="referral" placeholder="Earn bonus rewards on delivery" />
          </label>
        )}
        <button className="btn" disabled={busy}>
          {reset ? (sent ? "Change password" : "Send code") : panel}
        </button>
        {!register && !reset && session.mail && (
          <button type="button" className="sub" onClick={() => open("Reset password")}>
            Forgot password?
          </button>
        )}
        <button
          type="button"
          className="link"
          onClick={() => open(register || reset ? "Sign in" : "Register")}
        >
          {register || reset ? "Back to sign in" : "Create account"}
        </button>
      </form>
      <div ref={google} className="googleBox" />
      <div className="authTrust">
        <ShieldCheck size={15} />
        <small>BCrypt hashed passwords · CSRF protected · Session invalidation</small>
      </div>
    </Sheet>
  );
}

export function Basket() {
  const { lines, setline, byId, checkout, busy, go, like, likes } = useShop();
  const valid = lines.every(
    (l) => byId(l.product)?.variants.find((v) => v.label === l.label)?.stock >= l.qty,
  );
  const subtotal = lines.reduce((n, l) => n + (byId(l.product)?.price || 0) * l.qty, 0);
  const freeTarget = 999;
  const remaining = Math.max(0, freeTarget - subtotal);
  const progress = Math.min(100, (subtotal / freeTarget) * 100);

  return (
    <Sheet title={"Cart (" + lines.reduce((n, l) => n + l.qty, 0) + ")"}>
      {!lines.length ? (
        <Empty
          title="Your cart is empty"
          desc="Add products from deals or recommendations to start checkout."
        />
      ) : (
        <>
          <div className="freeShipMeter">
            <div className="between">
              <small>
                {remaining === 0 ? (
                  <b className="green">Unlocked FREE standard delivery!</b>
                ) : (
                  <>Add <b>{money(remaining)}</b> more for FREE delivery</>
                )}
              </small>
              <Truck size={15} />
            </div>
            <div className="meterTrack">
              <div style={{ width: `${progress}%` }} className={remaining === 0 ? "fullBar" : ""} />
            </div>
          </div>

          {lines.map((l) => {
            const p = byId(l.product);
            if (!p)
              return (
                <button key={keyOf(l)} className="outline full" onClick={() => setline(l, 0)}>
                  Remove unavailable product
                </button>
              );
            return (
              <Mini key={keyOf(l)} p={p}>
                <div className="between cartLineControls">
                  {p.variants.length > 1 ? (
                    <select
                      aria-label="Variant"
                      value={l.label}
                      onChange={(e) => setline(l, l.qty, e.target.value)}
                    >
                      {p.variants.map((v) => (
                        <option key={v.label} disabled={!v.stock}>
                          {v.label}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <small>{l.label}</small>
                  )}
                  <div className="quantity">
                    <button
                      aria-label="Decrease"
                      disabled={busy}
                      onClick={() => setline(l, l.qty - 1)}
                    >
                      <Minus />
                    </button>
                    {l.qty}
                    <button
                      aria-label="Increase"
                      disabled={busy}
                      onClick={() => setline(l, l.qty + 1)}
                    >
                      <Plus />
                    </button>
                  </div>
                  <button aria-label="Remove" className="iconSub" onClick={() => setline(l, 0)}>
                    <Trash2 size={16} />
                  </button>
                </div>
                {!likes.includes(p.id) && (
                  <button
                    className="saveLaterBtn"
                    onClick={() => {
                      like(p.id);
                      setline(l, 0);
                    }}
                  >
                    <Heart size={12} /> Save for later
                  </button>
                )}
              </Mini>
            );
          })}
          {!valid && (
            <p className="red">Some items are unavailable. Adjust your cart to continue.</p>
          )}
          <div className="cartFooter">
            <div className="between">
              <b>Subtotal</b>
              <h3>{money(subtotal)}</h3>
            </div>
            <small>Est. tax included. Apply coupons, rewards &amp; shipping speed at checkout.</small>
            <button className="btn full" disabled={!valid || busy} onClick={() => checkout()}>
              Checkout <ArrowRight size={17} />
            </button>
            <button className="outline full" onClick={() => go("wishlist")}>
              View wishlist ({likes.length})
            </button>
          </div>
        </>
      )}
    </Sheet>
  );
}

function Addresses({ chosen, select }) {
  const { me, run, busy, refresh, pin, pincode, toast } = useShop();
  const [editing, E] = useState(null);
  const [pinDraft, setPinDraft] = useState("");
  const [locDraft, setLocDraft] = useState("");
  const [lookingUp, setLookingUp] = useState(false);
  const addresses = me.addresses || [];

  useEffect(() => {
    if (editing) {
      setPinDraft(editing.pin || pin || "");
      setLocDraft(editing.location || "");
    } else if (!addresses.length) {
      setPinDraft(pin || "");
      setLocDraft("");
    }
  }, [editing, addresses.length]);

  const detectPin = async (code = pinDraft) => {
    if (!/^[1-9][0-9]{5}$/.test(code)) return;
    setLookingUp(true);
    try {
      const res = await api("address/pincode/" + code);
      if (res.found) {
        const suffix = [res.area, res.city, res.state].filter(Boolean).join(", ");
        setLocDraft((prev) => (prev.trim().length > 4 && prev.includes(res.city) ? prev : prev.trim() ? `${prev.trim()}, ${suffix}` : suffix));
        toast(`Detected ${res.city}, ${res.state} (${res.source})`);
      }
    } catch {
      // silent fallback
    } finally {
      setLookingUp(false);
    }
  };
  return (
    <>
      {addresses.map((a) => (
        <div className={"address " + (a.id === chosen ? "chosen" : "")} key={a.id}>
          <button
            className="left"
            disabled={!select}
            onClick={() => {
              select?.(a.id);
              pincode(a.pin);
            }}
          >
            {select && (a.id === chosen ? <CheckCircle2 size={18} /> : <MapPin size={18} />)}
            <span>
              <b>{a.label}</b>
              <p>
                {a.location} · {a.pin}
                <br />
                {a.phone}
              </p>
            </span>
          </button>
          <div className="row">
            <button className="link" onClick={() => E(a)}>
              Edit
            </button>
            <button
              className="sub"
              onClick={() =>
                run(async () => {
                  await api("addresses/" + a.id + "/delete", {});
                  await refresh();
                  E(null);
                })
              }
            >
              Remove
            </button>
          </div>
        </div>
      ))}
      {addresses.length > 0 && !editing ? (
        <button className="outline" onClick={() => E({})}>
          <Plus size={15} /> Add address
        </button>
      ) : (
        <form
          key={editing?.id || "new"}
          onSubmit={(e) => {
            const data = form(e);
            run(async () => {
              await api("addresses", { ...data, id: editing?.id });
              pincode(data.pin);
              const updated = await api("me");
              await refresh();
              select?.(
                updated.addresses.find(
                  (a) =>
                    a.location === data.location &&
                    a.pin === data.pin &&
                    a.phone === data.phone,
                )?.id,
              );
              E(null);
              toast("Address saved");
            });
          }}
        >
          <div className="fields">
            <label>
              Name or label
              <input
                name="label"
                required
                placeholder="Home"
                maxLength="32"
                defaultValue={editing?.label}
              />
            </label>
            <label>
              Mobile number
              <input
                name="phone"
                inputMode="numeric"
                pattern="[6-9][0-9]{9}"
                required
                defaultValue={editing?.phone}
                placeholder="10 digits"
              />
            </label>
          </div>
          <label>
            PIN code
            <div className="inline">
              <input
                name="pin"
                pattern="[1-9][0-9]{5}"
                inputMode="numeric"
                required
                value={pinDraft}
                onChange={(e) => {
                  const v = e.target.value.replace(/\D/g, "").slice(0, 6);
                  setPinDraft(v);
                }}
                placeholder="6-digit Indian PIN"
              />
              <button
                type="button"
                className="outline"
                disabled={lookingUp || pinDraft.length !== 6}
                onClick={() => detectPin(pinDraft)}
              >
                {lookingUp ? "Looking up…" : "Auto-fill"}
              </button>
            </div>
          </label>
          <label>
            Street, city and state
            <textarea
              name="location"
              minLength="8"
              maxLength="210"
              placeholder="Flat, locality, city, state"
              required
              value={locDraft}
              onChange={(e) => setLocDraft(e.target.value)}
            />
          </label>
          <div className="row">
            <button className="btn" disabled={busy}>
              Save address
            </button>
            {addresses.length > 0 && (
              <button type="button" className="outline" onClick={() => E(null)}>
                Cancel
              </button>
            )}
          </div>
        </form>
      )}
    </>
  );
}

export function Account() {
  const { session, me, run, refresh, busy, go, logout, toast } = useShop();
  const profile = me.profile || {};
  return (
    <div className="surfaceSection">
      <div className="between heading">
        <div>
          <h1>My account</h1>
          <small>
            {session.email} · {profile.role || session.role || "CUSTOMER"}
          </small>
        </div>
        <button className="outline" onClick={logout}>
          Sign out
        </button>
      </div>
      <div className="layout">
        <section className="column">
          <div className="box">
            <h2>Profile &amp; contact</h2>
            <form
              onSubmit={(e) => {
                const data = form(e);
                run(async () => {
                  await api("me", data);
                  await refresh();
                  toast("Profile saved");
                });
              }}
            >
              <label>
                Display name
                <input
                  name="name"
                  required
                  defaultValue={profile.display_name}
                  maxLength={80}
                />
              </label>
              <label>
                Order updates by SMS (optional)
                <input
                  name="mobile"
                  placeholder="+91 followed by 10 digits"
                  defaultValue={profile.mobile}
                />
              </label>
              <button className="btn" disabled={busy}>
                Save profile
              </button>
            </form>
          </div>

          {!session.root && (
            <div className="box">
              <div className="between">
                <h3>Email verification</h3>
                <StatusPill status={profile.email_verified ? "Verified" : "Pending"} />
              </div>
              {profile.email_verified ? (
                <p>Your email address is verified for account recovery and notifications.</p>
              ) : (
                <>
                  <p>
                    {session.mail
                      ? "Enter the verification token sent to your email or request a new code."
                      : "Email verification codes require SMTP_HOST or RESEND_API_KEY configuration. Demo checkout remains enabled."}
                  </p>
                  {session.mail && (
                    <form
                      onSubmit={(e) => {
                        const data = form(e);
                        run(async () => {
                          await api("verify-email", data);
                          await refresh();
                          toast("Email verified!");
                        });
                      }}
                    >
                      <div className="inline">
                        <input name="token" placeholder="Paste verification code" required />
                        <button className="btn" disabled={busy}>Verify</button>
                      </div>
                      <button
                        type="button"
                        className="link"
                        onClick={() =>
                          run(async () => {
                            await api("resend-verification", {});
                            toast("Verification email sent");
                          })
                        }
                      >
                        <Mail size={14} /> Resend code
                      </button>
                    </form>
                  )}
                </>
              )}
            </div>
          )}

          <div className="box">
            <h2>Delivery addresses</h2>
            <Addresses />
          </div>

          <div className="box">
            <h2>Payment references</h2>
            <p>
              Payment instruments stay with Razorpay. Saved tokenized references (when authorized)
              appear masked below.
            </p>
            {!me.references?.length && <small>No saved gateway references yet.</small>}
            {me.references?.map((x) => (
              <p className="refPill" key={x}>{x}</p>
            ))}
          </div>
        </section>

        <section className="column">
          <div className="box shortcuts">
            {session.admin && (
              <button onClick={() => go("admin")}>
                Admin console <ChevronRight size={16} />
              </button>
            )}
            <button onClick={() => go("orders")}>
              My orders &amp; invoices <ChevronRight size={16} />
            </button>
            <button onClick={() => go("wishlist")}>
              Saved wishlist <ChevronRight size={16} />
            </button>
            <button onClick={() => go("recent")}>
              Recently viewed <ChevronRight size={16} />
            </button>
          </div>

          {!session.root && (
            <div className="insight loyaltyCard">
              <small>KHARIDO REWARDS</small>
              <h2>{profile.points || 0} points</h2>
              <p>
                Earn 1 point per ₹100 delivered (worth ₹1 at checkout). Share your referral code
                to earn 25 points on every friend’s delivered order.
              </p>
              <button
                className="copyCodeBtn"
                onClick={() => {
                  navigator.clipboard?.writeText(profile.referral || "").catch(() => {});
                  toast("Referral code copied");
                }}
              >
                <code>{profile.referral}</code>
                <Copy size={14} />
              </button>
            </div>
          )}

          <div className="box">
            <div className="between">
              <h3>Notifications</h3>
              {me.notifications?.some((n) => !n.seen) && (
                <button
                  className="link"
                  onClick={() =>
                    run(async () => {
                      await api("seen", {});
                      await refresh();
                    })
                  }
                >
                  Mark read
                </button>
              )}
            </div>
            {!me.notifications?.length && <p>No updates yet.</p>}
            {me.notifications?.map((n) => (
              <button
                className={"notice " + (!n.seen ? "unreadNotice" : "")}
                key={n.id}
                onClick={() => go("orders/" + n.purchase)}
              >
                <Bell size={15} />
                <div className="grow">
                  <b>#{n.purchase.slice(0, 8)} · {n.status}</b>
                  <small>{dateTime(n.created)}</small>
                </div>
              </button>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
}

function Summary({ quote }) {
  return (
    <div className="summary">
      {[
        ["Subtotal", quote.subtotal],
        ["Coupon savings", -quote.discount],
        ["Rewards", -quote.redeemed],
        ["Delivery", quote.delivery],
        ["Est. tax included", quote.tax],
      ].map(([k, v]) => (
        <div className="between" key={k}>
          <span>{k}</span>
          <span className={v < 0 ? "green" : ""}>
            {k === "Delivery" && !v ? "Free" : money(v)}
          </span>
        </div>
      ))}
      <div className="between summaryTotal">
        <b>Total</b>
        <b>{money(quote.total)}</b>
      </div>
    </div>
  );
}

export function Checkout() {
  const {
    lines,
    buy,
    session,
    me,
    coupon,
    U,
    rewards,
    H,
    shippingMethod,
    setShippingMethod,
    byId,
    run,
    busy,
    toast,
    persist,
    go,
    refresh,
    tempUUID,
    member,
    pin,
  } = useShop();
  const [offers, Offers] = useState([]);
  useEffect(() => {
    api("offers").then(Offers).catch(() => {});
  }, []);
  const [address, A] = useState("");
  const [method, Pay] = useState("COD");
  const [quote, Q] = useState();
  const [error, E] = useState("");
  const [code, C] = useState(coupon);

  const cart = buy || lines;
  const a =
    me.addresses?.find((x) => x.id === address) ||
    me.addresses?.find((x) => x.pin === pin) ||
    me.addresses?.[0];
  const request = { lines: cart, coupon, points: rewards, method, shippingMethod };
  const key = JSON.stringify(request);

  useEffect(() => {
    if (!cart.length || !member) return;
    let stale = false;
    Q(null);
    E("");
    api("quote", request)
      .then((q) => {
        if (!stale) Q(q);
      })
      .catch((e) => {
        if (!stale) E(e.message);
      });
    return () => {
      stale = true;
    };
  }, [key, member]);

  const place = () =>
    run(async () => {
      const payload = {
        ...request,
        address: [a.label, a.location, a.pin, a.phone].join(", "),
        expected: quote.total,
      };
      const fingerprint = JSON.stringify([payload, session.email]);
      let attempt = JSON.parse(sessionStorage.getItem("attempt") || "null");
      if (attempt?.fingerprint !== fingerprint)
        attempt = { fingerprint, key: tempUUID() };
      sessionStorage.setItem("attempt", JSON.stringify(attempt));
      const order = await api("orders", { ...payload, key: attempt.key });
      if (!buy)
        await persist([]).catch(() => toast("Order saved. Check cart sync.", true));
      sessionStorage.removeItem("attempt");
      U("");
      H(0);
      go("orders/" + order.id);
      await refresh();
      toast(
        method === "COD"
          ? "Order confirmed!"
          : "Stock reserved. Complete test payment in 15 minutes.",
      );
    });

  if (!cart.length || !member) return <Empty title="Your basket is empty" />;

  const stepDone = [true, !!a, true, !!method];

  return (
    <div className="surfaceSection">
      <div className="between heading">
        <h1>Checkout</h1>
        <small className="row">
          <Lock size={14} /> SSL-ready secure checkout
        </small>
      </div>

      <div className="checkoutStepper">
        {["Cart", "Address", "Shipping", "Payment", "Confirm"].map((label, i) => (
          <div key={label} className={"stepDot " + (i < 4 && stepDone[i] ? "done" : "")}>
            <i>{i < 4 && stepDone[i] ? <Check size={12} /> : i + 1}</i>
            <span>{label}</span>
          </div>
        ))}
      </div>

      <div className="layout">
        <div className="column">
          <section className="box">
            <h2>1. Delivery address</h2>
            <Addresses chosen={a?.id} select={A} />
          </section>

          <section className="box">
            <h2>2. Shipping speed</h2>
            <div className="shipOptions">
              <label className="radio shipCard">
                <input
                  type="radio"
                  checked={shippingMethod === "Standard"}
                  onChange={() => setShippingMethod("Standard")}
                />
                <Truck size={18} />
                <div className="grow">
                  <b>Standard Delivery</b>
                  <small>Estimated by {date(Date.now() + 4 * 86400000)} · Free over ₹999</small>
                </div>
                <b className="green">Free / ₹59</b>
              </label>
              <label className="radio shipCard">
                <input
                  type="radio"
                  checked={shippingMethod === "Express"}
                  onChange={() => setShippingMethod("Express")}
                />
                <Zap size={18} />
                <div className="grow">
                  <b>Express Priority</b>
                  <small>Estimated by {date(Date.now() + 2 * 86400000)} · Free over ₹4,999</small>
                </div>
                <b>Free / ₹149</b>
              </label>
            </div>
          </section>

          <section className="box">
            <h2>3. Payment method</h2>
            <label className="radio shipCard">
              <input
                type="radio"
                checked={method === "COD"}
                onChange={() => Pay("COD")}
              />
              <Banknote size={18} />
              <div className="grow">
                <b>Cash on delivery</b>
                <small>Pay when your package arrives at your doorstep</small>
              </div>
            </label>
            <label className="radio shipCard">
              <input
                type="radio"
                disabled={!session.stripe}
                checked={method === "Stripe"}
                onChange={() => Pay("Stripe")}
              />
              <CreditCard size={18} />
              <div className="grow">
                <b>Stripe · Test mode</b>
                <small>
                  {session.stripe
                    ? "Cards via hosted Stripe Checkout (server-verified webhook, no PAN required)"
                    : "Disabled until STRIPE_SECRET_KEY (sk_test_...) & STRIPE_WEBHOOK_SECRET are set"}
                </small>
              </div>
            </label>
            <label className="radio shipCard">
              <input
                type="radio"
                disabled={!session.razorpay}
                checked={method === "Razorpay"}
                onChange={() => Pay("Razorpay")}
              />
              <CreditCard size={18} />
              <div className="grow">
                <b>Razorpay · Test mode</b>
                <small>
                  {session.razorpay
                    ? "UPI, Credit/Debit Cards, NetBanking & Wallets (HMAC verified server-side)"
                    : "Disabled until RAZORPAY_KEY_ID (rzp_test_), SECRET & WEBHOOK_SECRET are set"}
                </small>
              </div>
            </label>
          </section>

          <section className="box">
            <h2>4. Review items ({cart.reduce((n, l) => n + l.qty, 0)})</h2>
            {cart.map(
              (l) =>
                byId(l.product) && (
                  <Mini key={keyOf(l)} p={byId(l.product)}>
                    <small>
                      {l.label} · Qty {l.qty}
                    </small>
                  </Mini>
                ),
            )}
          </section>
        </div>

        <div className="box sticky checkoutSummary">
          <h2>Order summary</h2>
          <form
            className="inline"
            onSubmit={(e) => {
              e.preventDefault();
              U(code.trim());
              H(0);
            }}
          >
            <input
              placeholder="Coupon code"
              aria-label="Coupon code"
              value={code}
              onChange={(e) => C(e.target.value)}
            />
            <button className="outline">Apply</button>
          </form>
          {!coupon && offers.length > 0 && (
            <div className="couponChips">
              {offers.map((o) => (
                <button
                  key={o.code}
                  className="suggest"
                  onClick={() => {
                    C(o.code);
                    U(o.code);
                    H(0);
                  }}
                >
                  <Tag size={13} /> <b>{o.code}</b> · {o.percent_off}% off from {money(o.minimum)}
                </button>
              ))}
            </div>
          )}
          {coupon && (
            <button
              className="link"
              onClick={() => {
                C("");
                U("");
                H(0);
              }}
            >
              Remove {coupon}
            </button>
          )}
          {me.profile?.points > 0 && (
            <label className="check rewardCheck">
              <input
                type="checkbox"
                checked={!!rewards}
                onChange={(e) =>
                  H(
                    e.target.checked
                      ? Math.min(
                          me.profile.points,
                          Math.max(0, (quote?.subtotal || 1) - (quote?.discount || 0) - 1),
                        )
                      : 0,
                  )
                }
              />
              Use rewards ({me.profile.points} pts = {money(me.profile.points)})
            </label>
          )}
          {error ? (
            <p className="red">{error}</p>
          ) : quote ? (
            <Summary quote={quote} />
          ) : (
            <p>Checking live prices…</p>
          )}
          <button
            className="btn full"
            onClick={place}
            disabled={!quote || busy || !a}
          >
            {method === "COD" ? "Place order" : "Reserve & continue"} <ArrowRight size={16} />
          </button>
          {!a && <small className="warnText">Save or select a delivery address to continue.</small>}
          <small className="checkoutNote">
            Demo checkout · Server recalculates totals &amp; validates inventory atomically.
          </small>
        </div>
      </div>
    </div>
  );
}

export function Payment({ o, reload }) {
  const { toast, run, busy, refresh } = useShop();
  const isStripe = o.method === "Stripe";
  const payStripe = () =>
    run(async () => {
      const res = await api("orders/" + o.id + "/stripe", {});
      if (res.url) window.location.href = res.url;
    });
  const pay = () =>
    run(async () => {
      if (!window.Razorpay)
        await script("https://checkout.razorpay.com/v1/checkout.js");
      const options = await api("orders/" + o.id + "/payment", {});
      const r = new window.Razorpay({
        ...options,
        name: "Kharido · Test",
        description: "Order " + o.id.slice(0, 8),
        retry: { enabled: false },
        handler: async (response) => {
          try {
            const {
              razorpay_order_id,
              razorpay_payment_id,
              razorpay_signature,
            } = response;
            await api("orders/" + o.id + "/verify", {
              razorpay_order_id,
              razorpay_payment_id,
              razorpay_signature,
            });
            await reload();
            await refresh();
            toast("Verification complete. Check your payment status.");
          } catch (e) {
            toast(e.message, true);
            reload();
          }
        },
        modal: {
          ondismiss: () => {
            reload();
          },
        },
      });
      r.on("payment.failed", () => {
        toast("Payment failed. Awaiting provider confirmation.", true);
        reload();
      });
      r.open();
    });
  return (
    <div className="insight">
      <p>
        Inventory reserved until <b>{new Date(o.expires).toLocaleTimeString()}</b>. Complete
        payment in {isStripe ? "Stripe" : "Razorpay"} Test Mode — no real charge will be made.
      </p>
      <button className="btn" disabled={busy} onClick={isStripe ? payStripe : pay}>
        Pay {money(o.total)} · {isStripe ? "Stripe test" : "Razorpay test"}
      </button>
    </div>
  );
}

const steps = [
  "Pending",
  "Confirmed",
  "Processing",
  "Packed",
  "Shipped",
  "Out for Delivery",
  "Delivered",
];

export function Order({ o, reload, admin = false }) {
  const { run, busy, toast, byId, refresh, go, open } = useShop();
  const [carrier, setCarrier] = useState(o.carrier || "");
  const [tracking, setTracking] = useState(o.tracking_number || "");
  const index = steps.indexOf(o.status);
  const special = index < 0;
  const action = (path, data) =>
    run(async () => {
      await api(path, data);
      await reload();
      await refresh();
      toast("Order updated");
    });
  const status = (value) => action("orders/" + o.id, { status: value });
  const reorder = () =>
    run(async () => {
      const res = await api("orders/" + o.id + "/reorder", {});
      await refresh();
      toast(
        res.skipped > 0
          ? `Added ${res.added} item(s) to cart (${res.skipped} unavailable)`
          : `Added ${res.added} item(s) back to your cart`,
      );
      open("Cart");
    });

  return (
    <section className="box order">
      <div className="between orderHeader">
        <div>
          <h2>#{o.id.slice(0, 8)}</h2>
          <small>
            Placed {dateTime(o.created)} · {o.email} · {o.shipping_method || "Standard"} shipping
          </small>
        </div>
        <span className="status">{o.status}</span>
      </div>

      {o.estimated_delivery && !special && index < 6 && (
        <div className="etaBanner">
          <Truck size={16} />
          <span>
            Estimated delivery: <b>{date(o.estimated_delivery)}</b>
            {o.tracking_number && (
              <> · {o.carrier || "Courier"} Tracking: <code>{o.tracking_number}</code></>
            )}
          </span>
        </div>
      )}

      {o.status === "Pending" && !admin && <Payment o={o} reload={reload} />}

      <div className="timeline">
        {(special
          ? o.events.map((e) => e.status)
          : steps.slice(o.method === "COD" ? 1 : 0)
        ).map((label, i) => {
          const ev = o.events?.find((x) => x.status === label);
          return (
            <div
              className={special || index >= steps.indexOf(label) ? "done" : ""}
              key={i}
            >
              <i />
              <span>{label}</span>
              {ev && <small className="stepTime">{dateTime(ev.created)}</small>}
            </div>
          );
        })}
      </div>

      <div className="orderMetaGrid">
        <div>
          <small>DELIVER TO</small>
          <p className="pre">{o.address}</p>
        </div>
        <div>
          <small>PAYMENT</small>
          <p>
            <b>{o.method}</b> · {o.payment}
          </p>
          {o.gateway_payment && <small>Ref: {o.gateway_payment}</small>}
        </div>
      </div>

      <div className="orderItems">
        {o.lines.map((l) => (
          <div className="between orderline" key={l.product + l.label}>
            <button
              className="left"
              disabled={!byId(l.product)}
              onClick={() => go("product/" + l.product)}
            >
              {l.qty} × {l.name} · <small>{l.label}</small>
            </button>
            <b>{money(l.price * l.qty)}</b>
          </div>
        ))}
      </div>

      <Summary quote={o} />

      <details>
        <summary>Payment &amp; event timeline ({o.events?.length || 0})</summary>
        <p>Transaction ID: <code>{o.transaction_id || "Legacy order"}</code></p>
        {(o.gateway_payment || o.refund_id) && (
          <p>
            {o.gateway_payment && <>Gateway Payment: <code>{o.gateway_payment}</code>{" "}</>}
            {o.refund_id && <>Refund Ref: <code>{o.refund_id}</code></>}
          </p>
        )}
        {o.events.map((e) => (
          <p key={e.id} className="eventLogRow">
            <span>{dateTime(e.created)}</span> · <b>{e.status}</b> · {e.payment}
          </p>
        ))}
      </details>

      {o.return_reason && (
        <div className="warnBanner">
          <RefreshCw size={15} />
          <span>Return requested · {o.return_reason}</span>
        </div>
      )}

      <div className="row options orderActions">
        {index >= 0 && index < 4 && (
          <button className="outline" disabled={busy} onClick={() => status("Cancelled")}>
            Cancel order
          </button>
        )}
        {o.status !== "Pending" && (
          <a className="outline" href={"/api/orders/" + o.id + "/invoice"} download>
            <Download size={15} /> Invoice PDF
          </a>
        )}
        {!admin && (
          <button className="outline" disabled={busy} onClick={reorder}>
            <RotateCcw size={15} /> Reorder
          </button>
        )}
        {admin && index > 0 && index < 6 && (
          <button
            className="btn"
            disabled={busy}
            onClick={() => status(steps[index + 1])}
          >
            Mark {steps[index + 1].toLowerCase()}
          </button>
        )}
        {admin && index === 6 && o.return_reason && (
          <button className="btn" onClick={() => status("Refund Initiated")}>
            Item received · restock &amp; initiate refund
          </button>
        )}
      </div>

      {admin && !special && index >= 1 && index < 6 && (
        <form
          className="inline shippingForm"
          onSubmit={(e) => {
            e.preventDefault();
            action("admin/orders/" + o.id + "/shipping", {
              carrier,
              trackingNumber: tracking,
            });
          }}
        >
          <input
            placeholder="Carrier (e.g. BlueDart)"
            value={carrier}
            onChange={(e) => setCarrier(e.target.value)}
            maxLength="60"
          />
          <input
            placeholder="Tracking number"
            value={tracking}
            onChange={(e) => setTracking(e.target.value)}
            maxLength="80"
          />
          <button className="outline" disabled={busy}>
            Save tracking
          </button>
        </form>
      )}

      {admin && o.status === "Refund Initiated" && (
        <form onSubmit={(e) => action("admin/refunds/" + o.id, form(e))}>
          {!["Razorpay", "Stripe"].includes(o.method) && (
            <label>
              External refund receipt
              <input name="reason" required maxLength="80" />
            </label>
          )}
          <button className="btn" disabled={busy}>
            {["Razorpay", "Stripe"].includes(o.method)
              ? "Process or check test refund"
              : "Record completed refund"}
          </button>
        </form>
      )}

      {!admin && index === 6 && !o.return_reason && (
        <form onSubmit={(e) => action("orders/" + o.id + "/return", form(e))}>
          <label>
            Return reason
            <input name="reason" required maxLength={500} placeholder="Tell us why you’re returning this item" />
          </label>
          <button className="outline">Request return &amp; refund</button>
        </form>
      )}
    </section>
  );
}

export function Orders() {
  const { arg, go, live, toast, refresh } = useShop();
  const [orders, O] = useState(null);
  const [filterStatus, setFilterStatus] = useState("");
  const reload = async () => O(arg ? [await api("orders/" + arg)] : await api("orders"));
  useEffect(() => {
    const params = new URLSearchParams(location.search);
    const stripeSession = params.get("stripe_session");
    if (arg && stripeSession) {
      history.replaceState(null, "", location.pathname + location.hash);
      api("orders/" + arg + "/stripe/verify", { session_id: stripeSession })
        .then(() => {
          toast("Stripe payment verified!");
          return Promise.all([reload(), refresh()]);
        })
        .catch((e) => {
          toast(e.message, true);
          reload().catch(() => {});
        });
      return;
    }
    reload().catch((e) => {
      toast(e.message, true);
      O([]);
    });
  }, [arg, live]);

  const visible = (orders || []).filter(
    (o) => !filterStatus || o.status === filterStatus,
  );
  const statuses = orders ? [...new Set(orders.map((o) => o.status))] : [];

  return (
    <div className="surfaceSection">
      <div className="between heading">
        <div>
          <h1>{arg ? "Order details" : "My orders"}</h1>
          {!arg && orders && <small>{orders.length} total orders</small>}
        </div>
        <button className="outline" onClick={() => (arg ? go("orders") : go("account"))}>
          {arg ? "All orders" : "Account"}
        </button>
      </div>

      {!arg && statuses.length > 1 && (
        <div className="chipRow filterQuickRow">
          <button
            className={"filterChip " + (!filterStatus ? "on" : "")}
            onClick={() => setFilterStatus("")}
          >
            All ({orders.length})
          </button>
          {statuses.map((s) => (
            <button
              key={s}
              className={"filterChip " + (filterStatus === s ? "on" : "")}
              onClick={() => setFilterStatus(s)}
            >
              {s}
            </button>
          ))}
        </div>
      )}

      {!orders ? (
        <div className="skeleton" />
      ) : !visible.length ? (
        <Empty title="No orders found" desc="Start shopping to see your order timeline and invoices here." />
      ) : (
        visible.map((o) =>
          arg ? (
            <Order key={o.id} o={o} reload={reload} />
          ) : (
            <button
              className="box between orderPreview"
              key={o.id}
              onClick={() => go("orders/" + o.id)}
            >
              <span>
                <strong>#{o.id.slice(0, 8)}</strong> · {date(o.created)}
                <p>{o.lines.map((l) => `${l.qty}× ${l.name}`).join(", ")}</p>
              </span>
              <div className="orderPreviewRight">
                <b>{money(o.total)}</b>
                <StatusPill status={o.status} />
                <small>{o.payment}</small>
              </div>
              <ChevronRight size={16} />
            </button>
          ),
        )
      )}
    </div>
  );
}
