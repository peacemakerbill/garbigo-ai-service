(function () {
  'use strict';

  var $ = function (id) { return document.getElementById(id); };
  var store = window.sessionStorage;

  function remember(key, value) { try { value == null ? store.removeItem(key) : store.setItem(key, value); } catch (e) { /* storage may be blocked */ } }
  function recall(key) { try { return store.getItem(key); } catch (e) { return null; } }

  // Builds an element without ever putting text through innerHTML.
  function h(tag, attrs) {
    var el = document.createElement(tag);
    var rest = Array.prototype.slice.call(arguments, 2);
    Object.keys(attrs || {}).forEach(function (k) {
      if (k === 'class') el.className = attrs[k];
      else if (k.indexOf('on') === 0) el.addEventListener(k.slice(2), attrs[k]);
      else if (attrs[k] !== false && attrs[k] != null) el.setAttribute(k, attrs[k]);
    });
    (function add(list) {
      list.forEach(function (c) {
        if (c == null || c === false) return;
        if (Array.isArray(c)) add(c);
        else el.appendChild(typeof c === 'string' ? document.createTextNode(c) : c);
      });
    })(rest);
    return el;
  }

  var state = {
    token: recall('token'),
    status: null,
    conversationId: null,
    busy: false,
    chats: [],
    calls: [],
    tools: []
  };

  // ---------- small helpers ----------
  function offset() {
    var m = -new Date().getTimezoneOffset();
    var sign = m < 0 ? '-' : '+';
    m = Math.abs(m);
    return sign + String(Math.floor(m / 60)).padStart(2, '0') + ':' + String(m % 60).padStart(2, '0');
  }
  function base(id) { return $(id).value.trim().replace(/\/+$/, ''); }
  function toast(text, bad) {
    var t = h('div', { class: 'toast' + (bad ? ' bad' : '') }, text);
    $('toasts').appendChild(t);
    setTimeout(function () { t.remove(); }, 3800);
  }
  function ago(iso) {
    var d = (Date.now() - new Date(iso).getTime()) / 1000;
    if (!(d >= 0)) return '';
    if (d < 60) return 'just now';
    if (d < 3600) return Math.floor(d / 60) + ' min ago';
    if (d < 86400) return Math.floor(d / 3600) + ' h ago';
    return Math.floor(d / 86400) + ' d ago';
  }
  function scrollDown() { var f = $('feed'); f.scrollTop = f.scrollHeight; }

  // ---------- the request helper, which also fills the Calls panel ----------
  function api(method, url, body, opts) {
    opts = opts || {};
    var headers = { 'Accept': 'application/json' };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (state.token && !opts.anonymous) headers['Authorization'] = 'Bearer ' + state.token;
    if (!opts.anonymous) headers['X-Client-Timezone'] = offset();
    var started = performance.now();
    var entry = { method: method, url: url, status: 0, ms: 0, request: body, response: null };
    state.calls.unshift(entry);
    if (state.calls.length > 60) state.calls.pop();
    return fetch(url, { method: method, headers: headers, body: body === undefined ? undefined : JSON.stringify(body) })
      .then(function (res) {
        entry.status = res.status;
        entry.ms = Math.round(performance.now() - started);
        return res.text().then(function (text) {
          var data = null;
          try { data = text ? JSON.parse(text) : null; } catch (e) { data = text; }
          entry.response = data;
          drawCalls();
          if (!res.ok) {
            var err = new Error((data && data.message) || (typeof data === 'string' && data) || ('The request failed (' + res.status + ').'));
            err.status = res.status;
            throw err;
          }
          return data;
        });
      }, function (e) {
        entry.status = 0;
        entry.ms = Math.round(performance.now() - started);
        entry.response = String(e);
        drawCalls();
        var err = new Error('Could not reach ' + new URL(url, location.href).origin + '. Is it running, and does it allow this page to call it?');
        err.status = 0;
        throw err;
      });
  }

  // ---------- the Calls panel ----------
  function drawCalls() {
    var list = $('callList');
    list.textContent = '';
    $('callEmpty').classList.toggle('hidden', state.calls.length > 0);
    state.calls.forEach(function (c) {
      var pre = h('pre', {}, JSON.stringify({ request: c.request === undefined ? undefined : redact(c.request), response: c.response }, null, 2));
      var li = h('li', { class: 'call' },
        h('button', { type: 'button', onclick: function () { li.classList.toggle('open'); } },
          h('span', { class: 'm' }, c.method),
          h('span', { class: 'u' }, c.url.replace(/^https?:\/\/[^/]+/, '')),
          h('span', { class: 's ' + (c.status >= 200 && c.status < 300 ? 'ok' : 'no') }, c.status ? String(c.status) : 'ERR'),
          h('span', { class: 'muted' }, c.ms + ' ms')),
        pre);
      list.appendChild(li);
    });
  }
  function redact(o) {
    if (o && typeof o === 'object') {
      var out = Array.isArray(o) ? [] : {};
      Object.keys(o).forEach(function (k) { out[k] = /pass|token|secret/i.test(k) ? '***' : o[k]; });
      return out;
    }
    return o;
  }

  // ---------- text with the little formatting the assistant uses ----------
  function inline(parent, text) {
    var re = /(\*\*[^*\n]+\*\*|`[^`\n]+`|https?:\/\/[^\s)\]]+)/g;
    var last = 0, m;
    while ((m = re.exec(text)) !== null) {
      if (m.index > last) parent.appendChild(document.createTextNode(text.slice(last, m.index)));
      var tok = m[0];
      if (tok.indexOf('**') === 0) parent.appendChild(h('strong', {}, tok.slice(2, -2)));
      else if (tok.charAt(0) === '`') parent.appendChild(h('code', {}, tok.slice(1, -1)));
      else parent.appendChild(h('a', { href: tok, target: '_blank', rel: 'noopener noreferrer' }, tok));
      last = m.index + tok.length;
    }
    if (last < text.length) parent.appendChild(document.createTextNode(text.slice(last)));
  }
  function rich(text) {
    var box = h('div', {});
    text.split('\n').forEach(function (line) {
      var bullet = /^\s*[-*•]\s+/.exec(line);
      var number = /^\s*(\d{1,2})[.)]\s+/.exec(line);
      var row = h('div', { class: bullet || number ? 'li' : '' });
      if (bullet) { row.appendChild(document.createTextNode('•  ')); line = line.slice(bullet[0].length); }
      else if (number) { row.appendChild(document.createTextNode(number[1] + '.  ')); line = line.slice(number[0].length); }
      inline(row, line);
      box.appendChild(row);
    });
    return box;
  }

  // ---------- the feed ----------
  function hideWelcome() { $('welcome').classList.add('hidden'); }
  function addUser(text) {
    hideWelcome();
    $('feed').appendChild(h('div', { class: 'msg me' }, h('div', { class: 'body' }, h('div', { class: 'bubble' }, rich(text)))));
    scrollDown();
  }
  function addAssistant(reply) {
    hideWelcome();
    var body = h('div', { class: 'body' });
    if (reply.steps && reply.steps.length) {
      body.appendChild(h('div', { class: 'steps' }, reply.steps.map(function (s) {
        return h('span', { class: 'step' + (s.ok ? '' : ' bad') }, (s.ok ? '✓ ' : '✕ ') + s.label);
      })));
    }
    if (reply.reply && reply.reply.trim()) body.appendChild(h('div', { class: 'bubble' }, rich(reply.reply)));
    if (reply.pending) body.appendChild(confirmCard(reply.pending));
    if (reply.screens && reply.screens.length) {
      body.appendChild(h('div', { class: 'screens' }, reply.screens.map(function (key) {
        return h('button', { class: 'chip', type: 'button', onclick: function () { toast('In the app this opens the ' + key + ' screen.'); } }, 'Open ' + key);
      })));
    }
    $('feed').appendChild(h('div', { class: 'msg' }, h('div', { class: 'avatar' }, '✦'), body));
    scrollDown();
  }
  function addError(text, retry) {
    hideWelcome();
    var body = h('div', { class: 'body' }, h('div', { class: 'bubble err' }, text));
    if (retry) body.appendChild(h('button', { class: 'btn', type: 'button', onclick: function () { send(retry, true); } }, 'Try again'));
    $('feed').appendChild(h('div', { class: 'msg' }, h('div', { class: 'avatar' }, '!'), body));
    scrollDown();
  }
  var thinking = null;
  function showThinking(on) {
    if (on && !thinking) {
      thinking = h('div', { class: 'msg' }, h('div', { class: 'avatar' }, '✦'), h('div', { class: 'bubble dots' }, h('i'), h('i'), h('i')));
      $('feed').appendChild(thinking);
      scrollDown();
    } else if (!on && thinking) { thinking.remove(); thinking = null; }
  }

  // ---------- the confirmation card ----------
  function confirmCard(p) {
    var money = p.risk === 'MONEY';
    var left = h('span', { class: 'muted' });
    var inner = h('div', { class: 'inner' }, h('div', { class: 'sum' }, p.summary));
    if (p.details && p.details.length) {
      var kv = h('div', { class: 'kv' });
      p.details.forEach(function (d) { kv.appendChild(h('span', {}, d.label)); kv.appendChild(h('span', {}, d.value)); });
      inner.appendChild(kv);
    }
    var ack = null;
    if (p.requiresAcknowledgement) {
      ack = h('input', { type: 'checkbox', id: 'ack-' + p.id });
      inner.appendChild(h('label', { class: 'ack' }, ack, 'I checked the amount and who it goes to. Money that has been sent may not come back.'));
    }
    var yes = h('button', { class: 'btn primary', type: 'button' }, money ? 'Confirm payment' : 'Confirm');
    var no = h('button', { class: 'btn', type: 'button' }, 'Not now');
    var actions = h('div', { class: 'actions' }, yes, no);
    inner.appendChild(actions);
    var card = h('div', { class: 'confirm' + (money ? ' money' : '') },
      h('div', { class: 'head' }, h('span', {}, money ? 'Please check this payment' : 'Please check this change'), left), inner);

    function settle(text, cls) {
      actions.remove();
      if (ack) ack.disabled = true;
      clearInterval(timer);
      left.textContent = '';
      inner.appendChild(h('div', { class: 'outcome ' + cls }, text));
    }
    function sync() { yes.disabled = !!ack && !ack.checked; }
    if (ack) { ack.addEventListener('change', sync); sync(); }

    var expires = new Date(p.expiresAt).getTime();
    var timer = setInterval(function () {
      var s = Math.round((expires - Date.now()) / 1000);
      if (s <= 0) { settle('This request lapsed. Ask again if you still want it.', 'quiet'); return; }
      left.textContent = 'Lapses in ' + Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0');
    }, 1000);

    yes.addEventListener('click', function () {
      yes.disabled = no.disabled = true;
      decide(p, true, ack && ack.checked, settle, function () { yes.disabled = no.disabled = false; sync(); });
    });
    no.addEventListener('click', function () {
      yes.disabled = no.disabled = true;
      decide(p, false, false, settle, function () { yes.disabled = no.disabled = false; sync(); });
    });
    return card;
  }
  function decide(p, approve, acknowledged, settle, reopen) {
    state.busy = true; showThinking(true); lock();
    var path = '/ai/actions/' + encodeURIComponent(p.id) + (approve ? '/confirm' : '/cancel');
    api('POST', base('aiUrl') + path, approve ? { acknowledged: !!acknowledged } : undefined)
      .then(function (r) {
        var ok = r.action && r.action.ok;
        settle(approve ? (ok ? 'Done' : 'This did not go through') : 'Cancelled, nothing was changed', approve ? (ok ? 'done' : 'failed') : 'quiet');
        showThinking(false);
        addAssistant(r);
        if (r.conversationId) state.conversationId = r.conversationId;
        loadChats();
      })
      .catch(function (e) {
        showThinking(false);
        if (e.status === 410 || e.status === 404 || e.status === 409) settle(e.message, 'quiet');
        else { reopen(); toast(e.message, true); }
      })
      .then(function () { state.busy = false; lock(); });
  }

  // ---------- sending ----------
  function lock() {
    var off = !state.status || !state.status.ready || state.busy;
    $('box').disabled = !state.status || !state.status.ready;
    $('send').disabled = off;
  }
  function send(text, again) {
    text = (text || '').trim();
    if (!text || state.busy || !state.status || !state.status.ready) return;
    if (!again) addUser(text);
    state.busy = true; showThinking(true); lock();
    api('POST', base('aiUrl') + '/ai/chat', { conversationId: state.conversationId, message: text })
      .then(function (r) {
        showThinking(false);
        state.conversationId = r.conversationId || state.conversationId;
        $('chatTitle').textContent = r.title || 'Chat';
        addAssistant(r);
        loadChats();
      })
      .catch(function (e) { showThinking(false); addError(e.message, text); })
      .then(function () { state.busy = false; lock(); $('box').focus(); });
  }

  // ---------- connection ----------
  function setSignedIn(on) {
    $('loginForm').classList.toggle('hidden', on || currentMode() !== 'login');
    $('tokenForm').classList.toggle('hidden', on || currentMode() !== 'token');
    document.querySelectorAll('#connectCard .tabs').forEach(function (t) { t.classList.toggle('hidden', on); });
    $('signOut').classList.toggle('hidden', !on);
  }
  function currentMode() {
    var on = document.querySelector('#connectCard .tab.on');
    return on ? on.getAttribute('data-mode') : 'login';
  }
  function connect(token) {
    state.token = token; remember('token', token);
    $('connectMsg').textContent = 'Connecting';
    return api('GET', base('aiUrl') + '/ai/status').then(function (s) {
      state.status = s;
      $('connectMsg').textContent = s.ready ? '' : (s.notice || 'The assistant is not ready.');
      var who = $('who'); who.textContent = (s.name || 'You') + ' · ' + s.role + ' · ' + s.toolCount + ' abilities'; who.classList.remove('hidden');
      $('hello').textContent = s.name ? 'How can I help, ' + String(s.name).split(' ')[0] + '?' : 'How can I help?';
      $('chatSub').textContent = 'Signed in as ' + s.role;
      $('adminTab').classList.toggle('hidden', s.role !== 'ADMIN');
      var chips = $('chips'); chips.textContent = '';
      (s.suggestions || []).forEach(function (t) { chips.appendChild(h('button', { class: 'chip', type: 'button', onclick: function () { send(t); } }, t)); });
      setSignedIn(true); lock();
      loadChats(); loadTools();
      if (s.ready) $('box').focus();
    }).catch(function (e) {
      state.token = null; remember('token', null);
      $('connectMsg').textContent = e.message;
      setSignedIn(false);
    });
  }
  function signOut() {
    state.token = null; state.status = null; state.conversationId = null; remember('token', null);
    $('who').classList.add('hidden'); $('adminTab').classList.add('hidden');
    $('chatList').textContent = ''; $('chatEmpty').classList.remove('hidden');
    $('toolList').textContent = ''; $('toolEmpty').classList.remove('hidden');
    resetFeed(); setSignedIn(false); lock();
    $('connectMsg').textContent = '';
  }
  function resetFeed() {
    var feed = $('feed'); var w = $('welcome');
    while (feed.firstChild) feed.removeChild(feed.firstChild);
    w.classList.remove('hidden'); feed.appendChild(w);
    $('chatTitle').textContent = 'New chat';
    state.conversationId = null;
  }

  // ---------- chats ----------
  function loadChats() {
    if (!state.token) return;
    api('GET', base('aiUrl') + '/ai/conversations').then(function (list) {
      state.chats = list;
      var ul = $('chatList'); ul.textContent = '';
      $('chatEmpty').textContent = 'No chats yet.';
      $('chatEmpty').classList.toggle('hidden', list.length > 0);
      list.forEach(function (c) {
        ul.appendChild(h('li', { class: c.id === state.conversationId ? 'on' : '', onclick: function () { openChat(c.id); } },
          h('span', { class: 't' }, c.title), h('span', { class: 'when' }, ago(c.updatedAt)),
          h('button', { type: 'button', title: 'Delete this chat', onclick: function (ev) { ev.stopPropagation(); removeChat(c.id); } }, '×')));
      });
    }).catch(function () { /* the Calls panel already shows why */ });
  }
  function openChat(id) {
    api('GET', base('aiUrl') + '/ai/conversations/' + encodeURIComponent(id)).then(function (c) {
      resetFeed(); hideWelcome();
      state.conversationId = c.id; $('chatTitle').textContent = c.title;
      (c.messages || []).forEach(function (m) { if (m.role === 'user') addUser(m.text); else addAssistant({ reply: m.text }); });
      if (c.pending) addAssistant({ reply: 'This is still waiting for you.', pending: c.pending });
      loadChats(); scrollDown();
    }).catch(function (e) { toast(e.message, true); });
  }
  function removeChat(id) {
    api('DELETE', base('aiUrl') + '/ai/conversations/' + encodeURIComponent(id)).then(function () {
      if (id === state.conversationId) resetFeed();
      loadChats();
    }).catch(function (e) { toast(e.message, true); });
  }

  // ---------- abilities ----------
  var groups = [
    { risk: 'READ', title: 'Looks things up' },
    { risk: 'SAFE_WRITE', title: 'Does at once' },
    { risk: 'WRITE', title: 'Asks you first' },
    { risk: 'MONEY', title: 'Asks first, with a tick' }
  ];
  function loadTools() {
    api('GET', base('aiUrl') + '/ai/tools').then(function (list) { state.tools = list; drawTools(); }).catch(function () { });
  }
  function drawTools() {
    var q = $('toolFilter').value.trim().toLowerCase();
    var box = $('toolList'); box.textContent = '';
    $('toolEmpty').classList.toggle('hidden', state.tools.length > 0);
    groups.forEach(function (g) {
      var items = state.tools.filter(function (t) {
        return t.risk === g.risk && (!q || t.name.indexOf(q) >= 0 || t.description.toLowerCase().indexOf(q) >= 0);
      });
      if (!items.length) return;
      var wrap = h('div', { class: 'tool-group' + (g.risk === 'MONEY' ? ' money' : '') },
        h('h3', {}, g.title, h('span', { class: 'tag' }, String(items.length))));
      items.forEach(function (t) { wrap.appendChild(h('div', { class: 'tool' }, h('b', {}, t.name), h('span', {}, t.description))); });
      box.appendChild(wrap);
    });
  }

  // ---------- audit (administrators) ----------
  function loadAudit() {
    api('GET', base('aiUrl') + '/ai/admin/summary').then(function (s) {
      var box = $('auditSummary'); box.textContent = '';
      Object.keys(s.recentEventCounts || {}).forEach(function (k) {
        box.appendChild(h('div', {}, h('b', {}, String(s.recentEventCounts[k])), h('span', {}, k.toLowerCase().replace(/_/g, ' '))));
      });
    }).catch(function (e) { toast(e.message, true); });
    api('GET', base('aiUrl') + '/ai/admin/audit?limit=40').then(function (rows) {
      var ul = $('auditList'); ul.textContent = '';
      rows.forEach(function (r) {
        var li = h('li', { class: 'call' },
          h('button', { type: 'button', onclick: function () { li.classList.toggle('open'); } },
            h('span', { class: 'm' }, r.event), h('span', { class: 'u' }, (r.tool || '') + ' ' + (r.role || '')), h('span', { class: 'muted' }, ago(r.at))),
          h('pre', {}, JSON.stringify(r, null, 2)));
        ul.appendChild(li);
      });
    }).catch(function () { });
  }

  // ---------- wiring ----------
  function wire() {
    $('aiUrl').value = recall('aiUrl') || location.origin;
    $('authUrl').value = recall('authUrl') || 'http://localhost:8080';
    $('aiUrl').addEventListener('change', function () { remember('aiUrl', $('aiUrl').value.trim()); });
    $('authUrl').addEventListener('change', function () { remember('authUrl', $('authUrl').value.trim()); });

    document.querySelectorAll('#connectCard .tab').forEach(function (t) {
      t.addEventListener('click', function () {
        document.querySelectorAll('#connectCard .tab').forEach(function (o) { o.classList.remove('on'); });
        t.classList.add('on'); setSignedIn(false);
      });
    });
    $('loginForm').addEventListener('submit', function (ev) {
      ev.preventDefault();
      var email = $('email').value.trim(), password = $('password').value;
      if (!email || !password) { $('connectMsg').textContent = 'Enter your email and password.'; return; }
      $('loginBtn').disabled = true; $('connectMsg').textContent = 'Signing in';
      api('POST', base('authUrl') + '/auth/signin', { email: email, password: password }, { anonymous: true })
        .then(function (r) { $('password').value = ''; return connect(r.token); })
        .catch(function (e) { $('connectMsg').textContent = e.message + (e.status === 0 ? ' You can also paste a token on the other tab.' : ''); })
        .then(function () { $('loginBtn').disabled = false; });
    });
    $('tokenForm').addEventListener('submit', function (ev) {
      ev.preventDefault();
      var t = $('tokenInput').value.trim().replace(/^Bearer\s+/i, '');
      if (t) connect(t);
    });
    $('signOut').addEventListener('click', signOut);

    $('composer').addEventListener('submit', function (ev) {
      ev.preventDefault();
      var v = $('box').value; $('box').value = ''; autosize(); send(v);
    });
    $('box').addEventListener('keydown', function (ev) {
      if (ev.key === 'Enter' && !ev.shiftKey && !ev.isComposing) { ev.preventDefault(); $('composer').requestSubmit(); }
    });
    $('box').addEventListener('input', autosize);
    $('newChat').addEventListener('click', function () { resetFeed(); loadChats(); });
    $('clearAll').addEventListener('click', function () {
      if (!state.token || !state.chats.length) return;
      if (!confirm('Delete every saved chat?')) return;
      api('DELETE', base('aiUrl') + '/ai/conversations').then(function () { resetFeed(); loadChats(); }).catch(function (e) { toast(e.message, true); });
    });

    document.querySelectorAll('#right .tab').forEach(function (t) {
      t.addEventListener('click', function () {
        document.querySelectorAll('#right .tab').forEach(function (o) { o.classList.remove('on'); });
        document.querySelectorAll('#right .pane').forEach(function (o) { o.classList.remove('on'); });
        t.classList.add('on'); $(t.getAttribute('data-pane')).classList.add('on');
        if (t.getAttribute('data-pane') === 'admin') loadAudit();
      });
    });
    $('clearCalls').addEventListener('click', function () { state.calls = []; drawCalls(); });
    $('toolFilter').addEventListener('input', drawTools);
    $('loadAudit').addEventListener('click', loadAudit);

    $('themeBtn').addEventListener('click', function () {
      var dark = document.documentElement.getAttribute('data-theme') === 'dark';
      document.documentElement.setAttribute('data-theme', dark ? 'light' : 'dark'); remember('theme', dark ? 'light' : 'dark');
    });
    $('panelBtn').addEventListener('click', function () { document.body.classList.toggle('panel'); });

    var saved = recall('theme');
    var dark = saved ? saved === 'dark' : window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches;
    document.documentElement.setAttribute('data-theme', dark ? 'dark' : 'light');
    drawCalls(); lock();
    if (state.token) connect(state.token);
  }
  function autosize() { var b = $('box'); b.style.height = 'auto'; b.style.height = Math.min(b.scrollHeight, 140) + 'px'; }

  wire();
})();
