# 🚗 DriveEase — Fleet Lifecycle & Rental Asset Management Platform

**Course:** SOA Programming & Microservices (24SDCS03A)  
**Problem Statement:** PS005 — Fleet Lifecycle & Rental Asset Management Platform  
**Architecture:** Spring Cloud Microservices | Database-per-Service | JWT Single Sign-On | JUnit 5, Mockito, AssertJ & Feign Contract Tests  

---

## 📌 Project Overview

DriveEase is an enterprise microservices platform for commercial vehicle fleet operations, real-time vehicle availability tracking, rental lifecycle management, and user authentication.

### Microservices Ecosystem & Port Mapping

| Service | Port | Database | Primary Responsibility |
| :--- | :---: | :--- | :--- |
| **Eureka Server** | `8761` | None | Netflix Eureka Service Registry & Health Monitoring |
| **API Gateway** | `6004` | None | Central routing (`lb://`), Round-Robin Load Balancing, CORS |
| **User Service** | `6001` | `driveease_userdb` | User Registration, BCrypt Hashing, JWT Token Issuer, Composite Profiles |
| **Vehicle Service** | `6002` | `driveease_vehicledb` | Fleet Inventory, Category Specs, Real-Time Availability, Asset State |
| **Booking Service** | `6003` | `driveease_bookingdb` | Reservation Lifecycle, Date Collision Prevention, Dynamic Billing |

```mermaid
flowchart LR
    Client["Client / Postman"] -->|HTTP / Bearer Token| Gateway["API Gateway : 6004"]
    Gateway -->|Discovery lb://| Eureka["Eureka Registry : 8761"]
    Gateway -->|/user/**| User["User Service : 6001"]
    Gateway -->|/vehicle/**| Vehicle["Vehicle Service : 6002"]
    Gateway -->|/booking/**| Booking["Booking Service : 6003"]
    Booking -.->|Feign + Token Relay| Vehicle
    Booking -.->|Feign + Token Relay| User
```

---

## ⚙️ Key Architectural Highlights

1. **Database-per-Service Isolation:** 3 independent PostgreSQL databases (`driveease_userdb`, `driveease_vehicledb`, `driveease_bookingdb`).
2. **Stateless JWT Single Sign-On (SSO):**
   - User logs in once via `POST /user/login` and receives an HMAC-SHA256 signed JWT token.
   - Resource servers validate token signatures and roles. Customer access to profiles and bookings is restricted to the identity and user ID carried in the signed token.
3. **OpenFeign Security:**
   - Inter-service Feign calls use a `RequestInterceptor` that automatically forwards the client's `Authorization: Bearer <TOKEN>` header downstream.
   - Vehicle status mutations replace the relayed customer token with a signed `SERVICE` token; customers cannot call that mutation endpoint directly.
4. **Collision Prevention Algorithm:**
   - Validates that no overlapping active bookings exist for the same vehicle:
     $$\text{requestedStart} < \text{existingEnd} \quad \text{AND} \quad \text{requestedEnd} > \text{existingStart}$$
5. **Circuit Breaker & Fallback:**
   - OpenFeign calls are guarded by Resilience4j. Failed dependencies return an explicit service-unavailable response instead of a fake successful result. BookingService periodically reconciles vehicle status with active bookings.
6. **Reservation Concurrency:**
   - PostgreSQL transaction-scoped advisory locks serialize booking changes for the same vehicle, preventing simultaneous overlapping reservations.

---

## 🌐 API Route Catalog (via API Gateway `http://localhost:6004`)

### User Service (`/user/**`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :---: | :--- |
| `GET` | `/user/port` | Public | Returns active server port (Load Balancing demo) |
| `POST` | `/user/add` | Public | Register a customer account (public requests cannot assign roles) |
| `POST` | `/user/login` | Public | Authenticate and receive JWT token |
| `GET` | `/user/profile` | Authenticated | Retrieve current user profile |
| `PUT` | `/user/profile` | Authenticated | Partial profile update (`name`, `contact`, `password`) |
| `GET` | `/user/profile/bookings` | Authenticated | Composite API: User profile + rental bookings via Feign |
| `POST` | `/user/drivers` | `ADMIN` | Register a driver account (`DRIVER` role) |
| `GET` | `/user/drivers` | `ADMIN` | List all registered drivers |
| `GET` | `/user/displayall` | `ADMIN` | List all users |
| `GET` | `/user/display/{id}` | Self / `ADMIN` | Retrieve the authenticated user's profile or, for admins, another user |

### Vehicle Service (`/vehicle/**`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :---: | :--- |
| `GET` | `/vehicle/port` | Public | Returns active server port (Load Balancing demo) |
| `GET` | `/vehicle/displayall` | Public | List all vehicles in fleet catalog |
| `GET` | `/vehicle/available` | Public | List vehicles in `AVAILABLE` status |
| `GET` | `/vehicle/category/{category}` | Public | Filter vehicles by category (`Sedan`, `SUV`, `Luxury`, `Electric`) |
| `GET` | `/vehicle/location/{location}` | Public | Filter vehicles by depot/hub location |
| `GET` | `/vehicle/fuel/{fuelType}` | Public | Filter vehicles by fuel type (`Petrol`, `Diesel`, `Electric`, `Hybrid`) |
| `GET` | `/vehicle/checkavailability/{id}` | Public | Check single vehicle status & daily rate |
| `POST` | `/vehicle/add` | `ADMIN` | Add new vehicle to fleet |
| `PUT` | `/vehicle/updatestatus/{id}` | Booking Service / `ADMIN` | Update vehicle status (`AVAILABLE`, `BOOKED`, `RENTED`, or allowed operational status) |
| `PUT` | `/vehicle/{id}/assign-driver` | `ADMIN` | Assign a driver (`driverId`) to a vehicle |
| `DELETE` | `/vehicle/{id}/assign-driver` | `ADMIN` | Unassign driver from a vehicle |
| `GET` | `/vehicle/driver/{driverId}` | `ADMIN` / `DRIVER` | List vehicles assigned to a driver |
| `PUT` | `/vehicle/{id}/assign-trip` | Booking Service / `ADMIN` | Bind or clear the active trip booking ID on a vehicle |
| `POST` | `/vehicle/{id}/tracking` | `ADMIN` / `DRIVER` / `SERVICE` | Record GPS coordinates, location, speed, and tracking status |
| `GET` | `/vehicle/{id}/tracking` | Authenticated | Get latest live vehicle tracking entry |
| `GET` | `/vehicle/{id}/tracking/history` | Authenticated | Get full vehicle tracking history |
| `GET` | `/vehicle/tracking/trip/{bookingId}` | Authenticated | Get tracking route points for a specific trip booking |

### Booking Service (`/booking/**`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :---: | :--- |
| `GET` | `/booking/port` | Public | Returns active server port (Load Balancing demo) |
| `GET` | `/booking/checkavailability/{vehicleid}` | Public | Check vehicle status & date-range availability |
| `GET` | `/booking/calculate-cost` | Public | Calculate itemized trip cost (`baseRentalCost + distanceCost + passengerSurcharge`) |
| `POST` | `/booking/add` | Authenticated | Create a booking with `source`, `destination`, `noOfPassengers`, optional `distanceKm`, capacity check, and trip cost calculation |
| `GET` | `/booking/display/{id}` | Owner / `ADMIN` | Get booking details |
| `GET` | `/booking/displaybyuser` | Self / `ADMIN` | View the authenticated customer's rental history; admins can filter by user ID |
| `PUT` | `/booking/update/{id}` | Owner / `ADMIN` | Update booking dates, route, passengers, or vehicle |
| `PUT` | `/booking/start/{id}` | `ADMIN` / `DRIVER` | Start a confirmed trip, verify assigned driver, bind vehicle trip, and mark vehicle `RENTED` |
| `PUT` | `/booking/return/{id}` | Owner / `ADMIN` | Return vehicle (booking `COMPLETED`; clears trip assignment and recalculates vehicle status) |
| `PUT` | `/booking/cancel/{id}` | Owner / `ADMIN` | Cancel booking (booking `CANCELLED`; clears trip assignment and recalculates vehicle status) |
| `GET` | `/booking/displayall` | `ADMIN` | List all system bookings |

---

## 🚀 Quick Start Guide

### 1. Database Creation (PostgreSQL on port 5432)
```sql
CREATE DATABASE driveease_userdb;
CREATE DATABASE driveease_vehicledb;
CREATE DATABASE driveease_bookingdb;
```

The API Gateway allows `http://localhost:3000` by default for browser requests. Set `DRIVEEASE_CORS_ALLOWED_ORIGINS` to a comma-separated list of the actual frontend origins when running elsewhere.

### 2. Startup Order
Start services in the following order (via Eclipse STS or Terminal):
1. **Eureka Server:** `EurekaServer/` $\rightarrow$ port `8761` (Wait ~10s)
2. **API Gateway:** `APIGateway/` $\rightarrow$ port `6004`
3. **User Service:** `UserService/` $\rightarrow$ port `6001`
4. **Vehicle Service:** `VehicleService/` $\rightarrow$ port `6002`
5. **Booking Service:** `BookingService/` $\rightarrow$ port `6003`

---

## ⚖️ Dynamic Load Balancing Demonstration (Eclipse STS)

Spring Cloud Gateway balances traffic evenly across multiple instances of `UserService` using Round-Robin routing (`lb://user-service`).

### How to Run 2 Instances in Eclipse:
1. **Instance 1 (Port 6001):** Run `UserService` normally (**Run As** $\rightarrow$ **Spring Boot App**).
2. **Instance 2 (Port 6005):**
   - Go to **Run** $\rightarrow$ **Run Configurations...**
   - Duplicate `UserService - UserServiceApplication` and rename to `UserService - Port 6005`.
   - In **Arguments** tab $\rightarrow$ **Program arguments**, enter: `--server.port=6005`.
   - Click **Apply** and **Run**.
3. **Verify in Eureka:** Open `http://localhost:8761` $\rightarrow$ `USER-SERVICE` shows `UP (2) - user-service:6001 , user-service:6005`.
4. **Test via Gateway:**
   - Execute: `GET http://localhost:6004/user/port`
   - **Call 1:** Returns `"port": "6001"` (printed in Console 1)
   - **Call 2:** Returns `"port": "6005"` (printed in Console 2)
   - **Call 3:** Returns `"port": "6001"` (alternates round-robin)

---

## 🛡️ Circuit Breaker & Actuator

Resilience4j guards OpenFeign calls between services. When a required downstream operation fails, the API reports `503 Service Unavailable` rather than returning a fabricated successful response. BookingService reconciles vehicle status against active bookings after a 60-second startup delay and every 60 seconds thereafter; configure these intervals with `BOOKING_VEHICLE_STATUS_RECONCILIATION_INITIAL_DELAY` and `BOOKING_VEHICLE_STATUS_RECONCILIATION_DELAY` (milliseconds).

For safety, the public actuator surface is limited to `/actuator/health` and `/actuator/info`; health details, environment values, runtime details, and circuit-breaker internals are not exposed through these endpoints.

---

## 🧪 Testing Suite (CO-4 — Unit, Integration & Contract Tests)

The project uses **JUnit 5 (Jupiter)**, **Mockito**, and **AssertJ** across three test layers:
- **Unit Tests:** Isolated Mockito + AssertJ tests (`UserServiceUnitTest`, `VehicleServiceUnitTest`, `BookingServiceUnitTest`) covering business rules, trip cost calculation, JWT expiration, and validation without loading Spring context.
- **Integration & Security Tests:** `@SpringBootTest` + `MockMvc` + JPA repository tests exercising persistence, advisory-lock concurrency, and role/ownership security.
- **Feign Consumer Contract Tests:** HTTP contract tests (`UserFeignContractTest`, `BookingFeignContractTest`) verifying real OpenFeign + LoadBalancer + `ErrorDecoder` + `SERVICE` token propagation and DTO contracts against embedded stub HTTP servers.

| Module | Test Categories | Tests | Status |
| :--- | :--- | :---: | :---: |
| **UserService** | Unit (`Mockito` + `AssertJ`), Feign Contract, Repository, Integration, Security (`MockMvc`) | **30** | 🟢 PASSED |
| **VehicleService** | Unit (`Mockito` + `AssertJ`), Repository, Integration, Driver/Trip/Tracking Security (`MockMvc`) | **23** | 🟢 PASSED |
| **BookingService** | Unit (`Mockito` + `AssertJ`), Feign Contract, Repository, Trip Cost/Capacity/Concurrency Integration, Security | **32** | 🟢 PASSED |
| **EurekaServer** | Context, `/actuator/health`, and `/eureka/apps` live HTTP checks | **3** | 🟢 PASSED |
| **APIGateway** | Context, route mapping, `/actuator/health`, and CORS preflight checks | **3** | 🟢 PASSED |
| **Total** | **Automated Tests Across All Five Modules** | **91** | 🟢 **100% GREEN** |

### Test Commands:
```powershell
cd UserService;    .\mvnw.cmd test
cd VehicleService; .\mvnw.cmd test
cd BookingService; .\mvnw.cmd test
cd APIGateway;     .\mvnw.cmd test
cd EurekaServer;   .\mvnw.cmd test
```

---

## 📊 Course Outcome Coverage (24SDCS03A)

This table reports implementation evidence in this repository; it does not assign course marks. Jira records, sprint ceremonies, demonstrations, and presentations need separate evidence.

| Course Outcome | Current Evidence | Status | Remaining Work |
| :--- | :--- | :---: | :--- |
| **CO-1: SOA Foundations** | Five REST microservices, documented endpoints, synchronous BookingService calls to User/Vehicle services, and Gateway load-balancing configuration. | **Partial** | Add a practical REST-versus-SOAP comparison; Kafka event-driven example; choreography comparison; service governance documentation; and evidence of user stories/sprint planning. Demonstrate load balancing with multiple live instances. |
| **CO-2: Security** | JWT authentication, role/ownership authorization, CORS configuration, and HTTP authorization tests. | **Partial** | Configure TLS/HTTPS and secure inter-service transport; externalize and rotate database/JWT secrets; document threat analysis and security-test evidence. |
| **CO-3: Discovery & Infrastructure** | Eureka Server/Client configuration, Gateway routes, PostgreSQL database-per-service, and local startup documentation. | **Mostly implemented; live verification remains** | Demonstrate and test Eureka registration, discovery, Gateway routing, and load balancing with running service instances. Existing context tests alone do not verify that live discovery workflow. |
| **CO-4: Testing** | **91 JUnit 5 tests** across the five modules: isolated Mockito + AssertJ unit tests, Spring Boot repository/integration/`MockMvc` security tests, and Feign HTTP consumer contract tests. | **Implemented locally; live 5-service E2E demo remains** | Run a live end-to-end demonstration across all 5 running services (`APIGateway` -> `Eureka` -> domain services). |
| **CO-5: IaC, Docker & Cloud** | The application is the capstone codebase; local service startup is documented. | **Not implemented in this repository** | Add Terraform configuration and state workflow, a Vagrant local-resource example if required, Dockerfiles/container orchestration, and an AWS or Azure deployment. |
