import {
  Alert,
  Button,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
  Typography
} from '@mui/material';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { FileLibraryItem } from '../../../models/owns/file';
import { useDispatch } from '../../../store';
import { editDocument } from '../../../slices/file';
import { getErrorMessage } from '../../../utils/api';
import DocumentCategorySelect from './DocumentCategorySelect';

interface Props {
  file: FileLibraryItem | null;
  onClose: () => void;
  onSaved: () => void;
}

/** Extension of a file name ("pdf" for "DTR.pdf"), lower case, or '' when there is none. */
const extensionOf = (name: string): string => {
  const dot = name.lastIndexOf('.');
  return dot > 0 && dot < name.length - 1
    ? name.substring(dot + 1).toLowerCase()
    : '';
};

/**
 * Edits the document: file name, title, category and description. Renaming changes only the name
 * shown and used for the download; the stored object is not moved, and when the new name has no
 * extension the download adds the stored one back.
 */
export default function EditDocumentDialog({ file, onClose, onSaved }: Props) {
  const { t }: { t: any } = useTranslation();
  const dispatch = useDispatch();
  const [name, setName] = useState('');
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [categoryId, setCategoryId] = useState<number | ''>('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string>(null);

  useEffect(() => {
    if (file) {
      setName(file.name ?? '');
      setTitle(file.title ?? '');
      setDescription(file.description ?? '');
      setCategoryId(file.category?.id ?? '');
      setError(null);
    }
  }, [file?.id]);

  const trimmedName = name.trim();
  const storedExtension = file?.extension ?? '';
  const newExtension = extensionOf(trimmedName);
  const extensionChanged =
    !!storedExtension && !!newExtension && newExtension !== storedExtension;
  const extensionMissing = !!storedExtension && !newExtension;

  const save = async () => {
    setSaving(true);
    setError(null);
    try {
      // Empty strings clear title and description server side; null clears the category.
      await dispatch(
        editDocument(file.id, {
          name: trimmedName,
          title: title.trim(),
          description: description.trim(),
          categoryId: categoryId === '' ? null : categoryId
        })
      );
      onSaved();
      onClose();
    } catch (err) {
      setError(getErrorMessage(err, t('dc_save_failure')));
    } finally {
      setSaving(false);
    }
  };

  const nameHelper = !trimmedName
    ? t('dc_file_name_required')
    : extensionChanged
    ? t('dc_file_name_extension_changed', { extension: storedExtension })
    : extensionMissing
    ? t('dc_file_name_extension_added', { extension: storedExtension })
    : t('dc_file_name_helper');

  return (
    <Dialog
      fullWidth
      maxWidth="sm"
      open={Boolean(file)}
      onClose={saving ? undefined : onClose}
    >
      <DialogTitle sx={{ p: 3 }}>
        <Typography variant="h4">{t('edit_file')}</Typography>
      </DialogTitle>
      <DialogContent dividers sx={{ p: 3 }}>
        {file && (
          <Stack spacing={2}>
            <TextField
              fullWidth
              size="small"
              label={t('dc_file_name')}
              value={name}
              error={!trimmedName}
              helperText={nameHelper}
              FormHelperTextProps={{
                sx: extensionChanged ? { color: 'warning.main' } : undefined
              }}
              inputProps={{ maxLength: 255 }}
              onChange={(event) => setName(event.target.value)}
            />
            <TextField
              fullWidth
              size="small"
              label={t('dc_title')}
              helperText={t('dc_title_helper')}
              inputProps={{ maxLength: 255 }}
              value={title}
              onChange={(event) => setTitle(event.target.value)}
            />
            <DocumentCategorySelect
              value={categoryId}
              onChange={setCategoryId}
              label={t('category')}
              current={file.category}
            />
            <TextField
              fullWidth
              multiline
              minRows={3}
              label={t('description')}
              placeholder={t('dc_description_placeholder')}
              value={description}
              onChange={(event) => setDescription(event.target.value)}
            />
            {error && <Alert severity="error">{error}</Alert>}
          </Stack>
        )}
      </DialogContent>
      <DialogActions sx={{ p: 2 }}>
        <Button onClick={onClose} disabled={saving}>
          {t('cancel')}
        </Button>
        <Button
          variant="contained"
          onClick={save}
          disabled={saving || !trimmedName}
          startIcon={saving ? <CircularProgress size={16} /> : undefined}
        >
          {t('save')}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
