/*
 * Minimal STOMP 1.2 client over a native WebSocket, enough for this demo:
 * CONNECT/STOMP, SEND, SUBSCRIBE, UNSUBSCRIBE, MESSAGE, ERROR, DISCONNECT and
 * heart-beats. No external dependencies, no CDN.
 */
(function (global) {
  'use strict';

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
  }

  StompClient.prototype.connect = function (headers) {
    var self = this;
    this.socket = new WebSocket(this.url, ['v12.stomp']);
    this.socket.onopen = function () {
      var lines = ['CONNECT'];
      var merged = Object.assign({ 'accept-version': '1.2', 'heart-beat': '10000,10000' }, headers || {});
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
      self.connected = false;
      if (self.onClose) self.onClose();
    };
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
      if (sub && sub.handler) sub.handler(headers, payload);
      if (this.onMessage) this.onMessage(headers, payload);
      return;
    }
    if (command === 'ERROR') {
      if (this.onError) this.onError({ code: headers.message || 'STOMP_ERROR', message: body });
    }
  };

  StompClient.prototype.send = function (destination, body, contentType) {
    if (!this.connected) throw new Error('Not connected');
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
    if (this.socket) this.socket.close();
  };

  global.StompClient = StompClient;
})(window);
