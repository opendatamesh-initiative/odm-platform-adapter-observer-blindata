# Blindata Configurations

<!-- TOC -->

* [Overview](#overview)
* [Metadata Extraction](#metadata-extraction)
    * [System Name and Technology Extraction](#system-name-and-technology-extraction)
    * [Port System Dependency Mapping](#port-system-dependency-mapping)
    * [Additional Properties Extraction](#additional-properties-extraction)
* [Data Product Management](#data-product-management)
    * [Assets Cleanup](#assets-cleanup)
    * [Stewardship Responsibilities](#stewardship-responsibilities)
        * [Team member roles (DPDS 1.1)](#team-member-roles-dpds-11)
* [Performance and Processing](#performance-and-processing)
    * [Asynchronous Processing](#asynchronous-processing)
* [Issue Management](#issue-management)
    * [Policy Management](#policy-management)
* [Configuration Parameters Reference](#configuration-parameters-reference)
* [Complete Configuration Example](#complete-configuration-example)

<!-- TOC -->

## Overview

The Blindata configuration section allows you to customize how the observer interacts with the Blindata platform. These
settings control metadata extraction, data product management, performance optimization, and issue management
capabilities.

## Metadata Extraction

### System Name and Technology Extraction

`blindata.systemNameRegex` and `blindata.systemTechnologyRegex` both run on each port's `promises.platform` string.
They do not read the API schema. Each property contributes its entire match; a capturing group is not used. See
[Promises.Platform](../mapping.md#promisesplatform) for the mapping table.

Recommended `promises.platform` shape is a single `Technology:SystemName` value, for example `Snowflake:SALES_DW`. This
is what the Blindata Builder writes. The defaults in `application.yml` split it at the first colon:

```yaml
blindata:
  systemNameRegex: "(?<=:).+"    # Default. Full match on promises.platform → system.name (SALES_DW)
  systemTechnologyRegex: "[^:]*" # Default. Full match on promises.platform → system.technology (Snowflake)
```

**Purpose**: Identify the Blindata system name and technology for the physical assets of a port.

**Examples** for `promises.platform` = `Snowflake:SALES_DW`:

- Default `[^:]*` → `system.technology` = `Snowflake`
- Default `(?<=:).+` → `system.name` = `SALES_DW`
- `.*` → `system.name` = `Snowflake:SALES_DW` (the default before 2.5.0; set it to keep the whole value as the name)

When the name regex does not match, the whole `promises.platform` value is the name: `SALES_DW` (no colon) and
`Snowflake:` (empty name) keep their full value. The `.+` avoids a blank system name on `Snowflake:`, which `(?<=:).*`
would produce.

Do not use a pattern such as `system:(.+)` expecting only the capture group. The observer keeps the whole match
(`system:SALES_DW`). `dependsOnSystemNameRegex` is a different key and is not applied here.

### Port System Dependency Mapping

Configure how an input port's `dependsOn` or `x-dependsOn` value is resolved. This key is not applied to
`promises.platform`.

```yaml
blindata:
  dependsOnSystemNameRegex: "blindata:systems:(.+)"  # dependsOn / x-dependsOn only; first capture group
```

**Purpose**: When the dependency string matches, the first capturing group (or the entire match if there is no group)
is the Blindata system name for `port.dependsOnSystem`. A value that does not match is stored as
`port.dependsOnIdentifier` instead.

**Example**: `blindata:systems:SALES_DW` with the default `blindata:systems:(.+)` → system name `SALES_DW`.

### Additional Properties Extraction

Configure how extension properties are extracted from data product descriptors:

```yaml
blindata:
  dataProducts:
    additionalPropertiesRegex: "\\bx-([\\S]+)"  # Extract extension properties
```

**Purpose**: A regex used to extract model extension fields as additional properties. The regex must contain a capture
group to define the name of the property.

**Example**: `^x-prop:(.*)` would turn a field like `x-prop:sourceTeam` into an additional property named `sourceTeam`.

## Data Product Management

### Assets Cleanup

Configure automatic cleanup of deprecated assets:

```yaml
blindata:
  dataProducts:
    assetsCleanup: true  # Default: false
```

The packaged `application.yml` sets `assetsCleanup: false`, so the cleanup runs only when you enable it.

**Purpose**: Enables or disables the cleanup of deprecated assets associated with data product ports. When enabled, any
quality checks defined in the Data Product Quality Suite but no longer listed in the quality section of the data product
descriptor will also be automatically disabled.

**Benefits**:

- Prevents accumulation of obsolete assets
- Maintains data quality consistency
- Reduces clutter in the Blindata interface

### Domain Team Inheritance

Configure whether a data product inherits the team of its Blindata data product domain:

```yaml
blindata:
  dataProducts:
    domainTeamInheritance: "OFF"             # OFF (default), IF_MISSING or ALWAYS
    missingDomainBlocksPublication: false    # Default: false
```

**Purpose**: Lets the observer set the team of a data product from the team of the Blindata data product domain named
in `info.domain`. Keep the value quoted: unquoted `OFF` is read by YAML as a boolean.

**Modes**:

| Mode         | On create                                  | On update                                                                 |
|--------------|--------------------------------------------|---------------------------------------------------------------------------|
| `OFF`        | No team is set                             | The stored team is preserved                                              |
| `IF_MISSING` | The domain team is applied, if the domain has one | The domain team is applied only when the data product has no team; otherwise the stored team is preserved |
| `ALWAYS`     | The domain team is applied, if the domain has one | The domain team replaces the stored team, if the domain has one            |

**Notes**:

- The observer never clears a team: a domain without a team leaves the data product team untouched.
- The observer preserves the stored team in every mode. Previously, updates cleared it.
- The domain is looked up by exact name on `info.domain` with `GET /api/v1/dataproductsdomains?name=`.
- `missingDomainBlocksPublication` applies only when `domainTeamInheritance` is not `OFF`. With `true`, a domain that
  cannot be found produces the `[#206]` warning, which fails the Blindata validator policy and blocks publication. With
  `false` (default), it is only an info log.
- When `domainTeamInheritance` is not `OFF`, the technical user needs READ and WRITE permissions on domain teams. With
  `ALWAYS`, it also needs WRITE on the team being replaced. A missing WRITE permission makes Blindata refuse the
  create or update (403, reported as `[#84]`).
- Environment variables: `BLINDATA_DATAPRODUCTS_DOMAINTEAMINHERITANCE` and
  `BLINDATA_DATAPRODUCTS_MISSINGDOMAINBLOCKSPUBLICATION`.

### Stewardship Responsibilities

Configure role-based stewardship assignment:

```yaml
blindata:
  roleUuid: "your-role-uuid"  # Optional role identifier
```

**Purpose**: This identifier is used to create or update responsibilities in Blindata. When provided, the observer can
assign stewardship responsibilities to data products based on the specified role.

**Note**: This parameter is optional and only required if you need to manage stewardship assignments.

#### Team member roles (DPDS 1.1)

A DPDS 1.1.0 descriptor can list the data product team in `info.team.members[]`, each with a free-text `role` and
optional `dateIn` / `dateOut` days. The owner keeps the `roleUuid` role above; the members' roles are resolved with:

```yaml
blindata:
  dataProducts:
    roleMapping:                       # descriptor role → stewardship role UUID. Default: {}
      owner: "owner-role-uuid"
      "data steward": "data-steward-role-uuid"
      "technical owner": "technical-owner-role-uuid"
    roleMatchByName: true              # Default: true
    timeZone: "Europe/Rome"            # zone of dateIn / dateOut. Default: "" (JVM default zone)
```

- `roleMapping` is checked first. Keys are compared ignoring case and every character other than letters, digits, `-`
  and `.` (Spring removes them from map keys written without the `[...]` notation), so `"data steward"`,
  `"[Data Steward]"` and `datasteward` are the same key.
- When no key matches and `roleMatchByName` is `true`, the observer uses the stewardship role whose name equals the
  descriptor role, ignoring case, preferring a role that can be assigned to data products.
- A role that is still unresolved produces `[#209]` and that member gets no responsibility.
- The owner (`info.owner.id`) listed in the members is the exception: when its entry has no role or a role that does
  not resolve (for example `owner` with the default empty `roleMapping` and no stewardship role named `owner`), it gets
  the `roleUuid` role with that entry's dates, logged at info level, with no `[#208]` / `[#209]`. Such an entry
  replaces the implicit owner responsibility only while it is open (no `dateOut`, or one not reached yet).
- `timeZone` is a Java time zone id (`Europe/Rome`, `UTC`, `+01:00`). `dateIn` and `dateOut` are the start of that day
  in this zone, and "today" is compared in this zone. `dateOut` is exclusive: it is the first day the member is no
  longer on the team, so the responsibility ends at the start of `dateOut`, and it must be after `dateIn` (else
  `[#210]`). Empty or absent: the JVM default zone (set it, or the container's `TZ`, to the zone the team works in).
  An invalid zone stops the observer at startup with `Invalid blindata.dataProducts.timeZone`. Environment variable:
  `BLINDATA_DATAPRODUCTS_TIMEZONE`.
- Environment variables: `BLINDATA_DATAPRODUCTS_ROLEMATCHBYNAME` and one
  `BLINDATA_DATAPRODUCTS_ROLEMAPPING_<KEY>` per role, e.g. `BLINDATA_DATAPRODUCTS_ROLEMAPPING_DATASTEWARD` for
  `data steward`. Or pass the map in `SPRING_APPLICATION_JSON`.
- `info.team.id` is used as the Blindata team code (no setting). The technical user needs to read teams
  (`USERS_VIEWER`) and stewardship roles and responsibilities (`STEWARDSHIP_VIEWER`), and to write responsibilities
  (`STEWARDSHIP_EDITOR`). A team that cannot be read is reported as `[#207]`.

See [Team and responsibilities](../mapping.md#team-and-responsibilities) for the full behaviour.

## Performance and Processing

### Asynchronous Processing

Configure processing behavior for large data product descriptors:

```yaml
blindata:
  enableAsync: false  # Default: false
```

**Purpose**: When enabled, the observer will use the asynchronous endpoints of the Blindata API. This allows processing
of large data product descriptors without failing due to connection timeouts.

**When to enable**:

- Processing large data product descriptors
- Experiencing timeout issues
- Working with complex metadata structures

## Issue Management

### Policy Management

Configure how issue policies are handled:

```yaml
blindata:
  issueManagement:
    policies:
      active: true  # Default: true
```

**Purpose**: Controls the active state of issue policies uploaded to Blindata. When set to `false`, all issue policies
that are uploaded to Blindata are set to disabled.

**Use cases**:

- Temporarily disable all policies during maintenance
- Control policy activation based on environment
- Manage policy lifecycle

## Quality Probes Upload

Configure how the `PROBES_UPLOAD` use case resolves Blindata Agent connection names from data product ports:

```yaml
blindata:
  probesUpload:
    connectionNamePropertyKey: x-blindataConnectionName  # Default
```

**Purpose**: When `PROBES_UPLOAD` is active on an event handler (included by default for `DATA_PRODUCT_VERSION_CREATED`, same pattern as `QUALITY_UPLOAD`), library/sql ODCS quality rules are materialized as Blindata CONTRACT_RULE probes **only on ports that declare a Blindata probe connection name**. Presence of that property is the per-port opt-in; omitting it skips probe upload for that port's library/sql rules (KQIs via `QUALITY_UPLOAD` are unaffected) and does not block publish. Agent connection setup and scheduling remain manual in Blindata. Remove `PROBES_UPLOAD` from `activeUseCases` to disable upload and the related validator checks.

**Notes**:

- Only `library` and `sql` contract rules become probes; legacy `scoreStrategy` rules are skipped.
- Declared connection names that are unknown to Blindata, or connections without a type, fail validation (validator dry-run) and block publish; no partial probe writes occur.
- Missing or blank connection names are treated as opt-out: those library/sql rules are skipped with an info log and do not fail validation.
- The validator enforces connection existence/type only when `PROBES_UPLOAD` is listed in the active use cases of at least one event handler and the port opts in with a connection name.
- Probe project name is stable and follows the Quality Suite code convention (`{domain} - {name}`); mutable
  `displayName` is not used.

## Configuration Parameters Reference

| Parameter                                | Type    | Default                 | Required | Description                        |
|------------------------------------------|---------|-------------------------|----------|------------------------------------|
| `roleUuid`                               | String  | -                       | No       | Role identifier for stewardship    |
| `systemNameRegex`                        | String  | `(?<=:).+`              | No       | Full match on `promises.platform` for `system.name` |
| `systemTechnologyRegex`                  | String  | `[^:]*`                 | No       | Full match on `promises.platform` for `system.technology` |
| `dependsOnSystemNameRegex`               | String  | `blindata:systems:(.+)` | No       | `dependsOn` / `x-dependsOn` only; first capture group |
| `enableAsync`                            | Boolean | `false`                 | No       | Enable async processing            |
| `dataProducts.assetsCleanup`             | Boolean | `false`                 | No       | Enable assets cleanup              |
| `dataProducts.additionalPropertiesRegex` | String  | `\\bx-([\\S]+)`         | No       | Regex for additional properties    |
| `dataProducts.domainTeamInheritance`     | String  | `OFF`                   | No       | Domain team inheritance mode: `OFF`, `IF_MISSING`, `ALWAYS` |
| `dataProducts.missingDomainBlocksPublication` | Boolean | `false`            | No       | When `domainTeamInheritance` is not `OFF`, a domain that cannot be found fails validation |
| `dataProducts.roleMapping`               | Map     | `{}`                    | No       | Descriptor team member role → stewardship role UUID |
| `dataProducts.roleMatchByName`           | Boolean | `true`                  | No       | Resolve an unmapped member role to the stewardship role with the same name |
| `dataProducts.timeZone`                  | String  | `""` (JVM default zone) | No       | Time zone id of the team members' `dateIn` / `dateOut` (exclusive) days; invalid → startup fails |
| `issueManagement.policies.active`        | Boolean | `true`                  | No       | Enable issue policies              |
| `probesUpload.connectionNamePropertyKey` | String  | `x-blindataConnectionName` | No    | Port property key for probe connection name |

## Complete Configuration Example

```yaml
blindata:

  # promises.platform → system name / technology (entire match; not the API schema)
  systemNameRegex: "(?<=:).+"             # default; Snowflake:SALES_DW → system.name SALES_DW
  systemTechnologyRegex: "[^:]*"          # default; Snowflake:SALES_DW → system.technology Snowflake
  dependsOnSystemNameRegex: "blindata:systems:(.+)"  # dependsOn / x-dependsOn only; uses the capture group

  # Performance
  enableAsync: false

  # Data Product Management
  dataProducts:
    assetsCleanup: true
    additionalPropertiesRegex: "\\bx-([\\S]+)"
    domainTeamInheritance: "OFF"
    missingDomainBlocksPublication: false
    roleMapping: {}
    roleMatchByName: true
    timeZone: ""                          # JVM default zone

  # Issue Management
  issueManagement:
    policies:
      active: true
```

**Notes**:

- `systemNameRegex` and `systemTechnologyRegex` default to `(?<=:).+` and `[^:]*` and both apply to `promises.platform`, so `Snowflake:SALES_DW` becomes name `SALES_DW` and technology `Snowflake`. Set `systemNameRegex: ".*"` to keep the whole value as the name, as before 2.5.0.
- `dependsOnSystemNameRegex` applies to `dependsOn` / `x-dependsOn`, not to `promises.platform`.
- Performance settings should be adjusted based on your data product size and complexity
- Issue management settings control policy behavior across the platform 