// The state of the click (TASK-149, F1). An execution of the AI assistance is bound from the click on to the inputs the person
// decided on. Right before anything is written into a field or an editor, two things must still hold: the inputs of the page are
// still those of the click, and the page still holds the execution of that click. The page also drops an
// execution as soon as an input changes, so through the interface the later comparisons are second layers behind the first one;
// this function holds both in one place so each can be proven alone (tests/clickState.test.ts).

import { isBlank } from './visibleText.ts';

/** Whether {@code clicked}, the inputs of the click, are still {@code live}, the inputs of the page, and still {@code bound}, the inputs of the held execution. */
export function stillBound(clicked: string | null, live: string, bound: string | null): boolean {
  // No click is a null that never equals the inputs of the page, which are always a text.
  if (live !== clicked) return false;
  return bound === clicked;
}

/**
 * What happens with a draft that arrives (TASK-150, F1), decided from the raw text of the reply field at the click and now:
 * {@code insert} only when the field was blank at the click (Java's isBlank) and is still exactly that text, character by
 * character; {@code keep_changed} when the field changed in any way while the draft was written (typed white space, cleared own
 * text, anything), so the person sees why; {@code keep_own_text} when an own text stood there at the click and is unchanged.
 * Both keeps hold the draft until the person chooses to replace the text.
 */
export type DraftArrival = 'insert' | 'keep_own_text' | 'keep_changed';

export function draftArrival(atClick: string, now: string): DraftArrival {
  if (now !== atClick) return 'keep_changed';
  return isBlank(atClick) ? 'insert' : 'keep_own_text';
}
