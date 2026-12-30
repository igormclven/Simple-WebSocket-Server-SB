/*
 * Minimal STOMP 1.2 client over a native WebSocket, enough for this demo:
 * CONNECT/STOMP, SEND, SUBSCRIBE, UNSUBSCRIBE, MESSAGE, ERROR, DISCONNECT and
 * heart-beats. No external dependencies, no CDN.
 *
 * Subscriptions call handlers as handler(payload, headers).
 */
(function (global) {
  'use strict';

  var HEARTBEAT_INTERVAL_MS = 10000;

  function StompClient(url) {
    this.url = url;
    this.socket = null;
    this.connected = false;
    this.subscriptions = new Map();
    this.nextId = 1;
    this.onMessage = null;
    this.onError = null;
    this.onClose = null;
    this.onConnect = null;
    this.buffer = '';
    this.heartbeatTimer = null;
  }

  StompClient.prototype.connect = function (headers) {
    var self = this;
    this.socket = new WebSocket(this.url, ['v12.stomp']);
    this.socket.onopen = function () {
      var lines = ['CONNECT'];
      var merged = Object.assign({
        'accept-version': '1.2',
        'heart-beat': HEARTBEAT_INTERVAL_MS + ',' + HEARTBEAT_INTERVAL_MS
      }, headers || {});
      Object.keys(merged).forEach(function (key) {
        lines.push(key + ':' + merged[key]);
      });
      lines.push('', '');
      self.socket.send(lines.join('\n') + '\u0000');
    };
    this.socket.onmessage = function (event) {
      self.buffer += typeof event.data === 'string' ? event.data : '';
      self.drain();
    };
    this.socket.onerror = function () {
      if (self.onError) self.onError({ code: 'SOCKET_ERROR', message: 'WebSocket error' });
    };
    this.socket.onclose = function () {
      self.stopHeartbeat();
      self.connected = false;
      if (self.onClose) self.onClose();
    };
  };

  StompClient.prototype.startHeartbeat = function (serverHeader) {
    // CONNECTED heart-beat "sx,sy": sx = server send interval, sy = interval the
    // server expects from the client. Client sends every max(clientSend, sy).
    var parts = String(serverHeader || '0,0').split(',');
    var serverSend = parseInt(parts[0], 10) || 0;
    var serverWant = parseInt(parts[1], 10) || 0;
    var sendEvery = serverWant > 0 ? Math.max(HEARTBEAT_INTERVAL_MS, serverWant) : 0;
    if (sendEvery === 0) return;
    var self = this;
    this.heartbeatTimer = setInterval(function () {
      if (self.connected && self.socket.readyState === WebSocket.OPEN) {
        self.socket.send('\n');
      }
    }, sendEvery);
  };

  StompClient.prototype.stopHeartbeat = function () {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer);
      this.heartbeatTimer = null;
    }
  };

  StompClient.prototype.drain = function () {
    while (true) {
      var end = this.buffer.indexOf('\u0000');
      if (end === -1) return;
      var frame = this.buffer.slice(0, end).replace(/^\n+/, '');
      this.buffer = this.buffer.slice(end + 1);
      if (frame.trim() !== '') this.handleFrame(frame);
    }
  };

  StompClient.prototype.handleFrame = function (raw) {
    var split = raw.indexOf('\n\n');
    var head = split === -1 ? raw : raw.slice(0, split);
    var body = split === -1 ? '' : raw.slice(split + 2);
    var lines = head.split('\n');
    var command = lines.shift();
    var headers = {};
    lines.forEach(function (line) {
      var idx = line.indexOf(':');
      if (idx > 0) headers[line.slice(0, idx)] = line.slice(idx + 1);
    });

    if (command === 'CONNECTED') {
      this.connected = true;
      this.startHeartbeat(headers['heart-beat']);
      if (this.onConnect) this.onConnect(headers);
      return;
    }
    if (command === 'MESSAGE') {
      var sub = this.subscriptions.get(headers.subscription);
      var payload = body;
      try {
        payload = body ? JSON.parse(body) : null;
      } catch (ignored) {
        /* keep raw text */
      }
      if (sub && sub.handler) sub.handler(payload, headers);
      if (this.onMessage) this.onMessage(payload, headers);
      return;
    }
    if (command === 'ERROR') {
      if (this.onError) this.onError({ code: headers.message || 'STOMP_ERROR', message: body });
    }
  };

  StompClient.prototype.send = function (destination, body, contentType) {
    if (!this.connected || this.socket.readyState !== WebSocket.OPEN) {
      throw new Error('Not connected');
    }
    var payload = typeof body === 'string' ? body : JSON.stringify(body);
    var frame = [
      'SEND',
      'destination:' + destination,
      'content-type:' + (contentType || 'application/json'),
      '',
      payload,
      '\u0000'
    ].join('\n');
    this.socket.send(frame);
  };

  StompClient.prototype.subscribe = function (destination, handler) {
    var id = 'sub-' + this.nextId++;
    this.subscriptions.set(id, { destination: destination, handler: handler });
    this.socket.send(['SUBSCRIBE', 'id:' + id, 'destination:' + destination, '', ''].join('\n') + '\u0000');
    return id;
  };

  StompClient.prototype.unsubscribe = function (id) {
    this.subscriptions.delete(id);
    if (this.connected) {
      this.socket.send(['UNSUBSCRIBE', 'id:' + id, '', ''].join('\n') + '\u0000');
    }
  };

  StompClient.prototype.disconnect = function () {
    if (this.socket && this.connected) {
      this.socket.send(['DISCONNECT', '', ''].join('\n') + '\u0000');
    }
    this.stopHeartbeat();
    this.subscriptions.clear();
    this.connected = false;
    if (this.socket) this.socket.close();
  };

  global.StompClient = StompClient;
})(window);
