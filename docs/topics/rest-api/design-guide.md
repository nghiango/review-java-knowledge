# Design a REST API step by step

Use this walkthrough to design an API before implementing its Spring MVC controller. The example
is a customer-facing **Orders API**. It assumes order creation completes synchronously and callers
authenticate with bearer access tokens. The URLs and payloads describe a proposed contract.

## 1. Start with users, actions, and invariants

Write down who calls the API and what they must accomplish. Here a customer can create an order,
read it, list their orders, and cancel a pending order. The server determines the owner, prices,
and initial status. The client can retry a timed-out create without placing two orders. Cancellation
must not overwrite a newer fulfillment update.

Identify requirements that change the contract. For example, ask whether create means the order
has been persisted or only that work has been queued. The former can return `201 Created`.
An asynchronous design might return `202 Accepted` and a way to track progress.

## 2. Model resources and state transitions

Use `/v1/orders` for the collection and `/v1/orders/{orderId}` for a member. Items belong to the
order representation in this design, since callers create and read them with the order. Give
items independent resources if consumers need to address and modify them separately.

| Current state | Action | Result |
|---|---|---|
| New order | Customer creates with valid items | `PENDING` |
| `PENDING` | Customer requests cancellation | `CANCELLED` |
| `PENDING` | Fulfillment marks it shipped | `SHIPPED` |
| `SHIPPED` | Customer requests cancellation | Reject with `409 Conflict` if the precondition is current. |

Cancellation is a state transition, so the order remains readable. This API permits a narrow
`PATCH` for cancellation. If cancellation needs its own identifier, audit history, or processing
status, model it as a separate resource such as `POST /orders/{orderId}/cancellations`.

## 3. Choose methods, URLs, and responses together

| Operation | Request | Successful response |
|---|---|---|
| Create | `POST /v1/orders` with `Idempotency-Key` | `201 Created`, `Location`, representation, and `ETag` |
| Read | `GET /v1/orders/{orderId}` | `200 OK` with representation and `ETag`, or `304 Not Modified` for a matching `If-None-Match` |
| List | `GET /v1/orders?status=PENDING&limit=20&cursor=…` | `200 OK` with items and a next cursor when another page exists |
| Cancel | `PATCH /v1/orders/{orderId}` with `If-Match` | `200 OK` with the updated representation and new `ETag` |

See [HTTP semantics and status codes](concepts.md) for the rationale behind these choices.

## 4. Specify payloads and errors

Define separate request and response models. A create request accepts only item SKU and quantity.
Check that the list is non-empty and bounded, SKUs are valid, and quantities are positive.
The response includes the generated order ID, state, items, computed total, and currency. Define
units explicitly, such as an integer amount in currency minor units. A cancellation patch accepts
only `status: CANCELLED` and rejects unknown or disallowed fields.

Use `application/problem+json` and stable problem types for errors. Include field violations for
invalid inputs and keep internal exception details out of responses.

| Condition | Response |
|---|---|
| Malformed or invalid request, including a missing required idempotency key | `400 Bad Request` |
| Missing or invalid bearer token | `401 Unauthorized` |
| Authenticated caller lacks the required order operation scope | `403 Forbidden` |
| Order missing or outside the caller's ownership boundary | `404 Not Found` in this design |
| Reused idempotency key with different request content, or current state disallows cancellation | `409 Conflict` |
| `If-Match` does not match the current representation | `412 Precondition Failed` |
| Required `If-Match` is absent | `428 Precondition Required` |

## 5. Design access, retries, and concurrency

- **Access.** Authorize the operation and the specific order. Scope reads and writes by the
  authenticated owner or tenant, including list queries. Derive identity from authentication.
  The server should enforce the ownership check on retry as well.
- **Create retries.** Scope the idempotency key to the caller and operation. Store the key,
  normalized request fingerprint, and outcome so retries can replay the original response.
  Coordinate concurrent submissions using a unique key and an atomic write strategy. For
  the same key and different content, return `409`. Document the retention window and
  how the client should handle a request still in progress.
- **Concurrent writes.** Return a strong ETag for the order representation. For cancellation,
  require `If-Match` and perform the version and state check as part of an atomic write.
  If fulfillment updates the order first, return `412` for the older ETag. The
  client can fetch the latest representation before deciding what to do.

## 6. Design list and cache behavior

Choose a stable sort such as `createdAt DESC, id DESC`. Set a default and maximum page size.
Return an opaque cursor based on the last item's sort keys, and validate its association with
the current filters, sort, and caller. Document what happens when rows are inserted, deleted,
or change status during pagination. A cursor continuation does not freeze a snapshot.

Order details are private. For conditional GETs, use a cache policy appropriate to sensitivity,
such as `Cache-Control: private, no-cache` when client storage with revalidation is acceptable,
or `no-store` when the response should not be stored. Authenticate and authorize conditional
requests before returning `304`.

## 7. Walk through the contract as a client

The client creates an order, receives its location and version, reads or lists orders, then
cancels using the version it observed. The trace uses placeholders for a deployment and token.

```http
--8<-- "modules/10-rest-api/examples/api-design/orders.http"
```

Capture the operations and their request and response schemas in OpenAPI before implementation.
Include the bearer security scheme, required headers, pagination parameters, error schemas,
and example values. Agree on compatibility rules with consumers before evolving the API.
For instance, adding an optional response field is usually easier to support than renaming an
existing field, although consumer parsing behavior still matters.

## 8. Translate the contract into Spring and acceptance tests

Map the endpoints and request DTOs in Spring MVC. Keep ownership, state transitions, and the
transaction boundary in the application service and persistence layer. Use centralized exception
handling for Problem Details. Test the HTTP contract and the persistence behavior that makes
the guarantees hold.

| Test | Expected evidence |
|---|---|
| Create succeeds | One order exists, and `Location` points to a readable resource. |
| Retry identical or concurrent create | One order exists and the documented retry behavior is observed. |
| Same key, different payload | `409` and no extra order. |
| Another customer reads or cancels | `404` and no state change. |
| Missing or stale version on cancellation | `428` or `412` respectively, with no state change. |
| Current version but already shipped | `409` and the order remains shipped. |
| Two orders share a timestamp | Keyset pages use the ID tie-breaker and retain stable ordering. |
| Matching conditional GET | Authorized caller gets `304` without a response body. |

## Related

- [REST API design concepts](concepts.md)
- [REST API implementation examples](solutions.md)
- [Spring Security and object-level authorization](../spring-security/concepts.md)
- [Database pagination patterns](../database-sql/concepts.md#6-pagination-patterns-offset-vs-keyset)
