(function () {
  var cfg = window.__jefzCfg || {};
  var t = cfg.theme || 'dark';
  var el = document.getElementById('jefz-theme');
  if (window.__jefzThemeApplied === t && el && el.isConnected) return;
  window.__jefzThemeApplied = t;

  var CSS = {};

  CSS.white = 'html{color-scheme:light;}';

  CSS.dark = 'html{color-scheme:dark;}';

  CSS.black = [
    'html{color-scheme:dark;}',
    'html,body,ytm-app,#app{background:#000!important;}',
    ':root,html,body{',
    '--yt-spec-base-background:#000!important;',
    '--yt-spec-general-background-a:#000!important;',
    '--yt-spec-general-background-b:#000!important;',
    '--yt-spec-general-background-c:#0a0a0a!important;',
    '--yt-spec-raised-background:#0a0a0a!important;',
    '--yt-spec-menu-background:#121212!important;',
    '--yt-spec-brand-background-solid:#000!important;',
    '--yt-spec-brand-background-primary:rgba(0,0,0,.96)!important;',
    '--yt-spec-additive-background:#1a1a1a!important;',
    '--yt-spec-10-percent-layer:#262626!important;}',
    'ytm-mobile-topbar-renderer,.mobile-topbar-header,ytm-pivot-bar-renderer,ytm-chip-cloud-renderer{background:#000!important;}'
  ].join('');

  CSS.glass = [
    'html{color-scheme:dark;background:#04121f!important;}',
    'html::before{content:"";position:fixed;top:0;left:0;right:0;bottom:0;z-index:-2;pointer-events:none;',
    'background:radial-gradient(60% 45% at 15% 10%,rgba(0,200,255,.45),transparent 70%),',
    'radial-gradient(55% 40% at 85% 30%,rgba(0,120,255,.40),transparent 70%),',
    'radial-gradient(70% 50% at 40% 95%,rgba(0,255,200,.30),transparent 70%),',
    'linear-gradient(180deg,#04121f,#062b45 55%,#04121f);}',
    'html::after{content:"";position:fixed;left:-25%;top:-25%;width:150%;height:150%;z-index:-1;pointer-events:none;',
    'background:repeating-radial-gradient(circle at 30% 40%,rgba(255,255,255,.055) 0 2px,transparent 2px 46px),',
    'repeating-radial-gradient(circle at 75% 65%,rgba(120,220,255,.05) 0 2px,transparent 2px 58px);',
    'animation:jefzWater 16s ease-in-out infinite alternate;will-change:transform;}',
    '@keyframes jefzWater{0%{transform:translate3d(0,0,0) scale(1)}100%{transform:translate3d(-5%,4%,0) scale(1.06)}}',
    'html,body,ytm-app,#app{background:transparent!important;}',
    ':root,html,body{',
    '--yt-spec-base-background:transparent!important;',
    '--yt-spec-general-background-a:transparent!important;',
    '--yt-spec-general-background-b:transparent!important;',
    '--yt-spec-general-background-c:transparent!important;',
    '--yt-spec-raised-background:rgba(255,255,255,.08)!important;',
    '--yt-spec-menu-background:rgba(10,32,52,.82)!important;',
    '--yt-spec-brand-background-solid:rgba(8,28,46,.45)!important;',
    '--yt-spec-brand-background-primary:rgba(8,28,46,.45)!important;',
    '--yt-spec-additive-background:rgba(255,255,255,.10)!important;',
    '--yt-spec-10-percent-layer:rgba(255,255,255,.16)!important;',
    '--yt-spec-text-primary:#fff!important;--yt-spec-text-secondary:#bcd6e8!important;}',
    'ytm-mobile-topbar-renderer,.mobile-topbar-header,ytm-pivot-bar-renderer,ytm-chip-cloud-renderer{',
    'background:rgba(8,28,46,.42)!important;-webkit-backdrop-filter:blur(22px) saturate(170%);',
    'backdrop-filter:blur(22px) saturate(170%);border-bottom:1px solid rgba(255,255,255,.12);}',
    'ytm-video-with-context-renderer,ytm-compact-video-renderer,ytm-playlist-video-renderer,',
    'ytm-slim-video-metadata-section-renderer,ytm-slim-owner-renderer,ytm-comments-entry-point-header-renderer,',
    'ytm-rich-item-renderer ytm-media-item{',
    'background:rgba(255,255,255,.07)!important;-webkit-backdrop-filter:blur(14px);backdrop-filter:blur(14px);',
    'border:1px solid rgba(255,255,255,.12);border-radius:16px;overflow:hidden;box-shadow:0 8px 28px rgba(0,30,60,.35);}'
  ].join('');

  if (!el) {
    el = document.createElement('style');
    el.id = 'jefz-theme';
  }
  el.textContent = CSS[t] || '';
  if (!el.isConnected) (document.head || document.documentElement).appendChild(el);
})();
