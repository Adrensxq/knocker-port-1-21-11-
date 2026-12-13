// Extracts literal data tables from the Bedrock main.js into JSON for the Fabric port.
const fs = require('fs');
const src = fs.readFileSync(process.argv[2], 'utf8');
const outDir = process.argv[3];

function extractConst(name) {
  const re = new RegExp('^(?:const|let)\\s+' + name + '\\s*=\\s*', 'm');
  const m = re.exec(src);
  if (!m) return null;
  return extractLiteralAt(m.index + m[0].length);
}

function extractLiteralAt(i) {
  const open = src[i];
  const close = open === '[' ? ']' : open === '{' ? '}' : null;
  if (!close) return null;
  let depth = 0, str = null, esc = false, inRe = false;
  const start = i;
  for (; i < src.length; i++) {
    const c = src[i];
    if (str) {
      if (esc) { esc = false; continue; }
      if (c === '\\') { esc = true; continue; }
      if (c === str) str = null;
      continue;
    }
    if (c === '"' || c === "'" || c === '`') { str = c; continue; }
    if (c === '/' && src[i + 1] === '/') { while (src[i] !== '\n') i++; continue; }
    if (c === open) depth++;
    else if (c === close) { depth--; if (depth === 0) { i++; break; } }
  }
  return src.slice(start, i);
}

function W(s, only) {
  let r = '(?:^|\\s)(?:' + s + ')(?=\\s|$)';
  if (only) r += '|^(?:' + only + ')$';
  return { __re: r };
}
const KITEMS_STUB = {};
const names = ['R','T','AMBIENT','AMBIENT_EXTRA','POSS','CHAT_HINTS','CHAT_FALLBACK','BREAD_LINES',
  'KISS_LINES','AXE_LINES','HUNGRY_POOL','BED_LINES','BED_FAIL_LINES','BED_GUARD_LINES','BED_ON_LINES',
  'BED_OTHER_LINES','AMBIENT_MORE','VOICE_MS','VOICE_LINES','FISH_LINES_START','FISH_LINES_DONE','LEASH_LEAVE_LINES','TALK_TOPICS'];
const out = {};
for (const n of names) {
  const lit = extractConst(n);
  if (!lit) { console.error('MISSING', n); continue; }
  try { out[n] = new Function('W', 'return (' + lit + ')')(W); }
  catch (e) { console.error('FAIL', n, e.message); }
}
// Оригинал дополняет R блоками Object.assign(R, {...}) — подмешиваем их все
{
  const re = /Object\.assign\(R,\s*/g;
  let m, added = 0;
  while ((m = re.exec(src))) {
    const lit = extractLiteralAt(m.index + m[0].length);
    const extra = new Function('W', 'return (' + lit + ')')(W);
    Object.assign(out.R, extra);
    added += Object.keys(extra).length;
  }
  console.log('R: добавлено из Object.assign:', added);
}
// chat triggers: keep regex source + action (string, or function source)
const ct = extractConst('CHAT_TRIGGERS');
const trig = new Function('W', 'return (' + ct + ')')(W).map(t => ({
  regex: t[0].__re,
  action: typeof t[1] === 'string' ? t[1] : 'FN:' + t[1].toString().replace(/\s+/g, ' ').slice(0, 160),
  anywhere: !!t[2]
}));
out.CHAT_TRIGGERS = trig;
fs.mkdirSync(outDir, { recursive: true });
fs.writeFileSync(outDir + '/dialogue_raw.json', JSON.stringify(out, null, 1));
for (const k in out) console.log(k, Array.isArray(out[k]) ? out[k].length : Object.keys(out[k]).length);
