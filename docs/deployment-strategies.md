# Deployment Strategies

This guide describes how to deploy the Blindata Observer for the most common platform layouts: one environment or
several, one Blindata tenant or one tenant per environment. Each strategy lists the observer instances to run, their
event handlers, and what ends up in the Blindata catalog.

The event types, use cases and filters used here are described in
[Event Handling Configuration](configuration/event-handling.md). All configurations use the V2 events (notification
service `apiVersion: v2`); see [Moving from V1 to V2](#moving-from-v1-to-v2) for installations that still consume V1
events.

## Contents

- [Building blocks](#building-blocks)
- [Choosing a strategy](#choosing-a-strategy)
- [A. Single environment, single tenant](#a-single-environment-single-tenant)
- [B. Multiple environments, single tenant](#b-multiple-environments-single-tenant)
- [C. Multiple environments, one tenant per environment](#c-multiple-environments-one-tenant-per-environment)
- [D. One ODM platform per environment](#d-one-odm-platform-per-environment)
- [Descriptor-only data products next to DevOps data products](#descriptor-only-data-products-next-to-devops-data-products)
- [Moving from V1 to V2](#moving-from-v1-to-v2)

## Building blocks

- **One observer instance writes to one Blindata tenant**, set by `blindata.tenantUUID` and the credentials of that
  tenant (see [Authentication](configuration/authentication.md)). To feed several tenants, run one instance per tenant.
- **Each instance subscribes to the Notification service under its own name** (`odm.productPlane.notificationService.subscribeWithName`)
  and receives notifications at its own `server.baseUrl`. With `apiVersion: v2` an instance registers two observers:
  `<name>` for the V1 events and `<name>-V2` for the V2 events.
- **The data product `fullyQualifiedName` is the identity** of a data product in Blindata. An upload updates the data
  product with that name, or creates it.
- **The catalog shows the version that was last uploaded.** `DATA_PRODUCT_VERSION_UPLOAD` sets the data product version
  in Blindata to the descriptor version, together with its ports and assets. Which event triggers the upload decides
  which version the catalog shows.
- **Environments are DevOps 2.0 activities.** An activity name is the `lifecycleInfo` key of a stage (`dev`, `test`,
  `prod`, ...). An `ACTIVITY_SUCCEEDED` filtered on the activity name means "this version is now deployed in that
  environment":

  ```yaml
  filter: "#root['eventContent']['activity']['name'] == 'prod'"
  ```

### What the catalog should show

In most installations each Blindata catalog should show **only the data product version that is currently deployed in
its environment**, not every version published in ODM. The strategies below follow this rule: the full upload runs on
`ACTIVITY_SUCCEEDED` for the environment, and never on `DATA_PRODUCT_INITIALIZED` or `DATA_PRODUCT_VERSION_PUBLISHED`.

Consequences:

- A data product appears in a tenant on its first successful deployment in that environment, not when it is created in
  ODM.
- A failed deployment changes nothing: the catalog keeps the version that is still deployed.
- A rollback (deploying an older version again) is an `ACTIVITY_SUCCEEDED` for the older version, so the catalog goes
  back to it.
- With `dataProducts.assetsCleanup: true`, assets that the deployed version no longer declares are cleaned up (see
  [Assets Cleanup](configuration/blindata-configurations.md#assets-cleanup)).

If you want the catalog to show every version as soon as it is published, use the
[Basic lifecycle](configuration/event-handling.md#example-1-basic-data-product-lifecycle-v2) configuration instead.

## Choosing a strategy

| | A. Single environment | B. Several environments, one tenant | C. One tenant per environment | D. One ODM per environment |
|---|---|---|---|---|
| ODM platforms | 1 | 1 | 1 | 1 per environment |
| Blindata tenants | 1 | 1 | 1 per environment | 1 per environment |
| Observer instances | 1 | 1 | 1 per tenant | 1 per ODM |
| Catalog shows | The last published version | The version deployed in production | In each tenant, the version deployed in its environment | In each tenant, the version of its ODM |
| Other environments visible | - | As stages of the production data product | In their own tenant, and as stages in every tenant | In their own tenant |
| Alignment effort | None | None | [Tenant alignment rules](#keeping-the-tenants-aligned) | Reference data only |

Choose **B** when one catalog is enough and lower environments matter only as lifecycle information. Choose **C** when
each environment needs its own catalog (separate access, separate quality probes, separate governance follow-up) on top
of a single ODM platform.

## A. Single environment, single tenant

One ODM platform, one Blindata tenant, one observer. The catalog follows the registry: a data product appears when it is
initialized, and each published version replaces the previous one.

```mermaid
flowchart LR
  ODM["ODM platform"] -->|"V1 + V2 events"| O["Observer<br/>BLINDATA"]
  O --> T["Blindata tenant"]
```

Use the [Basic lifecycle](configuration/event-handling.md#example-1-basic-data-product-lifecycle-v2) configuration. If
data products are deployed through DevOps 2.0 and the catalog should show only the deployed version, use strategy B with
a single `prod` activity instead.

## B. Multiple environments, single tenant

One ODM platform with several environments, one Blindata tenant that holds the version deployed in production. The other
environments only add their stage to the data product, so the catalog also shows where the data product went through.

```mermaid
flowchart LR
  ODM["ODM platform<br/>dev, prod activities"] -->|"ACTIVITY_SUCCEEDED"| O["Observer<br/>BLINDATA"]
  O -->|"dev: stage only"| T["Blindata tenant<br/>prod version"]
  O -->|"prod: full upload"| T
```

```yaml
blindata:
  eventHandlers:
    - eventType: ACTIVITY_SUCCEEDED
      filter: "#root['eventContent']['activity']['name'] == 'dev'"
      activeUseCases:
        - STAGES_UPLOAD
    - eventType: ACTIVITY_SUCCEEDED
      filter: "#root['eventContent']['activity']['name'] == 'prod'"
      activeUseCases:
        - DATA_PRODUCT_UPLOAD
        - DATA_PRODUCT_VERSION_UPLOAD
        - QUALITY_UPLOAD
        - PROBES_UPLOAD
        - STAGES_UPLOAD
        - POLICIES_UPLOAD
    - eventType: DATA_PRODUCT_DELETED
      activeUseCases:
        - DATA_PRODUCT_REMOVAL
    - eventType: POLICY_CREATED
      activeUseCases:
        - POLICIES_ALIGN
    - eventType: POLICY_UPDATED
      activeUseCases:
        - POLICIES_ALIGN
    - eventType: POLICY_DELETED
      activeUseCases:
        - POLICIES_ALIGN

odm:
  productPlane:
    notificationService:
      subscribeWithName: BLINDATA
      apiVersion: v2
    registryService:
      active: true
      apiVersion: v2
```

Notes:

- `STAGES_UPLOAD` on a `dev` activity skips a data product that is not in Blindata yet (warning `[#14]`). Lower
  environment stages therefore appear once the data product has reached production at least once.
- Add one `ACTIVITY_SUCCEEDED` handler with `STAGES_UPLOAD` per lower environment (`test`, `uat`, ...), or match them in
  one filter: `#root['eventContent']['activity']['name'] != 'prod'`.
- DevOps 2.0 events need the Registry V2 client (`registryService.active: true`, `apiVersion: v2`); see
  [Registry requirement](configuration/event-handling.md#registry-requirement-temporary).

## C. Multiple environments, one tenant per environment

One ODM platform with several environments, one Blindata tenant per environment, one observer instance per tenant. Each
tenant holds only the version currently deployed in its environment, and the stages of every environment with the
version deployed there, so each catalog shows where the data product is deployed.

```mermaid
flowchart LR
  ODM["ODM platform<br/>dev, prod activities"]
  ODM -->|"BLINDATA-DEV / -DEV-V2"| OD["Observer dev"]
  ODM -->|"BLINDATA-PROD / -PROD-V2"| OP["Observer prod"]
  OD -->|"dev succeeded: full upload"| TD["Blindata dev tenant<br/>dev version<br/>stages dev, prod"]
  OD -->|"prod succeeded: stage only"| TD
  OP -->|"prod succeeded: full upload"| TP["Blindata prod tenant<br/>prod version<br/>stages dev, prod"]
  OP -->|"dev succeeded: stage only"| TP
```

The instances share the same configuration, except for the values in this table:

| Setting | `dev` instance | `prod` instance |
|---|---|---|
| `server.baseUrl` | `http://blindata-observer-dev:9002` | `http://blindata-observer-prod:9002` |
| `blindata.tenantUUID` and credentials | dev tenant | prod tenant |
| `blindata.roleUuid` | role UUID in the dev tenant | role UUID in the prod tenant |
| `odm.productPlane.notificationService.subscribeWithName` | `BLINDATA-DEV` | `BLINDATA-PROD` |
| Activity name in the `ACTIVITY_SUCCEEDED` filters | `dev` | `prod` |
| `blindata.validator.active` | `false` | `true` (see [Validator](#validator)) |

Configuration of the `prod` instance:

```yaml
server:
  baseUrl: http://blindata-observer-prod:9002

blindata:
  url: https://app.blindata.io
  tenantUUID: <prod tenant uuid>
  roleUuid: <data product owner role uuid in the prod tenant>
  validator:
    active: true
  eventHandlers:
    - eventType: ACTIVITY_SUCCEEDED
      filter: "#root['eventContent']['activity']['name'] != 'prod'"
      activeUseCases:
        - STAGES_UPLOAD
    - eventType: ACTIVITY_SUCCEEDED
      filter: "#root['eventContent']['activity']['name'] == 'prod'"
      activeUseCases:
        - DATA_PRODUCT_UPLOAD
        - DATA_PRODUCT_VERSION_UPLOAD
        - QUALITY_UPLOAD
        - PROBES_UPLOAD
        - STAGES_UPLOAD
        - POLICIES_UPLOAD
    - eventType: DATA_PRODUCT_DELETED
      activeUseCases:
        - DATA_PRODUCT_REMOVAL
    - eventType: POLICY_CREATED
      activeUseCases:
        - POLICIES_ALIGN
    - eventType: POLICY_UPDATED
      activeUseCases:
        - POLICIES_ALIGN
    - eventType: POLICY_DELETED
      activeUseCases:
        - POLICIES_ALIGN

odm:
  productPlane:
    notificationService:
      active: true
      subscribeWithName: BLINDATA-PROD
      apiVersion: v2
    registryService:
      active: true
      apiVersion: v2
    policyService:
      active: true
```

The `dev` instance uses the same file with the `dev` values from the table above.

### Keeping the tenants aligned

The instances do not talk to each other: each one reacts to the events of its environment. The tenants stay consistent
only if the configurations and the reference data are aligned.

#### Observer identity

- Give every instance its own `subscribeWithName` and `server.baseUrl`. The Notification service identifies an observer
  by name: two instances with the same name overwrite each other's subscription, and only one of them receives events.
- Every instance receives every event. The filter on the activity name is what keeps an instance out of the other
  environments: the full upload runs only for the activity of the instance's environment (`== 'prod'`), the stage
  upload for all the others (`!= 'prod'`). A full-upload handler without a filter would make every tenant follow every
  deployment.

#### Data product identity

- The same descriptor must map to the same objects in every tenant. Use identical values in every instance for
  `systemNameRegex`, `systemTechnologyRegex`, `dependsOnSystemNameRegex`, `dataProducts.additionalPropertiesRegex`,
  `dataProducts.domainTeamInheritance` and `dataProducts.assetsCleanup` (see
  [Blindata Configurations](configuration/blindata-configurations.md)).
- The data product `fullyQualifiedName` links a data product across tenants. Do not change it per environment.

#### Reference data in every tenant

The upload looks up, by name, objects that it does not create. They must exist in each tenant:

- **Domains and teams** used by the descriptors, when `domainTeamInheritance` is not `OFF`.
- **Users** set as data product owners; otherwise the responsibility is not assigned (warning `[#76]`).
- **The owner role**: `roleUuid` is a UUID of the tenant, so it differs per instance (warning `[#77]` when wrong).
- **Systems** named by `dependsOn` (see
  [Port System Dependency Mapping](configuration/blindata-configurations.md#port-system-dependency-mapping)): the name
  points to a system of the tenant.
- **Probe connections**: `PROBES_UPLOAD` uses the connection named in the port property
  `probesUpload.connectionNamePropertyKey`. Either create a connection with that name in each tenant, or give each
  instance its own key (for example `x-blindataConnectionNameDev` and `x-blindataConnectionNameProd`) and set both in
  the descriptor.

#### Stages

Every tenant records the stages of every environment, so each catalog shows which version is deployed where:

- The instance of an environment runs `STAGES_UPLOAD` on `ACTIVITY_SUCCEEDED` of the other environments
  (`!= 'prod'` in the `prod` instance, `!= 'dev'` in the `dev` instance). The full-upload handler of its own
  environment includes `STAGES_UPLOAD` as well.
- A DevOps 2.0 activity uploads one stage: the activity name, with the version of the descriptor deployed by the
  activity. Blindata updates the stage with that name and leaves the other stages as they are, so the dev tenant can
  show `dev 1.3.0` and `prod 1.2.0` while the data product itself is at `1.3.0`.
- `STAGES_UPLOAD` skips a data product that is not in the tenant yet (warning `[#14]`). A tenant therefore records the
  stages of the other environments only after the first deployment in its own environment. In the usual promotion
  order (`dev` before `prod`) the prod tenant misses the `dev` stage of the first version, and receives it from the next
  `dev` deployment.
- A failed activity uploads no stage, so the stage keeps the last version that was deployed successfully.

#### Governance policies

- Subscribe every instance to `POLICY_CREATED`, `POLICY_UPDATED` and `POLICY_DELETED` with `POLICIES_ALIGN`, so that
  each tenant has the same Governance Policy Suites and Policies. `POLICIES_ALIGN` uses V1 events; with
  `apiVersion: v2` they are received by the `<name>` observer.
- `POLICIES_UPLOAD` runs with the deployment, so each tenant holds the policy results of the version it shows.

#### Validator

The validator creates a policy in the ODM Policy Service that checks a data product before it is created. It runs the
upload use cases as a dry run against the tenant of the instance that owns it.

- Activate it (`blindata.validator.active: true`) in **one instance only**, the one whose tenant has the most complete
  reference data (usually production). Validation happens when the data product version is created in ODM, before it
  is deployed anywhere, so one check covers all environments.
- If several instances must validate, give each one its own `policyEngine.name` and `policy.name`. The policy engine
  records the URL of one observer, which each instance sets to its own `server.baseUrl` at startup: instances that
  share an engine name send every evaluation to whichever instance started last, and overwrite each other's `blocking`
  flag at every restart.

See [Validator Configuration](configuration/validator.md).

#### Deletions

- Handle `DATA_PRODUCT_DELETED` with `DATA_PRODUCT_REMOVAL` in every instance. A deletion is not tied to an environment:
  an instance without the handler keeps the data product in its tenant.
- `DATA_PRODUCT_VERSION_DELETED` changes nothing in Blindata (`DATA_PRODUCT_VERSION_REMOVAL` is a no-op), so it does not
  need a handler.

#### Marketplace

`MARKETPLACE_ACCESS_REQUEST_PORTS_UPDATE` updates the grants on the ports of the provider data product. Add it only to
the instance whose tenant holds the ports that consumers access, usually production.

#### Bringing a tenant back in line

An instance that is down when an event is sent misses the change. Since every tenant follows the deployments of its
environment, running the deployment activity again for the data product (an `ACTIVITY_SUCCEEDED` for that environment)
uploads the deployed version again.

### Checklist

- [ ] One instance per tenant, each with its own `subscribeWithName`, `server.baseUrl`, tenant and credentials.
- [ ] `roleUuid` set to the owner role of each tenant.
- [ ] Extraction settings identical in every instance.
- [ ] Domains, teams, users, systems and probe connections present in every tenant.
- [ ] `ACTIVITY_SUCCEEDED` with the full upload filtered on the activity name of the environment (`==`).
- [ ] `ACTIVITY_SUCCEEDED` with `STAGES_UPLOAD` filtered on the other environments (`!=`).
- [ ] `DATA_PRODUCT_DELETED` and `POLICY_*` handled by every instance.
- [ ] Validator active in one instance only.
- [ ] Registry V2 client active in every instance (`registryService.active: true`, `apiVersion: v2`).

## D. One ODM platform per environment

Each environment has its own ODM platform and its own Blindata tenant, with one observer per pair. Each pair is a
strategy A (or B, if the ODM platform has several stages) on its own: the observers do not share a Notification
service, so they can keep the same `subscribeWithName`. Only the reference data and the extraction settings need to be
aligned, as in [Keeping the tenants aligned](#keeping-the-tenants-aligned).

Feeding several ODM platforms into a single tenant is not recommended: data products with the same
`fullyQualifiedName` in two platforms overwrite each other, and the catalog shows whichever was uploaded last.

## Descriptor-only data products next to DevOps data products

Some installations have two kinds of data products in the same tenants:

- **DevOps data products** own their code and resources. A version is built, provisioned and promoted through DevOps
  2.0 activities, and the catalog follows the deployments as in strategies B and C.
- **Descriptor-only data products** put a data contract and documentation on tables or views that already exist and
  that other teams build and run. They have no build, no provisioning and no DevOps activity: the descriptor (ports,
  schema, quality rules, semantic links) is the whole data product, often filled in from the existing schema with
  reverse provisioning.

A descriptor-only data product never produces an `ACTIVITY_SUCCEEDED`, so with B or C alone it would never reach the
catalog. For it, **publishing the version is the deployment**: once the version is published (created and approved), it
goes to every tenant.

### Marking the data products

The descriptor says which kind it is, with a custom property that the blueprint or the template of descriptor-only data
products always sets, so users never type it:

```yaml
info:
  x-descriptorOnly: true
```

DevOps data products leave it out, or set it to `false`.

### Configuration

Keep the handlers of strategy B or C as they are, and add one handler on `DATA_PRODUCT_VERSION_PUBLISHED` filtered on
the property. The same handler goes in every observer instance:

```yaml
blindata:
  eventHandlers:
    - eventType: DATA_PRODUCT_VERSION_PUBLISHED
      filter: "#root['eventContent']['dataProductVersion']['content']['x-descriptorOnly']?.toString() == 'true' or #root['eventContent']['dataProductVersion']['content']['info']?.get('x-descriptorOnly')?.toString() == 'true'"
      activeUseCases:
        - DATA_PRODUCT_UPLOAD
        - DATA_PRODUCT_VERSION_UPLOAD
        - QUALITY_UPLOAD
        - PROBES_UPLOAD
        - POLICIES_UPLOAD
    # ... the ACTIVITY_SUCCEEDED, ACTIVITY_FAILED, DATA_PRODUCT_DELETED and POLICY_* handlers of strategy B or C
```

- **How the filter works.** `DATA_PRODUCT_VERSION_PUBLISHED` carries the whole descriptor in
  `eventContent.dataProductVersion.content`. The filter accepts the property at the descriptor root or in `info`, as a
  boolean or as the string `"true"`. When the property or `info` is missing, the expression gives `false`; a filter that
  fails to evaluate also counts as not subscribed. Either way, DevOps data products are never picked up here.
- **The two paths never overlap.** A DevOps data product has no property, so it reaches the catalog only through its
  activities. A descriptor-only data product has no activity, so it reaches the catalog only at publication.
- **No `STAGES_UPLOAD`.** On publication it would upload the `lifecycleInfo` keys without a version. A descriptor-only
  data product has no stages, so the catalog shows none.
- **The gate is the publication.** No activity means no activity-based policy (for example "prod only after dev").
  Policies evaluated on version creation still apply: a blocking failure stops the publication, and nothing reaches
  any tenant.
- **Probes need a connection in every tenant.** `PROBES_UPLOAD` uses the connection named in the port property (see
  [Reference data in every tenant](#reference-data-in-every-tenant)). Create it with the same name in each tenant, or
  give each instance its own `probesUpload.connectionNamePropertyKey` and set every key in the descriptor.

```mermaid
flowchart LR
  subgraph DevOps["DevOps data product"]
    D1["Publish version"] --> D2["dev activity"] --> D3["prod activity"]
  end
  subgraph Contract["Descriptor-only data product"]
    C1["Publish version<br/>x-descriptorOnly: true"]
  end
  D2 -->|"ACTIVITY_SUCCEEDED dev"| OD["Observer dev"]
  D3 -->|"ACTIVITY_SUCCEEDED prod"| OP["Observer prod"]
  C1 -->|"VERSION_PUBLISHED"| OD
  C1 -->|"VERSION_PUBLISHED"| OP
  D1 -. "VERSION_PUBLISHED, no property: skipped" .-> OP
  OD --> TD["Blindata dev tenant"]
  OP --> TP["Blindata prod tenant"]
```

The diagram shows strategy C. With strategy B there is one observer and one tenant, and the same handler.

### Several data products on the same system

Descriptor-only data products are often defined on tables of a system that is also crawled, and several of them can
use the same system (for example one per view of the same warehouse). The upload handles this:

- **The system is matched by name** and created only if missing. An existing system is not overwritten: only an empty
  description or technology is filled in, and additional properties are merged.
- **Tables are matched by system, schema and name**, and updated or created. Each port replaces only its own list of
  tables.
- **With `assetsCleanup: true`**, a table is deleted only if it left the port and no other data product port still
  links it. A field is deleted only if its table belongs to at most one data product.

So one upload never removes another data product's table. Two things to check:

- **Use the crawled system's name.** `promises.platform`, through `systemNameRegex` and `systemTechnologyRegex`, must
  give exactly the name and technology of the system the connector crawls, and the schema must match the crawled one.
  Otherwise the upload creates a second system with duplicate tables (see
  [Promises.Platform](mapping.md#promisesplatform)).
- **Cleanup also deletes crawled tables.** With `assetsCleanup: true`, a table removed from a descriptor-only data
  product, and linked to no other data product, is deleted from the catalog even though the connector also crawls it.
  The next crawl brings it back, without the metadata added by hand. Keep `assetsCleanup: false` if that matters.

A table used by two data products is one shared object: the last upload wins on description and additional
properties, and its fields are not deleted while it is shared.

## Moving from V1 to V2

The strategies above use V2 events. The table maps the V1 handlers to their V2 equivalent.

| V1 handler | V2 handler |
|---|---|
| `DATA_PRODUCT_CREATED` | `DATA_PRODUCT_INITIALIZED` (emitted once the data product is created and approved) |
| `DATA_PRODUCT_VERSION_CREATED` | `DATA_PRODUCT_VERSION_PUBLISHED` (emitted once the version is created and approved) |
| `DATA_PRODUCT_ACTIVITY_COMPLETED`, filter `#root['afterState']['activity']['stage'] == 'prod'` | `ACTIVITY_SUCCEEDED` (and `ACTIVITY_FAILED`), filter `#root['eventContent']['activity']['name'] == 'prod'` |
| `DATA_PRODUCT_DELETED`, `DATA_PRODUCT_VERSION_DELETED` | Same name, received as V2 events |
| `POLICY_CREATED`, `POLICY_UPDATED`, `POLICY_DELETED` | No V2 equivalent: keep them, they are still received as V1 events |
| `MARKETPLACE_EXECUTOR_RESULT_RECEIVED` | No V2 equivalent: keep it |
| `DATA_PRODUCT_UPDATED`, activity started, task events | No V2 equivalent |

The V1 versions of strategies B and C are
[Example 5](configuration/event-handling.md#example-5-environment-specific-deployment-strategy-v1) in Event Handling
Configuration, with one instance per tenant for C.
