# Validator Configuration

The Observer includes a feature that automatically generates a Policy within the Policy Service, which is evaluated
before creating a DataProduct or DataProductVersion.

In the configuration, the policy can be set to blocking, ensuring that the data product is created only if it meets
compliance requirements. It verifies that the data product contains all necessary elements required by Blindata and can
be uploaded without issues.

At startup the Observer looks up the policy by name. If it does not exist, the Observer creates it. If it exists and its
blocking flag or its evaluation events differ from the configuration, the Observer updates it (the Policy Service stores
the change as a new version of the same policy). Changing `policy.blocking` and restarting the Observer is therefore
enough to switch an existing policy between blocking and non-blocking.

The Observer also checks the policy engine: if its adapter URL differs from `server.baseUrl`, the Observer updates it,
so that the Policy Service keeps sending evaluations to the Observer after its address changes.

When validation fails, the validator returns a list of warning messages. Each message is prefixed with a unique **error code tag** (e.g. `[#82]`, `[#100]`) so you can look up the meaning in the [Validator Error Codes](../validator-error-codes.md) documentation.

## Basic Validator Configuration

```yaml
blindata:
  validator:
    active: true
    policyEngine:
      name: blindata-validator-engine
    policy:
      name: blindata-data-product-validation
      blocking: true  # Set to false for non-blocking validation
```

## Validator Parameters

| Parameter           | Type    | Default                            | Description                                     |
|---------------------|---------|------------------------------------|-------------------------------------------------|
| `active`            | boolean | false                              | Enable/disable automatic validation             |
| `policyEngine.name` | string  | blindata_observer_validator        | Name of the policy engine                       |
| `policy.name`       | string  | blindata_observer_validator_policy | Name of the generated policy                    |
| `policy.blocking`   | boolean | true                               | Whether validation blocks data product creation |

