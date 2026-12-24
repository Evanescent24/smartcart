/* SmartCart – frontend (vanilla JS SPA): storefront + staff (admin / seller) warehouse panel */
const app = document.getElementById('app');
let session = JSON.parse(localStorage.getItem('sc_session') || 'null');
let wish = new Set();
let F = { q: '', cat: '', sort: 'newest', min: '', max: '', inStock: false };
let cartUI = { coupon: '', payment: 'COD', address: '' };
let adminTab = 'dashboard';
let AC = {};                                   // admin cache
let WH = { sel: null, q: '', low: false, list: [], opts: [], rows: [] };
let revStars = 5;
const $id = i => document.getElementById(i);

/* category -> photo keywords + fallback colours */
const CAT = {
  Electronics: { kw: 'electronics,gadgets', g: ['#6366f1', '#8b5cf6'] }, Fashion: { kw: 'fashion,clothing', g: ['#ec4899', '#f43f5e'] },
  Home: { kw: 'home,interior', g: ['#f59e0b', '#f97316'] }, Books: { kw: 'books,library', g: ['#0ea5e9', '#06b6d4'] },
  Sports: { kw: 'sports,fitness', g: ['#10b981', '#059669'] }, Grocery: { kw: 'groceries,vegetables', g: ['#84cc16', '#22c55e'] }
};
const cat = c => CAT[c] || { kw: 'product,shop', g: ['#64748b', '#475569'] };
const grad = c => `--g1:${cat(c).g[0]};--g2:${cat(c).g[1]}`;
const CAT_IMAGES = {
  Books: '/images/spbook.jfif',
  Electronics: '/images/spelectro.jfif',
  Fashion: '/images/spfac.jfif',
  Grocery: '/images/spfood.jfif',
  Home: '/images/sphome.jfif',
  Sports: '/images/spsport.jfif'
};
const catPhoto = (c, i) => CAT_IMAGES[c] || `https://loremflickr.com/480/320/${cat(c).kw}?lock=${50 + i}`;
const money = n => '₹' + Number(n || 0).toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fmtDate = d => new Date(d).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' });
const isAdmin = () => session && session.role === 'ADMIN';
const isStaff = () => session && (session.role === 'ADMIN' || session.role === 'SELLER');
const stars = r => { const n = Math.round(r); return `<span class="stars">${'★'.repeat(n)}<i>${'★'.repeat(5 - n)}</i></span>`; };
const enc = s => encodeURIComponent(s);

function toast(msg, err) {
  const t = document.createElement('div');
  t.className = 'toast' + (err ? ' err' : '');
  t.textContent = msg;
  $id('toasts').appendChild(t);
  setTimeout(() => t.remove(), 3200);
}
async function api(path, method = 'GET', body) {
  const headers = { 'Content-Type': 'application/json' };
  if (session) headers.Authorization = 'Bearer ' + session.token;
  const res = await fetch('/api' + path, { method, headers, body: body ? JSON.stringify(body) : undefined });
  if (res.status === 401 && session) { logout(true); throw new Error('Session expired. Please login again.'); }
  let data = null;
  try { data = await res.json(); } catch (e) { }
  if (!res.ok) throw new Error((data && data.message) || 'Request failed (' + res.status + ')');
  return data;
}
const run = async fn => { try { await fn(); } catch (e) { toast(e.message, true); } };
function csv(name, rows) {
  const t = rows.map(r => r.map(v => '"' + String(v ?? '').replace(/"/g, '""') + '"').join(',')).join('\n');
  const a = document.createElement('a');
  a.href = URL.createObjectURL(new Blob([t], { type: 'text/csv' }));
  a.download = name; a.click();
}

/* ---------- modal / theme ---------- */
function openModal(html, wide) {
  $id('modalRoot').innerHTML = `<div class="bg" onclick="if(event.target===this)closeModal()"><div class="modal ${wide ? 'wide' : ''}"><button class="x" onclick="closeModal()">×</button>${html}</div></div>`;
}
function closeModal() { $id('modalRoot').innerHTML = ''; }
function toggleTheme() {
  const t = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
  document.documentElement.dataset.theme = t; localStorage.setItem('sc_theme', t); renderNav();
}

/* ---------- images ---------- */
/* ---------- images ---------- */
const PROD_IMAGES = {
    'Organic Almonds 500g': '/images/almond.jfif',
    'Clean Code': '/images/codeja.jfif',
    'Java: The Complete Reference': '/images/javaa.jfif',
    'LED Desk Lamp': '/images/led.jfif',
    'Ceramic Coffee Mug Set': '/images/coffee.jfif',
    'Yoga Mat': '/images/yoga.jfif',
    'Running Shoes': '/images/shoe.jfif',
    'Denim Jacket': '/images/jacket.jfif',
    'Cotton Casual T-Shirt': '/images/shirt.jfif',
    'Power Bank 20000mAh': '/images/power.jfif',
  'Smart Watch Series 5': '/images/watch.jfif',
  'Wireless Headphones': '/images/wireless.jfif',
  'Spider-Man Strawberry Gift Box': '/images/spiderman-giftbox.jpg',

};
const prodImg = p => PROD_IMAGES[p.name] || p.imageUrl || '';
const imgTag = src => src ? `<img src="${esc(src)}" alt="" loading="lazy" onerror="this.remove()">` : '';
const initial = n => esc((n || '?').trim().charAt(0).toUpperCase());
const visual = p => `<div class="ph">${initial(p.name)}</div>${imgTag(prodImg(p))}`;
const thumb = (p, big) => `<div class="mi ${big ? 'lg' : ''}" style="${grad(p.category)}"><span>${initial(p.name)}</span>${imgTag(prodImg(p))}</div>`;


/* ---------- recently viewed ---------- */
function getRecentlyViewed() {
  try { return JSON.parse(localStorage.getItem('sc_recent') || '[]'); } catch (e) { return []; }
}
function addRecentlyViewed(p) {
  if (!p || !p.id) return;
  let list = getRecentlyViewed().filter(x => x.id !== p.id);
  list.unshift({ id: p.id, name: p.name, category: p.category, price: p.price, imageUrl: p.imageUrl, avgRating: p.avgRating });
  localStorage.setItem('sc_recent', JSON.stringify(list.slice(0, 6)));
}
function renderRecentlyViewed() {
  const list = getRecentlyViewed();
  if (!list.length) return '';
  return `<h2 style="margin-top:28px">Recently viewed</h2><div class="rv-row">${list.map(r => `
    <div class="rv-card" onclick="showProduct(${r.id})">
      ${thumb(r)}
      <div class="rv-info"><b>${esc(r.name)}</b><span>${money(r.price)}</span></div>
    </div>`).join('')}</div>`;
}


/* ---------- compare products (up to 3) ---------- */
let compareMap = new Map();
function toggleCompare(p) {
  if (!p || !p.id) return;
  if (compareMap.has(p.id)) {
    compareMap.delete(p.id);
    toast('Removed from compare');
  } else {
    if (compareMap.size >= 3) return toast('You can compare up to 3 products at a time', true);
    compareMap.set(p.id, p);
    toast('Added to compare (' + compareMap.size + '/3)');
  }
  renderCompareBar();
  document.querySelectorAll('.cmp-btn[data-cid="' + p.id + '"]').forEach(b => {
    const on = compareMap.has(p.id);
    b.classList.toggle('on', on);
    b.textContent = on ? 'Comparing' : 'Compare';
  });
}
function clearCompare() {
  compareMap.clear();
  renderCompareBar();
  document.querySelectorAll('.cmp-btn').forEach(b => { b.classList.remove('on'); b.textContent = 'Compare'; });
}
function renderCompareBar() {
  const el = $id('compareBar');
  if (!el) return;
  if (!compareMap.size) { el.innerHTML = ''; return; }
  const items = [...compareMap.values()];
  el.innerHTML = `<div class="cbar"><div class="cbar-items">${items.map(p => `
    <div class="cbar-chip">${thumb(p)}<span>${esc(p.name)}</span>
      <button onclick="toggleCompare({id:${p.id}})" title="Remove">×</button></div>`).join('')}</div>
    <div class="cbar-actions">
      <button class="btn sm" ${items.length < 2 ? 'disabled title="Select at least 2 products"' : ''} onclick="openCompareModal()">Compare (${items.length}/3)</button>
      <button class="btn ghost sm" onclick="clearCompare()">Clear</button>
    </div></div>`;
}
function openCompareModal() {
  const ids = [...compareMap.keys()];
  if (ids.length < 2) return toast('Select at least 2 products to compare', true);
  run(async () => {
    const list = await Promise.all(ids.map(id => api('/products/' + id)));
    const minPrice = Math.min(...list.map(p => Number(p.price)));
    const maxRating = Math.max(...list.map(p => Number(p.avgRating || 0)));
    openModal(`<h1 style="font-size:22px;margin-bottom:4px">Product comparison</h1>
      <p class="muted" style="margin-bottom:16px;font-size:13.5px">Comparing ${list.length} selected products side by side</p>
      <div class="tbl"><table class="cmptbl">
        <tr><th>Feature</th>${list.map(p => `<th><div class="cmp-hd" onclick="showProduct(${p.id})">${thumb(p, true)}<b>${esc(p.name)}</b></div></th>`).join('')}</tr>
        <tr><td><b>Price</b></td>${list.map(p => `<td><b style="font-size:17px">${money(p.price)}</b>${Number(p.price) === minPrice ? ' <span class="tag ok">Best price</span>' : ''}</td>`).join('')}</tr>
        <tr><td><b>Category</b></td>${list.map(p => `<td>${esc(p.category)}</td>`).join('')}</tr>
        <tr><td><b>Rating</b></td>${list.map(p => `<td>${stars(p.avgRating)} <span class="muted">${p.avgRating ? p.avgRating.toFixed(1) : 'New'} (${p.reviewCount || 0})</span>${maxRating > 0 && Number(p.avgRating) === maxRating ? ' <span class="tag ok">Top rated</span>' : ''}</td>`).join('')}</tr>
        <tr><td><b>Availability</b></td>${list.map(p => `<td>${stockTag(p)} <span class="muted" style="font-size:12px">(${p.stock} left)</span></td>`).join('')}</tr>
        <tr><td><b>Description</b></td>${list.map(p => `<td style="font-size:13px;color:var(--muted);line-height:1.5">${esc(p.description || '—')}</td>`).join('')}</tr>
        <tr><td><b>Action</b></td>${list.map(p => `<td><button class="btn sm full" ${p.stock <= 0 ? 'disabled' : ''} onclick="addToCart(${p.id})">Add to cart</button></td>`).join('')}</tr>
      </table></div>`, true);
  });
}

/* ---------- quick buy now ---------- */
function buyNow(id, qty = 1) {
  if (!session) return showAuth('login');
  if (isStaff()) return toast('Staff accounts cannot shop – use a customer account', true);
  run(async () => {
    await api('/cart', 'POST', { productId: id, quantity: qty });
    closeModal();
    await refreshCounts();
    location.hash = '#/cart';
    toast('Ready for checkout');
  });
}

/* ---------- one-click reorder & est. delivery ---------- */
function estDelivery(createdAt, status) {
  if (status === 'DELIVERED' || status === 'CANCELLED') return '';
  const d = new Date(createdAt);
  d.setDate(d.getDate() + (status === 'SHIPPED' ? 2 : 4));
  return `<span class="tag ok" style="margin-left:6px">Est. delivery: ${d.toLocaleDateString('en-IN', { day: 'numeric', month: 'short' })}</span>`;
}
function reorder(orderId) {
  const o = _orders.find(x => x.id === orderId);
  if (!o) return;
  run(async () => {
    let added = 0, skipped = 0;
    for (const i of o.items) {
      if (!i.productId) { skipped++; continue; }
      try {
        await api('/cart', 'POST', { productId: i.productId, quantity: i.quantity });
        added++;
      } catch (e) { skipped++; }
    }
    await refreshCounts();
    if (added > 0) {
      toast(skipped ? `Added ${added} item(s) to cart (${skipped} unavailable)` : `Added all ${added} item(s) to cart`);
      location.hash = '#/cart';
    } else {
      toast('Items from this order are currently unavailable', true);
    }
  });
}

/* ---------- live search autocomplete ---------- */
let _searchTimer = null;
function hideSearchDrop() { const d = $id('searchDrop'); if (d) { d.innerHTML = ''; d.classList.remove('open'); } }
function initLiveSearch() {
  const inp = $id('navSearch'), drop = $id('searchDrop');
  if (!inp || !drop) return;
  inp.addEventListener('input', () => {
    clearTimeout(_searchTimer);
    const q = inp.value.trim();
    if (q.length < 2) return hideSearchDrop();
    _searchTimer = setTimeout(async () => {
      try {
        const list = await api('/products?q=' + enc(q));
        if (inp.value.trim() !== q) return;
        if (!list.length) {
          drop.innerHTML = '<div class="sdrop-empty">No matching products</div>';
        } else {
          drop.innerHTML = list.slice(0, 6).map(p => `
            <div class="sdrop-item" onclick="hideSearchDrop();showProduct(${p.id})">
              ${thumb(p)}
              <div class="sdrop-info"><b>${esc(p.name)}</b><span>${esc(p.category)} · ${stockTag(p)}</span></div>
              <b class="sdrop-price">${money(p.price)}</b>
            </div>`).join('');
        }
        drop.classList.add('open');
      } catch (e) { hideSearchDrop(); }
    }, 220);
  });
  inp.addEventListener('keydown', e => { if (e.key === 'Escape') hideSearchDrop(); });
  document.addEventListener('click', e => { if (!e.target.closest('.searchbox')) hideSearchDrop(); });
}

/* ---------- back to top button ---------- */
window.addEventListener('scroll', () => {
  const b = $id('topBtn');
  if (b) b.classList.toggle('show', window.scrollY > 360);
}, { passive: true });


/* ---------- PDF invoice download & Product QR modal ---------- */
function downloadInvoicePdf(id) {
  run(async () => {
    const res = await fetch('/api/orders/' + id + '/invoice.pdf', {
      headers: session ? { Authorization: 'Bearer ' + session.token } : {}
    });
    if (!res.ok) throw new Error('Could not download PDF invoice');
    const blob = await res.blob();
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'SmartCart-Invoice-' + id + '.pdf';
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 2000);
    toast('Downloaded PDF invoice #' + id);
  });
}
function showProductQr(id, name) {
  openModal(`<div style="text-align:center">
    <h1 style="font-size:22px;margin-bottom:4px">Product QR Code</h1>
    <p class="muted" style="margin-bottom:14px;font-size:13.5px">${esc(name)}</p>
    <img src="/api/products/${id}/qr" alt="QR Code" style="width:220px;height:220px;border-radius:14px;border:1px solid var(--border);background:#fff;padding:8px">
    <div class="flex" style="margin-top:16px;justify-content:center">
      <a class="btn" href="/api/products/${id}/qr" download="product-${id}-qr.png">Download PNG</a>
      <button class="btn ghost" onclick="closeModal()">Close</button>
    </div></div>`);
}

/* ---------- navbar ---------- */
let cartCount = 0;
function renderNav() {
  const h = location.hash || '#/';
  const l = (href, label, extra = '') => `<a class="nl ${h === href ? 'active' : ''}" href="${href}">${label}${extra}</a>`;
  let html = l('#/', 'Shop');
  if (session && !isStaff()) {
    html += l('#/wishlist', 'Wishlist', wish.size ? `<span class="bdg">${wish.size}</span>` : '');
    html += l('#/orders', 'Orders');
    html += l('#/cart', 'Cart', cartCount ? `<span class="bdg">${cartCount}</span>` : '');
  }
  if (isStaff()) html += l('#/admin', isAdmin() ? 'Admin panel' : 'Seller panel');
  html += `<button class="nl" onclick="toggleTheme()">${document.documentElement.dataset.theme === 'dark' ? 'Light' : 'Dark'}</button>`;
  if (session) html += `<button class="nl" onclick="logout()">${esc(session.name.split(' ')[0])} · Logout</button>`;
  else html += l('#/staff', 'Staff login') + `<button class="nl cta" onclick="showAuth('login')">Login</button>`;
  $id('navLinks').innerHTML = html;
}
async function refreshCounts() {
  if (!session || isStaff()) { cartCount = 0; wish = new Set(); renderNav(); return; }
  try {
    const [c, w] = await Promise.all([api('/cart'), api('/wishlist')]);
    cartCount = c.items.reduce((s, i) => s + i.quantity, 0);
    wish = new Set(w.map(p => p.id));
  } catch (e) { }
  renderNav();
}
$id('navSearch').addEventListener('keydown', e => {
  if (e.key === 'Enter') { hideSearchDrop(); F = { ...F, q: e.target.value, cat: '' }; location.hash = '#/'; render(); }
});

/* ---------- auth ---------- */
function afterLogin(data) {
  session = data; localStorage.setItem('sc_session', JSON.stringify(data));
  adminTab = data.role === 'ADMIN' ? 'dashboard' : 'warehouses'; WH.sel = data.warehouseId || null;
  closeModal(); toast('Welcome, ' + data.name);
  location.hash = isStaff() ? '#/admin' : '#/';
  initLiveSearch();
refreshCounts().then(render);
}
function showAuth(mode) {
  const reg = mode === 'register';
  openModal(`<div style="text-align:center;margin-bottom:18px"><h1 style="font-size:24px;margin:6px 0 2px">${reg ? 'Create your account' : 'Welcome back'}</h1>
    <p class="muted" style="font-size:14px">${reg ? 'Join SmartCart and start shopping' : 'Login to continue shopping'}</p></div>
    ${reg ? '<label>Full name</label><input id="aName" placeholder="Your name">' : ''}
    <label>Email</label><input id="aEmail" type="email" placeholder="you@example.com">
    <label>Password</label><input id="aPass" type="password" placeholder="••••••" onkeydown="if(event.key==='Enter')submitAuth('${mode}')">
    <button class="btn full lg" onclick="submitAuth('${mode}')">${reg ? 'Create account' : 'Login'}</button>
    <p style="margin-top:14px;font-size:13.5px;text-align:center">${reg ? 'Already have an account?' : 'New to SmartCart?'}
      <a href="#" onclick="showAuth('${reg ? 'login' : 'register'}');return false"><b>${reg ? 'Login' : 'Register'}</b></a></p>
    ${reg ? '' : `<div class="panel" style="margin-top:14px;padding:12px;font-size:12.5px;background:var(--surface2);box-shadow:none"><b>Demo customer</b><br>customer@smartcart.com / Customer@123<br>
      <span class="muted">Admin &amp; seller accounts use the <a href="#/staff" onclick="closeModal()">Staff login</a>.</span></div>`}`);
}
function submitAuth(mode) {
  run(async () => {
    const body = { email: $id('aEmail').value, password: $id('aPass').value };
    if (mode === 'register') body.name = $id('aName').value;
    const res = await fetch('/api/auth/' + mode, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
    const data = await res.json();
    if (!res.ok) throw new Error(data.message || 'Failed');
    afterLogin(data);
  });
}
function renderStaffLogin() {
  app.innerHTML = `<div class="staff-wrap"><div class="panel staff-card"><h1>Staff portal</h1>
    <p class="sub">Warehouse staff sign in here to view and update stock. Stock changes appear on the storefront instantly.</p>
    <label>Email</label><input id="sEmail" type="email" placeholder="staff email">
    <label>Password</label><input id="sPass" type="password" placeholder="••••••" onkeydown="if(event.key==='Enter')staffLogin()">
    <button class="btn full lg" onclick="staffLogin()">Sign in</button>
    <div class="panel" style="margin-top:18px;padding:14px;background:var(--surface2);box-shadow:none;font-size:13px;line-height:1.8">
      <b>Demo accounts</b><br>Admin (all warehouses): admin@smartcart.com / Admin@123<br>
      Seller – Hyderabad: seller@smartcart.com / Seller@123<br>Seller – Warangal: seller2@smartcart.com / Seller@123</div></div></div>`;
}
function staffLogin() {
  run(async () => {
    const res = await fetch('/api/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email: $id('sEmail').value, password: $id('sPass').value }) });
    const data = await res.json();
    if (!res.ok) throw new Error(data.message || 'Login failed');
    if (data.role === 'CUSTOMER') throw new Error('This portal is for staff only. Use the customer Login.');
    afterLogin(data);
  });
}
function logout(silent) {
  session = null; wish = new Set(); cartCount = 0; localStorage.removeItem('sc_session');
  location.hash = '#/'; render(); if (!silent) toast('Logged out');
}

/* ---------- product card ---------- */
function stockTag(p) {
  if (p.stock <= 0) return '<span class="tag out">Out of stock</span>';
  if (p.stock <= p.reorderLevel) return `<span class="tag low">Only ${p.stock} left</span>`;
  return '<span class="tag ok">In stock</span>';
}
function card(p) {
  const ribbon = p.avgRating >= 4.5 ? '<span class="ribbon">Top rated</span>' : (p.stock > 0 && p.stock <= p.reorderLevel ? '<span class="ribbon">Selling fast</span>' : '');
  return `<div class="card" data-pid="${p.id}"><div class="pimg" style="${grad(p.category)}" onclick="showProduct(${p.id})">${visual(p)}${ribbon}
    <button class="save ${wish.has(p.id) ? 'on' : ''}" onclick="event.stopPropagation();toggleWish(${p.id})">${wish.has(p.id) ? 'Saved' : 'Save'}</button></div>
    <div class="pbody"><div class="pcat">${esc(p.category)}</div><div class="pname" onclick="showProduct(${p.id})">${esc(p.name)}</div>
    <div class="flex">${stars(p.avgRating)}<span class="muted" style="font-size:12px">${p.avgRating ? p.avgRating.toFixed(1) : 'New'} ${p.reviewCount ? '(' + p.reviewCount + ')' : ''}</span></div>
    <div class="price">${money(p.price)}</div><div class="stk">${stockTag(p)}</div>
    <div class="pfoot flex"><button class="btn full addbtn" ${p.stock <= 0 ? 'disabled' : ''} onclick="addToCart(${p.id})">Add to cart</button><button class="btn ghost sm cmp-btn ${compareMap.has(p.id) ? 'on' : ''}" data-cid="${p.id}" onclick="event.stopPropagation();toggleCompare({id:${p.id},name:decodeURIComponent('${enc(p.name)}'),category:decodeURIComponent('${enc(p.category)}'),imageUrl:decodeURIComponent('${enc(p.imageUrl || '')}')})">${compareMap.has(p.id) ? 'Comparing' : 'Compare'}</button></div></div></div>`;
}
function toggleWish(id) {
  if (!session) return showAuth('login');
  if (isStaff()) return toast('Use a customer account for the wishlist', true);
  run(async () => {
    const r = await api('/wishlist/' + id, 'POST');
    r.wished ? wish.add(id) : wish.delete(id);
    toast(r.wished ? 'Saved to wishlist' : 'Removed from wishlist'); renderNav(); render();
  });
}
function addToCart(id, qty = 1) {
  if (!session) return showAuth('login');
  if (isStaff()) return toast('Staff accounts cannot shop – use a customer account', true);
  run(async () => { await api('/cart', 'POST', { productId: id, quantity: qty }); toast('Added to cart'); refreshCounts(); });
}

/* live stock: polls the warehouse-backed stock levels so seller updates show up without reloading */
async function liveStock() {
  const h = location.hash || '#/';
  if (document.hidden || (h !== '#/' && h !== '#/wishlist')) return;
  const cards = document.querySelectorAll('[data-pid]');
  if (!cards.length) return;
  try {
    const list = await (await fetch('/api/products/live-stock')).json();
    const m = new Map(list.map(x => [x.id, x]));
    cards.forEach(el => {
      const s = m.get(Number(el.dataset.pid)); if (!s) return;
      const st = el.querySelector('.stk'); if (st) st.innerHTML = stockTag({ stock: s.stock, reorderLevel: s.reorderLevel });
      const b = el.querySelector('.addbtn'); if (b) b.disabled = s.stock <= 0;
    });
  } catch (e) { }
}
setInterval(liveStock, 8000);

/* ---------- shop ---------- */
async function renderShop() {
  const defaultView = !F.q && !F.cat && !F.min && !F.max && !F.inStock && F.sort === 'newest';
  if (!app.querySelector('.shop')) app.innerHTML = '<div class="grid">' + '<div class="skel"></div>'.repeat(8) + '</div>';
  const qs = new URLSearchParams({ q: F.q, category: F.cat, sort: F.sort, inStock: F.inStock });
  if (F.min) qs.set('min', F.min); if (F.max) qs.set('max', F.max);
  const [products, cats, trending] = await Promise.all([api('/products?' + qs), api('/products/categories'), defaultView ? api('/products/trending') : Promise.resolve([])]);
  app.innerHTML = `
    ${defaultView ? `<div class="hero" style="--hero:url('/images/black.jfif')"><h1>Shop smart. Stock smarter.</h1>
      <p>Real-time warehouse inventory, top-rated products and fast checkout — all in one place.</p>
      <button class="btn lg" onclick="$id('all').scrollIntoView()">Start shopping</button>
      <div class="perks"><span>Free shipping above ₹999</span><span>Use WELCOME10 for 10% off</span><span>Live stock from our warehouses</span></div></div>` : ''}
    <div class="cats">${cats.map((c, i) => `<div class="cat ${F.cat === c ? 'on' : ''}" style="--img:url('${catPhoto(c, i)}')" onclick="setCat(F.cat===decodeURIComponent('${enc(c)}')?'':decodeURIComponent('${enc(c)}'))">${esc(c)}</div>`).join('')}</div>
    ${defaultView && trending.length ? `<h2>Trending now</h2><div class="grid">${trending.map(card).join('')}</div>` : ''}
    <h2 id="all">${F.q ? 'Results for “' + esc(F.q) + '”' : (F.cat ? esc(F.cat) : 'All products')}</h2>
    <div class="shop"><aside class="side panel"><h3>Filters</h3>
      <label>Price range (₹)</label><div class="row2"><input id="fMin" type="number" placeholder="Min" value="${esc(F.min)}"><input id="fMax" type="number" placeholder="Max" value="${esc(F.max)}"></div>
      <label class="switch"><input id="fStock" type="checkbox" ${F.inStock ? 'checked' : ''}> In stock only</label>
      <button class="btn full" onclick="applyFilters()">Apply filters</button>
      <button class="btn ghost full" style="margin-top:8px" onclick="F={q:'',cat:'',sort:'newest',min:'',max:'',inStock:false};$id('navSearch').value='';render()">Reset</button></aside>
      <section><div class="toolbar"><span class="muted"><b>${products.length}</b> product(s) &nbsp; <span class="live">Live stock</span></span>
        <select onchange="F.sort=this.value;render()"><option value="newest" ${F.sort === 'newest' ? 'selected' : ''}>Newest first</option>
        <option value="price_asc" ${F.sort === 'price_asc' ? 'selected' : ''}>Price: low to high</option><option value="price_desc" ${F.sort === 'price_desc' ? 'selected' : ''}>Price: high to low</option>
        <option value="rating" ${F.sort === 'rating' ? 'selected' : ''}>Top rated</option></select></div>
      ${products.length ? `<div class="grid">${products.map(card).join('')}</div>` : '<div class="empty"><h3>No products found</h3><p>Try changing your filters or search term.</p></div>'}</section></div>${renderRecentlyViewed()}`;
}
function setCat(c) { F.cat = c; render(); }
function applyFilters() { F.min = $id('fMin').value; F.max = $id('fMax').value; F.inStock = $id('fStock').checked; render(); }

/* ---------- product detail ---------- */
function showProduct(id) {
  run(async () => {
    const [p, recs, revs] = await Promise.all([api('/products/' + id), api('/products/' + id + '/recommendations'), api('/products/' + id + '/reviews')]);
    addRecentlyViewed(p);
    window._qty = 1; revStars = 5;
    openModal(`<div class="pd"><div class="pimg" style="${grad(p.category)}">${visual(p)}</div>
      <div><span class="pcat">${esc(p.category)}</span><h1 style="font-size:24px;margin-top:4px">${esc(p.name)}</h1>
      <div class="flex" style="margin:8px 0">${stars(p.avgRating)}<span class="muted" style="font-size:13px">${p.avgRating ? p.avgRating.toFixed(1) : 'No ratings'} · ${p.reviewCount} review(s)</span></div>
      <div class="price" style="font-size:30px">${money(p.price)}</div><div style="margin:8px 0 12px">${stockTag(p)} <span class="muted" style="font-size:12px">${p.stock > 0 ? p.stock + ' units across our warehouses' : ''}</span></div>
      <p class="muted" style="margin-bottom:16px;line-height:1.6">${esc(p.description || 'No description available.')}</p>
      <div class="flex wrap"><div class="qtybox"><button onclick="chQty(-1,${p.stock})">−</button><span id="mq">1</span><button onclick="chQty(1,${p.stock})">+</button></div>
      <button class="btn lg" style="flex:1" ${p.stock <= 0 ? 'disabled' : ''} onclick="addToCart(${p.id},window._qty);closeModal()">Add to cart</button>
      <button class="btn sec lg" ${p.stock <= 0 ? 'disabled' : ''} onclick="buyNow(${p.id},window._qty)">Buy now</button>
      <button class="btn ghost lg" onclick="toggleWish(${p.id});closeModal()">${wish.has(p.id) ? 'Saved' : 'Save'}</button>
      <button class="btn ghost lg" onclick="showProductQr(${p.id},decodeURIComponent('${enc(p.name)}'))">QR</button></div></div></div>
      <h2 style="font-size:17px">Ratings &amp; reviews</h2>
      ${session && !isStaff() ? `<div class="panel" style="box-shadow:none;margin-bottom:12px;background:var(--surface2)"><label>Your rating</label>
        <div class="starpick" id="sp">${[1, 2, 3, 4, 5].map(n => `<span class="on" onclick="setRev(${n})">★</span>`).join('')}</div>
        <textarea id="rvText" rows="2" placeholder="Share your experience (optional)"></textarea>
        <button class="btn sm" onclick="postReview(${p.id})">Submit review</button></div>` : '<p class="muted" style="margin-bottom:10px;font-size:13px">Login as a customer to write a review.</p>'}
      ${revs.length ? revs.map(r => `<div class="rev"><div class="flex between"><b>${esc(r.userName)} ${r.verified ? '<span class="tag ok">Verified buyer</span>' : ''}</b>${stars(r.rating)}</div>
        <p style="margin-top:4px;font-size:14px">${esc(r.comment)}</p><span class="muted" style="font-size:12px">${fmtDate(r.createdAt)}</span></div>`).join('') : '<p class="muted">No reviews yet — be the first!</p>'}
      ${recs.length ? `<h2 style="font-size:17px">You may also like</h2>${recs.map(r => `<div class="mini" onclick="showProduct(${r.id})">${thumb(r)}
        <div style="flex:1"><b>${esc(r.name)}</b><br>${stars(r.avgRating)}</div><b>${money(r.price)}</b></div>`).join('')}` : ''}`, true);
  });
}
function chQty(d, max) { window._qty = Math.max(1, Math.min(max || 1, window._qty + d)); $id('mq').textContent = window._qty; }
function setRev(n) { revStars = n; document.querySelectorAll('#sp span').forEach((s, i) => s.className = i < n ? 'on' : ''); }
function postReview(pid) {
  run(async () => {
    await api('/reviews', 'POST', { productId: pid, rating: revStars, comment: $id('rvText').value });
    toast('Thanks for your review'); showProduct(pid); render();
  });
}

/* ---------- wishlist ---------- */
async function renderWishlist() {
  if (!session) return showAuth('login');
  const list = await api('/wishlist');
  app.innerHTML = `<h1>My Wishlist</h1><p class="sub">${list.length} saved item(s)</p>` +
    (list.length ? `<div class="grid">${list.map(card).join('')}</div>` : '<div class="empty"><h3>Your wishlist is empty</h3><p>Tap “Save” on any product to keep it here.</p><br><a class="btn" href="#/">Browse products</a></div>');
}

/* ---------- cart ---------- */
async function renderCart() {
  if (!session) return showAuth('login');
  const c = await api('/cart');
  if (!c.items.length) { app.innerHTML = '<div class="empty"><h2>Your cart is empty</h2><p>Looks like you haven’t added anything yet.</p><br><a class="btn" href="#/">Continue shopping</a></div>'; return; }
  let q, coupons = [];
  try { coupons = await api('/coupons'); } catch (e) { }
  try { q = await api('/cart/quote?coupon=' + enc(cartUI.coupon)); }
  catch (e) { toast(e.message, true); cartUI.coupon = ''; q = await api('/cart/quote'); }
  const after = q.subtotal - q.discount, need = Math.max(0, q.freeShippingAbove - after), pct = Math.min(100, after / q.freeShippingAbove * 100);
  app.innerHTML = `<h1>Shopping Cart</h1><p class="sub">${c.items.length} item(s) in your cart</p><div class="cols"><div>
    <div class="panel">${c.items.map(i => `<div class="citem">${thumb({ name: i.name, category: i.category, imageUrl: i.imageUrl }, true)}
      <div class="info"><b>${esc(i.name)}</b><span class="muted" style="font-size:13px">${esc(i.category)} · ${money(i.price)} each</span></div>
      <div class="qtybox"><button onclick="setQty(${i.id},${i.quantity - 1})">−</button><span>${i.quantity}</span><button onclick="setQty(${i.id},${i.quantity + 1})">+</button></div>
      <b style="min-width:90px;text-align:right">${money(i.price * i.quantity)}</b><button class="btn danger sm" onclick="removeItem(${i.id})">Remove</button></div>`).join('')}</div>
    <div class="panel" style="margin-top:18px"><h3 style="margin-bottom:12px">Delivery address</h3>
      <textarea id="addr" rows="3" placeholder="House no, street, city, PIN code" oninput="cartUI.address=this.value">${esc(cartUI.address)}</textarea>
      <h3 style="margin-bottom:12px">Payment method</h3><div class="pay">${[['COD', 'Cash on Delivery'], ['UPI', 'UPI'], ['CARD', 'Card']].map(([k, l]) =>
        `<div class="${cartUI.payment === k ? 'on' : ''}" onclick="cartUI.payment='${k}';render()">${l}</div>`).join('')}</div>
      ${cartUI.payment !== 'COD' ? '<p class="muted" style="font-size:12.5px">Demo payment — no real charge is made.</p>' : ''}</div></div>
    <div class="panel" style="position:sticky;top:84px"><h3 style="margin-bottom:12px">Order summary</h3>
      <div class="coupon"><input id="cpn" placeholder="Coupon code" value="${esc(cartUI.coupon)}"><button class="btn sec" onclick="cartUI.coupon=$id('cpn').value.trim();render()">Apply</button></div>
      <div>${coupons.map(k => `<span class="offer" title="${esc(k.description)}" onclick="cartUI.coupon='${esc(k.code)}';render()">${esc(k.code)}</span>`).join('')}</div>
      ${q.couponCode ? `<p class="green" style="font-size:13px;margin:8px 0">${esc(q.couponCode)} — ${esc(q.message)}</p>` : ''}
      <div style="margin:14px 0 4px;font-size:13px">${need > 0 ? `Add <b>${money(need)}</b> more for <b>FREE shipping</b>` : '<span class="green">You’ve unlocked free shipping!</span>'}</div>
      <div class="progress"><i style="width:${pct}%"></i></div>
      <div class="sumrow"><span>Subtotal</span><span>${money(q.subtotal)}</span></div>
      ${q.discount > 0 ? `<div class="sumrow green"><span>Discount</span><span>− ${money(q.discount)}</span></div>` : ''}
      <div class="sumrow"><span>Shipping</span><span>${q.shipping > 0 ? money(q.shipping) : '<span class="green">FREE</span>'}</span></div>
      <div class="sumrow total"><span>Total</span><span>${money(q.total)}</span></div>
      <button class="btn full lg" style="margin-top:14px" onclick="checkout()">Place order</button></div></div>`;
}
function setQty(id, q) { if (q < 1) return removeItem(id); run(async () => { await api('/cart/' + id, 'PUT', { quantity: q }); await refreshCounts(); render(); }); }
function removeItem(id) { run(async () => { await api('/cart/' + id, 'DELETE'); await refreshCounts(); render(); }); }
function checkout() {
  run(async () => {
    const o = await api('/orders/checkout', 'POST', { address: cartUI.address, paymentMethod: cartUI.payment, couponCode: cartUI.coupon });
    cartUI.coupon = ''; await refreshCounts();
    openModal(`<div style="text-align:center"><h1 style="font-size:24px">Order placed</h1>
      <p class="muted" style="margin:8px 0 18px">Order <b>#${o.id}</b> for <b>${money(o.total)}</b> has been confirmed.<br>Payment: ${o.paymentMethod}</p>
      <button class="btn full" onclick="closeModal();location.hash='#/orders'">View my orders</button>
      <button class="btn ghost full" style="margin-top:8px" onclick="closeModal();location.hash='#/'">Continue shopping</button></div>`);
    location.hash = '#/orders';
  });
}

/* ---------- orders ---------- */
const STEPS = ['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED'];
function timeline(status) {
  if (status === 'CANCELLED') return '<p style="margin:14px 0"><span class="pill CANCELLED">Order cancelled — stock returned to the warehouse</span></p>';
  const at = STEPS.indexOf(status);
  return `<div class="tl">${STEPS.map((s, i) => `<div class="st ${i <= at ? 'done' : ''}"><div class="dot">${i + 1}</div>${s[0] + s.slice(1).toLowerCase()}</div>`).join('')}</div>`;
}
let _orders = [];
async function renderOrders() {
  if (!session) return showAuth('login');
  _orders = await api('/orders');
  app.innerHTML = `<h1>My Orders</h1><p class="sub">${_orders.length} order(s)</p>` + (_orders.length ? _orders.map(o => `<div class="panel order">
    <div class="flex between wrap"><div><h3>Order #${o.id} ${estDelivery(o.createdAt, o.status)}</h3><span class="muted" style="font-size:13px">${fmtDate(o.createdAt)} · ${o.paymentMethod}</span></div><span class="pill ${o.status}">${o.status}</span></div>
    ${timeline(o.status)}
    <div style="margin:10px 0">${o.items.map(i => `<div class="sumrow"><span>${esc(i.name)} <span class="muted">× ${i.quantity}</span></span><span>${money(i.price * i.quantity)}</span></div>`).join('')}</div>
    <div class="muted" style="font-size:13px">Deliver to: ${esc(o.address)}</div>
    <div class="flex between wrap" style="margin-top:14px"><div><b style="font-size:18px">Total ${money(o.total)}</b>
      ${o.discount > 0 ? `<span class="green" style="font-size:12.5px"> · saved ${money(o.discount)} with ${esc(o.couponCode)}</span>` : ''}</div>
      <div class="flex"><button class="btn sec sm" onclick="reorder(${o.id})">Buy again</button><button class="btn ghost sm" onclick="downloadInvoicePdf(${o.id})">PDF Invoice</button><button class="btn ghost sm" onclick="invoice(${o.id})">Print</button>
      ${['PENDING', 'CONFIRMED'].includes(o.status) ? `<button class="btn danger sm" onclick="cancelOrder(${o.id})">Cancel order</button>` : ''}</div></div></div>`).join('')
    : '<div class="empty"><h3>No orders yet</h3><p>Your orders will show up here.</p><br><a class="btn" href="#/">Start shopping</a></div>');
}
function cancelOrder(id) { if (!confirm('Cancel this order?')) return; run(async () => { await api('/orders/' + id + '/cancel', 'PUT'); toast('Order cancelled'); render(); }); }
function invoice(id) {
  const o = _orders.find(x => x.id === id); if (!o) return;
  const f = document.createElement('iframe'); f.style.cssText = 'position:fixed;width:0;height:0;border:0'; document.body.appendChild(f);
  f.contentDocument.write(`<html><head><title>Invoice #${o.id}</title><style>body{font-family:Arial;padding:36px;color:#222}h1{color:#4f46e5;margin:0}table{width:100%;border-collapse:collapse;margin:20px 0}
    th,td{padding:10px;border-bottom:1px solid #ddd;text-align:left}td:last-child,th:last-child{text-align:right}.r{text-align:right;line-height:1.9}</style></head><body>
    <h1>SmartCart</h1><p>Tax Invoice · Order #${o.id} · ${fmtDate(o.createdAt)}</p><p><b>Billed to:</b> ${esc(o.customer)}<br>${esc(o.address)}<br>Payment: ${o.paymentMethod}</p>
    <table><tr><th>Item</th><th>Qty</th><th>Price</th><th>Amount</th></tr>${o.items.map(i => `<tr><td>${esc(i.name)}</td><td>${i.quantity}</td><td>${money(i.price)}</td><td>${money(i.price * i.quantity)}</td></tr>`).join('')}</table>
    <div class="r">Subtotal: ${money(o.subtotal)}<br>${o.discount > 0 ? 'Discount (' + esc(o.couponCode) + '): −' + money(o.discount) + '<br>' : ''}Shipping: ${o.shipping > 0 ? money(o.shipping) : 'FREE'}<br><b style="font-size:20px">Total: ${money(o.total)}</b></div>
    <p style="margin-top:40px;color:#888;text-align:center">Thank you for shopping with SmartCart!</p></body></html>`);
  f.contentDocument.close(); setTimeout(() => { f.contentWindow.focus(); f.contentWindow.print(); setTimeout(() => f.remove(), 2000); }, 300);
}

/* ---------- staff panel (admin + seller) ---------- */
const ADMIN_TABS = [['dashboard', 'Dashboard'], ['warehouses', 'Warehouses & stock'], ['products', 'Products'], ['orders', 'Orders'], ['inventory', 'Inventory alerts'], ['customers', 'Customers'], ['coupons', 'Coupons']];
const SELLER_TABS = [['warehouses', 'My warehouse stock']];
const REASONS = ['Stock received', 'Physical recount', 'Damaged / expired', 'Customer return', 'Other'];
function bars(entries) {
  const max = Math.max(1, ...entries.map(e => e[1]));
  return entries.map(([l, v]) => `<div class="bar"><span class="lbl" title="${esc(l)}">${esc(l)}</span><div class="tr"><div class="fill" style="width:${v / max * 100}%"></div></div><b>${v}</b></div>`).join('') || '<p class="muted">No data yet</p>';
}
function chart(days) {
  const max = Math.max(1, ...days.map(d => Number(d.revenue))), W = 560, H = 200, bw = 46, gap = (W - bw * 7) / 8;
  return `<svg viewBox="0 0 ${W} ${H + 34}" style="width:100%;height:auto"><defs><linearGradient id="gr" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#8b5cf6"/><stop offset="1" stop-color="#6366f1"/></linearGradient></defs>
    ${days.map((d, i) => { const h = Math.max(4, Number(d.revenue) / max * (H - 24)), x = gap + i * (bw + gap), y = H - h;
    return `<rect x="${x}" y="${y}" width="${bw}" height="${h}" rx="9" fill="url(#gr)" opacity="${Number(d.revenue) ? 1 : .25}"/>
      <text x="${x + bw / 2}" y="${y - 6}" text-anchor="middle" font-size="10.5" font-weight="600" fill="currentColor">${Number(d.revenue) ? '₹' + Math.round(d.revenue) : ''}</text>
      <text x="${x + bw / 2}" y="${H + 20}" text-anchor="middle" font-size="11" fill="#8a92b2">${new Date(d.date).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' })}</text>`; }).join('')}</svg>`;
}
async function renderAdmin() {
  if (!isStaff()) { app.innerHTML = '<div class="empty"><h2>Staff access only</h2><p><a href="#/staff">Go to staff login</a></p></div>'; return; }
  const tabs = isAdmin() ? ADMIN_TABS : SELLER_TABS;
  if (!tabs.find(t => t[0] === adminTab)) adminTab = tabs[0][0];
  let body = '';
  if (adminTab === 'dashboard') body = await tabDashboard();
  else if (adminTab === 'warehouses') body = await tabWarehouses();
  else if (adminTab === 'products') body = await tabProducts();
  else if (adminTab === 'orders') body = await tabOrders();
  else if (adminTab === 'inventory') body = await tabInventory();
  else if (adminTab === 'customers') body = await tabCustomers();
  else body = await tabCoupons();
  app.innerHTML = `<div class="admin"><aside class="aside"><div class="who"><b>${esc(session.name)}</b><span class="muted">${isAdmin() ? 'Administrator' : 'Warehouse seller'}</span></div>
    ${tabs.map(([k, l]) => `<button class="${adminTab === k ? 'on' : ''}" onclick="adminTab='${k}';render()">${l}</button>`).join('')}</aside>
    <section><h1>${tabs.find(t => t[0] === adminTab)[1]}</h1><p class="sub">${isAdmin() ? 'Manage your store, warehouses and sellers' : 'Update stock for your warehouse — changes go live on the storefront immediately'}</p>${body}</section></div>`;
}

async function tabDashboard() {
  const [d, health] = await Promise.all([
    api('/admin/dashboard'),
    fetch('/actuator/health').then(r => r.json()).catch(() => ({ status: 'UNKNOWN' }))
  ]);
  const hs = health.status || 'UNKNOWN';
  return `<div class="tools" style="margin-bottom:14px">
    <a class="btn sec sm" href="/swagger-ui.html" target="_blank">Open Swagger API Docs</a>
    <a class="btn ghost sm" href="/actuator/health" target="_blank">Actuator Health JSON</a>
  </div>
  <div class="stats">
    ${[['Revenue', money(d.revenue), ''], ['Orders', d.totalOrders, ''], ['Avg. order value', money(d.avgOrderValue), ''], ['Customers', d.totalCustomers, ''],
    ['Active products', d.totalProducts, ''], ['Units in warehouses', d.totalUnits, 'ok'], ['Low stock alerts', d.lowStockCount, d.lowStockCount ? 'warn' : 'ok'], ['System health', hs, hs === 'UP' ? 'ok' : 'warn']]
      .map(([l, v, c]) => `<div class="stat ${c}"><small>${l}</small><b>${v}</b></div>`).join('')}</div>
    <div class="panel" style="margin-bottom:18px"><h3 style="margin-bottom:10px">Revenue — last 7 days</h3>${chart(d.revenueByDay)}</div>
    <div class="row2"><div class="panel"><h3>Orders by status</h3>${bars(Object.entries(d.ordersByStatus))}</div>
    <div class="panel"><h3>Top selling products</h3>${bars(d.topProducts.map(t => [t.name, Number(t.sold)]))}</div></div>`;
}

/* ---- warehouses & stock ---- */
async function tabWarehouses() {
  const [whs, opts] = await Promise.all([api('/staff/warehouses'), api('/staff/warehouse-options')]);
  WH.list = whs; WH.opts = opts;
  if (!whs.length) return '<div class="empty"><h3>No warehouse assigned</h3><p>Ask an administrator to assign you to a warehouse.</p></div>';
  if (!WH.sel || !whs.find(w => w.id === WH.sel)) WH.sel = whs[0].id;
  const sel = whs.find(w => w.id === WH.sel);
  const [rows, logs] = await Promise.all([api(`/staff/warehouses/${WH.sel}/stock`), api(`/staff/warehouses/${WH.sel}/logs`)]);
  WH.rows = rows;
  const sellers = isAdmin() ? await api('/admin/sellers') : [];
  return `<div class="whgrid">${whs.map(w => `<div class="whc ${w.id === WH.sel ? 'on' : ''} ${w.active ? '' : 'off'}" onclick="WH.sel=${w.id};render()">
      <div class="flex between"><b>${esc(w.name)}</b><span class="tag ${w.active ? 'ok' : 'out'}">${w.active ? 'Active' : 'Disabled'}</span></div>
      <span class="muted" style="font-size:13px">${esc(w.code)} · ${esc(w.city)}</span>
      <div class="progress ${w.utilization > 85 ? 'warn' : ''}"><i style="width:${Math.min(100, w.utilization)}%"></i></div>
      <div class="flex between" style="font-size:13px"><span><b>${w.units}</b> / ${w.capacity} units (${w.utilization}%)</span><span>${w.skus} SKUs</span></div></div>`).join('')}</div>
    ${isAdmin() ? `<div class="tools"><button class="btn" onclick="warehouseForm()">Add warehouse</button><button class="btn sec" onclick="warehouseForm(${sel.id})">Edit selected</button>
      <button class="btn ghost" onclick="toggleWarehouse(${sel.id})">${sel.active ? 'Disable' : 'Enable'} selected</button><button class="btn ghost" onclick="sellerForm()">Add seller account</button></div>` : ''}
    <div class="panel" style="margin-bottom:18px"><div class="flex between wrap" style="margin-bottom:12px"><div><h3>Stock in ${esc(sel.name)}</h3><span class="muted" style="font-size:13px">Updates here change the quantity customers see in the shop.</span></div>
      <div class="tools" style="margin:0"><input placeholder="Search product…" oninput="WH.q=this.value;$id('whb').innerHTML=whRows()">
      <label class="switch" style="margin:0"><input type="checkbox" ${WH.low ? 'checked' : ''} onchange="WH.low=this.checked;$id('whb').innerHTML=whRows()"> Low stock only</label>
      <button class="btn ghost sm" onclick="csv('warehouse-stock.csv',[['Product','Category','Qty in warehouse','Total stock','Reorder level'],...WH.rows.map(r=>[r.name,r.category,r.quantity,r.totalStock,r.reorderLevel])])">Export CSV</button></div></div>
      <div class="tbl"><table><tr><th>Product</th><th>In warehouse</th><th>Total (all)</th><th>Reorder at</th><th>Update quantity</th></tr><tbody id="whb">${whRows()}</tbody></table></div></div>
    ${isAdmin() ? `<div class="panel tbl" style="margin-bottom:18px"><h3 style="margin-bottom:10px">Seller accounts</h3><table><tr><th>Name</th><th>Email</th><th>Warehouse</th></tr>
      ${sellers.map(s => `<tr><td><b>${esc(s.name)}</b></td><td>${esc(s.email)}</td><td>${esc(s.warehouseName || '-')}</td></tr>`).join('') || '<tr><td colspan="3" class="muted">No sellers yet</td></tr>'}</table></div>` : ''}
    <div class="panel tbl"><h3 style="margin-bottom:10px">Recent stock movements</h3><table><tr><th>Time</th><th>Product</th><th>Change</th><th>Warehouse qty</th><th>Reason</th><th>By</th></tr>
      ${logs.map(l => `<tr><td>${fmtDate(l.createdAt)}</td><td>${esc(l.productName)}</td><td><b style="color:var(--${l.changeQty < 0 ? 'bad' : 'ok'})">${l.changeQty > 0 ? '+' : ''}${l.changeQty}</b></td><td>${l.warehouseQty ?? '-'}</td><td>${esc(l.reason)}</td><td>${esc(l.updatedBy || '')}</td></tr>`).join('') || '<tr><td colspan="6" class="muted">No movements yet</td></tr>'}</table></div>`;
}
function whRows() {
  const f = WH.q.toLowerCase();
  return WH.rows.filter(r => (r.name.toLowerCase().includes(f) || r.category.toLowerCase().includes(f)) && (!WH.low || r.totalStock <= r.reorderLevel)).map(r => {
    const cls = r.quantity <= 0 ? 'out' : r.quantity <= r.reorderLevel ? 'low' : 'ok';
    return `<tr><td><div class="flex">${thumb({ name: r.name, category: r.category, imageUrl: r.imageUrl })}<div><b>${esc(r.name)}</b><br><span class="muted" style="font-size:12px">${esc(r.category)}</span></div></div></td>
      <td><span class="tag ${cls}">${r.quantity}</span></td><td>${r.totalStock}</td><td>${r.reorderLevel}</td>
      <td><div class="upd"><select id="m${r.productId}"><option value="SET">Set to</option><option value="ADD">Add</option><option value="REMOVE">Remove</option></select>
      <input id="q${r.productId}" type="number" min="0" placeholder="Qty"><select id="r${r.productId}">${REASONS.map(x => `<option>${x}</option>`).join('')}</select>
      <button class="btn sm" onclick="updStock(${r.productId})">Update</button><button class="btn ghost sm" onclick="transferForm(${r.productId})">Transfer</button></div></td></tr>`;
  }).join('') || '<tr><td colspan="5" class="muted">No products match</td></tr>';
}
function updStock(pid) {
  run(async () => {
    const mode = $id('m' + pid).value, qv = $id('q' + pid).value;
    if (qv === '' || Number(qv) < 0) throw new Error('Enter a valid quantity');
    await api(`/staff/warehouses/${WH.sel}/stock/${pid}`, 'PUT',
      { mode: mode === 'SET' ? 'SET' : 'ADD', quantity: mode === 'REMOVE' ? -Number(qv) : Number(qv), reason: $id('r' + pid).value });
    toast('Stock updated — the storefront now shows the new quantity'); render();
  });
}
function transferForm(pid) {
  const r = WH.rows.find(x => x.productId === pid), others = WH.opts.filter(o => o.id !== WH.sel), from = WH.list.find(w => w.id === WH.sel);
  if (!others.length) return toast('Create another warehouse to transfer stock', true);
  openModal(`<h1 style="font-size:22px;margin-bottom:6px">Transfer stock</h1><p class="muted" style="margin-bottom:16px">${esc(r.name)} — ${r.quantity} available in ${esc(from.name)}</p>
    <label>Destination warehouse</label><select id="tTo">${others.map(o => `<option value="${o.id}">${esc(o.name)} (${esc(o.code)})</option>`).join('')}</select>
    <label>Quantity</label><input id="tQty" type="number" min="1" max="${r.quantity}" value="1">
    <button class="btn full lg" onclick="doTransfer(${pid})">Transfer</button>`);
}
function doTransfer(pid) {
  run(async () => {
    await api('/staff/transfer', 'POST', { fromWarehouseId: WH.sel, toWarehouseId: Number($id('tTo').value), productId: pid, quantity: Number($id('tQty').value) });
    closeModal(); toast('Stock transferred'); render();
  });
}
function warehouseForm(id) {
  const w = id ? WH.list.find(x => x.id === id) : { name: '', code: '', city: '', address: '', capacity: 1000 };
  openModal(`<h1 style="font-size:22px;margin-bottom:16px">${id ? 'Edit' : 'Add'} warehouse</h1>
    <label>Name</label><input id="wName" value="${esc(w.name)}"><div class="row2"><div><label>Code</label><input id="wCode" value="${esc(w.code)}" ${id ? 'disabled' : ''} placeholder="HYD-02"></div>
    <div><label>City</label><input id="wCity" value="${esc(w.city)}"></div></div><label>Address</label><input id="wAddr" value="${esc(w.address || '')}">
    <label>Capacity (units)</label><input id="wCap" type="number" min="1" value="${w.capacity}"><button class="btn full lg" onclick="saveWarehouse(${id || 'null'})">Save warehouse</button>`);
}
function saveWarehouse(id) {
  run(async () => {
    const b = { name: $id('wName').value, code: $id('wCode').value, city: $id('wCity').value, address: $id('wAddr').value, capacity: Number($id('wCap').value) };
    const w = await api(id ? '/admin/warehouses/' + id : '/admin/warehouses', id ? 'PUT' : 'POST', b);
    WH.sel = w.id; closeModal(); toast('Warehouse saved'); render();
  });
}
function toggleWarehouse(id) { if (!confirm('Change this warehouse’s status? Disabled warehouses do not count towards available stock.')) return; run(async () => { await api('/admin/warehouses/' + id + '/toggle', 'PUT'); render(); }); }
function sellerForm() {
  openModal(`<h1 style="font-size:22px;margin-bottom:16px">Add seller account</h1><label>Name</label><input id="slName"><label>Email</label><input id="slEmail" type="email">
    <label>Password</label><input id="slPass" type="password" placeholder="min 6 characters"><label>Warehouse</label>
    <select id="slWh">${WH.list.map(w => `<option value="${w.id}" ${w.id === WH.sel ? 'selected' : ''}>${esc(w.name)}</option>`).join('')}</select>
    <button class="btn full lg" onclick="saveSeller()">Create seller</button>`);
}
function saveSeller() {
  run(async () => {
    await api('/admin/sellers', 'POST', { name: $id('slName').value, email: $id('slEmail').value, password: $id('slPass').value, warehouseId: Number($id('slWh').value) });
    closeModal(); toast('Seller account created'); render();
  });
}

/* ---- products ---- */
async function tabProducts() {
  AC.products = await api('/admin/products');
  return `<div class="tools"><button class="btn" onclick="productForm()">Add product</button><input placeholder="Search products…" oninput="$id('pt').innerHTML=prodRows(this.value)">
    <button class="btn ghost" onclick="csv('products.csv',[['ID','Name','Category','Price','Stock','Reorder','Active'],...AC.products.map(p=>[p.id,p.name,p.category,p.price,p.stock,p.reorderLevel,p.active])])">Export CSV</button></div>
    <div class="panel tbl"><table><tr><th>Product</th><th>Category</th><th>Price</th><th>Stock (all warehouses)</th><th>Rating</th><th>Status</th><th></th></tr><tbody id="pt">${prodRows('')}</tbody></table></div>`;
}
function prodRows(f) {
  f = (f || '').toLowerCase();
  return AC.products.filter(p => p.name.toLowerCase().includes(f) || p.category.toLowerCase().includes(f)).map(p => `<tr><td><div class="flex">${thumb(p)}<b>${esc(p.name)}</b></div></td><td>${esc(p.category)}</td><td>${money(p.price)}</td>
    <td><span class="tag ${p.stock <= 0 ? 'out' : p.stock <= p.reorderLevel ? 'low' : 'ok'}">${p.stock}</span></td><td>${stars(p.avgRating)} <span class="muted">${p.reviewCount}</span></td>
    <td>${p.active ? '<span class="tag ok">Active</span>' : '<span class="tag out">Removed</span>'}</td>
    <td>${p.active ? `<button class="btn sec sm" onclick="productForm(${p.id})">Edit</button> <button class="btn danger sm" onclick="delProduct(${p.id})">Delete</button>` : ''}</td></tr>`).join('');
}
function delProduct(id) { if (!confirm('Remove this product from the store?')) return; run(async () => { await api('/admin/products/' + id, 'DELETE'); render(); }); }
function productForm(id) {
  let p = { name: '', category: '', price: '', stock: 0, reorderLevel: 5, imageUrl: '', description: '' };
  if (id) p = AC.products.find(x => x.id === id);
  openModal(`<h1 style="font-size:22px;margin-bottom:16px">${id ? 'Edit' : 'Add'} product</h1>
    ${p.imageUrl ? `<img class="imgprev" src="${esc(p.imageUrl)}" onerror="this.remove()">` : ''}
    <label>Name</label><input id="fName" value="${esc(p.name)}">
    <div class="row2"><div><label>Category</label><input id="fCat" value="${esc(p.category)}" list="cats"><datalist id="cats">${Object.keys(CAT).map(c => `<option value="${c}">`).join('')}</datalist></div>
    <div><label>Price (₹)</label><input id="fPrice" type="number" step="0.01" value="${p.price}"></div></div>
    <div class="row2">${id ? `<div><label>Stock</label><input value="${p.stock}" disabled title="Managed in Warehouses"></div>` : '<div><label>Initial stock (main warehouse)</label><input id="fStock" type="number" min="0" value="0"></div>'}
    <div><label>Reorder level</label><input id="fRe" type="number" value="${p.reorderLevel}"></div></div>
    ${id ? '<p class="muted" style="font-size:12px;margin:-4px 0 12px">Stock is managed per warehouse in “Warehouses &amp; stock”.</p>' : ''}
    <label>Product photo — upload a file</label><input id="fFile" type="file" accept="image/*">
    <label>…or paste an image URL</label><input id="fImg" value="${esc(p.imageUrl || '')}" placeholder="https://…">
    <label>Description</label><textarea id="fDesc" rows="3">${esc(p.description || '')}</textarea>
    <button class="btn full lg" onclick="saveProduct(${id || 'null'})">Save product</button>`);
}
function saveProduct(id) {
  run(async () => {
    const g = i => $id(i) ? $id(i).value : '';
    const saved = await api(id ? '/admin/products/' + id : '/admin/products', id ? 'PUT' : 'POST', { name: g('fName'), category: g('fCat'), price: Number(g('fPrice')),
      stock: Number(g('fStock') || 0), reorderLevel: Number(g('fRe')), imageUrl: g('fImg'), description: g('fDesc') });
    const file = $id('fFile').files[0];
    if (file) {
      const fd = new FormData(); fd.append('file', file);
      const res = await fetch('/api/admin/products/' + saved.id + '/image', { method: 'POST', headers: { Authorization: 'Bearer ' + session.token }, body: fd });
      if (!res.ok) { let m = 'Image upload failed'; try { m = (await res.json()).message || m; } catch (e) { } throw new Error(m); }
    }
    closeModal(); toast('Product saved'); render();
  });
}

/* ---- orders / inventory / customers / coupons ---- */
async function tabOrders() {
  AC.orders = await api('/admin/orders'); AC.of = AC.of || 'ALL';
  return `<div class="tools">${['ALL', 'PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED'].map(s => `<span class="chip ${AC.of === s ? 'on' : ''}" onclick="AC.of='${s}';render()">${s}</span>`).join('')}
    <button class="btn ghost sm" style="margin-left:auto" onclick="csv('orders.csv',[['Order','Customer','Date','Payment','Total','Status'],...AC.orders.map(o=>[o.id,o.customer,o.createdAt,o.paymentMethod,o.total,o.status])])">Export CSV</button></div>
    <div class="panel tbl"><table><tr><th>#</th><th>Customer</th><th>Date</th><th>Items</th><th>Payment</th><th>Total</th><th>Status</th></tr>
    ${AC.orders.filter(o => AC.of === 'ALL' || o.status === AC.of).map(o => `<tr><td><b>${o.id}</b></td><td>${esc(o.customer)}</td><td>${fmtDate(o.createdAt)}</td>
    <td>${o.items.map(i => esc(i.name) + ' ×' + i.quantity).join('<br>')}</td><td>${o.paymentMethod}</td><td><b>${money(o.total)}</b></td>
    <td>${['CANCELLED', 'DELIVERED'].includes(o.status) ? `<span class="pill ${o.status}">${o.status}</span>` :
      `<select style="width:auto;margin:0;padding:7px" onchange="setStatus(${o.id},this.value)">${['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED', 'CANCELLED'].map(s => `<option ${s === o.status ? 'selected' : ''}>${s}</option>`).join('')}</select>`}</td></tr>`).join('') || '<tr><td colspan="7" class="muted">No orders</td></tr>'}</table></div>`;
}
function setStatus(id, status) { run(async () => { await api('/admin/orders/' + id + '/status', 'PUT', { status }); toast('Order #' + id + ' → ' + status); render(); }); }

async function tabInventory() {
  const [low, logs, opts] = await Promise.all([api('/admin/low-stock'), api('/admin/stock-logs'), api('/staff/warehouse-options')]);
  WH.opts = opts;
  return `<div class="panel tbl" style="margin-bottom:18px"><h3 style="margin-bottom:10px">Low stock alerts</h3>${low.length ? `<table><tr><th>Product</th><th>Total stock</th><th>Reorder level</th><th>Restock into warehouse</th></tr>
    ${low.map(p => `<tr><td><div class="flex">${thumb(p)}<b>${esc(p.name)}</b></div></td><td><span class="tag ${p.stock === 0 ? 'out' : 'low'}">${p.stock}</span></td><td>${p.reorderLevel}</td>
    <td><div class="upd"><select id="rw${p.id}">${opts.map(o => `<option value="${o.id}">${esc(o.name)}</option>`).join('')}</select>
    <input id="rq${p.id}" type="number" min="1" value="20"><button class="btn sm" onclick="quickRestock(${p.id})">Add stock</button></div></td></tr>`).join('')}</table>` : '<p class="muted">All products are sufficiently stocked.</p>'}</div>
    <div class="panel tbl"><h3 style="margin-bottom:10px">Stock movement log (all warehouses)</h3><table><tr><th>Time</th><th>Product</th><th>Warehouse</th><th>Change</th><th>Total after</th><th>Reason</th><th>By</th></tr>
    ${logs.map(l => `<tr><td>${fmtDate(l.createdAt)}</td><td>${esc(l.productName)}</td><td>${esc(l.warehouseName || '-')}</td><td><b style="color:var(--${l.changeQty < 0 ? 'bad' : 'ok'})">${l.changeQty > 0 ? '+' : ''}${l.changeQty}</b></td><td>${l.stockAfter}</td><td>${esc(l.reason)}</td><td>${esc(l.updatedBy || '')}</td></tr>`).join('')}</table></div>`;
}
function quickRestock(pid) {
  run(async () => {
    await api(`/staff/warehouses/${$id('rw' + pid).value}/stock/${pid}`, 'PUT', { mode: 'ADD', quantity: Number($id('rq' + pid).value), reason: 'Stock received' });
    toast('Stock added — live on the storefront'); render();
  });
}
async function tabCustomers() {
  AC.customers = await api('/admin/customers');
  return `<div class="tools"><button class="btn ghost sm" onclick="csv('customers.csv',[['Name','Email','Orders','Spent'],...AC.customers.map(c=>[c.name,c.email,c.orders,c.spent])])">Export CSV</button></div>
    <div class="panel tbl"><table><tr><th>Customer</th><th>Email</th><th>Orders</th><th>Total spent</th></tr>
    ${AC.customers.map(c => `<tr><td><b>${esc(c.name)}</b></td><td>${esc(c.email)}</td><td>${c.orders}</td><td><b>${money(c.spent)}</b></td></tr>`).join('') || '<tr><td colspan="4" class="muted">No customers</td></tr>'}</table></div>`;
}
async function tabCoupons() {
  const cs = await api('/admin/coupons');
  return `<div class="panel" style="margin-bottom:18px"><h3 style="margin-bottom:12px">Create coupon</h3><div class="row2"><div><label>Code</label><input id="cCode" placeholder="FESTIVE15"></div><div><label>Discount %</label><input id="cPct" type="number" value="10"></div></div>
    <div class="row2"><div><label>Minimum order (₹)</label><input id="cMin" type="number" value="0"></div><div><label>Description</label><input id="cDesc" placeholder="15% off festive sale"></div></div><button class="btn" onclick="addCoupon()">Create coupon</button></div>
    <div class="panel tbl"><table><tr><th>Code</th><th>Discount</th><th>Min order</th><th>Description</th><th>Status</th><th></th></tr>
    ${cs.map(c => `<tr><td><b>${esc(c.code)}</b></td><td>${c.percent}%</td><td>${money(c.minOrder)}</td><td>${esc(c.description)}</td><td>${c.active ? '<span class="tag ok">Active</span>' : '<span class="tag out">Disabled</span>'}</td>
    <td><button class="btn sec sm" onclick="toggleCoupon(${c.id})">${c.active ? 'Disable' : 'Enable'}</button></td></tr>`).join('')}</table></div>`;
}
function addCoupon() {
  run(async () => {
    await api('/admin/coupons', 'POST', { code: $id('cCode').value, percent: Number($id('cPct').value), minOrder: Number($id('cMin').value), description: $id('cDesc').value });
    toast('Coupon created'); render();
  });
}
function toggleCoupon(id) { run(async () => { await api('/admin/coupons/' + id + '/toggle', 'PUT'); render(); }); }

/* ---------- router ---------- */
async function render() {
  renderNav();
  const h = location.hash || '#/';
  try {
    if (h === '#/cart') await renderCart();
    else if (h === '#/orders') await renderOrders();
    else if (h === '#/wishlist') await renderWishlist();
    else if (h === '#/admin') await renderAdmin();
    else if (h === '#/staff') renderStaffLogin();
    else await renderShop();
  } catch (e) { toast(e.message, true); }
  renderNav();
}
window.addEventListener('hashchange', () => { window.scrollTo(0, 0); render(); });
refreshCounts().then(render);
