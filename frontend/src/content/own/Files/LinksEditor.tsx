import {
  Box,
  Button,
  Chip,
  FormControl,
  Grid,
  InputLabel,
  MenuItem,
  Select,
  Typography
} from '@mui/material';
import AddLinkTwoToneIcon from '@mui/icons-material/AddLinkTwoTone';
import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { fileEntityTypes, FileEntityType } from '../../../models/owns/file';
import EntityAutocomplete from './EntityAutocomplete';
import { EntityOption, entityIcon, entityTypeLabelKey } from './documentCenter';

export interface PendingLink {
  entityType: FileEntityType;
  entityId: number;
  label: string;
}

interface Props {
  links: PendingLink[];
  onAdd: (link: PendingLink) => void;
  onRemove: (link: PendingLink) => void;
  disabled?: boolean;
  /** false when the caller already shows the current links. */
  showList?: boolean;
}

/** Links chosen before saving (upload dialog): chips + "entity type → entity" picker. */
export default function LinksEditor({
  links,
  onAdd,
  onRemove,
  disabled,
  showList = true
}: Props) {
  const { t }: { t: any } = useTranslation();
  const [entityType, setEntityType] = useState<FileEntityType>('ASSET');
  const [entity, setEntity] = useState<EntityOption | null>(null);

  return (
    <Box>
      {showList && (
        <Box display="flex" flexWrap="wrap" gap={1} mb={links.length ? 2 : 0}>
          {links.map((link) => (
            <Chip
              key={`${link.entityType}-${link.entityId}`}
              icon={entityIcon(link.entityType)}
              label={`${t(entityTypeLabelKey[link.entityType])}: ${link.label}`}
              onDelete={disabled ? undefined : () => onRemove(link)}
            />
          ))}
          {!links.length && (
            <Typography variant="body2" color="text.secondary" mb={1}>
              {t('dc_no_links_yet')}
            </Typography>
          )}
        </Box>
      )}
      <Grid container spacing={1} alignItems="center">
        <Grid item xs={12} md={4}>
          <FormControl fullWidth size="small">
            <InputLabel>{t('dc_entity_type')}</InputLabel>
            <Select
              value={entityType}
              label={t('dc_entity_type')}
              disabled={disabled}
              onChange={(event) => {
                setEntityType(event.target.value as FileEntityType);
                setEntity(null);
              }}
            >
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
        <Grid item xs={12} md={6}>
          <EntityAutocomplete
            key={entityType}
            entityType={entityType}
            value={entity}
            onChange={setEntity}
            label={t(entityTypeLabelKey[entityType])}
            excludeIds={links
              .filter((l) => l.entityType === entityType)
              .map((l) => l.entityId)}
          />
        </Grid>
        <Grid item xs={12} md={2}>
          <Button
            fullWidth
            variant="outlined"
            startIcon={<AddLinkTwoToneIcon />}
            disabled={!entity || disabled}
            onClick={() => {
              onAdd({ entityType, entityId: entity.id, label: entity.label });
              setEntity(null);
            }}
          >
            {t('dc_link')}
          </Button>
        </Grid>
      </Grid>
    </Box>
  );
}
