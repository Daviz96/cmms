import {
  Autocomplete,
  Box,
  Checkbox,
  Divider,
  FormControl,
  FormControlLabel,
  Grid,
  InputLabel,
  Link,
  ListItemText,
  MenuItem,
  OutlinedInput,
  Select,
  Switch,
  TextField,
  Typography
} from '@mui/material';
import { useEffect, useMemo } from 'react';
import { Link as RouterLink } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useDispatch, useSelector } from '../../../store';
import { getLocationsMini } from '../../../slices/location';
import { getCategories } from '../../../slices/category';
import { getUsersMini } from '../../../slices/user';
import useAuth from '../../../hooks/useAuth';
import { PermissionEntity } from '../../../models/owns/role';
import { useDocumentCategories } from './DocumentCategorySelect';
import {
  fileEntityTypes,
  FileEntityType,
  FileFormat,
  fileFormats
} from '../../../models/owns/file';
import { FilterField } from '../../../models/owns/page';
import EntityAutocomplete from './EntityAutocomplete';
import { EntityOption, entityIcon, entityTypeLabelKey } from './documentCenter';

export interface NamedOption {
  id: number;
  name: string;
}

export interface LibraryFilters {
  location: NamedOption | null;
  assetCategory: NamedOption | null;
  entityType: FileEntityType | '';
  entity: EntityOption | null;
  includeDerived: boolean;
  includeChildren: boolean;
  /** Document category ids; UNCATEGORIZED stands for "without category". */
  categories: number[];
  formats: FileFormat[];
  createdBy: NamedOption[];
  createdFrom: string;
  createdTo: string;
  unlinkedOnly: boolean;
  orphansOnly: boolean;
}

export const UNCATEGORIZED = 0;

export const emptyFilters: LibraryFilters = {
  location: null,
  assetCategory: null,
  entityType: '',
  entity: null,
  includeDerived: true,
  includeChildren: true,
  categories: [],
  formats: [],
  createdBy: [],
  createdFrom: '',
  createdTo: '',
  unlinkedOnly: false,
  orphansOnly: false
};

interface Props {
  filters: LibraryFilters;
  onChange: (filters: LibraryFilters) => void;
  isAdmin: boolean;
}

/** Ids of a location and all its descendants (from the mini list, which carries parentId). */
export const locationSubtree = (
  rootId: number,
  locations: { id: number; parentId: number }[]
): number[] => {
  const result = [rootId];
  for (let i = 0; i < result.length; i++) {
    locations
      .filter((location) => location.parentId === result[i])
      .forEach((location) => {
        if (!result.includes(location.id)) result.push(location.id);
      });
  }
  return result;
};

/**
 * Filter panel. Cascade for numerous assets: location → asset category → asset; each level is also
 * a filter on its own ("all documents of compressors in Hall A").
 */
export default function FileLibraryFilters({
  filters,
  onChange,
  isAdmin
}: Props) {
  const { t }: { t: any } = useTranslation();
  const dispatch = useDispatch();
  const { locationsMini } = useSelector((state) => state.locations);
  const { categories } = useSelector((state) => state.categories);
  const { usersMini } = useSelector((state) => state.users);
  const assetCategories = categories['asset-categories'] ?? [];
  const { categories: documentCategories } = useDocumentCategories();
  const { hasViewPermission } = useAuth();
  const categoryName = (id: number) =>
    id === UNCATEGORIZED
      ? t('dc_uncategorized')
      : documentCategories.find((c) => c.id === id)?.name ?? `#${id}`;

  useEffect(() => {
    dispatch(getLocationsMini());
    dispatch(getCategories('asset-categories'));
    dispatch(getUsersMini());
  }, []);

  const set = (changes: Partial<LibraryFilters>) =>
    onChange({ ...filters, ...changes });

  const assetCascadeFilters: FilterField[] = useMemo(() => {
    const result: FilterField[] = [];
    if (filters.location)
      result.push({
        field: 'location.id',
        operation: 'in',
        value: '',
        values: locationSubtree(filters.location.id, locationsMini)
      });
    if (filters.assetCategory)
      result.push({
        field: 'category.id',
        operation: 'eq',
        value: filters.assetCategory.id
      });
    return result;
  }, [filters.location, filters.assetCategory, locationsMini]);

  const supportsChildren =
    filters.entityType === 'ASSET' ||
    filters.entityType === 'LOCATION' ||
    (!filters.entityType && !!filters.location);
  const supportsDerived =
    filters.entityType === 'ASSET' ||
    filters.entityType === 'LOCATION' ||
    (!filters.entityType && (!!filters.location || !!filters.assetCategory));

  return (
    <Box p={2}>
      <Typography variant="subtitle2" color="text.secondary" gutterBottom>
        {t('dc_where')}
      </Typography>
      <Grid container spacing={2}>
        <Grid item xs={12} md={3}>
          <Autocomplete
            size="small"
            options={locationsMini}
            value={
              filters.location
                ? locationsMini.find((l) => l.id === filters.location.id) ??
                  null
                : null
            }
            getOptionLabel={(option: any) => option.name}
            isOptionEqualToValue={(a, b) => a.id === b.id}
            onChange={(_e, value: any) =>
              set({
                location: value ? { id: value.id, name: value.name } : null,
                entity: filters.entityType === 'ASSET' ? null : filters.entity
              })
            }
            renderInput={(params) => (
              <TextField {...params} label={t('location')} />
            )}
          />
        </Grid>
        <Grid item xs={12} md={3}>
          <Autocomplete
            size="small"
            options={assetCategories}
            value={
              filters.assetCategory
                ? assetCategories.find(
                    (c) => c.id === filters.assetCategory.id
                  ) ?? null
                : null
            }
            getOptionLabel={(option: any) => option.name}
            isOptionEqualToValue={(a, b) => a.id === b.id}
            onChange={(_e, value: any) =>
              set({
                assetCategory: value
                  ? { id: value.id, name: value.name }
                  : null,
                entity: filters.entityType === 'ASSET' ? null : filters.entity
              })
            }
            renderInput={(params) => (
              <TextField {...params} label={t('dc_asset_category')} />
            )}
          />
        </Grid>
        <Grid item xs={12} md={2}>
          <FormControl fullWidth size="small">
            <InputLabel>{t('dc_linked_to')}</InputLabel>
            <Select
              value={filters.entityType}
              label={t('dc_linked_to')}
              onChange={(event) =>
                set({
                  entityType: event.target.value as FileEntityType | '',
                  entity: null
                })
              }
            >
              <MenuItem value="">
                <em>{t('dc_any')}</em>
              </MenuItem>
              {fileEntityTypes.map((type) => (
                <MenuItem key={type} value={type}>
                  <Box display="flex" alignItems="center" gap={1}>
                    {entityIcon(type)}
                    {t(entityTypeLabelKey[type])}
                  </Box>
                </MenuItem>
              ))}
            </Select>
          </FormControl>
        </Grid>
        <Grid item xs={12} md={4}>
          {filters.entityType ? (
            <EntityAutocomplete
              entityType={filters.entityType}
              value={filters.entity}
              onChange={(entity) => set({ entity })}
              label={t(entityTypeLabelKey[filters.entityType])}
              extraFilters={
                filters.entityType === 'ASSET' ? assetCascadeFilters : []
              }
            />
          ) : (
            <Typography variant="body2" color="text.secondary" mt={1}>
              {t('dc_linked_to_hint')}
            </Typography>
          )}
        </Grid>
        <Grid item xs={12}>
          <FormControlLabel
            disabled={!supportsDerived}
            control={
              <Switch
                checked={filters.includeDerived}
                onChange={(event) =>
                  set({ includeDerived: event.target.checked })
                }
              />
            }
            label={t('dc_include_derived')}
          />
          <FormControlLabel
            disabled={!supportsChildren}
            control={
              <Switch
                checked={filters.includeChildren}
                onChange={(event) =>
                  set({ includeChildren: event.target.checked })
                }
              />
            }
            label={t('dc_include_children')}
          />
        </Grid>
      </Grid>
      <Divider sx={{ my: 2 }} />
      <Typography variant="subtitle2" color="text.secondary" gutterBottom>
        {t('dc_document')}
      </Typography>
      <Grid container spacing={2}>
        <Grid item xs={12} md={3}>
          <FormControl fullWidth size="small">
            <InputLabel>{t('category')}</InputLabel>
            <Select
              multiple
              value={filters.categories}
              onChange={(event) =>
                set({ categories: event.target.value as number[] })
              }
              input={<OutlinedInput label={t('category')} />}
              renderValue={(selected) =>
                (selected as number[]).map(categoryName).join(', ')
              }
            >
              <MenuItem value={UNCATEGORIZED}>
                <Checkbox
                  checked={filters.categories.includes(UNCATEGORIZED)}
                />
                <ListItemText primary={<em>{t('dc_uncategorized')}</em>} />
              </MenuItem>
              {documentCategories.map((category) => (
                <MenuItem key={category.id} value={category.id}>
                  <Checkbox
                    checked={filters.categories.includes(category.id)}
                  />
                  <ListItemText primary={category.name} />
                </MenuItem>
              ))}
            </Select>
          </FormControl>
          {hasViewPermission(PermissionEntity.CATEGORIES) && (
            <Link
              component={RouterLink}
              to="/app/categories/documents"
              variant="caption"
              sx={{ display: 'inline-block', mt: 0.5, ml: 0.5 }}
            >
              {t('dc_manage_categories')}
            </Link>
          )}
        </Grid>
        <Grid item xs={12} md={3}>
          <FormControl fullWidth size="small">
            <InputLabel>{t('dc_format')}</InputLabel>
            <Select
              multiple
              value={filters.formats}
              onChange={(event) =>
                set({ formats: event.target.value as FileFormat[] })
              }
              input={<OutlinedInput label={t('dc_format')} />}
              renderValue={(selected) =>
                (selected as FileFormat[])
                  .map((f) => t(`file_format.${f}`))
                  .join(', ')
              }
            >
              {fileFormats.map((format) => (
                <MenuItem key={format} value={format}>
                  <Checkbox checked={filters.formats.includes(format)} />
                  <ListItemText primary={t(`file_format.${format}`)} />
                </MenuItem>
              ))}
            </Select>
          </FormControl>
        </Grid>
        <Grid item xs={12} md={2}>
          <Autocomplete
            multiple
            size="small"
            options={usersMini.map((u) => ({
              id: u.id,
              name: `${u.firstName ?? ''} ${u.lastName ?? ''}`.trim()
            }))}
            value={filters.createdBy}
            getOptionLabel={(option: any) => option.name}
            isOptionEqualToValue={(a, b) => a.id === b.id}
            onChange={(_e, value: any) => set({ createdBy: value })}
            renderInput={(params) => (
              <TextField {...params} label={t('uploaded_by')} />
            )}
          />
        </Grid>
        <Grid item xs={6} md={2}>
          <TextField
            fullWidth
            size="small"
            type="date"
            label={t('dc_uploaded_from')}
            InputLabelProps={{ shrink: true }}
            value={filters.createdFrom}
            onChange={(event) => set({ createdFrom: event.target.value })}
          />
        </Grid>
        <Grid item xs={6} md={2}>
          <TextField
            fullWidth
            size="small"
            type="date"
            label={t('dc_uploaded_to')}
            InputLabelProps={{ shrink: true }}
            value={filters.createdTo}
            onChange={(event) => set({ createdTo: event.target.value })}
          />
        </Grid>
        <Grid item xs={12}>
          <FormControlLabel
            control={
              <Checkbox
                checked={filters.unlinkedOnly}
                onChange={(event) =>
                  set({
                    unlinkedOnly: event.target.checked,
                    orphansOnly: false
                  })
                }
              />
            }
            label={t('dc_unlinked_only')}
          />
          {isAdmin && (
            <FormControlLabel
              control={
                <Checkbox
                  color="warning"
                  checked={filters.orphansOnly}
                  onChange={(event) =>
                    set({
                      orphansOnly: event.target.checked,
                      unlinkedOnly: false
                    })
                  }
                />
              }
              label={t('dc_orphans_only')}
            />
          )}
        </Grid>
      </Grid>
    </Box>
  );
}
