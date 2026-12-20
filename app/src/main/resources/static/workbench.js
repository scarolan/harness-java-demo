(function () {
  'use strict';

  var verticals = JSON.parse(document.getElementById('verticals-data').textContent);
  var byId = {};
  verticals.forEach(function (v) { byId[v.id] = v; });

  function setText(id, value) { document.getElementById(id).textContent = value; }

  var bonusUnlocked = false;
  var bonusToastTimer;
  try {
    bonusUnlocked = window.sessionStorage.getItem('workbench.doomUnlocked') === 'true';
  } catch (ignored) {}

  function revealBonusOption() {
    var select = document.getElementById('skin-select');
    if (select.querySelector('option[value="doom"]')) { return; }
    var option = document.createElement('option');
    option.value = 'doom';
    option.textContent = byId.doom.label;
    select.appendChild(option);
  }

  function unlockBonus() {
    bonusUnlocked = true;
    try { window.sessionStorage.setItem('workbench.doomUnlocked', 'true'); } catch (ignored) {}
    revealBonusOption();
    applySkin('doom', true);
    history.replaceState(null, '', '#doom');
    var toast = document.getElementById('bonus-toast');
    toast.hidden = false;
    window.clearTimeout(bonusToastTimer);
    bonusToastTimer = window.setTimeout(function () { toast.hidden = true; }, 3200);
  }

  document.getElementById('bonus-unlock').addEventListener('click', unlockBonus);

  function fillList(id, items) {
    var list = document.getElementById(id);
    list.replaceChildren.apply(list, items.map(function (item) {
      var li = document.createElement('li');
      li.textContent = item;
      return li;
    }));
  }

  function fillChips(items) {
    var list = document.getElementById('v-stats');
    list.replaceChildren.apply(list, items.map(function (item) {
      var li = document.createElement('li');
      var dot = document.createElement('span');
      dot.className = 'chip-dot';
      dot.setAttribute('aria-hidden', 'true');
      li.append(dot, document.createTextNode(item));
      return li;
    }));
  }

  var doomFrame = document.getElementById('doom-frame');
  var doomScreen = document.getElementById('doom-screen');
  var doomLoading = document.getElementById('doom-loading');
  var doomError = document.getElementById('doom-error');
  var doomLoaded = false;
  var doomNavigationFailed = false;
  var doomAttempt = 0;
  var doomTimer;

  function showDoomError() {
    window.clearTimeout(doomTimer);
    doomLoaded = false;
    doomLoading.hidden = true;
    doomError.hidden = false;
    doomScreen.setAttribute('aria-busy', 'false');
  }

  function loadDoom() {
    if (doomLoaded) { return; }
    var attempt = ++doomAttempt;
    var doomUrl = doomFrame.getAttribute('data-src');
    doomNavigationFailed = false;
    window.clearTimeout(doomTimer);
    doomError.hidden = true;
    doomLoading.hidden = false;
    doomScreen.setAttribute('aria-busy', 'true');
    doomFrame.src = doomUrl;
    doomTimer = window.setTimeout(showDoomError, 15000);
    // A failed iframe navigation can still emit load; fetch detects an unreachable server.
    fetch(doomUrl, { mode: 'no-cors', cache: 'no-store' }).catch(function () {
      if (attempt === doomAttempt) {
        doomNavigationFailed = true;
        showDoomError();
      }
    });
  }

  doomFrame.addEventListener('load', function () {
    if (doomNavigationFailed
        || doomFrame.getAttribute('src') !== doomFrame.getAttribute('data-src')) { return; }
    window.clearTimeout(doomTimer);
    doomLoaded = true;
    doomLoading.hidden = true;
    doomError.hidden = true;
    doomScreen.setAttribute('aria-busy', 'false');
  });
  doomFrame.addEventListener('error', function () {
    doomNavigationFailed = true;
    showDoomError();
  });
  document.getElementById('doom-retry').addEventListener('click', loadDoom);

  function applySkin(id, announce) {
    var v = byId[id];
    if (!v || (id === 'doom' && !bonusUnlocked)) { return; }
    document.body.setAttribute('data-skin', v.id);
    var isDoom = v.id === 'doom';
    document.getElementById('vertical-hero').hidden = isDoom;
    document.getElementById('vertical-panels').hidden = isDoom;
    document.getElementById('doom-console').hidden = !isDoom;
    document.title = isDoom ? 'Can it run Doom? | Java Demo' : 'Vertical Demo Workbench | Java Demo';
    if (isDoom) { loadDoom(); }
    setText('v-company', v.company);
    setText('v-tagline', v.tagline);
    setText('v-headline', v.headline);
    setText('v-summary', v.summary);
    fillList('v-checks', v.release_checks);
    fillList('v-focus', v.focus_areas);
    fillList('v-feed', v.operational_feed);
    document.getElementById('v-feed-panel').hidden = v.operational_feed.length === 0;
    setText('v-emoji', v.emoji);
    fillChips(v.stats);
    document.getElementById('skin-select').value = v.id;
    if (announce) {
      setText('skin-status', isDoom ? 'Can it run Doom? bonus skin applied' : v.label + ' skin applied: ' + v.company);
    }
  }

  document.getElementById('skin-select').addEventListener('change', function (event) {
    applySkin(event.target.value, true);
    history.replaceState(null, '', '#' + event.target.value);
  });

  var konami = ['ArrowUp', 'ArrowUp', 'ArrowDown', 'ArrowDown',
    'ArrowLeft', 'ArrowRight', 'ArrowLeft', 'ArrowRight', 'b', 'a'];
  var konamiPosition = 0;
  document.addEventListener('keydown', function (event) {
    if (event.ctrlKey || event.metaKey || event.altKey) { return; }
    var target = event.target;
    if (target && (target.isContentEditable || /^(INPUT|TEXTAREA)$/.test(target.tagName))) { return; }
    var key = event.key.length === 1 ? event.key.toLowerCase() : event.key;
    konamiPosition = key === konami[konamiPosition] ? konamiPosition + 1 : (key === konami[0] ? 1 : 0);
    if (konamiPosition === konami.length) {
      konamiPosition = 0;
      unlockBonus();
    }
  });

  function skinFromHash() { return location.hash.replace(/^#/, ''); }
  window.addEventListener('hashchange', function () { applySkin(skinFromHash(), true); });
  if (bonusUnlocked) { revealBonusOption(); }
  applySkin(skinFromHash(), false);

  function facts(rows) {
    var dl = document.createElement('dl');
    dl.className = 'facts';
    rows.forEach(function (row) {
      var dt = document.createElement('dt');
      dt.textContent = row[0];
      var dd = document.createElement('dd');
      if (row[2]) {
        var tag = document.createElement('span');
        tag.className = 'status-tag';
        tag.textContent = row[1];
        dd.appendChild(tag);
      } else {
        dd.textContent = row[1];
      }
      dl.append(dt, dd);
    });
    return dl;
  }

  function detail(text) {
    var p = document.createElement('p');
    p.className = 'detail';
    p.textContent = text;
    return p;
  }

  var PHASES = {
    starting: { ring: 'active', label: 'Canary starting', caption: 'Canary pod starting: short sweep' },
    verifying: { ring: 'active', label: 'Canary verifying', caption: 'Verifying: HTTP checks, Prometheus and AI Verify' },
    promoting: { ring: 'active', label: 'Canary promoting', caption: 'Verification passed: promoting to stable' },
    rolled_back: { ring: 'failed', label: 'Canary rolled back', caption: 'Verification failed: canary rolled back' },
    stable: { ring: 'stable', label: 'Stable: no canary in progress', caption: 'Stable: no canary in progress' }
  };

  function setRingState(state, label, phase) {
    var rings = document.querySelector('.canary-rings');
    if (!rings) { return; }
    rings.setAttribute('data-state', state);
    if (phase) { rings.setAttribute('data-phase', phase); } else { rings.removeAttribute('data-phase'); }
    rings.querySelector('title').textContent = label;
    rings.setAttribute('aria-label', label);
    var caption = document.querySelector('.canary-caption');
    if (caption) {
      var p = phase && PHASES[phase];
      caption.textContent = p ? p.caption + '. Status only, not a traffic chart' : ({
        loading: 'Loading status rings',
        error: 'Status unavailable. Rings are decorative, not a traffic chart'
      }[state] || 'Status rings, not a traffic chart');
    }
  }

  function loadPanel(url, bodyId, what, render, quiet) {
    var body = document.getElementById(bodyId);
    if (!quiet) {
      body.setAttribute('aria-busy', 'true');
      if (bodyId === 'canary-body') { setRingState('loading', 'Canary status loading'); }
    }
    return fetch(url, { headers: { Accept: 'application/json' }, cache: 'no-store' })
      .then(function (r) {
        if (!r.ok) { throw new Error('HTTP ' + r.status); }
        return r.json();
      })
      .then(function (data) {
        body.replaceChildren.apply(body, render(data));
      })
      .catch(function (err) {
        if (bodyId === 'canary-body') {
          setRingState('error', 'Canary status could not be loaded');
        }
        var msg = document.createElement('p');
        msg.className = 'error';
        msg.setAttribute('role', 'alert');
        msg.textContent = 'Could not load the ' + what + ' (' + err.message + ').';
        var retry = document.createElement('button');
        retry.type = 'button';
        retry.className = 'retry';
        retry.textContent = 'Retry';
        retry.addEventListener('click', function () {
          loadPanel(url, bodyId, what, render);
        });
        body.replaceChildren(msg, retry);
      })
      .finally(function () { body.setAttribute('aria-busy', 'false'); });
  }

  loadPanel('/api/release-passport', 'passport-body', 'release passport', function (p) {
    return [
      facts([
        ['Service', p.service],
        ['Version', p.version],
        ['Environment', p.environment],
        ['Image', p.image],
        ['Digest', p.digest],
        ['Commit', p.commit],
        ['Built by', p.built_by],
        ['Hostname', p.hostname],
        ['Pipeline run', p.pipeline_run.id ? '#' + p.pipeline_run.id : 'Not provided'],
        ['Approved by', p.approved_by.by || p.approved_by.status, true],
        ['AI verdict', p.ai_verdict.verdict
          ? p.ai_verdict.verdict + ' (' + (p.ai_verdict.findings_count || '?') + ' findings)'
          : p.ai_verdict.status, true],
        ['Signature', p.signature.status, true],
        ['Provenance', p.provenance.status, true],
        ['SBOM', p.sbom.status + (p.sbom.name ? ': ' + p.sbom.name : ''), true]
      ]),
      detail(p.signature.detail + ' ' + p.provenance.detail + ' ' + p.approved_by.detail + ' ' + p.ai_verdict.detail
        + ' ' + p.sbom.detail + ' Release metadata: ' + p.metadata_source + '.')
    ];
  });

  // The canary panel polls, so it animates on its own while Harness runs the canary:
  // the pipeline writes each phase to a ConfigMap and /api/canary reads it on every request.
  var CANARY_POLL_MS = 5000;
  var lastCanary = null;
  function renderCanary(c) {
    var phase = PHASES[c.phase] ? c.phase : (c.canary_active ? 'verifying' : 'stable');
    var p = PHASES[phase];
    setRingState(p.ring, p.label, phase);
    var updated = document.createElement('p');
    updated.className = 'canary-updated';
    updated.textContent = 'Live: refreshes every ' + (CANARY_POLL_MS / 1000) + ' seconds. Last checked '
      + new Date().toLocaleTimeString() + '.';
    return [
      facts([
        ['Phase', p.label, true],
        ['Strategy', c.strategy],
        ['Stable version', c.stable_version],
        ['Canary version', c.canary_version || 'None'],
        ['Traffic', c.traffic || (c.traffic_measured ? 'Measured' : 'Not measured')],
        ['Verification', c.verification || 'not_reported', true]
      ]),
      detail(c.message || c.detail),
      updated
    ];
  }
  function pollCanary(quiet) {
    if (quiet && lastCanary !== null) {
      // Refresh in place. A failed poll keeps the last known phase on screen and says so,
      // because a deploy replaces pods and briefly drops the connection.
      fetch('/api/canary', { headers: { Accept: 'application/json' }, cache: 'no-store' })
        .then(function (r) {
          if (!r.ok) { throw new Error('HTTP ' + r.status); }
          return r.json();
        })
        .then(function (c) {
          lastCanary = c;
          var body = document.getElementById('canary-body');
          body.replaceChildren.apply(body, renderCanary(c));
        })
        .catch(function () {
          var updated = document.querySelector('#canary-body .canary-updated');
          if (updated) {
            updated.textContent = 'Reconnecting: the last check failed (pods are being replaced?). '
              + 'Showing the last known phase; retrying every ' + (CANARY_POLL_MS / 1000) + ' seconds.';
          }
        });
      return;
    }
    loadPanel('/api/canary', 'canary-body', 'canary status', function (c) {
      lastCanary = c;
      return renderCanary(c);
    });
  }
  pollCanary(false);
  setInterval(function () {
    if (!document.hidden) { pollCanary(true); }
  }, CANARY_POLL_MS);
})();
