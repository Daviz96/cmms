import { homeUrl } from '../config';

export const getAssetUrl = (id) => {
  return `/app/assets/${id}/details`;
};

export const getLocationUrl = (id) => {
  return `/app/locations/${id}`;
};

export const getUserUrl = (id) => {
  return `/app/people-teams/people/${id}`;
};
export const getTeamUrl = (id) => {
  return `/app/people-teams/teams/${id}`;
};

export const getRequestUrl = (id) => {
  return `/app/requests/${id}`;
};

export const getWorkOrderUrl = (id) => {
  return `/app/work-orders/${id}`;
};

export const getPartUrl = (id) => {
  return `/app/inventory/parts/${id}`;
};

export const getMeterUrl = (id) => {
  return `/app/meters/${id}`;
};

export const getCustomerUrl = (id) => {
  return `/app/vendors-customers/customers/${id}`;
};
export const getVendorUrl = (id) => {
  return `/app/vendors-customers/vendors/${id}`;
};
export const getPurchaseOrderUrl = (id) => {
  return `/app/purchase-orders/${id}`;
};
/** Document center (Pliki) filtered on an entity, including documents of its WOs/requests. */
export const getFileLibraryUrl = (
  entityType:
    | 'ASSET'
    | 'LOCATION'
    | 'WORK_ORDER'
    | 'REQUEST'
    | 'PART'
    | 'PREVENTIVE_MAINTENANCE',
  id: number,
  label?: string
) => {
  const params = new URLSearchParams({ entityType, entityId: String(id) });
  if (label) params.set('entityLabel', label);
  return `/app/files?${params.toString()}`;
};

export const getPreventiveMaintenanceUrl = (id) => {
  return `/app/preventive-maintenances/${id}`;
};

export const getLocalizedHomeUrl = (
  path: string,
  lang: string,
  params?: Record<string, string>
) => {
  const base = homeUrl || 'https://atlas-cmms.com';
  const url = new URL(`${lang.replace('_', '-').toLowerCase()}/${path}`, base);

  if (params) {
    Object.entries(params).forEach(([key, value]) =>
      url.searchParams.set(key, value)
    );
  }

  return url.toString();
};
