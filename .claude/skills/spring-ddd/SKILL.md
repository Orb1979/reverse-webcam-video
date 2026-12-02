---
name: ddd
description: Pragmatic DDD layering for Java/Spring services. Use when adding or changing aggregates, services, repositories, controllers or DTOs.
---

# Pragmatic DDD

## Layers

- **Domain**: entities and `*Repository` port interfaces in plain Java. Business behavior lives in entities. No Spring Data types.
- **Application**: one `*UseCase` interface per aggregate, implemented by one `*Service` class per aggregate. DTOs and exceptions live here. Services orchestrate and map DTO <-> entity.
- **Presentation**: controllers depend on `*UseCase` only. DTOs in and out; never expose entities.
- **Infrastructure**: `*RepositoryImpl` implements the domain port and delegates to a private final persistence delegate (e.g. a Spring Data repository).

## Call flow

```
Controller -> UseCase (Service) -> Repository port -> RepositoryImpl -> persistence delegate -> DB
```

## Dependency direction

```
Presentation -> Application -> Domain <- Infrastructure
```

- Domain imports nothing from other layers.
- Infrastructure implements Domain ports.
- Presentation never touches Domain or Infrastructure directly.

## Don'ts

- No commands-in/domain-out; DTOs cross the Application <-> Presentation boundary.
- No interface per operation; one per aggregate.
- No persistence framework repositories injected into services or controllers; use the domain port.
