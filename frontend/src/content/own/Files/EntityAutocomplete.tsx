import {
  Autocomplete,
  Box,
  CircularProgress,
  TextField,
  Typography
} from '@mui/material';
import { useEffect, useMemo, useState } from 'react';
import { useTranslation } from 'react-i18next';
import debounce from 'lodash.debounce';
import { FileEntityType } from '../../../models/owns/file';
import { FilterField } from '../../../models/owns/page';
import {
  EntityOption,
  entityIcon,
  getRecentEntities,
  pushRecentEntity,
  searchEntities
} from './documentCenter';

interface Props {
  entityType: FileEntityType;
  value: EntityOption | null;
  onChange: (value: EntityOption | null) => void;
  label?: string;
  /** Extra server-side filters, e.g. location/category for the asset cascade. */
  extraFilters?: FilterField[];
  size?: 'small' | 'medium';
  excludeIds?: number[];
}

/**
 * Type-ahead entity selector: results come from the entity's search endpoint (max 20), never from a
 * full list, so it scales to thousands of work orders. With an empty input it shows the last
 * entities used.
 */
export default function EntityAutocomplete({
  entityType,
  value,
  onChange,
  label,
  extraFilters = [],
  size = 'small',
  excludeIds = []
}: Props) {
  const { t }: { t: any } = useTranslation();
  const [input, setInput] = useState('');
  const [options, setOptions] = useState<EntityOption[]>([]);
  const [loading, setLoading] = useState(false);
  const filtersKey = JSON.stringify(extraFilters);

  const load = useMemo(
    () =>
      debounce((query: string, filters: FilterField[]) => {
        setLoading(true);
        searchEntities(entityType, query, filters)
          .then((result) => {
            const recent = query ? [] : getRecentEntities(entityType);
            const ids = new Set(result.map((o) => o.id));
            setOptions([...recent.filter((o) => !ids.has(o.id)), ...result]);
          })
          .catch(() => setOptions([]))
          .finally(() => setLoading(false));
      }, 350),
    [entityType]
  );

  useEffect(() => {
    load(input, extraFilters);
  }, [input, filtersKey, load]);

  useEffect(() => () => load.cancel(), [load]);

  return (
    <Autocomplete
      size={size}
      value={value}
      options={options.filter((o) => !excludeIds.includes(o.id))}
      loading={loading}
      filterOptions={(x) => x}
      isOptionEqualToValue={(option, val) => option.id === val.id}
      getOptionLabel={(option: any) => option.label ?? ''}
      onInputChange={(_event, newInput, reason) => {
        if (reason !== 'reset') setInput(newInput);
      }}
      onChange={(_event, newValue: EntityOption | null) => {
        if (newValue) pushRecentEntity(entityType, newValue);
        onChange(newValue);
      }}
      noOptionsText={t('dc_no_results')}
      loadingText={t('dc_loading')}
      renderOption={(props, option) => (
        <li {...props} key={option.id}>
          <Box display="flex" alignItems="center" gap={1}>
            {entityIcon(entityType)}
            <Box>
              <Typography variant="body2">{option.label}</Typography>
              {option.secondary && (
                <Typography variant="caption" color="text.secondary">
                  {option.secondary}
                </Typography>
              )}
            </Box>
          </Box>
        </li>
      )}
      renderInput={(params) => (
        <TextField
          {...params}
          label={label}
          placeholder={t('dc_type_to_search')}
          InputProps={{
            ...params.InputProps,
            endAdornment: (
              <>
                {loading ? (
                  <CircularProgress color="inherit" size={16} />
                ) : null}
                {params.InputProps.endAdornment}
              </>
            )
          }}
        />
      )}
    />
  );
}
