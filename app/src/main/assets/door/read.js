// The door for myGlass's search (door/DoorSearch.kt): what a service's search page found, read from
// the page as it shows it. One reader for every service; a service is a line of PAGES, never code.
//
// A line says where the rows are and, inside a row, where each thing is: "selector" for an
// element's text, "selector@attribute" for an attribute, "@attribute" for one of the row itself.
//   row    every result
//   link   the result's own address (its href); the title too, unless title says where that is
//   title  the title, where the link's text isn't it
//   by     who it's by: every match, once each
//   art    the cover's address; "img@src" when left out
//   bg     an element whose background image is the cover, where the page has no <img> for it
//   time   how long it is, where the row's own text ("5:54") doesn't say
//   wall   what the page shows when it wants the person to sign in first
//
// Called as __door(id, limit); answers one string: the state (rows, wall, human, none), then a row
// per record: title, by, time, cover, address. Records end with \u001e, fields with \u001f.
var PAGES = {
  // In any language but English the page writes its links after the language: "/intl-it/track/...".
  "spotify": {
    row: '[data-testid="tracklist-row"]',
    link: 'a[href*="/track/"]',
    by: 'a[href*="/artist/"]'
  },
  "youtube-music": {
    row: 'ytmusic-responsive-list-item-renderer',
    link: 'a[href*="watch?v="]',
    title: '.title',
    by: '.secondary-flex-columns a[href*="channel/"]',
    wall: 'ytmusic-message-renderer a[href*="ServiceLogin"]'
  },
  "soundcloud": {
    row: '.searchList__item .sound',
    link: 'a.soundTitle__title',
    by: 'a.soundTitle__username',
    bg: '.sc-artwork'
  },
  "cinema:youtube.com": {
    row: 'ytd-video-renderer',
    link: 'a#video-title',
    by: 'ytd-channel-name a',
    art: 'a#thumbnail img@src',
    time: 'ytd-thumbnail-overlay-time-status-renderer badge-shape'
  }
};

function __door(id, limit) {
  var SEP = '\u001f', END = '\u001e';
  var page = PAGES[id];
  if (!page) return 'none';
  function clean(s) { return (s || '').replace(/[\u0000-\u001f\u007f]+/g, ' ').replace(/\s+/g, ' ').trim(); }
  function parts(spec) {
    var at = spec.lastIndexOf('@');
    return at < 0 ? [spec, null] : [spec.slice(0, at), spec.slice(at + 1)];
  }
  function all(row, spec) {
    if (!spec) return [];
    var p = parts(spec), found;
    try { found = p[0] ? Array.prototype.slice.call(row.querySelectorAll(p[0])) : [row]; } catch (e) { return []; }
    var out = [];
    found.forEach(function (el) {
      var v = clean(p[1] ? el.getAttribute(p[1]) : el.textContent);
      if (v && out.indexOf(v) < 0) out.push(v);
    });
    return out;
  }
  function first(row, spec) { return all(row, spec)[0] || ''; }
  function address(value) {
    if (!value || /^(data|blob|javascript):/i.test(value)) return '';
    try { return new URL(value, location.href).href; } catch (e) { return ''; }
  }
  function background(row, selector) {
    var el;
    try { el = row.querySelector(selector); } catch (e) { return ''; }
    if (!el) return '';
    var m = /url\(["']?([^"')]+)["']?\)/.exec(el.style.backgroundImage || getComputedStyle(el).backgroundImage || '');
    return m ? m[1] : '';
  }
  // Whether somebody looking at the page would see el. A page that asks "are you a person?" shows it;
  // a check that only waits in the page, out of sight, asks nothing: Spotify's pages have one, always
  // (the badge of an invisible reCAPTCHA, and the frame of a challenge that isn't up).
  function shows(el) {
    if (el.closest('.grecaptcha-badge')) return false;
    var box = el.getBoundingClientRect(), wide = window.innerWidth || document.documentElement.clientWidth;
    // Too small to ask anything (or not laid out at all), or moved off the page.
    if (box.width < 30 || box.height < 30 || box.bottom <= 0 || box.right <= 0 || (wide && box.left >= wide)) return false;
    if (getComputedStyle(el).visibility !== 'visible') return false;
    for (var up = el; up && up.nodeType === 1; up = up.parentElement) if (getComputedStyle(up).opacity === '0') return false;
    return true;
  }
  var rows;
  try { rows = document.querySelectorAll(page.row); } catch (e) { rows = []; }
  var out = [], seen = {};
  for (var i = 0; i < rows.length && out.length < limit; i++) {
    var row = rows[i];
    var link = page.link.indexOf('@') < 0 ? page.link + '@href' : page.link;
    var href = address(first(row, link));
    var title = page.title ? first(row, page.title) : first(row, parts(link)[0]);
    if (!href || !title || seen[href]) continue;
    seen[href] = true;
    var time = page.time ? first(row, page.time) : '';
    if (!time) {
      var times = clean(row.textContent).match(/(^|[^\d:])\d{1,2}:\d{2}(:\d{2})?(?![\d:])/g);
      if (times) time = times[times.length - 1].replace(/^[^\d]/, '');
    }
    var art = address(first(row, page.art || 'img@src')) || (page.bg ? address(background(row, page.bg)) : '');
    out.push([title, all(row, page.by).join(', '), time, art, href].join(SEP));
  }
  var state = 'rows';
  if (!out.length) {
    var wall = false;
    try { wall = !!(page.wall && document.querySelector(page.wall)); } catch (e) {}
    var human = false;
    try {
      human = Array.prototype.some.call(
        document.querySelectorAll('iframe[src*="captcha" i], iframe[title*="captcha" i], #challenge-form, #captcha-form, [class*="g-recaptcha"]'), shows);
    } catch (e) {}
    state = wall ? 'wall' : human ? 'human' : 'none';
  }
  return [state].concat(out).join(END);
}
