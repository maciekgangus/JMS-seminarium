// IDs wiadomości widzianych już przez frontend — zapobiega miganiu przy re-renderze
const seenIds = new Set();

const eventsList   = document.getElementById('events-list');
const brokerBadge  = document.getElementById('broker-badge');
const countBadge   = document.getElementById('count-badge');
const sendForm     = document.getElementById('send-form');
const msgInput     = document.getElementById('msg-input');
const sendBtn      = document.getElementById('send-btn');
const sendStatus   = document.getElementById('send-status');

// ── Polling /events co 1000ms ──────────────────────────────────────
function pollEvents() {
  fetch('/events')
    .then(r => r.json())
    .then(messages => {
      const newMsgs = messages.filter(m => !seenIds.has(m.id));

      const appearedAt = Date.now(); // moment gdy polling odebrał wiadomość i wyrenderuje kartę
      newMsgs.forEach(m => {
        seenIds.add(m.id);
        const card = buildCard(m, appearedAt);
        if (eventsList.firstChild?.classList?.contains('empty-state')) {
          eventsList.innerHTML = '';
        }
        eventsList.prepend(card);
        setTimeout(() => card.classList.remove('new'), 800);
      });
    })
    .catch(() => {});
}

function buildCard(m, appearedAt) {
  const card = document.createElement('div');
  card.className = 'msg-card new';

  const timeOpts = {hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false, fractionalSecondDigits: 3};
  const browserSentAt = m.browserSentAt ? new Date(m.browserSentAt).toLocaleTimeString('pl-PL', timeOpts) : '?';
  const receivedAt    = m.receivedAt    ? new Date(m.receivedAt).toLocaleTimeString('pl-PL', timeOpts) : '?';

  // Pełne opóźnienie widoczne dla użytkownika: od kliknięcia do pojawienia się na ekranie
  const totalMs = m.browserSentAt ? Math.round(appearedAt - new Date(m.browserSentAt)) : null;
  // Czas samego JMS (broker transit): od kliknięcia do onMessage()
  const jmsMs   = (m.browserSentAt && m.receivedAt)
    ? Math.round(new Date(m.receivedAt) - new Date(m.browserSentAt))
    : null;

  card.innerHTML = `
    <div class="msg-header">
      <span class="msg-seq">#${escapeHtml(String(m.id))}</span>
      <span class="msg-async-badge">&#9889; async</span>
      ${totalMs !== null ? `<span class="msg-delta">&#916; ${escapeHtml(totalMs >= 1000 ? (totalMs/1000).toFixed(1)+'s' : totalMs+'ms')}</span>` : ''}
    </div>
    <div class="msg-body">${escapeHtml(m.message)}</div>
    <div class="msg-times">
      <span>&#128228; Kliknięto:&nbsp;&nbsp;&nbsp; ${browserSentAt}</span>
      <span>&#128233; JMS transit: ${jmsMs !== null ? jmsMs+' ms' : '?'}</span>
      <span class="highlight">&#128229; Na ekranie:&nbsp; ${new Date(appearedAt).toLocaleTimeString('pl-PL', timeOpts)}</span>
    </div>
  `;
  return card;
}

function escapeHtml(str) {
  return str
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

// ── Polling /status co 3000ms ──────────────────────────────────────
function pollStatus() {
  fetch('/status')
    .then(r => r.json())
    .then(s => {
      const online = s.broker === 'online';
      brokerBadge.textContent = `Broker: ${online ? 'online ✓' : 'offline ✗'}`;
      brokerBadge.className   = `badge ${online ? 'badge-online' : 'badge-offline'}`;
      countBadge.textContent  = `Odebrano: ${s.total}`;
    })
    .catch(() => {
      brokerBadge.textContent = 'Broker: offline ✗';
      brokerBadge.className   = 'badge badge-offline';
    });
}

// ── Wysyłanie wiadomości ───────────────────────────────────────────
sendForm.addEventListener('submit', async (e) => {
  e.preventDefault();
  const text = msgInput.value.trim();
  if (!text) return;

  sendBtn.disabled = true;
  sendStatus.className = 'send-status hidden';

  try {
    const body = new URLSearchParams({ msg: text, browserSentAt: new Date().toISOString() });
    const resp = await fetch('/send', { method: 'POST', body });
    const data = await resp.json();

    if (resp.ok) {
      showStatus('ok', `&#10003; Wiadomość wysłana do kolejki JMS → oczekuje na konsumenta…`);
      msgInput.value = '';
    } else {
      showStatus('error', `&#10007; Błąd: ${escapeHtml(data.error ?? 'Nieznany błąd')}`);
    }
  } catch (err) {
    showStatus('error', `&#10007; Błąd połączenia: ${escapeHtml(err.message)}`);
  } finally {
    sendBtn.disabled = false;
  }
});

function showStatus(type, msg) {
  sendStatus.innerHTML = msg;
  sendStatus.className   = `send-status ${type}`;
  setTimeout(() => { sendStatus.className = 'send-status hidden'; }, 4000);
}

// ── Start ──────────────────────────────────────────────────────────
pollEvents();
pollStatus();
setInterval(pollEvents,  5000);
setInterval(pollStatus,  5000);
