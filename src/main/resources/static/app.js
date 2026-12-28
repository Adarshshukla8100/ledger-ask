const $ = id => document.getElementById(id);
const rupees = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });

async function api(path, options = {}) {
  const token = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1];
  const response = await fetch(path, {
    ...options,
    headers: { 'Content-Type': 'application/json', ...(token && { 'X-XSRF-TOKEN': decodeURIComponent(token) }) },
  });
  if (response.status === 401) location.href = '/login';
  return response;
}

async function showAccounts() {
  const accounts = await (await api('/api/accounts')).json();
  $('accounts').replaceChildren(...accounts.map(account => {
    const p = document.createElement('p');
    const balance = document.createElement('strong');
    balance.textContent = rupees.format(account.balance);
    p.append(account.name, balance);
    return p;
  }));
}

// textContent everywhere: answers and merchant names are never treated as HTML.
function showResult(answer, mode = '', lookups = []) {
  $('answer').textContent = answer;
  $('mode').textContent = mode;
  $('lookups').replaceChildren(...lookups.map(l => {
    const li = document.createElement('li');
    li.textContent = `${l.name}(${l.filter}) → ${l.result}`;
    return li;
  }));
  $('result').hidden = false;
}

$('ask').addEventListener('submit', async event => {
  event.preventDefault();
  const button = event.submitter ?? event.target.querySelector('.row button');
  button.disabled = true;
  showResult('Looking that up…');
  try {
    const response = await api('/api/ask', { method: 'POST', body: JSON.stringify({ question: $('question').value }) });
    const body = await response.json();
    if (response.ok) {
      showResult(body.answer, body.mode === 'demo' ? 'Demo mode: keyword matching, no AI.' : 'Answered by Claude. Figures looked up in the ledger:', body.lookups);
    } else {
      showResult(body.detail ?? 'Something went wrong. Please try again.');
    }
  } catch {
    showResult('Could not reach the server. Please try again.');
  } finally {
    button.disabled = false;
  }
});

document.querySelectorAll('.examples button').forEach(example => example.addEventListener('click', () => {
  $('question').value = example.textContent;
  $('ask').requestSubmit();
}));

$('logout').addEventListener('click', async () => {
  await api('/logout', { method: 'POST' });
  location.href = '/login';
});

showAccounts();
