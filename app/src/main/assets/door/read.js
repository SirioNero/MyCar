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
  "spotify": {
    row: '[data-testid="tracklist-row"]',
    link: 'a[href^="/track/"]',
    by: 'a[href^="/artist/"]'
  },
  "youtube-music": {
    row: 'ytmusic-shelf-renderer ytmusic-responsive-list-item-renderer',
    link: 'a[href*="watch?v="]',
    by: '.secondary-flex-columns a[href*="channel/"]',
    wall: 'ytmusic-message-renderer a[href*="ServiceLogin"]'
  },
  "amazon-music": {
    row: 'music-horizontal-item[primary-href*="trackAsin"]',
    link: '@primary-href',
    title: '@primary-text',
    by: '@secondary-text',
    art: '@image-src'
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
    var human = !!document.querySelector('iframe[src*="captcha" i], iframe[title*="captcha" i], #challenge-form, #captcha-form, [class*="g-recaptcha"]');
    state = wall ? 'wall' : human ? 'human' : 'none';
  }
  return [state].concat(out).join(END);
}
