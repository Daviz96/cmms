import {
  Box,
  Button,
  Chip,
  CircularProgress,
  Divider,
  Drawer,
  IconButton,
  Stack,
  Typography
} from '@mui/material';
import CloseTwoToneIcon from '@mui/icons-material/CloseTwoTone';
import DownloadTwoToneIcon from '@mui/icons-material/DownloadTwoTone';
import EditTwoToneIcon from '@mui/icons-material/EditTwoTone';
import DeleteTwoToneIcon from '@mui/icons-material/DeleteTwoTone';
import OpenInNewTwoToneIcon from '@mui/icons-material/OpenInNewTwoTone';
import { useContext, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { FileLibraryItem } from '../../../models/owns/file';
import { CompanySettingsContext } from '../../../contexts/CompanySettingsContext';
import { CustomSnackBarContext } from '../../../contexts/CustomSnackBarContext';
import { useDispatch } from '../../../store';
import {
  addFileAssociation,
  removeFileAssociation
} from '../../../slices/file';
import { getErrorMessage } from '../../../utils/api';
import { AssociationChip } from './AssociationChips';
import LinksEditor from './LinksEditor';
import { formatIcon } from './documentCenter';

interface Props {
  file: FileLibraryItem | null;
  onClose: () => void;
  onEdit: (file: FileLibraryItem) => void;
  onDelete: (file: FileLibraryItem) => void;
  canEdit: boolean;
  canDelete: boolean;
  onLinksChanged: () => void;
}

const MAX_PDF_PREVIEW_BYTES = 25 * 1024 * 1024;

/**
 * PDF preview without weakening MOD-004B: the signed URL still answers with
 * "Content-Disposition: attachment"; the bytes are fetched (same origin, /storage) and shown from a
 * blob forced to application/pdf, so no HTML/SVG can ever be rendered inline.
 */
const usePdfBlobUrl = (file: FileLibraryItem | null) => {
  const [blobUrl, setBlobUrl] = useState<string>(null);
  const [loading, setLoading] = useState(false);
  useEffect(() => {
    setBlobUrl(null);
    if (!file || file.format !== 'PDF') return;
    let revoked = false;
    let url: string = null;
    const controller = new AbortController();
    setLoading(true);
    fetch(file.url, { signal: controller.signal })
      .then((response) => {
        const length = Number(response.headers.get('content-length') ?? 0);
        if (!response.ok || length > MAX_PDF_PREVIEW_BYTES) return null;
        return response.arrayBuffer();
      })
      .then((buffer) => {
        if (!buffer || revoked) return;
        url = URL.createObjectURL(
          new Blob([buffer], { type: 'application/pdf' })
        );
        setBlobUrl(url);
      })
      .catch(() => null)
      .finally(() => setLoading(false));
    return () => {
      revoked = true;
      controller.abort();
      if (url) URL.revokeObjectURL(url);
    };
  }, [file?.id, file?.url]);
  return { blobUrl, loading };
};

export default function FileDetailsDrawer({
  file,
  onClose,
  onEdit,
  onDelete,
  canEdit,
  canDelete,
  onLinksChanged
}: Props) {
  const { t }: { t: any } = useTranslation();
  const dispatch = useDispatch();
  const { getFormattedDate } = useContext(CompanySettingsContext);
  const { showSnackBar } = useContext(CustomSnackBarContext);
  const { blobUrl, loading } = usePdfBlobUrl(file);
  const [busy, setBusy] = useState(false);

  const isImage = file?.format === 'IMAGE' || file?.type === 'IMAGE';
  const showFileName = file?.title && file.title !== file.name;

  const run = async (action: () => Promise<any>, success: string) => {
    setBusy(true);
    try {
      await action();
      showSnackBar(success, 'success');
      onLinksChanged();
    } catch (err) {
      showSnackBar(getErrorMessage(err, t('dc_link_failure')), 'error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <Drawer
      anchor="right"
      open={Boolean(file)}
      onClose={onClose}
      PaperProps={{ sx: { width: { xs: '100%', sm: 520 } } }}
    >
      {file && (
        <Box p={3} display="flex" flexDirection="column" gap={2}>
          <Box display="flex" alignItems="flex-start" gap={1}>
            {formatIcon(file.format)}
            <Box flex={1} minWidth={0}>
              <Typography variant="h4" sx={{ wordBreak: 'break-word' }}>
                {file.title || file.name}
              </Typography>
              {showFileName && (
                <Typography
                  variant="body2"
                  color="text.secondary"
                  sx={{ wordBreak: 'break-all' }}
                >
                  {file.name}
                </Typography>
              )}
            </Box>
            <IconButton onClick={onClose}>
              <CloseTwoToneIcon />
            </IconButton>
          </Box>

          <Stack direction="row" spacing={1} flexWrap="wrap">
            <Button
              variant="contained"
              startIcon={<DownloadTwoToneIcon />}
              href={file.downloadUrl ?? file.url}
            >
              {t('download')}
            </Button>
            {isImage && (
              <Button
                variant="outlined"
                startIcon={<OpenInNewTwoToneIcon />}
                onClick={() => window.open(file.url, '_blank', 'noopener')}
              >
                {t('dc_open')}
              </Button>
            )}
            {canEdit && (
              <Button
                variant="outlined"
                startIcon={<EditTwoToneIcon />}
                onClick={() => onEdit(file)}
              >
                {t('edit')}
              </Button>
            )}
            {canDelete && (
              <Button
                variant="outlined"
                color="error"
                startIcon={<DeleteTwoToneIcon />}
                onClick={() => onDelete(file)}
              >
                {t('to_delete')}
              </Button>
            )}
          </Stack>

          {isImage && (
            <Box
              component="img"
              src={file.url}
              alt={file.name}
              sx={{
                maxWidth: '100%',
                maxHeight: 360,
                objectFit: 'contain',
                borderRadius: 1
              }}
            />
          )}
          {file.format === 'PDF' && (
            <Box
              height={420}
              display="flex"
              alignItems="center"
              justifyContent="center"
              sx={{ border: 1, borderColor: 'divider', borderRadius: 1 }}
            >
              {loading ? (
                <CircularProgress />
              ) : blobUrl ? (
                <iframe
                  title={file.name}
                  src={blobUrl}
                  style={{ width: '100%', height: '100%', border: 0 }}
                />
              ) : (
                <Typography variant="body2" color="text.secondary">
                  {t('dc_no_preview')}
                </Typography>
              )}
            </Box>
          )}

          <Divider />
          <Stack spacing={1}>
            {file.category && (
              <Box>
                <Chip
                  size="small"
                  color="primary"
                  label={t(`doc_category.${file.category}`)}
                />
              </Box>
            )}
            {file.description && (
              <Typography variant="body1" sx={{ whiteSpace: 'pre-wrap' }}>
                {file.description}
              </Typography>
            )}
            <Typography variant="body2" color="text.secondary">
              {t('uploaded_on')}: {getFormattedDate(file.createdAt)}
              {file.createdByName
                ? ` · ${t('uploaded_by')}: ${file.createdByName}`
                : ''}
            </Typography>
            <Typography variant="body2" color="text.secondary">
              {t('dc_format')}: {t(`file_format.${file.format ?? 'OTHER'}`)}
              {file.extension ? ` (.${file.extension})` : ''}
            </Typography>
          </Stack>

          <Divider />
          <Typography variant="h5">{t('dc_links')}</Typography>
          <Box display="flex" flexWrap="wrap" gap={1}>
            {file.associations?.length ? (
              file.associations.map((association) => (
                <AssociationChip
                  key={`${association.entityType}-${association.entityId}-${association.relation}`}
                  association={association}
                  onDelete={
                    canEdit &&
                    !busy &&
                    association.visible &&
                    association.relation === 'FILE'
                      ? () =>
                          run(
                            () =>
                              dispatch(
                                removeFileAssociation(
                                  file.id,
                                  association.entityType,
                                  association.entityId
                                )
                              ),
                            t('dc_unlink_success')
                          )
                      : undefined
                  }
                />
              ))
            ) : (
              <Typography variant="body2" color="text.secondary">
                {t('dc_no_links')}
              </Typography>
            )}
          </Box>
          {canEdit && (
            <LinksEditor
              links={file.associations
                .filter((a) => a.relation === 'FILE')
                .map((a) => ({
                  entityType: a.entityType,
                  entityId: a.entityId,
                  label: a.label ?? ''
                }))}
              showList={false}
              disabled={busy}
              onRemove={() => {}}
              onAdd={(link) =>
                run(
                  () =>
                    dispatch(
                      addFileAssociation(
                        file.id,
                        link.entityType,
                        link.entityId
                      )
                    ),
                  t('dc_link_success')
                )
              }
            />
          )}
        </Box>
      )}
    </Drawer>
  );
}
