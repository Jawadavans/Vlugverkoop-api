# Deviations from the plan (Afwijkingen van het plan van aanpak)

Compared with "Plan van aanpak - VlugVerkoop", version 1.0 of 6 October 2026. Jawad and Younes
agreed that Abram builds the whole app.

| Plan | Now | Reason |
|------|-----|--------|
| Each member builds part of the backend and the app | Abram builds the app and the backend extensions | Agreed in the team |
| Retrofit in the app | Ktor Client | Same library family as the server, and it uses `suspend` functions and kotlinx.serialization like the backend |
| Compose Navigation | Navigation 3 | Asked for in the current assignment |
| H2 in memory, filled on start | H2 in a file; in memory only in tests | Listings and reservations must survive a restart |
| `GET /vehicles?type=...` | `GET /listings?type=...`; `/cars`, `/motorcycles` and `/scooters` stay | A listing adds seller, district and status to a vehicle |
| GPS stores the location of the vehicle | Other users only see the district | Privacy: a seller's home must not be traceable |
| Chat is out of scope | Chat is in scope | Added by the current assignment |
| Not in the plan | Reservations with conflict handling | Abram's own complex feature |
| Not in the plan | Sharing a live location in a chat | Added by the current assignment |
| Not in the plan | Reviews and reporting abuse | Added by the current assignment |
| Not in the plan | Saved searches | Added by the current assignment |
| Not in the plan | Map with MapLibre | Added by the current assignment |
| Routes, service, repository | Routes and repository; business rules in the model classes | Fewer layers to explain while there is little logic |
| `VehicleFactory` | A `when` on the vehicle type | One expression does the same job |
| Strategy pattern for filters | Strategy pattern for the price indication; filters are plain conditions | Simpler |
| Old vehicle routes open to everyone | Changing needs a login | Accounts exist now; nobody should change data anonymously |
| Not in the plan | `GET /districts` | Picking a place by hand when PDOK fails or there is no location permission |
| Fuel, body type and transmission on a vehicle | Not built | Not part of period 1 or the current assignment |
| A service layer for every feature | Only reservations have a service (`ReservationService`) | Only there is real logic around a transaction |
| Plain HTTP in the app | Only in the debug build, and only to the computer the emulator runs on | A release build must use HTTPS |
