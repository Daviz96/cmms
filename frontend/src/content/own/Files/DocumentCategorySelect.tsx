import { FormControl, InputLabel, MenuItem, Select } from '@mui/material';
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { useDispatch, useSelector } from '../../../store';
import { getCategories } from '../../../slices/category';
import {
  DOCUMENT_CATEGORIES_PATH,
  DocumentCategory
} from '../../../models/owns/file';

/**
 * Document categories of the company (Kategorie > Dokumenty), loaded once and shared through the
 * categories slice, so a change made in the Categories page is visible here without reload.
 */
export function useDocumentCategories(): {
  categories: DocumentCategory[];
  loading: boolean;
} {
  const dispatch = useDispatch();
  const { categories, loading } = useSelector((state) => state.categories);
  const list = categories[DOCUMENT_CATEGORIES_PATH];
  useEffect(() => {
    if (!list && !loading[DOCUMENT_CATEGORIES_PATH])
      dispatch(getCategories(DOCUMENT_CATEGORIES_PATH)).catch(() => {});
  }, []);
  const sorted = [...((list as DocumentCategory[]) ?? [])].sort((a, b) =>
    a.name.localeCompare(b.name, 'pl')
  );
  return { categories: sorted, loading: !!loading[DOCUMENT_CATEGORIES_PATH] };
}

interface Props {
  value: number | '';
  onChange: (value: number | '') => void;
  label: string;
  /** Text of the empty option ("none" by default). */
  emptyLabel?: string;
  /** Category currently on the document, kept selectable even if no longer listed. */
  current?: { id: number; name: string } | null;
}

export default function DocumentCategorySelect({
  value,
  onChange,
  label,
  emptyLabel,
  current
}: Props) {
  const { t }: { t: any } = useTranslation();
  const { categories } = useDocumentCategories();
  const options =
    current && !categories.some((c) => c.id === current.id)
      ? [...categories, current]
      : categories;
  const known = value === '' || options.some((c) => c.id === value);
  return (
    <FormControl fullWidth size="small">
      <InputLabel>{label}</InputLabel>
      <Select
        value={known ? value : ''}
        label={label}
        onChange={(event) => {
          const selected = event.target.value as number | '';
          onChange(selected === '' ? '' : Number(selected));
        }}
      >
        <MenuItem value="">
          <em>{emptyLabel ?? t('dc_none')}</em>
        </MenuItem>
        {options.map((category) => (
          <MenuItem key={category.id} value={category.id}>
            {category.name}
          </MenuItem>
        ))}
      </Select>
    </FormControl>
  );
}
