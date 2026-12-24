# Reservations

A buyer asks to reserve a listing, the seller answers, and the sale is completed. The difficult part is
that two people can act on the same listing at the same moment.

## Routes

All of them require logging in.

| Route | Who | Answer |
|---|---|---|
| `POST /listings/{id}/reservations` | a buyer | 201 |
| `GET /me/reservations?role=buyer\|seller` | yourself | 200 |
| `GET /reservations/{id}` | buyer or seller | 200, others get 404 |
| `POST /reservations/{id}/accept`, `/reject`, `/complete` | seller | 200 |
| `POST /reservations/{id}/cancel` | buyer; after accepting also the seller | 200 |

The four actions send `{"version": n}`: the version the user was looking at.

| Status | When |
|---|---|
| 403 | your own listing, or an action of the other side |
| 404 | no such listing or reservation, or the reservation is not yours |
| 409 | not available, already asked, expired, impossible in this state, changed in the meantime, or two people at exactly the same moment |

A refusal that a status code alone does not explain also carries a `code`: `NOT_AVAILABLE`,
`ALREADY_REQUESTED`, `EXPIRED`, `CHANGED`, `INVALID_STATE`, `BUSY`, `OWN_LISTING` or `WRONG_ROLE`. The app
shows its own Dutch or English text for it.

The answer of a reservation holds `status`, `version`, `price`, `expiresAt`, `secondsLeft`, `yourRole` and
`actions`. `actions` is computed from the State pattern, so the app shows exactly the buttons the server
will accept.

## States

```mermaid
stateDiagram-v2
    [*] --> REQUESTED : buyer asks
    REQUESTED --> ACCEPTED : seller accepts
    REQUESTED --> REJECTED : seller rejects
    REQUESTED --> CANCELLED : buyer cancels
    REQUESTED --> EXPIRED : 48 hours
    ACCEPTED --> COMPLETED : seller completes
    ACCEPTED --> CANCELLED : buyer or seller cancels
    ACCEPTED --> EXPIRED : 48 new hours
    REJECTED --> [*]
    CANCELLED --> [*]
    EXPIRED --> [*]
    COMPLETED --> [*]
```

Everything not drawn is refused.

| Reservation goes to | Listing |
|---|---|
| `ACCEPTED` | `RESERVED`, and all other open requests are `REJECTED` |
| `CANCELLED` or `EXPIRED` from `ACCEPTED` | `AVAILABLE` again |
| `COMPLETED` | `SOLD` |

## State pattern

```mermaid
classDiagram
    class Reservation {
        +ReservationState state
        +Instant expiresAt
        +accept(by, clock) Reservation
        +reject(by, clock) Reservation
        +cancel(by, clock) Reservation
        +complete(by, clock) Reservation
        +expireIfDue(clock) Reservation
    }
    class ReservationState {
        <<sealed interface>>
        +canExpire Boolean
        +accept(by) ReservationState
        +reject(by) ReservationState
        +cancel(by) ReservationState
        +complete(by) ReservationState
        +expire() ReservationState
    }
    class Requested
    class Accepted
    class Rejected
    class Cancelled
    class Expired
    class Completed
    Reservation --> ReservationState
    ReservationState <|.. Requested
    ReservationState <|.. Accepted
    ReservationState <|.. Rejected
    ReservationState <|.. Cancelled
    ReservationState <|.. Expired
    ReservationState <|.. Completed
```

The interface refuses every action; a state overrides only what it allows. `Reservation` checks the time,
the states check the person.

**Sealed interface or an enum with `when`?** With six states the difference is small. The sealed interface
keeps the rules of one state together. An enum is shorter and shows the whole table at once. Neither one
catches a forbidden transition at compile time. It fits here because the rules differ per state and per
person.

## The database

```mermaid
erDiagram
    listings ||--o{ reservations : has
    users ||--o{ reservations : asks
    reservations {
        int id PK
        int listing_id FK
        int buyer_id FK
        string status
        double price "when asked"
        long created_at "ms since 1970"
        long expires_at "ms since 1970"
        int version
        int accepted_listing_id UK "NULL unless ACCEPTED"
        int open_buyer_id "NULL unless REQUESTED, unique with listing_id"
    }
```

Two rules are guarded by the database itself, so a mistake in the code cannot break them:

- at most one `ACCEPTED` per listing: unique index on `accepted_listing_id`;
- at most one open request per buyer per listing: unique index on (`listing_id`, `open_buyer_id`).

H2 allows any number of NULLs in a unique index, so finished reservations never collide
(`ReservationConflictTest` checks this).

## Two people at the same moment

Three layers, each for its own case.

1. **A row lock.** Every transaction that writes first locks the listing row with `SELECT ... FOR UPDATE`,
   then reads the reservations again. Transactions about one listing take turns. Everyone locks in the same
   order (listing, then reservations), so there is no deadlock between them.
2. **A version.** The update of a reservation has `WHERE id = ? AND version = ? AND status = ?`. A user who
   looked at an old screen changes nothing.
3. **Unique indexes**, as the last safety net.

```mermaid
sequenceDiagram
    participant P1 as App of the seller, phone 1
    participant A as Server: accept 1
    participant DB as H2
    participant B as Server: accept 2
    participant P2 as App of the seller, phone 2
    Note over P1,P2: two different requests for one listing are accepted at the same moment
    P1->>A: POST /reservations/1/accept {"version": 0}
    P2->>B: POST /reservations/2/accept {"version": 0}
    A->>DB: read reservation 1 (which listing?)
    B->>DB: read reservation 2 (which listing?)
    A->>DB: SELECT listing FOR UPDATE
    DB-->>A: locked, AVAILABLE
    B->>DB: SELECT listing FOR UPDATE
    Note over DB,B: accept 2 waits for the lock
    A->>DB: listing = RESERVED (WHERE status and version still match)
    A->>DB: reservation 1 = ACCEPTED (WHERE version = 0)
    A->>DB: reservation 2 = REJECTED
    A->>DB: COMMIT
    A-->>P1: 200, ACCEPTED
    DB-->>B: locked, RESERVED
    B->>DB: read reservation 2 again
    DB-->>B: REJECTED
    B->>B: REJECTED cannot be accepted
    B->>DB: ROLLBACK
    B-->>P2: 409, code INVALID_STATE
    Note over P2: shows "That is no longer possible for this reservation."
    P2->>B: GET /reservations/2
    B-->>P2: REJECTED, no actions
```

The loser gets `INVALID_STATE`, not `CHANGED`: the winner already rejected the other request, so the state
refuses before the version is looked at. The app shows the message and loads the reservation again
(`ReservationDetailViewModel.perform`).

The transactions use isolation level READ COMMITTED (set in `connectDatabase`), so after waiting for the
lock, `B` reads what `A` committed.

### What each layer catches

Checked by removing one layer and running all tests:

| Removed | Tests that fail |
|---|---|
| the version in the `WHERE` | `an action with an old version is refused`, `of cancelling and accepting at the same moment exactly one succeeds` (both got 200) |
| the row lock | `a request during accepting never stays open on a reserved listing`, `deleting during a request never leaves an open reservation`, `waiting too long for a lock gives 409` |

`of two accepts over two database connections exactly one succeeds` stays green without the version: the
second accept waits for the lock, reads its reservation again, finds `REJECTED`, and the state refuses.

The version is needed even with the lock. After the seller accepts, a cancel by the buyer is a *valid* step
(`ACCEPTED` to `CANCELLED`); only the version shows that the buyer had not seen the accept.

### Time-outs, deadlocks and retries

H2 reports waiting too long for a lock as SQL state `HYT00` and a deadlock as `40001`. `StatusPages` turns
those, `90131` and `23505` into 409.

Exposed runs a transaction again after **any** `SQLException`, three times in total (`maxAttempts`, set
explicitly as `TRANSACTION_ATTEMPTS`). That is safe here: each attempt locks, reads and checks again, and
a transaction block does nothing outside the database. `H2LockingTest` shows the retry.

## Expiry

A request runs out after 48 hours; accepting starts a new 48 hours. On exactly 48 hours it has expired.

Three things set `EXPIRED`:

1. a task that runs at startup and then every minute, and stops with the server;
2. every action, after locking the listing;
3. reading a reservation or the history.

An expired reservation is saved **and** answered with 409. An exception inside the transaction would roll
the saving back, so `perform` returns a value from the transaction and throws after the commit. A new buyer
also succeeds when the task has not run yet, because asking expires old reservations first.

Each transaction takes one moment from the clock, **after** it has the lock, and uses it for every rule. So
nothing expires halfway, and an accept that had to wait until after the deadline is refused.
Times are stored as milliseconds since 1970, so time zones and summer time cannot move a deadline. Tests use
a clock they move themselves.

## Deleting a listing

| Listing | `DELETE /listings/{id}` |
|---|---|
| available, never asked for | the listing and the vehicle are removed |
| available, with reservations | `WITHDRAWN`, open requests `REJECTED`, history stays |
| reserved, sold or withdrawn | 409 |

A withdrawn listing is visible to its seller and to people who once asked for it.

## `suspend` in Kotlin and `suspended` in SQL Server

The words look alike and mean different things.

**`suspend` (Kotlin)** marks a function that can pause without keeping its thread busy. The thread goes
on with other work and the function continues later. It is about *our code*.

**`suspended` (SQL Server)** is the status of a session whose query cannot continue because it waits for
something: a locked row, a disk read, memory. SQL Server has set it aside until that thing is free. It is
about *the database's work*. You can see it in `sys.dm_exec_requests`.

We use H2, not SQL Server, but the same waiting happens. `H2LockingTest.a second transaction waits for a
locked row` shows it: the second transaction asks for a locked row and does not return until the first one
commits, then it sees the new value.

While it waits, the JDBC call **blocks** its thread: JDBC knows nothing about `suspend`. That is why
`Database.query` is a `suspend` function that moves the blocking call to `Dispatchers.IO`. The request
suspends (Kotlin), an IO thread blocks, and inside the database the transaction waits.
