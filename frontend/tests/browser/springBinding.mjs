import { javaWhitespace } from '../../src/pages/visibleText.ts';

// TASK-149 (F6): what Spring MVC and Jackson do with a request before one of the routes of the AI assistance runs, for the stand in of
// the browser tests. The server answers 400 request.invalid for a path variable that is no UUID or number, a required parameter that
// is no number, a body that is no object or a value of the wrong JSON type; 405 for another method on a known path and 404 for a path
// no mapping names. The conversions are the ones of the library, written down once here and held by the cases of
// contracts/cases/assist-inputs.json, which the server tests run against the real server:
//   - a path variable of the type UUID: StringToUUIDConverter, blank is refused, Java trim (every character up to U+0020), then
//     UUID.fromString (five parts of hexadecimal digits with an optional sign, masked to their width, upper or lower case);
//   - a path variable or parameter of the type long or int: NumberUtils.parseNumber, all white space of Java removed, a hexadecimal
//     number (0x, 0X or # after an optional minus) by decode, anything else by valueOf with an optional sign; digits are the digits of
//     Character.digit, so the decimal digits of other scripts count;
//   - a parameter of the type String: repeated values are joined with a comma; of the type int the first of repeated values is read;
//   - a body is a record bound by Jackson: no object is 400 (null and absent are an empty record), unknown properties are ignored,
//     a whole number is read from a JSON number (a fraction is cut off), from a string after Java trim ("" and "null" are no value)
//     and from nothing else, a string from a string, a number or a truth value, from nothing else.
// The limits of the stand in: a JSON number above 2^53 loses its exact value in JavaScript, and the digit tables are those of the
// Unicode version of this Node.js. Requests through the Playwright adapter (TASK-150, F6) also meet the transport: Tomcat's refusal of
// unencoded square brackets in the query, HEAD and OPTIONS as Spring MVC answers them, the media type and the bytes of a body.

const DECIMAL = /^\p{Nd}$/u;

function decimalValue(codePoint) {
  let start = codePoint;
  while (DECIMAL.test(String.fromCodePoint(start - 1))) start -= 1;
  return (codePoint - start) % 10;
}

/** Character.digit(codePoint, radix): ASCII digits and letters, decimal digits of every script and the fullwidth Latin letters, else -1. */
export function javaDigit(codePoint, radix) {
  let value = -1;
  if (codePoint >= 0x30 && codePoint <= 0x39) value = codePoint - 0x30;
  else if (codePoint >= 0x61 && codePoint <= 0x7a) value = codePoint - 0x61 + 10;
  else if (codePoint >= 0x41 && codePoint <= 0x5a) value = codePoint - 0x41 + 10;
  else if (codePoint >= 0xff41 && codePoint <= 0xff5a) value = codePoint - 0xff41 + 10;
  else if (codePoint >= 0xff21 && codePoint <= 0xff3a) value = codePoint - 0xff21 + 10;
  else if (DECIMAL.test(String.fromCodePoint(codePoint))) value = decimalValue(codePoint);
  return value >= 0 && value < radix ? value : -1;
}

/** String.trim(): every character up to U+0020 at both ends. */
export const javaTrim = (text) => text.replace(/^[\x00-\x20]+|[\x00-\x20]+$/g, '');

/**
 * Long.parseLong or Integer.parseInt of a text: an optional sign, at least one digit of the radix, a value within the range of
 * `bits` (32 or 64) bits; a BigInt, or null where Java throws a NumberFormatException. `signed` false refuses a sign (the digits after
 * a hexadecimal prefix, where decode refuses it).
 */
export function javaParse(text, radix, bits, signed = true) {
  const points = [...text].map((character) => character.codePointAt(0));
  let at = 0;
  let negative = false;
  if (signed && (points[0] === 0x2d || points[0] === 0x2b)) {
    negative = points[0] === 0x2d;
    at = 1;
  }
  if (at >= points.length) return null;
  let value = 0n;
  for (; at < points.length; at += 1) {
    const digit = javaDigit(points[at], radix);
    if (digit < 0) return null;
    value = value * BigInt(radix) + BigInt(digit);
  }
  if (negative) value = -value;
  const limit = 1n << BigInt(bits - 1);
  return value >= -limit && value < limit ? value : null;
}

/** UUID.fromString of Java: at most 36 characters, four dashes, every part parsed by Long.parseLong and masked to its width. */
export function javaUuid(text) {
  if (text.length > 36) return null;
  const dash1 = text.indexOf('-');
  const dash2 = text.indexOf('-', dash1 + 1);
  const dash3 = text.indexOf('-', dash2 + 1);
  const dash4 = text.indexOf('-', dash3 + 1);
  const dash5 = text.indexOf('-', dash4 + 1);
  if (dash4 < 0 || dash5 >= 0) return null;
  const parts = [text.slice(0, dash1), text.slice(dash1 + 1, dash2), text.slice(dash2 + 1, dash3), text.slice(dash3 + 1, dash4), text.slice(dash4 + 1)]
    .map((part) => javaParse(part, 16, 64));
  if (parts.some((part) => part === null)) return null;
  const most = ((parts[0] & 0xffffffffn) << 32n) | ((parts[1] & 0xffffn) << 16n) | (parts[2] & 0xffffn);
  const least = ((parts[3] & 0xffffn) << 48n) | (parts[4] & 0xffffffffffffn);
  const hex = (value, digits) => BigInt.asUintN(digits * 4, value).toString(16).padStart(digits, '0');
  return `${hex(most >> 32n, 8)}-${hex(most >> 16n, 4)}-${hex(most, 4)}-${hex(least >> 48n, 4)}-${hex(least, 12)}`;
}

/** The converter of Spring for a path variable of the type UUID: null where the request is refused with 400. */
export function springUuid(raw) {
  if (![...raw].some((character) => !javaWhitespace(character.codePointAt(0)))) return null;
  return javaUuid(javaTrim(raw));
}

/** NumberUtils.parseNumber for int (`bits` 32) or long (64): null for an empty value (a missing parameter) and for an unreadable one. */
export function springNumber(raw, bits) {
  if (raw === null || raw === '') return null;
  const text = [...raw].filter((character) => !javaWhitespace(character.codePointAt(0))).join('');
  const prefix = /^-?(0[xX]|#)/.exec(text);
  if (prefix) {
    // As Integer.decode and Long.decode: the sign goes in front of the digits before they are parsed, so the minimum of the type
    // (-0x80000000, -#8000000000000000) is read and one beyond it is refused (TASK-150, F6).
    const digits = text.slice(prefix[0].length);
    if (/^[+-]/.test(digits)) return null;
    return javaParse(`${text.startsWith('-') ? '-' : ''}${digits}`, 16, bits);
  }
  return javaParse(text, 10, bits);
}

/** The value of a whole number as Jackson binds it: `{ ok, value }`, where `ok` false is a body Jackson refuses. */
function jacksonWhole(value, bits) {
  if (value === null || value === undefined) return { ok: true, value: null };
  if (typeof value === 'number') {
    const cut = BigInt(Math.trunc(value));
    const limit = 1n << BigInt(bits - 1);
    return cut >= -limit && cut < limit ? { ok: true, value: cut } : { ok: false };
  }
  if (typeof value === 'string') {
    const text = javaTrim(value);
    if (text === '' || text === 'null') return { ok: true, value: null };
    const parsed = javaParse(text, 10, bits);
    return parsed === null ? { ok: false } : { ok: true, value: parsed };
  }
  return { ok: false };
}

/** The value of a String as Jackson binds it: a string, a number or a truth value become text, null stays none. */
function jacksonText(value) {
  if (value === null || value === undefined) return { ok: true, value: null };
  if (typeof value === 'string') return { ok: true, value };
  if (typeof value === 'number' || typeof value === 'boolean') return { ok: true, value: String(value) };
  return { ok: false };
}

const INT = 'int';
const LONG = 'long';
const TEXT = 'text';

/**
 * The routes of the AI assistance as the controllers map them: the path with its variables, the method, the parameters read from
 * the query and the properties of the body. `path` builds the path the stand in routes by from the converted variables.
 */
const ROUTES = [
  { pattern: /^\/requirements\/([^/]+)\/ai$/, methods: ['GET'], variables: ['uuid'], parameters: { revision: { kind: INT, required: true } },
    path: ([id]) => `/requirements/${id}/ai` },
  { pattern: /^\/requirements\/([^/]+)\/ai\/review$/, methods: ['POST'], variables: ['uuid'], body: { revision: INT, version: LONG, language: TEXT },
    path: ([id]) => `/requirements/${id}/ai/review` },
  { pattern: /^\/requirements\/([^/]+)\/ai\/review\/([^/]+)$/, methods: ['GET'], variables: ['uuid', 'uuid'], parameters: { field: { kind: TEXT } },
    path: ([id, run]) => `/requirements/${id}/ai/review/${run}` },
  { pattern: /^\/wiki\/pages\/([^/]+)\/ai$/, methods: ['GET'], variables: ['uuid'], parameters: { language: { kind: TEXT } },
    path: ([id]) => `/wiki/pages/${id}/ai` },
  { pattern: /^\/wiki\/pages\/([^/]+)\/ai\/revision$/, methods: ['POST'], variables: ['uuid'], parameters: { language: { kind: TEXT } },
    body: { revision: INT, section: INT, goal: TEXT, text: TEXT }, path: ([id]) => `/wiki/pages/${id}/ai/revision` },
  { pattern: /^\/wiki\/pages\/([^/]+)\/ai\/revision\/([^/]+)$/, methods: ['GET'], variables: ['uuid', 'uuid'], parameters: { language: { kind: TEXT } },
    path: ([id, run]) => `/wiki/pages/${id}/ai/revision/${run}` },
  { pattern: /^\/projects\/([^/]+)\/tickets\/([^/]+)\/ai$/, methods: ['GET'], variables: ['uuid', LONG], path: ([id, number]) => `/projects/${id}/tickets/${number}/ai` },
  { pattern: /^\/projects\/([^/]+)\/tickets\/([^/]+)\/ai\/summary$/, methods: ['POST'], variables: ['uuid', LONG], body: { language: TEXT },
    path: ([id, number]) => `/projects/${id}/tickets/${number}/ai/summary` },
  { pattern: /^\/projects\/([^/]+)\/tickets\/([^/]+)\/ai\/reply-draft$/, methods: ['POST'], variables: ['uuid', LONG], body: { channel: TEXT, goal: TEXT },
    path: ([id, number]) => `/projects/${id}/tickets/${number}/ai/reply-draft` },
  // The run and suggestion route of the AI module (AiController, TASK-150, F6): read and cancel.
  { pattern: /^\/ai\/runs\/([^/]+)$/, methods: ['GET', 'DELETE'], variables: ['uuid'], path: ([id]) => `/ai/runs/${id}` },
];
// A path under /ai that no mapping names, with or without a trailing slash, is 404 resource.not_found; so is /ai/runs without an id.
const UNMAPPED = [/^\/requirements\/[^/]+\/ai(\/.*)?$/, /^\/wiki\/pages\/[^/]+\/ai(\/.*)?$/, /^\/projects\/[^/]+\/tickets\/[^/]+\/ai(\/.*)?$/, /^\/ai\/runs(\/.*)?$/];

/** Whether a path (without /api/v1) belongs to a route whose transport the stand in models: the mapped and the unmapped AI paths. */
export const bindsTransport = (path) => ROUTES.some((route) => route.pattern.test(path)) || UNMAPPED.some((pattern) => pattern.test(path));

const refused = (status, code) => ({ refused: { status, code } });
const invalid = () => refused(400, 'request.invalid');

/**
 * What the server does with a request to a route of the AI assistance before the route runs. `null` for a request no such route
 * handles (it goes its usual way); `{ refused: { status, code } }` for a refusal of the library; else the request with converted
 * values: the path with canonical ids, the query with one value per parameter and the body as the record the route reads.
 */
export function bindAssistRequest(method, path, query, body, transport = null) {
  // Tomcat refuses a query with an unencoded square bracket before any filter, with a page of its own and no code.
  if (transport && /[[\]]/.test(transport.rawQuery)) return { refused: { status: 400, code: null, page: true } };
  const found = ROUTES.find((route) => route.pattern.test(path));
  if (!found) return UNMAPPED.some((pattern) => pattern.test(path)) ? refused(404, 'resource.not_found') : null;
  // Spring MVC: OPTIONS answers the methods of the mapping, HEAD runs a GET mapping without a body and is refused without a body
  // where only POST is mapped; any other method is 405 with the methods of the mapping in Allow.
  const allow = found.methods;
  if (method === 'OPTIONS') {
    return { refused: { status: 200, code: null, empty: true, allow: [...allow, ...(allow.includes('GET') ? ['HEAD'] : []), 'OPTIONS'] } };
  }
  if (method === 'HEAD' && !allow.includes('GET')) return { refused: { status: 405, code: null, empty: true, allow } };
  const mapped = method === 'HEAD' ? 'GET' : method;
  if (!allow.includes(mapped)) return { refused: { status: 405, code: 'request.method_not_allowed', allow } };
  const segments = found.pattern.exec(path).slice(1);
  const converted = [];
  for (const [index, kind] of found.variables.entries()) {
    let decoded;
    try {
      decoded = decodeURIComponent(segments[index]);
    } catch {
      return invalid();
    }
    if (kind === 'uuid') {
      const id = springUuid(decoded);
      if (id === null) return invalid();
      converted.push(id);
    } else {
      const number = springNumber(decoded, 64);
      if (number === null) return invalid();
      // A number no ticket has is looked up as 0, which no ticket has either; the stand in routes numbers of digits only.
      converted.push(number >= 1n && number <= BigInt(Number.MAX_SAFE_INTEGER) ? String(number) : '0');
    }
  }
  const bound = new URLSearchParams();
  for (const [name, parameter] of Object.entries(found.parameters ?? {})) {
    // RequestParamMethodArgumentResolver: without the name, the name with "[]" (TASK-150, F6).
    const values = query.has(name) ? query.getAll(name) : query.getAll(`${name}[]`);
    if (parameter.kind === INT) {
      const number = springNumber(values[0] ?? null, 32);
      if (number === null) return invalid();
      bound.set(name, String(number));
    } else if (values.length > 0) {
      bound.set(name, values.join(','));
    }
  }
  let record = body;
  if (found.body && transport) {
    // The bytes as the message converter of Jackson reads them: no bytes are no body (each route takes an optional body), bytes
    // without a media type or of a media type other than application/json or application/*+json are 415, bytes that are no
    // UTF-8 or no single JSON value are 400 (TASK-150, F6).
    const bytes = transport.raw;
    if (!bytes || bytes.length === 0) {
      body = null;
    } else {
      const type = (transport.headers['content-type'] ?? '').split(';')[0].replace(/^[\x00-\x20]+|[\x00-\x20]+$/g, '').toLowerCase();
      if (type !== 'application/json' && !/^application\/[^/]+\+json$/.test(type)) return refused(415, 'request.unsupported_media_type');
      try {
        body = JSON.parse(new TextDecoder('utf-8', { fatal: true }).decode(bytes));
      } catch {
        return invalid();
      }
    }
  }
  if (found.body) {
    if (body !== null && body !== undefined && (typeof body !== 'object' || Array.isArray(body))) return invalid();
    record = {};
    for (const [name, kind] of Object.entries(found.body)) {
      const value = body?.[name];
      const read = kind === TEXT ? jacksonText(value) : jacksonWhole(value, kind === LONG ? 64 : 32);
      if (!read.ok) return invalid();
      record[name] = typeof read.value === 'bigint' ? Number(read.value) : read.value;
    }
  }
  return { path: found.path(converted), method: mapped, query: bound, body: record };
}
