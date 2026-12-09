import { Audit } from './audit';

export type FileType = 'IMAGE' | 'OTHER';

/** Document category, managed by the company in Kategorie > Dokumenty (`/document-categories`). */
export interface DocumentCategory {
  id: number;
  name: string;
  description?: string;
}
export const DOCUMENT_CATEGORIES_PATH = 'document-categories';

/** Format groups, derived server side from the stored extension. Labels: `file_format.<VALUE>`. */
export const fileFormats = [
  'PDF',
  'WORD',
  'EXCEL',
  'IMAGE',
  'CAD',
  'CNC',
  'ARCHIVE',
  'TEXT',
  'OTHER'
] as const;
export type FileFormat = typeof fileFormats[number];

export const fileEntityTypes = [
  'ASSET',
  'LOCATION',
  'WORK_ORDER',
  'REQUEST',
  'PREVENTIVE_MAINTENANCE',
  'PART'
] as const;
export type FileEntityType = typeof fileEntityTypes[number];

export type FileAssociationRelation =
  | 'FILE'
  | 'IMAGE'
  | 'SIGNATURE'
  | 'TASK'
  | 'COMMENT'
  | 'AUDIO';

export interface FileAssociation {
  entityType: FileEntityType;
  entityId: number;
  relation: FileAssociationRelation;
  visible: boolean;
  label?: string;
  customId?: string;
  assetName?: string;
}

export default interface File extends Audit {
  name: string;
  id: number;
  url: string;
  type: FileType;
  hidden: boolean;
  downloadUrl?: string;
  title?: string;
  description?: string;
  category?: { id: number; name: string } | null;
  extension?: string;
  format?: FileFormat;
}

export interface FileLibraryItem extends File {
  associations: FileAssociation[];
  createdByName?: string;
}

export type FileLibraryView = 'DOCUMENTS' | 'PHOTOS' | 'ALL';

export interface FileLibraryCriteria {
  query?: string;
  view: FileLibraryView;
  categoryIds?: number[];
  /** Documents without category (alone, or together with categoryIds). */
  uncategorized?: boolean;
  formats?: FileFormat[];
  createdBy?: number[];
  createdFrom?: string;
  createdTo?: string;
  entityType?: FileEntityType;
  entityId?: number;
  locationId?: number;
  assetCategoryId?: number;
  includeDerived?: boolean;
  includeChildren?: boolean;
  unlinkedOnly?: boolean;
  orphansOnly?: boolean;
  pageNum: number;
  pageSize: number;
  sortField?: 'createdAt' | 'name' | 'id';
  direction?: 'ASC' | 'DESC';
}

export interface FileUploadMetadata {
  title?: string;
  description?: string;
  categoryId?: number | '';
  links?: { entityType: FileEntityType; entityId: number }[];
}
export interface FileMiniDTO {
  name: string;
  id: number;
  url: string;
}
export interface FileThumbnailDTO extends FileMiniDTO {
  thumbnailUrl: string | null;
}
export const files: File[] = [
  {
    name: 'File1',
    id: 54,
    url: 'https://google.com',
    createdAt: 'fghb',
    createdBy: 1,
    updatedAt: 'string',
    updatedBy: 1,
    type: 'OTHER',
    hidden: false
  }
];
