package com.grash.integration;

import com.grash.dto.filelibrary.*;
import com.grash.exception.CustomException;
import com.grash.model.*;
import com.grash.model.enums.*;
import com.grash.repository.*;
import com.grash.factory.StorageServiceFactory;
import com.grash.dto.CategoryPatchDTO;
import com.grash.dto.documentcategory.DocumentCategoryUsageDTO;
import com.grash.service.DocumentCategoryService;
import com.grash.service.FileLibraryService;
import com.grash.service.StorageService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

import static com.grash.utils.Helper.setCurrentUser;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Document center: native SQL of {@code FileLibraryRepository} on a real PostgreSQL (Liquibase schema),
 * visibility rules (D3/D3-bis), derived links (§26.4), orphans (§26.7) and link management.
 */
@Transactional
class FileLibraryIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private FileLibraryService fileLibraryService;
    @Autowired
    private DocumentCategoryService documentCategoryService;
    @Autowired
    private FileRepository fileRepository;
    @Autowired
    private AssetRepository assetRepository;
    @Autowired
    private LocationRepository locationRepository;
    @Autowired
    private WorkOrderRepository workOrderRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CompanyRepository companyRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private CompanySettingsRepository companySettingsRepository;
    @Autowired
    private SubscriptionRepository subscriptionRepository;
    @Autowired
    private SubscriptionPlanRepository subscriptionPlanRepository;
    @Autowired
    private CurrencyRepository currencyRepository;
    @Autowired
    private GeneralPreferencesRepository generalPreferencesRepository;
    @Autowired
    private EntityManager em;
    @MockitoBean
    private StorageServiceFactory storageServiceFactory;

    private Company company;
    private User admin;
    private Role technicianRole;

    private static final Set<PermissionEntity> ALL = new HashSet<>(Arrays.asList(PermissionEntity.FILES,
            PermissionEntity.ASSETS, PermissionEntity.LOCATIONS, PermissionEntity.WORK_ORDERS,
            PermissionEntity.REQUESTS, PermissionEntity.PARTS_AND_MULTIPARTS,
            PermissionEntity.PREVENTIVE_MAINTENANCES));

    @BeforeEach
    void setUp() {
        StorageService storage = org.mockito.Mockito.mock(StorageService.class);
        org.mockito.Mockito.when(storage.generateSignedUrl(org.mockito.ArgumentMatchers.any(File.class),
                org.mockito.ArgumentMatchers.anyLong())).thenReturn("http://storage/view");
        org.mockito.Mockito.when(storage.generateDownloadUrl(org.mockito.ArgumentMatchers.any(File.class),
                org.mockito.ArgumentMatchers.anyLong())).thenReturn("http://storage/download");
        org.mockito.Mockito.when(storageServiceFactory.getStorageService()).thenReturn(storage);
        SubscriptionPlan plan = subscriptionPlanRepository.save(SubscriptionPlan.builder().name("Plan")
                .monthlyCostPerUser(1.0).yearlyCostPerUser(10.0).features(new HashSet<>()).build());
        Subscription subscription = subscriptionRepository.save(Subscription.builder().usersCount(5)
                .subscriptionPlan(plan).build());
        CompanySettings settings = companySettingsRepository.save(new CompanySettings());
        company = new Company("DocCompany", 10, subscription);
        company.setCompanySettings(settings);
        company = companyRepository.save(company);
        settings.setCompany(company);
        companySettingsRepository.save(settings);
        GeneralPreferences gp = settings.getGeneralPreferences();
        gp.setCurrency(currencyRepository.findFirstBy().get());
        gp.setDateFormat(DateFormat.DDMMYY);
        gp.setTimeZone("Europe/Warsaw");
        generalPreferencesRepository.save(gp);

        Role adminRole = roleRepository.save(Role.builder().name("Admin").roleType(RoleType.ROLE_CLIENT)
                .code(RoleCode.ADMIN).companySettings(settings)
                .createPermissions(new HashSet<>(ALL)).viewPermissions(new HashSet<>(ALL))
                .viewOtherPermissions(new HashSet<>(ALL)).editOtherPermissions(new HashSet<>(ALL))
                .deleteOtherPermissions(new HashSet<>(ALL)).build());
        technicianRole = roleRepository.save(Role.builder().name("Tech").roleType(RoleType.ROLE_CLIENT)
                .code(RoleCode.TECHNICIAN).companySettings(settings)
                .createPermissions(new HashSet<>(Set.of(PermissionEntity.FILES)))
                .viewPermissions(new HashSet<>(ALL))
                .viewOtherPermissions(new HashSet<>(Set.of(PermissionEntity.FILES, PermissionEntity.LOCATIONS)))
                .editOtherPermissions(new HashSet<>()).deleteOtherPermissions(new HashSet<>()).build());
        admin = createUser("admin@doc.test", adminRole);
        setCurrentUser(admin);
    }

    private User createUser(String email, Role role) {
        User u = new User();
        u.setFirstName("Jan");
        u.setLastName("Kowalski");
        u.setEmail(email);
        u.setUsername(email);
        u.setPassword("encoded");
        u.setRole(role);
        u.setCompany(company);
        u.setEnabled(true);
        u.setSuperAccountRelations(new ArrayList<>());
        u.setUserSettings(new UserSettings());
        return userRepository.save(u);
    }

    private File file(String name, String ext, FileType type, boolean hidden) {
        File file = new File(name, "company_" + company.getId() + "/" + UUID.randomUUID() + "_x." + ext, type, null, hidden);
        file.setCompany(company);
        return fileRepository.saveAndFlush(file);
    }

    /** created_by is not updatable through JPA (auditing): set it natively. */
    private void setCreatedBy(File file, User user) {
        em.createNativeQuery("update file set created_by = :u where id = :id")
                .setParameter("u", user.getId()).setParameter("id", file.getId()).executeUpdate();
        em.clear();
    }

    private Asset asset(String name, Asset parent, Location location) {
        Asset asset = new Asset();
        asset.setName(name);
        asset.setCompany(company);
        asset.setStatus(AssetStatus.OPERATIONAL);
        asset.setParentAsset(parent);
        asset.setLocation(location);
        asset.setFiles(new ArrayList<>());
        asset.setCustomers(new ArrayList<>());
        asset.setTeams(new ArrayList<>());
        asset.setParts(new ArrayList<>());
        asset.setCustomFieldValues(new ArrayList<>());
        return assetRepository.saveAndFlush(asset);
    }

    private Location location(String name, Location parent) {
        Location location = new Location();
        location.setName(name);
        location.setCompany(company);
        location.setParentLocation(parent);
        return locationRepository.saveAndFlush(location);
    }

    private WorkOrder workOrder(String title, Asset asset, Location location) {
        WorkOrder wo = new WorkOrder();
        wo.setTitle(title);
        wo.setStatus(Status.OPEN);
        wo.setPriority(Priority.NONE);
        wo.setEstimatedDuration(1.0);
        wo.setCompany(company);
        wo.setAsset(asset);
        wo.setLocation(location);
        wo.setAssignedTo(new ArrayList<>());
        wo.setCustomers(new ArrayList<>());
        wo.setFiles(new ArrayList<>());
        wo.setCustomFieldValues(new ArrayList<>());
        return workOrderRepository.saveAndFlush(wo);
    }

    private void link(FileEntityType type, long entityId, File file) {
        FileAssociationRequestDTO dto = new FileAssociationRequestDTO();
        dto.setEntityType(type);
        dto.setEntityId(entityId);
        fileLibraryService.addAssociation(file.getId(), dto, admin);
    }

    private Set<Long> ids(FileLibrarySearchDTO criteria, User user) {
        criteria.setPageSize(100);
        return fileLibraryService.search(criteria, user).getContent().stream()
                .map(FileLibraryItemDTO::getId).collect(Collectors.toSet());
    }

    private FileLibrarySearchDTO criteria(FileLibraryView view) {
        FileLibrarySearchDTO criteria = new FileLibrarySearchDTO();
        criteria.setView(view);
        return criteria;
    }

    @Test
    void views_separateDocumentsAndPhotos_evenWhenTypeIsWrong() {
        File pdf = file("manual.pdf", "pdf", FileType.OTHER, false);
        File jpgAsOther = file("photo.jpg", "jpg", FileType.OTHER, false);
        File png = file("photo.png", "png", FileType.IMAGE, false);

        assertEquals(Set.of(pdf.getId()), ids(criteria(FileLibraryView.DOCUMENTS), admin));
        assertEquals(Set.of(jpgAsOther.getId(), png.getId()), ids(criteria(FileLibraryView.PHOTOS), admin));
        assertEquals(3, ids(criteria(FileLibraryView.ALL), admin).size());
    }

    @Test
    void hiddenRule_portalAttachmentsLinkedToWorkOrderVisible_avatarsAndUnlinkedHiddenExcluded() {
        File portal = file("zgloszenie.pdf", "pdf", FileType.OTHER, true);
        File unlinkedHidden = file("lost.pdf", "pdf", FileType.OTHER, true);
        File avatar = file("me.jpg", "jpg", FileType.IMAGE, false);
        admin.setImage(avatar);
        userRepository.saveAndFlush(admin);
        WorkOrder wo = workOrder("Wymiana łożyska", null, null);
        link(FileEntityType.WORK_ORDER, wo.getId(), portal);

        Set<Long> all = ids(criteria(FileLibraryView.ALL), admin);
        assertTrue(all.contains(portal.getId()));
        assertFalse(all.contains(unlinkedHidden.getId()));
        assertFalse(all.contains(avatar.getId()));
    }

    @Test
    void assetFilter_includesDirectChildrenAndDerivedWorkOrderFiles() {
        Location hall = location("NO Hala Wiertarki Prod", null);
        Asset line = asset("Linia 1", null, hall);
        Asset drill = asset("GOMA Wiertarka", line, hall);
        File direct = file("dtr.pdf", "pdf", FileType.OTHER, false);
        File child = file("schemat.pdf", "pdf", FileType.OTHER, false);
        File fromWo = file("raport.pdf", "pdf", FileType.OTHER, false);
        File other = file("inne.pdf", "pdf", FileType.OTHER, false);
        link(FileEntityType.ASSET, line.getId(), direct);
        link(FileEntityType.ASSET, drill.getId(), child);
        WorkOrder wo = workOrder("Awaria", drill, null);
        link(FileEntityType.WORK_ORDER, wo.getId(), fromWo);

        FileLibrarySearchDTO byLine = criteria(FileLibraryView.ALL);
        byLine.setEntityType(FileEntityType.ASSET);
        byLine.setEntityId(line.getId());
        assertEquals(Set.of(direct.getId(), child.getId(), fromWo.getId()), ids(byLine, admin));

        byLine.setIncludeDerived(false);
        assertEquals(Set.of(direct.getId(), child.getId()), ids(byLine, admin));

        byLine.setIncludeChildren(false);
        assertEquals(Set.of(direct.getId()), ids(byLine, admin));

        FileLibrarySearchDTO byLocation = criteria(FileLibraryView.ALL);
        byLocation.setLocationId(hall.getId());
        assertEquals(Set.of(direct.getId(), child.getId(), fromWo.getId()), ids(byLocation, admin));
        assertFalse(ids(byLocation, admin).contains(other.getId()));
    }

    @Test
    void entityTypeOnly_returnsEveryDocumentLinkedToThatType() {
        File woFile = file("rapport.pdf", "pdf", FileType.OTHER, false);
        File assetFile = file("dtr.pdf", "pdf", FileType.OTHER, false);
        link(FileEntityType.WORK_ORDER, workOrder("WO A", null, null).getId(), woFile);
        link(FileEntityType.ASSET, asset("Wózek Jungheinrich", null, null).getId(), assetFile);

        FileLibrarySearchDTO anyWorkOrder = criteria(FileLibraryView.ALL);
        anyWorkOrder.setEntityType(FileEntityType.WORK_ORDER);
        assertEquals(Set.of(woFile.getId()), ids(anyWorkOrder, admin));
        anyWorkOrder.setEntityType(FileEntityType.ASSET);
        assertEquals(Set.of(assetFile.getId()), ids(anyWorkOrder, admin));
    }

    @Test
    void locationFilter_includesSubLocationsAndWorkOrdersOnTheLocation() {
        Location site = location("Witosa", null);
        Location hall = location("Witosa Hala Prod", site);
        File siteFile = file("plan.pdf", "pdf", FileType.OTHER, false);
        File woFile = file("protokol.pdf", "pdf", FileType.OTHER, false);
        link(FileEntityType.LOCATION, site.getId(), siteFile);
        WorkOrder wo = workOrder("Oświetlenie", null, hall);
        link(FileEntityType.WORK_ORDER, wo.getId(), woFile);

        FileLibrarySearchDTO bySite = criteria(FileLibraryView.ALL);
        bySite.setEntityType(FileEntityType.LOCATION);
        bySite.setEntityId(site.getId());
        assertEquals(Set.of(siteFile.getId(), woFile.getId()), ids(bySite, admin));
    }

    @Test
    void textSearch_isAccentInsensitiveOnTitleNameAndDescription_andFormatsFilter() {
        File titled = file("scan001.pdf", "pdf", FileType.OTHER, false);
        titled.setTitle("Instrukcja łożyska HOMAG");
        fileRepository.saveAndFlush(titled);
        File described = file("abc.xlsx", "xlsx", FileType.OTHER, false);
        described.setDescription("Harmonogram przeglądów 100%");
        fileRepository.saveAndFlush(described);
        File program = file("panel.mpr", "mpr", FileType.OTHER, false);

        FileLibrarySearchDTO byText = criteria(FileLibraryView.ALL);
        byText.setQuery("LOZYSKA");
        assertEquals(Set.of(titled.getId()), ids(byText, admin));
        byText.setQuery("przegladow 100%");
        assertEquals(Set.of(described.getId()), ids(byText, admin));
        byText.setQuery("_");
        assertTrue(ids(byText, admin).isEmpty(), "LIKE wildcards must be escaped");

        FileLibrarySearchDTO byFormat = criteria(FileLibraryView.ALL);
        byFormat.setFormats(List.of(FileFormat.CNC));
        assertEquals(Set.of(program.getId()), ids(byFormat, admin));
        byFormat.setFormats(List.of(FileFormat.PDF, FileFormat.EXCEL));
        assertEquals(Set.of(titled.getId(), described.getId()), ids(byFormat, admin));
    }

    @Test
    void ownFilesOnly_withoutViewOtherFiles() {
        Role ownOnly = roleRepository.save(Role.builder().name("Own").roleType(RoleType.ROLE_CLIENT)
                .code(RoleCode.LIMITED_TECHNICIAN).companySettings(company.getCompanySettings())
                .createPermissions(new HashSet<>()).viewPermissions(new HashSet<>(Set.of(PermissionEntity.FILES)))
                .viewOtherPermissions(new HashSet<>()).editOtherPermissions(new HashSet<>())
                .deleteOtherPermissions(new HashSet<>()).build());
        User limited = createUser("own@doc.test", ownOnly);
        File adminFile = file("a.pdf", "pdf", FileType.OTHER, false);
        File own = file("b.pdf", "pdf", FileType.OTHER, false);
        setCreatedBy(own, limited);

        assertEquals(Set.of(own.getId()), ids(criteria(FileLibraryView.ALL), limited));
        assertTrue(ids(criteria(FileLibraryView.ALL), admin).contains(adminFile.getId()));
    }

    @Test
    void orphans_onlyForAdmins_onlyHiddenUnreferencedOlderThan24h() {
        File oldOrphan = file("portal.jpg", "jpg", FileType.IMAGE, true);
        File freshOrphan = file("portal2.jpg", "jpg", FileType.IMAGE, true);
        File linkedHidden = file("portal3.jpg", "jpg", FileType.IMAGE, true);
        link(FileEntityType.WORK_ORDER, workOrder("WO", null, null).getId(), linkedHidden);
        em.createNativeQuery("update file set created_at = now() - interval '2 days' where id in (:ids)")
                .setParameter("ids", List.of(oldOrphan.getId(), linkedHidden.getId())).executeUpdate();

        FileLibrarySearchDTO orphans = criteria(FileLibraryView.ALL);
        orphans.setOrphansOnly(true);
        assertEquals(Set.of(oldOrphan.getId()), ids(orphans, admin));
        assertFalse(ids(orphans, admin).contains(freshOrphan.getId()));

        User technician = createUser("tech@doc.test", technicianRole);
        CustomException ex = assertThrows(CustomException.class, () -> ids(orphans, technician));
        assertEquals(HttpStatus.FORBIDDEN, ex.getHttpStatus());
    }

    @Test
    void associations_areListedWithLabels_deduplicated_andRemovable() {
        Asset press = asset("Pressa 01", null, null);
        File doc = file("dtr.pdf", "pdf", FileType.OTHER, false);
        setCreatedBy(doc, admin);
        link(FileEntityType.ASSET, press.getId(), doc);
        link(FileEntityType.ASSET, press.getId(), doc); // idempotent
        WorkOrder wo = workOrder("Przegląd", press, null);
        link(FileEntityType.WORK_ORDER, wo.getId(), doc);

        List<FileAssociationDTO> associations = fileLibraryService.getAssociations(doc.getId(), admin);
        assertEquals(2, associations.size());
        FileAssociationDTO assetLink = associations.get(0);
        assertEquals(FileEntityType.ASSET, assetLink.getEntityType());
        assertEquals("Pressa 01", assetLink.getLabel());
        FileAssociationDTO woLink = associations.get(1);
        assertEquals(FileEntityType.WORK_ORDER, woLink.getEntityType());
        assertEquals("Pressa 01", woLink.getAssetName());

        Page<FileLibraryItemDTO> page = fileLibraryService.search(criteria(FileLibraryView.ALL), admin);
        FileLibraryItemDTO row = page.getContent().stream().filter(i -> i.getId().equals(doc.getId())).findFirst().orElseThrow();
        assertEquals(2, row.getAssociations().size());
        assertEquals("Jan Kowalski", row.getCreatedByName());
        assertEquals("pdf", row.getExtension());
        assertEquals(FileFormat.PDF, row.getFormat());
        assertEquals("http://storage/download", row.getDownloadUrl());

        fileLibraryService.removeAssociation(doc.getId(), FileEntityType.ASSET, press.getId(), admin);
        assertEquals(1, fileLibraryService.getAssociations(doc.getId(), admin).size());
        CustomException ex = assertThrows(CustomException.class,
                () -> fileLibraryService.removeAssociation(doc.getId(), FileEntityType.ASSET, press.getId(), admin));
        assertEquals(HttpStatus.NOT_FOUND, ex.getHttpStatus());

        FileLibrarySearchDTO unlinked = criteria(FileLibraryView.ALL);
        unlinked.setUnlinkedOnly(true);
        assertFalse(ids(unlinked, admin).contains(doc.getId()));
    }

    @Test
    void linking_requiresEditRightsOnTheEntity_andInvisibleEntitiesAreMasked() {
        User technician = createUser("tech2@doc.test", technicianRole);
        Asset notAssigned = asset("Serwer R550", null, null);
        File techFile = file("conf.txt", "txt", FileType.OTHER, false);
        setCreatedBy(techFile, technician);

        FileAssociationRequestDTO dto = new FileAssociationRequestDTO();
        dto.setEntityType(FileEntityType.ASSET);
        dto.setEntityId(notAssigned.getId());
        setCurrentUser(technician);
        CustomException ex = assertThrows(CustomException.class,
                () -> fileLibraryService.addAssociation(techFile.getId(), dto, technician));
        assertEquals(HttpStatus.FORBIDDEN, ex.getHttpStatus());

        setCurrentUser(admin);
        link(FileEntityType.ASSET, notAssigned.getId(), techFile);
        setCurrentUser(technician);
        FileAssociationDTO masked = fileLibraryService.getAssociations(techFile.getId(), technician).get(0);
        assertFalse(masked.isVisible());
        assertNull(masked.getLabel());

        FileLibrarySearchDTO byAsset = criteria(FileLibraryView.ALL);
        byAsset.setEntityType(FileEntityType.ASSET);
        byAsset.setEntityId(notAssigned.getId());
        CustomException filterEx = assertThrows(CustomException.class, () -> ids(byAsset, technician));
        assertEquals(HttpStatus.FORBIDDEN, filterEx.getHttpStatus());
    }

    // ------------------------------------------------------------------ document categories

    @Test
    void categoryFilter_byIds_andWithoutCategory() {
        DocumentCategory manuals = documentCategoryService.create("DTR / instrukcja obsługi", null, admin);
        DocumentCategory udt = documentCategoryService.create("Dozór techniczny (UDT)", "Wózki, suwnice", admin);
        File dtr = file("dtr.pdf", "pdf", FileType.OTHER, false);
        dtr.setCategory(manuals);
        fileRepository.saveAndFlush(dtr);
        File protocol = file("protokol.pdf", "pdf", FileType.OTHER, false);
        protocol.setCategory(udt);
        fileRepository.saveAndFlush(protocol);
        File plain = file("plain.pdf", "pdf", FileType.OTHER, false);

        FileLibrarySearchDTO byCategory = criteria(FileLibraryView.ALL);
        byCategory.setCategoryIds(List.of(manuals.getId()));
        assertEquals(Set.of(dtr.getId()), ids(byCategory, admin));
        byCategory.setCategoryIds(List.of(manuals.getId(), udt.getId()));
        assertEquals(Set.of(dtr.getId(), protocol.getId()), ids(byCategory, admin));
        byCategory.setUncategorized(true);
        assertEquals(Set.of(dtr.getId(), protocol.getId(), plain.getId()), ids(byCategory, admin));
        byCategory.setCategoryIds(List.of());
        assertEquals(Set.of(plain.getId()), ids(byCategory, admin));

        FileLibraryItemDTO item = fileLibraryService.search(byCategory, admin).getContent().get(0);
        assertNull(item.getCategory());
        byCategory.setUncategorized(false);
        byCategory.setCategoryIds(List.of(udt.getId()));
        item = fileLibraryService.search(byCategory, admin).getContent().get(0);
        assertEquals("Dozór techniczny (UDT)", item.getCategory().getName());
    }

    @Test
    void category_inUseCannotBeDeleted_renameIsAllowed_freeOneIsDeleted() {
        DocumentCategory used = documentCategoryService.create("Raport serwisowy", null, admin);
        DocumentCategory unused = documentCategoryService.create("Karta charakterystyki", null, admin);
        File report = file("serwis.pdf", "pdf", FileType.OTHER, false);
        report.setCategory(used);
        fileRepository.saveAndFlush(report);

        assertEquals(List.of(new DocumentCategoryUsageDTO(used.getId(), 1)), documentCategoryService.usage(admin));
        CustomException inUse = assertThrows(CustomException.class, () -> documentCategoryService.delete(used));
        assertEquals(HttpStatus.BAD_REQUEST, inUse.getHttpStatus());

        CategoryPatchDTO rename = new CategoryPatchDTO();
        rename.setName("Raport serwisowy / protokół naprawy");
        documentCategoryService.update(used, rename);
        em.flush();
        em.clear();
        assertEquals("Raport serwisowy / protokół naprawy",
                fileRepository.findById(report.getId()).get().getCategory().getName());

        documentCategoryService.delete(documentCategoryService.getForCompanyOrNotFound(unused.getId(), admin));
        em.flush();
        assertTrue(documentCategoryService.findById(unused.getId()).isEmpty());
    }

    @Test
    void category_foreignKeyBlocksDeletingAUsedCategory() {
        DocumentCategory used = documentCategoryService.create("Program CNC", null, admin);
        File program = file("panel.mpr", "mpr", FileType.OTHER, false);
        program.setCategory(used);
        fileRepository.saveAndFlush(program);
        assertThrows(Exception.class, () -> {
            em.createNativeQuery("delete from document_category where id = :id")
                    .setParameter("id", used.getId()).executeUpdate();
            em.flush();
        });
    }

    @Test
    void category_namesUniquePerCompany_caseInsensitive_andOtherCompaniesAreInvisible() {
        documentCategoryService.create("BHP & PPOŻ", null, admin);
        CustomException duplicate = assertThrows(CustomException.class,
                () -> documentCategoryService.create("  bhp & ppoż ", null, admin));
        assertEquals(HttpStatus.NOT_ACCEPTABLE, duplicate.getHttpStatus());
        assertEquals("BHP & PPOŻ", documentCategoryService
                        .findByCompanySettings(company.getCompanySettings().getId()).iterator().next().getName(),
                "the ampersand is kept as text, markup is stripped");
        CustomException blank = assertThrows(CustomException.class,
                () -> documentCategoryService.create(" <b></b> ", null, admin));
        assertEquals(HttpStatus.BAD_REQUEST, blank.getHttpStatus());

        CompanySettings otherSettings = companySettingsRepository.save(new CompanySettings());
        Long foreignId = ((Number) em.createNativeQuery("insert into document_category "
                        + "(id, created_at, updated_at, name, is_demo, company_settings_id) "
                        + "values (nextval('document_category_seq'), now(), now(), 'Obca', false, :cs) returning id")
                .setParameter("cs", otherSettings.getId()).getSingleResult()).longValue();
        CustomException foreign = assertThrows(CustomException.class,
                () -> documentCategoryService.getForCompany(foreignId, admin));
        assertEquals(HttpStatus.BAD_REQUEST, foreign.getHttpStatus());
        CustomException notFound = assertThrows(CustomException.class,
                () -> documentCategoryService.getForCompanyOrNotFound(foreignId, admin));
        assertEquals(HttpStatus.NOT_FOUND, notFound.getHttpStatus());
        assertEquals(1, documentCategoryService.findByCompanySettings(company.getCompanySettings().getId()).size());
    }
}
