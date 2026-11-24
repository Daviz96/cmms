import {
  Alert,
  Box,
  Button,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControl,
  Grid,
  InputLabel,
  MenuItem,
  Select,
  Stack,
  TextField,
  Typography
} from '@mui/material';
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import FileUpload from '../components/FileUpload';
import { useDispatch } from '../../../store';
import { uploadDocuments } from '../../../slices/file';
import {
  documentCategories,
  DocumentCategory
} from '../../../models/owns/file';
import { getErrorMessage } from '../../../utils/api';
import LinksEditor, { PendingLink } from './LinksEditor';
import { formatBytesHint } from './documentCenter';

interface Props {
  open: boolean;
  onClose: () => void;
  onUploaded: (count: number) => void;
  /** Pre-filled links, e.g. the asset currently used as filter. */
  initialLinks?: PendingLink[];
}

interface PerFile {
  title: string;
  category: DocumentCategory | '';
}

const CategorySelect = ({
  value,
  onChange,
  label,
  allowInherit
}: {
  value: DocumentCategory | '';
  onChange: (value: DocumentCategory | '') => void;
  label: string;
  allowInherit?: boolean;
}) => {
  const { t }: { t: any } = useTranslation();
  return (
    <FormControl fullWidth size="small">
      <InputLabel>{label}</InputLabel>
      <Select
        value={value}
        label={label}
        onChange={(event) =>
          onChange(event.target.value as DocumentCategory | '')
        }
      >
        <MenuItem value="">
          <em>{allowInherit ? t('dc_same_for_all') : t('dc_none')}</em>
        </MenuItem>
        {documentCategories.map((category) => (
          <MenuItem key={category} value={category}>
            {t(`doc_category.${category}`)}
          </MenuItem>
        ))}
      </Select>
    </FormControl>
  );
};

/**
 * Drag & drop upload with optional metadata. The file name is never changed: the title is a separate
 * search field. Each file is uploaded with its own request (own title), links are validated server
 * side before anything is stored.
 */
export default function UploadDocumentsDialog({
  open,
  onClose,
  onUploaded,
  initialLinks = []
}: Props) {
  const { t }: { t: any } = useTranslation();
  const dispatch = useDispatch();
  const [files, setFiles] = useState<File[]>([]);
  const [perFile, setPerFile] = useState<PerFile[]>([]);
  const [category, setCategory] = useState<DocumentCategory | ''>('');
  const [description, setDescription] = useState('');
  const [links, setLinks] = useState<PendingLink[]>([]);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string>(null);

  useEffect(() => {
    if (open) {
      setFiles([]);
      setPerFile([]);
      setCategory('');
      setDescription('');
      setLinks(initialLinks);
      setError(null);
    }
  }, [open]);

  const onDrop = (newFiles: File[]) => {
    setFiles(newFiles);
    setPerFile((previous) =>
      newFiles.map(
        (_file, index) => previous[index] ?? { title: '', category: '' }
      )
    );
  };

  const single = files.length === 1;

  const submit = async () => {
    setUploading(true);
    setError(null);
    let uploaded = 0;
    try {
      for (let i = 0; i < files.length; i++) {
        await dispatch(
          uploadDocuments([files[i]], {
            title: perFile[i]?.title?.trim() || undefined,
            category:
              (single ? category : perFile[i]?.category || category) || '',
            description: description.trim() || undefined,
            links: links.map(({ entityType, entityId }) => ({
              entityType,
              entityId
            }))
          })
        );
        uploaded++;
      }
      onUploaded(uploaded);
      onClose();
    } catch (err) {
      // Files already uploaded stay; the dialog shows which file failed and keeps the values.
      setError(
        `${files[uploaded]?.name}: ${getErrorMessage(
          err,
          t('dc_upload_failure')
        )}`
      );
      if (uploaded > 0) {
        setFiles(files.slice(uploaded));
        setPerFile(perFile.slice(uploaded));
        onUploaded(uploaded);
      }
    } finally {
      setUploading(false);
    }
  };

  return (
    <Dialog
      fullWidth
      maxWidth="md"
      open={open}
      onClose={uploading ? undefined : onClose}
    >
      <DialogTitle sx={{ p: 3 }}>
        <Typography variant="h4">{t('add_files')}</Typography>
        <Typography variant="subtitle2" color="text.secondary">
          {t('dc_upload_subtitle')}
        </Typography>
      </DialogTitle>
      <DialogContent dividers sx={{ p: 3 }}>
        <Stack spacing={3}>
          <FileUpload
            title={t('files')}
            type="file"
            multiple
            description={t('dc_drop_files')}
            files={files}
            onDrop={onDrop}
          />
          {files.length > 0 && (
            <Box>
              <Typography variant="subtitle2" gutterBottom>
                {t('dc_document_details')}
              </Typography>
              <Stack spacing={2}>
                {files.map((file, index) => (
                  <Grid
                    container
                    spacing={2}
                    key={`${file.name}-${index}`}
                    alignItems="center"
                  >
                    <Grid item xs={12} md={single ? 12 : 4}>
                      <Typography
                        variant="body2"
                        fontWeight="bold"
                        noWrap
                        title={file.name}
                      >
                        {file.name}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        {formatBytesHint(file)}
                      </Typography>
                    </Grid>
                    <Grid item xs={12} md={single ? 8 : 5}>
                      <TextField
                        fullWidth
                        size="small"
                        label={t('dc_title')}
                        helperText={
                          index === 0 ? t('dc_title_helper') : undefined
                        }
                        inputProps={{ maxLength: 255 }}
                        value={perFile[index]?.title ?? ''}
                        onChange={(event) =>
                          setPerFile(
                            perFile.map((p, i) =>
                              i === index
                                ? { ...p, title: event.target.value }
                                : p
                            )
                          )
                        }
                      />
                    </Grid>
                    {single ? (
                      <Grid item xs={12} md={4}>
                        <CategorySelect
                          value={category}
                          onChange={setCategory}
                          label={t('category')}
                        />
                      </Grid>
                    ) : (
                      <Grid item xs={12} md={3}>
                        <CategorySelect
                          value={perFile[index]?.category ?? ''}
                          onChange={(value) =>
                            setPerFile(
                              perFile.map((p, i) =>
                                i === index ? { ...p, category: value } : p
                              )
                            )
                          }
                          label={t('category')}
                          allowInherit
                        />
                      </Grid>
                    )}
                  </Grid>
                ))}
              </Stack>
            </Box>
          )}
          {files.length > 1 && (
            <Box>
              <Typography variant="subtitle2" gutterBottom>
                {t('dc_apply_to_all')}
              </Typography>
              <CategorySelect
                value={category}
                onChange={setCategory}
                label={t('category')}
              />
            </Box>
          )}
          <TextField
            fullWidth
            multiline
            minRows={2}
            label={
              files.length > 1
                ? `${t('description')} (${t('dc_all_files')})`
                : t('description')
            }
            placeholder={t('dc_description_placeholder')}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
          />
          <Box>
            <Typography variant="subtitle2" gutterBottom>
              {t('dc_links')}
            </Typography>
            <LinksEditor
              links={links}
              onAdd={(link) =>
                setLinks((previous) =>
                  previous.some(
                    (l) =>
                      l.entityType === link.entityType &&
                      l.entityId === link.entityId
                  )
                    ? previous
                    : [...previous, link]
                )
              }
              onRemove={(link) =>
                setLinks((previous) =>
                  previous.filter(
                    (l) =>
                      !(
                        l.entityType === link.entityType &&
                        l.entityId === link.entityId
                      )
                  )
                )
              }
            />
          </Box>
          {error && <Alert severity="error">{error}</Alert>}
        </Stack>
      </DialogContent>
      <DialogActions sx={{ p: 2 }}>
        <Button onClick={onClose} disabled={uploading}>
          {t('cancel')}
        </Button>
        <Button
          variant="contained"
          onClick={submit}
          disabled={!files.length || uploading}
          startIcon={uploading ? <CircularProgress size={16} /> : undefined}
        >
          {t('add')}
        </Button>
      </DialogActions>
    </Dialog>
  );
}
