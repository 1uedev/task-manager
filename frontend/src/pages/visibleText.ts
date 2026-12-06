// The visible text of a stored document exactly as the server builds it (WikiDocument.plainText; TASK-148, F4 and F6): the
// source of the AI review for a description and the text of the search. Text nodes follow one another across marks, a hard break
// is a line break, every block, list item, table row and cell ends with a line break unless one is already there, images and
// horizontal rules have no text, the text of a link to a wiki page is left out but still separates the words around it, and
// white space at both ends is stripped as Java's String.strip does. The shared catalog contracts/cases/visible-text.json holds
// the server, this function and the stand in of the browser tests to the same texts.

/** A text node of the document with the place of its text in the visible text. */
export interface TextPiece {
  readonly node: { text: string };
  readonly from: number;
  readonly to: number;
}

export interface VisibleText {
  readonly text: string;
  /** The text nodes that show text, in order; their text is `text.slice(from, to)` where they lie inside the stripped text. */
  readonly pieces: readonly TextPiece[];
}

const LINE_AFTER = new Set(['paragraph', 'heading', 'blockquote', 'bulletList', 'orderedList', 'codeBlock', 'table', 'listItem', 'tableRow',
  'tableHeader', 'tableCell']);
const SEPARATOR = /^[\p{Zs}\p{Zl}\p{Zp}]$/u;

/** Character.isWhitespace of Java: separators without the three no break spaces, and the controls U+0009 to U+000D and U+001C to U+001F. */
export function javaWhitespace(codePoint: number): boolean {
  if ((codePoint >= 0x09 && codePoint <= 0x0d) || (codePoint >= 0x1c && codePoint <= 0x1f)) return true;
  if (codePoint === 0xa0 || codePoint === 0x2007 || codePoint === 0x202f) return false;
  return SEPARATOR.test(String.fromCodePoint(codePoint));
}

/** Java's String.strip: the text without white space at both ends, and where the kept part starts. */
export function javaStrip(value: string): { readonly text: string; readonly start: number } {
  let start = 0;
  let end = value.length;
  while (start < end && javaWhitespace(value.codePointAt(start)!)) start += value.codePointAt(start)! > 0xffff ? 2 : 1;
  while (end > start) {
    const last = value.charCodeAt(end - 1);
    const pair = last >= 0xdc00 && last <= 0xdfff && end - 2 >= start;
    const codePoint = pair ? value.codePointAt(end - 2)! : last;
    if (!javaWhitespace(codePoint)) break;
    end -= codePoint > 0xffff ? 2 : 1;
  }
  return { text: value.slice(start, end), start };
}

/**
 * The text as Java's String.strip gives it (TASK-149, F4). Every place of the AI assistance that compares or sends text the server
 * strips or tests with isBlank uses this and never JavaScript's trim, which also removes U+00A0, U+2007, U+202F and U+FEFF and keeps
 * U+001C to U+001F; the shared catalog contracts/cases/strip-whitespace.json holds both to the same code points.
 */
export const strip = (value: string): string => javaStrip(value).text;

/** Java's String.isBlank: empty or only white space in the sense of Character.isWhitespace. */
export const isBlank = (value: string): boolean => strip(value) === '';

/** Java's String.stripLeading and String.stripTrailing: white space in the sense of Character.isWhitespace at one end only. */
export const stripLeading = (value: string): string => value.slice(javaStrip(value).start);
export const stripTrailing = (value: string): string => {
  const { text, start } = javaStrip(value);
  return value.slice(0, start + text.length);
};

/**
 * Java's String.trim (TASK-150, F5): every code unit up to U+0020 at both ends, nothing else. The few server rules that trim
 * instead of strip (account names, display names, media types of a header) use this, never JavaScript's trim.
 */
export function javaTrim(value: string): string {
  let start = 0;
  let end = value.length;
  while (start < end && value.charCodeAt(start) <= 0x20) start += 1;
  while (end > start && value.charCodeAt(end - 1) <= 0x20) end -= 1;
  return value.slice(start, end);
}

/** The value through a strip or trim of Java when it is present, else undefined: the place of JavaScript's `value?.trim()`. */
export const present = (cut: (value: string) => string, value: string | null | undefined): string | undefined =>
  value === null || value === undefined ? undefined : cut(value);

interface Node {
  readonly type?: unknown;
  readonly text?: unknown;
  readonly content?: unknown;
  readonly marks?: unknown;
}

const internalLink = (node: Node) => Array.isArray(node.marks) && node.marks.some((mark) => typeof mark === 'object' && mark !== null
  && (mark as { type?: unknown }).type === 'link'
  && typeof (mark as { attrs?: { href?: unknown } }).attrs?.href === 'string'
  && ((mark as { attrs: { href: string } }).attrs.href).startsWith('wiki:'));

/** The visible text of a document and its text nodes with their places, without changing the document. */
export function visibleTextOf(document: unknown): VisibleText {
  let out = '';
  const pieces: { node: { text: string }; from: number; to: number }[] = [];
  const walk = (value: unknown) => {
    if (typeof value !== 'object' || value === null) return;
    const node = value as Node;
    if (node.type === 'text') {
      if (typeof node.text !== 'string') return;
      if (!internalLink(node)) {
        pieces.push({ node: node as { text: string }, from: out.length, to: out.length + node.text.length });
        out += node.text;
      } else if (out !== '' && !javaWhitespace(out.charCodeAt(out.length - 1))) {
        // The left out text still separates the words around it.
        out += ' ';
      }
      return;
    }
    if (node.type === 'hardBreak') {
      out += '\n';
      return;
    }
    if (node.type === 'image' || node.type === 'horizontalRule') return;
    if (Array.isArray(node.content)) node.content.forEach(walk);
    if (typeof node.type === 'string' && LINE_AFTER.has(node.type) && out !== '' && !out.endsWith('\n')) out += '\n';
  };
  walk(document);
  const stripped = javaStrip(out);
  return {
    text: stripped.text,
    pieces: pieces.map((piece) => ({ node: piece.node, from: piece.from - stripped.start, to: piece.to - stripped.start })),
  };
}

/** The visible text alone. */
export const visibleText = (document: unknown): string => visibleTextOf(document).text;
