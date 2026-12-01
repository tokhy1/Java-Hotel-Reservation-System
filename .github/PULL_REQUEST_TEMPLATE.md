## What changed

<!-- A short description of the feature, fix, or documentation change. -->

## Feature / issue

<!-- Link the feature number, issue, or task. Example: Feature 6 — Reservations. -->

## How it was tested

<!-- Commands and results. Include the test names or a short summary. -->

```text
.\mvnw.cmd clean test
```

## Contract impact

- [ ] No shared contract changed.
- [ ] Shared contract changed and `docs/contracts.md` was updated.
- [ ] Schema changed and `sql/schema.sql`, `docs/erd.md`, mappings, and tests were updated.

## Checklist

- [ ] Layer boundaries respected (view → service → repository).
- [ ] Permission checks added for every mutation.
- [ ] Inputs validated with shared utilities.
- [ ] SQL uses `PreparedStatement` and try-with-resources.
- [ ] No plain-text passwords, card numbers, or secrets.
- [ ] Tests added and passing.
- [ ] No generated files, local databases, or IDE state committed.
- [ ] Documentation updated when needed.
- [ ] Screenshots captured for the report.
