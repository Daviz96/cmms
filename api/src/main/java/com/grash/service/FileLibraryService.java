package com.grash.service;

import com.grash.dto.filelibrary.*;
import com.grash.exception.CustomException;
import com.grash.mapper.FileMapper;
import com.grash.model.*;
import com.grash.model.abstracts.CompanyAudit;
import com.grash.model.enums.*;
import com.grash.repository.*;
import com.grash.repository.FileLibraryRepository.AssociationRow;
import com.grash.repository.FileLibraryRepository.Where;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Document center (Pliki): typed search, links between documents and entities.
 *
 * <p>Security model (feasibility study §10):
 * <ul>
 *     <li>same base as {@code FileService.getSearchCriteria}: company, view FILES, own files only without
 *     view-other FILES;</li>
 *     <li>every entity id coming from the client is loaded through its repository (tenant check of
 *     {@code CompanyAudit.@PostLoad}) and authorized with the entity's own {@code canBeViewedBy} /
 *     {@code canBeEditedBy} before being used in native SQL;</li>
 *     <li>links to entities the user cannot view are returned without name (rule D5).</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class FileLibraryService {
    static final Duration ORPHAN_MIN_AGE = Duration.ofHours(24);
    static final int MAX_PAGE_SIZE = 100;

    private final FileLibraryRepository fileLibraryRepository;
    private final FileRepository fileRepository;
    private final FileMapper fileMapper;
    private final UserRepository userRepository;
    private final AssetRepository assetRepository;
    private final LocationRepository locationRepository;
    private final PartRepository partRepository;
    private final WorkOrderRepository workOrderRepository;
    private final RequestRepository requestRepository;
    private final PreventiveMaintenanceRepository preventiveMaintenanceRepository;
    private final AssetCategoryRepository assetCategoryRepository;

    // ------------------------------------------------------------------ search

    @Transactional(readOnly = true)
    public Page<FileLibraryItemDTO> search(FileLibrarySearchDTO criteria, User user) {
        boolean isClient = user.getRole().getRoleType().equals(RoleType.ROLE_CLIENT);
        if (isClient && !user.getRole().getViewPermissions().contains(PermissionEntity.FILES)) {
            throw new CustomException("Access Denied", HttpStatus.FORBIDDEN);
        }
        if (criteria.isOrphansOnly() && !isAdmin(user)) {
            throw new CustomException("Access Denied", HttpStatus.FORBIDDEN);
        }
        Where where = new Where(user.getCompany().getId());
        if (isClient && !user.getRole().getViewOtherPermissions().contains(PermissionEntity.FILES)) {
            where.and("f.created_by = " + where.param(user.getId()));
        }
        if (criteria.isOrphansOnly()) {
            where.and("f.hidden = true")
                    .and("not " + FileLibraryRepository.HAS_ANY_REFERENCE)
                    .and("f.created_at < " + where.param(Timestamp.from(Instant.now().minus(ORPHAN_MIN_AGE))));
        } else {
            where.and(FileLibraryRepository.LIBRARY_VISIBILITY);
            if (criteria.isUnlinkedOnly()) where.and("not " + FileLibraryRepository.HAS_ANY_REFERENCE);
            applyView(where, criteria.getView());
        }
        applyQuery(where, criteria.getQuery());
        applyCategories(where, criteria.getCategoryIds(), criteria.isUncategorized());
        applyFormats(where, criteria.getFormats());
        if (criteria.getCreatedBy() != null && !criteria.getCreatedBy().isEmpty()) {
            where.and("f.created_by in (" + where.param(criteria.getCreatedBy()) + ")");
        }
        if (criteria.getCreatedFrom() != null) {
            where.and("f.created_at >= " + where.param(Timestamp.from(criteria.getCreatedFrom())));
        }
        if (criteria.getCreatedTo() != null) {
            where.and("f.created_at <= " + where.param(Timestamp.from(criteria.getCreatedTo())));
        }
        applyEntityFilter(where, criteria, user);

        int pageSize = Math.max(1, Math.min(criteria.getPageSize(), MAX_PAGE_SIZE));
        int pageNum = Math.max(0, criteria.getPageNum());
        long total = fileLibraryRepository.count(where);
        List<Long> ids = total == 0 ? List.of()
                : fileLibraryRepository.searchIds(where, orderBy(criteria), pageNum * pageSize, pageSize);
        List<FileLibraryItemDTO> content = toItems(ids, user);
        Sort sort = Sort.by(criteria.getDirection() == null ? Sort.Direction.DESC : criteria.getDirection(),
                normalizedSortField(criteria.getSortField()));
        return new PageImpl<>(content, PageRequest.of(pageNum, pageSize, sort), total);
    }

    static boolean isAdmin(User user) {
        return user.getRole().getRoleType().equals(RoleType.ROLE_CLIENT)
                && user.getRole().getCode() == RoleCode.ADMIN;
    }

    private static String imagePredicate(Where where) {
        return "(f.type = " + where.param(FileType.IMAGE.ordinal()) + " or lower(f.path) ~ "
                + where.param(extensionRegex(FileFormat.IMAGE.getExtensions())) + ")";
    }

    private static void applyView(Where where, FileLibraryView view) {
        if (view == null || view == FileLibraryView.DOCUMENTS) where.and("not " + imagePredicate(where));
        else if (view == FileLibraryView.PHOTOS) where.and(imagePredicate(where));
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static void applyQuery(Where where, String query) {
        if (query == null || query.isBlank()) return;
        String pattern = where.param("%" + escapeLike(query.trim().toLowerCase(Locale.ROOT)) + "%");
        where.and("(unaccent(lower(coalesce(f.title, ''))) like unaccent(" + pattern + ")"
                + " or unaccent(lower(f.name)) like unaccent(" + pattern + ")"
                + " or unaccent(lower(coalesce(f.description, ''))) like unaccent(" + pattern + "))");
    }

    /** Category ids need no tenant check: they only narrow a query already bound to the user's company. */
    static void applyCategories(Where where, List<Long> categoryIds, boolean uncategorized) {
        boolean hasIds = categoryIds != null && !categoryIds.isEmpty();
        if (!hasIds && !uncategorized) return;
        List<String> alternatives = new ArrayList<>();
        if (hasIds) alternatives.add("f.document_category_id in (" + where.param(categoryIds) + ")");
        if (uncategorized) alternatives.add("f.document_category_id is null");
        where.and("(" + String.join(" or ", alternatives) + ")");
    }

    static String extensionRegex(Collection<String> extensions) {
        // Extensions are compile-time constants ([a-z0-9]); the regex is still passed as a bind parameter.
        return "\\.(" + String.join("|", new TreeSet<>(extensions)) + ")$";
    }

    private static void applyFormats(Where where, List<FileFormat> formats) {
        if (formats == null || formats.isEmpty()) return;
        Set<String> selected = formats.stream().filter(format -> format != FileFormat.OTHER)
                .flatMap(format -> format.getExtensions().stream()).collect(Collectors.toSet());
        List<String> clauses = new ArrayList<>();
        if (!selected.isEmpty()) clauses.add("lower(f.path) ~ " + where.param(extensionRegex(selected)));
        if (formats.contains(FileFormat.OTHER)) {
            clauses.add("lower(f.path) !~ " + where.param(extensionRegex(FileFormat.allKnownExtensions())));
        }
        where.and("(" + String.join(" or ", clauses) + ")");
    }

    private static String normalizedSortField(String sortField) {
        if ("name".equals(sortField) || "id".equals(sortField)) return sortField;
        return "createdAt";
    }

    private static String orderBy(FileLibrarySearchDTO criteria) {
        String direction = criteria.getDirection() == Sort.Direction.ASC ? "asc" : "desc";
        return switch (normalizedSortField(criteria.getSortField())) {
            case "name" -> "lower(coalesce(nullif(f.title, ''), f.name)) " + direction + ", f.id " + direction;
            case "id" -> "f.id " + direction;
            default -> "f.created_at " + direction + ", f.id " + direction;
        };
    }

    // ---------------------------------------------------------- entity filters

    private void applyEntityFilter(Where where, FileLibrarySearchDTO criteria, User user) {
        long companyId = user.getCompany().getId();
        boolean derived = !Boolean.FALSE.equals(criteria.getIncludeDerived());
        boolean children = !Boolean.FALSE.equals(criteria.getIncludeChildren());
        if (criteria.getEntityType() != null && criteria.getEntityId() != null) {
            long id = criteria.getEntityId();
            Object entity = loadEntity(criteria.getEntityType(), id);
            if (!canView(entity, user)) throw new CustomException("Access Denied", HttpStatus.FORBIDDEN);
            switch (criteria.getEntityType()) {
                case ASSET -> where.and(assetClause(where,
                        children ? fileLibraryRepository.assetSubtree(id, companyId) : List.of(id), derived));
                case LOCATION -> where.and(locationClause(where,
                        children ? fileLibraryRepository.locationSubtree(id, companyId) : List.of(id), derived, companyId));
                case PART -> where.and(partClause(where, id));
                case WORK_ORDER -> where.and(workOrderClause(where, id));
                case REQUEST -> where.and(requestClause(where, id));
                case PREVENTIVE_MAINTENANCE -> where.and(preventiveMaintenanceClause(where, id));
            }
            return;
        }
        if (criteria.getEntityType() != null) {
            // Type only, e.g. "every document attached to a work order".
            where.and(anyOfTypeClause(criteria.getEntityType()));
        }
        List<Long> locationIds = null;
        if (criteria.getLocationId() != null) {
            Location location = (Location) loadEntity(FileEntityType.LOCATION, criteria.getLocationId());
            if (!location.canBeViewedBy(user)) throw new CustomException("Access Denied", HttpStatus.FORBIDDEN);
            locationIds = children ? fileLibraryRepository.locationSubtree(location.getId(), companyId)
                    : List.of(location.getId());
        }
        if (criteria.getAssetCategoryId() != null) {
            AssetCategory category = assetCategoryRepository.findById(criteria.getAssetCategoryId())
                    .orElseThrow(() -> new CustomException("Asset category not found", HttpStatus.NOT_FOUND));
            // CategoryAbstract is not a CompanyAudit: check the tenant explicitly.
            if (category.getCompanySettings() == null || !category.getCompanySettings().getId()
                    .equals(user.getCompany().getCompanySettings().getId())) {
                throw new CustomException("Asset category not found", HttpStatus.NOT_FOUND);
            }
            List<Long> assetIds = fileLibraryRepository.assetIds(category.getId(), locationIds, companyId);
            where.and(assetIds.isEmpty() ? "false" : assetClause(where, assetIds, derived));
        } else if (locationIds != null) {
            where.and(locationClause(where, locationIds, derived, companyId));
        }
    }

    /** Files of work orders, requests and PMs whose {@code column} (asset_id/location_id) is in {@code p}. */
    private static String derivedClause(String column, String p) {
        return "exists (select 1 from work_order_files x join work_order w on w.id = x.work_order_id"
                + " where x.files_id = f.id and w." + column + " in (" + p + "))"
                + " or exists (select 1 from work_order w where w.image_id = f.id and w." + column + " in (" + p + "))"
                + " or exists (select 1 from task t join work_order w on w.id = t.work_order_id"
                + " where t.id = f.task_id and w." + column + " in (" + p + "))"
                + " or exists (select 1 from comment_files x join comment c on c.id = x.comment_id"
                + " join work_order w on w.id = c.work_order_id where x.files_id = f.id and w." + column + " in (" + p + "))"
                + " or exists (select 1 from request_files x join request r on r.id = x.request_id"
                + " where x.files_id = f.id and r." + column + " in (" + p + "))"
                + " or exists (select 1 from request r where r.image_id = f.id and r." + column + " in (" + p + "))"
                + " or exists (select 1 from preventive_maintenance_files x join preventive_maintenance pm"
                + " on pm.id = x.preventive_maintenance_id where x.files_id = f.id and pm." + column + " in (" + p + "))"
                + " or exists (select 1 from preventive_maintenance pm where pm.image_id = f.id and pm." + column
                + " in (" + p + "))";
    }

    private static String assetClause(Where where, List<Long> assetIds, boolean derived) {
        if (assetIds.isEmpty()) return "false";
        String p = where.param(assetIds);
        String clause = "exists (select 1 from t_asset_file_associations x where x.id_file = f.id and x.id_asset in (" + p + "))"
                + " or exists (select 1 from asset a where a.image_id = f.id and a.id in (" + p + "))";
        if (derived) clause += " or " + derivedClause("asset_id", p);
        return "(" + clause + ")";
    }

    private String locationClause(Where where, List<Long> locationIds, boolean derived, long companyId) {
        if (locationIds.isEmpty()) return "false";
        String p = where.param(locationIds);
        String clause = "exists (select 1 from t_location_file_associations x where x.id_file = f.id"
                + " and x.id_location in (" + p + "))"
                + " or exists (select 1 from location l where l.image_id = f.id and l.id in (" + p + "))";
        List<Long> assetIds = fileLibraryRepository.assetIds(null, locationIds, companyId);
        if (!assetIds.isEmpty()) clause += " or " + assetClause(where, assetIds, derived);
        if (derived) clause += " or " + derivedClause("location_id", p);
        return "(" + clause + ")";
    }

    /** Files linked to at least one entity of the given type (any relation). */
    static String anyOfTypeClause(FileEntityType type) {
        return switch (type) {
            case ASSET -> "(exists (select 1 from t_asset_file_associations x where x.id_file = f.id)"
                    + " or exists (select 1 from asset e where e.image_id = f.id))";
            case LOCATION -> "(exists (select 1 from t_location_file_associations x where x.id_file = f.id)"
                    + " or exists (select 1 from location e where e.image_id = f.id))";
            case PART -> "(exists (select 1 from t_part_file_associations x where x.id_file = f.id)"
                    + " or exists (select 1 from part e where e.image_id = f.id))";
            case WORK_ORDER -> "(exists (select 1 from work_order_files x where x.files_id = f.id)"
                    + " or exists (select 1 from work_order e where e.image_id = f.id or e.signature_id = f.id)"
                    + " or exists (select 1 from task t where t.id = f.task_id and t.work_order_id is not null)"
                    + " or exists (select 1 from comment_files x join comment c on c.id = x.comment_id"
                    + " where x.files_id = f.id and c.work_order_id is not null))";
            case REQUEST -> "(exists (select 1 from request_files x where x.files_id = f.id)"
                    + " or exists (select 1 from request e where e.image_id = f.id or e.audio_description_id = f.id))";
            case PREVENTIVE_MAINTENANCE -> "(exists (select 1 from preventive_maintenance_files x where x.files_id = f.id)"
                    + " or exists (select 1 from preventive_maintenance e where e.image_id = f.id)"
                    + " or exists (select 1 from task t where t.id = f.task_id and t.preventive_maintenance_id is not null))";
        };
    }

    private static String partClause(Where where, long id) {
        String p = where.param(id);
        return "(exists (select 1 from t_part_file_associations x where x.id_file = f.id and x.id_part = " + p + ")"
                + " or exists (select 1 from part e where e.id = " + p + " and e.image_id = f.id))";
    }

    private static String workOrderClause(Where where, long id) {
        String p = where.param(id);
        return "(exists (select 1 from work_order_files x where x.files_id = f.id and x.work_order_id = " + p + ")"
                + " or exists (select 1 from work_order e where e.id = " + p
                + " and (e.image_id = f.id or e.signature_id = f.id))"
                + " or exists (select 1 from task t where t.id = f.task_id and t.work_order_id = " + p + ")"
                + " or exists (select 1 from comment_files x join comment c on c.id = x.comment_id"
                + " where x.files_id = f.id and c.work_order_id = " + p + "))";
    }

    private static String requestClause(Where where, long id) {
        String p = where.param(id);
        return "(exists (select 1 from request_files x where x.files_id = f.id and x.request_id = " + p + ")"
                + " or exists (select 1 from request e where e.id = " + p
                + " and (e.image_id = f.id or e.audio_description_id = f.id)))";
    }

    private static String preventiveMaintenanceClause(Where where, long id) {
        String p = where.param(id);
        return "(exists (select 1 from preventive_maintenance_files x where x.files_id = f.id"
                + " and x.preventive_maintenance_id = " + p + ")"
                + " or exists (select 1 from preventive_maintenance e where e.id = " + p + " and e.image_id = f.id)"
                + " or exists (select 1 from task t where t.id = f.task_id and t.preventive_maintenance_id = " + p + "))";
    }

    // ---------------------------------------------------------------- results

    private List<FileLibraryItemDTO> toItems(List<Long> ids, User user) {
        if (ids.isEmpty()) return List.of();
        Map<Long, File> files = fileRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(File::getId, Function.identity()));
        Map<Long, List<FileAssociationDTO>> associations = buildAssociations(ids, user);
        Set<Long> userIds = files.values().stream().map(File::getCreatedBy).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> userNames = new HashMap<>();
        if (!userIds.isEmpty()) {
            userRepository.findAllById(userIds).stream()
                    .filter(u -> u.getCompany() != null && u.getCompany().getId().equals(user.getCompany().getId()))
                    .forEach(u -> userNames.put(u.getId(), fullName(u)));
        }
        List<FileLibraryItemDTO> result = new ArrayList<>();
        for (Long id : ids) {
            File file = files.get(id);
            if (file == null) continue;
            FileLibraryItemDTO item = fileMapper.toLibraryItemDto(file);
            item.setAssociations(associations.getOrDefault(id, List.of()));
            item.setCreatedByName(file.getCreatedBy() == null ? null : userNames.get(file.getCreatedBy()));
            result.add(item);
        }
        return result;
    }

    private static String fullName(User user) {
        String name = ((user.getFirstName() == null ? "" : user.getFirstName()) + " "
                + (user.getLastName() == null ? "" : user.getLastName())).trim();
        return name.isEmpty() ? user.getEmail() : name;
    }

    /** Links of the given files, grouped by file id. Entities are loaded once per type (no N+1). */
    Map<Long, List<FileAssociationDTO>> buildAssociations(Collection<Long> fileIds, User user) {
        List<AssociationRow> rows = fileLibraryRepository.findAssociations(fileIds, user.getCompany().getId());
        Map<FileEntityType, Set<Long>> idsByType = new EnumMap<>(FileEntityType.class);
        rows.forEach(row -> idsByType.computeIfAbsent(row.getEntityType(), t -> new HashSet<>()).add(row.getEntityId()));
        Map<FileEntityType, Map<Long, Object>> entities = new EnumMap<>(FileEntityType.class);
        idsByType.forEach((type, ids) -> entities.put(type, loadEntities(type, ids)));

        Map<Long, List<FileAssociationDTO>> result = new LinkedHashMap<>();
        for (AssociationRow row : rows) {
            Object entity = entities.getOrDefault(row.getEntityType(), Map.of()).get(row.getEntityId());
            if (entity == null) continue;
            result.computeIfAbsent(row.getFileId(), k -> new ArrayList<>())
                    .add(toAssociation(row, entity, user));
        }
        Comparator<FileAssociationDTO> order = Comparator
                .comparing((FileAssociationDTO a) -> a.getEntityType().ordinal())
                .thenComparing(a -> a.getRelation().ordinal())
                .thenComparing(FileAssociationDTO::getEntityId);
        result.values().forEach(list -> list.sort(order));
        return result;
    }

    private FileAssociationDTO toAssociation(AssociationRow row, Object entity, User user) {
        FileAssociationDTO.FileAssociationDTOBuilder dto = FileAssociationDTO.builder()
                .entityType(row.getEntityType())
                .entityId(row.getEntityId())
                .relation(row.getRelation());
        if (!canView(entity, user)) return dto.visible(false).build();
        dto.visible(true);
        if (entity instanceof Asset asset) {
            dto.label(asset.getName()).customId(asset.getCustomId());
        } else if (entity instanceof Location location) {
            dto.label(location.getName()).customId(location.getCustomId());
        } else if (entity instanceof Part part) {
            dto.label(part.getName());
        } else if (entity instanceof WorkOrder workOrder) {
            dto.label(workOrder.getTitle()).customId(workOrder.getCustomId())
                    .assetName(visibleAssetName(workOrder.getAsset(), user));
        } else if (entity instanceof Request request) {
            dto.label(request.getTitle()).customId(request.getCustomId())
                    .assetName(visibleAssetName(request.getAsset(), user));
        } else if (entity instanceof PreventiveMaintenance pm) {
            String name = pm.getName() == null || pm.getName().isBlank() ? pm.getTitle() : pm.getName();
            dto.label(name).customId(pm.getCustomId()).assetName(visibleAssetName(pm.getAsset(), user));
        }
        return dto.build();
    }

    private static String visibleAssetName(Asset asset, User user) {
        return asset != null && asset.canBeViewedBy(user) ? asset.getName() : null;
    }

    private Map<Long, Object> loadEntities(FileEntityType type, Set<Long> ids) {
        List<?> list = switch (type) {
            case ASSET -> assetRepository.findAllById(ids);
            case LOCATION -> locationRepository.findAllById(ids);
            case PART -> partRepository.findAllById(ids);
            case WORK_ORDER -> workOrderRepository.findAllById(ids);
            case REQUEST -> requestRepository.findAllById(ids);
            case PREVENTIVE_MAINTENANCE -> preventiveMaintenanceRepository.findAllById(ids);
        };
        Map<Long, Object> result = new HashMap<>();
        list.forEach(entity -> result.put(((CompanyAudit) entity).getId(), entity));
        return result;
    }

    // ------------------------------------------------------------ associations

    @Transactional(readOnly = true)
    public List<FileAssociationDTO> getAssociations(long fileId, User user) {
        File file = loadFileForView(fileId, user);
        return buildAssociations(List.of(file.getId()), user).getOrDefault(file.getId(), List.of());
    }

    @Transactional
    public List<FileAssociationDTO> addAssociation(long fileId, FileAssociationRequestDTO request, User user) {
        File file = loadFileForEdit(fileId, user);
        loadEntityForLink(request.getEntityType(), request.getEntityId(), user);
        fileLibraryRepository.addLink(request.getEntityType(), request.getEntityId(), file.getId());
        return buildAssociations(List.of(file.getId()), user).getOrDefault(file.getId(), List.of());
    }

    @Transactional
    public List<FileAssociationDTO> removeAssociation(long fileId, FileEntityType type, long entityId, User user) {
        File file = loadFileForEdit(fileId, user);
        loadEntityForLink(type, entityId, user);
        if (fileLibraryRepository.removeLink(type, entityId, file.getId()) == 0) {
            throw new CustomException("Association not found", HttpStatus.NOT_FOUND);
        }
        return buildAssociations(List.of(file.getId()), user).getOrDefault(file.getId(), List.of());
    }

    /**
     * Validates the links requested at upload time, before anything is written to the storage
     * (study §23 step 1). Returns the de-duplicated list.
     */
    @Transactional(readOnly = true)
    public List<FileAssociationRequestDTO> validateLinks(Collection<FileAssociationRequestDTO> links, User user) {
        Map<String, FileAssociationRequestDTO> unique = new LinkedHashMap<>();
        for (FileAssociationRequestDTO link : links) {
            if (link.getEntityType() == null || link.getEntityId() == null) {
                throw new CustomException("Invalid association", HttpStatus.BAD_REQUEST);
            }
            unique.putIfAbsent(link.getEntityType() + ":" + link.getEntityId(), link);
        }
        unique.values().forEach(link -> loadEntityForLink(link.getEntityType(), link.getEntityId(), user));
        return new ArrayList<>(unique.values());
    }

    /** Writes links already validated with {@link #validateLinks}. The file must be flushed. */
    public void linkValidated(File file, Collection<FileAssociationRequestDTO> links) {
        links.forEach(link -> fileLibraryRepository.addLink(link.getEntityType(), link.getEntityId(), file.getId()));
    }

    private File loadFileForView(long fileId, User user) {
        File file = fileRepository.findById(fileId)
                .orElseThrow(() -> new CustomException("File not found", HttpStatus.NOT_FOUND));
        if (!file.canBeViewedBy(user)) throw new CustomException("Access denied", HttpStatus.FORBIDDEN);
        return file;
    }

    private File loadFileForEdit(long fileId, User user) {
        File file = loadFileForView(fileId, user);
        if (!file.canBeEditedBy(user)) throw new CustomException("Forbidden", HttpStatus.FORBIDDEN);
        return file;
    }

    /** Loads the entity (tenant check through @PostLoad) and requires edit rights on it (rule D9). */
    private Object loadEntityForLink(FileEntityType type, long entityId, User user) {
        Object entity = loadEntity(type, entityId);
        if (!canEdit(entity, user)) throw new CustomException("Forbidden", HttpStatus.FORBIDDEN);
        return entity;
    }

    private Object loadEntity(FileEntityType type, long id) {
        Optional<?> entity = switch (type) {
            case ASSET -> assetRepository.findById(id);
            case LOCATION -> locationRepository.findById(id);
            case PART -> partRepository.findById(id);
            case WORK_ORDER -> workOrderRepository.findById(id);
            case REQUEST -> requestRepository.findById(id);
            case PREVENTIVE_MAINTENANCE -> preventiveMaintenanceRepository.findById(id);
        };
        return entity.orElseThrow(() -> new CustomException(type + " not found", HttpStatus.NOT_FOUND));
    }

    static boolean canView(Object entity, User user) {
        if (entity instanceof Asset e) return e.canBeViewedBy(user);
        if (entity instanceof Location e) return e.canBeViewedBy(user);
        if (entity instanceof Part e) return e.canBeViewedBy(user);
        if (entity instanceof WorkOrder e) return e.canBeViewedBy(user);
        if (entity instanceof Request e) return e.canBeViewedBy(user);
        if (entity instanceof PreventiveMaintenance e) return e.canBeViewedBy(user);
        return false;
    }

    static boolean canEdit(Object entity, User user) {
        if (entity instanceof Asset e) return e.canBeEditedBy(user);
        if (entity instanceof Location e) return e.canBeEditedBy(user);
        if (entity instanceof Part e) return e.canBeEditedBy(user);
        if (entity instanceof WorkOrder e) return e.canBeEditedBy(user);
        if (entity instanceof Request e) return e.canBeEditedBy(user);
        if (entity instanceof PreventiveMaintenance e) return e.canBeEditedBy(user);
        return false;
    }
}
