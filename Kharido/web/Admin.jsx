import React, { useState, useEffect } from "react";
import {
  Plus,
  Trash2,
  Package,
  LayoutDashboard,
  ShoppingCart,
  Users,
  Tags,
  TicketPercent,
  CreditCard,
  MessageSquare,
  ShoppingBag,
  ShieldCheck,
  Activity,
  Download,
  AlertTriangle,
  Eye,
  EyeOff,
  Mail,
  ArrowLeft,
  CheckCircle2,
  XCircle,
  TrendingUp,
} from "lucide-react";
import { Sheet, useShop, api, form, values, date, dateTime, money, StatusPill } from "./core";
import { Order } from "./Commerce";

const asDate = (iso) =>
  iso
    ? new Date(+new Date(iso) - new Date(iso).getTimezoneOffset() * 60000)
        .toISOString()
        .slice(0, 16)
    : "";
const toIso = (d) => (d ? new Date(d).toISOString() : null);

function Editor({ p, data, submit }) {
  const { busy, run } = useShop();
  const [images, I] = useState(p.images || []);
  const [variants, V] = useState(
    p.variants?.map(({ label, stock }) => ({ label, stock })) || [
      { label: "Standard", stock: 1 },
    ],
  );
  function edit(i, k, v) {
    V(variants.map((x, j) => (i === j ? { ...x, [k]: v } : x)));
  }
  return (
    <Sheet title={p.id ? "Edit product" : "Add product"} wide>
      <form
        onSubmit={(e) => {
          const d = form(e);
          submit("admin/products", {
            ...d,
            id: p.id,
            price: +d.price,
            mrp: +d.mrp,
            deal_percent: d.deal_percent ? +d.deal_percent : 10,
            low_stock_threshold: d.low_stock_threshold ? +d.low_stock_threshold : 5,
            deadline: toIso(d.deadline),
            images,
            variants,
          });
        }}
      >
        <label>
          Product name
          <input name="name" maxLength="120" required defaultValue={p.name} />
        </label>
        <div className="fields">
          {["category", "brand"].map((k) => (
            <label key={k}>
              {k === "brand" ? "Brand" : "Category"}
              <input
                name={k}
                required
                list={k}
                defaultValue={p[k]}
                placeholder="Choose or create"
                maxLength="50"
              />
              <datalist id={k}>
                {data[k === "brand" ? "brands" : "categories"].map((v) => (
                  <option key={v}>{v}</option>
                ))}
              </datalist>
            </label>
          ))}
        </div>
        <div className="fields">
          <label>
            Subcategory
            <input
              name="subcategory"
              list="subcats"
              maxLength="60"
              defaultValue={p.subcategory || ""}
              placeholder="e.g. Headphones, Sneakers"
            />
            <datalist id="subcats">
              {(data.subcategories || []).map((v) => (
                <option key={v}>{v}</option>
              ))}
            </datalist>
          </label>
          <label>
            Low stock alert threshold
            <input
              name="low_stock_threshold"
              type="number"
              min="0"
              max="1000"
              defaultValue={p.low_stock_threshold ?? 5}
            />
          </label>
        </div>
        <div className="fields">
          <label>
            Price ₹
            <input name="price" type="number" min="11" required defaultValue={p.base} />
          </label>
          <label>
            MRP ₹
            <input name="mrp" type="number" min="11" required defaultValue={p.mrp} />
          </label>
        </div>
        <label>
          Description
          <textarea name="details" maxLength="500" required defaultValue={p.details} />
        </label>
        <label>
          Specifications (one Key: Value per line)
          <textarea name="specs" maxLength="900" defaultValue={p.specs} />
        </label>
        <div className="fields">
          <label>
            Flash deal ends
            <input
              name="deadline"
              type="datetime-local"
              defaultValue={asDate(p.deal_until)}
            />
          </label>
          <label>
            Flash discount %
            <input
              name="deal_percent"
              type="number"
              min="0"
              max="80"
              defaultValue={p.deal_percent ?? 10}
            />
          </label>
        </div>
        <h3>Options &amp; available units</h3>
        {variants.map((v, i) => (
          <div className="fields" key={i}>
            <input
              aria-label="Option name"
              value={v.label}
              required
              onChange={(e) => edit(i, "label", e.target.value)}
            />
            <input
              aria-label="Stock"
              type="number"
              min="0"
              required
              value={v.stock}
              onChange={(e) => edit(i, "stock", +e.target.value)}
            />
            {variants.length > 1 && (
              <button
                type="button"
                aria-label="Remove option"
                onClick={() => V(variants.filter((x) => x !== v))}
              >
                <Trash2 size={16} />
              </button>
            )}
          </div>
        ))}
        <button
          className="link"
          type="button"
          onClick={() => V([...variants, { label: "", stock: 0 }])}
        >
          <Plus size={14} /> Add option
        </button>
        <div className="row options">
          {images.map((url, i) => (
            <button
              type="button"
              className="thumbEdit"
              key={i}
              aria-label="Remove photo"
              onClick={() => I(images.filter((x) => x !== url))}
            >
              <img width="60" src={url} alt="" />
              <Trash2 size={13} />
            </button>
          ))}
        </div>
        <label>
          Upload JPEG or PNG · 3 MB limit
          <input
            type="file"
            accept="image/png,image/jpeg"
            disabled={busy}
            onChange={(e) => {
              const f = e.target.files[0];
              if (!f) return;
              const fd = new FormData();
              fd.append("file", f);
              run(async () => I([...images, (await api("admin/images", fd)).url]));
            }}
          />
        </label>
        <button className="btn" disabled={!images.length || busy}>
          Save product
        </button>
      </form>
    </Sheet>
  );
}

function RevenueChart({ series }) {
  const [hover, setHover] = useState(null);
  if (!series || !series.length) return <p>No sales data in range.</p>;
  const w = 640;
  const h = 210;
  const pad = 34;
  const maxVal = Math.max(100, ...series.map((d) => Number(d.revenue) || 0));
  const pts = series.map((d, i) => {
    const x = pad + (i * (w - pad * 2)) / Math.max(1, series.length - 1);
    const y = h - pad - ((Number(d.revenue) || 0) / maxVal) * (h - pad * 2);
    return { x, y, ...d };
  });
  const line = pts.map((p, i) => `${i === 0 ? "M" : "L"}${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(" ");
  const area = `${line} L${pts[pts.length - 1].x},${h - pad} L${pts[0].x},${h - pad} Z`;

  return (
    <div className="svgChartBox">
      {hover !== null && pts[hover] && (
        <div className="chartTooltip">
          <b>{pts[hover].date}</b>: {money(pts[hover].revenue)} · {pts[hover].orders} order(s)
        </div>
      )}
      <svg viewBox={`0 0 ${w} ${h}`} className="svgChart" preserveAspectRatio="none">
        <defs>
          <linearGradient id="revGrad" x1="0" x2="0" y1="0" y2="1">
            <stop offset="0%" stopColor="#6366f1" stopOpacity="0.35" />
            <stop offset="100%" stopColor="#6366f1" stopOpacity="0.02" />
          </linearGradient>
        </defs>
        {[0, 0.5, 1].map((t) => {
          const gy = h - pad - t * (h - pad * 2);
          return (
            <g key={t}>
              <line x1={pad} y1={gy} x2={w - pad} y2={gy} className="chartGrid" />
              <text x={4} y={gy + 4} className="chartAxis">
                {t === 0 ? "₹0" : "₹" + Math.round((maxVal * t) / 1000) + "k"}
              </text>
            </g>
          );
        })}
        <path d={area} fill="url(#revGrad)" />
        <path d={line} fill="none" stroke="#6366f1" strokeWidth="2.8" strokeLinecap="round" strokeLinejoin="round" />
        {pts.map((p, i) => (
          <g
            key={p.date}
            onMouseEnter={() => setHover(i)}
            onMouseLeave={() => setHover(null)}
            style={{ cursor: "pointer" }}
          >
            <circle cx={p.x} cy={p.y} r={hover === i ? 6 : 3.5} fill="#6366f1" stroke="#fff" strokeWidth="2" />
            {(series.length <= 7 || i % 5 === 0 || i === series.length - 1) && (
              <text x={p.x} y={h - 10} textAnchor="middle" className="chartAxis">
                {p.date.slice(5)}
              </text>
            )}
          </g>
        ))}
      </svg>
    </div>
  );
}

function Analytics({ data, orders, analytics, days, setDays, goTab }) {
  const delivered = orders.filter(
    (o) => o.status === "Delivered" && ["Collected", "Captured"].includes(o.payment),
  );
  const rev = analytics?.deliveredRevenue ?? delivered.reduce((n, o) => n + o.total, 0);
  const valid = orders.filter(
    (o) => !["Pending", "Cancelled", "Refunded", "Refund Initiated"].includes(o.status),
  );
  const forecast = data.products
    .filter((p) => p.active)
    .map((p) => {
      const qty = (from, to) =>
        valid
          .filter((o) => {
            const age = (Date.now() - Date.parse(o.created)) / 86400000;
            return age >= from && age < to;
          })
          .flatMap((o) => o.lines)
          .filter((l) => l.product === p.id)
          .reduce((n, l) => n + l.qty, 0);
      const week = qty(0, 7);
      const last = qty(7, 28) / 3;
      const need = Math.ceil(0.7 * week + 0.3 * last);
      return { ...p, need };
    })
    .sort((a, b) => a.stock - a.need - (b.stock - b.need));

  const catRev = analytics?.categoryRevenue || [];
  const maxCat = Math.max(1, ...catRev.map((c) => Number(c.revenue)));
  const lowCount = analytics?.lowStockCount ?? forecast.filter((p) => p.stock <= 5).length;

  return (
    <>
      <div className="stats">
        {[
          ["Delivered revenue", money(rev), `${money(analytics?.grossRevenue || 0)} gross`, "ok"],
          ["Total orders", orders.length, `${analytics?.pendingOrders || 0} pending action`, "info"],
          ["Customers", data.customers.length, `${analytics?.repeatBuyers || 0} repeat buyers`, "info"],
          ["Active products", forecast.length, `${lowCount} low stock`, lowCount > 0 ? "warn" : "ok"],
          [
            "Avg. order value",
            money(Math.round(rev / (delivered.length || 1))),
            `${delivered.length} delivered`,
            "info",
          ],
          [
            "Returns / Refunds",
            analytics?.returnQueue || 0,
            `${analytics?.newsletterCount || 0} subscribers`,
            (analytics?.returnQueue || 0) > 0 ? "warn" : "ok",
          ],
        ].map(([k, v, sub, tone]) => (
          <div className={"kpiCard " + tone} key={k}>
            <small>{k}</small>
            <h2>{v}</h2>
            <span className="kpiSub">{sub}</span>
          </div>
        ))}
      </div>

      {lowCount > 0 && (
        <div className="warnBanner adminAlert">
          <AlertTriangle size={18} />
          <span className="grow">
            <b>{lowCount} product(s)</b> are at or below their low-stock threshold. Restock soon to prevent missed sales.
          </span>
          <button className="outline" onClick={() => goTab("Inventory")}>
            Manage inventory
          </button>
        </div>
      )}

      <div className="adminGrid2">
        <div className="box">
          <div className="between">
            <div>
              <h3>Revenue &amp; orders trend</h3>
              <small>Confirmed &amp; delivered orders (interactive hover)</small>
            </div>
            <div className="rangeToggle">
              {[7, 30].map((d) => (
                <button
                  key={d}
                  className={days === d ? "on" : ""}
                  onClick={() => setDays(d)}
                >
                  {d}d
                </button>
              ))}
            </div>
          </div>
          <RevenueChart series={analytics?.dailySeries || []} />
        </div>

        <div className="box">
          <h3>Category revenue</h3>
          <small>Gross share by product department</small>
          <div className="hBars">
            {catRev.map((c) => (
              <div className="hBarRow" key={c.category}>
                <div className="between">
                  <span>{c.category}</span>
                  <b>{money(c.revenue)}</b>
                </div>
                <div className="hBarTrack">
                  <div style={{ width: `${(Number(c.revenue) / maxCat) * 100}%` }} />
                </div>
              </div>
            ))}
            {!catRev.length && <p>No confirmed category revenue yet.</p>}
          </div>
        </div>
      </div>

      <div className="adminGrid2">
        <div className="box">
          <h3>Order status distribution</h3>
          <div className="statusList">
            {values(orders, "status").map((s) => {
              const count = orders.filter((o) => o.status === s).length;
              return (
                <div className="between statusListRow" key={s}>
                  <StatusPill status={s} />
                  <b>{count}</b>
                </div>
              );
            })}
            {!orders.length && <p>No orders yet.</p>}
          </div>
        </div>

        <div className="box">
          <h3>Bestsellers by units</h3>
          <div className="statusList">
            {[...forecast]
              .sort((a, b) => b.sales - a.sales)
              .filter((p) => p.sales)
              .slice(0, 8)
              .map((p) => (
                <div className="between statusListRow" key={p.id}>
                  <span>{p.name}</span>
                  <b>{p.sales} units</b>
                </div>
              ))}
            {!valid.length && <p>No confirmed sales yet.</p>}
          </div>
        </div>
      </div>

      <div className="box">
        <h3>7-Day Inventory Forecast</h3>
        <p>Weighted demand projection (70% last 7 days + 30% prior 3-week average). Highlighted rows need attention.</p>
        <div className="scroll">
          <table>
            <thead>
              <tr>
                <th>Item</th>
                <th>Category</th>
                <th>Stock</th>
                <th>Reserved</th>
                <th>7d Forecast</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              {forecast.slice(0, 15).map((p) => {
                const risk = p.stock <= Math.max(p.low_stock_threshold ?? 5, p.need);
                return (
                  <tr key={p.id} className={risk ? "riskRow" : ""}>
                    <td><b>{p.name}</b></td>
                    <td>{p.category}</td>
                    <td>{p.stock}</td>
                    <td>{p.reserved}</td>
                    <td>{p.need}</td>
                    <td>
                      <StatusPill status={p.stock === 0 ? "Out of stock" : risk ? "Low stock" : "Healthy"} />
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}

const navItems = [
  { id: "Overview", icon: LayoutDashboard, label: "Overview" },
  { id: "Inventory", icon: Package, label: "Inventory" },
  { id: "Orders", icon: ShoppingCart, label: "Orders" },
  { id: "Transactions", icon: CreditCard, label: "Transactions" },
  { id: "Reviews", icon: MessageSquare, label: "Reviews" },
  { id: "Abandoned", icon: ShoppingBag, label: "Abandoned Carts" },
  { id: "Customers", icon: Users, label: "Customers" },
  { id: "Categories & brands", icon: Tags, label: "Taxonomy" },
  { id: "Coupons", icon: TicketPercent, label: "Coupons" },
  { id: "Audit", icon: ShieldCheck, label: "Audit Logs" },
  { id: "Integrations", icon: Activity, label: "Integrations" },
];

export default function Admin() {
  const {
    session,
    live,
    run,
    busy,
    toast,
    refresh,
    open,
    panel,
    close,
    logout,
    go,
  } = useShop();

  const [data, D] = useState();
  const [orders, O] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [days, setDays] = useState(7);
  const [txns, setTxns] = useState([]);
  const [reviews, setReviews] = useState([]);
  const [abandoned, setAbandoned] = useState([]);
  const [auditLogs, setAuditLogs] = useState([]);
  const [integrations, setIntegrations] = useState([]);
  const [tab, T] = useState("Overview");
  const [editing, E] = useState({});
  const [q, Q] = useState("");
  const [status, S] = useState("");
  const [ids, I] = useState([]);
  const [coupon, C] = useState(null);
  const [deadline, L] = useState("");
  const [salePct, setSalePct] = useState(15);

  const load = async (d = days) => {
    const [adm, all, an] = await Promise.all([
      api("admin"),
      api("orders"),
      api("admin/analytics?days=" + d),
    ]);
    D(adm);
    O(all);
    setAnalytics(an);
  };

  useEffect(() => {
    load(days).catch((e) => toast(e.message, true));
  }, [live, days]);

  useEffect(() => {
    if (tab === "Transactions") api("admin/transactions").then(setTxns).catch(() => {});
    if (tab === "Reviews") api("admin/reviews").then(setReviews).catch(() => {});
    if (tab === "Abandoned") api("admin/abandoned-carts").then(setAbandoned).catch(() => {});
    if (tab === "Audit") api("admin/audit").then(setAuditLogs).catch(() => {});
    if (tab === "Integrations") api("admin/integrations").then((r) => setIntegrations(r.services || [])).catch(() => {});
  }, [tab, live]);

  const submit = (path, d) =>
    run(async () => {
      await api(path, d);
      await load();
      await refresh();
      close();
      I([]);
      C(null);
      if (tab === "Reviews") api("admin/reviews").then(setReviews).catch(() => {});
      if (tab === "Abandoned") api("admin/abandoned-carts").then(setAbandoned).catch(() => {});
      if (tab === "Audit") api("admin/audit").then(setAuditLogs).catch(() => {});
      toast("Changes saved");
    });

  const edit = (p) => {
    E(p);
    open("editor");
  };

  if (!data) return <div className="skeleton" />;

  const matches = (t) => String(t || "").toLowerCase().includes(q.toLowerCase());
  const stock = data.products.filter((p) => matches([p.name, p.category, p.brand, p.subcategory].join(" ")));
  const filtered = orders.filter(
    (o) =>
      (!status || o.status === status) &&
      matches(o.id + " " + o.email + " " + o.lines.map((l) => l.name).join(" ")),
  );

  return (
    <div className="adminShell">
      <aside className="adminSidebar">
        <div className="adminSideHead">
          <small>OPERATIONS CONSOLE</small>
          <h3>Kharido Admin</h3>
        </div>
        <nav className="adminNav">
          {navItems.map(({ id, icon: Icon, label }) => (
            <button
              key={id}
              className={tab === id ? "active" : ""}
              onClick={() => {
                T(id);
                S("");
                Q("");
              }}
            >
              <Icon size={16} />
              <span>{label}</span>
            </button>
          ))}
        </nav>
        <div className="adminSideFoot">
          <button className="outline full" onClick={() => go("home")}>
            <ArrowLeft size={14} /> Storefront
          </button>
          <button className="sub" onClick={logout}>
            Sign out
          </button>
        </div>
      </aside>

      <div className="adminMain">
        <div className="between adminTopBar">
          <div>
            <h1>{tab === "Overview" ? "Store dashboard" : tab}</h1>
            <small>Signed in as {session.email} ({session.role || "ADMIN"})</small>
          </div>
          <div className="row">
            {tab === "Orders" && (
              <a className="outline" href="/api/admin/orders/export" download>
                <Download size={15} /> Export CSV
              </a>
            )}
            {tab === "Inventory" && (
              <button className="btn" onClick={() => edit({})}>
                <Plus size={15} /> Add product
              </button>
            )}
            <button className="outline mobileOnly" onClick={logout}>
              Sign out
            </button>
          </div>
        </div>

        {/* Accessible tab strip for mobile & tests */}
        <div className="tabs adminMobileTabs">
          {[
            "Overview",
            "Inventory",
            "Categories & brands",
            "Orders",
            "Customers",
            "Coupons",
          ].map((k) => (
            <button
              key={k}
              onClick={() => {
                T(k);
                S("");
                Q("");
              }}
              className={k === tab ? "chosen" : ""}
            >
              {k}
            </button>
          ))}
        </div>

        {["Inventory", "Orders", "Customers"].includes(tab) && (
          <div className="between heading adminSearchRow">
            <input
              placeholder={"Search " + tab.toLowerCase()}
              value={q}
              onChange={(e) => Q(e.target.value)}
            />
            {tab === "Orders" && (
              <select value={status} onChange={(e) => S(e.target.value)}>
                <option value="">All statuses</option>
                {values(orders, "status").map((s) => (
                  <option key={s}>{s}</option>
                ))}
              </select>
            )}
          </div>
        )}

        {tab === "Overview" && (
          <Analytics
            data={data}
            orders={orders}
            analytics={analytics}
            days={days}
            setDays={setDays}
            goTab={T}
          />
        )}

        {tab === "Inventory" && (
          <>
            {ids.length > 0 && (
              <div className="box row options bulkBar">
                <b>{ids.length} selected</b>
                {["Archive", "Restore", "End sale"].map((action) => (
                  <button
                    className="outline"
                    key={action}
                    onClick={() => submit("admin/bulk", { ids, action })}
                  >
                    {action}
                  </button>
                ))}
                <input
                  type="number"
                  min="1"
                  max="80"
                  value={salePct}
                  onChange={(e) => setSalePct(+e.target.value)}
                  style={{ width: 72 }}
                  aria-label="Sale percent"
                />
                <input
                  type="datetime-local"
                  value={deadline}
                  onChange={(e) => L(e.target.value)}
                />
                <button
                  className="btn"
                  disabled={!deadline}
                  onClick={() =>
                    submit("admin/bulk", {
                      ids,
                      action: "Sale",
                      deadline: toIso(deadline),
                      percent: salePct,
                    })
                  }
                >
                  Run {salePct}% sale
                </button>
              </div>
            )}
            <div className="box noPad">
              <div className="scroll noBorder">
                <table>
                  <thead>
                    <tr>
                      <th>
                        <input
                          aria-label="Select all"
                          type="checkbox"
                          checked={!!stock.length && ids.length === stock.length}
                          onChange={(e) =>
                            I(e.target.checked ? stock.map((p) => p.id) : [])
                          }
                        />
                      </th>
                      <th>Product</th>
                      <th>Category</th>
                      <th>Price</th>
                      <th>Stock</th>
                      <th>Options</th>
                      <th>Status</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {stock.map((p) => (
                      <tr key={p.id}>
                        <td>
                          <input
                            type="checkbox"
                            aria-label={"Select " + p.name}
                            checked={ids.includes(p.id)}
                            onChange={() =>
                              I(
                                ids.includes(p.id)
                                  ? ids.filter((x) => x !== p.id)
                                  : [...ids, p.id],
                              )
                            }
                          />
                        </td>
                        <td>
                          <div className="row">
                            <img width="40" height="40" src={p.images[0]} alt="" className="tblImg" />
                            <div>
                              <b>{p.name}</b>
                              <small className="block">{p.brand}</small>
                            </div>
                          </div>
                        </td>
                        <td>{p.category}</td>
                        <td>{money(p.price)}</td>
                        <td className={p.stock <= (p.low_stock_threshold ?? 5) ? "red" : ""}>
                          <b>{p.stock}</b>
                        </td>
                        <td>{p.variants.length}</td>
                        <td>
                          <StatusPill status={p.active ? "Active" : "Archived"} />
                        </td>
                        <td>
                          <button className="link" onClick={() => edit(p)}>
                            Edit
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
            {panel === "editor" && <Editor p={editing} data={data} submit={submit} />}
          </>
        )}

        {tab === "Orders" && (
          <div className="orderStack">
            {!filtered.length && <p>No matching orders.</p>}
            {filtered.map((o) => (
              <Order key={o.id} o={o} admin reload={load} />
            ))}
          </div>
        )}

        {tab === "Transactions" && (
          <div className="box noPad">
            <div className="scroll noBorder">
              <table>
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Order</th>
                    <th>Customer</th>
                    <th>Provider</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Reference / Note</th>
                  </tr>
                </thead>
                <tbody>
                  {txns.map((t) => (
                    <tr key={t.id}>
                      <td>{dateTime(t.created)}</td>
                      <td><code>#{String(t.purchase).slice(0, 8)}</code></td>
                      <td>{t.email}</td>
                      <td>{t.provider}</td>
                      <td><b>{money(t.amount)}</b></td>
                      <td><StatusPill status={t.status} /></td>
                      <td>
                        <small>{t.gateway_payment || t.refund_id || t.event_note || "—"}</small>
                      </td>
                    </tr>
                  ))}
                  {!txns.length && (
                    <tr><td colSpan="7">No transactions recorded yet.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {tab === "Reviews" && (
          <div className="box noPad">
            <div className="scroll noBorder">
              <table>
                <thead>
                  <tr>
                    <th>Product</th>
                    <th>Author</th>
                    <th>Rating</th>
                    <th>Sentiment</th>
                    <th>Comment</th>
                    <th>Visible</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {reviews.map((r) => (
                    <tr key={r.id}>
                      <td><b>{r.product_name}</b></td>
                      <td>{r.author} <small className="block">{r.verified ? "Verified" : "Sample"}</small></td>
                      <td>{r.stars}★</td>
                      <td><span className={"sentDot " + r.sentiment}>{r.sentiment}</span></td>
                      <td style={{ maxWidth: 260 }}>{r.body}</td>
                      <td>{r.hidden ? "Hidden" : "Public"}</td>
                      <td>
                        <div className="row">
                          <button
                            className="link"
                            onClick={() => submit("admin/reviews/" + r.id, { action: r.hidden ? "show" : "hide" })}
                          >
                            {r.hidden ? <Eye size={14} /> : <EyeOff size={14} />}
                            {r.hidden ? "Show" : "Hide"}
                          </button>
                          <button
                            className="sub"
                            onClick={() => submit("admin/reviews/" + r.id, { action: "delete" })}
                          >
                            <Trash2 size={14} />
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {tab === "Abandoned" && (
          <div className="box noPad">
            <div className="scroll noBorder">
              <table>
                <thead>
                  <tr>
                    <th>Customer</th>
                    <th>Items</th>
                    <th>Cart Value</th>
                    <th>Last Updated</th>
                    <th>Reminders</th>
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {abandoned.map((c) => (
                    <tr key={c.email}>
                      <td><b>{c.email}</b></td>
                      <td>{c.unit_count} unit(s)</td>
                      <td><b>{money(c.cart_value)}</b></td>
                      <td>{dateTime(c.last_updated)}</td>
                      <td>{c.reminders_sent}</td>
                      <td>
                        <button
                          className="outline"
                          disabled={busy}
                          onClick={() =>
                            run(async () => {
                              const res = await api("admin/abandoned-carts/remind", { email: c.email });
                              toast(res.message);
                              api("admin/abandoned-carts").then(setAbandoned);
                            })
                          }
                        >
                          <Mail size={14} /> Send reminder
                        </button>
                      </td>
                    </tr>
                  ))}
                  {!abandoned.length && (
                    <tr><td colSpan="6">No active abandoned carts right now.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {tab === "Customers" &&
          data.customers
            .filter((c) => matches(c.email + " " + (c.display_name || "")))
            .map((c) => (
              <div key={c.email} className="box between options">
                <div>
                  <b>{c.email}</b>
                  <small className="block">
                    {c.display_name || "No display name"} · {c.points} pts ·{" "}
                    {c.email_verified ? "Verified" : "Unverified"}
                  </small>
                </div>
                <StatusPill status={c.role || (c.staff ? "STAFF" : "CUSTOMER")} />
                <StatusPill status={c.active ? "Active" : "Disabled"} />
                <button
                  className="outline"
                  onClick={() => {
                    T("Orders");
                    Q(c.email);
                  }}
                >
                  Order history
                </button>
                {session.root && (
                  <div className="row">
                    <select
                      aria-label={"Role for " + c.email}
                      value={c.role || (c.staff ? "STAFF" : "CUSTOMER")}
                      onChange={(e) =>
                        submit("admin/access", {
                          email: c.email,
                          active: c.active,
                          staff: ["STAFF", "ADMIN"].includes(e.target.value),
                          role: e.target.value,
                        })
                      }
                    >
                      <option value="CUSTOMER">CUSTOMER</option>
                      <option value="STAFF">STAFF</option>
                      <option value="SELLER">SELLER</option>
                    </select>
                    <button
                      className="link"
                      onClick={() =>
                        submit("admin/access", {
                          email: c.email,
                          active: !c.active,
                          staff: c.staff,
                          role: c.role || (c.staff ? "STAFF" : "CUSTOMER"),
                        })
                      }
                    >
                      {c.active ? "Disable" : "Enable"}
                    </button>
                  </div>
                )}
              </div>
            ))}

        {tab === "Categories & brands" && (
          <div className="adminGrid2">
            {["category", "brand"].map((type) => (
              <div className="box" key={type}>
                <h2>{type === "category" ? "Categories" : "Brands"}</h2>
                <form
                  className="inline"
                  onSubmit={(e) => {
                    const { name } = form(e);
                    submit("admin/taxonomy", { name, type });
                  }}
                >
                  <input name="name" required maxLength="50" placeholder={"New " + type} />
                  <button className="btn">Add</button>
                </form>
                {data[type === "brand" ? "brands" : "categories"].map((name) => (
                  <form
                    key={name}
                    className="inline"
                    onSubmit={(e) => {
                      const { rename } = form(e);
                      submit("admin/taxonomy", { type, name, rename });
                    }}
                  >
                    <input name="rename" required maxLength="50" defaultValue={name} />
                    <button className="link">Rename</button>
                    <button
                      className="sub"
                      type="button"
                      aria-label={"Remove " + name}
                      onClick={() => submit("admin/taxonomy", { type, name, rename: "" })}
                    >
                      <Trash2 size={15} />
                    </button>
                  </form>
                ))}
              </div>
            ))}
          </div>
        )}

        {tab === "Coupons" && (
          <div className="adminGrid2">
            <div className="column">
              {data.coupons.map((c) => (
                <div className="box between" key={c.code}>
                  <div>
                    <div className="row">
                      <h3>{c.code}</h3>
                      <StatusPill status={c.active ? "Active" : "Disabled"} />
                    </div>
                    <p>
                      {c.percent_off}% off from {money(c.minimum)}
                      {c.max_discount > 0 ? ` (cap ${money(c.max_discount)})` : ""} · Used{" "}
                      {c.used_count || 0}/{c.usage_limit || "∞"} · Exp {date(c.expires)}
                    </p>
                  </div>
                  <button className="link" onClick={() => C(c)}>
                    Edit
                  </button>
                </div>
              ))}
            </div>
            <form
              className="box"
              key={coupon?.code || "new"}
              onSubmit={(e) => {
                const d = form(e);
                submit("admin/coupons", {
                  ...d,
                  code: d.code.toUpperCase(),
                  percent: +d.percent,
                  minimum: +d.minimum,
                  max_discount: d.max_discount ? +d.max_discount : 0,
                  usage_limit: d.usage_limit ? +d.usage_limit : 0,
                  expires: toIso(d.expires),
                  active: !!d.active,
                });
              }}
            >
              <h3>{coupon ? "Edit coupon" : "New coupon"}</h3>
              <label>
                Code
                <input name="code" required defaultValue={coupon?.code} />
              </label>
              <label>
                Description
                <input name="description" maxLength="140" defaultValue={coupon?.description || ""} />
              </label>
              <div className="fields">
                <label>
                  Percent off
                  <input name="percent" type="number" min="1" max="80" required defaultValue={coupon?.percent_off} />
                </label>
                <label>
                  Min spend ₹
                  <input name="minimum" required type="number" min="0" defaultValue={coupon?.minimum} />
                </label>
              </div>
              <div className="fields">
                <label>
                  Max discount ₹ (0 = none)
                  <input name="max_discount" type="number" min="0" defaultValue={coupon?.max_discount ?? 0} />
                </label>
                <label>
                  Usage limit (0 = unlimited)
                  <input name="usage_limit" type="number" min="0" defaultValue={coupon?.usage_limit ?? 0} />
                </label>
              </div>
              <label>
                Expires
                <input name="expires" type="datetime-local" required defaultValue={asDate(coupon?.expires)} />
              </label>
              <label className="check">
                <input name="active" type="checkbox" defaultChecked={coupon ? coupon.active : true} />
                Enabled
              </label>
              <div className="row">
                <button className="btn" disabled={busy}>Save coupon</button>
                {coupon && (
                  <button type="button" className="outline" onClick={() => C(null)}>
                    Cancel
                  </button>
                )}
              </div>
            </form>
          </div>
        )}

        {tab === "Audit" && (
          <div className="box noPad">
            <div className="scroll noBorder">
              <table>
                <thead>
                  <tr>
                    <th>Time</th>
                    <th>Actor</th>
                    <th>Action</th>
                    <th>Entity</th>
                    <th>Details</th>
                  </tr>
                </thead>
                <tbody>
                  {auditLogs.map((a) => (
                    <tr key={a.id}>
                      <td>{dateTime(a.created)}</td>
                      <td>{a.actor}</td>
                      <td><code>{a.action}</code></td>
                      <td>{a.entity_type} · {a.entity_id}</td>
                      <td><small>{a.details}</small></td>
                    </tr>
                  ))}
                  {!auditLogs.length && (
                    <tr><td colSpan="5">No audit entries logged yet.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {tab === "Integrations" && (
          <div className="integrationsGrid">
            {integrations.map((s) => (
              <div className="box integrationCard" key={s.name}>
                <div className="between">
                  <h3>{s.name}</h3>
                  {s.configured ? (
                    <span className="status toneOk"><CheckCircle2 size={14} /> Active</span>
                  ) : (
                    <span className="status toneWarn"><XCircle size={14} /> Optional</span>
                  )}
                </div>
                <p>{s.detail}</p>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
