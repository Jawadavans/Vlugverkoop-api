# Diagrams

These diagrams follow the code. When a class or table changes, change its diagram too.

- [Class diagrams](#class-diagrams): vehicles and listings, price indication, chat and live location,
  layers of the server and the app.
- [Class diagram of the reservation State pattern](reservations.md#state-pattern)
- [Sequence diagram: two accepts at the same moment](reservations.md#two-people-at-the-same-moment)
- [ERD](#erd): every table.

## Class diagrams

The diagrams show what matters for understanding the design, not every property.

### Vehicles and listings

```mermaid
classDiagram
    class Vehicle {
        <<abstract>>
        +Int id
        +String brand
        +String model
        +Int year
        +Double price
        +Int mileage
        +calculateListingFee() Double
        #valueFactor() Double
        +estimatedValue(currentYear) Double
    }
    class Validatable {
        <<interface>>
        +validate() List~String~
    }
    class Car {
        +Int doors
    }
    class Motorcycle {
        +Int engineCc
        +Int powerKw
        +MotorcycleStyle style
        +LicenseCategory licenseCategory
    }
    class Scooter {
        +Int maxSpeedKmh
        +PlateColor plateColor
    }
    class Listing {
        +Int id
        +ListingStatus status
        +Int version
        +List~Int~ photoIds
    }
    class Seller {
        +Int id
        +String displayName
    }
    class District {
        +String name
        +String city
        +Double centerLatitude
        +Double centerLongitude
    }

    Vehicle <|-- Car
    Vehicle <|-- Motorcycle
    Vehicle <|-- Scooter
    Validatable <|.. Car
    Validatable <|.. Motorcycle
    Validatable <|.. Scooter
    Listing --> Vehicle
    Listing --> Seller
    Listing --> District
```

`Listing` has no property for the exact location, so no response can contain it by accident.

### Price indication (Strategy pattern)

```mermaid
classDiagram
    class PriceIndicator~T~ {
        -PricingRules~T~ rules
        +indicate(vehicle, allVehicles) PriceIndication
    }
    class PricingRules~T~ {
        <<interface>>
        +Double percentPerYear
        +Double percentPer1000Km
        +isComparable(target, other) Boolean
    }
    class CarPricingRules
    class MotorcyclePricingRules
    class ScooterPricingRules
    class PriceIndication {
        +Int vehicleId
        +Double askingPrice
        +Int indicationPrice
        +Double differencePercent
        +PriceLabel label
        +List~Int~ comparedWithIds
    }

    PriceIndicator --> PricingRules
    PricingRules <|.. CarPricingRules
    PricingRules <|.. MotorcyclePricingRules
    PricingRules <|.. ScooterPricingRules
    PriceIndicator ..> PriceIndication : creates
```

### Chat and live location

```mermaid
classDiagram
    class Conversation {
        +Int id
        +Int listingId
        +String vehicleName
        +isMember(userId) Boolean
        +otherThan(userId) ChatMember
    }
    class ChatMember {
        +Int id
        +String displayName
    }
    class Message {
        +Int id
        +Int senderId
        +String text
        +Instant sentAt
    }
    class LiveLocation {
        +Int userId
        +Double latitude
        +Double longitude
        +Instant updatedAt
        +Instant expiresAt
    }
    class ChatRepository {
        +findOrCreate(listingId, buyerId)
        +findForUser(conversationId, userId)
        +findByUser(userId)
        +messages(conversationId, after)
        +addMessage(conversationId, senderId, text)
    }
    class LiveLocationRepository {
        +start(conversationId, userId, latitude, longitude)
        +update(conversationId, userId, latitude, longitude)
        +stop(conversationId, userId)
        +find(conversationId)
        +removeEnded()
    }

    Conversation --> "2" ChatMember : buyer and seller
    ChatRepository ..> Conversation
    ChatRepository ..> Message
    LiveLocationRepository ..> LiveLocation
```

The seller of a conversation is not stored: it follows from the listing.

### Layers of the server

```mermaid
classDiagram
    direction LR
    class Routes {
        listingRoutes, reservationRoutes,
        chatRoutes, liveLocationRoutes, ...
    }
    class ReservationService {
        +request(listingId, buyerId)
        +perform(action, reservationId, userId, version)
        +expireAllDue()
    }
    class Repositories {
        ListingRepository, ReservationRepository,
        ChatRepository, UserRepository, ...
    }
    class Tables {
        Exposed table objects
    }
    class H2 {
        database file
    }

    Routes --> ReservationService : reservation actions
    Routes --> Repositories : everything else
    ReservationService --> Tables
    Repositories --> Tables
    Tables --> H2
```

### Layers of the app (MVVM)

The chat is the example; every screen is built the same way.

```mermaid
classDiagram
    direction LR
    class ChatScreen {
        <<composable>>
        shows ChatUiState
    }
    class ChatViewModel {
        +StateFlow~ChatUiState~ state
        +poll()
        +send()
    }
    class ChatRepository {
        <<interface>>
        +open(listingId)
        +messages(conversationId, after)
        +send(conversationId, text)
    }
    class ApiChatRepository
    class FakeChats {
        <<in the tests>>
    }
    class ApiClient {
        Ktor client, adds the token
    }

    ChatScreen --> ChatViewModel : reads state, calls functions
    ChatViewModel --> ChatRepository
    ChatRepository <|.. ApiChatRepository
    ChatRepository <|.. FakeChats
    ApiChatRepository --> ApiClient
```

The screen holds no logic, the view model knows no HTTP, and a test replaces the repository with a
fake one. `AppContainer` in `VlugVerkoopApp.kt` makes these objects once.

Only the listing list is also kept on the phone (Room, through `ListingCache`), so it can be shown
without a connection.

## ERD

All sixteen tables from `database/Tables.kt`. `UK` is a unique column; rules over two columns are
listed below the diagram.

```mermaid
erDiagram
    users ||--o{ listings : sells
    districts ||--o{ listings : "is in"
    vehicles ||--o| listings : "offered as"
    vehicles ||--o| cars : "is a"
    vehicles ||--o| motorcycles : "is a"
    vehicles ||--o| scooters : "is a"
    listings ||--o{ listing_photos : has
    listings ||--o{ reservations : has
    users ||--o{ reservations : asks
    reservations ||--o| reviews : "reviewed by"
    users ||--o{ favorites : marks
    listings ||--o{ favorites : "marked in"
    users ||--o{ saved_searches : keeps
    districts |o--o{ saved_searches : "searches from"
    users ||--o{ reports : writes
    listings |o--o{ reports : "reported in"
    users |o--o{ reports : "reported in"
    listings ||--o{ conversations : "is about"
    users ||--o{ conversations : "buyer in"
    conversations ||--o{ messages : contains
    users ||--o{ messages : sends
    conversations ||--o{ live_locations : "shared in"
    users ||--o{ live_locations : shares

    users {
        int id PK
        string email UK
        string display_name
        string password_hash
    }
    districts {
        string code PK
        string name
        string city
        double center_latitude
        double center_longitude
    }
    vehicles {
        int id PK
        string type
        string brand
        string model
        int build_year
        double price
        int mileage
    }
    cars {
        int id PK
        int vehicle_id FK, UK
        int doors
    }
    motorcycles {
        int id PK
        int vehicle_id FK, UK
        int engine_cc
        int power_kw
        string style
        string license_category
    }
    scooters {
        int id PK
        int vehicle_id FK, UK
        int max_speed_kmh
    }
    listings {
        int id PK
        int seller_id FK
        int vehicle_id FK, UK
        string district_code FK
        double latitude "nullable, private"
        double longitude "nullable, private"
        string status
        int version
    }
    listing_photos {
        int id PK
        int listing_id FK
        string file_name UK
        long created_at
    }
    reservations {
        int id PK
        int listing_id FK
        int buyer_id FK
        string status
        double price "when asked"
        long created_at
        long expires_at
        int version
        int accepted_listing_id UK "NULL unless ACCEPTED"
        int open_buyer_id "NULL unless REQUESTED"
    }
    reviews {
        int id PK
        int reservation_id FK, UK
        int rating
        string review_text
        long created_at
    }
    favorites {
        int id PK
        int user_id FK
        int listing_id FK
    }
    saved_searches {
        int id PK
        int user_id FK
        string type "nullable"
        double min_price "nullable"
        double max_price "nullable"
        string search_text "nullable"
        int max_distance_km "nullable"
        string district_code FK "nullable"
    }
    reports {
        int id PK
        int reporter_id FK
        int listing_id FK "nullable"
        int reported_user_id FK "nullable"
        string reason
        string details
        long created_at
    }
    conversations {
        int id PK
        int listing_id FK
        int buyer_id FK
        long created_at
    }
    messages {
        int id PK
        int conversation_id FK
        int sender_id FK
        string message_text
        long sent_at
    }
    live_locations {
        int id PK
        int conversation_id FK
        int user_id FK
        double latitude
        double longitude
        long updated_at
        long expires_at
    }
```

Unique over two columns:

| Table | Columns | So that |
|---|---|---|
| `reservations` | `listing_id`, `open_buyer_id` | a buyer has one open request per listing |
| `favorites` | `user_id`, `listing_id` | a listing is marked once |
| `reports` | `reporter_id`, `listing_id` | you report a listing once |
| `reports` | `reporter_id`, `reported_user_id` | you report a person once |
| `conversations` | `listing_id`, `buyer_id` | one chat per buyer per listing |
| `live_locations` | `conversation_id`, `user_id` | only the last position is kept |

A report fills exactly one of `listing_id` and `reported_user_id`; the code guards that, not the
database. Why vehicles are spread over four tables is explained in [database.md](database.md).
Times are milliseconds since 1970 (UTC). Photos are files on disk; the table only holds the name.
