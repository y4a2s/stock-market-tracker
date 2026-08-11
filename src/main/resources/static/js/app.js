let stocks = [];
let chart;
let selectedSymbol = null;
let searchResults = [];
let searchTimer;
let refreshTimer;

const DEFAULT_WATCHLIST = ['RELIANCE:NSE', 'TCS:NSE', 'INFY:NSE', 'HDFCBANK:NSE', 'ICICIBANK:NSE'];

let storedWatchlist;
try {
  storedWatchlist = JSON.parse(localStorage.getItem('watchlist') || 'null');
} catch {
  storedWatchlist = null;
}

let watchSymbols = Array.isArray(storedWatchlist)
  ? storedWatchlist.map((s) => String(s).trim().toUpperCase()).filter(validClientSymbol)
  : DEFAULT_WATCHLIST.slice();

if (!watchSymbols.length) watchSymbols = DEFAULT_WATCHLIST.slice();

const $ = (id) => document.getElementById(id);

function showError(message) {
  const box = $('error');
  box.textContent = message;
  box.classList.add('show');
  $('statusDot').classList.add('error');
  window.clearTimeout(showError.timer);
  showError.timer = window.setTimeout(() => box.classList.remove('show'), 7000);
}

function clearError() {
  $('error').classList.remove('show');
  $('statusDot').classList.remove('error');
}

function validClientSymbol(symbol) {
  return /^[A-Z0-9]{1,15}(?::[A-Z]{2,5})?$/.test(symbol);
}

function validSearchText(text) {
  return /^[\p{L}\p{N}][\p{L}\p{N}\s.&'’:+-]{0,59}$/u.test(text);
}

async function getJson(url) {
  const response = await fetch(url, { headers: { Accept: 'application/json' } });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(body.error || 'Unable to retrieve stock data.');
  }
  return body;
}

async function load({ preserveSelection = true, silent = false } = {}) {
  if (!silent) clearError();
  if (!watchSymbols.length) watchSymbols = DEFAULT_WATCHLIST.slice();

  if (!silent) $('mode').textContent = 'Loading…';

  try {
    const results = await Promise.allSettled(
      watchSymbols.map((symbol) => getJson('/api/stocks?symbols=' + encodeURIComponent(symbol)))
    );

    const validStocks = results
      .filter((result) => result.status === 'fulfilled' && Array.isArray(result.value) && result.value.length)
      .map((result) => result.value[0]);

    if (!validStocks.length) {
      throw new Error('No valid stocks are currently available. Search for Tata Steel, TCS or AAPL.');
    }

    stocks = validStocks;
    watchSymbols = stocks.map((stock) => stock.symbol);
    localStorage.setItem('watchlist', JSON.stringify(watchSymbols));

    if (!selectedSymbol || !stocks.some((stock) => stock.symbol === selectedSymbol) || !preserveSelection) {
      selectedSymbol = stocks[0].symbol;
    }

    render();
    await drawHistory(selectedSymbol, silent);

    const live = stocks.some((s) => s.live);
    $('mode').textContent = live ? 'LIVE API • auto refresh' : 'Demo data • verified symbols';
    $('trackingChip').textContent = live ? 'LIVE' : 'DEMO';

    if (live && !refreshTimer) {
      refreshTimer = window.setInterval(() => load({ preserveSelection: true, silent: true }), 60000);
    }
  } catch (error) {
    $('mode').textContent = 'Unavailable';
    if (!silent) showError(error.message);
  }
}

function render() {
  $('cards').innerHTML = stocks.map((s, index) => `
    <article class="card ${s.symbol === selectedSymbol ? 'selected' : ''}"
             data-symbol="${escapeHtml(s.symbol)}"
             style="animation-delay:${index * 55}ms"
             tabindex="0"
             role="button"
             aria-pressed="${s.symbol === selectedSymbol}">
      <div class="ticker">${escapeHtml(s.symbol)}</div>
      <div class="name">${escapeHtml(s.name)}</div>
      <div class="price">${fmt(s.price, s.currency)}</div>
      <div class="change ${s.change >= 0 ? 'up' : 'down'}">
        ${s.change >= 0 ? '▲' : '▼'} ${Math.abs(s.change).toFixed(2)} (${Math.abs(s.changePercent).toFixed(2)}%)
      </div>
      <div class="card-click-hint">CLICK TO FOCUS</div>
    </article>
  `).join('');

  $('watchlist').innerHTML = stocks.map((s) => `
    <div class="watch ${s.symbol === selectedSymbol ? 'selected' : ''}"
         data-symbol="${escapeHtml(s.symbol)}"
         role="button"
         tabindex="0"
         aria-pressed="${s.symbol === selectedSymbol}">
      <div>
        <strong>${escapeHtml(s.symbol)}</strong>
        <span>${escapeHtml(s.name)}</span>
      </div>
      <div class="watch-right">
        <strong>${fmt(s.price, s.currency)}</strong>
        <span class="${s.change >= 0 ? 'up' : 'down'}">${s.change >= 0 ? '+' : ''}${s.changePercent.toFixed(2)}%</span>
      </div>
    </div>
  `).join('');

  $('chartSelect').innerHTML = stocks.map((s) =>
    `<option value="${escapeHtml(s.symbol)}" ${s.symbol === selectedSymbol ? 'selected' : ''}>${escapeHtml(s.symbol)} · ${escapeHtml(s.name)}</option>`
  ).join('');

  document.querySelectorAll('[data-symbol]').forEach((element) => {
    element.addEventListener('click', () => focusStock(element.dataset.symbol));
    element.addEventListener('keydown', (event) => {
      if (event.key === 'Enter' || event.key === ' ') {
        event.preventDefault();
        focusStock(element.dataset.symbol);
      }
    });
  });

  document.querySelectorAll('.card').forEach(addTilt);
}

async function focusStock(symbol) {
  if (!stocks.some((stock) => stock.symbol === symbol)) return;

  selectedSymbol = symbol;
  render();
  await drawHistory(symbol, false);

  $('chartPanel').classList.remove('focused');
  requestAnimationFrame(() => $('chartPanel').classList.add('focused'));
  window.setTimeout(() => $('chartPanel').classList.remove('focused'), 700);

  if (window.matchMedia('(max-width: 950px)').matches) {
    $('chartPanel').scrollIntoView({ behavior: 'smooth', block: 'center' });
  }
}

function addTilt(card) {
  card.addEventListener('pointermove', (event) => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const rect = card.getBoundingClientRect();
    const x = (event.clientX - rect.left) / rect.width;
    const y = (event.clientY - rect.top) / rect.height;
    const rotateY = (x - 0.5) * 10;
    const rotateX = (0.5 - y) * 8;
    card.style.setProperty('--mx', `${x * 100}%`);
    card.style.setProperty('--my', `${y * 100}%`);
    card.style.transform = `perspective(850px) rotateX(${rotateX}deg) rotateY(${rotateY}deg) translateY(-5px)`;
  });

  card.addEventListener('pointerleave', () => {
    card.style.transform = '';
  });
}

function escapeHtml(value) {
  return String(value).replace(/[&<>'"]/g, (character) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', "'": '&#39;', '"': '&quot;'
  }[character]));
}

function fmt(value, currency) {
  const safeCurrency = currency === 'INR' ? 'INR' : 'USD';
  return new Intl.NumberFormat(safeCurrency === 'INR' ? 'en-IN' : 'en-US', {
    style: 'currency',
    currency: safeCurrency,
    maximumFractionDigits: 2
  }).format(value);
}

async function drawHistory(symbol, silent = false) {
  if (!symbol) return;

  $('selected').textContent = `${symbol} · loading movement`;
  $('chartStatus').classList.add('show');

  try {
    const data = await getJson('/api/history/' + encodeURIComponent(symbol));
    const stock = stocks.find((item) => item.symbol === symbol);
    $('selected').textContent = `${stock?.name || symbol} · ${symbol} · ${data.length} sessions`;

    if (chart) chart.destroy();

    const ctx = $('chart').getContext('2d');
    const gradient = ctx.createLinearGradient(0, 0, 0, 320);
    gradient.addColorStop(0, 'rgba(110,231,183,.20)');
    gradient.addColorStop(1, 'rgba(110,231,183,0)');

    chart = new Chart(ctx, {
      type: 'line',
      data: {
        labels: data.map((point) => point.time),
        datasets: [{
          label: symbol,
          data: data.map((point) => point.price),
          borderColor: '#6ee7b7',
          backgroundColor: gradient,
          fill: true,
          borderWidth: 2.5,
          pointRadius: 0,
          pointHoverRadius: 5,
          pointHoverBackgroundColor: '#6ee7b7',
          tension: .38
        }]
      },
      options: {
        responsive: true,
        animation: { duration: silent ? 350 : 850, easing: 'easeOutQuart' },
        interaction: { intersect: false, mode: 'index' },
        plugins: {
          legend: { display: false },
          tooltip: {
            displayColors: false,
            callbacks: {
              label: (context) => `${fmt(context.parsed.y, stock?.currency || 'INR')}`
            }
          }
        },
        scales: {
          x: { ticks: { color: '#66738c', maxTicksLimit: 6 }, grid: { display: false } },
          y: { ticks: { color: '#66738c' }, grid: { color: 'rgba(148,163,184,.12)' } }
        }
      }
    });
  } catch (error) {
    if (!silent) showError(error.message);
  } finally {
    $('chartStatus').classList.remove('show');
  }
}

async function searchStocks(query) {
  const q = query.trim();

  if (!q) {
    hideSuggestions();
    return;
  }

  if (!validSearchText(q)) {
    hideSuggestions();
    showError('Search accepts company names or stock tickers only. Emojis and random symbols are not valid.');
    return;
  }

  try {
    const results = await getJson('/api/search?q=' + encodeURIComponent(q));
    searchResults = Array.isArray(results) ? results : [];
    renderSuggestions();
  } catch (error) {
    searchResults = [];
    hideSuggestions();
    showError(error.message);
  }
}

function renderSuggestions() {
  const box = $('suggestions');

  if (!searchResults.length) {
    box.innerHTML = '<div class="suggestion-empty">No matching company or ticker found.</div>';
    box.classList.add('show');
    return;
  }

  box.innerHTML = searchResults.map((result, index) => `
    <button class="suggestion ${index === 0 ? 'active' : ''}" type="button"
            data-search-index="${index}" role="option">
      <span>
        <strong>${escapeHtml(result.name)}</strong>
        <span>${escapeHtml(result.exchange || 'Market')} · ${escapeHtml(result.country || '')}</span>
      </span>
      <span class="suggestion-symbol">${escapeHtml(result.symbol)}</span>
    </button>
  `).join('');

  box.classList.add('show');

  box.querySelectorAll('.suggestion').forEach((button) => {
    button.addEventListener('click', () => {
      const result = searchResults[Number(button.dataset.searchIndex)];
      selectSearchResult(result);
    });
  });
}

function selectSearchResult(result) {
  if (!result) return;
  $('symbol').value = result.name;
  $('symbol').dataset.selectedSymbol = result.symbol;
  $('symbol').dataset.selectedName = result.name;
  hideSuggestions();
  clearError();
  $('add').textContent = `Add ${result.symbol}`;
}

function hideSuggestions() {
  $('suggestions').classList.remove('show');
}

async function addStock() {
  clearError();

  const input = $('symbol').value.trim();
  if (!input) {
    showError('Enter a company name or stock ticker first.');
    return;
  }

  if (!validSearchText(input)) {
    showError('That input is not a valid company name or stock ticker.');
    return;
  }

  let symbol = $('symbol').dataset.selectedSymbol || '';
  let name = $('symbol').dataset.selectedName || '';

  try {
    if (!symbol) {
      if (validClientSymbol(input.toUpperCase())) {
        const verified = await getJson('/api/stocks?symbols=' + encodeURIComponent(input.toUpperCase()));
        if (!verified.length) throw new Error(`No stock was found for ${input}.`);
        symbol = verified[0].symbol;
        name = verified[0].name;
      } else {
        const results = await getJson('/api/search?q=' + encodeURIComponent(input));
        if (!results.length) throw new Error(`No company or ticker was found for “${input}”.`);
        symbol = results[0].symbol;
        name = results[0].name;
      }
    }

    if (!validClientSymbol(symbol)) {
      throw new Error(`“${input}” did not resolve to a valid stock ticker.`);
    }

    if (watchSymbols.includes(symbol)) {
      showError(`${symbol} is already in your watchlist.`);
      focusStock(symbol);
      return;
    }

    const verified = await getJson('/api/stocks?symbols=' + encodeURIComponent(symbol));
    if (!verified.length) throw new Error(`No quote was found for ${name || symbol}.`);

    watchSymbols.push(symbol);
    localStorage.setItem('watchlist', JSON.stringify(watchSymbols));
    selectedSymbol = symbol;

    $('symbol').value = '';
    delete $('symbol').dataset.selectedSymbol;
    delete $('symbol').dataset.selectedName;
    $('add').textContent = 'Add selected stock';
    hideSuggestions();

    await load({ preserveSelection: true });
    await focusStock(symbol);
  } catch (error) {
    showError(error.message);
  }
}

function setupCursorEffects() {
  const cursor = $('cursorLight');
  const orb = $('heroOrb');

  window.addEventListener('pointermove', (event) => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;

    cursor.style.left = `${event.clientX - 125}px`;
    cursor.style.top = `${event.clientY - 125}px`;

    if (orb) {
      const rect = orb.getBoundingClientRect();
      const x = (event.clientX - (rect.left + rect.width / 2)) / rect.width;
      const y = (event.clientY - (rect.top + rect.height / 2)) / rect.height;
      if (Math.abs(x) < 1.4 && Math.abs(y) < 1.4) {
        orb.style.transform = `translateY(-4px) rotateX(${(-y * 7).toFixed(2)}deg) rotateY(${(x * 9).toFixed(2)}deg)`;
      }
    }
  });

  window.addEventListener('pointerleave', () => {
    cursor.style.opacity = '0';
  });
  window.addEventListener('pointerenter', () => {
    cursor.style.opacity = '.18';
  });

  const field = $('particleField');
  const fragment = document.createDocumentFragment();
  for (let i = 0; i < 28; i++) {
    const particle = document.createElement('span');
    particle.className = 'particle';
    particle.style.left = `${Math.random() * 100}%`;
    particle.style.animationDuration = `${14 + Math.random() * 18}s`;
    particle.style.animationDelay = `${-Math.random() * 20}s`;
    particle.style.setProperty('--drift', `${-80 + Math.random() * 160}px`);
    fragment.appendChild(particle);
  }
  field.appendChild(fragment);
}

$('add').addEventListener('click', addStock);
$('symbol').addEventListener('input', (event) => {
  delete event.target.dataset.selectedSymbol;
  delete event.target.dataset.selectedName;
  $('add').textContent = 'Add selected stock';

  window.clearTimeout(searchTimer);
  const query = event.target.value.trim();
  searchTimer = window.setTimeout(() => searchStocks(query), 220);
});

$('symbol').addEventListener('keydown', (event) => {
  if (event.key === 'Enter') {
    event.preventDefault();
    addStock();
  }
  if (event.key === 'Escape') hideSuggestions();
});

$('chartSelect').addEventListener('change', (event) => focusStock(event.target.value));
$('refresh').addEventListener('click', () => load({ preserveSelection: true }));

document.addEventListener('click', (event) => {
  if (!$('searchPanel').contains(event.target)) hideSuggestions();
});

setupCursorEffects();
(window.StockPulseReady || Promise.resolve(null)).then((user) => {
  if (user) load();
});

async function sendCopilotMessage() {
  const input = $('chatInput');
  const text = input.value.trim();
  if (!text) return;

  const messages = $('chatMessages');
  const userBubble = document.createElement('div');
  userBubble.className = 'chat-bubble user';
  userBubble.textContent = text;
  messages.appendChild(userBubble);
  input.value = '';
  messages.scrollTop = messages.scrollHeight;

  const thinking = document.createElement('div');
  thinking.className = 'chat-bubble assistant thinking';
  thinking.textContent = 'Analyzing market context…';
  messages.appendChild(thinking);
  messages.scrollTop = messages.scrollHeight;

  try {
    const response = await fetch('/api/chat', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({ message: text, symbol: selectedSymbol })
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.error || 'Copilot is unavailable.');
    thinking.textContent = body.message;
    thinking.classList.remove('thinking');
  } catch (error) {
    thinking.textContent = error.message;
    thinking.classList.add('chat-error');
  }
  messages.scrollTop = messages.scrollHeight;
}

$('chatSend')?.addEventListener('click', sendCopilotMessage);
$('chatInput')?.addEventListener('keydown', (event) => {
  if (event.key === 'Enter') {
    event.preventDefault();
    sendCopilotMessage();
  }
});
$('logout')?.addEventListener('click', async () => {
  await fetch('/api/auth/logout', { method: 'POST' });
  window.location.replace('/login.html');
});
