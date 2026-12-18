// Retain numeric tokens, including trailing zeros. Never round through a double.
export class Lexeme {
  constructor(raw) { this.raw = raw; }
}
export function check(ok, code = 'SCHEMA') {
  if (!ok) throw new Error(code);
}
export const maxBytes = 16 * 1024 * 1024;
export function parse(bytes) {
  check(bytes.length <= maxBytes, 'SIZE');
  const text = new TextDecoder('utf-8', { fatal: true, ignoreBOM: true }).decode(bytes);
  let i = 0, budget = 500000;
  const space = /[ \r\n\t]*/y;
  const stringToken = /"(?:[^"\\\u0000-\u001f]|\\(?:["\\/bfnrt]|u[0-9a-fA-F]{4}))*"/y;
  const atom = /true|false|null|-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?/y;
  function token(re) {
    re.lastIndex = i;
    const match = re.exec(text);
    check(match, 'JSON');
    i = re.lastIndex;
    return match[0];
  }
  function string() {
    const raw = token(stringToken);
    check(raw.length <= 4096, 'STRING');
    const s = JSON.parse(raw);
    check(!/[\uD800-\uDFFF]/u.test(s), 'UNICODE');
    return s;
  }
  function value(depth) {
    check(depth <= 32 && --budget >= 0, 'COMPLEXITY');
    token(space);
    if (text[i] === '"') return string();
    const list = text[i] === '[';
    if (!list && text[i] !== '{') {
      const raw = token(atom);
      if (/^[tfn]/.test(raw)) return JSON.parse(raw);
      check(raw.length <= 64 && Number.isFinite(Number(raw)), 'NUMBER');
      return new Lexeme(raw);
    }
    const result = list ? [] : Object.create(null);
    const end = list ? ']' : '}';
    i++;
    token(space);
    if (text[i] !== end) {
      for (;;) {
        if (list) {
          check(result.length < 8192, 'COUNT');
          result.push(value(depth + 1));
        } else {
          const key = string();
          check(!['__proto__', 'constructor', 'prototype'].includes(key) && !Object.hasOwn(result, key), 'KEY');
          token(space);
          check(text[i++] === ':', 'JSON');
          result[key] = value(depth + 1);
        }
        token(space);
        if (text[i] === end) break;
        check(text[i++] === ',', 'JSON');
        token(space);
      }
    }
    i++;
    return result;
  }
  const result = value(1);
  token(space);
  check(i === text.length, 'JSON');
  return result;
}
export function fields(obj, names) {
  const keys = names.split(' ');
  check(obj && Object.getPrototypeOf(obj) === null && Object.keys(obj).length === keys.length &&
    keys.every(k => Object.hasOwn(obj, k)), 'FIELDS');
}
export function integer(x, min = 0, max = Number.MAX_SAFE_INTEGER) {
  check(x instanceof Lexeme && /^\d+$/.test(x.raw), 'INTEGER');
  const n = Number(x.raw);
  check(n >= min && n <= max, 'RANGE');
  return n;
}
