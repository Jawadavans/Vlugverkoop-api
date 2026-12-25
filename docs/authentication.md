# Accounts, logging in and permissions

## The routes

| Route | Login | What it does |
|-------|-------|--------------|
| `POST /auth/register` | no | New account. Body: `email`, `password`, `displayName`. Answers with a token. |
| `POST /auth/login` | no | Body: `email`, `password`. Answers with a token. |
| `GET /me`, `PUT /me` | yes | Your account. `PUT` changes the display name only. |
| `GET /me/listings` | yes | Your own listings, whatever their status |
| `GET /listings`, `GET /districts` | no | Available listings; places to pick from |
| `GET /listings/{id}` | optional | A withdrawn listing is only shown to its seller |
| `POST /listings`, `PUT`/`DELETE /listings/{id}` | yes | Place, change, delete |
| `GET` on `/cars`, `/motorcycles`, `/scooters` | no | As before |
| `POST`/`PUT`/`DELETE` on those | yes | As before, but logged in |

## From logging in to a protected request

1. The app sends `POST /auth/login` with the email address and the password.
2. `accountRoutes` looks up the hash that belongs to the address (`UserRepository.findCredentials`).
3. `PasswordHasher.matches` lets bcrypt hash the sent password with the same salt and compares.
4. When it matches, `TokenService.createToken` makes a token that holds the user id, the issuer and
   the moment it expires, and signs it with `JWT_SECRET`.
5. The app keeps the token and sends it with each protected request:
   `Authorization: Bearer <token>`.
6. Such a route sits inside `authenticate(AUTH_JWT) { ... }`. Before the route runs, Ktor checks the
   signature, issuer and expiry date (`tokens.verifier`), and `validate` checks that the user still
   exists. A failure is answered with 401 and the route never runs.
7. The route asks `call.userId()` who is calling. It never takes that from the request body.

A token is **signed, not encrypted**: anyone who has it can read what is in it. That is why it holds
only the user id and no email address. Changing one character makes the signature wrong.

## Passwords

We store a **bcrypt hash**, never the password. A hash cannot be turned back into the password.

- A **salt** is a random value, different for every account, that is hashed together with the
  password and kept inside the stored hash. Two people with the same password get different hashes,
  and an attacker cannot use one precomputed table for everybody.
- **Plain SHA-256 is not enough** because it is made to be fast: a graphics card tries billions of
  passwords per second. bcrypt is slow on purpose. Its `cost` (12 here) says how much work one hash
  is; one step higher doubles it.
- bcrypt reads at most **72 bytes**, so that is the maximum length. It counts bytes, not letters:
  `é` is two bytes.
- Hashing is calculating, not waiting. It runs on `Dispatchers.Default`, which has one thread per
  processor core. `Dispatchers.IO` is for waiting and would start many calculations at once that all
  fight for the same cores. Either way the request threads stay free.
- An unknown address and a wrong password give the same 401. For an unknown address a dummy hash is
  checked, so the answer also takes as long.
- Login is limited to 10 attempts per minute per IP address (429 after that).
- Requests with a password are not data classes, and database errors are logged without their
  message, so no password or hash reaches the log. `AccountRoutesTest` checks this.

## 401 or 403

- **401 Unauthorized**: we do not know who you are. No token, an expired or forged token, or a user
  that no longer exists. Example: `PUT /listings/1` without a token.
- **403 Forbidden**: we know who you are, and you may not do this. Example: Daan sends
  `PUT /listings/1`, but listing 1 is Sanne's (`ownListingOrRespond`).

## Changing a listing: `version`

Every listing has a `version` that starts at 0 and goes up with every change. The app sends back the
version it was showing. The server checks and changes in **one** statement:

```sql
UPDATE listings SET version = 1, ... WHERE id = 13 AND version = 0 AND status = 'AVAILABLE'
```

1. Sanne opens listing 13 on her phone and on her laptop. Both show version 0.
2. The phone saves a price of 20500. One row matches; the version becomes 1.
3. The laptop saves 19000 with version 0. **No row matches**, so nothing changes. The server answers
   409 with the listing as it is now, and the app can show the new price.

Reading the version first and updating afterwards would leave a gap in which another request can
slip through. With one statement the database locks the row: a second request waits, then sees
version 1. `ListingChangeRoutesTest` sends two changes at the same moment, 25 times.

This is **optimistic locking**: nothing is locked while the user is typing; a conflict is noticed
when saving.

## The district and PDOK

A seller sends either `districtCode` (from `GET /districts`) or `latitude` and `longitude`. With
coordinates the server asks the PDOK Locatieserver for the district, **before** the database
transaction and with a time-out of 3 seconds per request (a district we do not have yet takes two
requests). When that fails the answer is 422 and the seller picks
a district. PDOK also answers for a spot at sea or abroad, with the nearest address; an address more
than 2 km away is not accepted.

PDOK's terms (service catalogue for users, October 2023): free to use, send a `Referer` header, no
bulk use through this API, licence per data set in the Nationaal Georegister. We found no limit on
the number of requests. The district names and centres come from CBS and Kadaster.

Tests never call the real service: they use a fake, or an address where nothing listens.

## The secret

`JWT_SECRET` comes from the environment and is not in git. Without a value of at least 32 characters
the server does not start. See [the README](../README.md#1-run-the-server).

## Known limitations

- **Vehicles without a listing have no owner.** Every logged-in user can change or delete them.
- No refresh tokens, on purpose: after 24 hours you log in again. Logging out means the app forgets
  the token; the token itself stays valid until it expires.
- A password cannot be changed yet.
- Registering an address that exists gives 409, so someone can find out that it is registered.
  Registering is not rate limited.
- The server speaks plain HTTP. That is fine on your own computer; a real server needs HTTPS.
- Deleting a listing works in every status. Reservations (phase 3) change that.
