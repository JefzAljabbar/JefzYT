(function () {
  if (window.__jefzYT) return;
  window.__jefzYT = true;

  // ---------- 1. Sembunyikan elemen iklan (CSS) ----------
  var css = [
    'ytm-promoted-sparkles-web-renderer',
    'ytm-promoted-sparkles-text-search-renderer',
    'ytm-promoted-video-renderer',
    'ytm-companion-ad-renderer',
    'ytm-companion-slot',
    'ytm-ad-slot-renderer',
    'ad-slot-renderer',
    'ytm-banner-promo-renderer',
    'ytm-mealbar-promo-renderer',
    'ytm-statement-banner-renderer',
    'ytm-brand-video-singleton-renderer',
    'ytm-rich-item-renderer:has(ytm-ad-slot-renderer)',
    'ytm-item-section-renderer:has(ytm-ad-slot-renderer)',
    'ytm-rich-section-renderer:has(ytm-ad-slot-renderer)',
    'ytd-ad-slot-renderer',
    'ytd-promoted-sparkles-web-renderer',
    'ytd-in-feed-ad-layout-renderer',
    'ytd-banner-promo-renderer',
    'ytd-rich-item-renderer:has(ytd-ad-slot-renderer)',
    '#player-ads', '.video-ads', '.ytp-ad-module',
    '.ytp-ad-overlay-container', '.ytp-ad-image-overlay',
    '.ytp-ad-text-overlay', '.ytp-featured-product',
    'ytm-paid-content-overlay-renderer', '.ytm-paid-content-overlay',
    'ytm-engagement-panel-section-list-renderer[target-id*="ads"]',
    'tp-yt-paper-dialog:has(ytd-enforcement-message-view-model)',
    'ytm-upsell-dialog-renderer'
  ].join(',') + '{display:none!important;}';

  function addStyle() {
    if (document.getElementById('jefz-adblock')) return;
    var st = document.createElement('style');
    st.id = 'jefz-adblock';
    st.textContent = css;
    (document.head || document.documentElement).appendChild(st);
  }
  addStyle();

  // ---------- 2. Lewati iklan video ----------
  var wasMuted = null;
  function skipAds() {
    addStyle();
    var player = document.querySelector('.ad-showing, .ad-interrupting');
    var video = document.querySelector('video');
    if (player && video) {
      if (wasMuted === null) wasMuted = video.muted;
      video.muted = true;
      try { video.playbackRate = 16; } catch (e) {}
      if (isFinite(video.duration) && video.duration > 0) {
        video.currentTime = video.duration - 0.1;
      }
      if (video.paused) { var p = video.play(); if (p && p.catch) p.catch(function(){}); }
    } else if (video && wasMuted !== null) {
      video.muted = wasMuted;
      if (video.playbackRate > 2) video.playbackRate = 1;
      wasMuted = null;
    }

    var btns = document.querySelectorAll(
      '.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .ytp-skip-ad-button,' +
      '.ytp-ad-skip-button-container button, button.ytp-ad-skip-button-slot,' +
      '.ytm-skip-ad-button, ytm-skip-ad-button button'
    );
    for (var i = 0; i < btns.length; i++) { try { btns[i].click(); } catch (e) {} }

    var closeBtns = document.querySelectorAll('.ytp-ad-overlay-close-button');
    for (var j = 0; j < closeBtns.length; j++) { try { closeBtns[j].click(); } catch (e) {} }

    // Hapus slot iklan di feed
    var slots = document.querySelectorAll('ytm-ad-slot-renderer, ad-slot-renderer, ytd-ad-slot-renderer');
    for (var k = 0; k < slots.length; k++) {
      var host = slots[k].closest('ytm-rich-item-renderer, ytm-item-section-renderer, ytd-rich-item-renderer') || slots[k];
      host.remove();
    }
  }
  setInterval(skipAds, 250);

  // ---------- 3. Putar di latar (video tidak berhenti saat app diminimize) ----------
  try {
    Object.defineProperty(document, 'hidden', { get: function () { return false; }, configurable: true });
    Object.defineProperty(document, 'visibilityState', { get: function () { return 'visible'; }, configurable: true });
    Object.defineProperty(document, 'webkitHidden', { get: function () { return false; }, configurable: true });
    Object.defineProperty(document, 'webkitVisibilityState', { get: function () { return 'visible'; }, configurable: true });
  } catch (e) {}
  ['visibilitychange', 'webkitvisibilitychange', 'pagehide'].forEach(function (ev) {
    window.addEventListener(ev, function (e) { e.stopImmediatePropagation(); }, true);
    document.addEventListener(ev, function (e) { e.stopImmediatePropagation(); }, true);
  });

  // ---------- 4. Bersihkan data iklan dari respons player ----------
  function strip(o) {
    if (!o || typeof o !== 'object') return o;
    delete o.adPlacements; delete o.playerAds; delete o.adSlots; delete o.adBreakHeartbeatParams;
    return o;
  }
  try {
    var _ipr;
    Object.defineProperty(window, 'ytInitialPlayerResponse', {
      configurable: true,
      get: function () { return _ipr; },
      set: function (v) { _ipr = strip(v); }
    });
  } catch (e) {}
  try {
    var origParse = JSON.parse;
    JSON.parse = function () {
      var r = origParse.apply(this, arguments);
      try {
        if (r && typeof r === 'object') {
          if (r.adPlacements || r.playerAds || r.adSlots) strip(r);
          if (r.playerResponse) strip(r.playerResponse);
        }
      } catch (e) {}
      return r;
    };
  } catch (e) {}
})();
