const $ = (id) => document.getElementById(id);
let mode = 'login';

async function checkExistingSession() {
  try {
    const r = await fetch('/api/auth/me');
    if (r.ok) window.location.replace('/');
  } catch {}
}
checkExistingSession();

function setMode(next) {
  mode = next;
  const register = mode === 'register';
  $('loginTab').classList.toggle('active', !register);
  $('registerTab').classList.toggle('active', register);
  $('nameField').classList.toggle('hidden', !register);
  $('name').required = register;
  $('password').autocomplete = register ? 'new-password' : 'current-password';
  $('authTitle').textContent = register ? 'Create your workspace' : 'Welcome back';
  $('authSubtitle').textContent = register ? 'Create an account to save your personal dashboard session.' : 'Log in to your personalized stock dashboard.';
  $('authSubmit').textContent = register ? 'Create account' : 'Login to StockPulse';
  $('authError').classList.remove('show');
}

$('loginTab').addEventListener('click', () => setMode('login'));
$('registerTab').addEventListener('click', () => setMode('register'));

$('authForm').addEventListener('submit', async (event) => {
  event.preventDefault();
  const payload = {
    name: $('name').value.trim(),
    email: $('email').value.trim(),
    password: $('password').value
  };
  const endpoint = mode === 'register' ? '/api/auth/register' : '/api/auth/login';
  const submit = $('authSubmit');
  submit.disabled = true;
  submit.textContent = mode === 'register' ? 'Creating…' : 'Signing in…';

  try {
    const r = await fetch(endpoint, {
      method: 'POST',
      headers: {'Content-Type': 'application/json', 'Accept': 'application/json'},
      body: JSON.stringify(payload)
    });
    const body = await r.json().catch(() => ({}));
    if (!r.ok) throw new Error(body.error || 'Authentication failed.');
    window.location.replace('/');
  } catch (error) {
    $('authError').textContent = error.message;
    $('authError').classList.add('show');
  } finally {
    submit.disabled = false;
    submit.textContent = mode === 'register' ? 'Create account' : 'Login to StockPulse';
  }
});
