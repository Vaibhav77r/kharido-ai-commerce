import React, { useEffect, useState, useRef, lazy, Suspense } from "react";
import { createRoot } from "react-dom/client";
import {
  Heart,
  UserRound,
  Search,
  Sparkles,
  ShoppingCart,
  MapPin,
  ChevronDown,
  Menu,
  Moon,
  Sun,
  X,
  ArrowRight,
  Tag,
  Smartphone,
  Shirt,
  Armchair,
  Headphones,
  Watch,
  Camera,
  Laptop,
  ShoppingBag,
  Dumbbell,
  Flower2,
  Check,
  AlertCircle,
  Home as HomeIcon,
  Package,
  ShieldCheck,
  Mail,
  ChevronUp,
  LayoutDashboard,
} from "lucide-react";
import "@fontsource-variable/inter";
import "@fontsource-variable/plus-jakarta-sans";
import "./style.css";
import {
  Context,
  useShop,
  api,
  Empty,
  Grid,
  Sheet,
  SkeletonGrid,
  ErrorBoundary,
  search,
  saved,
  values,
  keyOf,
  form,
  money,
  cardImg,
} from "./core";
import { Home, Listing, Product, Compare, Assistant } from "./Discover";
import { Basket, Checkout, Orders, Account, Auth } from "./Commerce";

const Admin = lazy(() => import("./Admin"));

const icons = {
  Electronics: Smartphone,
  Fashion: Shirt,
  "Home & Living": Armchair,
  Beauty: Flower2,
  Audio: Headphones,
  Workspace: Laptop,
  Wearables: Watch,
  Cameras: Camera,
  Lifestyle: ShoppingBag,
  Sports: Dumbbell,
};

const path = () => {
  try {
    return decodeURIComponent(location.hash.slice(1)) || "home";
  } catch {
    return "home";
  }
};

const tempUUID = () =>
  crypto.randomUUID?.() ||
  "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, (c) => {
    const n = crypto.getRandomValues(new Uint8Array(1))[0] & 15;
    return (c === "x" ? n : (n & 3) | 8).toString(16);
  });

function App() {
  const [route, R] = useState(path);
  const [products, P] = useState([]);
  const [session, S] = useState({});
  const [me, M] = useState({});
  const [trends, T] = useState([]);
  const [panel, D] = useState("");
  const [busy, W] = useState(false);
  const [note, N] = useState(null);
  const [loaded, F] = useState(false);
  const [live, V] = useState(0);
  const [guest, G] = saved("guestV2", {
    lines: Object.entries(JSON.parse(localStorage.getItem("basket") || "{}")).map(
      ([product, qty]) => ({ product: +product, qty, label: "Standard" }),
    ),
    likes: JSON.parse(localStorage.getItem("likes") || "[]"),
    recent: [],
  });
  const [dark, theme] = saved("dark", false);
  const [pin, pincode] = saved("pin", "");
  const [compareIds, C] = saved("compare", []);
  const [buy, B] = useState(null);
  const [coupon, U] = useState("");
  const [rewards, H] = useState(0);
  const [shippingMethod, setShippingMethod] = useState("Standard");
  const [chat, J] = useState([]);
  const [next, A] = useState("account");
  const timer = useRef();
  const lock = useRef(false);
  const [page, arg] = route.split("/");
  const auth = !!session.email;
  const member = auth && !session.root;
  const byId = (id) => products.find((p) => p.id === +id);
  const current = member ? me : guest;
  const lines = current.lines || [];
  const likes = current.likes || [];
  const recent = current.recent || [];

  const toast = (text, bad = false) => {
    clearTimeout(timer.current);
    N({ text, bad });
    timer.current = setTimeout(() => N(null), bad ? 5200 : 2800);
  };

  const run = async (fn) => {
    if (lock.current) return;
    lock.current = true;
    W(true);
    try {
      return await fn();
    } catch (e) {
      toast(e.message, true);
    } finally {
      W(false);
      lock.current = false;
    }
  };

  const go = (to) => {
    D("");
    location.hash = encodeURI(to || "home").replaceAll("#", "%23");
    R(to || "home");
    window.scrollTo({ top: 0, behavior: "instant" });
  };

  const open = D;
  const close = () => D("");

  const refresh = async () => {
    const ss = await api("session");
    S(ss);
    const [catalog, account, trend] = await Promise.all([
      api("products"),
      ss.email ? api("me") : {},
      api("trends"),
    ]);
    P(catalog);
    M(account);
    T(trend);
    F(true);
  };

  useEffect(() => {
    run(refresh);
    const navigate = () => {
      R(path());
      D("");
      window.scrollTo(0, 0);
    };
    const esc = (e) => {
      if (e.key === "Escape") close();
    };
    window.addEventListener("hashchange", navigate);
    window.addEventListener("keydown", esc);
    return () => {
      window.removeEventListener("hashchange", navigate);
      window.removeEventListener("keydown", esc);
    };
  }, []);

  useEffect(() => {
    if (!loaded) return;
    let ws;
    let stopped = false;
    let later;
    function update() {
      if (document.hidden) return;
      api("products").then(P).catch(() => {});
      if (auth) api("me").then(M).catch(() => {});
      V((v) => v + 1);
    }
    function connect() {
      if (stopped) return;
      ws = new WebSocket(
        (location.protocol === "https:" ? "wss://" : "ws://") +
          location.host +
          "/updates",
      );
      ws.onmessage = update;
      ws.onclose = () => {
        if (!stopped) later = setTimeout(connect, 8000);
      };
    }
    connect();
    const poll = setInterval(update, 45000);
    return () => {
      stopped = true;
      clearTimeout(later);
      clearInterval(poll);
      ws?.close();
    };
  }, [auth, loaded]);

  useEffect(() => {
    document.documentElement.dataset.theme = dark ? "dark" : "light";
  }, [dark]);

  useEffect(() => {
    if (!loaded || page !== "product" || !byId(arg)) return;
    const list = [+arg, ...recent.filter((i) => i !== +arg)].slice(0, 16);
    if (member) {
      M((x) => ({ ...x, recent: list }));
      api("visit/" + arg, {}).catch(() => {});
    } else if (!auth) G({ ...guest, recent: list });
  }, [route, loaded, auth]);

  const signin = (to) => {
    A(to);
    open("Sign in");
  };
  const protect = (to) => (auth ? go(to) : signin(to));

  const persist = async (ls, lk = likes) => {
    if (member) {
      await api("saved", { lines: ls, likes: lk });
      M((x) => ({ ...x, lines: ls, likes: lk }));
    } else G({ ...guest, lines: ls, likes: lk });
  };

  const setline = (item, qty, label = item.label) =>
    run(async () => {
      let ls = lines.filter((l) => keyOf(l) !== keyOf(item));
      const merge = ls.find((l) => l.product === item.product && l.label === label);
      if (merge) qty += merge.qty;
      const v = byId(item.product)?.variants.find((v) => v.label === label);
      if (qty > 0 && (!v || qty > Math.min(v.stock, 20)))
        throw Error("Not enough stock for this option");
      ls = ls.filter((l) => l !== merge);
      if (qty) ls.push({ ...item, label, qty });
      await persist(ls);
      H(0);
    });

  const add = (p, label, qty = 1, wish = false) =>
    run(async () => {
      const found = lines.find((l) => l.product === p.id && l.label === label);
      const nextQty = qty + (found?.qty || 0);
      const v = p.variants.find((x) => x.label === label);
      if (!v || nextQty > Math.min(20, v.stock))
        throw Error("Quantity exceeds available stock");
      await persist(
        [...lines.filter((l) => l !== found), { product: p.id, label, qty: nextQty }],
        wish ? likes.filter((id) => id !== p.id) : likes,
      );
      B(null);
      H(0);
      toast("Added " + p.name + " to cart");
      open("Cart");
    });

  const like = (id) =>
    run(async () => {
      const on = likes.includes(id);
      await persist(lines, on ? likes.filter((i) => i !== id) : [...likes, id]);
      toast(on ? "Removed from wishlist" : "Saved to wishlist");
    });

  const checkout = (item) => {
    if (session.root) {
      toast("Use a customer account to shop", true);
      return;
    }
    B(item ? [item] : null);
    H(0);
    if (item) U("");
    protect("checkout");
  };

  const signed = async () => {
    const ss = await api("session");
    S(ss);
    let account = await api("me");
    if (!ss.root) {
      const ls = [...(account.lines || [])];
      for (const l of guest.lines) {
        const product = byId(l.product);
        const v = product?.variants.find((x) => x.label === l.label);
        if (!v?.stock) continue;
        const match = ls.find((x) => keyOf(x) === keyOf(l));
        if (match) match.qty = Math.min(match.qty + l.qty, 20, v.stock);
        else ls.push({ ...l, qty: Math.min(l.qty, 20, v.stock) });
      }
      const lk = [...new Set([...(account.likes || []), ...guest.likes])].filter(byId);
      await api("saved", { lines: ls, likes: lk });
      account = { ...account, lines: ls, likes: lk };
      G({ lines: [], likes: [], recent: [] });
      localStorage.removeItem("basket");
      localStorage.removeItem("likes");
    }
    M(account);
    go(ss.root ? "admin" : next);
  };

  const logout = () =>
    run(async () => {
      await api("signout", {});
      U("");
      H(0);
      B(null);
      J([]);
      C([]);
      setShippingMethod("Standard");
      pincode("");
      sessionStorage.removeItem("attempt");
      go("home");
      await refresh();
    });

  const toggleCompare = (id) => {
    if (compareIds.includes(id)) C(compareIds.filter((x) => x !== id));
    else if (compareIds.length < 4) {
      C([...compareIds, id]);
      toast("Added to comparison");
    } else toast("Compare up to four items", true);
  };

  const shop = {
    products,
    session,
    me,
    lines,
    recent,
    likes,
    byId,
    route,
    page,
    arg,
    go,
    auth,
    member,
    panel,
    open,
    close,
    run,
    busy,
    toast,
    refresh,
    add,
    like,
    setline,
    persist,
    checkout,
    buy,
    coupon,
    U,
    rewards,
    H,
    shippingMethod,
    setShippingMethod,
    signin,
    protect,
    signed,
    logout,
    toggleCompare,
    compareIds,
    clearCompare: () => C([]),
    pin,
    pincode,
    dark,
    theme,
    live,
    trends,
    chat,
    J,
    tempUUID,
    icons,
  };

  let screen;
  if (!loaded)
    screen = busy ? (
      <SkeletonGrid count={10} />
    ) : (
      <div className="empty">
        <h2>Store unavailable</h2>
        <p>Could not connect to the Kharido API. Please retry.</p>
        <button className="btn" onClick={() => run(refresh)}>
          Reload catalog
        </button>
      </div>
    );
  else if (["orders", "checkout", "account", "admin"].includes(page) && !auth)
    screen = (
      <div className="empty box">
        <h2>Sign in to continue</h2>
        <p>Access your saved cart, addresses, order tracking, and invoices.</p>
        <button className="btn" onClick={() => signin(route)}>
          Sign in
        </button>
      </div>
    );
  else
    switch (page) {
      case "shop":
      case "search":
      case "category":
      case "deals":
      case "best":
      case "trending":
      case "recent":
      case "recommended":
        screen = <Listing key={route} />;
        break;
      case "wishlist":
        screen = (
          <section className="surfaceSection">
            <div className="between heading">
              <div>
                <h1>My wishlist</h1>
                <small>{likes.filter(byId).length} saved items</small>
              </div>
              <button className="outline" onClick={() => go("shop")}>
                Keep shopping <ArrowRight size={15} />
              </button>
            </div>
            {likes.some(byId) ? (
              <Grid items={likes.map(byId).filter(Boolean)} wish />
            ) : (
              <Empty
                title="Your wishlist is empty"
                desc="Tap the heart icon on any product to save it for later."
              />
            )}
          </section>
        );
        break;
      case "product":
        screen = byId(arg) ? (
          <Product key={arg} p={byId(arg)} />
        ) : (
          <Empty title="Item unavailable" />
        );
        break;
      case "compare":
        screen = <Compare />;
        break;
      case "checkout":
        screen = <Checkout />;
        break;
      case "account":
        screen = <Account />;
        break;
      case "orders":
        screen = <Orders />;
        break;
      case "admin":
        screen = session.admin ? (
          <Suspense fallback={<SkeletonGrid count={5} />}>
            <Admin />
          </Suspense>
        ) : (
          <Empty title="Admin access required" />
        );
        break;
      default:
        screen = <Home />;
    }

  const cartCount = lines.reduce((n, l) => n + l.qty, 0);

  return (
    <Context.Provider value={shop}>
      <Header cartCount={cartCount} />
      <main className={page === "admin" ? "adminWrap" : "wrap"}>{screen}</main>
      {page !== "admin" && <Footer />}
      {page !== "admin" && <MobileNav cartCount={cartCount} />}
      {compareIds.length > 0 &&
        [
          "home",
          "search",
          "category",
          "shop",
          "deals",
          "best",
          "recent",
          "recommended",
          "trending",
          "product",
        ].includes(page) && (
          <div className="compareBar">
            <button onClick={() => go("compare")}>
              Compare ({compareIds.length}) <ArrowRight size={16} />
            </button>
            <button aria-label="Clear comparison" onClick={() => C([])}>
              <X size={16} />
            </button>
          </div>
        )}
      {panel === "Cart" && <Basket />}
      {panel === "Ask AI" && <Assistant />}
      {["Sign in", "Register", "Reset password"].includes(panel) && <Auth key={panel} />}
      {panel === "Delivery" && <DeliverySheet />}
      {panel === "Help" && (
        <Sheet title="Shipping & returns">
          <div className="helpCard">
            <h3>Standard delivery</h3>
            <p>3–5 business days. Free on orders of ₹999 or more after discounts (₹59 otherwise).</p>
          </div>
          <div className="helpCard">
            <h3>Express delivery</h3>
            <p>1–2 business days. Free on orders of ₹4,999+ (₹149 otherwise).</p>
          </div>
          <div className="helpCard">
            <h3>Easy returns &amp; refunds</h3>
            <p>
              Cancel any order before shipment from My Orders. After delivery, submit a return
              request and our team will restock the item and initiate your refund.
            </p>
          </div>
          <button className="btn full" onClick={() => protect("orders")}>
            View orders <ArrowRight size={16} />
          </button>
        </Sheet>
      )}
      {panel === "Categories" && (
        <Sheet title="All categories">
          <button className="menuItem" onClick={() => open("Delivery")}>
            <MapPin />
            Deliver to {pin || "your location"}
          </button>
          <button className="menuItem hot" onClick={() => go("deals")}>
            <Tag />
            Today’s deals
          </button>
          <button className="menuItem" onClick={() => go("shop")}>
            <ShoppingBag />
            Shop all products
          </button>
          {session.admin && (
            <button className="menuItem" onClick={() => go("admin")}>
              <LayoutDashboard />
              Admin console
            </button>
          )}
          <div className="drawerDivider" />
          {values(products, "category").map((x) => {
            const subs = values(
              products.filter((p) => p.category === x),
              "subcategory",
            );
            return (
              <div key={x} className="catDrawerGroup">
                <Cat x={x} />
                {subs.length > 0 && (
                  <div className="subChipRow">
                    {subs.map((sub) => (
                      <button
                        key={sub}
                        className="tinyChip"
                        onClick={() => go("search/" + sub)}
                      >
                        {sub}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            );
          })}
        </Sheet>
      )}
      {note && (
        <div role="status" className={"toast " + (note.bad ? "bad" : "")}>
          {note.bad ? <AlertCircle size={18} /> : <Check size={18} />}
          <span>{note.text}</span>
          <button aria-label="Dismiss notification" onClick={() => N(null)}>
            <X size={16} />
          </button>
        </div>
      )}
    </Context.Provider>
  );
}

function DeliverySheet() {
  const { pin, pincode, close, toast, me } = useShop();
  const [value, setValue] = useState(pin || "");
  const [info, setInfo] = useState(null);
  const [eta, setEta] = useState(null);
  const [checking, setChecking] = useState(false);

  const checkPin = async (code) => {
    if (!/^[1-9][0-9]{5}$/.test(code)) return;
    setChecking(true);
    try {
      const [loc, ship] = await Promise.all([
        api("address/pincode/" + code),
        api("shipping/estimate?pin=" + code),
      ]);
      setInfo(loc);
      setEta(ship);
    } catch {
      setInfo(null);
      setEta(null);
    } finally {
      setChecking(false);
    }
  };

  useEffect(() => {
    if (/^[1-9][0-9]{5}$/.test(pin || "")) checkPin(pin);
  }, []);

  return (
    <Sheet title="Delivery location">
      <p>Enter an Indian PIN code to check live city lookup &amp; courier delivery estimates.</p>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          if (!/^[1-9][0-9]{5}$/.test(value)) return;
          pincode(value);
          close();
          toast(info?.city ? `Delivering to ${info.city} (${value})` : "Delivery location updated");
        }}
      >
        <label>
          Enter an Indian PIN code
          <div className="inline">
            <input
              name="pin"
              pattern="[1-9][0-9]{5}"
              inputMode="numeric"
              placeholder="e.g. 560001"
              value={value}
              onChange={(e) => {
                const v = e.target.value.replace(/\D/g, "").slice(0, 6);
                setValue(v);
                if (v.length === 6) checkPin(v);
              }}
              required
            />
            <button
              type="button"
              className="outline"
              disabled={checking || value.length !== 6}
              onClick={() => checkPin(value)}
            >
              {checking ? "…" : "Check"}
            </button>
          </div>
        </label>
        {info?.found && (
          <div className="etaBanner">
            <MapPin size={15} />
            <span>
              <b>{[info.area, info.city, info.state].filter(Boolean).join(", ")}</b>
              <small className="block">Source: {info.source}</small>
            </span>
          </div>
        )}
        {eta?.serviceable && (
          <div className="helpCard">
            <b>{eta.courier} · Est. {eta.estimatedDays} days</b>
            <small className="block">
              COD {eta.codAvailable ? "available" : "unavailable"} · Rate {money(eta.rate)} (Free over ₹999) · {eta.mode}
            </small>
          </div>
        )}
        <button className="btn">Apply location</button>
      </form>
      {me.addresses?.length > 0 && <h3 className="drawerSubhead">Saved addresses</h3>}
      {me.addresses?.map((a) => (
        <button
          key={a.id}
          className="addressPick"
          onClick={() => {
            pincode(a.pin);
            close();
          }}
        >
          <MapPin size={16} />
          <span>
            <b>{a.label}</b> · {a.pin}
            <small>{a.location}</small>
          </span>
        </button>
      ))}
    </Sheet>
  );
}

function Brand() {
  const { go } = useShop();
  return (
    <button className="brand" onClick={() => go("home")}>
      <svg viewBox="0 0 40 42" width="34" height="36" fill="none">
        <path d="M11 15V11a9 9 0 0118 0v4" stroke="currentColor" strokeWidth="3.4" />
        <path
          d="M3 14Q3 10 8 10H32Q37 10 37 15L39 35Q39 40 34 40H6Q1 40 1 35Z"
          fill="currentColor"
        />
        <path
          d="M14 17V33M27 17L14 27M20 23L28 33"
          stroke="white"
          strokeWidth="3.9"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
      Kharido
    </button>
  );
}

function Cat({ x }) {
  const { go, arg } = useShop();
  const Icon = icons[x] || ShoppingBag;
  return (
    <button
      className={"menuItem " + (arg === x ? "selected" : "")}
      onClick={() => go("category/" + x)}
    >
      <Icon size={16} />
      {x}
    </button>
  );
}

function MegaMenu({ cats, closeMega }) {
  const { products, go } = useShop();
  const [active, setActive] = useState(cats[0] || "");
  const activeProducts = products.filter((p) => p.category === active);
  const subs = values(activeProducts, "subcategory");
  const brands = values(activeProducts, "brand").slice(0, 8);
  const featured = [...activeProducts].sort((a, b) => b.rating - a.rating).slice(0, 3);
  return (
    <div className="megaMenu" onMouseLeave={closeMega}>
      <div className="wrap megaInner">
        <div className="megaCats">
          {cats.map((c) => {
            const Icon = icons[c] || ShoppingBag;
            return (
              <button
                key={c}
                className={active === c ? "active" : ""}
                onMouseEnter={() => setActive(c)}
                onClick={() => {
                  closeMega();
                  go("category/" + c);
                }}
              >
                <Icon size={16} />
                {c}
              </button>
            );
          })}
        </div>
        <div className="megaContent">
          <div className="between">
            <h3>{active}</h3>
            <button
              className="link"
              onClick={() => {
                closeMega();
                go("category/" + active);
              }}
            >
              Browse all {activeProducts.length} <ArrowRight size={14} />
            </button>
          </div>
          {subs.length > 0 && (
            <div className="megaBlock">
              <small>Departments</small>
              <div className="chipRow">
                {subs.map((s) => (
                  <button
                    key={s}
                    className="filterChip"
                    onClick={() => {
                      closeMega();
                      go("search/" + s);
                    }}
                  >
                    {s}
                  </button>
                ))}
              </div>
            </div>
          )}
          {brands.length > 0 && (
            <div className="megaBlock">
              <small>Popular brands</small>
              <div className="chipRow">
                {brands.map((b) => (
                  <button
                    key={b}
                    className="tinyChip"
                    onClick={() => {
                      closeMega();
                      go("search/" + b);
                    }}
                  >
                    {b}
                  </button>
                ))}
              </div>
            </div>
          )}
          <div className="megaFeatured">
            {featured.map((p) => (
              <button
                key={p.id}
                className="megaCard"
                onClick={() => {
                  closeMega();
                  go("product/" + p.id);
                }}
              >
                <img src={cardImg(p)} alt={p.name} />
                <div>
                  <b>{p.name}</b>
                  <small>{money(p.price)}</small>
                </div>
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}

function Header({ cartCount }) {
  const {
    go,
    open,
    session,
    me,
    likes,
    dark,
    theme,
    protect,
    pin,
    products,
    page,
    arg,
  } = useShop();
  const [q, Q] = useState("");
  const [scope, setScope] = useState("");
  const [focus, F] = useState(false);
  const [mega, setMega] = useState(false);

  useEffect(() => Q(page === "search" ? arg || "" : ""), [page, arg]);
  const cats = values(products, "category");
  const scopedProducts = scope ? products.filter((p) => p.category === scope) : products;
  const matches = q.trim() ? search(scopedProducts, q).slice(0, 6) : [];
  const unread = me.notifications?.filter((n) => !n.seen).length || 0;

  return (
    <header onMouseLeave={() => setMega(false)}>
      <div className="mastOuter">
        <div className="wrap mast">
          <Brand />
          <button className="pin" onClick={() => open("Delivery")}>
            <MapPin size={18} />
            <span>
              <small>Deliver to</small>
              <b>
                {pin || "Set location"} <ChevronDown size={11} />
              </b>
            </span>
          </button>
          <div className="searchbox">
            <form
              onSubmit={(e) => {
                e.preventDefault();
                F(false);
                const clean = q.trim().replaceAll("/", " ");
                if (clean) go("search/" + clean);
                else if (scope) go("category/" + scope);
                else go("shop");
              }}
            >
              <select
                className="scopeSelect"
                aria-label="Search category"
                value={scope}
                onChange={(e) => setScope(e.target.value)}
              >
                <option value="">All</option>
                {cats.map((c) => (
                  <option key={c} value={c}>
                    {c}
                  </option>
                ))}
              </select>
              <input
                aria-label="Search products"
                placeholder="Search Kharido products, brands, specs..."
                value={q}
                onChange={(e) => {
                  Q(e.target.value);
                  F(true);
                }}
                onFocus={() => F(true)}
                onBlur={() => setTimeout(() => F(false), 180)}
              />
              {q && (
                <button
                  type="button"
                  className="clearSearch"
                  aria-label="Clear search"
                  onClick={() => Q("")}
                >
                  <X size={16} />
                </button>
              )}
              <button aria-label="Search" className="submitSearch">
                <Search size={19} />
              </button>
            </form>
            {focus && q.trim() && (
              <div className="suggestions">
                {matches.map((p) => (
                  <button
                    key={p.id}
                    onMouseDown={(e) => e.preventDefault()}
                    onClick={() => {
                      F(false);
                      go("product/" + p.id);
                    }}
                  >
                    <img src={cardImg(p)} alt="" />
                    <span className="sugText">
                      <strong>{p.name}</strong>
                      <small>
                        {p.brand} · {p.category}
                      </small>
                    </span>
                    <b>{money(p.price)}</b>
                  </button>
                ))}
                {matches.length === 0 && (
                  <div className="sugEmpty">No exact matches — try Ask AI for smart suggestions.</div>
                )}
                <button
                  className="sugAll"
                  onMouseDown={(e) => e.preventDefault()}
                  onClick={() => {
                    F(false);
                    go("search/" + q.replaceAll("/", " "));
                  }}
                >
                  Search all results for “{q}” <ArrowRight size={15} />
                </button>
              </div>
            )}
          </div>
          <button className="ask" onClick={() => open("Ask AI")}>
            <Sparkles size={16} /> Ask AI
          </button>
          <button
            className="theme"
            onClick={() => theme(!dark)}
            aria-label="Change theme"
            title={dark ? "Switch to light mode" : "Switch to dark mode"}
          >
            {dark ? <Sun size={18} /> : <Moon size={18} />}
          </button>
          <button
            className="navAction"
            aria-label="Account"
            onClick={() => protect(session.root ? "admin" : "account")}
          >
            <UserRound size={20} />
            {unread > 0 && <i aria-label={`${unread} unread`} />}
            <span>
              <small>{session.email ? (session.root ? "Owner" : "Hello") : "Sign in"}</small>
              <b>{session.email ? (session.root ? "Admin" : "Account") : "Account"}</b>
            </span>
          </button>
          <button
            className="navAction desktopOnly"
            onClick={() => protect("orders")}
          >
            <span>
              <small>Returns &amp;</small>
              <b>Orders</b>
            </span>
          </button>
          <button
            className="navAction iconAction"
            aria-label="Wishlist"
            onClick={() => go("wishlist")}
          >
            <Heart size={20} />
            {likes.length > 0 && <em className="badgeAlt">{likes.length}</em>}
          </button>
          <button
            className="navAction cartBtn"
            aria-label="Cart"
            onClick={() => open("Cart")}
          >
            <ShoppingCart size={21} />
            <em>{cartCount}</em>
            <span>Cart</span>
          </button>
        </div>
      </div>
      <nav>
        <div className="wrap navRow">
          <button
            className="megaTrigger"
            onClick={() => {
              if (window.innerWidth > 900 && cats.length) setMega((m) => !m);
              else open("Categories");
            }}
            onMouseEnter={() => window.innerWidth > 900 && cats.length && setMega(true)}
          >
            <Menu size={17} />
            All categories
          </button>
          <span className="navSep" />
          <div className="navLinks">
            <button className={page === "deals" ? "selected hot" : "hot"} onClick={() => go("deals")}>
              <Tag size={15} />
              Today’s deals
            </button>
            {Object.keys(icons)
              .filter((c) => cats.includes(c))
              .slice(0, 7)
              .map((c) => (
                <Cat x={c} key={c} />
              ))}
            <button className={page === "best" ? "selected" : ""} onClick={() => go("best")}>
              Bestsellers
            </button>
            {session.admin && (
              <button className="adminNavLink" onClick={() => go("admin")}>
                <LayoutDashboard size={15} />
                Admin
              </button>
            )}
          </div>
        </div>
      </nav>
      {mega && cats.length > 0 && <MegaMenu cats={cats} closeMega={() => setMega(false)} />}
    </header>
  );
}

function MobileNav({ cartCount }) {
  const { page, go, open, protect } = useShop();
  return (
    <div className="mobileBar" aria-label="Quick navigation">
      <button className={page === "home" || !page ? "on" : ""} onClick={() => go("home")}>
        <HomeIcon size={19} />
        <span>Home</span>
      </button>
      <button className={page === "deals" ? "on" : ""} onClick={() => go("deals")}>
        <Tag size={19} />
        <span>Deals</span>
      </button>
      <button className="mobileAi" onClick={() => open("Ask AI")}>
        <Sparkles size={19} />
        <span>AI</span>
      </button>
      <button className={page === "orders" ? "on" : ""} onClick={() => protect("orders")}>
        <Package size={19} />
        <span>Orders</span>
      </button>
      <button onClick={() => open("Cart")}>
        <ShoppingCart size={19} />
        {cartCount > 0 && <em>{cartCount}</em>}
        <span>Cart</span>
      </button>
    </div>
  );
}

function Footer() {
  const { go, open, protect, run, toast, products } = useShop();
  const [subEmail, setSubEmail] = useState("");
  const [subscribed, setSubscribed] = useState(false);
  const cats = values(products, "category").slice(0, 5);
  return (
    <footer className="siteFooter">
      <button
        className="backTop"
        onClick={() => window.scrollTo({ top: 0, behavior: "smooth" })}
      >
        <ChevronUp size={16} /> Back to top
      </button>
      <div className="footerMain">
        <div className="wrap footerGrid">
          <div className="footerBrandCol">
            <Brand />
            <p>
              An AI-powered full-stack e-commerce &amp; order management platform engineered with
              Java 21, Spring Boot, React 19, PostgreSQL, Redis, WebSockets, and Razorpay test
              integration.
            </p>
            <div className="footerNews">
              <small>Get deal alerts &amp; flash drops</small>
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  run(async () => {
                    const res = await api("newsletter", { email: subEmail });
                    setSubscribed(true);
                    setSubEmail("");
                    toast(res.message);
                  });
                }}
              >
                <input
                  type="email"
                  required
                  placeholder="you@example.com"
                  aria-label="Newsletter email"
                  value={subEmail}
                  onChange={(e) => setSubEmail(e.target.value)}
                />
                <button className="btn" type="submit">
                  <Mail size={15} /> {subscribed ? "Saved" : "Join"}
                </button>
              </form>
            </div>
          </div>
          <div>
            <h4>Shop Departments</h4>
            <button onClick={() => go("shop")}>All products</button>
            <button onClick={() => go("deals")}>Today’s flash deals</button>
            {cats.map((c) => (
              <button key={c} onClick={() => go("category/" + c)}>
                {c}
              </button>
            ))}
          </div>
          <div>
            <h4>Your Account</h4>
            <button onClick={() => protect("account")}>Profile &amp; rewards</button>
            <button onClick={() => protect("orders")}>Track orders &amp; invoices</button>
            <button onClick={() => go("wishlist")}>Saved wishlist</button>
            <button onClick={() => go("compare")}>Compare products</button>
            <button onClick={() => open("Ask AI")}>AI Shopping Assistant</button>
          </div>
          <div>
            <h4>Trust &amp; Engineering</h4>
            <button onClick={() => open("Help")}>Shipping &amp; returns policy</button>
            <a href="/docs" target="_blank" rel="noreferrer">
              OpenAPI / Swagger UI
            </a>
            <a href="/api/health" target="_blank" rel="noreferrer">
              System health endpoint
            </a>
            <button onClick={() => protect("admin")}>Admin console</button>
          </div>
        </div>
      </div>
      <div className="footerBottom">
        <div className="wrap between footerBottomRow">
          <div className="row">
            <ShieldCheck size={16} />
            <small>© {new Date().getFullYear()} Kharido. All rights reserved. · Test Mode</small>
          </div>
          <small className="footerCredit">
            Made with <Heart size={13} fill="currentColor" className="creditHeart" aria-label="love" /> by <b>Vaibhav Rane</b>
          </small>
          <div className="payPills">
            <span>UPI</span>
            <span>Cards</span>
            <span>NetBanking</span>
            <span>COD</span>
            <span>INR ₹</span>
          </div>
        </div>
      </div>
    </footer>
  );
}

createRoot(document.getElementById("root")).render(
  <ErrorBoundary>
    <App />
  </ErrorBoundary>,
);
