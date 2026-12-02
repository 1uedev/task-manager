// The state of the click (TASK-149, F1). An execution of the AI assistance is bound from the click on to the inputs the person
// decided on. Right before anything is written into a field or an editor, two things must still hold: the inputs of the page are
// still those of the click, and the page still holds the execution of that click. The page also drops an
// execution as soon as an input changes, so through the interface the later comparisons are second layers behind the first one;
// this function holds both in one place so each can be proven alone (tests/clickState.test.ts).

/** Whether {@code clicked}, the inputs of the click, are still {@code live}, the inputs of the page, and still {@code bound}, the inputs of the held execution. */
export function stillBound(clicked: string | null, live: string, bound: string | null): boolean {
  // No click is a null that never equals the inputs of the page, which are always a text.
  if (live !== clicked) return false;
  return bound === clicked;
}
