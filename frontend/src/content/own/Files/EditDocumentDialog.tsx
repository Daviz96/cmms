import {
  Alert,
  Button,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControl,
  InputLabel,
  MenuItem,
  Select,
  Stack,
  TextField,
  Typography
} from '@mui/material';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import {
  documentCategories,
  DocumentCategory,
  FileLibraryItem
} from '../../../models/owns/file';
import { useDispatch } from '../../../store';
import { editDocument } from '../../../slices/file';
import { getErrorMessage } from '../../../utils/api';

interface Props {
  file: FileLibraryItem | null;
  onClose: () => void;
  onSaved: () => void;
}

/**
 * Edits the document metadata. The file name is shown but not editable here: the web app never
 * renames files (decision D1), the title is the searchable identifier. The mobile app keeps its rename.
 */
export default function EditDocumentDialog({ file, onClose, onSaved }: Props) {
  const { t }: { t: any } = useTranslation();
  const dispatch = useDispatch();
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState<DocumentCategory | ''>('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string>(null);

  useEffect(() => {
    if (file) {
      setTitle(file.title ?? '');
      setDescription(file.description ?? '');
      setCategory(file.category ?? '');
      setError(null);
    }
  }, [file?.id]);

  const save = async () => {
    setSaving(true);
    setError(null);
    try {
      // Empty strings clear the values server side; the name is sent unchanged.
      await dispatch(
        editDocument(file.id, {
          name: file.name,
          title: title.trim(),
          description: description.trim(),
          category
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
              value={file.name}
              helperText={t('dc_file_name_helper')}
              InputProps={{ readOnly: true }}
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
            <FormControl fullWidth size="small">
              <InputLabel>{t('category')}</InputLabel>
              <Select
                value={category}
                label={t('category')}
                onChange={(event) =>
                  setCategory(event.target.value as DocumentCategory | '')
                }
              >
                <MenuItem value="">
                  <em>{t('dc_none')}</em>
                </MenuItem>
                {documentCategories.map((c) => (
                  <MenuItem key={c} value={c}>
                    {t(`doc_category.${c}`)}
                  </MenuItem>
                ))}
              </Select>
            </FormControl>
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
          disabled={saving}
          startIcon={saving ? <CircularProgress size={16} /> : undefined}
        >
          {t('save')}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
