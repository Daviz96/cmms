import Inventory2TwoToneIcon from '@mui/icons-material/Inventory2TwoTone';
import PlaceTwoToneIcon from '@mui/icons-material/PlaceTwoTone';
import BuildTwoToneIcon from '@mui/icons-material/BuildTwoTone';
import InboxTwoToneIcon from '@mui/icons-material/InboxTwoTone';
import EventRepeatTwoToneIcon from '@mui/icons-material/EventRepeatTwoTone';
import CategoryTwoToneIcon from '@mui/icons-material/CategoryTwoTone';
import PictureAsPdfTwoToneIcon from '@mui/icons-material/PictureAsPdfTwoTone';
import DescriptionTwoToneIcon from '@mui/icons-material/DescriptionTwoTone';
import TableChartTwoToneIcon from '@mui/icons-material/TableChartTwoTone';
import ImageTwoToneIcon from '@mui/icons-material/ImageTwoTone';
import ArchitectureTwoToneIcon from '@mui/icons-material/ArchitectureTwoTone';
import PrecisionManufacturingTwoToneIcon from '@mui/icons-material/PrecisionManufacturingTwoTone';
import FolderZipTwoToneIcon from '@mui/icons-material/FolderZipTwoTone';
import ArticleTwoToneIcon from '@mui/icons-material/ArticleTwoTone';
import InsertDriveFileTwoToneIcon from '@mui/icons-material/InsertDriveFileTwoTone';
import { ReactElement } from 'react';
import api from '../../../utils/api';
import { Page, SearchCriteria } from '../../../models/owns/page';
import {
  FileAssociation,
  FileEntityType,
  FileFormat
} from '../../../models/owns/file';
import {
  getAssetUrl,
  getLocationUrl,
  getPartUrl,
  getPreventiveMaintenanceUrl,
  getRequestUrl,
  getWorkOrderUrl
} from '../../../utils/urlPaths';

export interface EntityOption {
  id: number;
  label: string;
  secondary?: string;
}

/** i18n key of the singular entity name (existing keys). */
export const entityTypeLabelKey: Record<FileEntityType, string> = {
  ASSET: 'asset',
  LOCATION: 'location',
  WORK_ORDER: 'work_order',
  REQUEST: 'request',
  PREVENTIVE_MAINTENANCE: 'preventive_maintenance',
  PART: 'part'
};

export const entityIcon = (
  type: FileEntityType,
  fontSize: 'small' | 'inherit' = 'small'
): ReactElement => {
  switch (type) {
    case 'ASSET':
      return <Inventory2TwoToneIcon fontSize={fontSize} />;
    case 'LOCATION':
      return <PlaceTwoToneIcon fontSize={fontSize} />;
    case 'WORK_ORDER':
      return <BuildTwoToneIcon fontSize={fontSize} />;
    case 'REQUEST':
      return <InboxTwoToneIcon fontSize={fontSize} />;
    case 'PREVENTIVE_MAINTENANCE':
      return <EventRepeatTwoToneIcon fontSize={fontSize} />;
    default:
      return <CategoryTwoToneIcon fontSize={fontSize} />;
  }
};

export const formatIcon = (format?: FileFormat): ReactElement => {
  switch (format) {
    case 'PDF':
      return <PictureAsPdfTwoToneIcon color="error" />;
    case 'WORD':
      return <DescriptionTwoToneIcon color="primary" />;
    case 'EXCEL':
      return <TableChartTwoToneIcon color="success" />;
    case 'IMAGE':
      return <ImageTwoToneIcon color="info" />;
    case 'CAD':
      return <ArchitectureTwoToneIcon color="secondary" />;
    case 'CNC':
      return <PrecisionManufacturingTwoToneIcon color="warning" />;
    case 'ARCHIVE':
      return <FolderZipTwoToneIcon />;
    case 'TEXT':
      return <ArticleTwoToneIcon />;
    default:
      return <InsertDriveFileTwoToneIcon />;
  }
};

export const entityUrl = (type: FileEntityType, id: number): string => {
  switch (type) {
    case 'ASSET':
      return getAssetUrl(id);
    case 'LOCATION':
      return getLocationUrl(id);
    case 'WORK_ORDER':
      return getWorkOrderUrl(id);
    case 'REQUEST':
      return getRequestUrl(id);
    case 'PREVENTIVE_MAINTENANCE':
      return getPreventiveMaintenanceUrl(id);
    case 'PART':
      return getPartUrl(id);
  }
};

/** Short chip text: "#WO000057 Title" for work orders/requests, the name otherwise. */
export const associationText = (association: FileAssociation): string => {
  const { label, customId, entityType } = association;
  if (
    customId &&
    ['WORK_ORDER', 'REQUEST', 'PREVENTIVE_MAINTENANCE'].includes(entityType)
  )
    return `#${customId}${label ? ` ${label}` : ''}`;
  return label || `#${association.entityId}`;
};

const searchConfig: Record<
  FileEntityType,
  { path: string; fields: string[]; sortField: string }
> = {
  ASSET: {
    path: 'assets/search',
    fields: ['name', 'customId', 'serialNumber', 'model', 'barCode'],
    sortField: 'name'
  },
  LOCATION: {
    path: 'locations/search',
    fields: ['name', 'customId', 'address'],
    sortField: 'name'
  },
  WORK_ORDER: {
    path: 'work-orders/search',
    fields: ['title', 'customId'],
    sortField: 'createdAt'
  },
  REQUEST: {
    path: 'requests/search',
    fields: ['title', 'customId'],
    sortField: 'createdAt'
  },
  PREVENTIVE_MAINTENANCE: {
    path: 'preventive-maintenances/search',
    fields: ['name', 'title', 'customId'],
    sortField: 'createdAt'
  },
  PART: {
    path: 'parts/search',
    fields: ['name', 'barcode', 'description'],
    sortField: 'name'
  }
};

/**
 * Server-side autocomplete (max 20 results). The entity search endpoints apply the same visibility
 * rules as the entity pages (asset scoping v1.3.0 included), so a user only finds what they can see.
 */
export const searchEntities = async (
  type: FileEntityType,
  query: string,
  extraFilters: SearchCriteria['filterFields'] = []
): Promise<EntityOption[]> => {
  const config = searchConfig[type];
  const [first, ...rest] = config.fields;
  const criteria: SearchCriteria = {
    filterFields: [
      ...extraFilters,
      ...(query
        ? [
            {
              field: first,
              operation: 'cn' as const,
              value: query,
              alternatives: rest.map((field) => ({
                field,
                operation: 'cn' as const,
                value: query
              }))
            }
          ]
        : [])
    ],
    pageNum: 0,
    pageSize: 20,
    sortField: config.sortField,
    direction: config.sortField === 'name' ? 'ASC' : 'DESC'
  };
  const page = await api.post<Page<any>>(config.path, criteria);
  return page.content.map((entity) => toOption(type, entity));
};

const toOption = (type: FileEntityType, entity: any): EntityOption => {
  switch (type) {
    case 'ASSET':
      return {
        id: entity.id,
        label: entity.name,
        secondary: [entity.customId, entity.location?.name]
          .filter(Boolean)
          .join(' · ')
      };
    case 'LOCATION':
      return {
        id: entity.id,
        label: entity.name,
        secondary: [entity.customId, entity.address].filter(Boolean).join(' · ')
      };
    case 'WORK_ORDER':
    case 'REQUEST':
      return {
        id: entity.id,
        label: `${entity.customId ? `#${entity.customId} ` : ''}${
          entity.title ?? ''
        }`,
        secondary: entity.asset?.name
      };
    case 'PREVENTIVE_MAINTENANCE':
      return {
        id: entity.id,
        label: `${entity.customId ? `#${entity.customId} ` : ''}${
          entity.name || entity.title || ''
        }`,
        secondary: entity.asset?.name
      };
    default:
      return { id: entity.id, label: entity.name };
  }
};

const RECENT_KEY = 'documentCenter.recentEntities';

/** Last 5 entities used in the filter, per type, kept in localStorage. */
export const getRecentEntities = (type: FileEntityType): EntityOption[] => {
  try {
    const all = JSON.parse(localStorage.getItem(RECENT_KEY) ?? '{}');
    return Array.isArray(all[type]) ? all[type] : [];
  } catch {
    return [];
  }
};

export const pushRecentEntity = (
  type: FileEntityType,
  option: EntityOption
) => {
  try {
    const all = JSON.parse(localStorage.getItem(RECENT_KEY) ?? '{}');
    const list: EntityOption[] = Array.isArray(all[type]) ? all[type] : [];
    all[type] = [option, ...list.filter((o) => o.id !== option.id)].slice(0, 5);
    localStorage.setItem(RECENT_KEY, JSON.stringify(all));
  } catch {
    // storage unavailable: recents are a convenience only
  }
};

export const formatBytesHint = (file: { size?: number }): string => {
  const size = file?.size;
  if (!size) return '';
  if (size < 1024) return `${size} B`;
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(0)} KB`;
  return `${(size / 1024 / 1024).toFixed(1)} MB`;
};
