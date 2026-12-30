(function () {
  'use strict';

  var messagesEl = document.getElementById('messages');
  var form = document.getElementById('message-form');
  var input = document.getElementById('message');
  var errorEl = document.getElementById('error');
  var statusEl = document.getElementById('status');
  var participantsEl = document.getElementById('participants');
  var countEl = document.getElementById('participant-count');
  var userInput = document.getElementById('user');
  var joinForm = document.getElementById('join-form');

  var activeClient = null;
  var seenIds = new Set();

  function setStatus(text, online) {
    statusEl.textContent = text;
    statusEl.className = 'status ' + (online ? 'status-online' : 'status-offline');
  }

  function showError(message) {
    errorEl.textContent = message;
    errorEl.hidden = !message;
  }

  function renderMessage(message) {
    if (!message || typeof message !== 'object') return;
    if (message.id) {
      if (seenIds.has(message.id)) return;
      seenIds.add(message.id);
    }

    var row = document.createElement('article');
    row.className = 'message message-' + (message.type || 'CHAT').toLowerCase();

    var meta = document.createElement('div');
    meta.className = 'message-meta';
    var sender = document.createElement('strong');
    sender.textContent = message.sender || 'unknown';
    meta.appendChild(sender);
    var time = document.createElement('time');
    time.dateTime = message.timestamp || '';
    time.textContent = message.timestamp ? new Date(message.timestamp).toLocaleTimeString() : '';
    meta.appendChild(time);

    var body = document.createElement('p');
    body.textContent = message.content || '';
    row.appendChild(meta);
    row.appendChild(body);
    messagesEl.appendChild(row);
    messagesEl.scrollTop = messagesEl.scrollHeight;
  }

  function renderParticipants(list) {
    participantsEl.textContent = '';
    var names = Array.isArray(list) ? list : [];
    names.forEach(function (name) {
      var li = document.createElement('li');
      li.textContent = name;
      participantsEl.appendChild(li);
    });
    countEl.textContent = String(names.length);
  }

  function connect() {
    if (activeClient) activeClient.disconnect();
    messagesEl.textContent = '';
    seenIds.clear();
    showError('');

    var name = userInput.value.trim();
    var url = (location.protocol === 'https:' ? 'wss://' : 'ws://') + location.host + '/ws' +
      (name ? '?user=' + encodeURIComponent(name) : '');
    setStatus('Connecting…', false);

    var client = new window.StompClient(url);
    activeClient = client;

    client.onConnect = function () {
      if (client !== activeClient) return;
      setStatus('Connected' + (name ? ' as ' + name : ''), true);
      client.subscribe('/topic/public', renderMessage);
      client.subscribe('/topic/presence', renderParticipants);
      client.subscribe('/user/queue/history', function (payload) {
        (Array.isArray(payload) ? payload : []).forEach(renderMessage);
      });
      client.subscribe('/user/queue/errors', function (payload) {
        showError((payload && payload.message) || 'Server error');
      });
      client.send('/app/chat.addUser', {});
      client.send('/app/chat.history', {});
    };
    client.onClose = function () {
      if (client !== activeClient) return;
      setStatus('Disconnected', false);
    };
    client.onError = function (err) {
      if (client !== activeClient) return;
      showError(err.message || err.code || 'Connection error');
    };
    client.connect();
  }

  form.addEventListener('submit', function (event) {
    event.preventDefault();
    var text = input.value.trim();
    if (!text || !activeClient || !activeClient.connected) return;
    showError('');
    activeClient.send('/app/chat.sendMessage', { content: text });
    input.value = '';
    input.focus();
  });

  joinForm.addEventListener('submit', function (event) {
    event.preventDefault();
    connect();
  });

  connect();
})();
