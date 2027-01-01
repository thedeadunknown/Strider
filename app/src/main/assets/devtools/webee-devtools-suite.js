(function () {
  if (window.__webeeSuiteRegistered) return;

  // Shared helper utilities
  function esc(s) {
    return String(s == null ? '' : s)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }
  function fmtBytes(n) {
    if (!n || n <= 0) return '0 B';
    if (n < 1024) return n + ' B';
    if (n < 1048576) return (n / 1024).toFixed(1) + ' KB';
    return (n / 1048576).toFixed(2) + ' MB';
  }
  function fmtMs(n) {
    if (n == null || isNaN(n) || n < 0) return '-';
    if (n < 1000) return Math.round(n) + ' ms';
    return (n / 1000).toFixed(2) + ' s';
  }
  function shortUrl(url) {
    try {
      var u = new URL(url, location.href);
      var parts = (u.pathname || '/').split('/').filter(Boolean);
      var tail = parts.length ? parts[parts.length - 1] : u.hostname;
      return tail.length > 48 ? tail.slice(0, 45) + '…' : tail;
    } catch (e) {
      return String(url || '').slice(0, 48);
    }
  }
  function copyStr(txt, toastFn) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(txt).then(function () { if (toastFn) toastFn('Copied'); })
        .catch(function () { fallbackCopy(txt, toastFn); });
    } else fallbackCopy(txt, toastFn);
  }
  function fallbackCopy(txt, toastFn) {
    try {
      var ta = document.createElement('textarea');
      ta.value = txt;
      ta.style.cssText = 'position:fixed;left:-9999px;opacity:0;';
      document.body.appendChild(ta);
      ta.select();
      document.execCommand('copy');
      document.body.removeChild(ta);
      if (toastFn) toastFn('Copied');
    } catch (e) {
      if (toastFn) toastFn('Copy failed');
    }
  }
  function bridge() { return window.__webeeDevTools || null; }

  // Async probe bridge callback map (shared with Kotlin DevToolsEngine.probeResourceJson)
  var probeCbs = {};
  var probeSeq = 0;
  window.__webeeOnProbeResult = function (reqId, payloadStr) {
    var cb = probeCbs[reqId];
    if (!cb) return;
    delete probeCbs[reqId];
    try { cb(typeof payloadStr === 'string' ? JSON.parse(payloadStr) : payloadStr); }
    catch (e) { cb({ ok: false, error: 'Bad response' }); }
  };
  function probeResource(url, includeBody, cb) {
    var b = bridge();
    if (b && typeof b.probeResource === 'function') {
      var id = 'wp_' + (++probeSeq) + '_' + Date.now();
      probeCbs[id] = cb;
      try {
        b.probeResource(url, !!includeBody, id);
        setTimeout(function () {
          if (probeCbs[id]) { delete probeCbs[id]; cb({ ok: false, error: 'Timed out' }); }
        }, 14000);
        return;
      } catch (e) { delete probeCbs[id]; }
    }
    fetch(url, { credentials: 'include' })
      .then(function (r) {
        var hdr = {};
        r.headers.forEach(function (v, k) { hdr[k] = v; });
        if (!includeBody) { cb({ ok: true, status: r.status, headers: hdr, body: '', contentType: hdr['content-type'] || '' }); return; }
        return r.text().then(function (t) {
          cb({ ok: true, status: r.status, headers: hdr, body: t.slice(0, 262144), contentType: hdr['content-type'] || '' });
        });
      })
      .catch(function (e) { cb({ ok: false, error: String(e && e.message || e) }); });
  }

  // Hook WebSocket & EventSource once when DevTools suite loads
  var wsEvents = [];
  if (!window.__webeeWsHooked) {
    window.__webeeWsHooked = true;
    try {
      var OrigWS = window.WebSocket;
      if (OrigWS) {
        window.WebSocket = function (url, protocols) {
          var ws = protocols !== undefined ? new OrigWS(url, protocols) : new OrigWS(url);
          var entry = { id: 'ws_' + Date.now() + '_' + wsEvents.length, url: String(url), kind: 'ws', state: 'connecting', ts: Date.now(), frames: [] };
          if (wsEvents.length > 60) wsEvents.shift();
          wsEvents.push(entry);
          ws.addEventListener('open', function () { entry.state = 'open'; });
          ws.addEventListener('close', function (ev) { entry.state = 'closed (' + ev.code + ')'; });
          ws.addEventListener('error', function () { entry.state = 'error'; });
          ws.addEventListener('message', function (ev) {
            if (entry.frames.length > 80) entry.frames.shift();
            entry.frames.push({ dir: 'in', ts: Date.now(), data: typeof ev.data === 'string' ? ev.data.slice(0, 600) : '[binary]' });
          });
          var origSend = ws.send.bind(ws);
          ws.send = function (data) {
            if (entry.frames.length > 80) entry.frames.shift();
            entry.frames.push({ dir: 'out', ts: Date.now(), data: typeof data === 'string' ? data.slice(0, 600) : '[binary]' });
            return origSend(data);
          };
          return ws;
        };
        window.WebSocket.prototype = OrigWS.prototype;
        window.WebSocket.CONNECTING = OrigWS.CONNECTING;
        window.WebSocket.OPEN = OrigWS.OPEN;
        window.WebSocket.CLOSING = OrigWS.CLOSING;
        window.WebSocket.CLOSED = OrigWS.CLOSED;
      }
      var OrigES = window.EventSource;
      if (OrigES) {
        window.EventSource = function (url, cfg) {
          var es = cfg !== undefined ? new OrigES(url, cfg) : new OrigES(url);
          var entry = { id: 'sse_' + Date.now() + '_' + wsEvents.length, url: String(url), kind: 'sse', state: 'open', ts: Date.now(), frames: [] };
          if (wsEvents.length > 60) wsEvents.shift();
          wsEvents.push(entry);
          es.addEventListener('message', function (ev) {
            if (entry.frames.length > 80) entry.frames.shift();
            entry.frames.push({ dir: 'in', ts: Date.now(), data: String(ev.data || '').slice(0, 600) });
          });
          es.addEventListener('error', function () { entry.state = 'error/retry'; });
          return es;
        };
        window.EventSource.prototype = OrigES.prototype;
      }
    } catch (e) {}
  }

  // Live Core Web Vitals observer (lightweight, only active when DevTools suite is injected)
  var vitals = { lcp: null, cls: 0, fcp: null, longTasks: 0, maxLongTask: 0 };
  if (!window.__webeePerfHooked && window.PerformanceObserver) {
    window.__webeePerfHooked = true;
    try {
      new PerformanceObserver(function (list) {
        var e = list.getEntries();
        if (e.length) vitals.lcp = e[e.length - 1].startTime;
      }).observe({ type: 'largest-contentful-paint', buffered: true });
    } catch (e) {}
    try {
      new PerformanceObserver(function (list) {
        list.getEntries().forEach(function (e) { if (!e.hadRecentInput) vitals.cls += e.value; });
      }).observe({ type: 'layout-shift', buffered: true });
    } catch (e) {}
    try {
      new PerformanceObserver(function (list) {
        list.getEntries().forEach(function (e) { if (e.name === 'first-contentful-paint') vitals.fcp = e.startTime; });
      }).observe({ type: 'paint', buffered: true });
    } catch (e) {}
    try {
      new PerformanceObserver(function (list) {
        list.getEntries().forEach(function (e) {
          vitals.longTasks++;
          if (e.duration > vitals.maxLongTask) vitals.maxLongTask = e.duration;
        });
      }).observe({ type: 'longtask', buffered: true });
    } catch (e) {}
  }

  // Shared CSS for all Webee DevTools suite tabs
  var BASE_CSS = [
    '.wd-root{position:absolute;inset:0;display:flex;flex-direction:column;background:var(--background);color:var(--foreground);font-size:12px;overflow:hidden;font-family:system-ui,-apple-system,sans-serif;}',
    '.wd-bar{display:flex;align-items:center;gap:5px;padding:5px 7px;background:var(--darker-background);border-bottom:1px solid var(--border);flex-shrink:0;overflow-x:auto;}',
    '.wd-bar::-webkit-scrollbar{display:none;}',
    '.wd-wrap-bar{flex-wrap:wrap;}',
    '.wd-input,.wd-select{height:27px;padding:0 7px;border:1px solid var(--border);border-radius:6px;background:var(--background);color:var(--foreground);font-size:11px;outline:none;}',
    '.wd-input{flex:1;min-width:90px;}',
    '.wd-input:focus,.wd-select:focus{border-color:var(--accent);}',
    '.wd-btn{height:27px;padding:0 8px;border:1px solid var(--border);border-radius:6px;background:var(--background);color:var(--foreground);font-size:11px;cursor:pointer;white-space:nowrap;flex-shrink:0;}',
    '.wd-btn:active{background:var(--contrast);}',
    '.wd-btn.on,.wd-btn-pri{background:var(--accent);color:#fff;border-color:var(--accent);}',
    '.wd-btn-dng{color:#ef4444;border-color:rgba(239,68,68,.4);}',
    '.wd-pill{height:23px;padding:0 8px;border-radius:12px;border:1px solid var(--border);background:var(--background);color:var(--foreground);font-size:10px;cursor:pointer;white-space:nowrap;flex-shrink:0;}',
    '.wd-pill.on{background:var(--accent);color:#fff;border-color:var(--accent);}',
    '.wd-scroll{flex:1;overflow:auto;-webkit-overflow-scrolling:touch;}',
    '.wd-row{display:flex;align-items:center;gap:7px;padding:7px 9px;border-bottom:1px solid var(--border);cursor:pointer;}',
    '.wd-row:active{background:var(--contrast);}',
    '.wd-card{margin:8px;border:1px solid var(--border);border-radius:8px;background:var(--darker-background);overflow:hidden;}',
    '.wd-card-h{padding:7px 10px;font-size:11px;font-weight:700;border-bottom:1px solid var(--border);display:flex;justify-content:space-between;align-items:center;gap:6px;}',
    '.wd-card-b{padding:8px 10px;}',
    '.wd-kv{display:flex;gap:8px;padding:4px 0;border-bottom:1px solid var(--border);font-size:11px;align-items:flex-start;}',
    '.wd-kv:last-child{border-bottom:none;}',
    '.wd-k{width:110px;flex-shrink:0;opacity:.68;word-break:break-word;}',
    '.wd-v{flex:1;min-width:0;word-break:break-all;font-family:ui-monospace,SFMono-Regular,monospace;font-size:11px;}',
    '.wd-mono{font-family:ui-monospace,SFMono-Regular,monospace;}',
    '.wd-tag{font-size:9px;font-weight:700;padding:2px 4px;border-radius:4px;text-transform:uppercase;flex-shrink:0;font-family:ui-monospace,monospace;}',
    '.wd-tag-ok{background:rgba(16,185,129,.18);color:#10b981;}',
    '.wd-tag-warn{background:rgba(245,158,11,.18);color:#f59e0b;}',
    '.wd-tag-err{background:rgba(239,68,68,.18);color:#ef4444;}',
    '.wd-tag-info{background:rgba(59,130,246,.18);color:var(--link-color,#4f9cf9);}',
    '.wd-tag-pur{background:rgba(168,85,247,.18);color:#a855f7;}',
    '.wd-empty{padding:22px 14px;text-align:center;opacity:.65;font-size:12px;}',
    '.wd-sub-panel{position:absolute;inset:0;display:none;flex-direction:column;background:var(--background);z-index:3;}',
    '.wd-sub-panel.open{display:flex;}',
    '.wd-grid-2{display:grid;grid-template-columns:1fr 1fr;gap:6px;}',
    '.wd-grid-3{display:grid;grid-template-columns:repeat(3,1fr);gap:6px;}',
    '.wd-metric{padding:8px;border:1px solid var(--border);border-radius:7px;background:var(--background);text-align:center;}',
    '.wd-mval{font-size:16px;font-weight:700;font-family:ui-monospace,monospace;}',
    '.wd-mlbl{font-size:10px;opacity:.65;margin-top:2px;}',
    '.wd-wf{position:relative;height:6px;border-radius:3px;background:var(--contrast);margin-top:4px;overflow:hidden;}',
    '.wd-wf-bar{position:absolute;top:0;bottom:0;border-radius:3px;background:var(--accent);min-width:2px;}',
    '.wd-wf-wait{background:#f59e0b;}',
    '.wd-pre{margin:0;padding:8px;font-size:11px;font-family:ui-monospace,monospace;white-space:pre-wrap;word-break:break-word;background:var(--background);border-radius:6px;border:1px solid var(--border);max-height:280px;overflow:auto;}',
    '.wd-toast{position:absolute;bottom:12px;left:50%;transform:translateX(-50%);padding:5px 12px;border-radius:14px;background:var(--accent);color:#fff;font-size:11px;pointer-events:none;opacity:0;transition:opacity .16s;z-index:20;}',
    '.wd-toast.show{opacity:1;}',
    '.wd-struck{text-decoration:line-through;opacity:.5;}',
    '.wd-box{border:1px dashed var(--border);padding:8px;text-align:center;font-size:10px;font-family:ui-monospace,monospace;border-radius:4px;}',
    '.wd-score{width:46px;height:46px;border-radius:50%;display:flex;align-items:center;justify-content:center;font-size:14px;font-weight:800;border:3px solid #10b981;margin:0 auto;}',
    '.wd-score.warn{border-color:#f59e0b;color:#f59e0b;}',
    '.wd-score.err{border-color:#ef4444;color:#ef4444;}',
    '.wd-score.ok{border-color:#10b981;color:#10b981;}'
  ].join('\n');

  function makeToast(root) {
    var el = document.createElement('div');
    el.className = 'wd-toast';
    root.appendChild(el);
    var t = null;
    return function (msg) {
      el.textContent = msg;
      el.classList.add('show');
      clearTimeout(t);
      t = setTimeout(function () { el.classList.remove('show'); }, 1400);
    };
  }

  // =========================================================================
  // 1) NETWORK+ : Native full-resource waterfall + WS/SSE + Blocking + Throttle
  // =========================================================================
  var netTool = {
    name: 'net+',
    init: function ($el) {
      this._$el = $el;
      this._filter = 'all';
      this._timer = null;
      this._showBlocks = false;
      var root = $el.get(0);
      root.innerHTML =
        '<style>' + BASE_CSS + '</style>' +
        '<div class="wd-root">' +
        '  <div class="wd-bar">' +
        '    <input class="wd-input wn-q" type="search" placeholder="Filter URL..." />' +
        '    <select class="wd-select wn-thr" title="Network throttle">' +
        '      <option value="online">Online</option>' +
        '      <option value="fast3g">Fast 3G</option>' +
        '      <option value="slow3g">Slow 3G</option>' +
        '      <option value="offline">Offline</option>' +
        '    </select>' +
        '    <button class="wd-btn wn-blk-toggle">Block</button>' +
        '    <button class="wd-btn wn-clear">Clear</button>' +
        '  </div>' +
        '  <div class="wd-bar wn-pills">' +
        '    <button class="wd-pill on" data-t="all">All</button>' +
        '    <button class="wd-pill" data-t="document">Doc</button>' +
        '    <button class="wd-pill" data-t="script">JS</button>' +
        '    <button class="wd-pill" data-t="stylesheet">CSS</button>' +
        '    <button class="wd-pill" data-t="image">Img</button>' +
        '    <button class="wd-pill" data-t="font">Font</button>' +
        '    <button class="wd-pill" data-t="media">Media</button>' +
        '    <button class="wd-pill" data-t="xhr">XHR</button>' +
        '    <button class="wd-pill" data-t="ws">WS/SSE</button>' +
        '    <button class="wd-pill" data-t="blocked">Blocked</button>' +
        '  </div>' +
        '  <div class="wn-blk-box" style="display:none;padding:6px 8px;border-bottom:1px solid var(--border);background:var(--darker-background);">' +
        '    <div style="display:flex;gap:5px;margin-bottom:5px;">' +
        '      <input class="wd-input wn-blk-in" placeholder="Block pattern (e.g. analytics or *.doubleclick.net)" />' +
        '      <button class="wd-btn wd-btn-pri wn-blk-add">Add</button>' +
        '    </div>' +
        '    <div class="wn-blk-list" style="display:flex;flex-wrap:wrap;gap:4px;"></div>' +
        '  </div>' +
        '  <div class="wd-scroll wn-list"></div>' +
        '  <div class="wd-sub-panel wn-detail">' +
        '    <div class="wd-bar"><button class="wd-btn wn-back">&larr;</button><div style="flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-weight:600;" class="wn-dtitle"></div><button class="wd-btn wn-copy-url">URL</button></div>' +
        '    <div class="wd-scroll wn-dbody"></div>' +
        '  </div>' +
        '</div>';
      var self = this;
      this._r = root.querySelector('.wd-root');
      this._toast = makeToast(this._r);
      this._qEl = root.querySelector('.wn-q');
      this._thrEl = root.querySelector('.wn-thr');
      this._blkBox = root.querySelector('.wn-blk-box');
      this._blkIn = root.querySelector('.wn-blk-in');
      this._blkList = root.querySelector('.wn-blk-list');
      this._listEl = root.querySelector('.wn-list');
      this._detEl = root.querySelector('.wn-detail');
      this._dTitle = root.querySelector('.wn-dtitle');
      this._dBody = root.querySelector('.wn-dbody');

      this._qEl.addEventListener('input', function () { self._render(); });
      this._thrEl.addEventListener('change', function () {
        var b = bridge();
        if (b && b.setThrottle) b.setThrottle(self._thrEl.value);
        self._toast('Throttle: ' + self._thrEl.options[self._thrEl.selectedIndex].text);
      });
      root.querySelector('.wn-blk-toggle').addEventListener('click', function () {
        self._showBlocks = !self._showBlocks;
        self._blkBox.style.display = self._showBlocks ? 'block' : 'none';
        self._render();
      });
      root.querySelector('.wn-blk-add').addEventListener('click', function () {
        var pat = (self._blkIn.value || '').trim();
        if (!pat) return;
        var b = bridge();
        if (b && b.addBlockPattern) b.addBlockPattern(pat);
        self._blkIn.value = '';
        self._toast('Blocking: ' + pat);
        self._render();
      });
      root.querySelector('.wn-clear').addEventListener('click', function () {
        var b = bridge();
        if (b && b.clearNetworkLog) b.clearNetworkLog();
        wsEvents.length = 0;
        self._toast('Cleared');
        self._render();
      });
      root.querySelector('.wn-back').addEventListener('click', function () {
        self._detEl.classList.remove('open');
      });
      root.querySelector('.wn-copy-url').addEventListener('click', function () {
        if (self._activeUrl) copyStr(self._activeUrl, self._toast);
      });
      root.querySelectorAll('.wn-pills .wd-pill').forEach(function (p) {
        p.addEventListener('click', function () {
          root.querySelectorAll('.wn-pills .wd-pill').forEach(function (x) { x.classList.remove('on'); });
          p.classList.add('on');
          self._filter = p.getAttribute('data-t');
          self._render();
        });
      });
    },
    show: function () {
      this._$el.show();
      this._render();
      var self = this;
      clearInterval(this._timer);
      this._timer = setInterval(function () {
        if (!self._detEl.classList.contains('open')) self._render();
      }, 1500);
      return this;
    },
    hide: function () {
      clearInterval(this._timer);
      this._$el.hide();
      return this;
    },
    destroy: function () { clearInterval(this._timer); this._$el.remove(); },
    _getData: function () {
      var native = { throttle: 'online', blocks: [], requests: [] };
      var b = bridge();
      if (b && b.getNetworkState) {
        try { native = JSON.parse(b.getNetworkState()); } catch (e) {}
      }
      var perfMap = {};
      var maxEnd = 100;
      if (window.performance && performance.getEntriesByType) {
        var entries = performance.getEntriesByType('resource') || [];
        entries.forEach(function (e) {
          perfMap[e.name] = e;
          if (e.responseEnd > maxEnd) maxEnd = e.responseEnd;
        });
      }
      return { native: native, perfMap: perfMap, maxEnd: maxEnd };
    },
    _render: function () {
      var self = this;
      var data = this._getData();
      var n = data.native;
      if (document.activeElement !== this._thrEl && this._thrEl.value !== n.throttle) {
        this._thrEl.value = n.throttle || 'online';
      }
      // Block patterns chips
      this._blkList.innerHTML = (n.blocks || []).map(function (pat) {
        return '<span class="wd-pill on" data-rm="' + esc(pat) + '">' + esc(pat) + ' &times;</span>';
      }).join('') || '<span style="font-size:10px;opacity:.6;">No active block rules</span>';
      this._blkList.querySelectorAll('[data-rm]').forEach(function (chip) {
        chip.addEventListener('click', function () {
          var b = bridge();
          if (b && b.removeBlockPattern) b.removeBlockPattern(chip.getAttribute('data-rm'));
          self._render();
        });
      });

      var q = (this._qEl.value || '').trim().toLowerCase();
      var filter = this._filter;
      var items = [];

      if (filter === 'all' || filter === 'ws') {
        wsEvents.forEach(function (w) {
          if (q && w.url.toLowerCase().indexOf(q) === -1) return;
          items.push({ isWs: true, ws: w, url: w.url, type: w.kind, blocked: false });
        });
      }

      if (filter !== 'ws') {
        var seenUrls = {};
        (n.requests || []).slice().reverse().forEach(function (r) {
          seenUrls[r.url] = true;
          if (filter === 'blocked' && !r.blocked) return;
          if (filter !== 'all' && filter !== 'blocked' && r.type !== filter) return;
          if (q && r.url.toLowerCase().indexOf(q) === -1) return;
          items.push({ isWs: false, req: r, perf: data.perfMap[r.url] || null, url: r.url, type: r.type, blocked: r.blocked });
        });
        // Also include PerformanceResourceTiming entries loaded before DevTools was turned on
        if (filter !== 'blocked' && window.performance && performance.getEntriesByType) {
          (performance.getEntriesByType('resource') || []).forEach(function (e) {
            if (seenUrls[e.name]) return;
            var t = e.initiatorType === 'script' ? 'script' :
              (e.initiatorType === 'css' || e.initiatorType === 'link' ? (e.name.indexOf('.css') !== -1 ? 'stylesheet' : 'other') :
              (e.initiatorType === 'img' ? 'image' :
              (e.initiatorType === 'fetch' || e.initiatorType === 'xmlhttprequest' ? 'xhr' : 'other')));
            if (filter !== 'all' && t !== filter) return;
            if (q && e.name.toLowerCase().indexOf(q) === -1) return;
            items.push({
              isWs: false,
              req: { url: e.name, method: 'GET', type: t, blocked: false, blockedBy: '', throttled: false, headers: {} },
              perf: e,
              url: e.name,
              type: t,
              blocked: false
            });
          });
        }
      }

      if (!items.length) {
        this._listEl.innerHTML = '<div class="wd-empty">No matching requests. Reload the page to capture full waterfall & headers.</div>';
        return;
      }

      var frag = document.createDocumentFragment();
      items.slice(0, 250).forEach(function (it) {
        var row = document.createElement('div');
        row.className = 'wd-row';
        if (it.isWs) {
          var w = it.ws;
          row.innerHTML =
            '<span class="wd-tag wd-tag-pur">' + esc(w.kind.toUpperCase()) + '</span>' +
            '<div style="flex:1;min-width:0;">' +
            '  <div style="font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + esc(shortUrl(w.url)) + '</div>' +
            '  <div style="font-size:10px;opacity:.65;">' + esc(w.state) + ' · ' + w.frames.length + ' frames</div>' +
            '</div>';
          row.addEventListener('click', function () { self._openWs(w); });
        } else {
          var r = it.req;
          var p = it.perf;
          var st = r.blocked ? (r.blockedBy || 'BLOCKED') : (p && p.responseStatus ? String(p.responseStatus) : r.method);
          var tagCls = r.blocked ? 'wd-tag-err' : (p && p.responseStatus >= 400 ? 'wd-tag-err' : (r.throttled ? 'wd-tag-warn' : 'wd-tag-info'));
          var wfHtml = '';
          if (p) {
            var left = Math.min(95, (p.startTime / data.maxEnd) * 100);
            var width = Math.max(1.5, ((p.duration || 1) / data.maxEnd) * 100);
            wfHtml = '<div class="wd-wf"><div class="wd-wf-bar' + (r.throttled ? ' wd-wf-wait' : '') + '" style="left:' + left.toFixed(1) + '%;width:' + width.toFixed(1) + '%;"></div></div>';
          }
          var metaTxt = r.type + (p ? (' · ' + fmtMs(p.duration) + (p.transferSize ? ' · ' + fmtBytes(p.transferSize) : '')) : '');
          row.innerHTML =
            '<span class="wd-tag ' + tagCls + '">' + esc(st) + '</span>' +
            '<div style="flex:1;min-width:0;">' +
            '  <div style="font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + esc(shortUrl(r.url)) + '</div>' +
            '  <div style="font-size:10px;opacity:.65;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">' + esc(metaTxt) + '</div>' +
            wfHtml +
            '</div>';
          row.addEventListener('click', function () { self._openReq(r, p); });
        }
        frag.appendChild(row);
      });
      this._listEl.innerHTML = '';
      this._listEl.appendChild(frag);
    },
    _openWs: function (w) {
      this._activeUrl = w.url;
      this._dTitle.textContent = w.kind.toUpperCase() + ': ' + shortUrl(w.url);
      var html = '<div class="wd-card"><div class="wd-card-h">Connection</div><div class="wd-card-b">' +
        '<div class="wd-kv"><div class="wd-k">URL</div><div class="wd-v">' + esc(w.url) + '</div></div>' +
        '<div class="wd-kv"><div class="wd-k">State</div><div class="wd-v">' + esc(w.state) + '</div></div>' +
        '</div></div><div class="wd-card"><div class="wd-card-h">Frames (' + w.frames.length + ')</div><div class="wd-card-b">';
      if (!w.frames.length) html += '<div class="wd-empty">No messages captured yet</div>';
      else {
        html += w.frames.slice().reverse().map(function (f) {
          var badge = f.dir === 'out' ? '<span class="wd-tag wd-tag-warn">UP</span>' : '<span class="wd-tag wd-tag-ok">DN</span>';
          return '<div class="wd-kv">' + badge + '<div class="wd-v">' + esc(f.data) + '</div></div>';
        }).join('');
      }
      html += '</div></div>';
      this._dBody.innerHTML = html;
      this._detEl.classList.add('open');
    },
    _openReq: function (r, p) {
      var self = this;
      this._activeUrl = r.url;
      this._dTitle.textContent = shortUrl(r.url);
      var hostPat = r.url;
      try { hostPat = new URL(r.url).hostname; } catch (e) {}

      var html = '<div class="wd-bar">' +
        '<button class="wd-btn wd-btn-pri wn-probe">Fetch Response &amp; Headers</button>' +
        '<button class="wd-btn wd-btn-dng wn-blk-this">Block domain</button>' +
        '</div>';
      html += '<div class="wd-card"><div class="wd-card-h">General</div><div class="wd-card-b">' +
        '<div class="wd-kv"><div class="wd-k">URL</div><div class="wd-v">' + esc(r.url) + '</div></div>' +
        '<div class="wd-kv"><div class="wd-k">Method</div><div class="wd-v">' + esc(r.method) + '</div></div>' +
        '<div class="wd-kv"><div class="wd-k">Type</div><div class="wd-v">' + esc(r.type) + '</div></div>' +
        (r.blocked ? '<div class="wd-kv"><div class="wd-k">Blocked by</div><div class="wd-v">' + esc(r.blockedBy) + '</div></div>' : '') +
        (r.throttled ? '<div class="wd-kv"><div class="wd-k">Throttled</div><div class="wd-v">Yes</div></div>' : '') +
        '</div></div>';

      if (p) {
        var dns = Math.max(0, (p.domainLookupEnd || 0) - (p.domainLookupStart || 0));
        var tcp = Math.max(0, (p.connectEnd || 0) - (p.connectStart || 0));
        var ttfb = Math.max(0, (p.responseStart || 0) - (p.requestStart || p.startTime || 0));
        var dl = Math.max(0, (p.responseEnd || 0) - (p.responseStart || 0));
        html += '<div class="wd-card"><div class="wd-card-h">Timing Waterfall</div><div class="wd-card-b">' +
          '<div class="wd-kv"><div class="wd-k">Total</div><div class="wd-v">' + fmtMs(p.duration) + '</div></div>' +
          '<div class="wd-kv"><div class="wd-k">DNS</div><div class="wd-v">' + fmtMs(dns) + '</div></div>' +
          '<div class="wd-kv"><div class="wd-k">Connect / TLS</div><div class="wd-v">' + fmtMs(tcp) + '</div></div>' +
          '<div class="wd-kv"><div class="wd-k">TTFB</div><div class="wd-v">' + fmtMs(ttfb) + '</div></div>' +
          '<div class="wd-kv"><div class="wd-k">Download</div><div class="wd-v">' + fmtMs(dl) + '</div></div>' +
          '<div class="wd-kv"><div class="wd-k">Transfer / Decoded</div><div class="wd-v">' + fmtBytes(p.transferSize) + ' / ' + fmtBytes(p.decodedBodySize) + '</div></div>' +
          '</div></div>';
      }

      var hKeys = Object.keys(r.headers || {});
      if (hKeys.length) {
        html += '<div class="wd-card"><div class="wd-card-h">Request Headers</div><div class="wd-card-b">' +
          hKeys.map(function (k) { return '<div class="wd-kv"><div class="wd-k">' + esc(k) + '</div><div class="wd-v">' + esc(r.headers[k]) + '</div></div>'; }).join('') +
          '</div></div>';
      }
      html += '<div class="wn-probe-out"></div>';
      this._dBody.innerHTML = html;
      this._detEl.classList.add('open');

      this._dBody.querySelector('.wn-blk-this').addEventListener('click', function () {
        var b = bridge();
        if (b && b.addBlockPattern) b.addBlockPattern(hostPat);
        self._toast('Blocked: ' + hostPat);
      });
      this._dBody.querySelector('.wn-probe').addEventListener('click', function () {
        var out = self._dBody.querySelector('.wn-probe-out');
        out.innerHTML = '<div class="wd-empty">Fetching via native bridge…</div>';
        probeResource(r.url, true, function (res) {
          if (!res || !res.ok) {
            out.innerHTML = '<div class="wd-card"><div class="wd-card-b" style="color:#ef4444;">' + esc(res && res.error || 'Failed') + '</div></div>';
            return;
          }
          var rh = Object.keys(res.headers || {}).map(function (k) {
            return '<div class="wd-kv"><div class="wd-k">' + esc(k) + '</div><div class="wd-v">' + esc(res.headers[k]) + '</div></div>';
          }).join('');
          out.innerHTML =
            '<div class="wd-card"><div class="wd-card-h">Response (' + esc(res.status) + ' ' + esc(res.statusText || '') + ')</div><div class="wd-card-b">' + rh + '</div></div>' +
            '<div class="wd-card"><div class="wd-card-h">Body' + (res.truncated ? ' (truncated 256 KB)' : '') + '</div><div class="wd-card-b"><pre class="wd-pre">' + esc(res.body || '') + '</pre></div></div>';
        });
      });
    }
  };

  // =========================================================================
  // 2) STYLES+ : Matched CSS rules + Specificity + Computed + Grid/Flex + Animations
  // =========================================================================
  function calcSpecificity(sel) {
    var s = String(sel || '').replace(/:not\(([^)]*)\)/g, ' $1 ').replace(/"[^"]*"|'[^']*'/g, '');
    var a = (s.match(/#[A-Za-z0-9_-]+/g) || []).length;
    var b = (s.match(/\.[A-Za-z0-9_-]+|\[[^\]]+\]|:(?!:)[A-Za-z-]+/g) || []).length;
    var stripped = s.replace(/#[A-Za-z0-9_-]+|\.[A-Za-z0-9_-]+|\[[^\]]+\]|::?[A-Za-z-]+(\([^)]*\))?/g, ' ');
    var c = (stripped.match(/\b[A-Za-z][A-Za-z0-9_-]*\b/g) || []).length;
    return [a, b, c];
  }
  function cmpSpec(x, y) {
    return (x[0] - y[0]) || (x[1] - y[1]) || (x[2] - y[2]);
  }
  function selectorOf(el) {
    if (!el || el.nodeType !== 1) return '';
    if (el.id) return '#' + el.id;
    var cls = typeof el.className === 'string' ? el.className.trim().split(/\s+/).filter(Boolean).slice(0, 2).join('.') : '';
    return el.tagName.toLowerCase() + (cls ? '.' + cls : '');
  }

  var gridOverlayEl = null;
  function setGridFlexOverlay(on) {
    if (gridOverlayEl) { gridOverlayEl.remove(); gridOverlayEl = null; }
    if (!on) return;
    var host = document.createElement('div');
    host.id = '__webee_layout_overlay';
    host.style.cssText = 'position:fixed;inset:0;pointer-events:none;z-index:2147483645;';
    var all = document.querySelectorAll('body *');
    var count = 0;
    for (var i = 0; i < all.length && count < 120; i++) {
      var el = all[i];
      if (el.id === 'eruda' || el.id === '__webee_layout_overlay') continue;
      var cs = getComputedStyle(el);
      var isGrid = cs.display === 'grid' || cs.display === 'inline-grid';
      var isFlex = cs.display === 'flex' || cs.display === 'inline-flex';
      if (!isGrid && !isFlex) continue;
      var rect = el.getBoundingClientRect();
      if (rect.width < 12 || rect.height < 12 || rect.bottom < 0 || rect.top > window.innerHeight) continue;
      var box = document.createElement('div');
      var color = isGrid ? '#a855f7' : '#0ea5e9';
      box.style.cssText = 'position:fixed;left:' + rect.left + 'px;top:' + rect.top + 'px;width:' + rect.width + 'px;height:' + rect.height +
        'px;border:1.5px dashed ' + color + ';background:' + (isGrid ? 'rgba(168,85,247,.08)' : 'rgba(14,165,233,.06)') + ';box-sizing:border-box;';
      var lbl = document.createElement('span');
      lbl.textContent = isGrid ? 'grid' : 'flex';
      lbl.style.cssText = 'position:absolute;top:0;left:0;font:700 9px monospace;background:' + color + ';color:#fff;padding:1px 3px;';
      box.appendChild(lbl);
      host.appendChild(box);
      count++;
    }
    document.documentElement.appendChild(host);
    gridOverlayEl = host;
  }

  var stylesTool = {
    name: 'styles',
    init: function ($el) {
      this._$el = $el;
      this._target = document.body;
      this._gridOn = false;
      this._sub = 'matched';
      this._picking = false;
      var root = $el.get(0);
      root.innerHTML =
        '<style>' + BASE_CSS + '</style>' +
        '<div class="wd-root">' +
        '  <div class="wd-bar">' +
        '    <button class="wd-btn wd-btn-pri wst-pick">Pick</button>' +
        '    <button class="wd-btn wst-grid">Grid/Flex</button>' +
        '    <button class="wd-btn wst-anim">Animations</button>' +
        '    <span style="flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:11px;opacity:.8;" class="wd-mono wst-sel"></span>' +
        '  </div>' +
        '  <div class="wd-bar">' +
        '    <button class="wd-pill on" data-s="matched">Matched CSS</button>' +
        '    <button class="wd-pill" data-s="computed">Computed</button>' +
        '    <button class="wd-pill" data-s="box">Box Model</button>' +
        '    <input class="wd-input wst-q" placeholder="Filter prop..." />' +
        '  </div>' +
        '  <div class="wd-scroll wst-body"></div>' +
        '</div>';
      var self = this;
      this._r = root.querySelector('.wd-root');
      this._toast = makeToast(this._r);
      this._selEl = root.querySelector('.wst-sel');
      this._qEl = root.querySelector('.wst-q');
      this._bodyEl = root.querySelector('.wst-body');
      this._gridBtn = root.querySelector('.wst-grid');
      this._pickBtn = root.querySelector('.wst-pick');

      this._pickBtn.addEventListener('click', function () { self._startPick(); });
      this._gridBtn.addEventListener('click', function () {
        self._gridOn = !self._gridOn;
        self._gridBtn.classList.toggle('on', self._gridOn);
        setGridFlexOverlay(self._gridOn);
        self._toast(self._gridOn ? 'Grid/Flex overlay ON' : 'Grid/Flex overlay OFF');
      });
      root.querySelector('.wst-anim').addEventListener('click', function () {
        self._sub = 'anim';
        root.querySelectorAll('[data-s]').forEach(function (x) { x.classList.remove('on'); });
        self._render();
      });
      root.querySelectorAll('[data-s]').forEach(function (p) {
        p.addEventListener('click', function () {
          root.querySelectorAll('[data-s]').forEach(function (x) { x.classList.remove('on'); });
          p.classList.add('on');
          self._sub = p.getAttribute('data-s');
          self._render();
        });
      });
      this._qEl.addEventListener('input', function () { self._render(); });
    },
    show: function () { this._$el.show(); this._render(); return this; },
    hide: function () { this._$el.hide(); return this; },
    destroy: function () { setGridFlexOverlay(false); this._$el.remove(); },
    _startPick: function () {
      var self = this;
      if (this._picking) return;
      this._picking = true;
      this._toast('Tap any element on page');
      if (window.eruda && window.eruda.hide) window.eruda.hide();
      var onTap = function (ev) {
        var el = ev.target;
        if (el && el.id === 'eruda') return;
        ev.preventDefault();
        ev.stopPropagation();
        document.removeEventListener('click', onTap, true);
        self._picking = false;
        if (el && el.nodeType === 1) self._target = el;
        if (window.eruda && window.eruda.show) window.eruda.show('styles');
        self._render();
      };
      setTimeout(function () {
        document.addEventListener('click', onTap, true);
      }, 150);
    },
    _render: function () {
      var el = this._target || document.body;
      this._selEl.textContent = selectorOf(el);
      var q = (this._qEl.value || '').trim().toLowerCase();

      if (this._sub === 'anim') {
        var anims = document.getAnimations ? document.getAnimations() : [];
        var self = this;
        var html = '<div class="wd-bar">' +
          '<button class="wd-btn wa-pause">Pause All</button>' +
          '<button class="wd-btn wa-play">Play All</button>' +
          '<button class="wd-btn wa-slow">0.25x</button>' +
          '<button class="wd-btn wa-norm">1x</button>' +
          '</div>';
        if (!anims.length) html += '<div class="wd-empty">No active CSS/Web Animations right now</div>';
        else {
          html += anims.map(function (a, idx) {
            var name = a.animationName || a.transitionProperty || a.id || ('Anim #' + (idx + 1));
            var target = a.effect && a.effect.target ? selectorOf(a.effect.target) : '';
            return '<div class="wd-card"><div class="wd-card-h"><span>' + esc(name) + '</span><span class="wd-tag wd-tag-info">' + esc(a.playState) + '</span></div>' +
              '<div class="wd-card-b"><div class="wd-kv"><div class="wd-k">Target</div><div class="wd-v">' + esc(target) + '</div></div>' +
              '<div class="wd-kv"><div class="wd-k">Rate / Time</div><div class="wd-v">' + esc(a.playbackRate) + 'x · ' + fmtMs(a.currentTime) + '</div></div></div></div>';
          }).join('');
        }
        this._bodyEl.innerHTML = html;
        this._bodyEl.querySelector('.wa-pause').addEventListener('click', function () { anims.forEach(function (a) { a.pause(); }); self._render(); });
        this._bodyEl.querySelector('.wa-play').addEventListener('click', function () { anims.forEach(function (a) { a.play(); }); self._render(); });
        this._bodyEl.querySelector('.wa-slow').addEventListener('click', function () { anims.forEach(function (a) { a.playbackRate = 0.25; }); self._render(); });
        this._bodyEl.querySelector('.wa-norm').addEventListener('click', function () { anims.forEach(function (a) { a.playbackRate = 1; }); self._render(); });
        return;
      }

      if (this._sub === 'box') {
        var cs = getComputedStyle(el);
        var rect = el.getBoundingClientRect();
        this._bodyEl.innerHTML =
          '<div class="wd-card"><div class="wd-card-h">Box Model — ' + esc(selectorOf(el)) + '</div><div class="wd-card-b">' +
          '<div class="wd-box" style="background:rgba(245,158,11,.10);border-color:#f59e0b;">margin ' + esc(cs.marginTop) + ' / ' + esc(cs.marginRight) + ' / ' + esc(cs.marginBottom) + ' / ' + esc(cs.marginLeft) +
          '  <div class="wd-box" style="margin-top:6px;background:rgba(234,179,8,.10);border-color:#eab308;">border ' + esc(cs.borderTopWidth) + ' / ' + esc(cs.borderRightWidth) + ' / ' + esc(cs.borderBottomWidth) + ' / ' + esc(cs.borderLeftWidth) +
          '    <div class="wd-box" style="margin-top:6px;background:rgba(16,185,129,.12);border-color:#10b981;">padding ' + esc(cs.paddingTop) + ' / ' + esc(cs.paddingRight) + ' / ' + esc(cs.paddingBottom) + ' / ' + esc(cs.paddingLeft) +
          '      <div class="wd-box" style="margin-top:6px;background:rgba(59,130,246,.16);border-color:#3b82f6;font-weight:700;">' + Math.round(rect.width) + ' &times; ' + Math.round(rect.height) + ' px</div>' +
          '    </div>' +
          '  </div>' +
          '</div>' +
          '<div class="wd-kv" style="margin-top:8px;"><div class="wd-k">Display / Position</div><div class="wd-v">' + esc(cs.display) + ' / ' + esc(cs.position) + '</div></div>' +
          '<div class="wd-kv"><div class="wd-k">Box sizing / z-index</div><div class="wd-v">' + esc(cs.boxSizing) + ' / ' + esc(cs.zIndex) + '</div></div>' +
          '</div></div>';
        return;
      }

      if (this._sub === 'computed') {
        var cStyle = getComputedStyle(el);
        var rows = [];
        for (var i = 0; i < cStyle.length; i++) {
          var prop = cStyle[i];
          if (q && prop.toLowerCase().indexOf(q) === -1) continue;
          rows.push('<div class="wd-kv"><div class="wd-k" style="width:140px;">' + esc(prop) + '</div><div class="wd-v">' + esc(cStyle.getPropertyValue(prop)) + '</div></div>');
        }
        this._bodyEl.innerHTML = '<div class="wd-card"><div class="wd-card-h">Computed (' + rows.length + ')</div><div class="wd-card-b">' + (rows.join('') || '<div class="wd-empty">No match</div>') + '</div></div>';
        return;
      }

      // Matched CSS rules sorted by real CSS specificity
      var rules = [];
      var corsCount = 0;
      if (el.style && el.style.length) {
        var inlineDecls = [];
        for (var k = 0; k < el.style.length; k++) {
          var ip = el.style[k];
          inlineDecls.push({ prop: ip, val: el.style.getPropertyValue(ip), imp: !!el.style.getPropertyPriority(ip) });
        }
        rules.push({ selector: 'element.style', spec: [99, 0, 0], source: 'inline', decls: inlineDecls });
      }
      var sheets = document.styleSheets || [];
      for (var s = 0; s < sheets.length; s++) {
        var sh = sheets[s];
        var cssRules = null;
        try { cssRules = sh.cssRules; } catch (e) { corsCount++; continue; }
        if (!cssRules) continue;
        var srcName = sh.href ? shortUrl(sh.href) : '<style>';
        for (var rIdx = 0; rIdx < cssRules.length; rIdx++) {
          var rule = cssRules[rIdx];
          if (!rule || !rule.selectorText || !rule.style) continue;
          try {
            if (!el.matches(rule.selectorText)) continue;
          } catch (e) { continue; }
          var decls = [];
          for (var d = 0; d < rule.style.length; d++) {
            var dp = rule.style[d];
            if (q && dp.toLowerCase().indexOf(q) === -1) continue;
            decls.push({ prop: dp, val: rule.style.getPropertyValue(dp), imp: !!rule.style.getPropertyPriority(dp) });
          }
          if (decls.length) {
            rules.push({ selector: rule.selectorText, spec: calcSpecificity(rule.selectorText), source: srcName, decls: decls });
          }
        }
      }
      rules.sort(function (a, b) { return cmpSpec(b.spec, a.spec); });

      var winners = {};
      rules.forEach(function (rule) {
        rule.decls.forEach(function (d) {
          var cur = winners[d.prop];
          if (!cur || (d.imp && !cur.imp)) winners[d.prop] = d;
        });
      });

      var out = corsCount ? '<div class="wd-card"><div class="wd-card-b" style="font-size:11px;opacity:.72;">' + corsCount + ' cross-origin stylesheet(s) restricted by browser CORS. Use Computed for final resolved values.</div></div>' : '';
      out += rules.map(function (rule) {
        var specTxt = rule.source === 'inline' ? 'inline' : ('(' + rule.spec.join(',') + ')');
        var declHtml = rule.decls.map(function (d) {
          var isWin = winners[d.prop] === d;
          return '<div class="wd-mono' + (isWin ? '' : ' wd-struck') + '" style="font-size:11px;padding:1px 0;">' +
            '<span style="color:var(--attribute-name-color,#82aaff);">' + esc(d.prop) + '</span>: ' +
            esc(d.val) + (d.imp ? ' <b style="color:#f59e0b;">!important</b>' : '') + ';</div>';
        }).join('');
        return '<div class="wd-card"><div class="wd-card-h"><span class="wd-mono" style="overflow:hidden;text-overflow:ellipsis;">' + esc(rule.selector) + '</span>' +
          '<span style="font-size:10px;opacity:.65;flex-shrink:0;">' + esc(specTxt + ' · ' + rule.source) + '</span></div>' +
          '<div class="wd-card-b">' + declHtml + '</div></div>';
      }).join('') || '<div class="wd-empty">No matched CSS rules</div>';
      this._bodyEl.innerHTML = out;
    }
  };

  // =========================================================================
  // 3) APPLICATION : IndexedDB, Cache Storage, Service Workers, Manifest, Quota
  // =========================================================================
  var appTool = {
    name: 'app',
    init: function ($el) {
      this._$el = $el;
      this._sub = 'idb';
      var root = $el.get(0);
      root.innerHTML =
        '<style>' + BASE_CSS + '</style>' +
        '<div class="wd-root">' +
        '  <div class="wd-bar">' +
        '    <button class="wd-pill on" data-a="idb">IndexedDB</button>' +
        '    <button class="wd-pill" data-a="cache">Cache</button>' +
        '    <button class="wd-pill" data-a="sw">Service Workers</button>' +
        '    <button class="wd-pill" data-a="manifest">Manifest</button>' +
        '    <button class="wd-pill" data-a="quota">Storage</button>' +
        '    <button class="wd-btn wa-ref">Refresh</button>' +
        '  </div>' +
        '  <div class="wd-scroll wa-body"></div>' +
        '</div>';
      var self = this;
      this._r = root.querySelector('.wd-root');
      this._toast = makeToast(this._r);
      this._body = root.querySelector('.wa-body');
      root.querySelector('.wa-ref').addEventListener('click', function () { self._render(); });
      root.querySelectorAll('[data-a]').forEach(function (p) {
        p.addEventListener('click', function () {
          root.querySelectorAll('[data-a]').forEach(function (x) { x.classList.remove('on'); });
          p.classList.add('on');
          self._sub = p.getAttribute('data-a');
          self._render();
        });
      });
    },
    show: function () { this._$el.show(); this._render(); return this; },
    hide: function () { this._$el.hide(); return this; },
    destroy: function () { this._$el.remove(); },
    _render: function () {
      var self = this;
      this._body.innerHTML = '<div class="wd-empty">Loading…</div>';
      if (this._sub === 'idb') this._renderIdb();
      else if (this._sub === 'cache') this._renderCache();
      else if (this._sub === 'sw') this._renderSw();
      else if (this._sub === 'manifest') this._renderManifest();
      else this._renderQuota();
    },
    _renderIdb: function () {
      var self = this;
      if (!window.indexedDB || !indexedDB.databases) {
        this._body.innerHTML = '<div class="wd-empty">indexedDB.databases() not available on this page.</div>';
        return;
      }
      indexedDB.databases().then(function (dbs) {
        if (!dbs.length) { self._body.innerHTML = '<div class="wd-empty">No IndexedDB databases for this origin</div>'; return; }
        self._body.innerHTML = dbs.map(function (db) {
          return '<div class="wd-card"><div class="wd-card-h"><span>' + esc(db.name) + ' (v' + esc(db.version) + ')</span>' +
            '<div style="display:flex;gap:4px;">' +
            '<button class="wd-btn wi-open" data-db="' + esc(db.name) + '">Inspect</button>' +
            '<button class="wd-btn wd-btn-dng wi-del" data-db="' + esc(db.name) + '">Delete</button>' +
            '</div></div><div class="wd-card-b wi-out" data-out="' + esc(db.name) + '">Tap Inspect to browse object stores</div></div>';
        }).join('');
        self._body.querySelectorAll('.wi-del').forEach(function (btn) {
          btn.addEventListener('click', function () {
            var name = btn.getAttribute('data-db');
            var req = indexedDB.deleteDatabase(name);
            req.onsuccess = function () { self._toast('Deleted ' + name); self._renderIdb(); };
            req.onerror = function () { self._toast('Delete failed'); };
          });
        });
        self._body.querySelectorAll('.wi-open').forEach(function (btn) {
          btn.addEventListener('click', function () {
            var name = btn.getAttribute('data-db');
            var out = self._body.querySelector('[data-out="' + CSS.escape(name) + '"]');
            out.textContent = 'Opening…';
            var req = indexedDB.open(name);
            req.onerror = function () { out.textContent = 'Failed to open DB'; };
            req.onsuccess = function () {
              var db = req.result;
              var stores = Array.prototype.slice.call(db.objectStoreNames || []);
              if (!stores.length) { out.textContent = 'No object stores'; db.close(); return; }
              out.innerHTML = stores.map(function (st) {
                return '<div style="margin-bottom:6px;display:flex;justify-content:space-between;align-items:center;">' +
                  '<b class="wd-mono">' + esc(st) + '</b>' +
                  '<div style="display:flex;gap:4px;">' +
                  '<button class="wd-btn ws-peek" data-st="' + esc(st) + '">Peek 25</button>' +
                  '<button class="wd-btn wd-btn-dng ws-clr" data-st="' + esc(st) + '">Clear</button>' +
                  '</div></div><div class="ws-data" data-sdata="' + esc(st) + '"></div>';
              }).join('');
              out.querySelectorAll('.ws-peek').forEach(function (pb) {
                pb.addEventListener('click', function () {
                  var st = pb.getAttribute('data-st');
                  var dEl = out.querySelector('[data-sdata="' + CSS.escape(st) + '"]');
                  try {
                    var tx = db.transaction(st, 'readonly');
                    var r2 = tx.objectStore(st).getAll(null, 25);
                    r2.onsuccess = function () {
                      var vals = r2.result || [];
                      dEl.innerHTML = '<pre class="wd-pre">' + esc(JSON.stringify(vals, null, 2).slice(0, 12000)) + '</pre>';
                    };
                  } catch (e) { dEl.textContent = 'Error reading store'; }
                });
              });
              out.querySelectorAll('.ws-clr').forEach(function (cb) {
                cb.addEventListener('click', function () {
                  var st = cb.getAttribute('data-st');
                  try {
                    var tx = db.transaction(st, 'readwrite');
                    tx.objectStore(st).clear().onsuccess = function () { self._toast('Cleared ' + st); };
                  } catch (e) { self._toast('Clear failed'); }
                });
              });
            };
          });
        });
      }).catch(function () { self._body.innerHTML = '<div class="wd-empty">Unable to read IndexedDB</div>'; });
    },
    _renderCache: function () {
      var self = this;
      if (!window.caches) { this._body.innerHTML = '<div class="wd-empty">Cache Storage unavailable (HTTPS required)</div>'; return; }
      caches.keys().then(function (names) {
        if (!names.length) { self._body.innerHTML = '<div class="wd-empty">No Cache Storage buckets</div>'; return; }
        self._body.innerHTML = names.map(function (n) {
          return '<div class="wd-card"><div class="wd-card-h"><span>' + esc(n) + '</span>' +
            '<div style="display:flex;gap:4px;">' +
            '<button class="wd-btn wc-open" data-c="' + esc(n) + '">List</button>' +
            '<button class="wd-btn wd-btn-dng wc-del" data-c="' + esc(n) + '">Delete</button>' +
            '</div></div><div class="wd-card-b wc-out" data-cout="' + esc(n) + '">Tap List to view cached entries</div></div>';
        }).join('');
        self._body.querySelectorAll('.wc-del').forEach(function (btn) {
          btn.addEventListener('click', function () {
            var name = btn.getAttribute('data-c');
            caches.delete(name).then(function () { self._toast('Deleted cache'); self._renderCache(); });
          });
        });
        self._body.querySelectorAll('.wc-open').forEach(function (btn) {
          btn.addEventListener('click', function () {
            var name = btn.getAttribute('data-c');
            var out = self._body.querySelector('[data-cout="' + CSS.escape(name) + '"]');
            caches.open(name).then(function (cache) {
              return cache.keys().then(function (reqs) {
                if (!reqs.length) { out.textContent = 'Empty cache'; return; }
                out.innerHTML = reqs.slice(0, 60).map(function (rq) {
                  return '<div class="wd-kv"><div class="wd-v">' + esc(shortUrl(rq.url)) + '</div>' +
                    '<button class="wd-btn wd-btn-dng wce-del" data-u="' + esc(rq.url) + '">&times;</button></div>';
                }).join('');
                out.querySelectorAll('.wce-del').forEach(function (db) {
                  db.addEventListener('click', function () {
                    cache.delete(db.getAttribute('data-u')).then(function () { self._toast('Removed'); btn.click(); });
                  });
                });
              });
            });
          });
        });
      });
    },
    _renderSw: function () {
      var self = this;
      if (!navigator.serviceWorker) { this._body.innerHTML = '<div class="wd-empty">Service Workers unavailable</div>'; return; }
      navigator.serviceWorker.getRegistrations().then(function (regs) {
        if (!regs.length) { self._body.innerHTML = '<div class="wd-empty">No registered Service Workers</div>'; return; }
        self._body.innerHTML = regs.map(function (r, idx) {
          var sw = r.active || r.waiting || r.installing;
          return '<div class="wd-card"><div class="wd-card-h"><span>' + esc(shortUrl(sw ? sw.scriptURL : r.scope)) + '</span>' +
            '<span class="wd-tag wd-tag-ok">' + esc(sw ? sw.state : 'unknown') + '</span></div>' +
            '<div class="wd-card-b">' +
            '<div class="wd-kv"><div class="wd-k">Scope</div><div class="wd-v">' + esc(r.scope) + '</div></div>' +
            '<div class="wd-kv"><div class="wd-k">Script</div><div class="wd-v">' + esc(sw ? sw.scriptURL : '-') + '</div></div>' +
            '<div style="display:flex;gap:6px;margin-top:6px;">' +
            '<button class="wd-btn wsw-upd" data-i="' + idx + '">Update</button>' +
            '<button class="wd-btn wd-btn-dng wsw-unreg" data-i="' + idx + '">Unregister</button>' +
            '</div></div></div>';
        }).join('');
        self._body.querySelectorAll('.wsw-upd').forEach(function (b) {
          b.addEventListener('click', function () { regs[+b.getAttribute('data-i')].update().then(function () { self._toast('Update triggered'); }); });
        });
        self._body.querySelectorAll('.wsw-unreg').forEach(function (b) {
          b.addEventListener('click', function () { regs[+b.getAttribute('data-i')].unregister().then(function () { self._toast('Unregistered'); self._renderSw(); }); });
        });
      });
    },
    _renderManifest: function () {
      var self = this;
      var link = document.querySelector('link[rel="manifest"]');
      if (!link || !link.href) { this._body.innerHTML = '<div class="wd-empty">No &lt;link rel="manifest"&gt; found on this page</div>'; return; }
      probeResource(link.href, true, function (res) {
        if (!res || !res.ok) { self._body.innerHTML = '<div class="wd-empty">Failed to load manifest: ' + esc(link.href) + '</div>'; return; }
        var pretty = res.body;
        try { pretty = JSON.stringify(JSON.parse(res.body), null, 2); } catch (e) {}
        self._body.innerHTML = '<div class="wd-card"><div class="wd-card-h">Web App Manifest</div><div class="wd-card-b">' +
          '<div class="wd-kv"><div class="wd-k">URL</div><div class="wd-v">' + esc(link.href) + '</div></div>' +
          '<pre class="wd-pre" style="margin-top:6px;">' + esc(pretty) + '</pre></div></div>';
      });
    },
    _renderQuota: function () {
      var self = this;
      var lsLen = 0, ssLen = 0;
      try { lsLen = localStorage.length; } catch (e) {}
      try { ssLen = sessionStorage.length; } catch (e) {}
      var ckCnt = document.cookie ? document.cookie.split(';').filter(Boolean).length : 0;
      var html = '<div class="wd-card"><div class="wd-card-h">Origin Storage</div><div class="wd-card-b">' +
        '<div class="wd-kv"><div class="wd-k">Origin</div><div class="wd-v">' + esc(location.origin) + '</div></div>' +
        '<div class="wd-kv"><div class="wd-k">localStorage keys</div><div class="wd-v">' + lsLen + '</div></div>' +
        '<div class="wd-kv"><div class="wd-k">sessionStorage keys</div><div class="wd-v">' + ssLen + '</div></div>' +
        '<div class="wd-kv"><div class="wd-k">Accessible cookies</div><div class="wd-v">' + ckCnt + '</div></div>' +
        '<div class="wd-kv"><div class="wd-k">Quota Usage</div><div class="wd-v wq-est">Checking…</div></div>' +
        '</div></div>';
      this._body.innerHTML = html;
      if (navigator.storage && navigator.storage.estimate) {
        navigator.storage.estimate().then(function (est) {
          var el = self._body.querySelector('.wq-est');
          if (el) el.textContent = fmtBytes(est.usage || 0) + ' / ' + fmtBytes(est.quota || 0);
        });
      }
    }
  };

  // =========================================================================
  // 4) PERF : Live FPS graph + Core Web Vitals + JS Heap + DOM Stats + Slowest
  // =========================================================================
  var perfTool = {
    name: 'perf',
    init: function ($el) {
      this._$el = $el;
      this._fpsHist = [];
      this._rafId = 0;
      this._frames = 0;
      this._lastT = 0;
      var root = $el.get(0);
      root.innerHTML =
        '<style>' + BASE_CSS + '</style>' +
        '<div class="wd-root">' +
        '  <div class="wd-scroll wp-body">' +
        '    <div class="wd-card"><div class="wd-card-h"><span>Live FPS &amp; Frame Graph</span><span class="wd-mono wp-fps">-- FPS</span></div>' +
        '    <div class="wd-card-b"><canvas class="wp-cv" width="320" height="72" style="width:100%;height:72px;display:block;background:var(--background);border:1px solid var(--border);border-radius:6px;"></canvas></div></div>' +
        '    <div class="wd-card"><div class="wd-card-h">Core Web Vitals</div><div class="wd-card-b wp-vitals"></div></div>' +
        '    <div class="wd-card"><div class="wd-card-h">Memory &amp; DOM</div><div class="wd-card-b wp-mem"></div></div>' +
        '    <div class="wd-card"><div class="wd-card-h">Slowest Resources</div><div class="wd-card-b wp-slow"></div></div>' +
        '  </div>' +
        '</div>';
      this._fpsEl = root.querySelector('.wp-fps');
      this._cv = root.querySelector('.wp-cv');
      this._vitalsEl = root.querySelector('.wp-vitals');
      this._memEl = root.querySelector('.wp-mem');
      this._slowEl = root.querySelector('.wp-slow');
    },
    show: function () {
      this._$el.show();
      this._renderStats();
      this._startFps();
      var self = this;
      this._statTimer = setInterval(function () { self._renderStats(); }, 1500);
      return this;
    },
    hide: function () {
      cancelAnimationFrame(this._rafId);
      clearInterval(this._statTimer);
      this._$el.hide();
      return this;
    },
    destroy: function () { cancelAnimationFrame(this._rafId); clearInterval(this._statTimer); this._$el.remove(); },
    _startFps: function () {
      var self = this;
      this._frames = 0;
      this._lastT = performance.now();
      var loop = function (now) {
        self._frames++;
        var dt = now - self._lastT;
        if (dt >= 500) {
          var fps = Math.round((self._frames * 1000) / dt);
          self._frames = 0;
          self._lastT = now;
          self._fpsEl.textContent = fps + ' FPS';
          self._fpsHist.push(Math.min(120, fps));
          if (self._fpsHist.length > 60) self._fpsHist.shift();
          self._drawChart();
        }
        self._rafId = requestAnimationFrame(loop);
      };
      this._rafId = requestAnimationFrame(loop);
    },
    _drawChart: function () {
      var cv = this._cv;
      if (!cv) return;
      var ctx = cv.getContext('2d');
      var w = cv.width, h = cv.height;
      ctx.clearRect(0, 0, w, h);
      var arr = this._fpsHist;
      if (arr.length < 2) return;
      var maxV = Math.max(60, Math.max.apply(null, arr));
      // 60 FPS reference line
      var y60 = h - (60 / maxV) * (h - 8) - 4;
      ctx.strokeStyle = 'rgba(16,185,129,0.35)';
      ctx.setLineDash([4, 4]);
      ctx.beginPath(); ctx.moveTo(0, y60); ctx.lineTo(w, y60); ctx.stroke();
      ctx.setLineDash([]);
      // FPS curve
      ctx.strokeStyle = '#3b82f6';
      ctx.lineWidth = 2;
      ctx.beginPath();
      for (var i = 0; i < arr.length; i++) {
        var x = (i / Math.max(1, arr.length - 1)) * w;
        var y = h - (arr[i] / maxV) * (h - 8) - 4;
        if (i === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y);
      }
      ctx.stroke();
    },
    _renderStats: function () {
      var nav = (performance.getEntriesByType && performance.getEntriesByType('navigation')[0]) || null;
      var ttfb = nav ? Math.max(0, nav.responseStart - nav.startTime) : null;
      var dcl = nav ? Math.max(0, nav.domContentLoadedEventEnd - nav.startTime) : null;
      var load = nav && nav.loadEventEnd ? Math.max(0, nav.loadEventEnd - nav.startTime) : null;
      this._vitalsEl.innerHTML =
        '<div class="wd-grid-3">' +
        '<div class="wd-metric"><div class="wd-mval">' + fmtMs(ttfb) + '</div><div class="wd-mlbl">TTFB</div></div>' +
        '<div class="wd-metric"><div class="wd-mval">' + fmtMs(vitals.fcp) + '</div><div class="wd-mlbl">FCP</div></div>' +
        '<div class="wd-metric"><div class="wd-mval">' + fmtMs(vitals.lcp) + '</div><div class="wd-mlbl">LCP</div></div>' +
        '<div class="wd-metric"><div class="wd-mval">' + vitals.cls.toFixed(3) + '</div><div class="wd-mlbl">CLS</div></div>' +
        '<div class="wd-metric"><div class="wd-mval">' + vitals.longTasks + '</div><div class="wd-mlbl">Long Tasks</div></div>' +
        '<div class="wd-metric"><div class="wd-mval">' + fmtMs(load || dcl) + '</div><div class="wd-mlbl">Load</div></div>' +
        '</div>';

      var domNodes = document.getElementsByTagName('*').length;
      var imgs = document.images.length;
      var scripts = document.scripts.length;
      var svgs = document.getElementsByTagName('svg').length;
      var iframes = document.getElementsByTagName('iframe').length;
      var memHtml = '';
      if (performance.memory) {
        memHtml += '<div class="wd-kv"><div class="wd-k">JS Heap Used</div><div class="wd-v">' + fmtBytes(performance.memory.usedJSHeapSize) + ' / ' + fmtBytes(performance.memory.totalJSHeapSize) + '</div></div>';
        memHtml += '<div class="wd-kv"><div class="wd-k">JS Heap Limit</div><div class="wd-v">' + fmtBytes(performance.memory.jsHeapSizeLimit) + '</div></div>';
      } else {
        memHtml += '<div class="wd-kv"><div class="wd-k">JS Heap</div><div class="wd-v">Restricted (use chrome://inspect for full heap snapshots)</div></div>';
      }
      memHtml += '<div class="wd-kv"><div class="wd-k">DOM Nodes</div><div class="wd-v">' + domNodes + ' (' + scripts + ' scripts, ' + imgs + ' imgs, ' + svgs + ' svgs, ' + iframes + ' iframes)</div></div>';
      this._memEl.innerHTML = memHtml;

      var res = (performance.getEntriesByType && performance.getEntriesByType('resource')) || [];
      var top = res.slice().sort(function (a, b) { return b.duration - a.duration; }).slice(0, 10);
      this._slowEl.innerHTML = top.map(function (r) {
        return '<div class="wd-kv"><div class="wd-v">' + esc(shortUrl(r.name)) + '</div><span class="wd-tag ' + (r.duration > 500 ? 'wd-tag-err' : (r.duration > 200 ? 'wd-tag-warn' : 'wd-tag-ok')) + '">' + fmtMs(r.duration) + '</span></div>';
      }).join('') || '<div class="wd-empty">No resource timing entries</div>';
    }
  };

  // =========================================================================
  // 5) EXTRAS : Security/TLS, Page Audit, Recorder, Rendering, Sensors
  // =========================================================================
  var recorderOn = false;
  var recordedEvents = [];
  function ensureRecorderBound() {
    if (window.__webeeRecBound) return;
    window.__webeeRecBound = true;
    document.addEventListener('click', function (ev) {
      if (!recorderOn) return;
      var t = ev.target;
      if (t && t.closest && t.closest('#eruda')) return;
      recordedEvents.push({ type: 'click', sel: selectorOf(t), text: (t && t.textContent || '').trim().slice(0, 40), ts: Date.now() });
    }, true);
    document.addEventListener('change', function (ev) {
      if (!recorderOn) return;
      var t = ev.target;
      recordedEvents.push({ type: 'input', sel: selectorOf(t), value: (t && t.type === 'password') ? '••••' : String(t && t.value || '').slice(0, 60), ts: Date.now() });
    }, true);
    document.addEventListener('submit', function (ev) {
      if (!recorderOn) return;
      recordedEvents.push({ type: 'submit', sel: selectorOf(ev.target), ts: Date.now() });
    }, true);
  }

  var renderState = { borders: false, missingAlt: false, pauseAnim: false, hideImgs: false, filter: 'none' };
  function applyRenderTweaks() {
    var id = '__webee_render_style';
    var el = document.getElementById(id);
    if (!el) {
      el = document.createElement('style');
      el.id = id;
      (document.head || document.documentElement).appendChild(el);
    }
    var rules = [];
    if (renderState.borders) rules.push('body * { outline: 1px solid rgba(59,130,246,.45) !important; }');
    if (renderState.missingAlt) rules.push('img:not([alt]), img[alt=""] { outline: 3px solid #ef4444 !important; }');
    if (renderState.pauseAnim) rules.push('*, *::before, *::after { animation-play-state: paused !important; transition: none !important; }');
    if (renderState.hideImgs) rules.push('img, picture { visibility: hidden !important; }');
    if (renderState.filter === 'gray') rules.push('html { filter: grayscale(1) !important; }');
    else if (renderState.filter === 'deuter') rules.push('html { filter: sepia(.35) hue-rotate(-30deg) saturate(1.1) !important; }');
    else if (renderState.filter === 'protan') rules.push('html { filter: sepia(.4) hue-rotate(-45deg) contrast(.95) !important; }');
    else if (renderState.filter === 'tritan') rules.push('html { filter: sepia(.3) hue-rotate(150deg) saturate(1.2) !important; }');
    else if (renderState.filter === 'invert') rules.push('html { filter: invert(1) hue-rotate(180deg) !important; }');
    el.textContent = rules.join('\n');
  }

  var origGeo = navigator.geolocation ? navigator.geolocation.getCurrentPosition.bind(navigator.geolocation) : null;
  var geoMock = null;
  function applyGeoMock(lat, lng) {
    if (!navigator.geolocation || !origGeo) return;
    if (lat == null || lng == null) {
      geoMock = null;
      navigator.geolocation.getCurrentPosition = origGeo;
      return;
    }
    geoMock = { lat: lat, lng: lng };
    navigator.geolocation.getCurrentPosition = function (ok) {
      ok({ coords: { latitude: lat, longitude: lng, accuracy: 10, altitude: null, altitudeAccuracy: null, heading: null, speed: null }, timestamp: Date.now() });
    };
  }

  var extrasTool = {
    name: 'extras',
    init: function ($el) {
      this._$el = $el;
      this._sub = 'security';
      var root = $el.get(0);
      root.innerHTML =
        '<style>' + BASE_CSS + '</style>' +
        '<div class="wd-root">' +
        '  <div class="wd-bar">' +
        '    <button class="wd-pill on" data-e="security">Security</button>' +
        '    <button class="wd-pill" data-e="audit">Audit</button>' +
        '    <button class="wd-pill" data-e="recorder">Recorder</button>' +
        '    <button class="wd-pill" data-e="render">Rendering</button>' +
        '    <button class="wd-pill" data-e="sensors">Sensors</button>' +
        '  </div>' +
        '  <div class="wd-scroll we-body"></div>' +
        '</div>';
      var self = this;
      this._r = root.querySelector('.wd-root');
      this._toast = makeToast(this._r);
      this._body = root.querySelector('.we-body');
      root.querySelectorAll('[data-e]').forEach(function (p) {
        p.addEventListener('click', function () {
          root.querySelectorAll('[data-e]').forEach(function (x) { x.classList.remove('on'); });
          p.classList.add('on');
          self._sub = p.getAttribute('data-e');
          self._render();
        });
      });
      ensureRecorderBound();
    },
    show: function () { this._$el.show(); this._render(); return this; },
    hide: function () { this._$el.hide(); return this; },
    destroy: function () { this._$el.remove(); },
    _render: function () {
      if (this._sub === 'security') this._renderSecurity();
      else if (this._sub === 'audit') this._renderAudit();
      else if (this._sub === 'recorder') this._renderRecorder();
      else if (this._sub === 'render') this._renderRendering();
      else this._renderSensors();
    },
    _renderSecurity: function () {
      var self = this;
      var cert = { https: location.protocol === 'https:', hasCert: false };
      var b = bridge();
      if (b && b.getCertificate) {
        try { cert = JSON.parse(b.getCertificate()); } catch (e) {}
      }
      var mixed = Array.prototype.slice.call(document.querySelectorAll('img[src^="http:"],script[src^="http:"],link[href^="http:"]')).length;
      var html = '<div class="wd-card"><div class="wd-card-h"><span>Connection &amp; TLS</span>' +
        '<span class="wd-tag ' + (cert.https ? 'wd-tag-ok' : 'wd-tag-err') + '">' + (cert.https ? 'HTTPS' : 'HTTP') + '</span></div>' +
        '<div class="wd-card-b">' +
        '<div class="wd-kv"><div class="wd-k">Origin</div><div class="wd-v">' + esc(location.origin) + '</div></div>' +
        '<div class="wd-kv"><div class="wd-k">Mixed content refs</div><div class="wd-v">' + mixed + '</div></div>';
      if (cert.hasCert) {
        html +=
          '<div class="wd-kv"><div class="wd-k">Issued To</div><div class="wd-v">' + esc(cert.issuedToCN || cert.issuedToDN) + (cert.issuedToO ? ' (' + esc(cert.issuedToO) + ')' : '') + '</div></div>' +
          '<div class="wd-kv"><div class="wd-k">Issued By</div><div class="wd-v">' + esc(cert.issuedByCN || cert.issuedByO || cert.issuedByDN) + '</div></div>' +
          '<div class="wd-kv"><div class="wd-k">Valid</div><div class="wd-v">' + esc(cert.validFrom) + ' → ' + esc(cert.validUntil) + '</div></div>' +
          (cert.publicKey ? '<div class="wd-kv"><div class="wd-k">Public Key</div><div class="wd-v">' + esc(cert.publicKey) + '</div></div>' : '') +
          (cert.sigAlg ? '<div class="wd-kv"><div class="wd-k">Signature Alg</div><div class="wd-v">' + esc(cert.sigAlg) + '</div></div>' : '') +
          (cert.serial ? '<div class="wd-kv"><div class="wd-k">Serial</div><div class="wd-v">' + esc(cert.serial) + '</div></div>' : '') +
          (cert.sha256 ? '<div class="wd-kv"><div class="wd-k">SHA-256</div><div class="wd-v">' + esc(cert.sha256) + '</div></div>' : '');
      }
      html += '</div></div>' +
        '<div class="wd-card"><div class="wd-card-h"><span>Security Headers</span><button class="wd-btn ws-probe">Check Headers</button></div>' +
        '<div class="wd-card-b ws-hdr-out">Tap Check Headers to inspect CSP, HSTS, X-Frame-Options, etc.</div></div>';
      this._body.innerHTML = html;
      this._body.querySelector('.ws-probe').addEventListener('click', function () {
        var out = self._body.querySelector('.ws-hdr-out');
        out.textContent = 'Checking…';
        probeResource(location.href, false, function (res) {
          if (!res || !res.ok) { out.textContent = 'Failed: ' + (res && res.error || 'error'); return; }
          var keys = ['content-security-policy', 'strict-transport-security', 'x-frame-options', 'x-content-type-options', 'referrer-policy', 'permissions-policy', 'cross-origin-opener-policy', 'server'];
          var hdr = res.headers || {};
          out.innerHTML = keys.map(function (k) {
            var v = hdr[k];
            var tag = v ? '<span class="wd-tag wd-tag-ok">SET</span>' : '<span class="wd-tag wd-tag-warn">MISSING</span>';
            return '<div class="wd-kv"><div class="wd-k" style="width:130px;">' + esc(k) + '</div><div class="wd-v">' + (v ? esc(v) : tag) + '</div></div>';
          }).join('');
        });
      });
    },
    _renderAudit: function () {
      var issues = { perf: [], a11y: [], seo: [], bp: [] };
      var imgs = Array.prototype.slice.call(document.images || []);
      var missingAlt = imgs.filter(function (i) { return !i.hasAttribute('alt'); }).length;
      if (missingAlt) issues.a11y.push({ lvl: 'warn', msg: missingAlt + ' image(s) missing alt attribute' });
      var noSizeImg = imgs.filter(function (i) { return !i.getAttribute('width') && !i.getAttribute('height'); }).length;
      if (noSizeImg > 2) issues.perf.push({ lvl: 'warn', msg: noSizeImg + ' images missing width/height (CLS risk)' });
      var headScripts = document.querySelectorAll('head script[src]:not([async]):not([defer]):not([type="module"])').length;
      if (headScripts) issues.perf.push({ lvl: 'warn', msg: headScripts + ' render-blocking <script> in <head>' });
      if (!document.documentElement.getAttribute('lang')) issues.a11y.push({ lvl: 'warn', msg: '<html> missing lang attribute' });
      if (!document.title || !document.title.trim()) issues.seo.push({ lvl: 'err', msg: 'Missing <title>' });
      if (!document.querySelector('meta[name="description"]')) issues.seo.push({ lvl: 'warn', msg: 'Missing meta description' });
      if (!document.querySelector('meta[name="viewport"]')) issues.seo.push({ lvl: 'err', msg: 'Missing viewport meta tag' });
      if (document.querySelectorAll('h1').length === 0) issues.seo.push({ lvl: 'warn', msg: 'No <h1> heading found' });
      if (location.protocol !== 'https:') issues.bp.push({ lvl: 'err', msg: 'Page is not served over HTTPS' });
      var badBlank = document.querySelectorAll('a[target="_blank"]:not([rel~="noopener"]):not([rel~="noreferrer"])').length;
      if (badBlank) issues.bp.push({ lvl: 'warn', msg: badBlank + ' target="_blank" link(s) without rel="noopener"' });
      if (document.getElementsByTagName('*').length > 1500) issues.perf.push({ lvl: 'warn', msg: 'Large DOM (' + document.getElementsByTagName('*').length + ' nodes)' });
      var scoreOf = function (arr) {
        var s = 100;
        arr.forEach(function (i) { s -= (i.lvl === 'err' ? 25 : 12); });
        return Math.max(0, s);
      };
      var sc = { perf: scoreOf(issues.perf), a11y: scoreOf(issues.a11y), seo: scoreOf(issues.seo), bp: scoreOf(issues.bp) };
      var cls = function (v) { return v >= 90 ? 'ok' : (v >= 60 ? 'warn' : 'err'); };
      var html = '<div class="wd-card"><div class="wd-card-h">On-Device Page Audit</div><div class="wd-card-b"><div class="wd-grid-2" style="grid-template-columns:repeat(4,1fr);">' +
        '<div><div class="wd-score ' + cls(sc.perf) + '">' + sc.perf + '</div><div class="wd-mlbl" style="text-align:center;">Perf</div></div>' +
        '<div><div class="wd-score ' + cls(sc.a11y) + '">' + sc.a11y + '</div><div class="wd-mlbl" style="text-align:center;">A11y</div></div>' +
        '<div><div class="wd-score ' + cls(sc.seo) + '">' + sc.seo + '</div><div class="wd-mlbl" style="text-align:center;">SEO</div></div>' +
        '<div><div class="wd-score ' + cls(sc.bp) + '">' + sc.bp + '</div><div class="wd-mlbl" style="text-align:center;">Best Pr.</div></div>' +
        '</div></div></div>';
      var cats = [['Performance', issues.perf], ['Accessibility', issues.a11y], ['SEO', issues.seo], ['Best Practices', issues.bp]];
      cats.forEach(function (c) {
        html += '<div class="wd-card"><div class="wd-card-h">' + c[0] + '</div><div class="wd-card-b">' +
          (c[1].length ? c[1].map(function (i) {
            return '<div class="wd-kv"><span class="wd-tag ' + (i.lvl === 'err' ? 'wd-tag-err' : 'wd-tag-warn') + '">' + i.lvl + '</span><div class="wd-v">' + esc(i.msg) + '</div></div>';
          }).join('') : '<div style="color:#10b981;font-size:11px;">All checks passed</div>') +
          '</div></div>';
      });
      this._body.innerHTML = html;
    },
    _renderRecorder: function () {
      var self = this;
      var html = '<div class="wd-bar">' +
        '<button class="wd-btn ' + (recorderOn ? 'wd-btn-dng' : 'wd-btn-pri') + ' wr-tog">' + (recorderOn ? 'Stop Recording' : 'Start Recording') + '</button>' +
        '<button class="wd-btn wr-exp">Copy JS Replay</button>' +
        '<button class="wd-btn wr-clr">Clear</button>' +
        '</div><div class="wd-card"><div class="wd-card-h">Recorded Actions (' + recordedEvents.length + ')</div><div class="wd-card-b">' +
        (recordedEvents.length ? recordedEvents.map(function (ev, i) {
          return '<div class="wd-kv"><span class="wd-tag wd-tag-info">' + (i + 1) + '</span><div class="wd-v">' + esc(ev.type + ' ' + ev.sel + (ev.value ? ' = "' + ev.value + '"' : (ev.text ? ' ("' + ev.text + '")' : ''))) + '</div></div>';
        }).join('') : '<div class="wd-empty">Tap Start Recording, interact with the page, then return here to copy a JS replay script.</div>') +
        '</div></div>';
      this._body.innerHTML = html;
      this._body.querySelector('.wr-tog').addEventListener('click', function () {
        recorderOn = !recorderOn;
        self._toast(recorderOn ? 'Recording started' : 'Recording stopped');
        self._renderRecorder();
      });
      this._body.querySelector('.wr-clr').addEventListener('click', function () {
        recordedEvents = [];
        self._renderRecorder();
      });
      this._body.querySelector('.wr-exp').addEventListener('click', function () {
        var code = ['// Recorded on ' + location.href, '(async () => {'].concat(recordedEvents.map(function (e) {
          var s = JSON.stringify(e.sel);
          if (e.type === 'click') return '  document.querySelector(' + s + ')?.click();';
          if (e.type === 'input') return '  { const el = document.querySelector(' + s + '); if (el) { el.value = ' + JSON.stringify(e.value || '') + '; el.dispatchEvent(new Event("input", { bubbles: true })); } }';
          return '  document.querySelector(' + s + ')?.submit();';
        })).concat(['})();']).join('\n');
        copyStr(code, self._toast);
      });
    },
    _renderRendering: function () {
      var self = this;
      this._body.innerHTML =
        '<div class="wd-card"><div class="wd-card-h">Rendering Debug Toggles</div><div class="wd-card-b">' +
        '<div class="wd-bar wd-wrap-bar" style="background:transparent;border:none;padding:0;">' +
        '<button class="wd-pill ' + (renderState.borders ? 'on' : '') + '" data-rt="borders">Layout borders</button>' +
        '<button class="wd-pill ' + (renderState.missingAlt ? 'on' : '') + '" data-rt="missingAlt">Missing alt</button>' +
        '<button class="wd-pill ' + (renderState.pauseAnim ? 'on' : '') + '" data-rt="pauseAnim">Pause animations</button>' +
        '<button class="wd-pill ' + (renderState.hideImgs ? 'on' : '') + '" data-rt="hideImgs">Hide images</button>' +
        '</div>' +
        '<div style="margin-top:10px;font-size:11px;opacity:.72;margin-bottom:5px;">Color vision simulation</div>' +
        '<div class="wd-bar wd-wrap-bar" style="background:transparent;border:none;padding:0;">' +
        [['none', 'Normal'], ['gray', 'Grayscale'], ['deuter', 'Deuteranopia'], ['protan', 'Protanopia'], ['tritan', 'Tritanopia'], ['invert', 'Invert']].map(function (f) {
          return '<button class="wd-pill ' + (renderState.filter === f[0] ? 'on' : '') + '" data-rf="' + f[0] + '">' + f[1] + '</button>';
        }).join('') +
        '</div></div></div>';
      this._body.querySelectorAll('[data-rt]').forEach(function (btn) {
        btn.addEventListener('click', function () {
          var k = btn.getAttribute('data-rt');
          renderState[k] = !renderState[k];
          applyRenderTweaks();
          self._renderRendering();
        });
      });
      this._body.querySelectorAll('[data-rf]').forEach(function (btn) {
        btn.addEventListener('click', function () {
          renderState.filter = btn.getAttribute('data-rf');
          applyRenderTweaks();
          self._renderRendering();
        });
      });
    },
    _renderSensors: function () {
      var self = this;
      this._body.innerHTML =
        '<div class="wd-card"><div class="wd-card-h">Viewport &amp; Device</div><div class="wd-card-b">' +
        '<div class="wd-kv"><div class="wd-k">Viewport</div><div class="wd-v">' + window.innerWidth + ' &times; ' + window.innerHeight + ' (DPR ' + window.devicePixelRatio + ')</div></div>' +
        '<div class="wd-kv"><div class="wd-k">Online</div><div class="wd-v">' + navigator.onLine + '</div></div>' +
        '<div class="wd-kv"><div class="wd-k">Touch points</div><div class="wd-v">' + (navigator.maxTouchPoints || 0) + '</div></div>' +
        '</div></div>' +
        '<div class="wd-card"><div class="wd-card-h">Geolocation Override</div><div class="wd-card-b">' +
        '<div style="font-size:11px;margin-bottom:6px;">Active: <b>' + (geoMock ? (geoMock.lat + ', ' + geoMock.lng) : 'Real device GPS') + '</b></div>' +
        '<div class="wd-bar wd-wrap-bar" style="background:transparent;border:none;padding:0;margin-bottom:8px;">' +
        [['Tokyo', 35.6762, 139.6503], ['New York', 40.7128, -74.0060], ['London', 51.5074, -0.1278], ['Delhi', 28.6139, 77.2090], ['Sydney', -33.8688, 151.2093]].map(function (c) {
          return '<button class="wd-pill" data-geo="' + c[1] + ',' + c[2] + '">' + c[0] + '</button>';
        }).join('') +
        '<button class="wd-pill wd-btn-dng" data-geo="reset">Reset</button>' +
        '</div>' +
        '<div style="display:flex;gap:5px;">' +
        '<input class="wd-input wg-lat" placeholder="Lat" value="' + (geoMock ? geoMock.lat : '') + '" />' +
        '<input class="wd-input wg-lng" placeholder="Lng" value="' + (geoMock ? geoMock.lng : '') + '" />' +
        '<button class="wd-btn wd-btn-pri wg-set">Apply</button>' +
        '</div></div></div>';
      this._body.querySelectorAll('[data-geo]').forEach(function (b) {
        b.addEventListener('click', function () {
          var v = b.getAttribute('data-geo');
          if (v === 'reset') { applyGeoMock(null, null); self._toast('GPS reset'); }
          else { var p = v.split(','); applyGeoMock(+p[0], +p[1]); self._toast('GPS mocked'); }
          self._renderSensors();
        });
      });
      this._body.querySelector('.wg-set').addEventListener('click', function () {
        var lat = parseFloat(self._body.querySelector('.wg-lat').value);
        var lng = parseFloat(self._body.querySelector('.wg-lng').value);
        if (isNaN(lat) || isNaN(lng)) { self._toast('Invalid coords'); return; }
        applyGeoMock(lat, lng);
        self._toast('GPS set to ' + lat + ', ' + lng);
        self._renderSensors();
      });
    }
  };

  window.__webeeDevToolsSuite = [netTool, stylesTool, appTool, perfTool, extrasTool];
  window.__webeeSuiteRegistered = true;
})();
