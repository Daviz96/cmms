package com.grash.repository;

import com.grash.dto.filelibrary.FileAssociationRelation;
import com.grash.model.enums.FileEntityType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.stereotype.Repository;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Native SQL used by the document center. Native projections do not run {@code CompanyAudit.@PostLoad},
 * therefore <b>every query carries an explicit {@code company_id} predicate</b> (defence in depth, see
 * the feasibility study §10 S2). Identifiers coming from clients are only used as bind parameters and
 * are verified by the service (entity loaded through its repository) before being used here.
 *
 * <p>Join tables (actual names in the schema):
 * {@code t_asset_file_associations(id_asset,id_file)}, {@code t_location_file_associations},
 * {@code t_part_file_associations}, {@code work_order_files(work_order_id,files_id)},
 * {@code request_files(request_id,files_id)},
 * {@code preventive_maintenance_files(preventive_maintenance_id,files_id)}. The legacy
 * {@code t_work_order_file_associations}/{@code t_request_file_associations} tables are not written by
 * the application anymore; they are only considered when deciding whether a file is referenced.
 */
@Repository
public class FileLibraryRepository {

    @PersistenceContext
    private EntityManager entityManager;

    /** Any reference to a file, across all 25 foreign keys (audit tables excluded). */
    public static final String HAS_ANY_REFERENCE = "("
            + "exists (select 1 from t_asset_file_associations x where x.id_file = f.id)"
            + " or exists (select 1 from t_location_file_associations x where x.id_file = f.id)"
            + " or exists (select 1 from t_part_file_associations x where x.id_file = f.id)"
            + " or exists (select 1 from t_request_file_associations x where x.id_file = f.id)"
            + " or exists (select 1 from t_work_order_file_associations x where x.id_file = f.id)"
            + " or exists (select 1 from work_order_files x where x.files_id = f.id)"
            + " or exists (select 1 from request_files x where x.files_id = f.id)"
            + " or exists (select 1 from preventive_maintenance_files x where x.files_id = f.id)"
            + " or exists (select 1 from comment_files x where x.files_id = f.id)"
            + " or exists (select 1 from work_order_meter_trigger_files x where x.files_id = f.id)"
            + " or f.task_id is not null"
            + " or exists (select 1 from asset x where x.image_id = f.id)"
            + " or exists (select 1 from location x where x.image_id = f.id)"
            + " or exists (select 1 from part x where x.image_id = f.id)"
            + " or exists (select 1 from work_order x where x.image_id = f.id or x.signature_id = f.id)"
            + " or exists (select 1 from request x where x.image_id = f.id or x.audio_description_id = f.id)"
            + " or exists (select 1 from preventive_maintenance x where x.image_id = f.id)"
            + " or exists (select 1 from meter x where x.image_id = f.id)"
            + " or exists (select 1 from floor_plan x where x.image_id = f.id)"
            + " or exists (select 1 from work_order_meter_trigger x where x.image_id = f.id)"
            + " or exists (select 1 from own_user x where x.image_id = f.id)"
            + " or exists (select 1 from company x where x.logo_id = f.id)"
            + ")";

    /**
     * Rule D3/D3-bis of the study: visible files plus hidden files linked to a request or a work order
     * (attachments of the request portal stay hidden=true even after approval), never profile pictures
     * nor company logos.
     */
    public static final String LIBRARY_VISIBILITY = "("
            + "(f.hidden = false"
            + " or exists (select 1 from request_files x where x.files_id = f.id)"
            + " or exists (select 1 from work_order_files x where x.files_id = f.id)"
            + " or exists (select 1 from request x where x.image_id = f.id)"
            + " or exists (select 1 from work_order x where x.image_id = f.id))"
            + " and not exists (select 1 from own_user x where x.image_id = f.id)"
            + " and not exists (select 1 from company x where x.logo_id = f.id)"
            + ")";

    /** Builder of a WHERE clause with its bind parameters. */
    public static class Where {
        private final StringBuilder sql = new StringBuilder("f.company_id = :companyId");
        private final Map<String, Object> params = new HashMap<>();
        private int counter = 0;

        public Where(long companyId) {
            params.put("companyId", companyId);
        }

        public Where and(String clause) {
            sql.append(" and ").append(clause);
            return this;
        }

        /** Registers a bind parameter and returns its name (":p0"...). */
        public String param(Object value) {
            String name = "p" + counter++;
            params.put(name, value);
            return ":" + name;
        }

        public String sql() {
            return sql.toString();
        }

        public Map<String, Object> params() {
            return params;
        }
    }

    public List<Long> searchIds(Where where, String orderBy, int offset, int limit) {
        Query query = entityManager.createNativeQuery(
                "select f.id from file f where " + where.sql() + " order by " + orderBy);
        where.params().forEach(query::setParameter);
        query.setFirstResult(offset);
        query.setMaxResults(limit);
        List<?> rows = query.getResultList();
        return rows.stream().map(row -> ((Number) row).longValue()).collect(Collectors.toList());
    }

    public long count(Where where) {
        Query query = entityManager.createNativeQuery("select count(*) from file f where " + where.sql());
        where.params().forEach(query::setParameter);
        return ((Number) query.getSingleResult()).longValue();
    }

    /** The asset and all its descendants (same company). */
    public List<Long> assetSubtree(long assetId, long companyId) {
        return longs("with recursive sub(id) as ("
                        + " select a.id from asset a where a.id = :root and a.company_id = :companyId"
                        + " union select a.id from asset a join sub s on a.parent_asset_id = s.id"
                        + " where a.company_id = :companyId) select id from sub",
                Map.of("root", assetId, "companyId", companyId));
    }

    /** The location and all its descendants (same company). */
    public List<Long> locationSubtree(long locationId, long companyId) {
        return longs("with recursive sub(id) as ("
                        + " select l.id from location l where l.id = :root and l.company_id = :companyId"
                        + " union select l.id from location l join sub s on l.parent_location_id = s.id"
                        + " where l.company_id = :companyId) select id from sub",
                Map.of("root", locationId, "companyId", companyId));
    }

    /** Assets of the company, optionally restricted to a category and/or a set of locations. */
    public List<Long> assetIds(Long categoryId, Collection<Long> locationIds, long companyId) {
        StringBuilder sql = new StringBuilder("select a.id from asset a where a.company_id = :companyId");
        Map<String, Object> params = new HashMap<>();
        params.put("companyId", companyId);
        if (categoryId != null) {
            sql.append(" and a.category_id = :categoryId");
            params.put("categoryId", categoryId);
        }
        if (locationIds != null) {
            if (locationIds.isEmpty()) return List.of();
            sql.append(" and a.location_id in (:locationIds)");
            params.put("locationIds", locationIds);
        }
        return longs(sql.toString(), params);
    }

    @Getter
    @AllArgsConstructor
    public static class AssociationRow {
        private final long fileId;
        private final FileEntityType entityType;
        private final long entityId;
        private final FileAssociationRelation relation;
    }

    /** Every link of the given files, de-duplicated, restricted to entities of the company. */
    public List<AssociationRow> findAssociations(Collection<Long> fileIds, long companyId) {
        if (fileIds.isEmpty()) return List.of();
        String sql = String.join(" union ",
                "select x.id_file, 'ASSET', x.id_asset, 'FILE' from t_asset_file_associations x"
                        + " join asset e on e.id = x.id_asset where x.id_file in (:ids) and e.company_id = :companyId",
                "select e.image_id, 'ASSET', e.id, 'IMAGE' from asset e where e.image_id in (:ids) and e.company_id = :companyId",
                "select x.id_file, 'LOCATION', x.id_location, 'FILE' from t_location_file_associations x"
                        + " join location e on e.id = x.id_location where x.id_file in (:ids) and e.company_id = :companyId",
                "select e.image_id, 'LOCATION', e.id, 'IMAGE' from location e where e.image_id in (:ids) and e.company_id = :companyId",
                "select x.id_file, 'PART', x.id_part, 'FILE' from t_part_file_associations x"
                        + " join part e on e.id = x.id_part where x.id_file in (:ids) and e.company_id = :companyId",
                "select e.image_id, 'PART', e.id, 'IMAGE' from part e where e.image_id in (:ids) and e.company_id = :companyId",
                "select x.files_id, 'WORK_ORDER', x.work_order_id, 'FILE' from work_order_files x"
                        + " join work_order e on e.id = x.work_order_id where x.files_id in (:ids) and e.company_id = :companyId",
                "select e.image_id, 'WORK_ORDER', e.id, 'IMAGE' from work_order e where e.image_id in (:ids) and e.company_id = :companyId",
                "select e.signature_id, 'WORK_ORDER', e.id, 'SIGNATURE' from work_order e where e.signature_id in (:ids) and e.company_id = :companyId",
                "select f.id, 'WORK_ORDER', t.work_order_id, 'TASK' from file f join task t on t.id = f.task_id"
                        + " where f.id in (:ids) and t.work_order_id is not null and t.company_id = :companyId",
                "select x.files_id, 'WORK_ORDER', c.work_order_id, 'COMMENT' from comment_files x"
                        + " join comment c on c.id = x.comment_id where x.files_id in (:ids)"
                        + " and c.work_order_id is not null and c.company_id = :companyId",
                "select x.files_id, 'REQUEST', x.request_id, 'FILE' from request_files x"
                        + " join request e on e.id = x.request_id where x.files_id in (:ids) and e.company_id = :companyId",
                "select e.image_id, 'REQUEST', e.id, 'IMAGE' from request e where e.image_id in (:ids) and e.company_id = :companyId",
                "select e.audio_description_id, 'REQUEST', e.id, 'AUDIO' from request e"
                        + " where e.audio_description_id in (:ids) and e.company_id = :companyId",
                "select x.files_id, 'PREVENTIVE_MAINTENANCE', x.preventive_maintenance_id, 'FILE' from preventive_maintenance_files x"
                        + " join preventive_maintenance e on e.id = x.preventive_maintenance_id"
                        + " where x.files_id in (:ids) and e.company_id = :companyId",
                "select e.image_id, 'PREVENTIVE_MAINTENANCE', e.id, 'IMAGE' from preventive_maintenance e"
                        + " where e.image_id in (:ids) and e.company_id = :companyId",
                "select f.id, 'PREVENTIVE_MAINTENANCE', t.preventive_maintenance_id, 'TASK' from file f join task t on t.id = f.task_id"
                        + " where f.id in (:ids) and t.preventive_maintenance_id is not null and t.company_id = :companyId");
        Query query = entityManager.createNativeQuery(sql);
        query.setParameter("ids", fileIds);
        query.setParameter("companyId", companyId);
        List<?> rows = query.getResultList();
        List<AssociationRow> result = new ArrayList<>();
        for (Object row : rows) {
            Object[] cols = (Object[]) row;
            result.add(new AssociationRow(((Number) cols[0]).longValue(),
                    FileEntityType.valueOf(cols[1].toString()),
                    ((Number) cols[2]).longValue(),
                    FileAssociationRelation.valueOf(cols[3].toString())));
        }
        return result;
    }

    /** Link table and columns of the {@link FileAssociationRelation#FILE} relation of each entity type. */
    private static String[] linkTable(FileEntityType type) {
        return switch (type) {
            case ASSET -> new String[]{"t_asset_file_associations", "id_asset", "id_file"};
            case LOCATION -> new String[]{"t_location_file_associations", "id_location", "id_file"};
            case PART -> new String[]{"t_part_file_associations", "id_part", "id_file"};
            case WORK_ORDER -> new String[]{"work_order_files", "work_order_id", "files_id"};
            case REQUEST -> new String[]{"request_files", "request_id", "files_id"};
            case PREVENTIVE_MAINTENANCE -> new String[]{"preventive_maintenance_files", "preventive_maintenance_id", "files_id"};
        };
    }

    /**
     * Inserts one attachment-list row, unless it already exists (the link tables have no unique
     * constraint). Must only be called with an entity and a file already loaded and authorized by the
     * service. Returns true when a row was inserted.
     */
    public boolean addLink(FileEntityType type, long entityId, long fileId) {
        String[] t = linkTable(type);
        Query query = entityManager.createNativeQuery("insert into " + t[0] + " (" + t[1] + ", " + t[2] + ")"
                + " select :entityId, :fileId where not exists (select 1 from " + t[0]
                + " where " + t[1] + " = :entityId and " + t[2] + " = :fileId)");
        query.setParameter("entityId", entityId);
        query.setParameter("fileId", fileId);
        return query.executeUpdate() > 0;
    }

    /** Removes the attachment-list link(s) between an entity and a file (duplicates included). */
    public int removeLink(FileEntityType type, long entityId, long fileId) {
        String[] t = linkTable(type);
        Query query = entityManager.createNativeQuery("delete from " + t[0]
                + " where " + t[1] + " = :entityId and " + t[2] + " = :fileId");
        query.setParameter("entityId", entityId);
        query.setParameter("fileId", fileId);
        return query.executeUpdate();
    }

    private List<Long> longs(String sql, Map<String, Object> params) {
        Query query = entityManager.createNativeQuery(sql);
        params.forEach(query::setParameter);
        List<?> rows = query.getResultList();
        return rows.stream().map(row -> ((Number) row).longValue()).collect(Collectors.toList());
    }
}
