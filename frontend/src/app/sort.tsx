import { useMemo, useState, type ReactNode } from 'react';
import { useI18n } from '../i18n/I18nProvider.tsx';

export type Sort<K extends string> = { readonly column: K; readonly descending: boolean } | null;

// Sorting of a loaded list in the browser (TASK-180). Without a chosen column the order of the server stays.
export function useSort<T, K extends string>(
  rows: readonly T[],
  columns: Readonly<Record<K, (row: T) => string>>,
): {
  readonly sorted: readonly T[];
  readonly sort: Sort<K>;
  readonly toggle: (column: K) => void;
} {
  const { language } = useI18n();
  const [sort, setSort] = useState<Sort<K>>(null);
  const collator = useMemo(() => new Intl.Collator(language, { sensitivity: 'base', numeric: true }), [language]);
  const sorted = sort === null ? rows : [...rows].sort((a, b) => {
    const order = collator.compare(columns[sort.column](a), columns[sort.column](b));
    return sort.descending ? -order : order;
  });
  const toggle = (column: K) => setSort((current) => ({ column, descending: current?.column === column && !current.descending }));
  return { sorted, sort, toggle };
}

// A column head that sorts. The direction is named for screen readers by aria-sort and shown by an arrow.
export function SortHeader<K extends string>({ column, sort, onToggle, children }: {
  readonly column: K;
  readonly sort: Sort<K>;
  readonly onToggle: (column: K) => void;
  readonly children: ReactNode;
}) {
  const active = sort?.column === column;
  return (
    <th scope="col" aria-sort={active ? (sort.descending ? 'descending' : 'ascending') : undefined}>
      <button type="button" className="sort" onClick={() => onToggle(column)}>
        {children}
        <span aria-hidden="true">{active ? (sort.descending ? ' ▼' : ' ▲') : ''}</span>
      </button>
    </th>
  );
}
