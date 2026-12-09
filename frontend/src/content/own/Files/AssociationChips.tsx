import { Box, Chip, Popover, Stack, Tooltip } from '@mui/material';
import { MouseEvent, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useNavigate } from 'react-router-dom';
import { FileAssociation } from '../../../models/owns/file';
import {
  associationText,
  entityIcon,
  entityTypeLabelKey,
  entityUrl
} from './documentCenter';

interface ChipProps {
  association: FileAssociation;
  onDelete?: () => void;
}

/**
 * One link. A link the user cannot view shows only the entity type, without name and without
 * navigation (rule D5). Work orders / requests show their asset ("· Pressa 01").
 */
export function AssociationChip({ association, onDelete }: ChipProps) {
  const { t }: { t: any } = useTranslation();
  const navigate = useNavigate();
  const typeLabel = t(entityTypeLabelKey[association.entityType]);
  if (!association.visible) {
    return (
      <Tooltip title={t('dc_restricted_entity')}>
        <Chip
          size="small"
          variant="outlined"
          icon={entityIcon(association.entityType)}
          label={`${typeLabel} (${t('dc_restricted')})`}
        />
      </Tooltip>
    );
  }
  const text = associationText(association);
  const relation =
    association.relation !== 'FILE'
      ? ` (${t(`dc_relation.${association.relation}`)})`
      : '';
  const label = `${text}${
    association.assetName ? ` · ${association.assetName}` : ''
  }${relation}`;
  return (
    <Tooltip title={`${typeLabel}: ${label}`}>
      <Chip
        size="small"
        icon={entityIcon(association.entityType)}
        label={label}
        clickable
        onClick={(event) => {
          event.stopPropagation();
          navigate(entityUrl(association.entityType, association.entityId));
        }}
        onDelete={
          onDelete
            ? (event) => {
                event?.stopPropagation?.();
                onDelete();
              }
            : undefined
        }
        sx={{ maxWidth: 260 }}
      />
    </Tooltip>
  );
}

interface Props {
  associations: FileAssociation[];
  max?: number;
}

/** At most `max` chips, then "+N" opening the full list. "—" when the file has no link. */
export default function AssociationChips({ associations, max = 2 }: Props) {
  const [anchor, setAnchor] = useState<HTMLElement | null>(null);
  if (!associations?.length) return <Box color="text.secondary">—</Box>;
  const shown = associations.slice(0, max);
  const hidden = associations.length - shown.length;
  return (
    <Box display="flex" flexWrap="wrap" gap={0.5}>
      {shown.map((association) => (
        <AssociationChip
          key={`${association.entityType}-${association.entityId}-${association.relation}`}
          association={association}
        />
      ))}
      {hidden > 0 && (
        <>
          <Chip
            size="small"
            label={`+${hidden}`}
            onClick={(event: MouseEvent<HTMLElement>) => {
              event.stopPropagation();
              setAnchor(event.currentTarget);
            }}
          />
          <Popover
            open={Boolean(anchor)}
            anchorEl={anchor}
            onClose={(event: any) => {
              event?.stopPropagation?.();
              setAnchor(null);
            }}
            onClick={(event) => event.stopPropagation()}
            anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
          >
            <Stack spacing={1} p={2}>
              {associations.map((association) => (
                <AssociationChip
                  key={`${association.entityType}-${association.entityId}-${association.relation}`}
                  association={association}
                />
              ))}
            </Stack>
          </Popover>
        </>
      )}
    </Box>
  );
}
