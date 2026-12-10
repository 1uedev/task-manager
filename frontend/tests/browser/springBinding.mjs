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

/** Days from 1970-01-01 of a date of the proleptic Gregorian calendar, as BigInt (algorithm of Howard Hinnant). */
function daysFromCivil(year, month, day) {
  const y = BigInt(year) - (month <= 2 ? 1n : 0n);
  const era = (y >= 0n ? y : y - 399n) / 400n;
  const yoe = y - era * 400n;
  const doy = BigInt(Math.floor((153 * (month + (month > 2 ? -3 : 9)) + 2) / 5) + day - 1);
  const doe = yoe * 365n + yoe / 4n - yoe / 100n + doy;
  return era * 146097n + doe - 719468n;
}

const INSTANT = /^([+-]?)(\d{4,10})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.(\d{0,9}))?(?:([Zz])|([+-])(\d{2}):(\d{2})(?::(\d{2}))?)$/i;

/**
 * Instant.parse of Java (DateTimeFormatter.ISO_INSTANT): the nanoseconds since the epoch as a BigInt, or null where Java throws.
 * A year of four digits with no sign or a minus, of five to ten digits with a sign; two digits for month, day, hour, minute and
 * second (a real date, hour 24 only at 24:00:00, second 60 as a leap second); up to nine fraction digits; `Z` or an offset
 * `+HH:MM` or `+HH:MM:SS` of at most 18 hours; T and Z in either case (TASK-155, F6); never a year zero with a minus sign (TASK-157, F6).
 */
export function javaInstant(text) {
  const found = INSTANT.exec(text);
  if (!found) return null;
  const [, sign, digits, mo, da, ho, mi, se, fraction = '', zulu, offsetSign, offsetHours, offsetMinutes, offsetSeconds] = found;
  // EXCEEDS_PAD: a plus sign only where the year needs more than four digits, never one without a sign beyond them.
  if (sign === '+' && digits.length === 4) return null;
  if (sign === '' && digits.length > 4) return null;
  // The year zero with a minus sign ("-0000", "-00000") is refused by the strict parser of Java (TASK-157, F6).
  if (sign === '-' && /^0+$/.test(digits)) return null;
  const year = Number(sign === '-' ? `-${digits}` : digits);
  const month = Number(mo);
  const day = Number(da);
  let hour = Number(ho);
  const minute = Number(mi);
  let second = Number(se);
  if (month < 1 || month > 12 || day < 1 || minute > 59 || second > 60 || hour > 24) return null;
  // A leap second only as 23:59:60 as written.
  if (second === 60 && !(hour === 23 && minute === 59)) return null;
  const leap = (year % 4 === 0 && year % 100 !== 0) || year % 400 === 0;
  if (day > [31, leap ? 29 : 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][month - 1]) return null;
  const nanos = BigInt(fraction.padEnd(9, '0'));
  let extraDays = 0n;
  if (hour === 24) {
    if (minute !== 0 || second !== 0 || nanos !== 0n) return null;
    hour = 0;
    extraDays = 1n;
  }
  if (second === 60) second = 59;
  let offset = 0n;
  if (!zulu) {
    const seconds = BigInt(Number(offsetHours) * 3600 + Number(offsetMinutes) * 60 + Number(offsetSeconds ?? 0));
    if (Number(offsetHours) > 18 || Number(offsetMinutes) > 59 || Number(offsetSeconds ?? 0) > 59 || seconds > 18n * 3600n) return null;
    offset = offsetSign === '-' ? -seconds : seconds;
  }
  const days = daysFromCivil(year, month, day) + extraDays;
  const epochSeconds = days * 86400n + BigInt(hour * 3600 + minute * 60 + second) - offset;
  // Instant.MIN and MAX: the year of the result lies within one billion.
  if (year > 1_000_000_000 || year < -1_000_000_000) return null;
  return epochSeconds * 1_000_000_000n + nanos;
}

/** The charset parameter of a Content-Type header: its value in lower case without quotes, or null without one. */
function charsetOf(header) {
  for (const parameter of header.split(';').slice(1)) {
    const at = parameter.indexOf('=');
    if (at < 0) continue;
    if (parameter.slice(0, at).replace(/^[\x00-\x20]+|[\x00-\x20]+$/g, '').toLowerCase() !== 'charset') continue;
    return parameter.slice(at + 1).replace(/^[\x00-\x20]+|[\x00-\x20]+$/g, '').replace(/^"(.*)"$/, '$1').toLowerCase();
  }
  return null;
}

const JACKSON_ENCODINGS = new Set(['utf-8', 'utf8', 'utf-16', 'utf-16be', 'utf-16le', 'utf-32', 'utf-32be', 'utf-32le']);
const SINGLE_BYTE = new Map([['iso-8859-1', 'latin1'], ['latin1', 'latin1'], ['us-ascii', 'ascii'], ['ascii', 'ascii'], ['windows-1252', 'windows-1252']]);

/** The text of a JSON body as the message converter reads it, or `unsupported` for a charset name Java does not know. */
function decodeJsonBody(bytes, charset) {
  if (charset !== null && !JACKSON_ENCODINGS.has(charset)) {
    const single = SINGLE_BYTE.get(charset);
    if (single === undefined) return { unsupported: true };
    // InputStreamReader replaces what it cannot decode; Latin-1 maps every byte, ASCII turns a byte above 127 into U+FFFD.
    if (single === 'latin1') return { text: Buffer.from(bytes).toString('latin1') };
    if (single === 'ascii') return { text: [...bytes].map((byte) => (byte < 128 ? String.fromCharCode(byte) : '\uFFFD')).join('') };
    return { text: new TextDecoder('windows-1252').decode(bytes) };
  }
  // ByteSourceJsonBootstrapper: a byte order mark, else the pattern of null bytes in the first four bytes, else UTF-8.
  const b = [...bytes.subarray(0, 4)];
  let encoding = 'utf-8';
  if (b[0] === 0xef && b[1] === 0xbb && b[2] === 0xbf) encoding = 'utf-8';
  else if (b[0] === 0x00 && b[1] === 0x00 && b[2] === 0xfe && b[3] === 0xff) encoding = 'utf-32be';
  else if (b[0] === 0xff && b[1] === 0xfe && b[2] === 0x00 && b[3] === 0x00) encoding = 'utf-32le';
  else if (b[0] === 0xfe && b[1] === 0xff) encoding = 'utf-16be';
  else if (b[0] === 0xff && b[1] === 0xfe) encoding = 'utf-16le';
  else if (b.length === 4 && b[0] === 0 && b[1] === 0 && b[2] === 0) encoding = 'utf-32be';
  else if (b.length === 4 && b[1] === 0 && b[2] === 0 && b[3] === 0) encoding = 'utf-32le';
  else if (b[0] === 0 && b[1] !== 0) encoding = 'utf-16be';
  else if (b[1] === 0 && b[0] !== 0) encoding = 'utf-16le';
  try {
    if (encoding.startsWith('utf-32')) {
      const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
      const little = encoding === 'utf-32le';
      let at = 0;
      if (view.getUint32(0, false) === 0x0000feff && !little) at = 4;
      if (view.getUint32(0, true) === 0x0000feff && little) at = 4;
      let text = '';
      for (; at + 4 <= bytes.length; at += 4) text += String.fromCodePoint(view.getUint32(at, little));
      return { text };
    }
    const label = encoding === 'utf-16be' ? 'utf-16be' : encoding === 'utf-16le' ? 'utf-16le' : 'utf-8';
    return { text: new TextDecoder(label, { fatal: true }).decode(bytes) };
  } catch {
    // Malformed bytes or a value beyond U+10FFFF: Jackson refuses the body, so the text is none and JSON.parse refuses it.
    return { text: '\u0000' };
  }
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

/**
 * The value of a whole number as Jackson binds it: `{ ok, value }`, where `ok` false is a body Jackson refuses. `source` is the text
 * of the JSON number token when the value came from one (TASK-157, F6): a token without fraction and exponent is an integer of any
 * size, read exactly (BigInteger) and refused when no int or long holds it; a token with a fraction or exponent is a double that
 * Jackson range checks as it is, before it cuts the fraction, so `2147483647.9` is refused for an int although `2147483647.0` is not.
 */
function jacksonWhole(value, bits, source = null) {
  if (value === null || value === undefined) return { ok: true, value: null };
  if (typeof value === 'number') {
    const max = (1n << BigInt(bits - 1)) - 1n;
    const min = -(1n << BigInt(bits - 1));
    // Without a token text (a body that did not come through the transport) a whole JavaScript number counts as an integer token.
    const integerToken = source !== null ? !/[.eE]/.test(source) : Number.isInteger(value);
    if (integerToken && Number.isFinite(value)) {
      const exact = source !== null ? BigInt(source) : BigInt(value);
      return exact >= min && exact <= max ? { ok: true, value: exact } : { ok: false };
    }
    // A JSON number of an exponent beyond a double is Infinity in JavaScript; Jackson refuses what no int or long holds, so it is
    // no value here either, never an error of the stand in (TASK-153, F6).
    if (!Number.isFinite(value)) return { ok: false };
    // The check is on the double itself, with the limits as doubles (Jackson: MIN_INT_D, MAX_INT_D, MIN_LONG_D, MAX_LONG_D).
    if (value < Number(min) || value > Number(max)) return { ok: false };
    const cut = BigInt(Math.trunc(value));
    return { ok: true, value: cut > max ? max : cut < min ? min : cut };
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
function jacksonText(value, source = null) {
  if (value === null || value === undefined) return { ok: true, value: null };
  if (typeof value === 'string') return { ok: true, value };
  // A number becomes the text of its token (TASK-157, F6), also where JavaScript would write it in another form or as Infinity.
  if (typeof value === 'number') return { ok: true, value: source ?? String(value) };
  if (typeof value === 'boolean') return { ok: true, value: String(value) };
  return { ok: false };
}

/**
 * A Boolean as Jackson binds it (TASK-153, F6): a truth value; a whole number (not zero is true); a string after Java trim that is
 * true, True or TRUE, false, False or FALSE, empty or "null" (no value); nothing else, and no number with a fraction.
 */
function jacksonBool(value, source = null) {
  if (value === null || value === undefined) return { ok: true, value: null };
  if (typeof value === 'boolean') return { ok: true, value };
  if (typeof value === 'number') {
    // The token decides, not the JavaScript number (TASK-157, F6): a token with a fraction or exponent is no whole number for
    // Jackson (`1.0`, `0.0`, `1e0`, `-0.0`), and a token without them is one of any size: not zero is true, also where the digits
    // are beyond a double (310 nines are true here as they are for Jackson, never Infinity).
    if (source !== null) return /[.eE]/.test(source) ? { ok: false } : { ok: true, value: !/^-?0$/.test(source) };
    return Number.isInteger(value) ? { ok: true, value: value !== 0 } : { ok: false };
  }
  if (typeof value === 'string') {
    const text = javaTrim(value);
    if (text === '' || text === 'null') return { ok: true, value: null };
    if (/^(true|True|TRUE)$/.test(text)) return { ok: true, value: true };
    if (/^(false|False|FALSE)$/.test(text)) return { ok: true, value: false };
  }
  return { ok: false };
}

/**
 * A UUID as Jackson binds it (TASK-153, F6): a string after Java trim in the form of 36 characters with the dashes in place and
 * hexadecimal digits (upper or lower case), or the 22 characters of base64 without padding; empty is no value; any other value
 * is refused. The result is the canonical lower case form. The limit: other base64 forms (with padding) are not modeled.
 */
function jacksonUuid(value) {
  if (value === null || value === undefined) return { ok: true, value: null };
  if (typeof value !== 'string') return { ok: false };
  const text = javaTrim(value);
  if (text === '') return { ok: true, value: null };
  if (/^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$/.test(text)) return { ok: true, value: text.toLowerCase() };
  if (/^[A-Za-z0-9+/]{22}$/.test(text)) {
    const hex = Buffer.from(`${text}==`, 'base64').toString('hex');
    if (hex.length === 32) return { ok: true, value: `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}` };
  }
  return { ok: false };
}

const INT = 'int';
const LONG = 'long';
const MAX_SAFE = BigInt(Number.MAX_SAFE_INTEGER);
const TEXT = 'text';
const BOOL = 'bool';
const UUIDV = 'uuidv';

// The records of the AI administration as the controllers bind them (TASK-153, F6).
const PROVIDER = { kind: TEXT, name: TEXT, baseUrl: TEXT, apiKey: TEXT, caCertificate: TEXT, dataPath: TEXT, enabled: BOOL };
const MODEL = { providerId: UUIDV, name: TEXT, modelKey: TEXT, contextTokens: INT, outputTokens: INT, enabled: BOOL };
const ASSIGNMENT = { modelId: UUIDV, enabled: BOOL };
const LIMITS = { personDaily: INT, companyDaily: INT };
const DRAFT = { name: TEXT, content: TEXT };
const TRIAL = { sample: TEXT, goal: TEXT };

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
  // The status and the administration of the AI module (TASK-153, F6). The bodies of these routes are required (`required`: no body
  // and the JSON value null are 400), they are bound per method; parameters with a default take an empty value as none.
  { pattern: /^\/ai\/status$/, methods: ['GET'], variables: [], path: () => '/ai/status' },
  { pattern: /^\/ai\/admin\/providers$/, methods: ['GET', 'POST'], variables: [], bodies: { POST: { required: true, fields: PROVIDER } },
    path: () => '/ai/admin/providers' },
  { pattern: /^\/ai\/admin\/providers\/([^/]+)$/, methods: ['PUT', 'DELETE'], variables: ['uuid'], bodies: { PUT: { required: true, fields: PROVIDER } },
    path: ([id]) => `/ai/admin/providers/${id}` },
  { pattern: /^\/ai\/admin\/providers\/([^/]+)\/check$/, methods: ['POST'], variables: ['uuid'], path: ([id]) => `/ai/admin/providers/${id}/check` },
  { pattern: /^\/ai\/admin\/models$/, methods: ['GET', 'POST'], variables: [], bodies: { POST: { required: true, fields: MODEL } }, path: () => '/ai/admin/models' },
  { pattern: /^\/ai\/admin\/models\/([^/]+)$/, methods: ['PUT', 'DELETE'], variables: ['uuid'], bodies: { PUT: { required: true, fields: MODEL } },
    path: ([id]) => `/ai/admin/models/${id}` },
  { pattern: /^\/ai\/admin\/models\/([^/]+)\/check$/, methods: ['POST'], variables: ['uuid'], path: ([id]) => `/ai/admin/models/${id}/check` },
  { pattern: /^\/ai\/admin\/assignments$/, methods: ['GET'], variables: [], path: () => '/ai/admin/assignments' },
  { pattern: /^\/ai\/admin\/assignments\/([^/]+)$/, methods: ['PUT'], variables: [TEXT], bodies: { PUT: { required: true, fields: ASSIGNMENT } },
    path: ([useCase]) => `/ai/admin/assignments/${useCase}` },
  { pattern: /^\/ai\/admin\/limits$/, methods: ['GET', 'PUT'], variables: [], bodies: { PUT: { required: true, fields: LIMITS } }, path: () => '/ai/admin/limits' },
  { pattern: /^\/ai\/admin\/skills$/, methods: ['GET'], variables: [], path: () => '/ai/admin/skills' },
  { pattern: /^\/ai\/admin\/skills\/([^/]+)\/([^/]+)$/, methods: ['GET'], variables: [TEXT, TEXT], path: ([useCase, language]) => `/ai/admin/skills/${useCase}/${language}` },
  { pattern: /^\/ai\/admin\/skills\/([^/]+)\/([^/]+)\/draft$/, methods: ['PUT', 'DELETE'], variables: [TEXT, TEXT], bodies: { PUT: { required: true, fields: DRAFT } },
    path: ([useCase, language]) => `/ai/admin/skills/${useCase}/${language}/draft` },
  { pattern: /^\/ai\/admin\/skills\/([^/]+)\/([^/]+)\/(activate|restore)$/, methods: ['POST'], variables: [TEXT, TEXT],
    path: ([useCase, language], action) => `/ai/admin/skills/${useCase}/${language}/${action}` },
  { pattern: /^\/ai\/admin\/skills\/([^/]+)\/([^/]+)\/trial$/, methods: ['POST'], variables: [TEXT, TEXT], bodies: { POST: { required: true, fields: TRIAL } },
    path: ([useCase, language]) => `/ai/admin/skills/${useCase}/${language}/trial` },
  { pattern: /^\/ai\/admin\/usage$/, methods: ['GET'], variables: [], parameters: { days: { kind: INT, optional: true } }, path: () => '/ai/admin/usage' },
  { pattern: /^\/ai\/admin\/runs$/, methods: ['GET'], variables: [], parameters: { limit: { kind: INT, optional: true }, before: { kind: TEXT } },
    path: () => '/ai/admin/runs' },
];
// A path under /ai that no mapping names, with or without a trailing slash, is 404 resource.not_found; so is /ai/runs without an id.
const UNMAPPED = [/^\/requirements\/[^/]+\/ai(\/.*)?$/, /^\/wiki\/pages\/[^/]+\/ai(\/.*)?$/, /^\/projects\/[^/]+\/tickets\/[^/]+\/ai(\/.*)?$/, /^\/ai\/runs(\/.*)?$/,
  /^\/ai\/status(\/.*)?$/, /^\/ai\/admin(\/.*)?$/];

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
    } else if (kind === TEXT) {
      // A path variable of the type String is passed as it is; what it names is decided by the route (TASK-153, F6).
      converted.push(decoded);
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
      // A parameter with a default takes an empty value as none (TASK-153, F6).
      if (parameter.optional && (values.length === 0 || values[0] === '')) continue;
      const number = springNumber(values[0] ?? null, 32);
      if (number === null) return invalid();
      bound.set(name, String(number));
    } else if (values.length > 0) {
      bound.set(name, values.join(','));
    }
  }
  let record = body;
  const sources = new Map();
  // The body of the route for this method: an optional one (the assistance routes) or a required one (the administration).
  const spec = found.bodies ? found.bodies[mapped] ?? null : found.body ? { required: false, fields: found.body } : null;
  if (spec && transport) {
    // The bytes as the message converter of Jackson reads them: no bytes are no body (a required body then is 400, an optional
    // one is empty), bytes without a media type or of a media type other than application/json or application/*+json are 415,
    // bytes that are no UTF-8 or no single JSON value are 400 (TASK-150 and TASK-153, F6). The charset parameter is read as
    // AbstractJacksonHttpMessageConverter does (TASK-155, F6): none, UTF-8, UTF-16 or UTF-32 leave the encoding to Jackson, which
    // takes it from the bytes (byte order mark or the pattern of null bytes) and refuses malformed UTF-8; ISO-8859-1, US-ASCII
    // and windows-1252 decode the bytes with that charset; a name Java does not know is 415.
    const bytes = transport.raw;
    if (!bytes || bytes.length === 0) {
      body = null;
    } else {
      const header = transport.headers['content-type'] ?? '';
      const type = header.split(';')[0].replace(/^[\x00-\x20]+|[\x00-\x20]+$/g, '').toLowerCase();
      if (type !== 'application/json' && !/^application\/[^/]+\+json$/.test(type)) return refused(415, 'request.unsupported_media_type');
      const decoded = decodeJsonBody(bytes, charsetOf(header));
      if (decoded.unsupported) return refused(415, 'request.unsupported_media_type');
      try {
        // The source text of every number of the body (TASK-155 and TASK-157, F6): Jackson reads a truth value from a whole number
        // only, an int from an integer token exactly and from a decimal token by its double value, and JavaScript reads `1.0`,
        // `1e0` and a token of 310 nines in a way none of these do; the texts of the keys of the body are kept.
        const numbers = [];
        const parsed = JSON.parse(decoded.text, function (key, value, context) {
          if (typeof value === 'number' && typeof context?.source === 'string') numbers.push([this, key, context.source]);
          return value;
        });
        body = parsed;
        for (const [holder, key, text] of numbers) if (holder === parsed) sources.set(key, text);
      } catch {
        return invalid();
      }
    }
  }
  if (spec) {
    if (spec.required && (body === null || body === undefined)) return invalid();
    if (body !== null && body !== undefined && (typeof body !== 'object' || Array.isArray(body))) return invalid();
    record = {};
    for (const [name, kind] of Object.entries(spec.fields)) {
      const value = body?.[name];
      const read = kind === TEXT ? jacksonText(value, sources.get(name) ?? null) : kind === BOOL ? jacksonBool(value, sources.get(name) ?? null) : kind === UUIDV ? jacksonUuid(value)
        : jacksonWhole(value, kind === LONG ? 64 : 32, sources.get(name) ?? null);
      if (!read.ok) return invalid();
      // A whole number a double holds exactly (up to 2^53 - 1) is handed over as a number; a larger long stays the exact BigInt, so
      // two longs a double cannot tell apart stay two values at the route, as at the server (TASK-158, F6).
      record[name] = typeof read.value === 'bigint' ? (read.value >= -MAX_SAFE && read.value <= MAX_SAFE ? Number(read.value) : read.value) : read.value;
    }
  }
  return { path: found.path(converted, ...segments.slice(found.variables.length)), method: mapped, query: bound, body: record };
}
