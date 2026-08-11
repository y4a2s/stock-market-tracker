window.StockPulseReady = (async function () {
  try {
    const response = await fetch('/api/auth/me', { headers: { Accept: 'application/json' } });
    if (!response.ok) {
      window.location.replace('/login.html');
      return null;
    }
    const user = await response.json();
    window.StockPulseUser = user;
    const badge = document.getElementById('userBadge');
    if (badge) badge.textContent = user.name || user.email;
    return user;
  } catch {
    window.location.replace('/login.html');
    return null;
  }
})();
