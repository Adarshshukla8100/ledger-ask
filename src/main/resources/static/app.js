const $ = id => document.getElementById(id);
const rupees = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });
// Transaction dates have no time of day, so they are read and shown in UTC to stop them moving by a day.
const shortDay = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' });
const longDay = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' });
const weekday = new Intl.DateTimeFormat('en-IN', { weekday: 'long', timeZone: 'UTC' });
const askedAt = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit' });
const monthName = new Intl.DateTimeFormat('en-IN', { month: 'long', year: 'numeric', timeZone: 'UTC' });
const calm = matchMedia('(prefers-reduced-motion: reduce)');
const CATEGORIES = ['FOOD', 'SHOPPING', 'TRAVEL', 'RENT', 'BILLS', 'SALARY', 'OTHER'];

const state = { month: null, latest: null, category: null, from: '', to: '' };

async function api(path, options = {}) {
  const token = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1];
  const response = await fetch(path, {
    ...options,
    headers: { 'Content-Type': 'application/json', ...(token && { 'X-XSRF-TOKEN': decodeURIComponent(token) }) },
  });
  if (response.status === 401) location.href = '/login';
  return response;
}

async function load(path) {
  const response = await api(path);
  if (!response.ok) throw new Error(`${path} returned ${response.status}`);
  return response.json();
}

// Text always goes in as text, so answers and merchant names are never treated as HTML.
function el(tag, props = {}, ...children) {
  const node = Object.assign(document.createElement(tag), props);
  node.append(...children);
  return node;
}

const utc = date => new Date(`${date}T00:00:00Z`);
const label = category => category[0] + category.slice(1).toLowerCase();

function countUp(node, amount) {
  const done = () => { node.textContent = rupees.format(amount); };
  if (calm.matches || document.hidden) return done();
  const start = performance.now();
  const step = now => {
    const t = Math.min((now - start) / 700, 1);
    if (t === 1) return done();
    node.textContent = rupees.format(amount * (1 - (1 - t) ** 3));
    requestAnimationFrame(step);
  };
  requestAnimationFrame(step);
}

async function showAccounts() {
  const accounts = await load('/api/accounts');
  $('accounts').replaceChildren(...accounts.map(account => {
    const balance = el('strong');
    countUp(balance, account.balance);
    return el('p', {}, account.name, balance);
  }));
}

/* Questions and answers */

function reveal(node, text) {
  // Whole answer is on the page at once; CSS fades the words in one after another.
  node.replaceChildren(...text.split(/(?<=\s)/).map((word, i) => {
    const span = el('span', { textContent: word });
    span.style.animationDelay = `${Math.min(i * 45, 1200)}ms`;
    return span;
  }));
}

async function ask(question) {
  const button = $('ask').querySelector('.row button');
  if (button.disabled) return;
  button.disabled = true;
  const answer = el('p', { className: 'answer waiting', textContent: 'Looking that up' });
  const reply = el('div', { className: 'reply' }, answer);
  const turn = el('article', {}, el('p', { className: 'asked', textContent: question }), reply);
  $('chat').hidden = false;
  $('chat').append(turn);
  $('chat').scrollTop = $('chat').scrollHeight;
  let text;
  try {
    const response = await api('/api/ask', { method: 'POST', body: JSON.stringify({ question }) });
    const body = await response.json();
    if (response.ok) {
      text = body.answer;
      const demo = body.mode === 'demo';
      reply.append(el('p', { className: 'mode', textContent: demo ? 'Demo mode: keyword matching, no AI.' : 'Answered by Claude.' }));
      if (body.lookups.length) {
        reply.append(el('details', {}, el('summary', { textContent: 'How I got this' }),
          el('ul', {}, ...body.lookups.map(l => el('li', { textContent: `${l.name}(${l.filter}) → ${l.result}` })))));
      }
      $('question').value = '';
    } else {
      text = body.detail ?? 'Something went wrong. Please try again.';
    }
  } catch {
    text = 'Could not reach the server. Check that the app is still running, then try again.';
  } finally {
    button.disabled = false;
  }
  answer.classList.remove('waiting');
  reveal(answer, text);
  $('chat').scrollTop = $('chat').scrollHeight;
  showRecent().catch(console.error);
}

async function showRecent() {
  // Newest first, so the first time a question appears is the last time it was asked.
  const latest = new Map();
  for (const entry of await load('/api/audit')) {
    if (entry.mode !== 'mcp' && !latest.has(entry.question)) latest.set(entry.question, entry.askedAt);
  }
  const asked = [...latest].slice(0, 5);
  $('recent').hidden = asked.length === 0;
  $('recent-list').replaceChildren(...asked.map(([question, time]) =>
    el('li', {}, el('button', { type: 'button', onclick: () => ask(question) }, question,
      el('time', { dateTime: time, textContent: askedAt.format(new Date(time)) })))));
}

/* Spending for one month, and transactions for that month or any other dates */

function range(month) {
  const [year, number] = month.split('-').map(Number);
  return { from: `${month}-01`, to: `${month}-${new Date(Date.UTC(year, number, 0)).getUTCDate()}` };
}

function shift(month, by) {
  const [year, number] = month.split('-').map(Number);
  return new Date(Date.UTC(year, number - 1 + by, 1)).toISOString().slice(0, 7);
}

let spendingRequest = 0;
async function showSpending(month) {
  const request = ++spendingRequest;
  const spending = await load('/api/spending' + (month ? `?month=${month}` : ''));
  if (request !== spendingRequest) return; // a newer month was picked meanwhile
  state.month = spending.month;
  state.latest = spending.latest;
  const name = monthName.format(utc(`${state.month}-01`));
  $('month').textContent = name;
  $('later').disabled = state.month >= state.latest;

  const rows = spending.categories;
  $('spent').textContent = rows.length ? 'Pick a bar to see only those transactions.' : `No spending in ${name}.`;
  $('chart').replaceChildren(...rows.map(({ category, total }, i) => {
    const fill = el('span', { className: 'fill' });
    fill.style.width = `${Math.max(total / rows[0].total * 100, 1)}%`;
    fill.style.animationDelay = `${i * 70}ms`;
    const bar = el('button', { type: 'button', className: 'bar', onclick: () => pick(category, range(state.month)) },
      el('span', { textContent: label(category) }),
      el('span', { className: 'track' }, fill),
      el('span', { className: 'amount', textContent: rupees.format(total) }));
    bar.dataset.category = category;
    return bar;
  }));
  $('back').textContent = `Back to ${name}`;
  markPicked();
  await showDates(range(state.month));
}

function pick(category, dates = state) {
  state.category = state.category === category ? null : category;
  markPicked();
  showDates(dates).catch(listFailed);
}

// An empty date means no limit on that side.
function showDates({ from, to }) {
  Object.assign(state, { from, to });
  $('from').value = from;
  $('to').value = to;
  return showTransactions();
}

function periodText({ from, to }) {
  const [first, last] = [from, to].map(date => date && longDay.format(utc(date)));
  if (first && last) return first === last ? first : `${first} to ${last}`;
  return first ? `From ${first}` : last ? `Up to ${last}` : 'All dates';
}

function markPicked() {
  document.querySelectorAll('[data-category]').forEach(button =>
    button.setAttribute('aria-pressed', String(button.dataset.category === (state.category ?? ''))));
  $('chart').classList.toggle('picked', state.category !== null);
}

let listRequest = 0;
async function showTransactions() {
  if (!state.month) return;
  const request = ++listRequest;
  const month = range(state.month);
  $('back').hidden = state.from === month.from && state.to === month.to;
  $('period').textContent = periodText(state);
  if (state.from && state.to && state.from > state.to) {
    $('count').textContent = 'The From date is after the To date. Change one of them.';
    $('transactions').replaceChildren();
    $('totals').hidden = $('download').hidden = true;
    return;
  }
  const query = new URLSearchParams();
  if (state.from) query.set('from', state.from);
  if (state.to) query.set('to', state.to);
  if (state.category) query.set('category', state.category);
  if ($('merchant').value.trim()) query.set('merchant', $('merchant').value);
  const [{ matches, transactions }, totals] = await Promise.all([load(`/api/transactions?${query}`), load(`/api/totals?${query}`)]);
  if (request !== listRequest) return; // the filters changed meanwhile
  $('count').textContent = matches === 0 ? 'Nothing matches. Try other dates, or another category or merchant.'
    : matches > transactions.length ? `Newest ${transactions.length} of ${matches}`
    : `${matches} transaction${matches === 1 ? '' : 's'}`;
  $('money-in').textContent = rupees.format(totals.in);
  $('money-out').textContent = rupees.format(totals.out);
  $('download').href = `/api/transactions.csv?${query}`;
  $('totals').hidden = $('download').hidden = matches === 0;
  $('transactions').replaceChildren(...transactions.map(t => {
    const credit = t.direction === 'CREDIT';
    return el('li', {},
      el('time', { dateTime: t.date }, shortDay.format(utc(t.date)), el('small', { textContent: weekday.format(utc(t.date)) })),
      el('span', { className: 'merchant' }, t.merchant, el('small', { textContent: label(t.category) })),
      el('span', { className: credit ? 'amount credit' : 'amount', textContent: (credit ? '+' : '') + rupees.format(t.amount) }));
  }));
}

function listFailed(error) {
  console.error(error);
  $('count').textContent = 'Could not load this. Check that the app is still running, then reload the page.';
}

/* Wiring */

$('ask').addEventListener('submit', event => {
  event.preventDefault();
  const question = $('question').value.trim();
  if (question) ask(question);
});
$('examples').addEventListener('click', event => {
  if (event.target.tagName === 'BUTTON') ask(event.target.textContent);
});
$('categories').append(...['', ...CATEGORIES].map(category => {
  const chip = el('button', { type: 'button', textContent: category ? label(category) : 'All', onclick: () => pick(category || null) });
  chip.dataset.category = category;
  return chip;
}));
let typing;
$('merchant').addEventListener('input', () => {
  clearTimeout(typing);
  typing = setTimeout(() => showTransactions().catch(listFailed), 200);
});
$('earlier').addEventListener('click', () => showSpending(shift(state.month, -1)).catch(listFailed));
$('later').addEventListener('click', () => showSpending(shift(state.month, 1)).catch(listFailed));
for (const id of ['from', 'to']) {
  $(id).addEventListener('change', () => showDates({ from: $('from').value, to: $('to').value }).catch(listFailed));
}
$('all-dates').addEventListener('click', () => showDates({ from: '', to: '' }).catch(listFailed));
$('back').addEventListener('click', () => showDates(range(state.month)).catch(listFailed));
$('logout').addEventListener('click', async () => {
  await api('/logout', { method: 'POST' });
  location.href = '/login';
});

markPicked();
load('/api/me').then(me => { $('who').textContent = `Hello, ${me.username}`; }).catch(console.error);
showAccounts().catch(console.error);
showRecent().catch(console.error);
showSpending().catch(listFailed);
