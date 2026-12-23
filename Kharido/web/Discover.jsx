import React, { useState, useEffect } from "react";
import {
  useShop,
  api,
  search,
  rank,
  Sheet,
  Grid,
  Rail,
  Mini,
  Like,
  Price,
  Rating,
  StarBar,
  Empty,
  values,
  pct,
  date,
  money,
  form,
  cardImg,
} from "./core";
import {
  ArrowRight,
  ChevronRight,
  ChevronDown,
  Truck,
  RefreshCw,
  ShieldCheck,
  SlidersHorizontal,
  GitCompareArrows,
  Sparkles,
  Send,
  Zap,
  Check,
  ThumbsUp,
  Award,
  ZoomIn,
  X,
  Tag,
  ShoppingBag,
  Flame,
  TrendingUp,
  Cpu,
} from "lucide-react";

function Clock({ until }) {
  const [time, set] = useState(Date.now());
  useEffect(() => {
    const t = setInterval(() => set(Date.now()), 1000);
    return () => clearInterval(t);
  }, []);
  if (!until) return null;
  const s = Math.max(0, Math.floor((Date.parse(until) - time) / 1000));
  return (
    <div className="clock">
      <span>Ends in</span>
      {s >= 86400 && <b>{Math.floor(s / 86400)}d</b>}
      {[Math.floor(s / 3600) % 24, Math.floor(s / 60) % 60, s % 60].map((n, i) => (
        <React.Fragment key={i}>
          {i > 0 && ":"}
          <b>{("" + n).padStart(2, "0")}</b>
        </React.Fragment>
      ))}
    </div>
  );
}

function collections({ products, recent, trends, me, byId }) {
  const sorted = [...products].sort((a, b) => b.sales - a.sales || b.rating - a.rating);
  const deals = products.filter(
    (p) => p.base > p.price && Date.parse(p.deal_until) > Date.now() && p.stock,
  );
  const typeOrder = ["Wearables", "Fashion", "Audio", "Beauty", "Electronics", "Home & Living"];
  const featured = typeOrder.map((c) => deals.find((p) => p.category === c)).filter(Boolean);
  const seen = recent.map(byId).filter(Boolean);
  const history = [...recent, ...(me.bought || [])];
  const popular = trends.map(byId).filter(Boolean);
  return {
    best: sorted.filter((p) => p.sales > 0).length ? sorted.filter((p) => p.sales > 0) : sorted.slice(0, 10),
    trending: [...new Set([...popular, ...sorted])],
    deals: [...new Set([...featured, ...deals])],
    recent: seen,
    recommended: rank(products, history),
    personal: history.length > 0,
  };
}

function Hero() {
  const { go } = useShop();
  const [slide, S] = useState(0);
  const pages = [
    {
      tag: "FESTIVE TECH EVENT",
      title: "Upgrade your",
      accent: "everyday setup.",
      desc: "Flagship headphones, smartphones, laptops & smartwatches with instant savings.",
      cta: "Shop electronics",
      route: "search/audio electronics wearables",
      imgs: ["123-0", "101-0", "106-0"],
    },
    {
      tag: "STYLE EDIT · UP TO 40% OFF",
      title: "Step into",
      accent: "fresh arrivals.",
      desc: "Sneakers, everyday essentials and signature fragrances curated for you.",
      cta: "Explore fashion",
      route: "category/Fashion",
      imgs: ["154-0", "88-1", "90-2"],
    },
    {
      tag: "LIVING & WORKSPACE",
      title: "Design a calmer",
      accent: "modern space.",
      desc: "Furniture, lighting, decor and desk gear built for everyday comfort.",
      cta: "Shop home",
      route: "category/Home & Living",
      imgs: ["46-0", "14-0", "51-0"],
    },
  ];
  useEffect(() => {
    const id = setInterval(() => S((x) => (x + 1) % pages.length), 6500);
    return () => clearInterval(id);
  }, []);
  const a = pages[slide];
  return (
    <section className={"hero theme" + slide}>
      <div className="heroCopy" key={slide}>
        <div className="eyebrow">
          <Zap fill="currentColor" size={13} />
          {a.tag}
        </div>
        <h1>
          {a.title} <span>{a.accent}</span>
        </h1>
        <p>{a.desc}</p>
        <div className="heroCtas">
          <button className="btn" onClick={() => go(a.route)}>
            {a.cta}
            <ArrowRight size={17} />
          </button>
          <button className="heroGhost" onClick={() => go("deals")}>
            View flash deals
          </button>
        </div>
      </div>
      <div className="collage">
        <div className="rings" />
        {a.imgs.map((id, i) => (
          <img
            key={id}
            className={"heroImg h" + i}
            src={"/catalog/" + id + ".webp"}
            alt=""
          />
        ))}
      </div>
      <div className="heroDots">
        {pages.map((x, i) => (
          <button
            aria-label={x.tag}
            className={i === slide ? "active" : ""}
            key={i}
            onClick={() => S(i)}
          />
        ))}
      </div>
      <button
        className="heroNext"
        aria-label="Next banner"
        onClick={() => S((slide + 1) % pages.length)}
      >
        <ChevronRight size={18} />
      </button>
    </section>
  );
}

function BentoRow({ products, deals }) {
  const { go, open } = useShop();
  const pickCats = [
    {
      title: "Tech & Audio Picks",
      route: "category/Audio",
      cta: "Shop audio",
      items: products.filter((p) => ["Audio", "Electronics", "Wearables"].includes(p.category)).slice(0, 4),
    },
    {
      title: "Fashion & Footwear",
      route: "category/Fashion",
      cta: "Explore style",
      items: products.filter((p) => p.category === "Fashion").slice(0, 4),
    },
    {
      title: "Home & Workspace",
      route: "category/Home & Living",
      cta: "Refresh your space",
      items: products.filter((p) => ["Home & Living", "Workspace"].includes(p.category)).slice(0, 4),
    },
    {
      title: "Lightning Deals",
      route: "deals",
      cta: "See all deals",
      items: deals.slice(0, 4),
      accent: true,
    },
  ];
  return (
    <section className="bentoGrid">
      {pickCats.map((b) => (
        <div className="bentoCard" key={b.title}>
          <div className="between">
            <h3>{b.title}</h3>
            {b.accent && <span className="dealDot">LIVE</span>}
          </div>
          <div className="quadGrid">
            {b.items.map((p) => (
              <button
                key={p.id}
                className="quadTile"
                onClick={() => go("product/" + p.id)}
              >
                <div className="quadImg">
                  <img
                    className={p.images?.[0]?.endsWith("jpg") ? "cover" : ""}
                    src={cardImg(p)}
                    alt={p.name}
                    loading="lazy"
                  />
                  {pct(p) > 0 && <span className="miniOff">-{pct(p)}%</span>}
                </div>
                <small>{p.name}</small>
              </button>
            ))}
          </div>
          <button
            className="link"
            onClick={() => (b.accent && !b.items.length ? open("Ask AI") : go(b.route))}
          >
            {b.cta} <ArrowRight size={14} />
          </button>
        </div>
      ))}
    </section>
  );
}

function CategoryStrip({ products }) {
  const { go } = useShop();
  const cats = values(products, "category");
  return (
    <section className="surfaceSection catStripSec">
      <div className="between railHead">
        <h2>Shop by category</h2>
        <button className="link" onClick={() => go("shop")}>
          All departments <ArrowRight size={15} />
        </button>
      </div>
      <div className="catStrip">
        {cats.map((c) => {
          const sample = products.find((p) => p.category === c);
          return (
            <button key={c} className="catTile" onClick={() => go("category/" + c)}>
              <div className="catTileImg">
                {sample && (
                  <img
                    className={sample.images?.[0]?.endsWith("jpg") ? "cover" : ""}
                    src={cardImg(sample)}
                    alt={c}
                    loading="lazy"
                  />
                )}
              </div>
              <span>{c}</span>
            </button>
          );
        })}
      </div>
    </section>
  );
}

export function Home() {
  const shop = useShop();
  const { products, go, open, trends, session } = shop;
  const groups = collections(shop);
  const deadline = groups.deals.map((x) => x.deal_until).filter(Boolean).sort()[0];
  const [offers, setOffers] = useState([]);
  useEffect(() => {
    api("offers").then(setOffers).catch(() => {});
  }, []);

  return (
    <div className="homeFlow">
      <Hero />
      <BentoRow products={products} deals={groups.deals} />
      {offers.length > 0 && (
        <section className="couponRibbon">
          <div className="row couponLead">
            <Tag size={18} />
            <b>Active Coupons</b>
          </div>
          <div className="couponList">
            {offers.slice(0, 3).map((o) => (
              <button
                key={o.code}
                className="couponPill"
                onClick={() => {
                  navigator.clipboard?.writeText(o.code).catch(() => {});
                  shop.toast(`Copied ${o.code} — apply at checkout!`);
                }}
              >
                <code>{o.code}</code>
                <span>
                  {o.percent_off}% off orders ₹{Number(o.minimum).toLocaleString("en-IN")}+
                </span>
              </button>
            ))}
          </div>
        </section>
      )}
      <Rail
        title="Today’s Flash Deals"
        subtitle="Limited-time price drops calculated server-side"
        icon={
          <div className="bolt">
            <Flame fill="currentColor" size={22} />
          </div>
        }
        extra={<Clock until={deadline} />}
        items={groups.deals}
        route="deals"
      />
      <CategoryStrip products={products} />
      <div className="promise">
        {[
          [Truck, "Free Delivery", "On orders ₹999+ (Express available)"],
          [ShieldCheck, "Secure Razorpay Checkout", "Server-verified HMAC signatures"],
          [RefreshCw, "Easy Returns & Refunds", "Track every step live in Orders"],
          [
            Sparkles,
            "AI Shopping Copilot",
            session.aiMode && session.aiMode !== "local-hybrid"
              ? `Powered by ${session.aiMode}`
              : "Smart hybrid search & compare",
          ],
        ].map(([Icon, label, desc], i) => (
          <button key={label} onClick={() => open(i === 3 ? "Ask AI" : "Help")}>
            <div className="promiseIcon">
              <Icon size={22} />
            </div>
            <span>
              <b>{label}</b>
              <small>{desc}</small>
            </span>
          </button>
        ))}
      </div>
      {groups.personal && (
        <Rail
          title="Picked for you"
          subtitle="Personalized from your browsing & order history"
          icon={<Sparkles className="accentPurple" size={20} />}
          items={groups.recommended}
          route="recommended"
        />
      )}
      <Rail
        title={trends.length ? "Trending Now" : "Top Rated"}
        subtitle={trends.length ? "Most viewed in the last 7 days (Redis-cached)" : "Highest rated across Kharido"}
        icon={<TrendingUp className="accentOrange" size={20} />}
        items={groups.trending}
        route="trending"
      />
      <section className="aiBanner">
        <div className="aiBannerCopy">
          <span className="aiTag">
            <Cpu size={14} /> KHARIDO AI COPILOT
          </span>
          <h2>Not sure what to buy? Ask our AI assistant.</h2>
          <p>
            Describe your budget, use case, or compare two models side-by-side — grounded in live
            inventory, prices, and verified reviews.
          </p>
        </div>
        <div className="aiBannerActions">
          <button className="btn" onClick={() => open("Ask AI")}>
            <Sparkles size={17} /> Ask AI
          </button>
          <button className="aiPromptBtn" onClick={() => go("search/laptop under 60000")}>
            “Laptops under ₹60,000”
          </button>
          <button className="aiPromptBtn" onClick={() => go("search/headphones under 4000")}>
            “Best headphones under ₹4k”
          </button>
        </div>
      </section>
      <div className="promos">
        {[
          ["Style Essentials", "Fashion", "Sneakers, layers & accessories", "90-1", "promoWarm"],
          ["Work Anywhere", "Workspace", "Laptops, keyboards & studio gear", "78-0", "promoCool"],
          ["Pure Sound", "Audio", "Noise-cancelling headphones & earbuds", "101-0", "promoMint"],
        ].map(([title, c, sub, img, cls]) => (
          <button key={c} className={"promoCard " + cls} onClick={() => go("category/" + c)}>
            <span>
              <small>{c.toUpperCase()}</small>
              <h3>{title}</h3>
              <p>{sub}</p>
              <b>
                Shop now <ArrowRight size={14} />
              </b>
            </span>
            <img src={"/catalog/" + img + ".webp"} alt={title} loading="lazy" />
          </button>
        ))}
      </div>
      <Rail
        title="Bestsellers"
        subtitle="Most popular choices across shoppers"
        items={groups.best}
        route="best"
      />
      <Rail title="Recently viewed" items={groups.recent} route="recent" />
      <section className="surfaceSection">
        <div className="between heading railHead">
          <div>
            <h2>Explore the catalog</h2>
            <small>Select items to compare specs side-by-side</small>
          </div>
          <button className="link" onClick={() => go("shop")}>
            All {products.length} products <ArrowRight size={15} />
          </button>
        </div>
        <Grid items={products.slice(0, 10)} compare />
        <button className="outline center" onClick={() => go("shop")}>
          Browse all {products.length} products <ArrowRight size={16} />
        </button>
      </section>
    </div>
  );
}

export function Listing() {
  const shop = useShop();
  const { products, page, arg, go, run } = shop;
  const groups = collections(shop);
  const [category, C] = useState(page === "category" ? arg : "");
  const [filter, F] = useState({});
  const [sort, S] = useState("Featured");
  const [limit, L] = useState(20);
  const [more, M] = useState(false);
  const [semantic, E] = useState(null);

  const title = {
    shop: "All products",
    category: arg,
    search: "Results for “" + arg + "”",
    deals: "Flash deals",
    trending: "Trending now",
    recommended: "Picked for you",
    best: "Bestsellers",
    recent: "Recently viewed",
  }[page];

  const source =
    page === "search" ? semantic || search(products, arg || "") : groups[page] || products;

  let rows = source.filter(
    (p) =>
      (!category || p.category === category) &&
      (!filter.subcategory || p.subcategory === filter.subcategory) &&
      (!filter.brand || p.brand === filter.brand) &&
      (!filter.min || p.price >= +filter.min) &&
      (!filter.max || p.price <= +filter.max) &&
      (!filter.rating || p.rating >= +filter.rating) &&
      (!filter.dealsOnly || p.base > p.price) &&
      (!filter.stock || p.stock > 0),
  );

  if (sort !== "Featured") {
    rows = [...rows].sort(
      (a, b) =>
        ({
          "Lowest price": a.price - b.price,
          "Highest price": b.price - a.price,
          "Biggest discount": pct(b) - pct(a),
          "Top rated": b.rating - a.rating,
          Newest: b.id - a.id,
          Popularity: b.sales - a.sales || b.votes - a.votes,
        })[sort],
    );
  }

  const field = (k, v) => F({ ...filter, [k]: v });
  const subcats = values(
    source.filter((p) => !category || p.category === category),
    "subcategory",
  );
  const activeCount = Object.values(filter).filter(Boolean).length + (category && page !== "category" ? 1 : 0);

  return (
    <section className="surfaceSection">
      <div className="crumb">
        <button onClick={() => go("home")}>Home</button> <ChevronRight size={13} />{" "}
        <span>{title}</span>
      </div>
      <div className="between heading listHead">
        <div>
          <h1>{title}</h1>
          <small>
            Showing {Math.min(limit, rows.length)} of {rows.length} matching products
          </small>
        </div>
        <div className="row listControls">
          {page === "search" && (
            <button
              className="ask"
              onClick={() =>
                semantic
                  ? E(null)
                  : run(async () => E((await api("advice", { query: arg })).picks))
              }
            >
              <Sparkles size={15} />
              {semantic ? "All results" : "AI picks"}
            </button>
          )}
          <button className={"outline " + (more ? "chosen" : "")} onClick={() => M(!more)}>
            <SlidersHorizontal size={15} /> Filters {activeCount > 0 ? `(${activeCount})` : ""}
          </button>
          <select aria-label="Sort" value={sort} onChange={(e) => S(e.target.value)}>
            {[
              "Featured",
              "Popularity",
              "Lowest price",
              "Highest price",
              "Biggest discount",
              "Top rated",
              "Newest",
            ].map((x) => (
              <option key={x}>{x}</option>
            ))}
          </select>
        </div>
      </div>

      {subcats.length > 1 && (
        <div className="chipRow filterQuickRow">
          <button
            className={"filterChip " + (!filter.subcategory ? "on" : "")}
            onClick={() => field("subcategory", "")}
          >
            All types
          </button>
          {subcats.map((sc) => (
            <button
              key={sc}
              className={"filterChip " + (filter.subcategory === sc ? "on" : "")}
              onClick={() => field("subcategory", filter.subcategory === sc ? "" : sc)}
            >
              {sc}
            </button>
          ))}
        </div>
      )}

      {more && (
        <div className="filterPanel">
          <label>
            Category
            <select value={category} onChange={(e) => C(e.target.value)}>
              <option value="">All categories</option>
              {values(source, "category").map((c) => (
                <option key={c}>{c}</option>
              ))}
            </select>
          </label>
          <label>
            Brand
            <select value={filter.brand || ""} onChange={(e) => field("brand", e.target.value)}>
              <option value="">All brands</option>
              {values(source, "brand")
                .sort()
                .map((c) => (
                  <option key={c}>{c}</option>
                ))}
            </select>
          </label>
          {["min", "max"].map((k) => (
            <label key={k}>
              {k === "min" ? "Min ₹" : "Max ₹"}
              <input
                type="number"
                min="0"
                placeholder={k === "min" ? "0" : "Any"}
                value={filter[k] || ""}
                onChange={(e) => field(k, e.target.value)}
              />
            </label>
          ))}
          <label>
            Customer rating
            <select value={filter.rating || ""} onChange={(e) => field("rating", e.target.value)}>
              <option value="">All ratings</option>
              <option value="4">4★ and up</option>
              <option value="3">3★ and up</option>
            </select>
          </label>
          <div className="checkGroup">
            <label className="check">
              <input
                type="checkbox"
                checked={!!filter.stock}
                onChange={(e) => field("stock", e.target.checked)}
              />
              In stock
            </label>
            <label className="check">
              <input
                type="checkbox"
                checked={!!filter.dealsOnly}
                onChange={(e) => field("dealsOnly", e.target.checked)}
              />
              Flash deals
            </label>
          </div>
          <button
            className="link"
            onClick={() => {
              C("");
              F({});
            }}
          >
            Clear all
          </button>
        </div>
      )}

      {rows.length ? (
        <Grid items={rows.slice(0, limit)} compare />
      ) : (
        <Empty
          title="No matching products"
          desc="Try broadening your search, removing a filter, or asking Ask AI for recommendations."
        />
      )}
      {limit < rows.length && (
        <button className="outline center" onClick={() => L(limit + 20)}>
          Load more ({rows.length - limit} left) <ChevronDown size={16} />
        </button>
      )}
    </section>
  );
}

export function Compare() {
  const { compareIds, byId, toggleCompare, clearCompare, go, add } = useShop();
  const items = compareIds.map(byId).filter(Boolean);
  const [ai, setAi] = useState(null);
  const [loadingAi, setLoadingAi] = useState(false);

  useEffect(() => {
    if (items.length < 2) {
      setAi(null);
      return;
    }
    setLoadingAi(true);
    api("advice/compare", { ids: items.map((p) => p.id) })
      .then(setAi)
      .catch(() => setAi(null))
      .finally(() => setLoadingAi(false));
  }, [compareIds.join(",")]);

  const badgeFor = (id) => {
    if (!ai?.winners) return null;
    const tags = [];
    if (ai.winners.bestValue === id) tags.push("Best Value");
    if (ai.winners.highestRated === id) tags.push("Top Rated");
    if (ai.winners.lowestPrice === id) tags.push("Lowest Price");
    return tags;
  };

  return (
    <section className="surfaceSection">
      <div className="between heading">
        <div>
          <h1>Compare products</h1>
          <small>Side-by-side specification, price &amp; rating matrix</small>
        </div>
        <div className="row">
          {items.length > 0 && (
            <button className="outline" onClick={clearCompare}>
              Clear all
            </button>
          )}
          <button onClick={() => go("shop")} className="btn">
            Add items
          </button>
        </div>
      </div>

      {items.length >= 2 && (
        <div className="insight aiCompareBox">
          <div className="row">
            <Sparkles size={18} />
            <b>AI Comparison Verdict</b>
            {ai?.mode && <small className="modeTag">{ai.mode}</small>}
          </div>
          <p>{loadingAi ? "Analyzing prices, ratings, and discounts…" : ai?.verdict}</p>
        </div>
      )}

      {items.length ? (
        <div className="scroll">
          <table className="compareTable">
            <thead>
              <tr>
                <th>Attribute</th>
                {items.map((p) => {
                  const tags = badgeFor(p.id) || [];
                  return (
                    <th key={p.id} className="cmpHeader">
                      {tags.length > 0 && (
                        <div className="cmpBadges">
                          {tags.map((t) => (
                            <span key={t} className="winnerBadge">
                              <Award size={12} /> {t}
                            </span>
                          ))}
                        </div>
                      )}
                      <button className="cmpImgBtn" onClick={() => go("product/" + p.id)}>
                        <img src={cardImg(p)} alt={p.name} />
                      </button>
                      <button className="cmpName" onClick={() => go("product/" + p.id)}>
                        {p.name}
                      </button>
                      <div className="cmpActions">
                        <button
                          className="btn"
                          disabled={!p.stock}
                          onClick={() => add(p, (p.variants.find((v) => v.stock) || p.variants[0]).label, 1)}
                        >
                          Add to cart
                        </button>
                        <button className="link" onClick={() => toggleCompare(p.id)}>
                          Remove
                        </button>
                      </div>
                    </th>
                  );
                })}
              </tr>
            </thead>
            <tbody>
              {[
                ["Brand", (p) => p.brand],
                ["Category", (p) => p.category + (p.subcategory ? ` / ${p.subcategory}` : "")],
                ["Price", (p) => <Price p={p} />],
                ["Discount", (p) => (pct(p) > 0 ? `${pct(p)}% off` : "Standard price")],
                ["Rating", (p) => <Rating p={p} />],
                ["Availability", (p) => (p.stock > 0 ? `${p.stock} in stock` : "Sold out")],
                ["Options", (p) => p.variants.map((v) => v.label).join(", ")],
                ["Overview", (p) => p.details],
                ["Specifications", (p) => <span className="pre">{p.specs || "—"}</span>],
              ].map(([label, render]) => (
                <tr key={label}>
                  <th>{label}</th>
                  {items.map((p) => (
                    <td key={p.id}>{render(p)}</td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <Empty
          title="Choose up to four items"
          desc="Tap Compare on any product card to evaluate specs and prices side by side."
        />
      )}
    </section>
  );
}

function Reviews({ p }) {
  const { me, run, refresh, busy, toast } = useShop();
  const [reviews, R] = useState([]);
  const [summary, setSummary] = useState(null);
  const [starFilter, setStarFilter] = useState(0);
  const [verifiedOnly, setVerifiedOnly] = useState(false);

  const load = () =>
    Promise.all([
      api("products/" + p.id + "/reviews").then(R),
      api("products/" + p.id + "/summary").then(setSummary),
    ]);

  useEffect(() => {
    load().catch(() => toast("Reviews unavailable", true));
  }, [p.id]);

  const visible = reviews.filter(
    (r) => (!starFilter || r.stars === starFilter) && (!verifiedOnly || r.verified),
  );

  return (
    <section className="box reviews">
      <div className="between heading">
        <h2>Customer reviews &amp; sentiment</h2>
        {summary?.overallSentiment && (
          <span className="sentimentBadge">
            <Sparkles size={14} /> {summary.overallSentiment}
          </span>
        )}
      </div>

      <div className="reviewGrid">
        <div className="reviewStats">
          <div className="bigRating">
            <strong>{summary ? Number(summary.average).toFixed(1) : Number(p.rating || 0).toFixed(1)}</strong>
            <div>
              <StarBar value={summary?.average ?? p.rating} size={18} />
              <small>
                {summary?.total ?? p.votes} ratings · {summary?.verifiedCount ?? 0} verified buyers
              </small>
            </div>
          </div>
          <div className="histogram">
            {(summary?.breakdown || [5, 4, 3, 2, 1].map((s) => ({ stars: s, count: 0, percent: 0 }))).map(
              (b) => (
                <button
                  key={b.stars}
                  className={"histRow " + (starFilter === b.stars ? "active" : "")}
                  onClick={() => setStarFilter(starFilter === b.stars ? 0 : b.stars)}
                >
                  <span>{b.stars}★</span>
                  <div className="histBar">
                    <div style={{ width: `${b.percent}%` }} />
                  </div>
                  <small>{b.percent}%</small>
                </button>
              ),
            )}
          </div>
        </div>

        <div className="reviewInsights">
          {summary && summary.total > 0 ? (
            <div className="insight noMargin">
              <div className="between">
                <b>
                  <Sparkles size={16} /> AI Review Summary
                </b>
                <small>{summary.mode}</small>
              </div>
              <p>{summary.summary}</p>
              <div className="sentimentSplit">
                <span className="sentPos">{summary.sentiment.positivePercent}% Positive</span>
                <span className="sentNeu">{summary.sentiment.neutral} Neutral</span>
                <span className="sentNeg">{summary.sentiment.negative} Critical</span>
              </div>
              {summary.pros?.length > 0 && (
                <div className="tagRow">
                  <small>Mentioned pros:</small>
                  {summary.pros.map((w) => (
                    <span className="proTag" key={w}>
                      + {w}
                    </span>
                  ))}
                </div>
              )}
              {summary.cons?.length > 0 && (
                <div className="tagRow">
                  <small>Watchouts:</small>
                  {summary.cons.map((w) => (
                    <span className="conTag" key={w}>
                      − {w}
                    </span>
                  ))}
                </div>
              )}
            </div>
          ) : (
            <div className="insight noMargin">
              <p>Be the first verified buyer to review this product after delivery.</p>
            </div>
          )}

          {me.bought?.includes(p.id) && (
            <form
              className="writeReviewForm"
              onSubmit={(e) => {
                const data = form(e);
                run(async () => {
                  await api("products/" + p.id + "/reviews", {
                    ...data,
                    stars: +data.stars,
                  });
                  await load();
                  await refresh();
                  toast("Your review was saved");
                });
              }}
            >
              <label>
                Rate your delivered purchase
                <select name="stars">
                  {[5, 4, 3, 2, 1].map((i) => (
                    <option key={i} value={i}>
                      {i} stars
                    </option>
                  ))}
                </select>
              </label>
              <textarea
                name="body"
                placeholder="What stood out?"
                maxLength={800}
                required
              />
              <button disabled={busy} className="btn">
                Save review
              </button>
            </form>
          )}
        </div>
      </div>

      <div className="row reviewFilterRow">
        {starFilter > 0 && (
          <button className="filterChip on" onClick={() => setStarFilter(0)}>
            {starFilter}★ only <X size={13} />
          </button>
        )}
        <label className="check">
          <input
            type="checkbox"
            checked={verifiedOnly}
            onChange={(e) => setVerifiedOnly(e.target.checked)}
          />
          Verified purchases only
        </label>
      </div>

      <div className="reviewList">
        {visible.length === 0 && <p>No reviews match the selected filter.</p>}
        {visible.map((r) => (
          <div className="review" key={r.id || r.author + r.body}>
            <div className="between">
              <div className="row">
                <b>{r.author}</b>
                <StarBar value={r.stars} size={13} />
                <span className={r.verified ? "verifiedTag" : "sampleTag"}>
                  {r.verified ? "Verified purchase" : "Sample review"}
                </span>
                {r.sentiment && (
                  <span className={"sentDot " + r.sentiment}>{r.sentiment}</span>
                )}
              </div>
              {r.created && <small>{date(r.created)}</small>}
            </div>
            <p>{r.body}</p>
            {r.id && (
              <button
                className="helpfulBtn"
                onClick={() =>
                  api(`products/${p.id}/reviews/${r.id}/helpful`, {})
                    .then(() => load())
                    .catch(() => {})
                }
              >
                <ThumbsUp size={13} /> Helpful ({r.helpful_votes || 0})
              </button>
            )}
          </div>
        ))}
      </div>
    </section>
  );
}

export function Product({ p }) {
  const {
    products,
    go,
    open,
    pin,
    likes,
    add,
    checkout,
    toggleCompare,
    compareIds,
    byId,
    toast,
  } = useShop();
  const [index, I] = useState(0);
  const [zoom, setZoom] = useState(false);
  const [label, L] = useState((p.variants.find((v) => v.stock) || p.variants[0]).label);
  const [qty, Q] = useState(1);
  const [together, T] = useState([]);
  const [offers, setOffers] = useState([]);

  const stock = p.variants.find((v) => v.label === label)?.stock || 0;
  useEffect(() => {
    api("together/" + p.id).then(T).catch(() => {});
    api("offers").then(setOffers).catch(() => {});
    I(0);
  }, [p.id]);

  const related = rank(products, [p.id]).filter((x) => x.category === p.category);
  const paired = together.map(byId).filter(Boolean);
  const specRows = (p.specs || "")
    .split("\n")
    .map((s) => s.trim())
    .filter(Boolean)
    .map((line) => {
      const idx = line.indexOf(":");
      return idx > 0 ? [line.slice(0, idx).trim(), line.slice(idx + 1).trim()] : ["Detail", line];
    });
  const isDeal = p.base > p.price && Date.parse(p.deal_until) > Date.now();

  return (
    <>
      <div className="crumb">
        <button onClick={() => go("home")}>Home</button> <ChevronRight size={13} />
        <button onClick={() => go("category/" + p.category)}>{p.category}</button>
        {p.subcategory && (
          <>
            <ChevronRight size={13} />
            <button onClick={() => go("search/" + p.subcategory)}>{p.subcategory}</button>
          </>
        )}
        <ChevronRight size={13} /> <span>{p.name}</span>
      </div>

      <div className="pdpShell surfaceSection">
        <div className="detail">
          <div className="galleryCol">
            <div className="gallery">
              <img
                src={p.images[index] || p.images[0]}
                alt={p.name}
                onClick={() => setZoom(true)}
              />
              {pct(p) > 0 && (
                <span className={"off pdpOff " + (isDeal ? "dealBadge" : "")}>
                  {isDeal ? "FLASH DEAL · " : ""}
                  {pct(p)}% OFF
                </span>
              )}
              <Like p={p} />
              <button
                className="round zoomBtn"
                aria-label="Zoom image"
                onClick={() => setZoom(true)}
              >
                <ZoomIn size={16} />
              </button>
            </div>
            <div className="row thumbs">
              {p.images.map((url, i) => (
                <button
                  className={index === i ? "chosen" : ""}
                  onClick={() => I(i)}
                  key={i}
                >
                  <img src={url} alt={"View " + (i + 1)} />
                </button>
              ))}
            </div>
          </div>

          <section className="buy">
            <div className="row">
              <button className="brandPill" onClick={() => go("search/" + p.brand)}>
                {p.brand}
              </button>
              {p.sales > 2 && <span className="bestsellerTag">Bestseller</span>}
            </div>
            <h1>{p.name}</h1>
            <div className="row pdpMeta">
              <Rating p={p} />
              {p.sales > 0 && <small>{p.sales}+ sold recently</small>}
            </div>

            <div className="pdpPriceBox">
              <div className="row">
                <Price p={p} />
              </div>
              <small>Inclusive of estimated 18% GST · Free standard delivery over ₹999</small>
              {isDeal && <Clock until={p.deal_until} />}
            </div>

            <p className="pdpDesc">{p.details}</p>

            {offers.length > 0 && (
              <div className="offerMini">
                <Tag size={15} />
                <span>
                  Use <b>{offers[0].code}</b> for {offers[0].percent_off}% off orders ₹
                  {Number(offers[0].minimum).toLocaleString("en-IN")}+
                </span>
                <button
                  className="link"
                  onClick={() => {
                    navigator.clipboard?.writeText(offers[0].code).catch(() => {});
                    toast("Coupon " + offers[0].code + " copied");
                  }}
                >
                  Copy
                </button>
              </div>
            )}

            <div className="variantSection">
              <b>Option: <span>{label}</span></b>
              <div className="row options">
                {p.variants.map((v) => (
                  <button
                    key={v.label}
                    className={
                      "outline variantPill " +
                      (label === v.label ? "chosen " : "") +
                      (!v.stock ? "soldOut" : "")
                    }
                    onClick={() => {
                      L(v.label);
                      Q(1);
                    }}
                  >
                    {v.label}
                    {v.stock === 0 && <small>(out)</small>}
                  </button>
                ))}
              </div>
            </div>

            <div className="buyBox">
              <div className="between">
                <label className="row">
                  Qty
                  <select
                    aria-label="Quantity"
                    value={qty}
                    onChange={(e) => Q(+e.target.value)}
                  >
                    {Array.from({ length: Math.min(20, Math.max(1, stock)) }, (_, i) => (
                      <option key={i}>{i + 1}</option>
                    ))}
                  </select>
                </label>
                <b className={stock === 0 ? "red" : stock <= 5 ? "warnText" : "green"}>
                  {stock === 0
                    ? "Sold out"
                    : stock <= 5
                      ? `Only ${stock} left — order soon`
                      : `In stock (${stock} available)`}
                </b>
              </div>

              <div className="actions">
                <button
                  className="outline"
                  disabled={!stock}
                  onClick={() => add(p, label, qty)}
                >
                  <ShoppingBag size={17} />
                  Add to cart
                </button>
                <button
                  className="btn"
                  disabled={!stock}
                  onClick={() => checkout({ product: p.id, label, qty })}
                >
                  Buy now <ArrowRight size={17} />
                </button>
              </div>

              <div className="row pdpUtils">
                <button className="sub" onClick={() => toggleCompare(p.id)}>
                  <GitCompareArrows size={15} />{" "}
                  {compareIds.includes(p.id) ? "Remove comparison" : "Compare"}
                </button>
                {likes.includes(p.id) && (
                  <button
                    className="link"
                    disabled={!stock}
                    onClick={() => add(p, label, qty, true)}
                  >
                    Move from wishlist
                  </button>
                )}
              </div>
            </div>

            <button className="delivery" onClick={() => open("Delivery")}>
              <Truck size={19} />
              <span>
                <b>Estimated delivery: {date(Date.now() + 4 * 86400000)}</b>
                <small>
                  Express available (2 days) · Deliver to {pin || "Set Indian PIN code"}
                </small>
              </span>
              <ChevronRight size={16} />
            </button>

            <div className="trustRow">
              <span><ShieldCheck size={15} /> Verified Payments</span>
              <span><RefreshCw size={15} /> Easy Returns</span>
              <span><Tag size={15} /> Genuine Stock</span>
            </div>

            {specRows.length > 0 && (
              <details open className="specsPanel">
                <summary>Specifications &amp; Details</summary>
                <table className="specsTable">
                  <tbody>
                    {specRows.map(([k, v], i) => (
                      <tr key={i}>
                        <th>{k}</th>
                        <td>{v}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </details>
            )}
          </section>
        </div>
      </div>

      {zoom && (
        <div className="lightbox" onClick={() => setZoom(false)}>
          <button className="round lbClose" aria-label="Close zoom" onClick={() => setZoom(false)}>
            <X />
          </button>
          <img
            src={p.images[index] || p.images[0]}
            alt={p.name}
            onClick={(e) => e.stopPropagation()}
          />
        </div>
      )}

      <Rail
        title={paired.length ? "Frequently bought together" : "Complete the collection"}
        subtitle={paired.length ? "Based on real customer baskets" : "Complementary items across Kharido"}
        items={paired.length ? paired : rank(products, [p.id]).filter((x) => x.category !== p.category)}
      />
      <Rail title="Similar products" items={related} route={"category/" + p.category} />
      <Reviews p={p} />
    </>
  );
}

export function Assistant() {
  const { chat, J, run, go, byId, busy, add, toggleCompare } = useShop();
  const [q, Q] = useState("");
  const [status, setStatus] = useState(null);

  useEffect(() => {
    api("advice/status").then(setStatus).catch(() => {});
  }, []);

  const send = (query) => {
    if (!query.trim()) return;
    Q("");
    run(async () => {
      const a = await api("advice", {
        query,
        history: chat.slice(0, 4).map((c) => ({ role: "user", text: c.query })),
      });
      J([{ query, ...a }, ...chat].slice(0, 8));
    });
  };

  return (
    <Sheet title="Ask AI" wide>
      <div className="aiHeaderCard">
        <div className="between">
          <div className="row">
            <Sparkles size={18} />
            <b>Kharido AI Shopping Assistant</b>
          </div>
          {status && (
            <span className={"status " + (status.externalLlmConfigured ? "toneOk" : "toneInfo")}>
              {status.externalLlmConfigured ? status.provider : "Local Hybrid"}
            </span>
          )}
        </div>
        <p>
          {status?.note ||
            "Ask by budget, use case, gifts, or product comparison — grounded in live Kharido stock."}
        </p>
      </div>

      <form
        className="aiInputForm"
        onSubmit={(e) => {
          e.preventDefault();
          send(q);
        }}
      >
        <textarea
          value={q}
          onChange={(e) => Q(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && !e.shiftKey) {
              e.preventDefault();
              send(q);
            }
          }}
          placeholder="Suggest a laptop under ₹60,000 for programming"
          maxLength="390"
          required
        />
        <button className="btn" disabled={busy}>
          {busy ? "Thinking…" : "Find products"}
          <Send size={15} />
        </button>
      </form>

      {!chat.length && (
        <div className="promptGrid">
          <small>Try asking:</small>
          {[
            "Laptop for coding under ₹60,000",
            "Music for travel under ₹4000",
            "Sneakers under ₹5,000",
            "Best gift under ₹7,000",
            "Compare AirPods Max and Pulse Pro",
          ].map((x) => (
            <button key={x} className="suggest" onClick={() => send(x)}>
              <Sparkles size={14} /> {x}
            </button>
          ))}
        </div>
      )}

      {chat.map((a, i) => (
        <section key={i} className="response">
          <div className="chatUserBubble">{a.query}</div>
          <div className="chatAiBubble">
            <div className="between">
              <small className="modeTag">{a.mode}</small>
              {a.picks?.length >= 2 && (
                <button
                  className="link"
                  onClick={() => {
                    a.picks.slice(0, 4).forEach((p) => toggleCompare(p.id));
                    go("compare");
                  }}
                >
                  Compare picks <ArrowRight size={13} />
                </button>
              )}
            </div>
            <p>{a.answer}</p>
            <div className="aiPickList">
              {a.picks.map(
                (p) =>
                  byId(p.id) && (
                    <Mini key={p.id} p={byId(p.id)}>
                      <div className="row aiPickBtns">
                        <button
                          className="tinyChip"
                          onClick={() => go("product/" + p.id)}
                        >
                          View
                        </button>
                        <button
                          className="tinyChip accent"
                          disabled={!byId(p.id).stock}
                          onClick={() =>
                            add(
                              byId(p.id),
                              (byId(p.id).variants.find((v) => v.stock) || byId(p.id).variants[0])
                                .label,
                              1,
                            )
                          }
                        >
                          + Cart
                        </button>
                      </div>
                    </Mini>
                  ),
              )}
            </div>
          </div>
        </section>
      ))}
    </Sheet>
  );
}
