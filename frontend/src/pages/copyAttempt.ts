// The copies of one shown ticket summary as one state model (TASK-147, rule 12, after F1 of the follow up review of TASK-145).
//
// A copy attempt begins with the click on "Kopieren" and ends with its notice, its refusal or when a newer check overtook it.
// The person learns to copy again ("Bitte noch einmal kopieren") only for the newest attempt of the execution, only when a
// newer check overtook it, at its own check or during its write into the clipboard, and only while the newest check of the
// execution confirmed usable content. Once the newest check refused the content after the attempt began, that attempt never
// gets the hint again, not even when a later check confirms the same execution and the overtaken copy ends only after that.
// A new attempt, a new execution or a view built anew starts without that refusal.
//
// The model is a pure function of the events so that every order of them can be tested (frontend/tests/copyAttempt.test.ts).

/** What the newest check of the execution answered: nothing yet, usable content, or no usable content. */
export type Newest = 'pending' | 'usable' | 'unusable';

export interface CopyAttempts {
  /** The newest copy attempt of the execution, null before the first one. */
  readonly attempt: number | null;
  /** A newer check overtook this attempt, at its check or during its write. */
  readonly overtaken: boolean;
  /** The newest check refused the content after this attempt began; final for this attempt. */
  readonly refused: boolean;
  /** The answer of the newest check of the execution. */
  readonly newest: Newest;
}

export type CopyEvent =
  /** A new execution starts: nothing of an earlier one counts. */
  | { readonly kind: 'run' }
  /** A copy attempt begins; its own check follows at once. */
  | { readonly kind: 'copy'; readonly attempt: number }
  /** A check of the execution begins, the one of a copy or an automatic one. */
  | { readonly kind: 'check' }
  /** The check that is still the newest one answered, with or without usable content. */
  | { readonly kind: 'answer'; readonly usable: boolean }
  /** A newer check overtook the attempt, at its own check or during its write into the clipboard. */
  | { readonly kind: 'overtaken'; readonly attempt: number };

export const NO_COPY: CopyAttempts = { attempt: null, overtaken: false, refused: false, newest: 'pending' };

export function copyStep(state: CopyAttempts, event: CopyEvent): CopyAttempts {
  switch (event.kind) {
    case 'run':
      return NO_COPY;
    case 'copy':
      return { attempt: event.attempt, overtaken: false, refused: false, newest: state.newest };
    case 'check':
      return { ...state, newest: 'pending' };
    case 'answer':
      return event.usable
        ? { ...state, newest: 'usable' }
        : { ...state, newest: 'unusable', refused: state.refused || state.attempt !== null };
    case 'overtaken':
      return event.attempt === state.attempt ? { ...state, overtaken: true } : state;
  }
}

/** Whether the person is asked to copy again. The view hides it further while a noticed change waits for its check. */
export function copyAgain(state: CopyAttempts): boolean {
  return state.attempt !== null && state.overtaken && !state.refused && state.newest === 'usable';
}
