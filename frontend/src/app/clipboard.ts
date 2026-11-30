import { useSyncExternalStore } from 'react';

// One write of the AI assistance into the clipboard at a time for the whole page (TASK-145, F1). The lock lives outside every
// view, so it holds when a view is built anew after a refusal or the ticket changes, and it ends only when the running write
// ended, whether it succeeded or not. A view that is no longer shown starts no write; the lock covers the open write only.

export type ClipboardWrite = 'written' | 'failed' | 'busy';

let busy = false;
const listeners = new Set<() => void>();

function changed() {
  for (const listener of listeners) listener();
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

/** Whether a write of the AI assistance into the clipboard is still open. */
export function clipboardBusy(): boolean {
  return busy;
}

/** Renders again when a write begins or ends. */
export function useClipboardBusy(): boolean {
  return useSyncExternalStore(subscribe, clipboardBusy, clipboardBusy);
}

/** Writes the text when no other write is open: `busy` without a write, else `written` or `failed` once the write ended. */
export async function writeClipboard(text: string): Promise<ClipboardWrite> {
  if (busy) return 'busy';
  busy = true;
  changed();
  try {
    await navigator.clipboard.writeText(text);
    return 'written';
  } catch {
    return 'failed';
  } finally {
    busy = false;
    changed();
  }
}
