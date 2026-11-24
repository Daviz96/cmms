import { Helmet } from 'react-helmet-async';
import {
  Badge,
  Box,
  Button,
  Card,
  Chip,
  CircularProgress,
  Collapse,
  ImageList,
  ImageListItem,
  ImageListItemBar,
  Stack,
  Tab,
  Tabs,
  Tooltip,
  Typography
} from '@mui/material';
import { useTranslation } from 'react-i18next';
import { useContext, useEffect, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import debounce from 'lodash.debounce';
import { createColumnHelper } from '@tanstack/react-table';
import DeleteTwoToneIcon from '@mui/icons-material/DeleteTwoTone';
import EditTwoToneIcon from '@mui/icons-material/EditTwoTone';
import DownloadTwoToneIcon from '@mui/icons-material/DownloadTwoTone';
import AddTwoToneIcon from '@mui/icons-material/AddTwoTone';
import FilterListTwoToneIcon from '@mui/icons-material/FilterListTwoTone';
import { TitleContext } from '../../../contexts/TitleContext';
import { CompanySettingsContext } from '../../../contexts/CompanySettingsContext';
import { CustomSnackBarContext } from '../../../contexts/CustomSnackBarContext';
import CustomDatagrid2, {
  CustomDatagridColumn2
} from '../components/CustomDatagrid2';
import { useDispatch, useSelector } from '../../../store';
import { deleteFile, getFileLibrary } from '../../../slices/file';
import {
  FileEntityType,
  fileEntityTypes,
  FileLibraryCriteria,
  FileLibraryItem,
  FileLibraryView
} from '../../../models/owns/file';
import useAuth from '../../../hooks/useAuth';
import { PermissionEntity } from '../../../models/owns/role';
import PermissionErrorMessage from '../components/PermissionErrorMessage';
import { PlanFeature } from '../../../models/owns/subscriptionPlan';
import FeatureErrorMessage from '../components/FeatureErrorMessage';
import ConfirmDialog from '../components/ConfirmDialog';
import SearchInput from '../components/SearchInput';
import useTableState from '../../../hooks/useTableState';
import AssociationChips from './AssociationChips';
import FileLibraryFilters, {
  emptyFilters,
  UNCATEGORIZED,
  LibraryFilters
} from './FileLibraryFilters';
import UploadDocumentsDialog from './UploadDocumentsDialog';
import EditDocumentDialog from './EditDocumentDialog';
import FileDetailsDrawer from './FileDetailsDrawer';
import { useDocumentCategories } from './DocumentCategorySelect';
import { entityTypeLabelKey, formatIcon } from './documentCenter';
import { PendingLink } from './LinksEditor';

interface Paging {
  pageNum: number;
  pageSize: number;
  sortField?: string;
  direction?: 'ASC' | 'DESC';
  filterFields: [];
}

const toInstant = (date: string, endOfDay: boolean) =>
  date
    ? new Date(
        `${date}T${endOfDay ? '23:59:59.999' : '00:00:00'}`
      ).toISOString()
    : undefined;

/** Filters from the URL, e.g. /app/files?entityType=ASSET&entityId=12&entityLabel=Pressa%2001 */
const filtersFromUrl = (params: URLSearchParams): LibraryFilters => {
  const type = params.get('entityType') as FileEntityType;
  const id = Number(params.get('entityId'));
  if (type && fileEntityTypes.includes(type) && id) {
    return {
      ...emptyFilters,
      entityType: type,
      entity: { id, label: params.get('entityLabel') ?? `#${id}` }
    };
  }
  return emptyFilters;
};

function Files() {
  const { t }: { t: any } = useTranslation();
  const { setTitle } = useContext(TitleContext);
  const { getFormattedDate, getUserNameById } = useContext(
    CompanySettingsContext
  );
  const { showSnackBar } = useContext(CustomSnackBarContext);
  const dispatch = useDispatch();
  const { library, loadingLibrary } = useSelector((state) => state.files);
  const { categories: documentCategories } = useDocumentCategories();
  const {
    user,
    hasViewPermission,
    hasEditPermission,
    hasCreatePermission,
    hasDeletePermission,
    hasFeature
  } = useAuth();
  const [searchParams] = useSearchParams();
  const [view, setView] = useState<FileLibraryView>('DOCUMENTS');
  const [query, setQuery] = useState('');
  const [filters, setFilters] = useState<LibraryFilters>(() =>
    filtersFromUrl(searchParams)
  );
  const [showFilters, setShowFilters] = useState<boolean>(
    () => !!searchParams.get('entityType')
  );
  const [paging, setPaging] = useState<Paging>({
    pageNum: 0,
    pageSize: 10,
    direction: 'DESC',
    sortField: 'createdAt',
    filterFields: []
  });
  const [openUpload, setOpenUpload] = useState(false);
  const [editing, setEditing] = useState<FileLibraryItem>(null);
  const [deleting, setDeleting] = useState<FileLibraryItem>(null);
  const [detailsId, setDetailsId] = useState<number>(null);
  const isAdmin = user?.role?.code === 'ADMIN';

  const fieldMapping: Record<string, string> = {
    name: 'name',
    createdAt: 'createdAt'
  };
  const {
    sorting,
    setSorting,
    pagination,
    setPagination,
    columnOrder,
    setColumnOrder,
    columnSizing,
    setColumnSizing,
    columnVisibility,
    setColumnVisibility,
    pinnedColumns,
    setPinnedColumns
  } = useTableState({
    prefix: 'fileLibrary',
    initialSorting: [],
    initialPagination: { pageSize: paging.pageSize, pageIndex: 0 },
    setCriteria: setPaging as any,
    fieldMapping
  });

  useEffect(() => {
    setTitle(t('files'));
  }, []);

  useEffect(() => {
    const next = filtersFromUrl(searchParams);
    if (next.entity) {
      setFilters(next);
      setShowFilters(true);
    }
  }, [searchParams]);

  const criteria: FileLibraryCriteria = useMemo(
    () => ({
      query: query || undefined,
      view: filters.orphansOnly ? 'ALL' : view,
      categoryIds: filters.categories.filter((id) => id !== UNCATEGORIZED),
      uncategorized: filters.categories.includes(UNCATEGORIZED),
      formats: filters.formats,
      createdBy: filters.createdBy.map((u) => u.id),
      createdFrom: toInstant(filters.createdFrom, false),
      createdTo: toInstant(filters.createdTo, true),
      entityType: filters.entityType || undefined,
      entityId:
        filters.entityType && filters.entity ? filters.entity.id : undefined,
      locationId: filters.location?.id,
      assetCategoryId: filters.assetCategory?.id,
      includeDerived: filters.includeDerived,
      includeChildren: filters.includeChildren,
      unlinkedOnly: filters.unlinkedOnly,
      orphansOnly: filters.orphansOnly,
      pageNum: paging.pageNum,
      pageSize: view === 'PHOTOS' ? 24 : paging.pageSize,
      sortField:
        (paging.sortField as FileLibraryCriteria['sortField']) ?? 'createdAt',
      direction: paging.direction ?? 'DESC'
    }),
    [query, view, filters, paging]
  );

  const refresh = () => {
    if (hasViewPermission(PermissionEntity.FILES))
      dispatch(getFileLibrary(criteria)).catch((err) =>
        showSnackBar(t('dc_search_failure'), 'error')
      );
  };

  useEffect(refresh, [criteria]);

  // Back to the first page whenever the search changes.
  const paginationRef = useRef(pagination);
  paginationRef.current = pagination;
  const resetPage = () =>
    setPagination({ ...paginationRef.current, pageIndex: 0 });
  const updateFilters = (next: LibraryFilters) => {
    setFilters(next);
    resetPage();
  };
  const debouncedQuery = useMemo(
    () =>
      debounce((event) => {
        setQuery(event.target.value?.trim() ?? '');
        resetPage();
      }, 500),
    []
  );

  const details = library.content.find((file) => file.id === detailsId) ?? null;

  const onDelete = (file: FileLibraryItem) => {
    dispatch(deleteFile(file.id))
      .then(() => {
        showSnackBar(t('file_delete_success'), 'success');
        setDetailsId(null);
        refresh();
      })
      .catch(() => showSnackBar(t('file_delete_failure'), 'error'));
    setDeleting(null);
  };

  const activeChips: { key: string; label: string; onDelete: () => void }[] =
    [];
  if (filters.location)
    activeChips.push({
      key: 'location',
      label: `${t('location')}: ${filters.location.name}`,
      onDelete: () => updateFilters({ ...filters, location: null })
    });
  if (filters.assetCategory)
    activeChips.push({
      key: 'assetCategory',
      label: `${t('dc_asset_category')}: ${filters.assetCategory.name}`,
      onDelete: () => updateFilters({ ...filters, assetCategory: null })
    });
  if (filters.entityType)
    activeChips.push({
      key: 'entity',
      label: `${t(entityTypeLabelKey[filters.entityType])}: ${
        filters.entity?.label ?? t('dc_any')
      }`,
      onDelete: () =>
        updateFilters({ ...filters, entityType: '', entity: null })
    });
  filters.categories.forEach((category) =>
    activeChips.push({
      key: `cat-${category}`,
      label:
        category === UNCATEGORIZED
          ? t('dc_uncategorized')
          : documentCategories.find((c) => c.id === category)?.name ??
            `#${category}`,
      onDelete: () =>
        updateFilters({
          ...filters,
          categories: filters.categories.filter((c) => c !== category)
        })
    })
  );
  filters.formats.forEach((format) =>
    activeChips.push({
      key: `fmt-${format}`,
      label: t(`file_format.${format}`),
      onDelete: () =>
        updateFilters({
          ...filters,
          formats: filters.formats.filter((f) => f !== format)
        })
    })
  );
  filters.createdBy.forEach((u) =>
    activeChips.push({
      key: `user-${u.id}`,
      label: `${t('uploaded_by')}: ${u.name}`,
      onDelete: () =>
        updateFilters({
          ...filters,
          createdBy: filters.createdBy.filter((x) => x.id !== u.id)
        })
    })
  );
  if (filters.createdFrom || filters.createdTo)
    activeChips.push({
      key: 'dates',
      label: `${t('uploaded_on')}: ${filters.createdFrom || '…'} – ${
        filters.createdTo || '…'
      }`,
      onDelete: () =>
        updateFilters({ ...filters, createdFrom: '', createdTo: '' })
    });
  if (filters.unlinkedOnly)
    activeChips.push({
      key: 'unlinked',
      label: t('dc_unlinked_only'),
      onDelete: () => updateFilters({ ...filters, unlinkedOnly: false })
    });
  if (filters.orphansOnly)
    activeChips.push({
      key: 'orphans',
      label: t('dc_orphans_only'),
      onDelete: () => updateFilters({ ...filters, orphansOnly: false })
    });

  const initialLinks: PendingLink[] =
    filters.entityType && filters.entity
      ? [
          {
            entityType: filters.entityType,
            entityId: filters.entity.id,
            label: filters.entity.label
          }
        ]
      : [];

  const columnHelper = createColumnHelper<FileLibraryItem>();
  const columns: CustomDatagridColumn2<FileLibraryItem>[] = [
    columnHelper.accessor('name', {
      id: 'name',
      header: () => t('name'),
      cell: (info) => {
        const file = info.row.original;
        return (
          <Box display="flex" alignItems="center" gap={1} minWidth={0}>
            {formatIcon(file.format)}
            <Box minWidth={0}>
              <Typography
                variant="body2"
                fontWeight="bold"
                noWrap
                title={file.title || file.name}
              >
                {file.title || file.name}
              </Typography>
              {file.title && file.title !== file.name && (
                <Typography
                  variant="caption"
                  color="text.secondary"
                  noWrap
                  title={file.name}
                  display="block"
                >
                  {file.name}
                </Typography>
              )}
            </Box>
          </Box>
        );
      },
      size: 300
    }),
    columnHelper.accessor('category', {
      id: 'category',
      header: () => t('category'),
      enableSorting: false,
      cell: (info) =>
        info.getValue() ? (
          <Chip size="small" label={info.getValue().name} />
        ) : (
          ''
        ),
      size: 170
    }),
    columnHelper.accessor('associations', {
      id: 'associations',
      header: () => t('dc_linked_to'),
      enableSorting: false,
      cell: (info) => <AssociationChips associations={info.getValue()} />,
      size: 320
    }),
    columnHelper.accessor('createdBy', {
      id: 'createdBy',
      header: () => t('uploaded_by'),
      enableSorting: false,
      cell: (info) =>
        info.row.original.createdByName ?? getUserNameById(info.getValue()),
      size: 150
    }),
    columnHelper.accessor('createdAt', {
      id: 'createdAt',
      header: () => t('uploaded_on'),
      cell: (info) => getFormattedDate(info.getValue()),
      size: 150
    }),
    columnHelper.display({
      id: 'actions',
      header: () => t('actions'),
      cell: (info) => {
        const file = info.row.original;
        const canEdit = hasEditPermission(PermissionEntity.FILES, file);
        const canDelete = hasDeletePermission(PermissionEntity.FILES, file);
        return (
          <Stack direction="row" spacing={1}>
            <Tooltip title={t('download')}>
              <DownloadTwoToneIcon
                fontSize="small"
                color="primary"
                sx={{ cursor: 'pointer' }}
                onClick={(event) => {
                  event.stopPropagation();
                  window.location.href = file.downloadUrl ?? file.url;
                }}
              />
            </Tooltip>
            {canEdit && (
              <Tooltip title={t('edit')}>
                <EditTwoToneIcon
                  fontSize="small"
                  color="primary"
                  sx={{ cursor: 'pointer' }}
                  onClick={(event) => {
                    event.stopPropagation();
                    setEditing(file);
                  }}
                />
              </Tooltip>
            )}
            {canDelete && (
              <Tooltip title={t('to_delete')}>
                <DeleteTwoToneIcon
                  fontSize="small"
                  color="error"
                  sx={{ cursor: 'pointer' }}
                  onClick={(event) => {
                    event.stopPropagation();
                    setDeleting(file);
                  }}
                />
              </Tooltip>
            )}
          </Stack>
        );
      },
      size: 120
    })
  ];

  const renderGallery = () => (
    <Box p={2}>
      {loadingLibrary && !library.content.length ? (
        <Box display="flex" justifyContent="center" p={4}>
          <CircularProgress />
        </Box>
      ) : library.content.length ? (
        <>
          <ImageList cols={4} gap={12} sx={{ m: 0 }}>
            {library.content.map((file) => (
              <ImageListItem
                key={file.id}
                sx={{ cursor: 'pointer', borderRadius: 1, overflow: 'hidden' }}
                onClick={() => setDetailsId(file.id)}
              >
                <img
                  src={file.url}
                  alt={file.title || file.name}
                  loading="lazy"
                  style={{ height: 180, objectFit: 'cover' }}
                />
                <ImageListItemBar
                  title={file.title || file.name}
                  subtitle={getFormattedDate(file.createdAt, true)}
                />
              </ImageListItem>
            ))}
          </ImageList>
          <Box
            display="flex"
            justifyContent="space-between"
            alignItems="center"
            mt={2}
          >
            <Typography variant="body2" color="text.secondary">
              {t('dc_results', { count: library.totalElements })}
            </Typography>
            <Stack direction="row" spacing={1}>
              <Button
                disabled={paging.pageNum === 0}
                onClick={() =>
                  setPagination({
                    ...pagination,
                    pageIndex: pagination.pageIndex - 1
                  })
                }
              >
                ‹
              </Button>
              <Button
                disabled={library.last}
                onClick={() =>
                  setPagination({
                    ...pagination,
                    pageIndex: pagination.pageIndex + 1
                  })
                }
              >
                ›
              </Button>
            </Stack>
          </Box>
        </>
      ) : (
        <Typography align="center" color="text.secondary" p={4}>
          {activeChips.length || query ? t('dc_no_results') : t('dc_no_photos')}
        </Typography>
      )}
    </Box>
  );

  if (!hasFeature(PlanFeature.FILE))
    return <FeatureErrorMessage message={'upgrade_files'} />;
  if (!hasViewPermission(PermissionEntity.FILES))
    return <PermissionErrorMessage message={'no_access_files'} />;

  return (
    <>
      <Helmet>
        <title>{t('files')}</title>
      </Helmet>
      <Box justifyContent="center" alignItems="stretch" paddingX={4}>
        <Box
          my={1}
          display="flex"
          flexDirection="row"
          flexWrap="wrap"
          gap={1}
          justifyContent="space-between"
          alignItems="center"
        >
          <Box display="flex" gap={1} alignItems="center" flexWrap="wrap">
            <SearchInput onChange={debouncedQuery} />
            <Badge color="primary" badgeContent={activeChips.length}>
              <Button
                variant={showFilters ? 'contained' : 'outlined'}
                startIcon={<FilterListTwoToneIcon />}
                onClick={() => setShowFilters(!showFilters)}
              >
                {t('filters')}
              </Button>
            </Badge>
            {activeChips.length > 0 && (
              <Button onClick={() => updateFilters(emptyFilters)}>
                {t('reset_filters')}
              </Button>
            )}
          </Box>
          {hasCreatePermission(PermissionEntity.FILES) && (
            <Button
              startIcon={<AddTwoToneIcon />}
              onClick={() => setOpenUpload(true)}
              variant="contained"
            >
              {t('file')}
            </Button>
          )}
        </Box>
        <Card sx={{ mb: 2 }}>
          <Tabs
            value={filters.orphansOnly ? 'ALL' : view}
            onChange={(_event, value) => {
              setView(value);
              resetPage();
            }}
            sx={{ px: 2 }}
          >
            <Tab
              value="DOCUMENTS"
              label={t('dc_tab_documents')}
              disabled={filters.orphansOnly}
            />
            <Tab
              value="PHOTOS"
              label={t('dc_tab_photos')}
              disabled={filters.orphansOnly}
            />
            <Tab value="ALL" label={t('dc_tab_all')} />
          </Tabs>
          <Collapse in={showFilters} unmountOnExit={false}>
            <FileLibraryFilters
              filters={filters}
              onChange={updateFilters}
              isAdmin={isAdmin}
            />
          </Collapse>
          {activeChips.length > 0 && (
            <Box display="flex" flexWrap="wrap" gap={1} px={2} pb={2}>
              {activeChips.map((chip) => (
                <Chip
                  key={chip.key}
                  label={chip.label}
                  onDelete={chip.onDelete}
                  color="primary"
                  variant="outlined"
                />
              ))}
            </Box>
          )}
        </Card>
        {filters.orphansOnly && (
          <Typography variant="body2" color="warning.main" mb={1}>
            {t('dc_orphans_hint')}
          </Typography>
        )}
        <Card
          sx={{
            py: 2,
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center'
          }}
        >
          <Box sx={{ width: '95%' }}>
            {view === 'PHOTOS' && !filters.orphansOnly ? (
              renderGallery()
            ) : (
              <CustomDatagrid2
                columns={columns}
                data={library.content}
                loading={loadingLibrary}
                pagination={pagination}
                onPaginationChange={setPagination}
                totalRows={library.totalElements}
                pageSizeOptions={[10, 20, 50]}
                sorting={sorting}
                onSortingChange={setSorting}
                columnOrder={columnOrder}
                onColumnOrderChange={setColumnOrder}
                columnSizing={columnSizing}
                onColumnSizingChange={setColumnSizing}
                columnVisibility={columnVisibility}
                onColumnVisibilityChange={setColumnVisibility}
                onRowClick={(row) => setDetailsId(row.id)}
                noRowsMessage={
                  activeChips.length || query
                    ? t('dc_no_results')
                    : t('noRows.file.message')
                }
                noRowsAction={
                  activeChips.length || query
                    ? t('dc_no_results_action')
                    : t('noRows.file.action')
                }
                enableColumnReordering
                enableColumnResizing
                pinnedColumns={pinnedColumns}
                onPinnedColumnsChange={setPinnedColumns}
              />
            )}
          </Box>
        </Card>
      </Box>
      <FileDetailsDrawer
        file={details}
        onClose={() => setDetailsId(null)}
        onEdit={setEditing}
        onDelete={setDeleting}
        canEdit={
          details ? hasEditPermission(PermissionEntity.FILES, details) : false
        }
        canDelete={
          details ? hasDeletePermission(PermissionEntity.FILES, details) : false
        }
        onLinksChanged={refresh}
      />
      <UploadDocumentsDialog
        open={openUpload}
        onClose={() => setOpenUpload(false)}
        initialLinks={initialLinks}
        onUploaded={(count) => {
          showSnackBar(t('dc_upload_success', { count }), 'success');
          refresh();
        }}
      />
      <EditDocumentDialog
        file={editing}
        onClose={() => setEditing(null)}
        onSaved={() => {
          showSnackBar(t('dc_save_success'), 'success');
          refresh();
        }}
      />
      <ConfirmDialog
        open={Boolean(deleting)}
        onCancel={() => setDeleting(null)}
        onConfirm={() => onDelete(deleting)}
        confirmText={t('to_delete')}
        question={t('confirm_delete_file')}
      />
    </>
  );
}

export default Files;
