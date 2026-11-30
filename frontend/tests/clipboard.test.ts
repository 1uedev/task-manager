import assert from 'node:assert/strict';
import { test } from 'node:test';
import { clipboardBusy, writeClipboard } from '../src/app/clipboard.ts';

// TASK-145, F1: one write of the AI assistance into the clipboard at a time for the whole page, held until the write ended.

type Pending = { readonly text: string; readonly resolve: () => void; readonly reject: (error: Error) => void };

function heldClipboard(): Pending[] {
  const writes: Pending[] = [];
  Object.defineProperty(globalThis, 'navigator', { configurable: true, value: { clipboard: { writeText: (text: string) =>
    new Promise<void>((resolve, reject) => { writes.push({ text, resolve, reject }); }) } } });
  return writes;
}

test('a second write while one is open writes nothing, and the lock ends with the first write', async () => {
  const writes = heldClipboard();
  assert.equal(clipboardBusy(), false);
  const first = writeClipboard('eins');
  assert.equal(clipboardBusy(), true, 'busy from the start of the write');
  // The answer comes at once, without waiting for the open write.
  const second = await Promise.race([writeClipboard('zwei'), new Promise((resolve) => setTimeout(() => resolve('still open'), 50))]);
  assert.equal(second, 'busy');
  assert.deepEqual(writes.map((write) => write.text), ['eins'], 'the second text never reaches the clipboard');
  writes[0]?.resolve();
  assert.equal(await first, 'written');
  assert.equal(clipboardBusy(), false);
  const third = writeClipboard('drei');
  writes[1]?.resolve();
  assert.equal(await third, 'written');
});

test('a failed write ends the lock as well, and a missing clipboard counts as a failure', async () => {
  const writes = heldClipboard();
  const first = writeClipboard('eins');
  writes[0]?.reject(new Error('denied'));
  assert.equal(await first, 'failed');
  assert.equal(clipboardBusy(), false);
  Object.defineProperty(globalThis, 'navigator', { configurable: true, value: {} });
  assert.equal(await writeClipboard('zwei'), 'failed');
  assert.equal(clipboardBusy(), false);
});
