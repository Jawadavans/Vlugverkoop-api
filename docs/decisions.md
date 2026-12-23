# Decisions

Choices made while building, with the reason. Choices that differ from the team's plan are in
[deviations-from-plan.md](deviations-from-plan.md).

## Phase 3: reservations

| Choice | Why | Rejected |
|---|---|---|
| State pattern with a sealed interface | The rules differ per state and per person; each state keeps its own rules | Enum with one large `when`: shorter, but all rules in one place |
| Time is checked in `Reservation`, not in the states | One place for the 48 hours | A time check in every state |
| Row lock on the listing, plus a version on the reservation | The lock makes transactions take turns; the version catches a user with an old screen | Only one of the two |
| Isolation READ COMMITTED, set explicitly | After waiting for the lock a transaction must see the newest data | SERIALIZABLE: more aborted transactions |
| Exposed keeps 3 attempts | Safe: a block only reads and writes the database and checks everything again | 1 attempt: more 409 answers for nothing |
| Times as milliseconds since 1970 | No time zone or summer time problems, exactly 48 hours stays exact | Timestamp columns |
| One moment per transaction, read after the lock | A reservation cannot expire halfway through an action, and waiting for a lock cannot make a late action succeed | Asking the clock in every rule, or before the lock |
| Error answers carry a `code` where the status is not enough | The app shows Dutch or English; it must not show the server's text | Matching the English text in the app |
| Someone else's reservation gives 404, not 403 | Its existence is private | 403, as for listings, which are public |
| Own listing gives 403, not available gives 409 | 403: never allowed; 409: not now | |
| The answer lists the allowed `actions` | The app does not repeat the rules | Rules in the app as well |
| Deleting a withdrawn listing gives 409 | It is already gone for others; nothing to do | 204 again |
| Someone who once asked can still open a withdrawn listing | History | Only the seller |

## Phase 4: the Android app

| Choice | Why | Rejected |
|---|---|---|
| Objects built by hand in `AppContainer` | A handful of objects; the dependencies are readable | Hilt |
| `ApiClient` puts the full server address in front of each path | One line that is easy to follow | Ktor's `defaultRequest` |
| Token encrypted with an Android Keystore key, stored in DataStore | `EncryptedSharedPreferences` is deprecated | Plain DataStore |
| Three digits after a dot or comma are thousands | The app shows prices like 18.750, so people type that | Always reading a dot as a decimal point |
| Extra permission and cleartext HTTP only in the debug source set | A release build must not have them | One manifest for both |
| Password fields use `OutlinedTextField` with `PasswordVisualTransformation` (deprecated, works) | The replacement wants its own text state, apart from the ViewModel | `OutlinedSecureTextField` |
| Room 2.8.5 (when the cache comes, phase 6) | Well documented and what the course material uses | Room 3 |
| Coil comes in phase 6 | There are no pictures before that | Adding it unused |

## Phase 5: reservations in the app

| Choice | Why | Rejected |
|---|---|---|
| Buttons only for the server's `actions` | The rules stay in one place | Repeating the state rules in the app |
| Every action asks "are you sure?" | Nothing can be undone | Confirming only cancel |
| A screen reloads each time it becomes active, the list also has a refresh button | Simple and enough | Polling or push messages |
| Time left counts down from `secondsLeft` | The phone's clock may be wrong | Comparing `expiresAt` with the phone's clock |


## Phase 6: photos, distance, favourites, saved searches

| Choice | Why | Rejected |
|---|---|---|
| Photos are files in `photos.directory`, the database holds the names | The assignment asks for it | Bytes in the database, which would keep both in one place |
| The server writes every photo again as JPEG | That drops all metadata, including the GPS position | Removing only the GPS tags |
| Distance is measured to the centre of the district | With the exact spot, asking from three places gives away where someone lives | The exact spot, even rounded |
| Listings carry the centre of their district | The map needs a point, and it says no more than the district name | A separate call per district |
| The distance filter runs in Kotlin, after the database | A few lines that are easy to test; fine for the size of this project | The haversine formula in SQL |
| Favourites and saved searches are on the server | The assignment says they belong to the account | Only on the phone |
| A saved search holds a district, never the phone's position | Where someone is does not need to be stored | Storing coordinates |
| At most 20 saved searches | Stops one account from filling the table | No maximum |
| Coil reads the chosen photo before sending | One function for camera and gallery; it turns the picture upright and works from Android 8 | `ImageDecoder` (Android 9+) plus the ExifInterface library |
| CameraX writes to one file in the cache | Simple, and nothing is added to the gallery | Keeping the picture in memory |
| The system photo picker | Needs no permission, so it still works when the camera is refused | Reading the gallery with a permission |
| Location with Android's `LocationManager`, asked once | No Google Play services needed | Fused Location Provider from Play services |
| High accuracy when the precise permission is given | With the default ("balanced") Android leaves the GPS off; on the emulator no place was ever found | The default quality |
| One circle per district on the map, with a count | All listings of a district have the same point | A marker per listing, which would overlap |
| Map tiles from OpenFreeMap | Free and without a key; credits shown by MapLibre | Google Maps (needs a key and a payment account) |

## Phase 7: reviews and reports

| Choice | Why | Rejected |
|---|---|---|
| A review points to its reservation only | Buyer and seller follow from it and cannot disagree with it | Storing both again |
| A review needs stars and a text, and cannot be changed | The assignment asks for both; nothing to explain about editing | Stars only; editing afterwards |
| Reading a seller's reviews needs no account | A buyer looks before registering | Only logged in |
| One report per person per listing or user; reporting again gives 204 | One account cannot fill the table | Unlimited reports |
| A reported listing is withdrawn instead of deleted | Deleting would remove what was reported | Deleting it and the reports |

## Phase 8: chat and live location

| Choice | Why | Rejected |
|---|---|---|
| Polling every 3 seconds, only while the chat is visible | Ordinary requests, the same security and tests as the rest | WebSockets; push notifications |
| One conversation per buyer and listing; the seller follows from the listing | Cannot disagree with the listing | A conversation between two users about anything |
| Outsiders get 404 | They do not even learn that the conversation exists | 403 |
| A listing with messages is withdrawn instead of deleted | The chat stays with the buyer | Deleting the chat with the listing |
| Start (POST) and update (PUT) of a location are separate | A late update cannot switch sharing on again | One "upsert" |
| A share always lasts 30 minutes, with a stop button | The maximum of the assignment; one choice less | Choosing a duration |
| A share also ends after 60 seconds without a new position | A killed app cannot send "stop" | Trusting the app |
| Leaving the chat or the app stops sharing; turning the phone does not | The stop button is only in the chat, so sharing is never invisible | Sharing while elsewhere in the app |
| A live position is the only exact position another user ever gets | The user asks for it, sees that it is on, and can stop it | Showing only the district |

## Phase 9: finishing

| Choice | Why | Rejected |
|---|---|---|
| Diagrams as Mermaid text in `docs/diagrams.md` | Changes are visible in a commit, and GitHub draws them | Pictures from a drawing program |
| Several small class diagrams | Each one can be explained on its own | One diagram with every class |
| Short names in the tab bar ("Verkopen", "Reserveren") | With five tabs "Reserveringen" was cut in the middle of the word | A smaller font; hiding the names |
| The second person in the demo is a `.http` file | One emulator is enough | Two emulators |

## Last round: price indication and plate check in the app

| Choice | Why | Rejected |
|---|---|---|
| The price indication is shown right after saving a new listing, not while typing | The existing route can only judge a stored vehicle, and it had to stay as it is | A new server route; rebuilding the formula in the app; storing a temporary vehicle, which would change the comparisons of others |
| After placing, a step in the form with "View listing" and "Change the price"; Back goes on to the listing | The seller can act on the answer, and cannot save the same vehicle twice | A dialog; going back to the filled-in form |
| A failed indication does not undo or block placing | The listing already exists | Treating it as a failed save |
| The plate is optional and not stored | The app works without RDW; no extra data about people | A required plate; storing it with the listing |
| RDW data only overwrites what RDW knows | Price, mileage and place typed by the seller stay | Replacing the whole form |
| Back on the map runs "show list", not the toggle | A quick double Back cannot open the map again | Toggle |
| A search button next to the keyboard's search key | Visible for who does not know the key | Only the keyboard key |
