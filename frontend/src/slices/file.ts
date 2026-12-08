import type { PayloadAction } from '@reduxjs/toolkit';
import { createSlice } from '@reduxjs/toolkit';
import type { AppThunk } from 'src/store';
import File, {
  FileAssociation,
  FileEntityType,
  FileLibraryCriteria,
  FileLibraryItem,
  FileType,
  FileUploadMetadata
} from '../models/owns/file';
import api, { authHeader } from '../utils/api';
import { getInitialPage, Page, SearchCriteria } from '../models/owns/page';
import { revertAll } from 'src/utils/redux';
import i18n from 'i18next';
import downloadFile from 'downloadjs';

const basePath = 'files';

interface FileState {
  files: Page<File>;
  singleFile: File;
  loadingGet: boolean;
  library: Page<FileLibraryItem>;
  loadingLibrary: boolean;
}

const initialState: FileState = {
  files: getInitialPage<File>(),
  singleFile: null,
  loadingGet: false,
  library: getInitialPage<FileLibraryItem>(),
  loadingLibrary: false
};

const slice = createSlice({
  name: 'files',
  initialState,
  extraReducers: (builder) => builder.addCase(revertAll, () => initialState),
  reducers: {
    getFiles(state: FileState, action: PayloadAction<{ files: Page<File> }>) {
      const { files } = action.payload;
      state.files = files;
    },
    getSingleFile(state: FileState, action: PayloadAction<{ file: File }>) {
      const { file } = action.payload;
      state.singleFile = file;
    },
    editFile(state: FileState, action: PayloadAction<{ file: File }>) {
      const { file } = action.payload;
      const inContent = state.files.content.some(
        (file1) => file1.id === file.id
      );
      if (inContent) {
        state.files.content = state.files.content.map((file1) => {
          if (file1.id === file.id) {
            return file;
          }
          return file1;
        });
      } else {
        state.singleFile = file;
      }
    },
    addFile(state: FileState, action: PayloadAction<{ file: File }>) {
      const { file } = action.payload;
      state.files.content = [file, ...state.files.content];
    },
    addFiles(state: FileState, action: PayloadAction<{ files: File[] }>) {
      const { files } = action.payload;
      let visibleFiles = files.filter((file) => !file.hidden);
      state.files.content = [...state.files.content, ...visibleFiles];
    },
    deleteFile(state: FileState, action: PayloadAction<{ id: number }>) {
      const { id } = action.payload;
      state.files.content = state.files.content.filter(
        (file) => file.id !== id
      );
      state.library.content = state.library.content.filter(
        (file) => file.id !== id
      );
    },
    getLibrary(
      state: FileState,
      action: PayloadAction<{ library: Page<FileLibraryItem> }>
    ) {
      state.library = action.payload.library;
    },
    setLoadingLibrary(
      state: FileState,
      action: PayloadAction<{ loading: boolean }>
    ) {
      state.loadingLibrary = action.payload.loading;
    },
    updateLibraryItem(
      state: FileState,
      action: PayloadAction<{ id: number; changes: Partial<FileLibraryItem> }>
    ) {
      const { id, changes } = action.payload;
      state.library.content = state.library.content.map((file) =>
        file.id === id ? { ...file, ...changes } : file
      );
    },
    setLoadingGet(
      state: FileState,
      action: PayloadAction<{ loading: boolean }>
    ) {
      const { loading } = action.payload;
      state.loadingGet = loading;
    },
    clearSingleFile(state: FileState, action: PayloadAction<{}>) {
      state.singleFile = null;
    }
  }
});

export const reducer = slice.reducer;

export const getFiles =
  (criteria: SearchCriteria): AppThunk =>
  async (dispatch) => {
    try {
      dispatch(slice.actions.setLoadingGet({ loading: true }));
      const files = await api.post<Page<File>>(`${basePath}/search`, criteria);
      dispatch(slice.actions.getFiles({ files }));
    } finally {
      dispatch(slice.actions.setLoadingGet({ loading: false }));
    }
  };

export const getSingleFile =
  (id: number): AppThunk =>
  async (dispatch) => {
    dispatch(slice.actions.setLoadingGet({ loading: true }));
    const file = await api.get<File>(`${basePath}/${id}`);
    dispatch(slice.actions.getSingleFile({ file }));
    dispatch(slice.actions.setLoadingGet({ loading: false }));
  };

export const editFile =
  (id: number, file): AppThunk =>
  async (dispatch) => {
    const fileResponse = await api.patch<File>(`${basePath}/${id}`, file);
    dispatch(slice.actions.editFile({ file: fileResponse }));
  };

export const addFiles =
  (
    files: any[],
    fileType: FileType = 'OTHER',
    taskId?: number,
    hidden?: 'true' | 'false',
    bypass?: boolean
  ): AppThunk =>
  async (dispatch) => {
    let formData = new FormData();
    const headers = authHeader(false);
    delete headers['Content-Type'];
    files.forEach((file) => formData.append('files', file));
    formData.append('type', fileType);
    formData.append('hidden', hidden);
    if (typeof bypass === 'boolean') {
      formData.append('bypass', bypass.toString());
    }
    const baseRoute = `${basePath}/upload`;
    const filesResponse = await api.post<File[]>(
      taskId ? `${baseRoute}?taskId=${taskId}` : baseRoute,
      formData,
      {
        headers
      },
      true
    );
    dispatch(slice.actions.addFiles({ files: filesResponse }));
    return filesResponse.map((file) => file.id);
  };
export const deleteFile =
  (id: number): AppThunk =>
  async (dispatch) => {
    const fileResponse = await api.deletes<{ success: boolean }>(
      `${basePath}/${id}`
    );
    const { success } = fileResponse;
    if (success) {
      dispatch(slice.actions.deleteFile({ id }));
    }
  };
/** Document center search (POST /files/library/search). */
export const getFileLibrary =
  (criteria: FileLibraryCriteria): AppThunk =>
  async (dispatch) => {
    try {
      dispatch(slice.actions.setLoadingLibrary({ loading: true }));
      const library = await api.post<Page<FileLibraryItem>>(
        `${basePath}/library/search`,
        criteria
      );
      dispatch(slice.actions.getLibrary({ library }));
    } finally {
      dispatch(slice.actions.setLoadingLibrary({ loading: false }));
    }
  };

/**
 * Upload with optional document metadata and links. The metadata applies to every file of the
 * request, so the document center sends one request per file.
 */
export const uploadDocuments =
  (files: any[], metadata: FileUploadMetadata): AppThunk =>
  async () => {
    const formData = new FormData();
    const headers = authHeader(false);
    delete headers['Content-Type'];
    files.forEach((file) => formData.append('files', file));
    const isImage = files.every((file) => file.type?.startsWith('image/'));
    formData.append('type', isImage ? 'IMAGE' : 'OTHER');
    formData.append('hidden', 'false');
    if (metadata.title) formData.append('title', metadata.title);
    if (metadata.description)
      formData.append('description', metadata.description);
    if (metadata.categoryId)
      formData.append('categoryId', String(metadata.categoryId));
    (metadata.links ?? []).forEach((link) =>
      formData.append('links', `${link.entityType}:${link.entityId}`)
    );
    return api.post<File[]>(`${basePath}/upload`, formData, { headers }, true);
  };

export const editDocument =
  (
    id: number,
    values: {
      name: string;
      title: string;
      description: string;
      /** null clears the category. */
      categoryId: number | null;
    }
  ): AppThunk =>
  async (dispatch) => {
    const file = await api.patch<File>(`${basePath}/${id}`, values);
    dispatch(slice.actions.updateLibraryItem({ id, changes: file }));
    return file;
  };

export const getFileAssociations =
  (id: number): AppThunk =>
  async () =>
    api.get<FileAssociation[]>(`${basePath}/${id}/associations`);

export const addFileAssociation =
  (id: number, entityType: FileEntityType, entityId: number): AppThunk =>
  async (dispatch) => {
    const associations = await api.post<FileAssociation[]>(
      `${basePath}/${id}/associations`,
      { entityType, entityId }
    );
    dispatch(
      slice.actions.updateLibraryItem({ id, changes: { associations } })
    );
    return associations;
  };

export const removeFileAssociation =
  (id: number, entityType: FileEntityType, entityId: number): AppThunk =>
  async (dispatch) => {
    const associations = await api.deletes<FileAssociation[]>(
      `${basePath}/${id}/associations/${entityType}/${entityId}`
    );
    dispatch(
      slice.actions.updateLibraryItem({ id, changes: { associations } })
    );
    return associations;
  };

export const clearSingleFile = (): AppThunk => async (dispatch) => {
  dispatch(slice.actions.clearSingleFile({}));
};

export const uploadToRequestPortal =
  (
    uuid: string,
    files: any[],
    fileType: FileType,
    recaptchaToken?: string
  ): AppThunk =>
  async (dispatch) => {
    let formData = new FormData();
    const headers = authHeader(true);
    delete headers['Content-Type'];
    files.forEach((file) => formData.append('files', file));
    formData.append('type', fileType);
    if (recaptchaToken) {
      formData.append('recaptchaToken', recaptchaToken);
    }
    const filesResponse = await api.post<File[]>(
      `${basePath}/upload/request-portal/${uuid}`,
      formData,
      {
        headers
      },
      true
    );
    dispatch(slice.actions.addFiles({ files: filesResponse }));
    return filesResponse.map((file) => file.id);
  };

export default slice;
