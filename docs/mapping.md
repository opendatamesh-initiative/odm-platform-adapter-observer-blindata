# Mapping Data Product Descriptor into Blindata

This document describes how Open Data Mesh (ODM) data product descriptors are mapped into Blindata components, ensuring
seamless integration between descriptor structures and the Blindata environment.

<!-- TOC -->

* [Mapping Data Product Descriptor into Blindata](#mapping-data-product-descriptor-into-blindata)
    * [Overview](#overview)
    * [DataProductVersion.Info](#dataproductversioninfo)
        * [Team and responsibilities](#team-and-responsibilities)
    * [Ports](#ports)
        * [Input port dependency](#input-port-dependency)
    * [Additional Properties](#additional-properties)
        * [Extension fields matched by the regex](#extension-fields-matched-by-the-regex)
        * [Schema annotations](#schema-annotations)
        * [Additional properties example](#additional-properties-example)
    * [Promises.Platform](#promisesplatform)
        * [Defaults and extraction rules](#defaults-and-extraction-rules)
        * [Worked example](#worked-example)
        * [Difference from input-port dependsOn](#difference-from-input-port-dependson)
    * [General Schema Annotations](#general-schema-annotations)
        * [Entities](#entities)
        * [Fields](#fields)
    * [Promises.Api.Definition: Specifications mapping in Blindata](#promisesapidefinition-specifications-mapping-in-blindata)
        * [Data Store Api](#data-store-api)
            * [From JSONSchema to Physical Entities](#from-jsonschema-to-physical-entities)
            * [From JSONSchema to Physical Field](#from-jsonschema-to-physical-field)
            * [From JSONSchema to Blindata Quality Checks](#from-jsonschema-to-blindata-quality-checks)
                * [Quality Suites](#quality-suites)
                * [Quality Checks](#quality-checks)
                * [Quality Probes](#quality-probes)
                * [Issue Policies](#issue-policies)
                * [Issue Campaigns](#issue-campaigns)
        * [AsyncApi](#asyncapi)
            * [From Avro to Physical Fields](#from-avro-to-physical-fields)
            * [From Json Schema to Physical Fields](#from-json-schema-to-physical-fields)
    * [Semantic Linking](#semantic-linking)
        * [How concepts are linked to the table](#how-concepts-are-linked-to-the-table)
        * [Simple Example](#simple-example)
        * [Using Cross Relations](#using-cross-relations)
        * [Using Inverse Relations](#using-inverse-relations)
        * [Using Nested Relations](#using-nested-relations)
        * [Cross-Namespace Relations](#cross-namespace-relations)
        * [Complete Example: Customer Payment System](#complete-example-customer-payment-system)
        * [Full example: table definition with semantics](#full-example-table-definition-with-semantics)
* [Examples](#examples)
    * [Datastore Api Example](#datastore-api-example)
    * [Async Api](#async-api)
        * [Raw Port Async Api V3](#raw-port-async-api-v3)
        * [Raw Port Async Api V2](#raw-port-async-api-v2)
        * [Entities Async Api V3](#entities-async-api-v3)
        * [Entities Async Api V2](#entities-async-api-v2)

<!-- TOC -->

## Overview

When a data product descriptor is processed, the following Blindata components are created:

- **Data Products** (and their Ports)
- **Systems**
- **Physical Entities**
- **Physical Fields**

This mapping ensures that all data structures and their components are accurately represented and can be monitored or
managed within Blindata.

## DataProductVersion.Info

The `info` section of the data product descriptor is mapped into Blindata Data Product.

| Descriptor field                                   | Blindata field                     | Mandatory | Notes                                                                                                               |
|----------------------------------------------------|------------------------------------|-----------|---------------------------------------------------------------------------------------------------------------------|
| `info.name`                                        | `dataProduct.name`                 | ✔️        | If empty, we extract a name from                                                                                    |
| `info.displayName`                                 | `dataProduct.displayName`          | ️         | Defaults to `name` if not provided                                                                                  |
| `info.domain`                                      | `dataProduct.domain`               | ✔️        |                                                                                                                     |
| `info.fullyQualifiedName`                          | `dataProduct.identifier`           | ✔️        |                                                                                                                     |
| `info.version`                                     | `dataProduct.version`              | ️         | Defaults to `"0.0.0"` `productStatus="DRAFT"` if missing                                                            |
| `info.description`                                 | `dataProduct.description`          |           |                                                                                                                     |
| `info.x-productType`                               | `dataProduct.productType`          |           | Only textual values; others are logged and skipped                                                                  |
| `info.team.id` (DPDS 1.1)                          | `dataProduct.teamCode`             |           | The Blindata team code, no mapping. Set only if the team exists on Blindata, else `[#207]` and the team is unchanged. Applied before domain team inheritance. See [Team and responsibilities](#team-and-responsibilities) |
| Blindata domain team (looked up by `info.domain`)   | `dataProduct.teamCode`             |           | Applied according to `blindata.dataProducts.domainTeamInheritance`; never cleared; stored team preserved on update |
| `info.owner.id`                                    | stewardship responsibility         | ✔️        | User with the `blindata.roleUuid` role, unless the owner is listed in `info.team.members` |
| `info.team.members[]` (DPDS 1.1)                   | stewardship responsibilities       |           | One responsibility per member: `username` → user, `role` → stewardship role, `dateIn` → `startDate`, `dateOut` → `endDate`. See [Team and responsibilities](#team-and-responsibilities) |
| `info.contactPoints`                               | `dataProduct.additionalProperties` |           | Serialized as JSON and stored under the fixed key `contactPoints` in `additionalProperties`.                        |
| `info._model extension properties matching regex_` | `dataProduct.additionalProperties` |           | Keys matching the configured regex on the application properties `blindata.dataProducts.additionalPropertiesRegex`. |

### Team and responsibilities

DPDS 1.1.0 adds an optional `info.team` object (same structure as the ODCS / ODPS `team`). `info.owner` is unchanged
and still required.

```yaml
info:
  owner:
    id: john.doe@company.com
  team:
    id: sales-analytics            # Blindata team code
    name: Sales Analytics          # display only, not mapped
    members:
      - username: jane.smith@company.com
        role: data steward
        dateIn: 2026-01-10
      - username: alex.brown@company.com
        role: technical owner
        dateOut: 2026-06-30
```

| Descriptor field                         | Blindata                                   | Behaviour                                                                                                                                          |
|------------------------------------------|--------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------|
| `team.id`                                | `dataProduct.teamCode`                     | Looked up with `GET /api/v1/teams/{code}`. Found: set, before domain team inheritance (`IF_MISSING` keeps it, `ALWAYS` replaces it with the domain team). Not found: `[#207]`, team unchanged (on update, the stored team). No `team`: as before. |
| `members[].username`                     | responsibility user                        | Looked up as `owner.id`. Unknown user: `[#76]`, member skipped.                                                                                   |
| `members[].role`                         | responsibility stewardship role            | See role resolution below. No role: `[#208]`; unresolved: `[#209]`; member skipped. The owner's entries fall back to the `blindata.roleUuid` role instead (see below). |
| `members[].dateIn`                       | `startDate`                                | `YYYY-MM-DD`, start of that day in `blindata.dataProducts.timeZone` (default: the JVM zone). Defaults to now. Invalid date: `[#210]`, member skipped. |
| `members[].dateOut`                      | `endDate`                                  | `YYYY-MM-DD`, exclusive: the first day the member is no longer on the team. `endDate` is the start of that day in `blindata.dataProducts.timeZone`. Closes the responsibility (see below). With a `dateIn`, it must be after it: equal (an empty membership) or earlier gives `[#210]`, member skipped. |
| `owner`                                  | responsibility with the `blindata.roleUuid` role | Implicit member with no dates, as before (`[#76]`, `[#77]`), unless one of its member entries still open ends up on the `blindata.roleUuid` role (see below). |
| `team.name`, `team.description`, `members[].name`, `replacedByUsername`, `description`, tags, custom properties | — | Not mapped. |

**Role resolution** (each descriptor role, case-insensitive):

1. `blindata.dataProducts.roleMapping`: the stewardship role UUID mapped to the role. Keys are compared ignoring case
   and every character other than letters, digits, `-` and `.`, so `data steward`, `Data Steward` and `datasteward`
   are the same key.
2. Otherwise, when `blindata.dataProducts.roleMatchByName` is `true` (default), the stewardship role whose name equals
   the role (`GET /api/v1/stewardship/roles?search=`). Among roles with the same name, one that can be assigned to data
   products (`resources` contains `DATA_PRODUCT`) is chosen; roles that cannot are ignored.
3. Otherwise `[#209]`.

**The owner in `members`** (`username` equal to `owner.id`, case-insensitive):

- An entry whose role is missing or unresolved (no mapping, no stewardship role with that name, mapped role not
  found, or not assignable to data products) gets the `blindata.roleUuid` role with that entry's `dateIn` / `dateOut`,
  logged at info level, with no `[#208]` / `[#209]`. This is the case of `role: owner` written by the CLI template
  with the default empty `roleMapping`. The fallback applies to the owner only: other members with the same role still
  get `[#209]`.
- The implicit owner responsibility is skipped only when one of the owner's entries ends up on the
  `blindata.roleUuid` role (resolved or by the fallback) **and** is still open: no `dateOut`, or a `dateOut` not
  reached yet. An ended entry (past `dateOut`) is reconciled as usual, so its responsibility is closed, and the current
  owner then gets the implicit one (from now, no end date). An entry skipped with `[#210]` (invalid dates) does not
  count either. An owner listed only with other roles that resolve (e.g. `Data Steward`) gets those responsibilities
  **and** the implicit one.

**Reconciliation** for each member and the implicit owner, per user **and** role (responsibilities of the same user with
other roles are not considered). A responsibility is active when it has no end date or ends in the future. Dates are
days in `blindata.dataProducts.timeZone` (default: the JVM zone); `dateOut` is exclusive, so a member with
`dateOut: 2026-06-30` is ended from 2026-06-30 00:00 in that zone and "in the past" means on or after that instant.

| Descriptor                              | Active responsibility on Blindata | Result                                                    |
|-----------------------------------------|-----------------------------------|-----------------------------------------------------------|
| no `dateOut`                            | none                              | created, `startDate` = `dateIn` or now                    |
| no `dateOut`                            | yes                               | kept unchanged                                            |
| `dateOut` set                           | yes, started on or before `dateOut` | `endDate` set to `dateOut` (`PUT /api/v1/stewardship/responsibilities/{sequenceId}`) |
| `dateOut` in the future                 | none                              | created with `startDate` = `dateIn` or now and `endDate` = `dateOut` |
| `dateOut` in the past                   | none                              | nothing                                                   |

When there is no active responsibility but an ended one starts at the same instant as `dateIn` (the same day in
`blindata.dataProducts.timeZone`), that one is reused instead of creating an overlapping one: with no `dateOut` it is
reopened (`endDate` removed), with a `dateOut` later than its `endDate` it is extended to `dateOut` (also when that
`dateOut` is in the past), with the same or an earlier `dateOut` it is left as is. Both are a
`PUT /api/v1/stewardship/responsibilities/{sequenceId}`, logged at info level. Without a `dateIn` (and for the implicit
owner) nothing is reopened: a new responsibility starting now is created as in the table. The lookup
(`GET /api/v1/stewardship/responsibilities` by user, role and data product) returns ended responsibilities too.

The observer is add-only: it never deletes a responsibility and never closes one because its user is no longer in the
descriptor. To remove someone, set `dateOut`, or close the responsibility in Blindata. Removing a `dateOut` (or moving
it later) reopens or extends the closed responsibility that starts on the member's `dateIn`; without a `dateIn` a new
responsibility is created from now.

Quality issues are unchanged: when a check has no `issueOwner`, the assignee is `info.owner.id`.

### Additional Property: Contact Points

The **contactPoints** defined in the ODM Data Product Descriptor are always loaded into Blindata
as an **additional property** of Blindata Data Product with the fixed name `contactPoints`.  
The list of contact points is serialized as JSON and stored as a string.

Example:
```json
{
  "name": "contactPoints",
  "value": "[{\"name\":\"Data Steward\",\"email\":\"steward@example.com\"}]"
}
```
Example domain configuration for the contactPoints custom property:
Example:
```json
{
  "columns": [
    {"name": "name", "label": "Name"},
    {"name": "description", "label": "Description"},
    {"name": "channel", "label": "Channel"},
    {"name": "address", "label": "Address"}
  ]
}
```
- **name**: Technical identifier for the column (used internally by the system)
- **label**: Display name shown to users in the interface (human-readable column header)

## Ports

Each entry in a `ports[]` array is mapped into a Blindata Data Product Port.

| Descriptor field                                                 | Blindata field                                       | Mandatory | Notes                                                                                                                     |
|------------------------------------------------------------------|------------------------------------------------------|-----------|---------------------------------------------------------------------------------------------------------------------------|
| `ports[].fullyQualifiedName`                                     | `port.identifier`                                    | ✔️        |                                                                                                                           |
| `ports[].name`                                                   | `port.name`                                          | ✔️        |                                                                                                                           |
| `ports[].displayName`                                            | `port.displayName`                                   |           |                                                                                                                           |
| `ports[].version`                                                | `port.version`                                       |           |                                                                                                                           |
| `ports[].description`                                            | `port.description`                                   |           |                                                                                                                           |
| `ports[].promises.servicesType`                                  | `port.servicesType`                                  |           |                                                                                                                           |
| `ports[].promises.slo.description`                               | additional property `sloDescription`                 |           | Extracted into `port.additionalProperties`                                                                                |
| `ports[].promises.deprecationPolicy.description`                 | additional property `deprecationPolicy`              |           | Extracted into `port.additionalProperties`                                                                                |
| _Port‐extension properties matching regex_                       | `port.additionalProperties`                          |           | Keys matching the configured regex (`blindata.dataProducts.additionalPropertiesRegex`) are extracted                      |
| `ports[].additionalProperties["dependsOn"]` or `["x-dependsOn"]` | `port.dependsOnSystem` or `port.dependsOnIdentifier` |           | Resolves to a system dependency if found, otherwise sets identifier directly. Prioritizes `dependsOn` over `x-dependsOn`. |

### Input port dependency

To map an external dependency for an InputPort, version 1.0.0 of the data product descriptor specification should be
extended with the ```x-dependsOn``` field. For versions > 1.0.0 it is possible to use the ```dependsOn``` field.

**Dependencies on Other Data Product Ports**
To define dependencies on another data product port, the `x-dependsOn` or `dependsOn` field must include a single string
representing
the fully qualified name (FQN) of the target data product port. This value will be uploaded to Blindata as the
dependsOnIdentifier.
It plays a critical role in resolving data product dependencies and reconstructing data lineage at the data product
level.

**Dependencies on Blindata Systems**
To map dependencies to systems in Blindata, the `x-dependsOn` or `dependsOn` field must contain a single string
comprising a prefix and the Blindata system name.
This format helps distinguish system dependencies from input port dependencies.
The application extracts the system name from the combined string using the regex specified in the
`blindata.dependsOnSystemNameRegex` property.
The default is `blindata:systems:(.+)`. When that pattern has a capturing group, the first group is the system name;
otherwise the entire match is used. This property is not applied to `promises.platform`. Platform system name and
technology are mapped separately; see [Promises.Platform](#promisesplatform).

## Additional Properties

Additional properties are the name/value pairs shown on a Blindata object next to its standard fields. The observer fills
them from two kinds of descriptor content:

1. **Extension fields**: keys that are not part of the descriptor model, selected and renamed by a configurable regex.
2. **Known fields and schema annotations**: a fixed list of fields that have no dedicated Blindata field, always mapped
   under a fixed name. The regex does not apply to them.

| Descriptor object                                       | Blindata object | Extension fields (regex) | Fixed names                                                 |
|---------------------------------------------------------|-----------------|--------------------------|-------------------------------------------------------------|
| `info`                                                  | Data product    | ✔️                       | `contactPoints`                                             |
| `ports[]` (input and output ports)                      | Port            | ✔️                       | `sloDescription`, `deprecationPolicy`                       |
| `schema.tables[n].definition` (Datastore API)           | Physical entity | ✔️                       | See [Schema annotations](#schema-annotations)               |
| `schema.tables[n].definition.properties.<key>` (Datastore API) | Physical field | ✔️                 | See [Schema annotations](#schema-annotations)               |
| Message payload properties (Async API, JSON Schema)      | Physical field  | - (every extra key, name unchanged) | `REQUIRED`                                       |
| `quality[].customProperties` and `issuePolicies[]`      | Quality check, issue template | - (fixed prefix `blindataCustomProp-`) | See [Quality Checks](#quality-checks) and [Issue Policies](#issue-policies) |

### Extension fields matched by the regex

One regex, `blindata.dataProducts.additionalPropertiesRegex`, is used at the four levels marked ✔️ above. The default is
`\bx-([\S]+)`. For each extension key of the object:

1. The regex is searched in the key. A key that does not match is ignored.
2. The **first capture group** becomes the additional property name, so the regex must contain one. With the default,
   `x-costCenter` becomes `costCenter`.
3. The value is converted as follows:

| Value in the descriptor | Additional properties created                                  |
|-------------------------|----------------------------------------------------------------|
| String                  | One, with the text as is                                       |
| Number, boolean, object | One, with the JSON text (for example `42`, `true`, `{"a":1}`)  |
| Array                   | One per element, all with the same name                        |

Notes:

- The regex only sees keys that are not part of the model. Matching it against a known field such as `displayName` has no
  effect.
- In `info`, keys starting with `x-productType` are skipped: `x-productType` sets `dataProduct.productType`.
- With the default regex, an input port's `x-dependsOn` also matches, so it creates a `dependsOn` additional property as
  well as the [dependency](#input-port-dependency). `dependsOn` without the prefix does not.
- An empty regex turns the extraction off. An invalid regex is logged as a warning and no extension field is extracted.

Configuration key:
[Additional Properties Extraction](configuration/blindata-configurations.md#additional-properties-extraction).

### Schema annotations

In a Datastore API table definition, these annotations are always stored as additional properties, when present:

| Level           | Annotations stored under the same name                                                                 | Annotations stored under another name |
|-----------------|--------------------------------------------------------------------------------------------------------|---------------------------------------|
| Physical entity | `status`, `tags`, `domain`, `contactPoints`, `scope`, `externalDocs`                                   | -                                     |
| Physical field  | `displayName`, `summary`, `status`, `tags`, `externalDocs`, `classificationLevel`, `isClassified`, `pattern`, `format`, `default`, `enum`, `contentEncoding`, `contentMediaType`, `minLength`, `maxLength`, `precision`, `scale`, `minimum`, `maximum`, `exclusiveMinimum`, `exclusiveMaximum`, `isUnique`, `isNullable`, `readOnly`, `writeOnly`, `partitionKeyPosition`, `clusterKeyPosition` | `required` → `isRequired`, `partitionStatus` → `isPartitionStatus`, `clusterStatus` → `isClusterStatus` |

`tags` and `enum` create one additional property per element. Negative numbers are not stored.

To store anything else on a table or a column, add an extension field that matches the regex.

### Additional properties example

With the default regex, this fragment:

```json
{
  "info": {
    "name": "customerPayments",
    "x-productType": "sourceAligned",
    "x-costCenter": "CC-042",
    "x-consumers": ["finance", "marketing"]
  },
  "interfaceComponents": {
    "outputPorts": [
      {
        "name": "payments",
        "x-refresh": { "frequency": "daily" },
        "promises": {
          "api": {
            "specification": "datastoreapi",
            "specificationVersion": "1.0.0",
            "definition": {
              "datastoreapi": "1.0.0",
              "schema": {
                "tables": [
                  {
                    "specification": "json-schema",
                    "specificationVersion": "1",
                    "definition": {
                      "name": "customer_payments",
                      "status": "ACTIVE",
                      "x-retentionDays": 365,
                      "properties": {
                        "email": {
                          "name": "email",
                          "isNullable": false,
                          "tags": ["pii", "contact"],
                          "x-masking": "hash",
                          "sourceColumn": "EMAIL_ADDR"
                        }
                      }
                    }
                  }
                ]
              }
            }
          }
        }
      }
    ]
  }
}
```

creates these additional properties:

| Blindata object                     | Additional properties                                                             |
|-------------------------------------|-----------------------------------------------------------------------------------|
| Data product `customerPayments`     | `costCenter` = `CC-042`, `consumers` = `finance`, `consumers` = `marketing`       |
| Port `payments`                     | `refresh` = `{"frequency":"daily"}`                                               |
| Physical entity `customer_payments` | `status` = `ACTIVE`, `retentionDays` = `365`                                      |
| Physical field `email`              | `isNullable` = `false`, `tags` = `pii`, `tags` = `contact`, `masking` = `hash`    |

`x-productType` sets the product type instead, and `sourceColumn` is ignored because it does not match the regex.

## Promises.Platform

`ports[].promises.platform` is the only descriptor field used to fill the Blindata system that physical assets of that
port are attached to. Both regexes below are applied to that string. They are not applied to the API schema.

| Data product descriptor field | Blindata field       | Mandatory | Notes                                                                                                                                                          |
|-------------------------------|----------------------|-----------|----------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `promises.platform`           | `system.name`        | -         | Entire match of `blindata.systemNameRegex`. If that regex is blank or does not match, the whole `promises.platform` value is used.                            |
| `promises.platform`           | `system.technology`  | -         | Entire match of `blindata.systemTechnologyRegex`. If that regex is blank or does not match, `technology` is left unset.                                       |

Only `name` and `technology` are set from `promises.platform`. If the port has no `promises.platform` value, both stay
unset and the observer logs warning `[#8]`.

### Defaults and extraction rules

Defaults from `src/main/resources/application.yml`:

| Property                             | Default                   | Source field                         | Blindata field              |
|--------------------------------------|---------------------------|--------------------------------------|-----------------------------|
| `blindata.systemNameRegex`           | `(?<=:).+`                | `promises.platform`                  | `system.name`               |
| `blindata.systemTechnologyRegex`     | `[^:]*`                   | `promises.platform`                  | `system.technology`         |
| `blindata.dependsOnSystemNameRegex`  | `blindata:systems:(.+)`   | `dependsOn` or `x-dependsOn` only    | `port.dependsOnSystem.name` |

`dependsOnSystemNameRegex` is a third, separate key. It does not participate in platform mapping. See
[Difference from input-port dependsOn](#difference-from-input-port-dependson).

`systemNameRegex` and `systemTechnologyRegex` each run independently on the same `promises.platform` value
(`DataProductPortAssetAnalyzer`). The stored text is the entire match (`Matcher.group(0)`). Capturing groups are
ignored. A pattern such as `system:(.+)` therefore keeps the prefix: on `system:SALES_DW` the name is `system:SALES_DW`,
not `SALES_DW`.

With the defaults, `[^:]*` is the text before the first `:`, and `(?<=:).+` is the text after it. When the name regex
does not match (no colon, or nothing after the first colon) the name falls back to the whole platform string, so a
value with no colon yields the same string for both fields. A value that starts with `:` yields an empty technology.

### Worked example

Descriptor fragment:

```json
{
  "name": "sales",
  "fullyQualifiedName": "urn:dpds:com.example:dataproducts:sales:1.0.0:outputports:sales",
  "promises": {
    "platform": "Snowflake:SALES_DW"
  }
}
```

Shipped defaults (`systemNameRegex: "(?<=:).+"`, `systemTechnologyRegex: "[^:]*"`) produce:

| Blindata field       | Value        | Why                                                                  |
|----------------------|--------------|----------------------------------------------------------------------|
| `system.technology`  | `Snowflake`  | Default `[^:]*` matches the text before the first `:`.              |
| `system.name`        | `SALES_DW`   | Default `(?<=:).+` matches the text after the first `:`.            |

Expected Blindata system with those defaults:

```json
{
  "name": "SALES_DW",
  "technology": "Snowflake"
}
```

This is the `Technology:SystemName` shape the Blindata Builder writes in `promises.platform`.

How the default name regex handles other values:

| `promises.platform`            | `system.name`                 | `system.technology` |
|--------------------------------|-------------------------------|---------------------|
| `Snowflake:SALES_DW`           | `SALES_DW`                    | `Snowflake`         |
| `SALES_DW` (no colon)          | `SALES_DW` (fallback)         | `SALES_DW`          |
| `Snowflake:` (empty name)      | `Snowflake:` (fallback)       | `Snowflake`         |
| `BigQuery:project:dataset`     | `project:dataset`             | `BigQuery`          |
| `westeurope.azure::postgres`   | `:postgres`                   | `westeurope.azure`  |

The regex ends in `.+`, not `.*`, on purpose: `(?<=:).*` matches an empty string on `Snowflake:` and would create a
system with a blank name, while `(?<=:).+` does not match and falls back to the whole value. Use `(?<=:)[^:]*$` when
the name must be only the last colon-separated segment.

Before 2.5.0 the default was `systemNameRegex: ".*"`, which stores the whole value (`Snowflake:SALES_DW`) as the
system name. Set it explicitly to keep that behaviour:

```yaml
blindata:
  systemNameRegex: ".*"   # whole promises.platform as system.name (default before 2.5.0)
```

Configuration keys and further examples:
[System Name and Technology Extraction](configuration/blindata-configurations.md#system-name-and-technology-extraction).

### Difference from input-port dependsOn

`promises.platform` creates the system that the port's physical assets belong to. Input-port `dependsOn` /
`x-dependsOn` is a different field and does not change that system.

|                        | Platform system                                      | Input-port dependency                                      |
|------------------------|------------------------------------------------------|------------------------------------------------------------|
| Descriptor field       | `promises.platform`                                  | `dependsOn`, or `x-dependsOn` on descriptor 1.0.0          |
| Config key             | `systemNameRegex` and `systemTechnologyRegex`        | `dependsOnSystemNameRegex` only                            |
| Default                | `.*` and `[^:]*`                                     | `blindata:systems:(.+)`                                    |
| What is kept           | Entire match of each regex                           | First capturing group when one exists, else the entire match |
| Blindata result        | `system.name` and `system.technology` on port assets | `port.dependsOnSystem`, or `port.dependsOnIdentifier` if the regex does not match |

Example: `dependsOn: "blindata:systems:SALES_DW"` resolves system name `SALES_DW` through the capturing group. A port
fully qualified name that does not match `dependsOnSystemNameRegex` is stored as `dependsOnIdentifier` instead. Neither
path reads `promises.platform`. See [Input port dependency](#input-port-dependency).

## General Schema Annotations

General schema annotations can be used to enrich schemas declarations with additional metadata information.
These annotations are independent form specifications and schema formats and are used to improve the understanding and
usability of
data structures.

### Entities

Entities annotations help to describe the general characteristics and metadata of a data structure. In the table below
there's a list of annotations each one have a detailed description, its requirement status, and support for JSONSchema
and Avro.

| Property        | Required | Description                                                                                                                              | JSONSchema Supported | Avro Supported |
|-----------------|----------|------------------------------------------------------------------------------------------------------------------------------------------|----------------------|----------------|
| `id`            | No       | The identifier of the schema item.                                                                                                       | -                    | -              |
| `name`          | No       | The name of the item.                                                                                                                    | ✔️                   | -              |
| `kind`          | No       | The entity structure archetype (e.g., tabular, event, etc.).                                                                             | ✔️                   | -              |
| `displayName`   | No       | The human-readable name of the item. It should be used by frontend tools to visualize the data item's name instead of the name property. | ✔️                   | -              |
| `summary`       | No       | A brief summary of the item.                                                                                                             | ✔️                   | -              |
| `description`   | No       | The item description. CommonMark syntax may be used for rich text representation.                                                        | ✔️                   | -              |
| `physicalType`  | No       | For entities: TABLE, VIEW, etc.                                                                                                          | ✔️                   | -              |
| `comments`      | No       | The comment annotation for adding comments to a schema. Its value must always be a string.                                               | ✔️                   | -              |
| `examples`      | No       | An array of examples for the item.                                                                                                       | ✔️                   | -              |
| `status`        | No       | The status of the item. Possible values include `testing`, `production`, or `staging`.                                                   | ✔️                   | -              |
| `tags`          | No       | A set of tags for categorizing the entity.                                                                                               | ✔️                   | -              |
| `externalDocs`  | No       | An array of links to reference external documentation.                                                                                   | ✔️                   | -              |
| `owner`         | No       | The owner of the entity schema. If the schema is not shared, it is the owner of the data product that defines the schema.                | ✔️                   | -              |
| `domain`        | No       | The domain to which the entity described by the schema belongs.                                                                          | ✔️                   | -              |
| `contactPoints` | No       | A collection of contact information for the given entity schema.                                                                         | ✔️                   | -              |
| `identifier`    | No       | An array of the entity's fields that compose its identifier (PK).                                                                        | ✔️                   | -              |
| `unique`        | No       | Indicates if the entity's identifier is unique.                                                                                          | ✔️                   | -              |

### Fields

Fields annotations help to describe the general characteristics and metadata of a data structure. In the table below
there's a list of annotations each one have a detailed description, its requirement status, and support for JSONSchema
and Avro.

| Property               | Required | Description                                                                                                                              | JSONSchema Supported | Avro Supported |
|------------------------|----------|------------------------------------------------------------------------------------------------------------------------------------------|----------------------|----------------|
| `id`                   | No       | The identifier of the schema item.                                                                                                       | -                    | -              |
| `name`                 | No       | The name of the item.                                                                                                                    | ✔️                   | -              |
| `kind`                 | No       | The field structure archetype (e.g., attribute, measure, etc.).                                                                          | ✔️                   | -              |
| `required`             | No       | Specifies if a field is required.                                                                                                        | ✔️                   | -              |
| `displayName`          | No       | The human-readable name of the item. It should be used by frontend tools to visualize the data item's name instead of the name property. | ✔️                   | -              |
| `summary`              | No       | A brief summary of the item.                                                                                                             | ✔️                   | -              |
| `description`          | No       | The item description. CommonMark syntax may be used for rich text representation.                                                        | ✔️                   | -              |
| `physicalType`         | No       | The physical type of the field (e.g., VARCHAR, TINYINT, etc.).                                                                           | ✔️                   | -              |
| `comments`             | No       | The comment annotation for adding comments to a schema. Its value must always be a string.                                               | ✔️                   | -              |
| `examples`             | No       | An array of examples for the item.                                                                                                       | ✔️                   | -              |
| `status`               | No       | The status of the item. Possible values include `testing`, `production`, or `staging`.                                                   | ✔️                   | -              |
| `tags`                 | No       | A set of tags for categorizing the field.                                                                                                | ✔️                   | -              |
| `externalDocs`         | No       | An array of links to reference external documentation.                                                                                   | ✔️                   | -              |
| `default`              | No       | The default value of the field, if any.                                                                                                  | ✔️                   | -              |
| `partitionStatus`      | No       | Indicates if the column is partitioned; possible values are true and false.                                                              | ✔️                   | -              |
| `partitionKeyPosition` | No       | The position of the partition column if the column is used for partitioning. Starts from 1.                                              | ✔️                   | -              |
| `clusterStatus`        | No       | Indicates if the column is clustered; possible values are true and false.                                                                | ✔️                   | -              |
| `clusterKeyPosition`   | No       | The position of the cluster column if the column is used for clustering.                                                                 | ✔️                   | -              |
| `readOnly`             | No       | Indicates that a value should not be modified.                                                                                           | ✔️                   | -              |
| `writeOnly`            | No       | Indicates that a value may be set, but will remain hidden.                                                                               | ✔️                   | -              |
| `isClassified`         | No       | Indicates if the field is classified.                                                                                                    | ✔️                   | -              |
| `classificationLevel`  | No       | The classification level of the field.                                                                                                   | ✔️                   | -              |
| `isUnique`             | No       | Indicates if the field value is unique.                                                                                                  | ✔️                   | -              |
| `isNullable`           | No       | Indicates if the field can be null.                                                                                                      | ✔️                   | -              |
| `pattern`              | No       | A regular expression to restrict a string field.                                                                                         | ✔️                   | -              |
| `format`               | No       | Allows for basic syntactic identification of certain kinds of string values (e.g., email, hostname, uuid, etc.).                         | ✔️                   | -              |
| `enum`                 | No       | Restricts the value of a field to a fixed set of values. It must be an array with at least one element, where each element is unique.    | ✔️                   | -              |
| `minLength`            | No       | Constrains the minimum length of a string field.                                                                                         | ✔️                   | -              |
| `maxLength`            | No       | Constrains the maximum length of a string field.                                                                                         | ✔️                   | -              |
| `contentEncoding`      | No       | The content encoding of the field.                                                                                                       | ✔️                   | -              |
| `contentMediaType`     | No       | The content media type of the field.                                                                                                     | ✔️                   | -              |
| `precision`            | No       | The precision of a numeric field.                                                                                                        | ✔️                   | -              |
| `scale`                | No       | The scale of a numeric field.                                                                                                            | ✔️                   | -              |
| `encoding`             | No       | The encoding type of the field.                                                                                                          | ✔️                   | -              |
| `minimum`              | No       | The minimum value of a numeric field.                                                                                                    | ✔️                   | -              |
| `exclusiveMinimum`     | No       | Specifies if the minimum value is exclusive.                                                                                             | ✔️                   | -              |
| `maximum`              | No       | The maximum value of a numeric field.                                                                                                    | ✔️                   | -              |
| `exclusiveMaximum`     | No       | Specifies if the maximum value is exclusive.                                                                                             | ✔️                   | -              |

## Promises.Api.Definition: Specifications mapping in Blindata

The observer supports the use of two specifications: `Datastore API` and `Async API`.
For Datastore API, the supported format for declaring entities is the `Standard Definition Object`.
For Async API the supported schema formats for the message payload are `AVRO` and `JSON SCHEMA`.

### Data Store Api

The Data Store API Specification (DSAS) defines a standard, language-agnostic interface to a Data API which allows both
humans and computers to understand how to establish a connection and query a database service managing tabular data
without access to source code, documentation, or through network traffic inspection. When properly defined, a consumer
can understand and interact with the remote database service with a minimal amount of implementation logic.

Other information about Data Store API is available
here: [Data Store API Specification](https://dpds.opendatamesh.org/specifications/dsas/1.0.0/)

To map tables and columns in Blindata use the schema field inside Data Store Api Entity, as shown in the example below:

```json
{
  "datastoreapi": ...,
  "info": ...,
  "services": ...,
  "schema": {
    "databaseName": "name of the database",
    "databaseSchemaName": "schema of the database",
    "tables": [
      {
        "id": "identifier",
        "name": "name",
        "version": "1.0.0",
        "description": "description",
        "specification": "json-schema",
        "specificationVersion": "1",
        "externalDocs": "docs",
        "definition": {
          Physical
          Entities
          Definition
        }
      }
    ]
  }
}
```

##### From JSONSchema to Physical Entities

This section describes the mapping of schema annotations to physical entity properties within the system. Physical
entities represent the main data structures, such as tables or views, in the data store.

Physical entities are mapped within the "definition" property inside the "tables" array in the "schema".

| Schema Annotation                           | Physical Entity Property | Description                                                         | Mandatory |
|---------------------------------------------|--------------------------|---------------------------------------------------------------------|-----------|
| `schema.tables[n].definition.name`          | name                     | The name of the physical entity.                                    | ✔️        |
| `schema.tables[n].definition.physicalType`  | tableType                | Specifies the type of the table (e.g., TABLE, VIEW).                | -         |
| `schematables[n].definition.description`    | description              | A detailed description of the physical entity.                      | -         |
| `schema.tables[n].definition.status`        | add.prop                 | The current status of the physical entity (e.g., active, inactive). | -         |
| `schema.tables[n].definition.tags`          | add.prop                 | Tags for categorizing the physical entity.                          | -         |
| `schema.tables[n].definition.domain`        | add.prop                 | The domain to which the physical entity belongs.                    | -         |
| `schema.tables[n].definition.contactPoints` | add.prop                 | Contact information for the physical entity.                        | -         |
| `schema.tables[n].definition.scope`         | add.prop                 | The scope of the physical entity within the system.                 | -         |
| `schema.tables[n].definition.externalDocs`  | add.prop                 | Links to external documentation related to the physical entity.     | -         |

#### From JSONSchema to Physical Field

This section details the mapping of schema annotations to physical field properties. Physical fields represent the
individual attributes or columns within a physical entity, providing specific data points within the entity.
Physical fields are mapped from "properties" field inside each entity definition.

| Schema Annotation                                            | Physical Field Property | Description                          | Mandatory |
|--------------------------------------------------------------|-------------------------|--------------------------------------|-----------|
| `schema.tables[n].definition.properties.<key>.name`          | name                    | Object name                          | ✔️        |
| `schema.tables[n].definition.properties.<key>.physicalType`  | type                    | Physical type of the object          | -         |
| `schema.tables[n].definition.properties.<key>.description`   | description             | Description of the object            | -         |
| `schema.tables[n].definition.properties.<key>.ordinalPosition` | ordinalPosition       | Position of the column in the table  | -         |

The other supported field annotations, and extension fields, are stored as additional properties: see
[Additional Properties](#additional-properties).

#### From JSONSchema to Blindata Quality Checks

This section explains how schema annotations are mapped to Blindata Quality Checks.  
For more details about the Blindata Quality module, refer to
the [official documentation](https://help.blindata.io/data-quality/).

##### Quality Suites

When any quality annotation is present in the data product descriptor, a **Quality Suite** is automatically created with
the following values:

- **Quality Suite Code**: `<data product domain> - <data product name>`
- **Quality Suite Name**: `<data product domain> - <data product display name>`  
  *(If the display name is not provided, the data product name will be used instead.)*

All quality checks derived from the annotations are included in this Quality Suite.

##### Quality Checks

The Datastore API quality extractor supports two mapping paths:

- **legacy**: applied when a full quality rule declares `customProperties.scoreStrategy`.
- **odcs31**: applied when a full quality rule does not declare `customProperties.scoreStrategy`; the check is created with
  `scoreStrategy: EXTERNAL` and ODCS rule metadata is stored in `_contract.*` additional properties.

Reference-only rules that declare `customProperties.refName` are handled before this routing. They attach the current
entity or field to another quality check identified by `refName` and are merged with that main check; they are not routed
to odcs31 only because the stub has no `scoreStrategy`. The merge only widens the catalog association: a probe generated
for the main rule always executes on the table or column the rule itself was declared on, never on an object attached by
a stub.

**Placement of Quality Annotations**

The `quality` property can be defined at two different levels within the schema:

- `schema.tables[n].definition.quality`  
  → The quality check will be associated with the corresponding **Physical Entity**.

- `schema.tables[n].definition.properties.<key>.quality`  
  → The quality check will be associated with the corresponding **Physical Field**.

**Structure of the `quality` Property**

Each non-reference quality object must provide `name`; `id` is optional and is used as the stable short code segment
when present.

Common mapping for both paths:

| Quality Object Property                            | Quality Check Property             | Description                                                                                                                                                                                                         | Mandatory |
|----------------------------------------------------|------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------|
| `id`                                               | code segment                       | If present, used as the short Quality Check `code` segment before the Quality Suite prefix is added. If absent, `name` is used.                                                                                      |           |
| `name`                                             | code segment fallback, name        | Required for full rules. Used as the code segment only when `id` is absent. Used as the display name unless `customProperties.displayName` is present.                                                              | ✔️        |
| `description`                                      | description                        | KQI description.                                                                                                                                                                                                    |           |
| `customProperties.displayName`                     | name                               | Optional display-name override.                                                                                                                                                                                     |           |
| `customProperties.scoreWarningThreshold`           | warningThreshold                   | KQI warning threshold. If omitted, the observer defaults it to `100`.                                                                                                                                                |           |
| `customProperties.scoreSuccessThreshold`           | successThreshold                   | KQI success threshold. If omitted, the observer defaults it to `100`.                                                                                                                                                |           |
| `customProperties.isCheckEnabled`                  | isEnabled                          | KQI enabled flag. Defaults to `true` when omitted.                                                                                                                                                                  |           |
| `customProperties.blindataCustomProp-propertyName` | additionalProperty: "propertyName" | If present, all properties that start with `blindataCustomProp-` are mapped into Blindata Additional Properties. E.g. `blindataCustomProp-IssueOwner` is mapped into an additional property named `IssueOwner`.      |           |
| `customProperties.refName`                         | reference code                     | Reference-only rule: attach the associated physical field or entity to another quality definition code during merge.                                                                                                 |           |

Legacy mapping (`customProperties.scoreStrategy` present):

| Quality Object Property                  | Quality Check Property                | Description |
|------------------------------------------|---------------------------------------|-------------|
| `customProperties.scoreStrategy`         | scoreStrategy                         | Blindata scoring strategy (`PERCENTAGE`, `MINIMUM`, `MAXIMUM`, `DISTANCE`, `PERCENTAGE_DEVIATION`, ...). |
| `dimension`                              | additionalProperty: "dimension"       | Legacy additional property. |
| `unit`                                   | additionalProperty: "unit"            | Legacy additional property. |
| `type`                                   | additionalProperty: "constraint_type" | Legacy additional property. |
| `engine`                                 | additionalProperty: "quality_engine"  | Legacy additional property. |
| `mustBeGreaterOrEqualTo`                 | scoreLeftValue                        | Lowest acceptable value for built-in scoring strategies. |
| `mustBeLessOrEqualTo`                    | scoreRightValue                       | Highest acceptable value for built-in scoring strategies. |
| `mustBe`                                 | scoreExpectedValue                    | Expected value for built-in scoring strategies. |

odcs31 mapping (`customProperties.scoreStrategy` absent on a full rule):

| Quality Object Property        | Quality Check Property                         | Description |
|--------------------------------|------------------------------------------------|-------------|
| -                              | scoreStrategy                                  | Always `EXTERNAL`; scores are supplied by an external rule engine or integration. |
| `type`                         | additionalProperty: `_contract.ruleType`       | ODCS rule type, e.g. `library`, `sql`, `text`, `custom`. |
| `metric`                       | additionalProperty: `_contract.metric`         | ODCS library metric, e.g. `nullValues`, `missingValues`, `invalidValues`, `rowCount`, `duplicateValues`. |
| `arguments`                    | additionalProperty: `_contract.arguments`      | Stored as a JSON string when present. |
| `unit`                         | additionalProperty: `_contract.unit`           | ODCS unit, e.g. `rows`, `percent`. |
| `query`                        | additionalProperty: `_contract.query`          | SQL query for `sql` rules. |
| `engine`                       | additionalProperty: `_contract.engine`         | Engine name for `custom` rules. |
| `implementation`               | additionalProperty: `_contract.implementation` | Full custom implementation body, stored as a JSON string when structured. |
| ODCS comparison key and value  | additionalProperties: `_contract.operator`, `_contract.bounds` | The observer derives `_contract.operator` from ODCS keys such as `mustBe`, `mustNotBe`, `mustBeGreaterThan`, `mustBeGreaterOrEqualTo`, `mustBeLessThan`, `mustBeLessOrEqualTo`, `mustBeBetween`, and `mustNotBeBetween`; the related value is stored in `_contract.bounds` as a scalar or JSON array string. |

When both `mustBeGreaterOrEqualTo` and `mustBeLessOrEqualTo` are present in odcs31, the observer stores
`_contract.operator = mustBeBetween` and `_contract.bounds` as the two-value JSON array. Built-in score interval fields
(`scoreLeftValue`, `scoreRightValue`, `scoreExpectedValue`) are not populated by odcs31 rules.

##### Quality Probes

When `PROBES_UPLOAD` is active on an event handler (enabled by default for `DATA_PRODUCT_VERSION_CREATED`, alongside
`QUALITY_UPLOAD`), odcs31 quality annotations of type `library` or `sql` are also materialized as executable Blindata
**Quality Probes**. Probes are distinct from Quality Checks (KQIs): checks remain the catalog scoring entities uploaded
by `QUALITY_UPLOAD`; probes are agent-executable definitions linked to those checks by `checkCode`. Agent connection
setup and scheduling stay manual in Blindata.

For configuration details, see
[Quality Probes Upload](configuration/blindata-configurations.md#quality-probes-upload) and
[Event Handling](configuration/event-handling.md).

**Supported annotations**

| Annotation kind | Becomes a probe? | Notes |
|-----------------|------------------|-------|
| odcs31 `type: library` | ✔️ when port has connection name | Mapped as `CONTRACT_RULE`; skipped (info) if port omits connection property |
| odcs31 `type: sql` | ✔️ when port has connection name | Mapped as `CONTRACT_RULE`; skipped (info) if port omits connection property |
| odcs31 `type: text` / `custom` | | Skipped (info log) |
| Legacy rule (`customProperties.scoreStrategy` present, no `_contract.ruleType`) | | Skipped |
| Reference stub (`customProperties.refName`) | | Skipped; physical binding is taken from the declared rule only (no `refName` merge) |

**Probe Project**

A Blindata Probe Project is ensured per data product. Its name uses the data product's stable technical `info.name`,
not the mutable `info.displayName`:

| Blindata field | Value | Notes |
|----------------|-------|-------|
| `project.name` | `<data product domain> - <data product name>` | Uses `info.domain` and `info.name`; `info.displayName` is deliberately ignored to keep project identity stable |
| `project.description` | `Probe project for data product <fullyQualifiedName>` | Set on create only |

Existing projects are resolved by exact name match. This convention matches the Quality Suite `code`
(`<domain> - <name>`) rather than its mutable display name. Changing `info.displayName` therefore does not create a new
Probe Project.

**Probe naming and Quality Check link**

Each probe is named with the suite-prefixed Quality Check code so it stays aligned with the KQI uploaded by
`QUALITY_UPLOAD`:

| Blindata field | Value | Notes |
|----------------|-------|-------|
| `definition.name` | `<domain> - <data product name> - <quality check code>` | Stable identity within the project; used to find existing probes for overwrite |
| `definition.checkCode` | same as `definition.name` | Links the probe to the Quality Check |
| `definition.checkName` | Quality Check `name` | Display name from the quality annotation |

`<quality check code>` is the short segment from the quality object (`id` if present, otherwise `name`), before the suite
prefix is applied — the same segment used when building the Quality Check code.

If the same check code is declared more than once on a port, the first declaration is kept and later ones are ignored
(info log).

**Probe type**

| Blindata field | Value | Notes |
|----------------|-------|-------|
| `definition.type` | `CONTRACT_RULE` | Blindata representation for ODCS library/sql rules. The query body uses the `blindata.qualityProbe.contractRule.v1` envelope (`rule` + `physicalBinding`), not classic `SINGLE_METRIC` SQL probes. |

**Physical binding and connection**

- Binding (`schema` / `object` / optional `property`) comes from the table or column where the rule was **declared**.
  Table-level rules omit `property`; column-level rules set `property` to the field name.
- Probe upload is **opt-in per port** via the configured Blindata connection name property (default
  `x-blindataConnectionName`, also accepted without the `x-` prefix). Connection **type** is resolved by looking up that
  named connection in Blindata.
- Ports without a connection name skip library/sql probe materialization (info log); `QUALITY_UPLOAD` KQIs are unchanged.
  Blank values are treated as absent.
- If any opted-in probe candidate has an unknown connection or a connection without a type, validation fails (blocks
  publish) and the upload run does not write any probes.

**Probe Tag**

After probes are created or overwritten, a Probe Tag snapshots the project's current last-version definitions:

| Blindata field | Value | Notes |
|----------------|-------|-------|
| `tag.name` | `info.version` | Data product version string |
| `tag.description` | `Snapshot for data product version <version>` | |
| `tag.project` | Probe Project reference | Tag is scoped to the product's probe project |

If a tag with the same version name already exists on the project, it is **deleted and recreated** so the tag always
points at the latest probe versions for that data product version. If `info.version` is missing, tag creation is skipped
(warn).

##### Issue Policies

This section explains how schema annotations are mapped to Blindata Issue Policies.  
For more details about the Blindata Issue Management module, refer to
the [official documentation](https://help.blindata.io/collaboration/issue-management/).

**Placement of Issue Policy Annotations**

The `issuePolicies` property can be defined under `[...].quality[n].customProperties.issuePolicies`.

**Structure of the `issuePolicies` Property**

The `issuePolicies` property is an array consisting of the following objects:

| Issue Policy Object Property      | Issue Policy Property                      | Description                                                                                                                                                                                  | Mandatory |
|-----------------------------------|--------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------|
| `name`                            | name                                       | The name of the Issue Policy                                                                                                                                                                 | ✔️        |
| `policyType`                      | policyType                                 | The type of the Issue Policy. Must be `SINGLE_RESULT_SEMAPHORE` of `RECURRENT_RESULT_SEMAPHORE`                                                                                              | ✔️        |
| `semaphoreColor`                  | semaphores (default `RED`)                 | The color of the KQI semaphore that triggers the policy. Must be `RED` or `YELLOW` or `GREEN`                                                                                                | ️         |
| `semaphoresNumber`                | policyContent.semaphoresNumber (default 1) | The number of semaphores after which a new Issue is generated by the Policy. Needed only for `RECURRENT_RESULT_SEMAPHORE`.                                                                   | ️         |
| `autoClose`                       | policyContent.autoClose (default `false`)  | If `true` the generated issue is closed if a result is detected with a semaphore different from the one selected by the semaphoreColor property.  Needed only for `RECURRENT_RESULT_SEMAPHORE`. | ️         |
| `severity`                        | issueTemplate.severity (default `INFO`)    | The severity of the generated Issue. Can be one of `BLOCKER`, `CRITICAL`, `MAJOR`, `MINOR`, `INFO`.                                                                                          | ️         |
| `issueOwner`                      | issueTemplate.assignee                     | The username of the user who will be assigned to the generated issue. If not specified, defaults to the data product owner. Use `None` to leave the issue unassigned.                      | ️         |
| `issueReporter`                   | issueTemplate.reporter                     | The username of the user who will be set as the reporter of the generated issue. If not specified, defaults to `null`.                                                                       | ️         |
| `issueDescription`                | issueTemplate.description                  | The textual description of the generated issue.                                                                         | ️         |
| `blindataCustomProp-propertyName` | issueTemplate.additionalProperties         | All the properties that start with `blindataCustomProp-` will be the`additionalProperties` of the generated issue.                                                                           | ️         |
| -                                 | issueTemplate.priorityOrder                | The priority order of the generated Issue is set to `3` as default.                                                                                                                          | ️         |

##### Issue Campaigns

An Issue Campaign is generated for each data product. All the issues generated by the automated Issue Policies will be
part of this Campaign.
The Campaign name is `Quality - <domainName> - <dataProductName>`.

### AsyncApi

The supported version are 2.x.x and 3.x.x.
Each `channel` declared inside the specification is mapped into a Physical Entity as follows.

| Specification field    | Physical Entity Property | Mandatory | Default Value |
|------------------------|--------------------------|-----------|---------------|
| `channel.name`         | name                     | ✔️        | -             |
| `channel`              | tableType                | -         | TOPIC         |
| `channel.description`  | description              | -         | -             |
| `channel.servers`      | add.prop                 | -         | -             |
| `channel.parameters`   | add.prop                 | -         | -             |
| `channel.tags`         | add.prop                 | -         | -             |
| `channel.externalDocs` | add.prop                 | -         | -             |
| `channel.summary`      | add.prop                 | -         | -             |
| `channel.address`      | add.prop                 | -         | -             |

Each `message` with its payload schema is mapped into a set of Physical Fields, each one associated to the
Physical Entity that represents the `channel`.

The `message` `payload` schema can be defined in different formats and encoding.
The supported ones are: `vnd.apache.avro` and `schema+json`.

##### From Avro to Physical Fields

When a `message` `payload` schema is defined in `vnd.apache.avro` format, the message with its content
is mapped as follows.

| Specification field                    | Physical Field Property |
|----------------------------------------|-------------------------|
| `[..].payload.schema.fields.[..].name` | name                    |
| `[..].payload.schema.fields.[..].type` | type                    |
| The position in the fields array       | ordinalPosition         |

##### From Json Schema to Physical Fields

When a `message` `payload` schema is defined in `schema+json` format, the message with its content
is mapped as follows.

The `message` is mapped in a Physical Field as follows.

| Specification field        | Physical Field Property |
|----------------------------|-------------------------|
| `[..].message.id`          | name                    |
| `[..].message.contentType` | type                    |

The `message` `payload` is mapped in a set of Physical Fields as follows.

| Specification field                   | Physical Field Property |
|---------------------------------------|-------------------------|
| `[..].payload.[..].<key>`             | name                    |
| `[..].payload.[..].<key>.type`        | type                    |
| `[..].payload.[..].<key>.javaType`    | type                    |
| `[..].payload.[..].<key>.description` | description             |
| `[..].payload.[..].<key>.required`    | add.prop                |

## Semantic Linking

A semantic link is an explicit connection between a data asset exposed by a data product through one of its output ports
and one or more concepts defined in a central enterprise ontology.

**Note**: Before starting, ensure that all the ontology elements (concepts, attributes and relationships) are correctly
represented in Blindata. This can also be validated by the Observer validator functionality.

Semantic links are read from the `s-context` object of a Datastore API table definition
(`schema.tables[n].definition`). `s-context` is not read from Async API definitions.

| Key in `s-context` | Meaning                                                                                                          |
|--------------------|------------------------------------------------------------------------------------------------------------------|
| `s-base`           | Identifier of the default namespace. Mandatory.                                                                  |
| `s-type`           | Main concept of the table, in square brackets. Mandatory.                                                        |
| any other key      | Name of a physical field (the `name` of the property), with its semantic path, a nested object, or `null` for no link. |

### How concepts are linked to the table

A semantic path links a **field** to a concept attribute. The observer also links the **table** (physical entity) to
concepts, which it derives from the same `s-context`. The table is linked to:

1. the concept in the top-level `s-type`, always;
2. the **root concept** of every field path that starts with a bracket, that is the first `[Concept]` of the path.

Concepts reached through a relationship, further along the path, are linked to the field but **not** to the table. Each
concept is linked once, however many fields use it.

Paths are completed before this rule is applied:

- A path that starts with `[Concept]` is absolute and is used as written.
- Any other path is relative. At the top level it is prefixed with the table's `s-type`: with `"s-type": "[Movie]"`,
  `director[Person].fullName` becomes `[Movie].director[Person].fullName`.
- Inside a nested object, it is first prefixed with the nested `s-type`. If that starts with a bracket the result is
  absolute, and its concept is linked to the table too. If it is a relationship, such as
  `copyrightHolder[Organization]`, the result is still relative and gets the table's `s-type` in front.
- Fields of a nested object are matched by dotted name, for example `copyright.email`.

For example, with this context:

```json
{
  "s-context": {
    "s-base": "https://demo.blindata.io/logical/namespaces/name/filmRentalInc#",
    "s-type": "[Movie]",
    "movie_id": null,
    "director_full_name": "director[Person].fullName",
    "distributor": "[Company].distributes[Movie].uuid",
    "copyright": {
      "s-type": "copyrightHolder[Organization]",
      "email": "contactPoint[ContactPoint].mail"
    },
    "soundtrack": {
      "s-type": "[MusicRecording]",
      "artist": "byArtist[MusicGroup].name",
      "album": "[MusicAlbum].name"
    }
  }
}
```

| Physical field       | Complete path                                                          | Concept linked to the table |
|----------------------|------------------------------------------------------------------------|-----------------------------|
| `movie_id`           | - (no link)                                                            | -                           |
| `director_full_name` | `[Movie].director[Person].fullName`                                    | `Movie`                     |
| `distributor`        | `[Company].distributes[Movie].uuid`                                    | `Company`                   |
| `copyright.email`    | `[Movie].copyrightHolder[Organization].contactPoint[ContactPoint].mail` | `Movie`                    |
| `soundtrack.artist`  | `[MusicRecording].byArtist[MusicGroup].name`                           | `MusicRecording`            |
| `soundtrack.album`   | `[MusicAlbum].name`                                                    | `MusicAlbum`                |

The table is linked to `Movie`, `Company`, `MusicRecording` and `MusicAlbum`. It is not linked to `Person`,
`Organization`, `ContactPoint` or `MusicGroup`, which are only reached through relationships. To link one of them to the
table, write a path that starts from it.

When something cannot be resolved in Blindata, the observer logs a warning and goes on:

| Not resolved                                    | Effect                                                         |
|-------------------------------------------------|----------------------------------------------------------------|
| `s-base` namespace, or the `s-type` concept     | No semantic link is created for the table or any of its fields |
| Root concept of a field path, or its prefix     | That concept is not linked to the table                        |
| Path of a field                                 | That field has no link; the table's concepts are not affected  |

### Simple Example

The simplest form of semantic linking connects a field directly to a concept attribute. This is useful when the field
name
in your data asset directly corresponds to an attribute in the ontology.

**Example: Direct Field to Concept Mapping**

```json
{
  "s-context": {
    "s-base": "https://demo.blindata.io/logical/namespaces/name/filmRentalInc#",
    "s-type": "[Movie]",
    "movie_id": null,
    "title": "[Movie].title",
    "duration": "[Movie].duration"
  }
}
```

In this example:

- `title` field maps directly to the `title` attribute of the `Movie` concept
- `duration` field maps directly to the `duration` attribute of the `Movie` concept
- `movie_id` is set to `null` indicating it's not part of the ontology (physical-only field)

### Using Cross Relations

Cross relations allow you to link fields to attributes of related concepts through relationship chains. This is useful
when
your data asset contains information about related entities.

**Example: Single Hop Relationship**

```json
{
  "s-context": {
    "s-base": "https://demo.blindata.io/logical/namespaces/name/filmRentalInc#",
    "s-type": "[Movie]",
    "director_name": "[Movie].director[Person].fullName",
    "director_email": "[Movie].director[Person].email"
  }
}
```

In this example:

- `director_name` field maps to the `fullName` attribute of the `Person` concept, accessed through the `director`
  relationship
- `director_email` field maps to the `email` attribute of the `Person` concept, also accessed through the `director`
  relationship

**Example: Multi-Hop Relationship Chain**

```json
{
  "s-context": {
    "s-base": "https://demo.blindata.io/logical/namespaces/name/filmRentalInc#",
    "s-type": "[Movie]",
    "director_country": "[Movie].director[Person].country[Country].name",
    "distributor_name": "[Company].distributes[Movie].name"
  }
}
```

In this example:

- `director_country` follows a two-hop chain: `Movie` → `director` → `Person` → `country` → `Country` → `name`
- `distributor_name` follows a reverse relationship: `Company` → `distributes` → `Movie` → `name`

### Using Inverse Relations

Inverse relations allow you to traverse relationships in the opposite direction using the `^` prefix. This is useful
when
you need to access information from the "from" side of a relationship.

**Example: Inverse Relationship Navigation**

```json
{
  "s-context": {
    "s-base": "https://demo.blindata.io/logical/namespaces/name/filmRentalInc#",
    "s-type": "[Movie]",
    "director_info": "[Movie].^director[Person].name",
    "actor_list": "[Movie].^actor[Person].name"
  }
}
```

In this example:

- `director_info` uses `^director` to find the person who directed this movie (inverse of Person → director → Movie)
- `actor_list` uses `^actor` to find all people who acted in this movie (inverse of Person → actor → Movie)

### Using Nested Relations

Nested relations allow you to define complex object structures that map to multiple related concepts. This is useful for
representing hierarchical or composite data structures.

**Example: Nested Object with Multiple Concepts**

```json
{
  "s-context": {
    "s-base": "https://demo.blindata.io/logical/namespaces/name/filmRentalInc#",
    "s-type": "[Movie]",
    "copyright": {
      "s-type": "copyrightHolder[Organization]",
      "organization_id": "vatNumber",
      "email": "contactPoint[ContactPoint].mail"
    },
    "soundtrack": {
      "s-type": "[MusicRecording]",
      "artist": "byArtist[MusicGroup].name",
      "duration": "duration"
    }
  }
}
```

In this example:

- The `copyright` object maps to an `Organization` concept with nested relationships
- The `soundtrack` object maps to a `MusicRecording` concept with its own set of relationships
- Each nested object can have its own `s-type` and relationship chains

### Cross-Namespace Relations

When working with multiple ontologies or namespaces, you can specify the namespace prefix to disambiguate between
concepts
with the same name in different namespaces.

**Example: Cross-Namespace Linking**

```json
{
  "s-context": {
    "s-base": "https://blindata.io#logisticsOntology#",
    "s-type": "[Stock]",
    "product_sku": "[Stock].refersTo[lux:ProductSku].lux:productSkuIdentifier",
    "product_name": "[Stock].refersTo[lux:ProductSku].lux:name"
  }
}
```

In this example:

- The `Stock` concept is in the logistics namespace
- The `ProductSku` concept is in the luxury namespace (prefixed with `lux:`)
- The relationship `refersTo` connects concepts across different namespaces

#### Leading bracket with namespace prefix (root segment)

When a field path (or `s-type`) starts with an absolute segment of the form **`[prefix:ConceptName]`**, the adapter resolves **`ConceptName`** as a concept in the logical namespace whose Blindata **prefix** matches **`prefix`**, using `s-base` only as the default namespace for Blindata’s `resolvefield` call (the path string passed to Blindata stays exactly as written in the descriptor). Unprefixed roots **`[ConceptName]`** still resolve `ConceptName` in the namespace identified by `s-base`. Example:

```json
{
  "s-base": "https://demo.blindata.io/logical/namespaces/name/filmRentalInc#",
  "s-type": "[Movie]",
  "cross_ref": "[other:ConceptB].other:attribute2FromConceptB"
}
```

Here `ConceptB` is loaded from the namespace whose prefix is `other`, not from the default film-rental namespace.

### Complete Example: Customer Payment System

Here's a comprehensive example showing how semantic linking can be used in a customer payment system:

```json
{
  "s-context": {
    "s-base": "https://demo.blindata.io/logical/namespaces/name/filmRentalInc#",
    "s-type": "[Customer]",
    "customer_id": "[Customer].Customer ID",
    "customer_email": "[Customer].Email",
    "payment_month": "[Customer].makes a[Payment].Payment Date",
    "total_payment": "[Customer].makes a[Payment].Amount",
    "payment_method": "[Customer].makes a[Payment].method[PaymentMethod].name",
    "payment_customer": "[Payment].^makes a[Customer].name",
    "billing_address": {
      "s-type": "billingAddress[Address]",
      "street": "street",
      "city": "city[City].name",
      "country": "city[City].country[Country].name"
    }
  }
}
```

This example demonstrates:

- Direct attribute mapping (`customer_id`, `customer_email`)
- Single-hop relationships (`payment_month`, `total_payment`)
- Multi-hop relationships (`payment_method`)
- Inverse relationships (`payment_customer` - finding the customer who made a payment)
- Nested objects with complex relationships (`billing_address`)
- Cross-concept navigation through relationship chains

### Full example: table definition with semantics

The examples above show only `s-context`. This one shows where it goes in an output port, next to the fields it refers
to. Each key of `s-context` other than `s-base` and `s-type` is the `name` of an entry in `properties`.

```json
{
  "name": "customer_payments",
  "version": "1.0.0",
  "promises": {
    "platform": "Snowflake:SALES_DW",
    "servicesType": "datastore-services",
    "api": {
      "specification": "datastoreapi",
      "specificationVersion": "1.0.0",
      "definition": {
        "datastoreapi": "1.0.0",
        "schema": {
          "databaseName": "film_rental_sales",
          "databaseSchemaName": "profit",
          "tables": [
            {
              "name": "monthly_customer_payments",
              "version": "1.0.0",
              "specification": "json-schema",
              "specificationVersion": "1",
              "definition": {
                "name": "monthly_customer_payments",
                "type": "object",
                "physicalType": "VIEW",
                "description": "Payments of each customer, by month",
                "s-context": {
                  "s-base": "https://demo.blindata.io/logical/namespaces/name/filmRentalInc#",
                  "s-type": "[Customer]",
                  "customer_email": "[Customer].Email",
                  "payment_month": "makes a[Payment].Payment Date",
                  "total_payment": "[Payment].Amount",
                  "load_id": null
                },
                "properties": {
                  "customer_email": {
                    "name": "customer_email",
                    "type": "string",
                    "physicalType": "VARCHAR",
                    "description": "Email of the customer",
                    "ordinalPosition": 1
                  },
                  "payment_month": {
                    "name": "payment_month",
                    "type": "string",
                    "physicalType": "DATE",
                    "description": "Month of the payments",
                    "ordinalPosition": 2
                  },
                  "total_payment": {
                    "name": "total_payment",
                    "type": "number",
                    "physicalType": "NUMBER",
                    "description": "Total paid in the month",
                    "ordinalPosition": 3
                  },
                  "load_id": {
                    "name": "load_id",
                    "type": "string",
                    "physicalType": "VARCHAR",
                    "description": "Technical load identifier",
                    "ordinalPosition": 4
                  }
                }
              }
            }
          ]
        }
      }
    }
  }
}
```

If the concepts, attributes and relationship exist in the namespace, the result in Blindata is:

| Blindata object                             | Semantic link                                |
|---------------------------------------------|----------------------------------------------|
| Physical entity `monthly_customer_payments` | Concepts `Customer` and `Payment`            |
| Physical field `customer_email`             | `[Customer].Email`                           |
| Physical field `payment_month`              | `[Customer].makes a[Payment].Payment Date`   |
| Physical field `total_payment`              | `[Payment].Amount`                           |
| Physical field `load_id`                    | None                                         |

`Payment` is linked to the table because of `total_payment`, whose path starts from it. `payment_month` alone would not be
enough: there `Payment` is reached through the relationship `makes a`.

# Examples

## Datastore Api Example

This section provides examples of how to represent multiple entities using the Data Store API. It demonstrates the
application of schema annotations to define multiple physical entities and their fields, illustrating how the mappings
are structured and implemented in practice.
From the descriptor the observer will create two physical entities called "Customer" and "Payments" each one with just a
physical field "id".

```json
{
  "datastoreapi": "1.0.0",
  "info": {
    "title": "flight_frequency Data",
    "summary": "This API exposes the current flight_frequency data of each `Airline` entity",
    "description": "API description",
    "termsOfService": "https://example.com/terms/",
    "version": "1.0.0",
    "datastoreName": "flight_frequency",
    "contact": {
      "name": "API Support",
      "url": "https://www.example.com/support",
      "email": "support@example.com"
    },
    "license": {
      "name": "Apache 2.0",
      "url": "https://www.apache.org/licenses/LICENSE-2.0.html"
    },
    "nameSpace": "nome_schema"
  },
  "services": {
    "development": {
      "name": "Flight frequency service",
      "description": "The service tablethat host the `FREQUENCY` data store in the given environment",
      "serverInfo": {
        "flightFrequencyStoreServerInfo": {
          "host:": "{host}",
          "port:": "3306",
          "dbmsType:": "MySQL",
          "dbmsVersion:": "8",
          "connectionProtocols": {
            "jdbc": {
              "version": "1.0",
              "url": "jdbc:mysql://{hosts}:3306/foodmart",
              "driverName": "MySQL JDBC Driver",
              "driverClass": "org.mysql.Driver",
              "driverVersion": "latest",
              "driverLibrary": {
                "description": "MySQL JDBC Driver Library",
                "dataType": "application/java-archive",
                "$href": "https://jdbc.mysql.org/"
              },
              "driverDocs": {
                "description": "MySQL JDBC Driver HomePage",
                "dataType": "text/html",
                "$href": "https://jdbc.mysql.org/mysql-8.jar"
              }
            }
          }
        }
      },
      "variables": {
        "host": "35.52.55.12"
      }
    }
  },
  "schema": {
    "databaseName": "flightdb",
    "databaseSchemaName": "dwh",
    "tables": [
      {
        "id": "identifier",
        "name": "name",
        "version": "1.0.0",
        "description": "description",
        "specification": "json-schema",
        "specificationVersion": "1",
        "externalDocs": "docs",
        "definition": {
          "name": "Customer",
          "type": "object",
          "properties": {
            "id": {
              "type": "string",
              "description": "The customer identifier.",
              "name": "ID",
              "kind": "ATTRIBUTE",
              "required": true,
              "displayName": "Identifier",
              "summary": "Inline description",
              "comments": "come sopra",
              "examples": [
                "1234567",
                "988654"
              ],
              "status": "come sopra",
              "tags": [
                "tag1",
                "tag2"
              ],
              "externalDocs": "https://www.google.it/",
              "default": null,
              "isClassified": true,
              "classificationLevel": "INTERNAL",
              "isUnique": true,
              "isNullable": false,
              "pattern": "^[0-9]+$",
              "format": "named pattern e.g. email",
              "enum": [
                "VAL1",
                "VAL2"
              ],
              "minLength": 2,
              "maxLength": 10,
              "contentEncoding": "UTF-8",
              "contentMediaType": "application/json",
              "precision": 0,
              "scale": 10,
              "minimum": 0,
              "exclusiveMinimum": true,
              "maximum": 10000,
              "exclusiveMaximum": false,
              "readOnly": true,
              "writeOnly": true,
              "physicalType": "VARCHAR",
              "partitionStatus": true,
              "partitionKeyPosition": 2,
              "clusterStatus": true,
              "clusterKeyPosition": 2,
              "ordinalPosition": 0
            }
          }
        }
      },
      {
        "id": "identifier",
        "name": "name",
        "version": "1.0.0",
        "description": "description",
        "specification": "json-schema",
        "specificationVersion": "1",
        "externalDocs": "docs",
        "definition": {
          "name": "Payment",
          "type": "object",
          "properties": {
            "id": {
              "type": "string",
              "description": "The customer identifier.",
              "name": "ID",
              "kind": "ATTRIBUTE",
              "required": true,
              "displayName": "Identifier",
              "summary": "Inline description",
              "comments": "come sopra",
              "examples": [
                "1234567",
                "988654"
              ],
              "status": "come sopra",
              "tags": [
                "tag1",
                "tag2"
              ],
              "externalDocs": "https://www.google.it/",
              "default": null,
              "isClassified": true,
              "classificationLevel": "INTERNAL",
              "isUnique": true,
              "isNullable": false,
              "pattern": "^[0-9]+$",
              "format": "named pattern e.g. email",
              "enum": [
                "VAL1",
                "VAL2"
              ],
              "minLength": 2,
              "maxLength": 10,
              "contentEncoding": "UTF-8",
              "contentMediaType": "application/json",
              "precision": 0,
              "scale": 10,
              "minimum": 0,
              "exclusiveMinimum": true,
              "maximum": 10000,
              "exclusiveMaximum": false,
              "readOnly": true,
              "writeOnly": true,
              "physicalType": "VARCHAR",
              "partitionStatus": true,
              "partitionKeyPosition": 2,
              "clusterStatus": true,
              "clusterKeyPosition": 2,
              "ordinalPosition": 0
            }
          }
        }
      }
    ]
  }
}
```

## Async Api

### Raw Port Async Api V3

This section illustrates an example of an Async API version 3 configuration for a Trip Status Streaming API. The API is
used to stream events related to the Trip entity. It describes the schema for the messages, including the fields and
their types.

```json
{
  "mediaType": "text/json",
  "asyncapi": "3.0.0",
  "info": {
    "title": "Trip Status Streaming API",
    "version": "1.0.0",
    "description": "This API exposes all events related to `Trip` entity"
  },
  "channels": {
    "transportmng.tripexecution.devents.status": {
      "messages": {
        "tripStatusEvent": {
          "payload": {
            "schemaFormat": "application/vnd.apache.avro;version=1.9.0",
            "schema": {
              "type": "record",
              "name": "TripStatusChange",
              "namespace": "com.company-xyz.transportmng.tripexecution",
              "fields": [
                {
                  "name": "id",
                  "type": {
                    "avro.java.string": "String",
                    "type": "string"
                  }
                },
                {
                  "name": "event_type",
                  "type": {
                    "name": "tripEvent",
                    "symbols": [
                      "planned",
                      "booking_started",
                      "booking_ended",
                      "loading_started",
                      "loading_ended",
                      "departed_from_origin",
                      "unloading_at_stop_started",
                      "unloading_at_stop_ended",
                      "loading_at_stop_started",
                      "loading_at_stop_ended",
                      "departed_from_stop",
                      "arrived_at_destination",
                      "unloading_started",
                      "unloading_ended",
                      "completed"
                    ],
                    "type": "enum"
                  }
                },
                {
                  "name": "event_timestamp",
                  "type": {
                    "avro.java.string": "String",
                    "type": "string"
                  }
                },
                {
                  "name": "source_system",
                  "default": "TMS",
                  "type": {
                    "avro.java.string": "String",
                    "type": "string"
                  }
                }
              ]
            }
          }
        }
      }
    }
  }
}

```

### Raw Port Async Api V2

This section provides an example of an Async API version 2 configuration for a Trip Status Streaming API. It includes
details on the servers, channels, and message schemas used for streaming events related to the Trip entity.

```json
{
  "mediaType": "text/json",
  "asyncapi": "2.5.0",
  "info": {
    "title": "Trip Status Streaming API",
    "version": "1.0.0",
    "description": "This API exposes all events related to `Trip` entity"
  },
  "servers": {
    "development": {
      "url": "https://company-xyz.com/platform/dev/confluent-cloud",
      "description": "Confluent Cloud DEV bootstrap server",
      "protocol": "kafka",
      "protocolVersion": "latest",
      "bindings": {
        "kafka": {
          "schemaRegistryUrl": "https://company-xyz.com/platform/dev/confluent-schema-registry",
          "schemaRegistryVendor": "confluent"
        }
      }
    },
    "production": {
      "url": "https://company-xyz.com/platform/prod/confluent-cloud",
      "description": "Confluent Cloud PRODUCTION bootstrap server",
      "protocol": "kafka",
      "protocolVersion": "latest",
      "bindings": {
        "kafka": {
          "schemaRegistryUrl": "https://company-xyz.com/platform/prod/confluent-schema-registry",
          "schemaRegistryVendor": "confluent"
        }
      }
    }
  },
  "defaultContentType": "avro/binary",
  "channels": {
    "transportmng.tripexecution.devents.status": {
      "description": "This topic contains all the *domain events* related to `Trip` entity",
      "subscribe": {
        "operationId": "readTripStatusEvents",
        "security": [
          {
            "apiKey": []
          }
        ],
        "message": {
          "messageId": "tripStatusEvent",
          "contentType": "avro/binary",
          "schemaFormat": "application/vnd.apache.avro",
          "payload": {
            "type": "record",
            "name": "TripStatusChange",
            "namespace": "com.company-xyz.transportmng.tripexecution",
            "fields": [
              {
                "name": "id",
                "type": {
                  "avro.java.string": "String",
                  "type": "string"
                }
              },
              {
                "name": "event_type",
                "type": {
                  "name": "tripEvent",
                  "symbols": [
                    "planned",
                    "booking_started",
                    "booking_ended",
                    "loading_started",
                    "loading_ended",
                    "departed_from_origin",
                    "unloading_at_stop_started",
                    "unloading_at_stop_ended",
                    "loading_at_stop_started",
                    "loading_at_stop_ended",
                    "departed_from_stop",
                    "arrived_at_destination",
                    "unloading_started",
                    "unloading_ended",
                    "completed"
                  ],
                  "type": "enum"
                }
              },
              {
                "name": "event_timestamp",
                "type": {
                  "avro.java.string": "String",
                  "type": "string"
                }
              },
              {
                "name": "source_system",
                "default": "TMS",
                "type": {
                  "avro.java.string": "String",
                  "type": "string"
                }
              }
            ]
          },
          "bindings": {
            "kafka": {
              "schemaIdPayloadEncoding": "confluent",
              "schemaLookupStrategy": "TopicIdStrategy",
              "key": {
                "type": "string",
                "enum": [
                  "id"
                ]
              }
            }
          }
        }
      },
      "bindings": {
        "kafka": {
          "partitions": 20,
          "replicas": 3
        }
      }
    },
    "transportmng.tripexecution.devents.position": {
      "description": "This topic contains all the *domain events* related position tracking of `Trip` entity",
      "subscribe": {
        "operationId": "readTripPositionEvents",
        "security": [
          {
            "apiKey": []
          }
        ],
        "message": {
          "messageId": "tripPositionEvent",
          "contentType": "avro/binary",
          "schemaFormat": "application/vnd.apache.avro",
          "payload": {
            "type": "record",
            "name": "TripPositionNotification",
            "namespace": "com.company-xyz.transportmng.tripexecution",
            "fields": [
              {
                "name": "id",
                "type": {
                  "avro.java.string": "String",
                  "type": "string"
                }
              },
              {
                "name": "position",
                "type": {
                  "avro.java.string": "String",
                  "type": "string"
                }
              },
              {
                "name": "event_timestamp",
                "type": {
                  "avro.java.string": "String",
                  "type": "string"
                }
              }
            ]
          },
          "bindings": {
            "kafka": {
              "schemaIdPayloadEncoding": "confluent",
              "schemaLookupStrategy": "TopicIdStrategy",
              "key": {
                "type": "string",
                "enum": [
                  "id"
                ]
              }
            }
          }
        }
      },
      "bindings": {
        "kafka": {
          "partitions": 20,
          "replicas": 3
        }
      }
    }
  },
  "components": {
    "securitySchemes": {
      "apiKey": {
        "type": "apiKey",
        "in": "user"
      }
    }
  }
}

```

### Entities Async Api V3

```json
{
  "physicalEntities": [
    {
      "uuid": null,
      "schema": null,
      "name": "transportmng.tripexecution.devents.status",
      "description": null,
      "dataSet": null,
      "creationDate": null,
      "modificationDate": null,
      "physicalFields": [
        {
          "uuid": null,
          "name": "tripStatusEvent.id",
          "type": "string",
          "ordinalPosition": 1,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripStatusEvent.event_timestamp",
          "type": "string",
          "ordinalPosition": 3,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripStatusEvent",
          "type": null,
          "ordinalPosition": 0,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripStatusEvent.source_system",
          "type": "string",
          "ordinalPosition": 4,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripStatusEvent.event_type",
          "type": "enum",
          "ordinalPosition": 2,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        }
      ],
      "system": null,
      "isConsentView": null,
      "isHidden": null,
      "tableType": "TOPIC",
      "additionalProperties": []
    }
  ]
}
```

### Entities Async Api V2

```json
{
  "physicalEntities": [
    {
      "uuid": null,
      "schema": null,
      "name": "transportmng.tripexecution.devents.status",
      "description": "This topic contains all the *domain events* related to `Trip` entity",
      "dataSet": null,
      "creationDate": null,
      "modificationDate": null,
      "physicalFields": [
        {
          "uuid": null,
          "name": "tripStatusEvent.id",
          "type": "string",
          "ordinalPosition": 1,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripStatusEvent",
          "type": "avro/binary",
          "ordinalPosition": 0,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripStatusEvent.event_timestamp",
          "type": "string",
          "ordinalPosition": 3,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripStatusEvent.source_system",
          "type": "string",
          "ordinalPosition": 4,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripStatusEvent.event_type",
          "type": "enum",
          "ordinalPosition": 2,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        }
      ],
      "system": null,
      "isConsentView": null,
      "isHidden": null,
      "tableType": "TOPIC",
      "additionalProperties": []
    },
    {
      "uuid": null,
      "schema": null,
      "name": "transportmng.tripexecution.devents.position",
      "description": "This topic contains all the *domain events* related position tracking of `Trip` entity",
      "dataSet": null,
      "creationDate": null,
      "modificationDate": null,
      "physicalFields": [
        {
          "uuid": null,
          "name": "tripPositionEvent.id",
          "type": "string",
          "ordinalPosition": 1,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripPositionEvent.position",
          "type": "string",
          "ordinalPosition": 2,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripPositionEvent.event_timestamp",
          "type": "string",
          "ordinalPosition": 3,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        },
        {
          "uuid": null,
          "name": "tripPositionEvent",
          "type": "avro/binary",
          "ordinalPosition": 0,
          "description": null,
          "creationDate": null,
          "modificationDate": null,
          "additionalProperties": []
        }
      ],
      "system": null,
      "isConsentView": null,
      "isHidden": null,
      "tableType": "TOPIC",
      "additionalProperties": []
    }
  ]
}

```

