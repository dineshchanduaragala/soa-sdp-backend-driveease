# DriveEase — Fleet Lifecycle & Rental Asset Management Platform

**Course:** SOA Programming & Microservices (24SDCS03A) — PS005  
**Stack:** Spring Boot 4, Spring Cloud (Eureka, Gateway, OpenFeign, Resilience4j), Spring Security (JWT), PostgreSQL, JUnit 5, Mockito & AssertJ

---

## Services & Architecture

| Service | Port | Database | Responsibility |
| :--- | :---: | :--- | :--- |
| **EurekaServer** | `8761` | — | Service discovery & registry |
| **APIGateway** | `6004` | — | Central routing (`lb://`), load balancing, CORS |
| **UserService** | `6001` | `driveease_userdb` | Users, drivers, BCrypt login, JWT issuer, profile + bookings |
| **VehicleService** | `6002` | `driveease_vehicledb` | Fleet CRUD, filters, driver/trip assignment, live GPS tracking |
| **BookingService** | `6003` | `driveease_bookingdb` | Bookings (`source`, `destination`, `noOfPassengers`), cost calculation, trip lifecycle |

```mermaid
flowchart LR
    Client["Client / Frontend / Postman"] -->|HTTP + JWT| Gateway["APIGateway : 6004"]
    Gateway -->|lb:// discovery| Eureka["EurekaServer : 8761"]
    Gateway -->|/user/**| User["UserService : 6001"]
    Gateway -->|/vehicle/**| Vehicle["VehicleService : 6002"]
    Gateway -->|/booking/**| Booking["BookingService : 6003"]
    Booking -.->|OpenFeign| User
    Booking -.->|OpenFeign| Vehicle
    User -.->|OpenFeign| Booking
```

---

## Key API Endpoints (via `http://localhost:6004`)

### UserService (`/user/**`)
- `POST /user/add` (Public) — Register customer
- `POST /user/login` (Public) — Login & receive JWT token
- `GET /user/profile`, `PUT /user/profile` (Authenticated) — View/update profile
- `GET /user/profile/bookings` (Authenticated) — Profile + bookings via Feign
- `POST /user/drivers`, `GET /user/drivers` (`ADMIN`) — Create/list drivers
- `GET /user/displayall`, `GET /user/display/{id}`, `PUT /user/update/{id}`, `DELETE /user/delete/{id}`

### VehicleService (`/vehicle/**`)
- `GET /vehicle/displayall`, `GET /vehicle/available`, `GET /vehicle/display/{id}`, `GET /vehicle/checkavailability/{id}` (Public)
- `GET /vehicle/status/{status}`, `/category/{category}`, `/location/{location}`, `/fuel/{fuelType}` (Public)
- `POST /vehicle/add`, `PUT /vehicle/update/{id}`, `DELETE /vehicle/delete/{id}` (`ADMIN`)
- `PUT /vehicle/updatestatus/{id}` (`ADMIN` / `SERVICE`)
- `PUT /vehicle/{id}/assign-driver`, `DELETE /vehicle/{id}/assign-driver` (`ADMIN`), `GET /vehicle/driver/{driverId}` (`ADMIN` / `DRIVER`)
- `PUT /vehicle/{id}/assign-trip` (`ADMIN` / `SERVICE`)
- `POST /vehicle/{id}/tracking` (`ADMIN` / `DRIVER` / `SERVICE`), `GET /vehicle/{id}/tracking`, `GET /vehicle/{id}/tracking/history`, `GET /vehicle/tracking/trip/{bookingId}` (Authenticated)

### BookingService (`/booking/**`)
- `GET /booking/checkavailability/{vehicleid}`, `GET /booking/calculate-cost` (Public)
- `POST /booking/add`, `GET /booking/display/{id}`, `GET /booking/displaybyuser`, `PUT /booking/update/{id}` (Authenticated)
- `PUT /booking/start/{id}` (`ADMIN` / `DRIVER`) — Start trip & mark vehicle `RENTED`
- `PUT /booking/return/{id}`, `PUT /booking/cancel/{id}` (Owner / `ADMIN`)
- `GET /booking/displayall`, `/displaybyvehicle`, `/displaybystatus`, `DELETE /booking/delete/{id}` (`ADMIN`)

---

## Quick Start

### 1. Create Databases (PostgreSQL on port `5432`)
```sql
CREATE DATABASE driveease_userdb;
CREATE DATABASE driveease_vehicledb;
CREATE DATABASE driveease_bookingdb;
```

### 2. Run Order
1. `EurekaServer` (`8761`)
2. `APIGateway` (`6004`)
3. `UserService` (`6001`)
4. `VehicleService` (`6002`)
5. `BookingService` (`6003`)

### 3. Load Balancing Demo
Run a second `UserService` instance with `--server.port=6005` and call `GET http://localhost:6004/user/port` repeatedly to alternate between `6001` and `6005`.

---

## Automated Tests (`55 / 55 Passing`)

```powershell
cd EurekaServer;   .\mvnw.cmd test   # 3 tests
cd APIGateway;     .\mvnw.cmd test   # 3 tests
cd UserService;    .\mvnw.cmd test   # 17 tests (Unit Mockito+AssertJ, Repository, Integration)
cd VehicleService; .\mvnw.cmd test   # 13 tests (Unit Mockito+AssertJ, Repository, Integration)
cd BookingService; .\mvnw.cmd test   # 19 tests (Unit Mockito+AssertJ, Repository, Integration)
```
