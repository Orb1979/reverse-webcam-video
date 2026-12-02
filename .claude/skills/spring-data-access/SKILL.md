---
name: spring-data-access
description: Database access and transaction conventions for the Spring application, independent of the persistence technology (JPA, JDBC, jOOQ, R2DBC, etc.). Use when adding or changing repositories, queries, transactions, schema migrations, or indexes, or when diagnosing slow queries and N+1 problems.
---

# Data Access & Transactions

## Identify the persistence technology first

Check the build file and the existing repositories to see what the project uses. Do not assume JPA or Hibernate. Follow the project's existing approach, and ask before introducing a new persistence library.

## Transactions

- Put `@Transactional` on service methods, not on controllers or repositories.
- Use `@Transactional(readOnly = true)` for reads.

## Schema changes

- Manage schema changes with migrations (e.g., Flyway).
- A schema change is a significant-impact change: confirm with the user before making one.

## Queries and performance

- Add proper indexes and optimize queries.
- Avoid the N+1 problem: when loading collections or related data, fetch it in one query or batch (joins, batch loading, projections) instead of one query per row. Use the mechanism the project's persistence technology provides.
