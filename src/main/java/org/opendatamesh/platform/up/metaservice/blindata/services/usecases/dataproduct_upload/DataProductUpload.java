package org.opendatamesh.platform.up.metaservice.blindata.services.usecases.dataproduct_upload;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.opendatamesh.dpds.model.info.Info;
import org.opendatamesh.dpds.model.info.Team;
import org.opendatamesh.dpds.model.info.TeamMember;
import org.opendatamesh.platform.up.metaservice.blindata.client.blindata.exceptions.BlindataClientException;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.BDAdditionalPropertiesRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDShortUserRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipResponsibilityRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDStewardshipRoleRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.collaboration.BDTeamRes;
import org.opendatamesh.platform.up.metaservice.blindata.configurations.DomainTeamInheritanceMode;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductDomainRes;
import org.opendatamesh.platform.up.metaservice.blindata.resources.blindata.product.BDDataProductRes;
import org.opendatamesh.platform.up.metaservice.blindata.utils.usecases.UseCase;
import org.opendatamesh.platform.up.metaservice.blindata.services.usecases.exceptions.UseCaseExecutionException;
import org.springframework.http.HttpStatus;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import static org.opendatamesh.platform.up.metaservice.blindata.services.usecases.exceptions.UseCaseLoggerContext.getUseCaseLogger;

class DataProductUpload implements UseCase {

    private static final String USE_CASE_PREFIX = "[DataProductUpload]";
    private static final String DATA_PRODUCT_RESOURCE_TYPE = "DATA_PRODUCT";

    private final DataProductUploadOdmOutboundPort odmOutboundPort;
    private final DataProductUploadBlindataOutboundPort blindataOutboundPort;
    private final Clock clock;

    DataProductUpload(DataProductUploadOdmOutboundPort odmOutboundPort, DataProductUploadBlindataOutboundPort blindataOutboundPort) {
        this(odmOutboundPort, blindataOutboundPort, Clock.systemUTC());
    }

    DataProductUpload(DataProductUploadOdmOutboundPort odmOutboundPort, DataProductUploadBlindataOutboundPort blindataOutboundPort, Clock clock) {
        this.odmOutboundPort = odmOutboundPort;
        this.blindataOutboundPort = blindataOutboundPort;
        this.clock = clock;
    }

    @Override
    public void execute() throws UseCaseExecutionException {
        withErrorHandling(() -> {
            Info odmDataProductInfo = odmOutboundPort.getDataProductInfo();
            validateDataProductInfo(odmDataProductInfo);
            Optional<BDDataProductRes> blindataDataProduct = blindataOutboundPort.findDataProduct(odmDataProductInfo.getFullyQualifiedName());
            if (blindataDataProduct.isEmpty()) {
                createDataProduct();
            } else {
                updateDataProduct(blindataDataProduct.get());
            }
        });
    }

    private void createDataProduct() {
        BDDataProductRes blindataDataProduct = odmToBlindataDataProduct(odmOutboundPort.getDataProductInfo());
        applyDescriptorTeam(blindataDataProduct);
        applyDomainTeam(blindataDataProduct);
        blindataDataProduct = blindataOutboundPort.createDataProduct(blindataDataProduct);
        getUseCaseLogger().info(String.format("%s Data product: %s created with uuid: %s on Blindata", USE_CASE_PREFIX, odmOutboundPort.getDataProductInfo().getFullyQualifiedName(), blindataDataProduct.getUuid()));
        assignResponsibilitiesToDataProduct(blindataDataProduct);
    }

    /**
     * Assigns a stewardship responsibility on the data product to every team member and to the owner.
     * <p>
     * The owner is an implicit member with the {@code defaultRoleUuid} role and no dates, unless one of its entries in
     * {@code info.team.members} ends up on that role and is still open (no {@code dateOut}, or a {@code dateOut} not
     * reached yet). An owner entry whose role is missing or does not resolve falls back to the {@code defaultRoleUuid}
     * role with the entry's dates; an owner entry with another role that resolves gets that role and the implicit
     * owner responsibility as well. An ended owner entry is reconciled (its responsibility is closed) and the implicit
     * owner responsibility is assigned as well.
     * <p>
     * Add-only: responsibilities are created, reopened or extended, and closed only on an explicit {@code dateOut}.
     */
    private void assignResponsibilitiesToDataProduct(BDDataProductRes blindataDataProduct) {
        Info info = odmOutboundPort.getDataProductInfo();
        List<TeamMember> members = teamMembers(info);
        String ownerId = ownerId(info);
        Map<String, RoleResolution> resolvedRoles = new HashMap<>();
        OwnerMembership ownerMembership = new OwnerMembership();
        for (TeamMember member : members) {
            OwnerMembership owner = isOwner(member, ownerId) ? ownerMembership : null;
            withResponsibilityErrorHandling(() -> assignTeamMemberResponsibility(blindataDataProduct, member, owner, resolvedRoles));
        }
        if (ownerMembership.onDefaultRole) {
            getUseCaseLogger().info(String.format("%s Data product: %s owner: %s is listed in the team members with the default owner role, no implicit owner responsibility.", USE_CASE_PREFIX, info.getFullyQualifiedName(), ownerId));
        } else if (ownerMembership.userNotFound) {
            // already reported as [#76] for its team member entry
            getUseCaseLogger().info(String.format("%s Data product: %s owner: %s not found on Blindata, no implicit owner responsibility.", USE_CASE_PREFIX, info.getFullyQualifiedName(), ownerId));
        } else {
            withResponsibilityErrorHandling(() -> assignOwnerResponsibility(blindataDataProduct));
        }
    }

    private void assignOwnerResponsibility(BDDataProductRes blindataDataProduct) {
        if (odmOutboundPort.getDataProductInfo().getOwner() == null) {
            getUseCaseLogger().info(String.format("%s Data product: %s owner not defined, skipping responsibilities assignment.", USE_CASE_PREFIX, odmOutboundPort.getDataProductInfo().getFullyQualifiedName()));
            return;
        }
        if (!StringUtils.hasText(odmOutboundPort.getDataProductInfo().getOwner().getId())) {
            getUseCaseLogger().info(String.format("%s Data product: %s owner identifier not defined, skipping responsibilities assignment.", USE_CASE_PREFIX, odmOutboundPort.getDataProductInfo().getFullyQualifiedName()));
            return;
        }
        Optional<BDShortUserRes> blindataUser = blindataOutboundPort.findUser(odmOutboundPort.getDataProductInfo().getOwner().getId());
        if (blindataUser.isEmpty()) {
            getUseCaseLogger().warn(String.format("[#76] %s Impossible to assign responsibility on data product: %s, user: %s not found on Blindata.", USE_CASE_PREFIX, odmOutboundPort.getDataProductInfo().getFullyQualifiedName(), odmOutboundPort.getDataProductInfo().getOwner().getId()));
            return;
        }

        BDStewardshipRoleRes dataProductRole = findDefaultOwnerRole();
        if (dataProductRole == null) {
            return;
        }
        reconcileResponsibility(blindataDataProduct, blindataUser.get(), dataProductRole, odmOutboundPort.getDataProductInfo().getOwner().getId(), null, null);
    }

    /**
     * The {@code defaultRoleUuid} role, or {@code null} after a {@code [#77]} warning when it is not found.
     */
    private BDStewardshipRoleRes findDefaultOwnerRole() {
        BDStewardshipRoleRes dataProductRole = blindataOutboundPort.findDataProductRole(blindataOutboundPort.getDefaultRoleUuid());
        if (dataProductRole == null) {
            getUseCaseLogger().warn(String.format("[#77] %s Impossible to assign responsibility on data product: %s, role: %s not found on Blindata.", USE_CASE_PREFIX, odmOutboundPort.getDataProductInfo().getFullyQualifiedName(), blindataOutboundPort.getDefaultRoleUuid()));
        }
        return dataProductRole;
    }

    /**
     * @param owner not {@code null} when the member is the data product owner: its role falls back to the default
     *              owner role, and the outcome is recorded to decide on the implicit owner responsibility
     */
    private void assignTeamMemberResponsibility(BDDataProductRes blindataDataProduct, TeamMember member, OwnerMembership owner, Map<String, RoleResolution> resolvedRoles) {
        String fqn = odmOutboundPort.getDataProductInfo().getFullyQualifiedName();
        String username = member.getUsername();
        if (!StringUtils.hasText(username)) {
            getUseCaseLogger().warn(String.format("[#210] %s Impossible to assign responsibility on data product: %s, a team member has no username.", USE_CASE_PREFIX, fqn));
            return;
        }
        if (!StringUtils.hasText(member.getRole()) && owner == null) {
            getUseCaseLogger().warn(String.format("[#208] %s Impossible to assign responsibility on data product: %s, team member: %s has no role.", USE_CASE_PREFIX, fqn, username));
            return;
        }
        LocalDate dateIn;
        LocalDate dateOut;
        try {
            dateIn = parseDate(member.getDateIn());
            dateOut = parseDate(member.getDateOut());
        } catch (DateTimeParseException e) {
            getUseCaseLogger().warn(String.format("[#210] %s Impossible to assign responsibility on data product: %s, team member: %s has an invalid date: %s (expected YYYY-MM-DD).", USE_CASE_PREFIX, fqn, username, e.getParsedString()));
            return;
        }
        if (dateIn != null && dateOut != null && !dateOut.isAfter(dateIn)) {
            // dateOut is exclusive: equal dates are an empty membership
            getUseCaseLogger().warn(String.format("[#210] %s Impossible to assign responsibility on data product: %s, team member: %s has dateOut: %s not after dateIn: %s.", USE_CASE_PREFIX, fqn, username, dateOut, dateIn));
            return;
        }
        Date startDate = toDate(dateIn);
        Date endDate = toDate(dateOut);
        Optional<BDShortUserRes> blindataUser = blindataOutboundPort.findUser(username);
        if (blindataUser.isEmpty()) {
            getUseCaseLogger().warn(String.format("[#76] %s Impossible to assign responsibility on data product: %s, user: %s not found on Blindata.", USE_CASE_PREFIX, fqn, username));
            if (owner != null) {
                owner.userNotFound = true;
            }
            return;
        }
        // an ended entry does not stand for the current owner: the implicit owner responsibility is still assigned
        boolean openAtNow = endDate == null || endDate.after(Date.from(clock.instant()));
        BDStewardshipRoleRes role = owner != null
                ? resolveOwnerMemberRole(username, member.getRole(), owner, openAtNow, resolvedRoles)
                : resolveMemberRole(username, member.getRole().trim(), resolvedRoles);
        if (role == null) {
            return;
        }
        reconcileResponsibility(blindataDataProduct, blindataUser.get(), role, username, startDate, endDate);
    }

    /**
     * The stewardship role of a member that is not the owner, or {@code null} after a {@code [#209]} warning.
     */
    private BDStewardshipRoleRes resolveMemberRole(String username, String role, Map<String, RoleResolution> resolvedRoles) {
        RoleResolution roleResolution = resolvedRoles.computeIfAbsent(role.toLowerCase(Locale.ROOT), k -> resolveStewardshipRole(role));
        if (roleResolution.role == null) {
            getUseCaseLogger().warn(String.format("[#209] %s Impossible to assign responsibility on data product: %s to team member: %s, role: %s %s.", USE_CASE_PREFIX, odmOutboundPort.getDataProductInfo().getFullyQualifiedName(), username, role, roleResolution.reason));
            return null;
        }
        return roleResolution.role;
    }

    /**
     * The stewardship role of an owner entry: its role when it resolves, otherwise the default owner role
     * ({@code defaultRoleUuid}). The fallback is local to this entry: it is not stored in the role cache shared with
     * the other members. Returns {@code null} after a {@code [#77]} warning when the default owner role is not found.
     *
     * @param openAtNow the entry has no {@code dateOut}, or one not reached yet: only then does an entry on the default
     *                  owner role replace the implicit owner responsibility
     */
    private BDStewardshipRoleRes resolveOwnerMemberRole(String username, String descriptorRole, OwnerMembership owner, boolean openAtNow, Map<String, RoleResolution> resolvedRoles) {
        String fqn = odmOutboundPort.getDataProductInfo().getFullyQualifiedName();
        if (StringUtils.hasText(descriptorRole)) {
            String role = descriptorRole.trim();
            RoleResolution roleResolution = resolvedRoles.computeIfAbsent(role.toLowerCase(Locale.ROOT), k -> resolveStewardshipRole(role));
            if (roleResolution.role != null) {
                if (openAtNow && Objects.equals(roleResolution.role.getUuid(), blindataOutboundPort.getDefaultRoleUuid())) {
                    owner.onDefaultRole = true;
                }
                return roleResolution.role;
            }
            getUseCaseLogger().info(String.format("%s Data product: %s owner: %s is listed in the team members with role: %s, which %s: the default owner role is assigned instead.", USE_CASE_PREFIX, fqn, username, role, roleResolution.reason));
        } else {
            getUseCaseLogger().info(String.format("%s Data product: %s owner: %s is listed in the team members without a role: the default owner role is assigned.", USE_CASE_PREFIX, fqn, username));
        }
        if (openAtNow) {
            owner.onDefaultRole = true;
        }
        return findDefaultOwnerRole();
    }

    /**
     * Creates the responsibility of the user with the role when none is active, or closes the active one when the
     * descriptor gives an end date. When none is active and an ended one starts at the same instant as the descriptor's
     * start date, that one is reopened (no end date) or extended (later end date) instead of creating an overlapping
     * one. Never deletes a responsibility.
     */
    private void reconcileResponsibility(BDDataProductRes blindataDataProduct, BDShortUserRes user, BDStewardshipRoleRes role, String username, Date startDate, Date endDate) {
        String fqn = odmOutboundPort.getDataProductInfo().getFullyQualifiedName();
        String roleName = StringUtils.hasText(role.getName()) ? role.getName() : role.getUuid();
        // Compared with the start of dateOut in the configured zone: a responsibility is ended from that instant
        Date now = Date.from(clock.instant());
        // All the responsibilities of the user with the role on the data product, ended ones included.
        // A data product without uuid (dry run of a creation) has no responsibilities yet
        List<BDStewardshipResponsibilityRes> existing = StringUtils.hasText(blindataDataProduct.getUuid())
                ? Optional.ofNullable(blindataOutboundPort.findDataProductResponsibilities(user.getUuid(), role.getUuid(), blindataDataProduct.getUuid()))
                        .orElse(Collections.emptyList()).stream().filter(Objects::nonNull).toList()
                : Collections.emptyList();
        List<BDStewardshipResponsibilityRes> active = existing.stream()
                .filter(r -> r.getEndDate() == null || r.getEndDate().after(now))
                .toList();

        if (endDate == null) {
            if (!active.isEmpty()) {
                getUseCaseLogger().info(String.format("%s Responsibility on data product: %s for the user: %s with role: %s is already present on Blindata.", USE_CASE_PREFIX, fqn, username, roleName));
                return;
            }
            Optional<BDStewardshipResponsibilityRes> ended = endedWithSameStart(existing, startDate, now);
            if (ended.isPresent()) {
                Date previousEnd = ended.get().getEndDate();
                ended.get().setEndDate(null);
                blindataOutboundPort.updateDataProductResponsibility(ended.get());
                getUseCaseLogger().info(String.format("%s Responsibility on data product: %s for the user: %s with role: %s, ended on: %s, reopened on Blindata.", USE_CASE_PREFIX, fqn, username, roleName, toLocalDate(previousEnd)));
                return;
            }
            blindataOutboundPort.createDataProductResponsibility(role, user, blindataDataProduct, startDate != null ? startDate : now, null);
            getUseCaseLogger().info(String.format("%s Assigned responsibility on data product: %s for the user: %s with role: %s on Blindata.", USE_CASE_PREFIX, fqn, username, roleName));
            return;
        }

        List<BDStewardshipResponsibilityRes> toClose = active.stream()
                .filter(r -> r.getStartDate() == null || !r.getStartDate().after(endDate))
                .toList();
        if (!toClose.isEmpty()) {
            for (BDStewardshipResponsibilityRes responsibility : toClose) {
                if (responsibility.getEndDate() != null && responsibility.getEndDate().getTime() == endDate.getTime()) {
                    getUseCaseLogger().info(String.format("%s Responsibility on data product: %s for the user: %s with role: %s already ends on: %s.", USE_CASE_PREFIX, fqn, username, roleName, toLocalDate(endDate)));
                    continue;
                }
                responsibility.setEndDate(endDate);
                blindataOutboundPort.updateDataProductResponsibility(responsibility);
                getUseCaseLogger().info(String.format("%s Responsibility on data product: %s for the user: %s with role: %s set to end on: %s.", USE_CASE_PREFIX, fqn, username, roleName, toLocalDate(endDate)));
            }
            return;
        }
        if (active.isEmpty()) {
            Optional<BDStewardshipResponsibilityRes> ended = endedWithSameStart(existing, startDate, now);
            if (ended.isPresent()) {
                Date previousEnd = ended.get().getEndDate();
                if (previousEnd.before(endDate)) {
                    ended.get().setEndDate(endDate);
                    blindataOutboundPort.updateDataProductResponsibility(ended.get());
                    getUseCaseLogger().info(String.format("%s Responsibility on data product: %s for the user: %s with role: %s, ended on: %s, extended to end on: %s on Blindata.", USE_CASE_PREFIX, fqn, username, roleName, toLocalDate(previousEnd), toLocalDate(endDate)));
                } else {
                    getUseCaseLogger().info(String.format("%s Responsibility on data product: %s for the user: %s with role: %s ended on: %s, nothing to assign.", USE_CASE_PREFIX, fqn, username, roleName, toLocalDate(previousEnd)));
                }
                return;
            }
            if (endDate.after(now)) {
                blindataOutboundPort.createDataProductResponsibility(role, user, blindataDataProduct, startDate != null ? startDate : now, endDate);
                getUseCaseLogger().info(String.format("%s Assigned responsibility on data product: %s for the user: %s with role: %s until: %s on Blindata.", USE_CASE_PREFIX, fqn, username, roleName, toLocalDate(endDate)));
                return;
            }
        }
        getUseCaseLogger().info(String.format("%s Responsibility on data product: %s for the user: %s with role: %s ended on: %s, nothing to assign.", USE_CASE_PREFIX, fqn, username, roleName, toLocalDate(endDate)));
    }

    /**
     * The ended responsibility (end date reached at {@code now}) that starts at the same instant as {@code startDate},
     * the latest ending one when there are several. Empty when {@code startDate} is {@code null}.
     */
    private static Optional<BDStewardshipResponsibilityRes> endedWithSameStart(List<BDStewardshipResponsibilityRes> responsibilities, Date startDate, Date now) {
        if (startDate == null) {
            return Optional.empty();
        }
        return responsibilities.stream()
                .filter(r -> r.getEndDate() != null && !r.getEndDate().after(now))
                .filter(r -> r.getStartDate() != null && r.getStartDate().getTime() == startDate.getTime())
                .max(Comparator.comparing(BDStewardshipResponsibilityRes::getEndDate));
    }

    /**
     * Resolves a descriptor role to a Blindata stewardship role: {@code roleMapping} first, then (when
     * {@code roleMatchByName} is on) the stewardship role with the same name, preferring roles that apply to data
     * products.
     */
    private RoleResolution resolveStewardshipRole(String descriptorRole) {
        String key = normalizeRoleKey(descriptorRole);
        Optional<String> mappedRoleUuid = Optional.ofNullable(blindataOutboundPort.getRoleMapping())
                .orElse(Collections.emptyMap())
                .entrySet().stream()
                .filter(e -> StringUtils.hasText(key) && key.equals(normalizeRoleKey(e.getKey())))
                .map(Map.Entry::getValue)
                .filter(StringUtils::hasText)
                .findFirst();
        if (mappedRoleUuid.isPresent()) {
            BDStewardshipRoleRes mappedRole;
            try {
                mappedRole = blindataOutboundPort.findDataProductRole(mappedRoleUuid.get());
            } catch (BlindataClientException e) {
                if (e.getCode() == HttpStatus.INTERNAL_SERVER_ERROR.value()) {
                    throw e;
                }
                mappedRole = null;
            }
            if (mappedRole == null) {
                return RoleResolution.unresolved(String.format("is mapped by blindata.dataProducts.roleMapping to stewardship role: %s, which is not found on Blindata", mappedRoleUuid.get()));
            }
            return RoleResolution.resolved(mappedRole);
        }
        if (!blindataOutboundPort.isRoleMatchByName()) {
            return RoleResolution.unresolved("has no entry in blindata.dataProducts.roleMapping and blindata.dataProducts.roleMatchByName is disabled");
        }
        List<BDStewardshipRoleRes> sameName = Optional.ofNullable(blindataOutboundPort.findStewardshipRolesByName(descriptorRole))
                .orElse(Collections.emptyList())
                .stream()
                .filter(r -> r != null && r.getName() != null && r.getName().trim().equalsIgnoreCase(descriptorRole))
                .toList();
        if (sameName.isEmpty()) {
            return RoleResolution.unresolved("has no entry in blindata.dataProducts.roleMapping and no stewardship role with this name exists on Blindata");
        }
        Optional<BDStewardshipRoleRes> dataProductRole = sameName.stream().filter(this::appliesToDataProducts).findFirst();
        if (dataProductRole.isPresent()) {
            return RoleResolution.resolved(dataProductRole.get());
        }
        Optional<BDStewardshipRoleRes> roleWithoutResources = sameName.stream().filter(r -> CollectionUtils.isEmpty(r.getResources())).findFirst();
        return roleWithoutResources
                .map(RoleResolution::resolved)
                .orElseGet(() -> RoleResolution.unresolved("matches a stewardship role on Blindata that cannot be assigned to data products"));
    }

    private boolean appliesToDataProducts(BDStewardshipRoleRes role) {
        return !CollectionUtils.isEmpty(role.getResources()) && role.getResources().stream()
                .anyMatch(resource -> resource != null && DATA_PRODUCT_RESOURCE_TYPE.equals(resource.getResourceType()));
    }

    /**
     * Same normalization Spring applies to map keys written without the bracket notation: lower case, letters,
     * digits, '-' and '.' only. "Data Steward", "[data steward]" and "datasteward" are the same key.
     */
    static String normalizeRoleKey(String role) {
        if (role == null) {
            return "";
        }
        return role.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.\\-]", "");
    }

    private List<TeamMember> teamMembers(Info info) {
        if (info.getTeam() == null || info.getTeam().getMembers() == null) {
            return Collections.emptyList();
        }
        return info.getTeam().getMembers().stream().filter(Objects::nonNull).toList();
    }

    private static String ownerId(Info info) {
        if (info.getOwner() == null || !StringUtils.hasText(info.getOwner().getId())) {
            return null;
        }
        return info.getOwner().getId().trim();
    }

    private static boolean isOwner(TeamMember member, String ownerId) {
        return ownerId != null && member.getUsername() != null && member.getUsername().trim().equalsIgnoreCase(ownerId);
    }

    private static LocalDate parseDate(String date) {
        return StringUtils.hasText(date) ? LocalDate.parse(date.trim()) : null;
    }

    /**
     * {@code blindata.dataProducts.timeZone}, the JVM default zone when not set.
     */
    private ZoneId timeZone() {
        return Optional.ofNullable(blindataOutboundPort.getTimeZone()).orElseGet(ZoneId::systemDefault);
    }

    /**
     * Start of the day in {@link #timeZone()}. For {@code dateOut} this is the first instant the member is no longer
     * on the team ({@code dateOut} is exclusive).
     */
    private Date toDate(LocalDate date) {
        return date == null ? null : Date.from(date.atStartOfDay(timeZone()).toInstant());
    }

    private LocalDate toLocalDate(Date date) {
        return date.toInstant().atZone(timeZone()).toLocalDate();
    }

    /**
     * A Blindata error on one responsibility (e.g. a role not applicable to data products, a missing permission)
     * does not prevent the other ones from being assigned.
     */
    private void withResponsibilityErrorHandling(Runnable runnable) {
        try {
            runnable.run();
        } catch (BlindataClientException e) {
            if (e.getCode() == HttpStatus.INTERNAL_SERVER_ERROR.value()) {
                throw e;
            }
            getUseCaseLogger().warn("[#84] " + e.getMessage(), e);
        }
    }

    /**
     * What the owner's entries in {@code info.team.members} resolved to, to decide on the implicit owner
     * responsibility.
     */
    private static final class OwnerMembership {
        // an owner entry still open at now ended up on the defaultRoleUuid role (resolved or by fallback)
        private boolean onDefaultRole;
        // the owner is not a Blindata user, already reported as [#76]
        private boolean userNotFound;
    }

    private static final class RoleResolution {
        private final BDStewardshipRoleRes role;
        private final String reason;

        private RoleResolution(BDStewardshipRoleRes role, String reason) {
            this.role = role;
            this.reason = reason;
        }

        static RoleResolution resolved(BDStewardshipRoleRes role) {
            return new RoleResolution(role, null);
        }

        static RoleResolution unresolved(String reason) {
            return new RoleResolution(null, reason);
        }
    }

    private BDDataProductRes odmToBlindataDataProduct(Info odmDataProduct) {
        BDDataProductRes blindataDataProduct = new BDDataProductRes();
        blindataDataProduct.setName(odmDataProduct.getName());
        blindataDataProduct.setDisplayName(odmDataProduct.getDisplayName());
        blindataDataProduct.setDomain(odmDataProduct.getDomain());
        blindataDataProduct.setIdentifier(odmDataProduct.getFullyQualifiedName());
        blindataDataProduct.setVersion(odmDataProduct.getVersion());
        blindataDataProduct.setDescription(odmDataProduct.getDescription());

        if (!StringUtils.hasText(odmDataProduct.getName())) {
            String name = extractNameFromFQN(odmDataProduct.getFullyQualifiedName());
            blindataDataProduct.setName(name);
            blindataDataProduct.setDisplayName(name);
        }

        if (!StringUtils.hasText(odmDataProduct.getVersion())) {
            //Setting default data product version and status
            blindataDataProduct.setVersion("0.0.0");
            blindataDataProduct.setProductStatus("DRAFT");
        }

        if (!CollectionUtils.isEmpty(odmDataProduct.getAdditionalProperties())) {
            Optional.ofNullable(odmDataProduct.getAdditionalProperties().get("x-productType"))
                    .ifPresent(productType -> {
                        if (productType.isTextual()) {
                            blindataDataProduct.setProductType(productType.asText());
                        } else {
                            getUseCaseLogger().warn(String.format("[#78] %s Product Type is not a textual value: %s", USE_CASE_PREFIX, productType));
                        }
                    });
        }

        handleDataProductAdditionalProperties(odmDataProduct, blindataDataProduct);

        return blindataDataProduct;
    }


    private void handleDataProductAdditionalProperties(Info odmDataProduct, BDDataProductRes blindataDataProduct) {
        String addPropRegex = blindataOutboundPort.getDataProductAdditionalPropertiesRegex();
        if (CollectionUtils.isEmpty(blindataDataProduct.getAdditionalProperties())) {
            blindataDataProduct.setAdditionalProperties(new ArrayList<>());
        }
        if (!CollectionUtils.isEmpty(odmDataProduct.getContactPoints())) {
            ObjectMapper objectMapper = new ObjectMapper();
            try {
                String contactPointsJson = objectMapper.writeValueAsString(odmDataProduct.getContactPoints());
                getUseCaseLogger().info(String.format("%s Data Product contact point available as: %s", USE_CASE_PREFIX, contactPointsJson));
                blindataDataProduct.getAdditionalProperties()
                        .add(new BDAdditionalPropertiesRes("contactPoints", contactPointsJson));
            } catch (JsonProcessingException e) {
                getUseCaseLogger().warn(String.format("[#79] %s Failed to serialize contactPoints", USE_CASE_PREFIX));
            }
        }
        try {
            Pattern compiledPattern = Pattern.compile(addPropRegex);
            if (!CollectionUtils.isEmpty(odmDataProduct.getAdditionalProperties()) && StringUtils.hasText(addPropRegex)) {
                odmDataProduct.getAdditionalProperties().forEach((key, value) -> {
                    if (key.startsWith("x-productType")) {
                        return;
                    }
                    Matcher matcher = compiledPattern.matcher(key);
                    if (matcher.find()) {
                        String propName = matcher.group(1);
                        addAdditionalPropertyValue(blindataDataProduct.getAdditionalProperties(), propName, value);
                    }
                });
            }
        } catch (PatternSyntaxException e) {
            getUseCaseLogger().warn(String.format("[#80] %s Invalid regex for additional properties: %s", USE_CASE_PREFIX, addPropRegex), e);
        }
    }

    private void addAdditionalPropertyValue(List<BDAdditionalPropertiesRes> additionalProperties, String propName, JsonNode value) {
        if (value.isArray()) {
            // Create a separate additional property for each array element
            value.forEach(element -> {
                String elementValue = element.isTextual() ? element.asText() : element.toString();
                additionalProperties.add(new BDAdditionalPropertiesRes(propName, elementValue));
            });
        } else {
            // Handle single values as before
            additionalProperties.add(new BDAdditionalPropertiesRes(
                    propName,
                    value.isTextual() ? value.asText() : value.toString()
            ));
        }
    }

    private void updateDataProduct(BDDataProductRes oldBdDataProduct) {
        BDDataProductRes newBdDataProduct = odmToBlindataDataProduct(odmOutboundPort.getDataProductInfo());
        newBdDataProduct.setUuid(oldBdDataProduct.getUuid());
        //Not updating version here, just the Data Product Head
        newBdDataProduct.setVersion(oldBdDataProduct.getVersion());

        newBdDataProduct.addOldAdditionalProperties(oldBdDataProduct);
        newBdDataProduct.setTeamCode(oldBdDataProduct.getTeamCode());
        applyDescriptorTeam(newBdDataProduct);
        applyDomainTeam(newBdDataProduct);
        newBdDataProduct = blindataOutboundPort.updateDataProduct(newBdDataProduct);
        getUseCaseLogger().info(String.format("%s Data product: %s with uuid: %s updated on Blindata", USE_CASE_PREFIX, odmOutboundPort.getDataProductInfo().getFullyQualifiedName(), newBdDataProduct.getUuid()));
        assignResponsibilitiesToDataProduct(newBdDataProduct);
    }

    private String extractNameFromFQN(String fullyQualifiedName) {
        String[] parts = fullyQualifiedName.split("[.:/\\\\]");
        // The product name is assumed to be the last part of the fully qualified name
        if (parts.length > 1) {
            return parts[parts.length - 1];
        } else {
            return null;
        }
    }

    private void validateDataProductInfo(Info odmDataProductInfo) {
        if (odmDataProductInfo == null) {
            getUseCaseLogger().warn(String.format("[#81] %s Missing odm data product info", USE_CASE_PREFIX));
            return;
        }
        if (!StringUtils.hasText(odmDataProductInfo.getFullyQualifiedName())) {
            getUseCaseLogger().warn(String.format("[#82] %s Missing odm data product info fully qualified name.", USE_CASE_PREFIX));
        }
        if (!StringUtils.hasText(odmDataProductInfo.getDomain())) {
            getUseCaseLogger().warn(String.format("[#83] %s Missing odm data product info domain.", USE_CASE_PREFIX));
        }
    }

    /**
     * {@code info.team.id} is the Blindata team code. Applied only when the team exists on Blindata, before the domain
     * team: {@code IF_MISSING} keeps it, {@code ALWAYS} replaces it with the domain team.
     */
    private void applyDescriptorTeam(BDDataProductRes dataProduct) {
        Team team = odmOutboundPort.getDataProductInfo().getTeam();
        if (team == null || !StringUtils.hasText(team.getId())) {
            return;
        }
        String teamCode = team.getId();
        Optional<BDTeamRes> blindataTeam;
        try {
            blindataTeam = blindataOutboundPort.findTeam(teamCode);
        } catch (BlindataClientException e) {
            if (e.getCode() == HttpStatus.INTERNAL_SERVER_ERROR.value()) {
                throw e;
            }
            getUseCaseLogger().info(String.format("%s Team: %s lookup failed: %s", USE_CASE_PREFIX, teamCode, e.getMessage()));
            blindataTeam = Optional.empty();
        }
        if (blindataTeam.isEmpty()) {
            getUseCaseLogger().warn(String.format("[#207] %s Team: %s of data product: %s not found on Blindata or not readable by the observer user; data product team unchanged.", USE_CASE_PREFIX, teamCode, dataProduct.getIdentifier()));
            return;
        }
        dataProduct.setTeamCode(teamCode);
        getUseCaseLogger().info(String.format("%s Data product: %s team set to: %s from info.team.", USE_CASE_PREFIX, dataProduct.getIdentifier(), teamCode));
    }

    private void applyDomainTeam(BDDataProductRes dataProduct) {
        DomainTeamInheritanceMode mode = blindataOutboundPort.getDomainTeamInheritanceMode();
        if (mode == DomainTeamInheritanceMode.OFF) {
            return;
        }
        if (mode == DomainTeamInheritanceMode.IF_MISSING && StringUtils.hasText(dataProduct.getTeamCode())) {
            getUseCaseLogger().info(String.format("%s Data product: %s already has team: %s, domain team not applied.", USE_CASE_PREFIX, dataProduct.getIdentifier(), dataProduct.getTeamCode()));
            return;
        }
        if (!StringUtils.hasText(dataProduct.getDomain())) {
            return;
        }
        findDomainTeamCode(dataProduct.getDomain()).ifPresent(teamCode -> {
            dataProduct.setTeamCode(teamCode);
            getUseCaseLogger().info(String.format("%s Data product: %s team set to: %s from domain: %s.", USE_CASE_PREFIX, dataProduct.getIdentifier(), teamCode, dataProduct.getDomain()));
        });
    }

    private Optional<String> findDomainTeamCode(String domainName) {
        Optional<BDDataProductDomainRes> domain = blindataOutboundPort.findDataProductDomain(domainName);
        String fqn = odmOutboundPort.getDataProductInfo().getFullyQualifiedName();
        if (domain.isEmpty()) {
            String message = String.format("%s Data product domain: %s not found on Blindata or not readable by the observer user; domain team not applied to data product: %s.", USE_CASE_PREFIX, domainName, fqn);
            if (blindataOutboundPort.isMissingDomainBlocksPublication()) {
                getUseCaseLogger().warn("[#206] " + message);
            } else {
                getUseCaseLogger().info(message);
            }
            return Optional.empty();
        }
        if (!StringUtils.hasText(domain.get().getTeamCode())) {
            getUseCaseLogger().info(String.format("%s Data product domain: %s has no team, data product team unchanged.", USE_CASE_PREFIX, domainName));
            return Optional.empty();
        }
        return Optional.of(domain.get().getTeamCode());
    }

    private void withErrorHandling(Runnable runnable) throws UseCaseExecutionException {
        try {
            runnable.run();
        } catch (BlindataClientException e) {
            if (e.getCode() == HttpStatus.INTERNAL_SERVER_ERROR.value()) {
                throw e;
            } else {
                getUseCaseLogger().warn("[#84] " + e.getMessage(), e);
            }
        } catch (Exception e) {
            throw new UseCaseExecutionException(e.getMessage(), e);
        }
    }
}
