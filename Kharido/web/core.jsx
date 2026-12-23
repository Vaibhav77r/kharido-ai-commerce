import React, { useContext, useEffect, useState } from "react";
import {
  ArrowRight,
  X,
  Heart,
  Star,
  ShoppingBag,
  Plus,
  Check,
  GitCompareArrows,
  AlertTriangle,
  Truck,
} from "lucide-react";

export const Context = React.createContext(null);
export const useShop = () => useContext(Context);

export const money = (n) => "₹" + Number(n || 0).toLocaleString("en-IN");
export const date = (d) =>
  d
    ? new Date(d).toLocaleDateString("en-IN", {
        day: "numeric",
        month: "short",
        year: "numeric",
      })
    : "—";
export const dateTime = (d) =>
  d
    ? new Date(d).toLocaleString("en-IN", {
        day: "numeric",
        month: "short",
        hour: "2-digit",
        minute: "2-digit",
      })
    : "—";
export const pct = (p) => (p.mrp > p.price ? Math.round(100 * (1 - p.price / p.mrp)) : 0);
export const form = (e) => {
  e.preventDefault();
  return Object.fromEntries(new FormData(e.currentTarget));
};
export const keyOf = (l) => l.product + "/" + l.label;
export const values = (items, key) => [...new Set(items.map((p) => p[key]).filter(Boolean))];
export const cardImg = (p) =>
  p.images?.[0]?.match(/catalog\/(90|88|91)-/)
    ? p.images[1] || p.images[0]
    : p.images?.[0] || "/brand.svg";

export function saved(key, fallback) {
  const [v, set] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem(key)) ?? fallback;
    } catch {
      return fallback;
    }
  });
  return [
    v,
    (x) => {
      try {
        localStorage.setItem(key, JSON.stringify(x));
      } catch {
        // ignore quota issues
      }
      set(x);
    },
  ];
}

let token;
export async function api(path, data) {
  const isForm = data instanceof FormData;
  const res = await fetch(
    "/api/" + path,
    data === undefined
      ? {}
      : {
          method: "POST",
          headers: {
            ...(!isForm && { "Content-Type": "application/json" }),
            "X-CSRF-TOKEN": token,
          },
          body: isForm ? data : JSON.stringify(data),
        },
  );
  const result = await res.json().catch(() => null);
  if (!res.ok)
    throw Error(
      result?.message ||
        (res.status === 403
          ? "Access denied or session expired. Reload and try again."
          : res.status === 401
            ? "Please sign in to continue."
            : "Request failed. Please retry."),
    );
  if (path === "session" && result?.token) token = result.token;
  return result;
}

export function script(src) {
  return new Promise((resolve, reject) => {
    const existing = document.querySelector(`script[src="${src}"]`);
    if (existing) return resolve();
    const el = document.createElement("script");
    el.src = src;
    el.onload = resolve;
    el.onerror = () => reject(Error("Provider unavailable. Try again later."));
    document.head.append(el);
  });
}

export class ErrorBoundary extends React.Component {
  constructor(props) {
    super(props);
    this.state = { error: null };
  }
  static getDerivedStateFromError(error) {
    return { error };
  }
  render() {
    if (this.state.error) {
      return (
        <div className="empty box errorBox">
          <AlertTriangle size={40} />
          <h2>Something went wrong</h2>
          <p>An unexpected error interrupted this screen. Your cart and orders are safe.</p>
          <button
            className="btn"
            onClick={() => {
              this.setState({ error: null });
              location.hash = "home";
              location.reload();
            }}
          >
            Reload Kharido <ArrowRight />
          </button>
        </div>
      );
    }
    return this.props.children;
  }
}

export function Empty({
  title,
  desc = "Browse our latest deals and top-rated picks.",
  action = "Explore products",
  to = "shop",
}) {
  const { go } = useShop();
  return (
    <div className="empty">
      <div className="emptyIcon">
        <ShoppingBag size={36} />
      </div>
      <h2>{title}</h2>
      <p>{desc}</p>
      <button className="btn" onClick={() => go(to)}>
        {action}
        <ArrowRight />
      </button>
    </div>
  );
}

export function SkeletonGrid({ count = 10 }) {
  return (
    <div className="skeletonWrap" aria-busy="true" aria-label="Loading">
      <div className="skelHero shimmer" />
      <div className="grid">
        {Array.from({ length: count }, (_, i) => (
          <div className="skelCard" key={i}>
            <div className="skelImg shimmer" />
            <div className="skelLines">
              <div className="skelLine short shimmer" />
              <div className="skelLine shimmer" />
              <div className="skelLine med shimmer" />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

export function Sheet({ title, children, wide = false, className = "" }) {
  const { close } = useShop();
  useEffect(() => {
    const old = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = old;
    };
  }, []);
  return (
    <div
      className="veil"
      onMouseDown={(e) => e.target === e.currentTarget && close()}
    >
      <aside
        role="dialog"
        aria-modal="true"
        aria-label={title}
        className={(wide ? "wide " : "") + className}
      >
        <div className="between sheetTitle">
          <h2>{title}</h2>
          <button aria-label="Close" className="round" onClick={close}>
            <X />
          </button>
        </div>
        {children}
      </aside>
    </div>
  );
}

export function StatusPill({ status }) {
  const s = String(status || "").toLowerCase();
  const tone =
    s.includes("delivered") || s.includes("captured") || s.includes("collected") || s.includes("active") || s.includes("up")
      ? "toneOk"
      : s.includes("cancel") || s.includes("fail") || s.includes("expired") || s.includes("disabled")
        ? "toneBad"
        : s.includes("refund") || s.includes("pending") || s.includes("awaiting")
          ? "toneWarn"
          : "toneInfo";
  return <span className={"status " + tone}>{status}</span>;
}

export function Price({ p }) {
  const off = pct(p);
  return (
    <span className="price">
      <b>{money(p.price)}</b>
      {p.mrp > p.price && <del>{money(p.mrp)}</del>}
      {off > 0 && <span className="saveTag">{off}% off</span>}
    </span>
  );
}

export function StarBar({ value = 0, size = 14 }) {
  const v = Math.max(0, Math.min(5, Number(value) || 0));
  return (
    <span className="starBar" aria-label={`${v.toFixed(1)} out of 5 stars`}>
      {[1, 2, 3, 4, 5].map((n) => (
        <Star
          key={n}
          size={size}
          className={n <= Math.round(v) ? "starOn" : "starOff"}
          fill={n <= Math.round(v) ? "currentColor" : "none"}
        />
      ))}
    </span>
  );
}

export function Rating({ p }) {
  return p.votes ? (
    <span className="rating">
      <StarBar value={p.rating} size={13} />
      <b>{Number(p.rating).toFixed(1)}</b>
      <span>({p.votes})</span>
    </span>
  ) : (
    <small className="newBadge">New arrival</small>
  );
}

export function Like({ p }) {
  const { like, likes } = useShop();
  const on = likes.includes(p.id);
  return (
    <button
      className={"round heart " + (on ? "red" : "")}
      aria-pressed={on}
      aria-label={on ? "Remove from wishlist" : "Save to wishlist"}
      onClick={(e) => {
        e.stopPropagation();
        like(p.id);
      }}
    >
      <Heart size={16} fill={on ? "currentColor" : "none"} />
    </button>
  );
}

export function Card({ p, compare = false, wish = false }) {
  const { go, add, compareIds, toggleCompare } = useShop();
  const open = () => go("product/" + p.id);
  const off = pct(p);
  const isDeal = p.base > p.price && Date.parse(p.deal_until) > Date.now();
  const lowStock = p.stock > 0 && p.stock <= (p.low_stock_threshold ?? 5);
  return (
    <article className="card">
      <div className="cardMedia">
        <button className="photo" onClick={open} aria-label={p.name}>
          <img
            loading="lazy"
            className={p.images?.[0]?.endsWith("jpg") ? "cover" : ""}
            src={cardImg(p)}
            alt={p.name}
          />
        </button>
        <div className="cardBadges">
          {off > 0 && <span className={"off " + (isDeal ? "dealBadge" : "")}>{isDeal ? "DEAL · " : ""}{off}% OFF</span>}
          {lowStock && <span className="lowBadge">Only {p.stock} left</span>}
        </div>
        <Like p={p} />
      </div>
      <div className="cardBody">
        <div className="between cardMeta">
          <small className="maker">{p.brand}</small>
          {p.sales > 2 && <span className="bestsellerTag">Bestseller</span>}
        </div>
        <button className="productName" onClick={open}>
          {p.name}
        </button>
        <Rating p={p} />
        <div className="priceRow">
          <div className="priceStack">
            <div className="priceMain">
              <b>{money(p.price)}</b>
              {p.mrp > p.price && <del>{money(p.mrp)}</del>}
            </div>
            {p.price >= 999 && (
              <small className="shipHint">
                <Truck size={11} /> Free delivery
              </small>
            )}
          </div>
          <button
            className="quick"
            aria-label={"Add " + p.name + " to cart"}
            disabled={!p.stock}
            onClick={() =>
              p.variants.length > 1 ? open() : add(p, p.variants[0].label, 1, wish)
            }
          >
            {p.stock ? <Plus size={18} /> : <X size={16} />}
          </button>
        </div>
        {!p.stock && <small className="red outLabel">Out of stock</small>}
        {(compare || wish) && (
          <div className="cardFooter">
            {compare && (
              <button
                className={"compareToggle " + (compareIds.includes(p.id) ? "on" : "")}
                onClick={() => toggleCompare(p.id)}
              >
                {compareIds.includes(p.id) ? <Check size={14} /> : <GitCompareArrows size={14} />}
                {compareIds.includes(p.id) ? "Selected" : "Compare"}
              </button>
            )}
            {wish && p.stock > 0 && (
              <button
                className="outline full"
                onClick={() =>
                  p.variants.length === 1 ? add(p, p.variants[0].label, 1, true) : open()
                }
              >
                {p.variants.length > 1 ? "Choose options" : "Move to cart"}
              </button>
            )}
          </div>
        )}
      </div>
    </article>
  );
}

export function Grid({ items, compare, wish }) {
  return (
    <div className="grid">
      {items.map((p) => (
        <Card p={p} key={p.id} compare={compare} wish={wish} />
      ))}
    </div>
  );
}

export function Rail({ title, subtitle, items, route, icon, extra, limit = 5, compare = false }) {
  const { go } = useShop();
  if (!items.length) return null;
  return (
    <section className="rail surfaceSection">
      <div className="between heading railHead">
        <div className="row railTitle">
          {icon}
          <div>
            <h2>{title}</h2>
            {subtitle && <small>{subtitle}</small>}
          </div>
          {extra}
        </div>
        {route && (
          <button className="link" onClick={() => go(route)}>
            See all <ArrowRight size={15} />
          </button>
        )}
      </div>
      <Grid items={items.slice(0, limit)} compare={compare} />
    </section>
  );
}

export function Mini({ p, children }) {
  const { go } = useShop();
  return (
    <div className="mini">
      <button className="miniThumb" onClick={() => go("product/" + p.id)}>
        <img src={cardImg(p)} alt={p.name} />
      </button>
      <div className="grow">
        <button className="left miniName" onClick={() => go("product/" + p.id)}>
          {p.name}
        </button>
        <div className="row miniMeta">
          <b>{money(p.price)}</b>
          {p.mrp > p.price && <del>{money(p.mrp)}</del>}
        </div>
        {children}
      </div>
    </div>
  );
}

export function rank(products, history) {
  const context = history
    .map((id) => products.find((x) => x.id === id))
    .filter(Boolean);
  return products
    .filter((x) => x.stock && !history.includes(x.id))
    .map((p) => ({
      p,
      score: context.reduce(
        (score, h, i) =>
          score +
          (Number(p.category === h.category) * 4 +
            Number(p.subcategory && p.subcategory === h.subcategory) * 2.5 +
            Number(p.brand === h.brand) * 3 +
            Math.min(p.price, h.price) / Math.max(p.price, h.price)) /
            (1 + i * 0.3),
        0,
      ),
    }))
    .sort(
      (a, b) =>
        b.score - a.score || b.p.sales - a.p.sales || b.p.rating - a.p.rating,
    )
    .map((x) => x.p);
}

function near(a, b) {
  if (a === b) return true;
  if (a.length < 4 || Math.abs(a.length - b.length) > 1) return false;
  for (let i = 0; i < Math.max(a.length, b.length); i++)
    if (a[i] !== b[i])
      return (
        a.slice(i + 1) === b.slice(i + 1) ||
        a.slice(i + 1) === b.slice(i) ||
        a.slice(i) === b.slice(i + 1) ||
        (a[i] === b[i + 1] &&
          a[i + 1] === b[i] &&
          a.slice(i + 2) === b.slice(i + 2))
      );
  return false;
}

export function search(products, q) {
  if (!q.trim()) return products;
  let text = q.toLowerCase().replaceAll(",", "");
  const budget = text.match(/(?:under|below|up to|within|max)\s*₹?\s*(\d+)(k?)/);
  if (budget) text = text.replace(budget[0], "");
  const tokens = text
    .replace(/earphones/g, "earbuds")
    .replace(/coding/g, "programming")
    .replace(/cellphone|mobile phone/g, "smartphone")
    .replace(/perfumes?/g, "parfum")
    .replace(/shoes?/g, "sneakers")
    .split(/[^a-z0-9]+/)
    .filter(
      (w) =>
        w.length > 1 &&
        ![
          "suggest",
          "show",
          "for",
          "find",
          "want",
          "me",
          "the",
          "and",
          "with",
          "need",
          "best",
        ].includes(w),
    );
  return products
    .filter((p) => !budget || p.price <= +budget[1] * (budget[2] ? 1000 : 1))
    .map((p) => {
      const title = [p.name, p.brand, p.category, p.subcategory || ""].join(" ").toLowerCase();
      const more = [p.details, p.specs || ""].join(" ").toLowerCase();
      const words = title.split(/\W+/);
      const score = tokens.reduce(
        (n, t) =>
          n +
          (title.includes(t)
            ? 6
            : words.some((w) => near(w, t))
              ? 4
              : more.includes(t)
                ? 2
                : more.split(/[^a-z0-9]+/).some((w) => near(w, t))
                  ? 1
                  : 0),
        0,
      );
      return { p, score };
    })
    .filter((x) => !tokens.length || x.score > 0)
    .sort((a, b) => b.score - a.score || b.p.rating - a.p.rating)
    .map((x) => x.p);
}
