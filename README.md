# 🚗 DriveEase — Fleet Lifecycle & Rental Asset Management Platform

**Course:** SOA Programming & Microservices (24SDCS03A)  
**Problem Statement:** PS005 — Fleet Lifecycle & Rental Asset Management Platform  
**Architecture:** Spring Cloud Microservices | Database-per-Service | JWT Single Sign-On | Pure JUnit 5  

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
| `GET` | `/user/profile/bookings` | Authenticated | Composite API: User profile + rental bookings via Feign |
| `GET` | `/user/displayall` | `ADMIN` | List all users |
| `GET` | `/user/display/{id}` | Self / `ADMIN` | Retrieve the authenticated user's profile or, for admins, another user |

### Vehicle Service (`/vehicle/**`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :---: | :--- |
| `GET` | `/vehicle/port` | Public | Returns active server port (Load Balancing demo) |
| `GET` | `/vehicle/displayall` | Public | List all vehicles in fleet catalog |
| `GET` | `/vehicle/available` | Public | List vehicles in `AVAILABLE` status |
| `GET` | `/vehicle/checkavailability/{id}` | Public | Check single vehicle status & daily rate |
| `POST` | `/vehicle/add` | `ADMIN` | Add new vehicle to fleet |
| `PUT` | `/vehicle/updatestatus/{id}` | Booking Service / `ADMIN` | Update vehicle status (`AVAILABLE`, `BOOKED`, or an allowed operational status) |

### Booking Service (`/booking/**`)
| Method | Endpoint | Access | Description |
| :--- | :--- | :---: | :--- |
| `GET` | `/booking/port` | Public | Returns active server port (Load Balancing demo) |
| `POST` | `/booking/add` | Authenticated | Create a booking for the authenticated customer; admins may specify a user |
| `GET` | `/booking/display/{id}` | Owner / `ADMIN` | Get booking details |
| `GET` | `/booking/displaybyuser` | Self / `ADMIN` | View the authenticated customer's rental history; admins can filter by user ID |
| `PUT` | `/booking/return/{id}` | Owner / `ADMIN` | Return vehicle (booking `COMPLETED`; vehicle status is recalculated) |
| `PUT` | `/booking/cancel/{id}` | Owner / `ADMIN` | Cancel booking (booking `CANCELLED`; vehicle status is recalculated) |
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

## 🧪 Testing Suite (CO-4 — JUnit 5 Integration Tests)

The project uses **JUnit 5 (Jupiter) as its test framework** and **integration testing as its test type**. Tests load the Spring application context and exercise service methods, repositories, persistence, security, and HTTP endpoints. There are no isolated unit-test suites. Booking integration tests use lightweight stubs for remote User/Vehicle services; they do not launch all five services together as a live end-to-end environment.

| Module | Test Categories | Tests | Status |
| :--- | :--- | :---: | :---: |
| **UserService** | Repository, Signup/Login, Password Persistence, Ownership, Security/Controller (`MockMvc`) | **18** | 🟢 PASSED |
| **VehicleService** | Repository, Vehicle Persistence, Status Updates, Status Authorization, Security (`MockMvc`) | **17** | 🟢 PASSED |
| **BookingService** | Repository, Date Overlap, Billing, Ownership, Update/Cancel, Downstream Failure, Concurrent Reservation, Security | **21** | 🟢 PASSED |
| **Infrastructure** | Eureka Server & API Gateway context verification | **2** | 🟢 PASSED |
| **Total** | **Automated Tests Across All Five Modules** | **58** | 🟢 **100% GREEN** |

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
| **CO-4: Testing** | **58 JUnit 5 integration tests** across the five modules, covering service/database behavior, repository persistence, MockMvc security, and application-context startup. No isolated unit-test suite remains. | **Partial against the handout** | The handout also names unit and contract testing; these are intentionally not included under the requested integration-only test-type scope. AssertJ is not currently used. |
| **CO-5: IaC, Docker & Cloud** | The application is the capstone codebase; local service startup is documented. | **Not implemented in this repository** | Add Terraform configuration and state workflow, a Vagrant local-resource example if required, Dockerfiles/container orchestration, and an AWS or Azure deployment. |
