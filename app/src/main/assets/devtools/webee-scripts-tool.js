(function () {
  if (window.__webeeScriptsToolRegistered) return;

  var pendingFetches = {};
  var fetchSeq = 0;

  // Global callback invoked from Kotlin on Dispatchers.Main
  window.__webeeOnScriptFetched = function (reqId, payloadStr) {
    var cb = pendingFetches[reqId];
    if (!cb) return;
    delete pendingFetches[reqId];
    try {
      var payload = typeof payloadStr === 'string' ? JSON.parse(payloadStr) : payloadStr;
      cb(payload);
    } catch (e) {
      cb({ ok: false, error: 'Invalid bridge response' });
    }
  };

  function nativeFetch(url, cb) {
    if (window.__webeeDevTools && typeof window.__webeeDevTools.fetchScript === 'function') {
      var reqId = 'ws_' + (++fetchSeq) + '_' + Date.now();
      pendingFetches[reqId] = cb;
      try {
        window.__webeeDevTools.fetchScript(url, reqId);
        // Safety timeout so UI never hangs
        setTimeout(function () {
          if (pendingFetches[reqId]) {
            delete pendingFetches[reqId];
            cb({ ok: false, error: 'Timed out fetching script' });
          }
        }, 15000);
        return;
      } catch (e) {
        delete pendingFetches[reqId];
      }
    }
    // Fallback to browser fetch (subject to CORS)
    fetch(url, { credentials: 'include' })
      .then(function (r) {
        if (!r.ok) throw new Error('HTTP ' + r.status);
        return r.text().then(function (txt) {
          cb({ ok: true, code: txt, status: r.status, contentType: r.headers.get('content-type') || '', truncated: false });
        });
      })
      .catch(function (err) {
        cb({ ok: false, error: String(err && err.message ? err.message : err) });
      });
  }

  function escapeHtml(s) {
    return String(s)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function formatBytes(n) {
    if (!n || n <= 0) return '0 B';
    if (n < 1024) return n + ' B';
    if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB';
    return (n / (1024 * 1024)).toFixed(2) + ' MB';
  }

  function shortNameFromUrl(url) {
    try {
      var u = new URL(url, location.href);
      var path = u.pathname || '/';
      var parts = path.split('/').filter(Boolean);
      var name = parts.length ? parts[parts.length - 1] : u.hostname;
      if (u.search && u.search.length <= 24) name += u.search;
      return name || url;
    } catch (e) {
      return url;
    }
  }

  function originFromUrl(url) {
    try {
      var u = new URL(url, location.href);
      var isSame = u.origin === location.origin;
      return (isSame ? '' : u.hostname + ' · ') + (u.pathname || '/');
    } catch (e) {
      return url;
    }
  }

  function looksLikeScriptResource(entry) {
    if (!entry || !entry.name) return false;
    var url = entry.name;
    if (!/^https?:/i.test(url)) return false;
    if (entry.initiatorType === 'script') return true;
    var ct = (entry.contentType || '').toLowerCase();
    if (ct.indexOf('javascript') !== -1 || ct.indexOf('ecmascript') !== -1) return true;
    var clean = url.split('?')[0].split('#')[0].toLowerCase();
    return /\.(m?js|cjs|jsx|ts|tsx)$/.test(clean);
  }

  function copyText(text, done) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(function () { done(true); }).catch(function () {
        fallbackCopy(text, done);
      });
    } else {
      fallbackCopy(text, done);
    }
  }

  function fallbackCopy(text, done) {
    try {
      var ta = document.createElement('textarea');
      ta.value = text;
      ta.style.position = 'fixed';
      ta.style.opacity = '0';
      ta.style.left = '-9999px';
      document.body.appendChild(ta);
      ta.select();
      var ok = document.execCommand('copy');
      document.body.removeChild(ta);
      done(ok);
    } catch (e) {
      done(false);
    }
  }

  // Lightweight JS pretty-printer (handles strings, template literals, comments, braces & semicolons)
  function beautifyJs(code) {
    if (!code || code.length > 260000) return code;
    var out = '';
    var indent = 0;
    var len = code.length;
    var inStr = null; // "'", '"', '`'
    var inLineComment = false;
    var inBlockComment = false;
    var parenDepth = 0;
    var lineStart = true;

    function addNewline() {
      // trim trailing spaces on current line
      while (out.length && out[out.length - 1] === ' ') out = out.slice(0, -1);
      if (out.length && out[out.length - 1] !== '\n') out += '\n';
      lineStart = true;
    }

    function ensureIndent() {
      if (lineStart) {
        if (indent > 0) out += '  '.repeat(Math.min(indent, 24));
        lineStart = false;
      }
    }

    for (var i = 0; i < len; i++) {
      var ch = code[i];
      var next = i + 1 < len ? code[i + 1] : '';

      if (inLineComment) {
        out += ch;
        if (ch === '\n') { inLineComment = false; lineStart = true; }
        continue;
      }
      if (inBlockComment) {
        out += ch;
        if (ch === '*' && next === '/') {
          out += '/';
          i++;
          inBlockComment = false;
        }
        continue;
      }
      if (inStr) {
        out += ch;
        if (ch === '\\' && next) {
          out += next;
          i++;
          continue;
        }
        if (ch === inStr) inStr = null;
        if (ch === '\n') lineStart = false;
        continue;
      }

      if (ch === '/' && next === '/') {
        ensureIndent();
        out += '//';
        i++;
        inLineComment = true;
        continue;
      }
      if (ch === '/' && next === '*') {
        ensureIndent();
        out += '/*';
        i++;
        inBlockComment = true;
        continue;
      }
      if (ch === "'" || ch === '"' || ch === '`') {
        ensureIndent();
        out += ch;
        inStr = ch;
        continue;
      }
      if (ch === '\r') continue;
      if (ch === '\n') {
        addNewline();
        continue;
      }
      if (ch === ' ' || ch === '\t') {
        if (!lineStart && out.length && out[out.length - 1] !== ' ' && out[out.length - 1] !== '\n') {
          out += ' ';
        }
        continue;
      }
      if (ch === '(') {
        parenDepth++;
        ensureIndent();
        out += ch;
        continue;
      }
      if (ch === ')') {
        parenDepth = Math.max(0, parenDepth - 1);
        ensureIndent();
        out += ch;
        continue;
      }
      if (ch === '{') {
        ensureIndent();
        if (out.length && out[out.length - 1] !== ' ' && out[out.length - 1] !== '\n' && out[out.length - 1] !== '(' && out[out.length - 1] !== '{') {
          out += ' ';
        }
        out += '{';
        if (next !== '}') {
          indent++;
          addNewline();
        }
        continue;
      }
      if (ch === '}') {
        var prevNonWs = '';
        for (var k = out.length - 1; k >= 0; k--) {
          if (out[k] !== ' ' && out[k] !== '\n' && out[k] !== '\t') { prevNonWs = out[k]; break; }
        }
        if (prevNonWs !== '{') {
          indent = Math.max(0, indent - 1);
          addNewline();
        }
        ensureIndent();
        out += '}';
        if (next && next !== ';' && next !== ',' && next !== ')' && next !== '}' && next !== ' ' && next !== '\n') {
          addNewline();
        }
        continue;
      }
      if (ch === ';') {
        ensureIndent();
        out += ';';
        if (parenDepth === 0) addNewline();
        else out += ' ';
        continue;
      }
      if (ch === ',') {
        ensureIndent();
        out += ',';
        if (next && next !== ' ' && next !== '\n') out += ' ';
        continue;
      }
      ensureIndent();
      out += ch;
    }
    return out;
  }

  var JS_KEYWORDS = new Set([
    'async', 'await', 'break', 'case', 'catch', 'class', 'const', 'continue', 'debugger',
    'default', 'delete', 'do', 'else', 'export', 'extends', 'false', 'finally', 'for',
    'from', 'function', 'if', 'import', 'in', 'instanceof', 'let', 'new', 'null', 'of',
    'return', 'static', 'super', 'switch', 'this', 'throw', 'true', 'try', 'typeof',
    'undefined', 'var', 'void', 'while', 'with', 'yield', 'as', 'get', 'set', 'globalThis',
    'window', 'document', 'console', 'JSON', 'Math', 'Promise', 'Array', 'Object', 'Error'
  ]);

  // Safe single-pass JS tokenizer producing highlighted HTML (uses Eruda theme CSS vars)
  function highlightJsLine(line) {
    var html = '';
    var i = 0;
    var n = line.length;
    while (i < n) {
      var ch = line[i];
      var next = i + 1 < n ? line[i + 1] : '';

      // Single-line comment
      if (ch === '/' && next === '/') {
        html += '<span class="ws-com">' + escapeHtml(line.slice(i)) + '</span>';
        break;
      }
      // Block comment (single-line fragment)
      if (ch === '/' && next === '*') {
        var endBc = line.indexOf('*/', i + 2);
        var tok = endBc === -1 ? line.slice(i) : line.slice(i, endBc + 2);
        html += '<span class="ws-com">' + escapeHtml(tok) + '</span>';
        i += tok.length;
        continue;
      }
      // Strings & template literals
      if (ch === "'" || ch === '"' || ch === '`') {
        var j = i + 1;
        while (j < n) {
          if (line[j] === '\\') { j += 2; continue; }
          if (line[j] === ch) { j++; break; }
          j++;
        }
        html += '<span class="ws-str">' + escapeHtml(line.slice(i, j)) + '</span>';
        i = j;
        continue;
      }
      // Numbers
      if ((ch >= '0' && ch <= '9') && (i === 0 || !/[A-Za-z0-9_$]/.test(line[i - 1]))) {
        var jNum = i + 1;
        while (jNum < n && /[0-9a-fA-FxXbBoO._eE+-]/.test(line[jNum])) {
          if ((line[jNum] === '+' || line[jNum] === '-') && line[jNum - 1] !== 'e' && line[jNum - 1] !== 'E') break;
          jNum++;
        }
        html += '<span class="ws-num">' + escapeHtml(line.slice(i, jNum)) + '</span>';
        i = jNum;
        continue;
      }
      // Identifiers & keywords
      if (/[A-Za-z_$]/.test(ch)) {
        var jId = i + 1;
        while (jId < n && /[A-Za-z0-9_$]/.test(line[jId])) jId++;
        var word = line.slice(i, jId);
        if (JS_KEYWORDS.has(word)) {
          html += '<span class="ws-kw">' + escapeHtml(word) + '</span>';
        } else {
          var after = line[jId];
          if (after === '(') {
            html += '<span class="ws-fn">' + escapeHtml(word) + '</span>';
          } else {
            html += escapeHtml(word);
          }
        }
        i = jId;
        continue;
      }
      // Operators & punctuation
      if ('=+-*/%!&|<>?:;,.()[]{}'.indexOf(ch) !== -1) {
        html += '<span class="ws-op">' + escapeHtml(ch) + '</span>';
        i++;
        continue;
      }
      html += escapeHtml(ch);
      i++;
    }
    return html;
  }

  function applyQueryHighlight(html, rawLine, queryLower, isCurrentLine) {
    if (!queryLower) return html;
    var idx = rawLine.toLowerCase().indexOf(queryLower);
    if (idx === -1) return html;
    // Safely highlight matches on plain escaped line when searching so HTML tags never get broken
    var out = '';
    var lower = rawLine.toLowerCase();
    var pos = 0;
    var qLen = queryLower.length;
    var cls = isCurrentLine ? 'ws-hit ws-hit-active' : 'ws-hit';
    while (true) {
      var found = lower.indexOf(queryLower, pos);
      if (found === -1) {
        out += escapeHtml(rawLine.slice(pos));
        break;
      }
      out += escapeHtml(rawLine.slice(pos, found));
      out += '<mark class="' + cls + '">' + escapeHtml(rawLine.slice(found, found + qLen)) + '</mark>';
      pos = found + qLen;
    }
    return out;
  }

  var CSS = [
    '.ws-root{position:absolute;inset:0;display:flex;flex-direction:column;background:var(--background);color:var(--foreground);font-size:12px;overflow:hidden;font-family:ui-monospace,SFMono-Regular,Menlo,Monaco,Consolas,monospace;}',
    '.ws-bar{display:flex;align-items:center;gap:6px;padding:6px 8px;background:var(--darker-background);border-bottom:1px solid var(--border);flex-shrink:0;}',
    '.ws-input{flex:1;min-width:0;height:28px;padding:0 8px;border:1px solid var(--border);border-radius:6px;background:var(--background);color:var(--foreground);font-size:12px;outline:none;font-family:system-ui,-apple-system,sans-serif;}',
    '.ws-input:focus{border-color:var(--accent);}',
    '.ws-btn{height:28px;padding:0 9px;border:1px solid var(--border);border-radius:6px;background:var(--background);color:var(--foreground);font-size:11px;font-family:system-ui,-apple-system,sans-serif;cursor:pointer;white-space:nowrap;flex-shrink:0;display:inline-flex;align-items:center;gap:4px;}',
    '.ws-btn:active{background:var(--contrast);}',
    '.ws-btn-active{background:var(--accent);color:#fff;border-color:var(--accent);}',
    '.ws-summary{padding:4px 10px;font-size:11px;color:var(--foreground);opacity:.72;background:var(--darker-background);border-bottom:1px solid var(--border);font-family:system-ui,-apple-system,sans-serif;display:flex;align-items:center;justify-content:space-between;flex-shrink:0;}',
    '.ws-list{flex:1;overflow-y:auto;-webkit-overflow-scrolling:touch;}',
    '.ws-item{display:flex;align-items:center;gap:8px;padding:9px 10px;border-bottom:1px solid var(--border);cursor:pointer;font-family:system-ui,-apple-system,sans-serif;}',
    '.ws-item:active{background:var(--contrast);}',
    '.ws-badge{font-size:10px;font-weight:700;padding:2px 5px;border-radius:4px;flex-shrink:0;font-family:ui-monospace,monospace;}',
    '.ws-badge-ext{background:rgba(59,130,246,.18);color:var(--link-color,#4f9cf9);}',
    '.ws-badge-inl{background:rgba(245,158,11,.18);color:#f59e0b;}',
    '.ws-badge-dyn{background:rgba(16,185,129,.18);color:#10b981;}',
    '.ws-badge-json{background:rgba(168,85,247,.18);color:#a855f7;}',
    '.ws-meta{flex:1;min-width:0;}',
    '.ws-name{font-size:12px;font-weight:600;color:var(--foreground);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}',
    '.ws-sub{font-size:10px;color:var(--foreground);opacity:.6;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;margin-top:2px;}',
    '.ws-snippet{font-size:10px;margin-top:3px;color:var(--string-color,#10b981);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-family:ui-monospace,monospace;}',
    '.ws-size{font-size:10px;opacity:.65;flex-shrink:0;font-family:ui-monospace,monospace;}',
    '.ws-empty{padding:28px 16px;text-align:center;opacity:.65;font-family:system-ui,-apple-system,sans-serif;font-size:12px;}',
    '.ws-viewer{position:absolute;inset:0;display:none;flex-direction:column;background:var(--background);z-index:2;}',
    '.ws-viewer.open{display:flex;}',
    '.ws-vtitle{flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:12px;font-weight:600;font-family:system-ui,-apple-system,sans-serif;}',
    '.ws-vurl{padding:4px 10px;font-size:10px;opacity:.68;background:var(--darker-background);border-bottom:1px solid var(--border);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;cursor:pointer;flex-shrink:0;}',
    '.ws-notice{padding:5px 10px;font-size:11px;background:var(--console-warn-background,rgba(245,158,11,.15));color:var(--console-warn-foreground,#f59e0b);border-bottom:1px solid var(--border);font-family:system-ui,-apple-system,sans-serif;flex-shrink:0;}',
    '.ws-code-wrap{flex:1;overflow:auto;-webkit-overflow-scrolling:touch;padding:6px 0 24px 0;}',
    '.ws-table{display:table;width:100%;border-collapse:collapse;}',
    '.ws-row{display:table-row;}',
    '.ws-row.ws-row-hit{background:rgba(245,158,11,.10);}',
    '.ws-row.ws-row-cur{background:rgba(245,158,11,.24);}',
    '.ws-ln{display:table-cell;user-select:none;text-align:right;padding:0 8px 0 8px;color:var(--foreground);opacity:.4;font-size:11px;line-height:1.5;vertical-align:top;width:1%;white-space:nowrap;border-right:1px solid var(--border);}',
    '.ws-code{display:table-cell;padding:0 10px;font-size:11px;line-height:1.5;white-space:pre;vertical-align:top;color:var(--foreground);}',
    '.ws-code-wrap.wrap .ws-code{white-space:pre-wrap;word-break:break-word;}',
    '.ws-kw{color:var(--keyword-color,#c792ea);font-weight:500;}',
    '.ws-str{color:var(--string-color,#c3e88d);}',
    '.ws-num{color:var(--number-color,#f78c6c);}',
    '.ws-com{color:var(--comment-color,#676e95);font-style:italic;}',
    '.ws-fn{color:var(--function-color,#82aaff);}',
    '.ws-op{color:var(--operator-color,#89ddff);}',
    '.ws-hit{background:rgba(250,204,21,.35);color:inherit;border-radius:2px;padding:0 1px;}',
    '.ws-hit-active{background:#f59e0b;color:#000;}',
    '.ws-match-cnt{font-size:11px;opacity:.75;white-space:nowrap;flex-shrink:0;font-family:ui-monospace,monospace;}',
    '.ws-toast{position:absolute;bottom:14px;left:50%;transform:translateX(-50%);padding:6px 12px;border-radius:16px;background:var(--accent);color:#fff;font-size:11px;font-family:system-ui,-apple-system,sans-serif;pointer-events:none;opacity:0;transition:opacity .18s;z-index:10;}',
    '.ws-toast.show{opacity:1;}',
    '.ws-err{padding:16px;color:var(--console-error-foreground,#ef4444);font-family:system-ui,-apple-system,sans-serif;font-size:12px;}',
    '.ws-plain{margin:0;padding:0 10px 24px 10px;font-size:11px;line-height:1.5;white-space:pre;color:var(--foreground);}',
    '.ws-code-wrap.wrap .ws-plain{white-space:pre-wrap;word-break:break-word;}'
  ].join('\n');

  window.__webeeScriptsTool = {
    name: 'scripts',
    init: function ($el) {
      this._$el = $el;
      var root = $el.get(0);
      this._scripts = [];
      this._cache = {};
      this._active = null;
      this._pretty = false;
      this._wrap = false;
      this._findMatches = [];
      this._findIndex = -1;
      this._toastTimer = null;

      root.innerHTML = [
        '<style>' + CSS + '</style>',
        '<div class="ws-root">',
        '  <div class="ws-bar">',
        '    <input class="ws-input ws-filter" type="search" placeholder="Filter scripts or search code..." />',
        '    <button class="ws-btn ws-fetch-all" title="Load all external scripts">Fetch all</button>',
        '    <button class="ws-btn ws-refresh" title="Rescan page scripts">Scan</button>',
        '  </div>',
        '  <div class="ws-summary"><span class="ws-count">0 scripts</span><span class="ws-status"></span></div>',
        '  <div class="ws-list"></div>',
        '  <div class="ws-viewer">',
        '    <div class="ws-bar">',
        '      <button class="ws-btn ws-back">&larr;</button>',
        '      <div class="ws-vtitle"></div>',
        '      <button class="ws-btn ws-map-btn" style="display:none" title="Load source map (.map)">.map</button>',
        '      <button class="ws-btn ws-pretty" title="Pretty print minified JS">{ }</button>',
        '      <button class="ws-btn ws-wrap-btn" title="Toggle line wrap">Wrap</button>',
        '      <button class="ws-btn ws-copy">Copy</button>',
        '    </div>',
        '    <div class="ws-vurl" title="Tap to copy URL"></div>',
        '    <div class="ws-bar">',
        '      <input class="ws-input ws-find" type="search" placeholder="Find in script..." />',
        '      <span class="ws-match-cnt"></span>',
        '      <button class="ws-btn ws-prev">&uarr;</button>',
        '      <button class="ws-btn ws-next">&darr;</button>',
        '    </div>',
        '    <div class="ws-notice" style="display:none"></div>',
        '    <div class="ws-code-wrap"></div>',
        '  </div>',
        '  <div class="ws-toast"></div>',
        '</div>'
      ].join('');

      var self = this;
      this._r = root.querySelector('.ws-root');
      this._filterEl = root.querySelector('.ws-filter');
      this._fetchAllBtn = root.querySelector('.ws-fetch-all');
      this._refreshBtn = root.querySelector('.ws-refresh');
      this._countEl = root.querySelector('.ws-count');
      this._statusEl = root.querySelector('.ws-status');
      this._listEl = root.querySelector('.ws-list');
      this._viewerEl = root.querySelector('.ws-viewer');
      this._vTitleEl = root.querySelector('.ws-vtitle');
      this._vUrlEl = root.querySelector('.ws-vurl');
      this._mapBtn = root.querySelector('.ws-map-btn');
      this._prettyBtn = root.querySelector('.ws-pretty');
      this._wrapBtn = root.querySelector('.ws-wrap-btn');
      this._copyBtn = root.querySelector('.ws-copy');
      this._findEl = root.querySelector('.ws-find');
      this._matchCntEl = root.querySelector('.ws-match-cnt');
      this._noticeEl = root.querySelector('.ws-notice');
      this._codeWrapEl = root.querySelector('.ws-code-wrap');
      this._toastEl = root.querySelector('.ws-toast');

      this._filterEl.addEventListener('input', function () { self._renderList(); });
      this._refreshBtn.addEventListener('click', function () { self._scan(true); });
      this._fetchAllBtn.addEventListener('click', function () { self._fetchAll(); });
      root.querySelector('.ws-back').addEventListener('click', function () { self._closeViewer(); });
      this._prettyBtn.addEventListener('click', function () {
        self._pretty = !self._pretty;
        self._prettyBtn.classList.toggle('ws-btn-active', self._pretty);
        self._renderCode();
      });
      this._mapBtn.addEventListener('click', function () { self._loadSourceMap(); });
      this._wrapBtn.addEventListener('click', function () {
        self._wrap = !self._wrap;
        self._wrapBtn.classList.toggle('ws-btn-active', self._wrap);
        self._codeWrapEl.classList.toggle('wrap', self._wrap);
      });
      this._copyBtn.addEventListener('click', function () {
        if (!self._active || self._active.code == null) return;
        copyText(self._renderedText || self._active.code, function (ok) {
          self._toast(ok ? 'Copied script' : 'Copy failed');
        });
      });
      this._vUrlEl.addEventListener('click', function () {
        if (!self._active) return;
        copyText(self._active.url || self._active.label, function (ok) {
          self._toast(ok ? 'Copied URL' : 'Copy failed');
        });
      });
      var findTimer = null;
      this._findEl.addEventListener('input', function () {
        clearTimeout(findTimer);
        findTimer = setTimeout(function () { self._renderCode(true); }, 140);
      });
      root.querySelector('.ws-prev').addEventListener('click', function () { self._stepMatch(-1); });
      root.querySelector('.ws-next').addEventListener('click', function () { self._stepMatch(1); });

      this._scan(false);
    },
    show: function () {
      this._$el.show();
      if (!this._scripts.length) this._scan(false);
      return this;
    },
    hide: function () {
      this._$el.hide();
      return this;
    },
    destroy: function () {
      this._$el.remove();
    },
    _toast: function (msg) {
      var el = this._toastEl;
      el.textContent = msg;
      el.classList.add('show');
      clearTimeout(this._toastTimer);
      this._toastTimer = setTimeout(function () { el.classList.remove('show'); }, 1400);
    },
    _scan: function (showToast) {
      var seen = {};
      var list = [];
      var self = this;

      var scriptNodes = document.querySelectorAll('script');
      var inlineIdx = 0;
      for (var i = 0; i < scriptNodes.length; i++) {
        var el = scriptNodes[i];
        var rawSrc = el.getAttribute('src');
        var typeAttr = (el.getAttribute('type') || '').trim().toLowerCase();
        var isJson = typeAttr.indexOf('json') !== -1 || typeAttr === 'importmap' || typeAttr === 'speculationrules';
        if (rawSrc) {
          var abs = rawSrc;
          try { abs = new URL(rawSrc, location.href).href; } catch (e) {}
          if (seen[abs]) continue;
          seen[abs] = true;
          var cached = this._cache[abs];
          list.push({
            id: 'ext_' + list.length,
            kind: isJson ? 'json' : 'ext',
            label: shortNameFromUrl(abs),
            sub: originFromUrl(abs),
            url: abs,
            type: typeAttr || 'classic',
            code: cached ? cached.code : null,
            truncated: cached ? cached.truncated : false,
            error: cached ? cached.error : null,
            size: cached && cached.code ? cached.code.length : 0
          });
        } else {
          var txt = el.textContent || '';
          if (!txt.trim()) continue;
          inlineIdx++;
          var idTag = el.id ? (' #' + el.id) : (' #' + inlineIdx);
          var kindLabel = isJson ? typeAttr : (typeAttr === 'module' ? 'module' : 'inline');
          list.push({
            id: 'inl_' + inlineIdx,
            kind: isJson ? 'json' : 'inl',
            label: (isJson ? 'data' : 'inline') + idTag + ' (' + kindLabel + ')',
            sub: location.hostname + ' · embedded <script>',
            url: location.href + '#inline-script-' + inlineIdx,
            type: typeAttr || 'classic',
            code: txt,
            truncated: false,
            error: null,
            size: txt.length
          });
        }
      }

      // Dynamic & lazy-loaded scripts via Resource Timing API
      if (window.performance && performance.getEntriesByType) {
        var entries = performance.getEntriesByType('resource') || [];
        for (var j = 0; j < entries.length; j++) {
          var ent = entries[j];
          if (!looksLikeScriptResource(ent)) continue;
          var rUrl = ent.name;
          if (seen[rUrl]) continue;
          seen[rUrl] = true;
          var rCached = this._cache[rUrl];
          var perfSize = rCached && rCached.code ? rCached.code.length : (ent.decodedBodySize || ent.transferSize || 0);
          list.push({
            id: 'dyn_' + list.length,
            kind: 'dyn',
            label: shortNameFromUrl(rUrl),
            sub: originFromUrl(rUrl) + ' · dynamic',
            url: rUrl,
            type: 'resource',
            code: rCached ? rCached.code : null,
            truncated: rCached ? rCached.truncated : false,
            error: rCached ? rCached.error : null,
            size: perfSize
          });
        }
      }

      this._scripts = list;
      this._renderList();
      if (showToast) this._toast('Found ' + list.length + ' scripts');
    },
    _fetchAll: function () {
      var self = this;
      var queue = this._scripts.filter(function (s) { return s.kind !== 'inl' && s.code == null && /^https?:/i.test(s.url); });
      if (!queue.length) {
        this._toast('All scripts already loaded');
        return;
      }
      var total = queue.length;
      var done = 0;
      this._fetchAllBtn.disabled = true;
      this._statusEl.textContent = 'Loading 0/' + total + '…';

      function next() {
        if (!queue.length) {
          self._fetchAllBtn.disabled = false;
          self._statusEl.textContent = 'Loaded ' + done + '/' + total;
          self._renderList();
          self._toast('Loaded ' + done + ' scripts');
          return;
        }
        var batch = queue.splice(0, 4);
        var rem = batch.length;
        batch.forEach(function (item) {
          self._ensureCode(item, function () {
            done++;
            rem--;
            self._statusEl.textContent = 'Loading ' + done + '/' + total + '…';
            if (rem === 0) {
              self._renderList();
              next();
            }
          });
        });
      }
      next();
    },
    _ensureCode: function (item, cb) {
      var self = this;
      if (item.code != null) { cb(item); return; }
      if (!/^https?:/i.test(item.url)) {
        item.error = 'Unsupported URL scheme';
        cb(item);
        return;
      }
      nativeFetch(item.url, function (res) {
        if (res && res.ok) {
          item.code = res.code || '';
          item.size = item.code.length;
          item.truncated = !!res.truncated;
          item.error = null;
          self._cache[item.url] = { code: item.code, truncated: item.truncated, error: null };
        } else {
          item.error = (res && res.error) ? res.error : 'Failed to load script';
          self._cache[item.url] = { code: null, truncated: false, error: item.error };
        }
        cb(item);
      });
    },
    _renderList: function () {
      var self = this;
      var q = (this._filterEl.value || '').trim().toLowerCase();
      var extCnt = 0, inlCnt = 0, dynCnt = 0;
      this._scripts.forEach(function (s) {
        if (s.kind === 'inl') inlCnt++;
        else if (s.kind === 'dyn') dynCnt++;
        else extCnt++;
      });
      this._countEl.textContent = extCnt + ' external · ' + dynCnt + ' dynamic · ' + inlCnt + ' inline';

      var filtered = [];
      this._scripts.forEach(function (s) {
        if (!q) { filtered.push({ item: s, snippet: '' }); return; }
        var nameHit = s.label.toLowerCase().indexOf(q) !== -1 || s.url.toLowerCase().indexOf(q) !== -1;
        var snippet = '';
        if (s.code != null) {
          var ci = s.code.toLowerCase().indexOf(q);
          if (ci !== -1) {
            var start = Math.max(0, ci - 24);
            snippet = s.code.slice(start, Math.min(s.code.length, ci + q.length + 48)).replace(/\s+/g, ' ');
          }
        }
        if (nameHit || snippet) filtered.push({ item: s, snippet: snippet });
      });

      if (!filtered.length) {
        this._listEl.innerHTML = '<div class="ws-empty">' + (q ? 'No matching scripts. Tap <b>Fetch all</b> to search inside external JS files.' : 'No JavaScript detected on this page. Tap <b>Scan</b> to refresh.') + '</div>';
        return;
      }

      var frag = document.createDocumentFragment();
      filtered.forEach(function (entry) {
        var s = entry.item;
        var row = document.createElement('div');
        row.className = 'ws-item';
        var bCls = s.kind === 'inl' ? 'ws-badge-inl' : (s.kind === 'dyn' ? 'ws-badge-dyn' : (s.kind === 'json' ? 'ws-badge-json' : 'ws-badge-ext'));
        var bTxt = s.kind === 'inl' ? 'INL' : (s.kind === 'dyn' ? 'DYN' : (s.kind === 'json' ? 'JSON' : 'JS'));
        var sizeTxt = s.size ? formatBytes(s.size) : (s.code == null ? 'load' : '0 B');
        row.innerHTML =
          '<span class="ws-badge ' + bCls + '">' + bTxt + '</span>' +
          '<div class="ws-meta">' +
          '<div class="ws-name">' + escapeHtml(s.label) + '</div>' +
          '<div class="ws-sub">' + escapeHtml(s.sub) + (s.error ? ' · error' : '') + '</div>' +
          (entry.snippet ? '<div class="ws-snippet">' + escapeHtml(entry.snippet) + '</div>' : '') +
          '</div>' +
          '<span class="ws-size">' + escapeHtml(sizeTxt) + '</span>';
        row.addEventListener('click', function () { self._openScript(s); });
        frag.appendChild(row);
      });
      this._listEl.innerHTML = '';
      this._listEl.appendChild(frag);
    },
    _openScript: function (item) {
      var self = this;
      this._active = item;
      this._pretty = false;
      this._prettyBtn.classList.remove('ws-btn-active');
      this._findEl.value = (this._filterEl.value || '').trim();
      this._vTitleEl.textContent = item.label;
      this._vUrlEl.textContent = item.url || item.label;
      this._mapBtn.style.display = 'none';
      this._sourceMapEntries = null;
      this._noticeEl.style.display = 'none';
      this._matchCntEl.textContent = '';
      this._viewerEl.classList.add('open');

      if (item.code != null) {
        this._renderCode(true);
        return;
      }
      this._codeWrapEl.innerHTML = '<div class="ws-empty">Loading script source…</div>';
      this._ensureCode(item, function (updated) {
        if (self._active !== updated) return;
        if (updated.error && updated.code == null) {
          self._codeWrapEl.innerHTML = '<div class="ws-err">Could not load script: ' + escapeHtml(updated.error) + '</div>';
          return;
        }
        self._renderCode(true);
        self._renderList();
      });
    },
    _closeViewer: function () {
      this._active = null;
      this._viewerEl.classList.remove('open');
      this._codeWrapEl.innerHTML = '';
    },
    _renderCode: function (jumpFirst) {
      var item = this._active;
      if (!item || item.code == null) return;
      var raw = item.code;
      // Detect //# sourceMappingURL=... directive for original source inspection
      var smMatch = /\/\/[#@]\s*sourceMappingURL=([^\s'"]+)/.exec(raw.slice(Math.max(0, raw.length - 1024)));
      if (smMatch && smMatch[1]) {
        this._mapBtn.style.display = 'inline-flex';
        this._mapRef = smMatch[1];
      } else {
        this._mapBtn.style.display = 'none';
        this._mapRef = null;
      }
      var notices = [];
      if (item.truncated) notices.push('Truncated at 2 MB');

      var displayText = raw;
      if (this._pretty) {
        if (raw.length > 260000) {
          notices.push('Pretty-print skipped (>260 KB bundle)');
        } else {
          displayText = beautifyJs(raw);
        }
      }
      this._renderedText = displayText;

      var query = (this._findEl.value || '').trim().toLowerCase();
      var lines = displayText.split('\n');
      var matches = [];
      if (query) {
        for (var m = 0; m < lines.length; m++) {
          if (lines[m].toLowerCase().indexOf(query) !== -1) matches.push(m);
        }
      }
      this._findMatches = matches;
      if (jumpFirst) this._findIndex = matches.length ? 0 : -1;
      else if (this._findIndex >= matches.length) this._findIndex = matches.length ? 0 : -1;
      this._matchCntEl.textContent = query ? (matches.length ? ((this._findIndex + 1) + '/' + matches.length) : '0/0') : '';

      var useHighlight = displayText.length <= 220000 && lines.length <= 4500;
      if (!useHighlight && !query) {
        notices.push('Fast plain view for large script (' + formatBytes(displayText.length) + ')');
        this._noticeEl.textContent = notices.join(' · ');
        this._noticeEl.style.display = notices.length ? 'block' : 'none';
        var pre = document.createElement('pre');
        pre.className = 'ws-plain';
        pre.textContent = displayText;
        this._codeWrapEl.innerHTML = '';
        this._codeWrapEl.appendChild(pre);
        return;
      }

      if (notices.length) {
        this._noticeEl.textContent = notices.join(' · ');
        this._noticeEl.style.display = 'block';
      } else {
        this._noticeEl.style.display = 'none';
      }

      var curLine = this._findIndex >= 0 ? matches[this._findIndex] : -1;
      // Render up to 6000 lines safely for huge bundles
      var maxLines = Math.min(lines.length, 6000);
      if (lines.length > maxLines) {
        this._noticeEl.textContent = (notices.length ? notices.join(' · ') + ' · ' : '') + 'Showing first 6,000 of ' + lines.length + ' lines';
        this._noticeEl.style.display = 'block';
      }
      var buf = ['<div class="ws-table">'];
      for (var i = 0; i < maxLines; i++) {
        var line = lines[i];
        var isHit = query && line.toLowerCase().indexOf(query) !== -1;
        var isCur = i === curLine;
        var rCls = isCur ? 'ws-row ws-row-cur' : (isHit ? 'ws-row ws-row-hit' : 'ws-row');
        var codeHtml;
        if (isHit) {
          codeHtml = applyQueryHighlight('', line, query, isCur);
        } else if (useHighlight && item.kind !== 'json') {
          codeHtml = highlightJsLine(line);
        } else {
          codeHtml = escapeHtml(line);
        }
        buf.push('<div class="' + rCls + '" data-ln="' + i + '"><span class="ws-ln">' + (i + 1) + '</span><span class="ws-code">' + (codeHtml || ' ') + '</span></div>');
      }
      buf.push('</div>');
      this._codeWrapEl.innerHTML = buf.join('');
      if (curLine >= 0) this._scrollToLine(curLine);
    },
    _loadSourceMap: function () {
      var self = this;
      var item = this._active;
      var ref = this._mapRef;
      if (!item || !ref) return;
      var handleMap = function (rawJson) {
        try {
          var map = typeof rawJson === 'string' ? JSON.parse(rawJson) : rawJson;
          var sources = map.sources || [];
          var contents = map.sourcesContent || [];
          if (!sources.length) { self._toast('Source map has no sources'); return; }
          var added = 0;
          for (var i = 0; i < sources.length; i++) {
            if (typeof contents[i] !== 'string') continue;
            var srcUrl = 'sourcemap://' + sources[i];
            if (self._scripts.some(function (s) { return s.url === srcUrl; })) continue;
            self._scripts.unshift({
              id: 'sm_' + Date.now() + '_' + i,
              kind: 'inl',
              label: shortNameFromUrl(sources[i]),
              sub: 'source map · ' + sources[i],
              url: srcUrl,
              type: 'sourcemap',
              code: contents[i],
              truncated: false,
              error: null,
              size: contents[i].length
            });
            added++;
          }
          if (added) {
            self._renderList();
            self._closeViewer();
            self._toast('Extracted ' + added + ' source-map files');
          } else {
            self._toast('Map has no embedded sourcesContent');
          }
        } catch (e) {
          self._toast('Invalid source map JSON');
        }
      };
      if (ref.indexOf('data:') === 0) {
        try {
          var comma = ref.indexOf(',');
          var meta = ref.slice(5, comma);
          var data = ref.slice(comma + 1);
          var txt = meta.indexOf(';base64') !== -1 ? atob(data) : decodeURIComponent(data);
          handleMap(txt);
        } catch (e) {
          self._toast('Failed to decode inline map');
        }
        return;
      }
      var absUrl = ref;
      try { absUrl = new URL(ref, item.url).href; } catch (e) {}
      self._toast('Loading source map…');
      nativeFetch(absUrl, function (res) {
        if (res && res.ok && res.code) handleMap(res.code);
        else self._toast('Source map unavailable');
      });
    },
    _stepMatch: function (delta) {
      if (!this._findMatches.length) return;
      this._findIndex = (this._findIndex + delta + this._findMatches.length) % this._findMatches.length;
      var curLine = this._findMatches[this._findIndex];
      this._matchCntEl.textContent = (this._findIndex + 1) + '/' + this._findMatches.length;
      var prev = this._codeWrapEl.querySelector('.ws-row-cur');
      if (prev) {
        prev.classList.remove('ws-row-cur');
        prev.classList.add('ws-row-hit');
        var pm = prev.querySelectorAll('.ws-hit-active');
        for (var i = 0; i < pm.length; i++) pm[i].classList.remove('ws-hit-active');
      }
      var next = this._codeWrapEl.querySelector('[data-ln="' + curLine + '"]');
      if (next) {
        next.classList.remove('ws-row-hit');
        next.classList.add('ws-row-cur');
        var nm = next.querySelectorAll('.ws-hit');
        for (var j = 0; j < nm.length; j++) nm[j].classList.add('ws-hit-active');
        this._scrollToLine(curLine);
      }
    },
    _scrollToLine: function (ln) {
      var el = this._codeWrapEl.querySelector('[data-ln="' + ln + '"]');
      if (el && el.scrollIntoView) {
        el.scrollIntoView({ block: 'center', behavior: 'auto' });
      }
    }
  };

  window.__webeeScriptsToolRegistered = true;
})();
