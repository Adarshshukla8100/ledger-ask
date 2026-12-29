const $ = id => document.getElementById(id);
const problems = {
  error: 'That username and password don\'t match. Check for capital letters and extra spaces.',
  unavailable: 'LedgerAsk can\'t check logins right now. Restart the app and try again.',
};

function showProblem(search) {
  const key = Object.keys(problems).find(k => new URLSearchParams(search).has(k));
  $('problem').textContent = problems[key] ?? '';
  return Boolean(key);
}

$('show').addEventListener('change', event => {
  $('password').type = event.target.checked ? 'text' : 'password';
});

$('login').addEventListener('submit', async event => {
  event.preventDefault();
  const button = event.target.querySelector('button');
  button.disabled = true;
  $('problem').textContent = '';
  try {
    const token = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] ?? '';
    const response = await fetch('/login', {
      method: 'POST',
      headers: { 'X-XSRF-TOKEN': decodeURIComponent(token) },
      body: new URLSearchParams(new FormData(event.target)),
    });
    const landed = new URL(response.url);
    if (response.ok && landed.pathname !== '/login') {
      location.href = '/';
      return;
    }
    if (!showProblem(landed.search)) $('problem').textContent = 'Something went wrong. Reload the page and try again.';
    $('password').select();
  } catch {
    $('problem').textContent = 'Can\'t reach LedgerAsk. Check that the app is still running.';
  } finally {
    button.disabled = false;
  }
});

showProblem(location.search);
// The button starts disabled, so the form can't be sent before this script is ready to handle it.
$('login').querySelector('button').disabled = false;
