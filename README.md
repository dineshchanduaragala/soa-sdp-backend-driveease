# 🚗 DriveEase — Backend Microservices Ecosystem
### Enterprise Fleet Lifecycle & Rental Asset Management Platform

---

## 📖 Table of Contents
1. [Executive Overview](#-executive-overview)
2. [Technology Stack](#-technology-stack)
3. [System Architecture](#-system-architecture)
4. [Microservices Breakdown](#-microservices-breakdown)
   - [1. Eureka Discovery Server (Port: 8761)](#1-eureka-discovery-server-port-8761)
   - [2. API Gateway (Port: 6004)](#2-api-gateway-port-6004)
   - [3. User Management Service (Port: 6001)](#3-user-management-service-port-6001)
   - [4. Vehicle Fleet Service (Port: 6002)](#4-vehicle-fleet-service-port-6002)
   - [5. Booking & Reservation Service (Port: 6003)](#5-booking--reservation-service-port-6003)
5. [End-to-End Business Workflows & Resilience](#-end-to-end-business-workflows)
   - [User Authentication & Session Flow](#a-user-authentication--session-flow)
   - [Vehicle Rental & Booking Lifecycle](#b-vehicle-rental--booking-lifecycle)
   - [Inter-Service Communication via OpenFeign](#c-inter-service-communication-via-openfeign)
   - [Resilience4j Circuit Breaker & Fault Tolerance](#d-resilience4j-circuit-breaker--fault-tolerance)
6. [Complete REST API Catalog](#-complete-rest-api-catalog)
7. [Spring Boot Actuator Monitoring Matrix](#-spring-boot-actuator-monitoring-matrix)
8. [Swagger UI / OpenAPI Documentation](#-swagger-ui--openapi-documentation)
9. [Database Setup & Prerequisites](#-database-setup--prerequisites)
10. [Startup Sequence & Execution Guide](#-startup-sequence--execution-guide)
11. [Rules, Regulations & Security Policies](#-rules-regulations--security-policies)
12. [Edge Cases, Logic Audits & Best Practices](#-edge-cases-logic-audits--best-practices)

---

## 🌟 Executive Overview
**DriveEase** is a production-grade, distributed microservices backend engineered for automated commercial vehicle rental, telematics asset tracking, user identity authentication, and fleet lifecycle management.

Built with **Java 21**, **Spring Boot 4.x**, and **Spring Cloud 2025.x**, the platform decouples business domains into independent, scalable microservices orchestrated via **Netflix Eureka Service Discovery**, governed through a central **Spring Cloud API Gateway**, and hardened against cascading failures using **Resilience4j Circuit Breakers**.

---

## 🛠️ Technology Stack
* **Language & Runtime:** Java 21 (LTS)
* **Framework:** Spring Boot 4.1.1
* **Cloud & Orchestration:** Spring Cloud 2025.1.3 (Eureka Server, OpenFeign, LoadBalancer, Spring Cloud Gateway WebMVC)
* **Fault Tolerance & Resilience:** Resilience4j Circuit Breaker (`spring-cloud-starter-circuitbreaker-resilience4j`)
* **Security & Auth:** Spring Security 6.x, JJWT (JSON Web Token 0.11.5), BCrypt Password Encoder
* **Persistence & ORM:** Spring Data JPA, Hibernate, PostgreSQL Driver
* **Observability & Diagnostics:** Spring Boot Starter Actuator, Micrometer
* **Documentation & Contracts:** SpringDoc OpenAPI 3.0.3 (Swagger UI)
* **Utilities & Build:** Project Lombok, Maven 3.9.x

---

## 🏛️ System Architecture

```mermaid
flowchart TD
    Client["Client / Frontend App / Postman"]
    
    subgraph GatewayLayer ["Routing & Security Layer"]
        Gateway["API Gateway : 6004 (CorsFilter & LoadBalancer)"]
    end

    subgraph DiscoveryLayer ["Service Registry"]
        Eureka["Eureka Server : 8761"]
    end

    subgraph CoreServices ["Business Microservices"]
        UserService["User Service : 6001\n(Auth & Identity)"]
        VehicleService["Vehicle Service : 6002\n(Fleet Lifecycle)"]
        BookingService["Booking Service : 6003\n(Rental Engine)"]
    end

    subgraph DatabaseLayer ["PostgreSQL Instances"]
        UserDB[("driveease_userdb\n:5432")]
        VehicleDB[("driveease_vehicledb\n:5432")]
        BookingDB[("driveease_bookingdb\n:5432")]
    end

    Client -->|HTTP Requests| Gateway
    Gateway -->|Service Discovery| Eureka
    CoreServices -->|Heartbeat & Register| Eureka

    Gateway -->|/user/**| UserService
    Gateway -->|/vehicle/**| VehicleService
    Gateway -->|/booking/**| BookingService

    UserService --> UserDB
    VehicleService --> VehicleDB
    BookingService --> BookingDB

    BookingService -.->|OpenFeign: updateVehicleStatus / getVehicle| VehicleService
```

---

## 📦 Microservices Breakdown

### 1. Eureka Discovery Server (Port: 8761)
* **Directory:** `EurekaServer/`
* **Purpose:** Central registry where all microservices register dynamically. Enables client-side load balancing and DNS-free service discovery.
* **Registered App Names:**
  * `api-gateway`
  * `user-service`
  * `vehicle-service`
  * `booking-service`
* **Dashboard:** [http://localhost:8761](http://localhost:8761)

---

### 2. API Gateway (Port: 6004)
* **Directory:** `APIGateway/`
* **Purpose:** Single point of entry for client requests. Resolves service locations using Eureka (`lb://`), routes requests, and manages global CORS headers.
* **Routing Rules:**
  * `/user/**` $\rightarrow$ `lb://user-service`
  * `/vehicle/**` $\rightarrow$ `lb://vehicle-service`
  * `/booking/**` $\rightarrow$ `lb://booking-service`
* **Central CORS:** Configured via `CorsFilter` to accept `Origin`, `Content-Type`, `Authorization`, `Accept`, and standard HTTP methods (`GET`, `POST`, `PUT`, `DELETE`, `PATCH`, `OPTIONS`).

---

### 3. User Management Service (Port: 6001)
* **Directory:** `UserService/`
* **Database:** PostgreSQL `driveease_userdb`
* **Purpose:** Handles user registration, credentials encryption with BCrypt, JWT token generation with role authorities, user profile updates, and admin user directories.
* **Roles Managed:**
  * `ROLE_CUSTOMER` — Normal vehicle renter.
  * `ROLE_ADMIN` — Fleet manager and system administrator.

---

### 4. Vehicle Fleet Service (Port: 6002)
* **Directory:** `VehicleService/`
* **Database:** PostgreSQL `driveease_vehicledb`
* **Purpose:** Manages vehicle assets, vehicle categories (Sedan, SUV, Luxury, Electric), daily pricing, seat capacity, vehicle locations, and operational statuses (`AVAILABLE`, `RENTED`, `MAINTENANCE`, `OUT_OF_SERVICE`).
* **Inter-Service Accessibility:** Exposes `/vehicle/display/{id}` and `/vehicle/updatestatus/{id}` as permitted endpoints for OpenFeign invocation from `BookingService`.

---

### 5. Booking & Reservation Service (Port: 6003)
* **Directory:** `BookingService/`
* **Database:** PostgreSQL `driveease_bookingdb`
* **Purpose:** Orchestrates the car rental process, calculates total rental costs based on `pricePerDay * days`, prevents booking overlaps for identical vehicle assets, and notifies the `VehicleService` via OpenFeign.

---

## 🔄 End-to-End Business Workflows

### A. User Authentication & Session Flow
1. **Registration:** Client sends `POST /user/add` with name, email, password, contact, and role. Password is encrypted using `BCryptPasswordEncoder`.
2. **Login:** Client sends `POST /user/login` with email and password.
3. **JWT Generation:** Upon credential verification, `JwtUtil` issues a signed HMAC-SHA256 token containing claims (`userId`, `name`, `email`, `role`, `roles`).
4. **Accessing Protected Resources:** Client attaches header `Authorization: Bearer <token>` on subsequent requests. `JwtFilter` parses the token and loads `SecurityContextHolder` with `ROLE_ADMIN` or `ROLE_CUSTOMER`.

---

### B. Vehicle Rental & Booking Lifecycle
```mermaid
sequenceDiagram
    autonumber
    actor Customer
    participant Gateway as API Gateway (:6004)
    participant Booking as Booking Service (:6003)
    participant Vehicle as Vehicle Service (:6002)
    participant Database as Booking DB

    Customer->>Gateway: POST /booking/add (JWT, vehicleId, startDate, endDate)
    Gateway->>Booking: Route Request
    Booking->>Booking: Validate date logic (endDate > startDate)
    Booking->>Vehicle: OpenFeign GET /vehicle/display/{id}
    Vehicle-->>Booking: Vehicle details (pricePerDay, status)
    Booking->>Booking: Check operational status (not in MAINTENANCE)
    Booking->>Database: Query overlapping bookings for dates
    alt Overlap Detected
        Booking-->>Customer: 400 Bad Request ("Vehicle is already booked for selected dates")
    else Dates Available
        Booking->>Booking: Compute totalAmount = pricePerDay * days
        Booking->>Database: Save Booking entity (Status: CONFIRMED)
        Booking->>Vehicle: OpenFeign PUT /vehicle/updatestatus/{id}?status=BOOKED
        Booking-->>Customer: 201 Created (BookingResponse)
    end
```

---

### C. Inter-Service Communication via OpenFeign
`BookingService` interacts with `VehicleService` transparently using Spring Cloud OpenFeign with built-in Resilience4j fallback:
```java
@FeignClient(name = "vehicle-service", fallback = VehicleClient.VehicleClientFallback.class)
public interface VehicleClient {

    @GetMapping("/vehicle/display/{id}")
    VehicleResponse getVehicleById(@PathVariable("id") Long id);

    @PutMapping("/vehicle/updatestatus/{id}")
    VehicleResponse updateVehicleStatus(
            @PathVariable("id") Long id,
            @RequestParam("status") String status
    );

    @Component
    class VehicleClientFallback implements VehicleClient {
        @Override
        public VehicleResponse getVehicleById(Long id) {
            throw new BookingException("Vehicle Service is temporarily unavailable (Circuit Breaker Active). Please try again later.");
        }

        @Override
        public VehicleResponse updateVehicleStatus(Long id, String status) {
            VehicleResponse fallback = new VehicleResponse();
            fallback.setId(id);
            fallback.setStatus("STATUS_UPDATE_PENDING");
            return fallback;
        }
    }
}
```

---

### D. Resilience4j Circuit Breaker & Fault Tolerance
To safeguard against cascading system failures, network timeouts, or unexpected downtime of `VehicleService`, `BookingService` integrates the **Resilience4j Circuit Breaker** pattern natively within OpenFeign (`spring.cloud.openfeign.circuitbreaker.enabled=true`).

```mermaid
stateDiagram-v2
    [*] --> CLOSED : Normal Operation (Calls routed to VehicleService)
    CLOSED --> OPEN : Failure Rate >= 50% (Window: 10 calls)
    OPEN --> HALF_OPEN : Wait Duration Elapsed (10s)
    HALF_OPEN --> CLOSED : 3 Consecutive Trial Calls Succeed
    HALF_OPEN --> OPEN : Trial Call Fails
    OPEN --> Fallback : Immediate execution of fallback handler (No network call)
```

#### Circuit Breaker Configuration (`BookingService/src/main/resources/application.properties`):
```properties
# Enable Circuit Breaker in OpenFeign
spring.cloud.openfeign.circuitbreaker.enabled=true

# Resilience4j Circuit Breaker Default Settings
resilience4j.circuitbreaker.configs.default.sliding-window-type=COUNT_BASED
resilience4j.circuitbreaker.configs.default.sliding-window-size=10
resilience4j.circuitbreaker.configs.default.minimum-number-of-calls=5
resilience4j.circuitbreaker.configs.default.failure-rate-threshold=50
resilience4j.circuitbreaker.configs.default.wait-duration-in-open-state=10000ms
resilience4j.circuitbreaker.configs.default.permitted-number-of-calls-in-half-open-state=3
resilience4j.circuitbreaker.configs.default.automatic-transition-from-open-to-half-open-enabled=true
resilience4j.circuitbreaker.configs.default.register-health-indicator=true
```

#### Protected Operations & Fallbacks:
1. **`getVehicleById(vehicleId)`**: If `VehicleService` is down, `VehicleClientFallback` executes immediately, returning a clean `BookingException` with an informative error message instead of an unhandled HTTP 500 error.
2. **`updateVehicleStatus(vehicleId, status)`**: If vehicle status update fails, `VehicleClientFallback` safely returns a fallback object (`STATUS_UPDATE_PENDING`), ensuring booking cancellation and return operations complete reliably.
3. **Health & Metrics Telemetry**: Circuit breaker status and metrics are monitored via Spring Boot Actuator at `http://localhost:6003/actuator/circuitbreakers`.

---

## 📚 Complete REST API Catalog

> **Note:** All requests can be made directly to the **API Gateway** (`http://localhost:6004`) or to the individual microservice ports.

### 👤 User Service (`/user/**`)

| HTTP Method | Gateway Endpoint | Access Level | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/user/` | Public | Service health welcome message |
| `GET` | `/user/test` | Public | Smoke test endpoint |
| `POST` | `/user/add` | Public | Register new customer or admin |
| `POST` | `/user/login` | Public | Authenticate user & generate JWT token |
| `GET` | `/user/profile` | `ADMIN`, `CUSTOMER` | Get profile of logged-in user (from token) |
| `PUT` | `/user/profile` | `ADMIN`, `CUSTOMER` | Update profile info (name, contact, password) |
| `GET` | `/user/displayall` | `ADMIN` Only | Retrieve full registered user list |
| `GET` | `/user/display/{id}` | `ADMIN` Only | Retrieve user details by ID |
| `PUT` | `/user/update/{id}` | `ADMIN` Only | Update user profile and role by ID |
| `DELETE` | `/user/delete/{id}` | `ADMIN` Only | Delete user account by ID |

---

### 🚘 Vehicle Service (`/vehicle/**`)

| HTTP Method | Gateway Endpoint | Access Level | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/vehicle/` | Public | Service health welcome message |
| `POST` | `/vehicle/add` | `ADMIN` Only | Add new vehicle to fleet catalog |
| `GET` | `/vehicle/displayall` | Public | List all vehicles across all categories |
| `GET` | `/vehicle/available` | Public | List all vehicles currently available |
| `GET` | `/vehicle/status/{status}`| Public | Filter vehicles by status (`AVAILABLE`, `RENTED`, `MAINTENANCE`) |
| `GET` | `/vehicle/display/{id}` | Public | Get single vehicle details by ID |
| `PUT` | `/vehicle/update/{id}` | `ADMIN` Only | Update vehicle specifications and pricing |
| `DELETE` | `/vehicle/delete/{id}` | `ADMIN` Only | Remove vehicle asset from system |
| `PUT` | `/vehicle/updatestatus/{id}`| Public / Feign | Update vehicle status (Used by OpenFeign) |
| `GET` | `/vehicle/checkavailability/{id}`| Public | Check instant availability status of vehicle |
| `POST` | `/vehicle/demo-token` | Public | Utility endpoint to generate test JWT token |

---

### 📑 Booking Service (`/booking/**`)

| HTTP Method | Gateway Endpoint | Access Level | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/booking/` | Public | Service health welcome message |
| `POST` | `/booking/add` | `ADMIN`, `CUSTOMER` | Create new vehicle booking reservation |
| `GET` | `/booking/displayall` | `ADMIN` Only | Retrieve all system booking records |
| `GET` | `/booking/display/{id}` | `ADMIN`, `CUSTOMER` | Get booking details by ID |
| `PUT` | `/booking/update/{id}` | `ADMIN`, `CUSTOMER` | Modify booking dates or vehicle asset |
| `DELETE` | `/booking/delete/{id}` | `ADMIN` Only | Delete booking record (inactive bookings only) |
| `GET` | `/booking/displaybyuser?userid={id}` | `ADMIN`, `CUSTOMER` | View rental history for specific user |
| `GET` | `/booking/displaybyvehicle?vehicleid={id}`| `ADMIN` Only | View rental history for specific vehicle |
| `GET` | `/booking/displaybystatus?status={status}`| `ADMIN` Only | Filter bookings by status (`CONFIRMED`, `CANCELLED`, `COMPLETED`) |
| `GET` | `/booking/checkavailability/{vehicleid}` | Public | Check if vehicle has conflicts for given date range |
| `PUT` | `/booking/cancel/{id}` | `ADMIN`, `CUSTOMER` | Cancel reservation and release vehicle to `AVAILABLE` |
| `PUT` | `/booking/return/{id}` | `ADMIN`, `CUSTOMER` | Mark vehicle returned & complete booking |

---

## 📊 Spring Boot Actuator Monitoring Matrix

All 5 services have Spring Boot Actuator enabled to provide real-time diagnostic telemetry:

| Service | Port | Health Check | Application Info | Bean Graph | Request Mappings | Real-Time Metrics |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Eureka Server** | `8761` | [health](http://localhost:8761/actuator/health) | [info](http://localhost:8761/actuator/info) | [beans](http://localhost:8761/actuator/beans) | [mappings](http://localhost:8761/actuator/mappings) | [metrics](http://localhost:8761/actuator/metrics) |
| **API Gateway** | `6004` | [health](http://localhost:6004/actuator/health) | [info](http://localhost:6004/actuator/info) | [beans](http://localhost:6004/actuator/beans) | [mappings](http://localhost:6004/actuator/mappings) | [metrics](http://localhost:6004/actuator/metrics) |
| **User Service** | `6001` | [health](http://localhost:6001/actuator/health) | [info](http://localhost:6001/actuator/info) | [beans](http://localhost:6001/actuator/beans) | [mappings](http://localhost:6001/actuator/mappings) | [metrics](http://localhost:6001/actuator/metrics) |
| **Vehicle Service** | `6002` | [health](http://localhost:6002/actuator/health) | [info](http://localhost:6002/actuator/info) | [beans](http://localhost:6002/actuator/beans) | [mappings](http://localhost:6002/actuator/mappings) | [metrics](http://localhost:6002/actuator/metrics) |
| **Booking Service** | `6003` | [health](http://localhost:6003/actuator/health) | [info](http://localhost:6003/actuator/info) | [beans](http://localhost:6003/actuator/beans) | [mappings](http://localhost:6003/actuator/mappings) | [metrics](http://localhost:6003/actuator/metrics) |

---

## 📑 Swagger UI / OpenAPI Documentation

Each microservice generates interactive OpenAPI 3.0 documentation with built-in JWT Bearer authentication:

* **User Service Swagger UI:** [http://localhost:6001/swagger-ui/index.html](http://localhost:6001/swagger-ui/index.html)
* **Vehicle Service Swagger UI:** [http://localhost:6002/swagger-ui/index.html](http://localhost:6002/swagger-ui/index.html)
* **Booking Service Swagger UI:** [http://localhost:6003/swagger-ui/index.html](http://localhost:6003/swagger-ui/index.html)

---

## 🗄️ Database Setup & Prerequisites

Before running the backend, create three PostgreSQL databases in your local or remote instance:

```sql
-- Connect as postgres user
CREATE DATABASE driveease_userdb;
CREATE DATABASE driveease_vehicledb;
CREATE DATABASE driveease_bookingdb;
```

Ensure the credentials in the respective `application.properties` files match your PostgreSQL configuration:
* `spring.datasource.username=postgres`
* `spring.datasource.password=root`
* `spring.datasource.url=jdbc:postgresql://localhost:5432/<dbname>`

---

## 🚀 Startup Sequence & Execution Guide

To ensure proper service registration and routing, start the applications in the following strict order:

```mermaid
flowchart LR
    Step1["1. PostgreSQL DBs"] --> Step2["2. EurekaServer (:8761)"]
    Step2 --> Step3["3. APIGateway (:6004)"]
    Step3 --> Step4["4. Business Services\n(UserService, VehicleService, BookingService)"]
```

### Execution Commands (Powershell or Terminal):

#### 1. Start Eureka Server (Wait ~10 seconds)
```bash
cd EurekaServer
./mvnw.cmd spring-boot:run
```

#### 2. Start API Gateway
```bash
cd APIGateway
./mvnw.cmd spring-boot:run
```

#### 3. Start User Service
```bash
cd UserService
./mvnw.cmd spring-boot:run
```

#### 4. Start Vehicle Service
```bash
cd VehicleService
./mvnw.cmd spring-boot:run
```

#### 5. Start Booking Service
```bash
cd BookingService
./mvnw.cmd spring-boot:run
```

---

## 🛡️ Rules, Regulations & Security Policies

1. **Stateless Authentication:** No session data is stored in memory (`SessionCreationPolicy.STATELESS`). All state is held within the client-provided JWT Bearer Token.
2. **Standardized JWT Signature:** All microservices share the identical HMAC-SHA256 secret key (`driveeasefleetmanagementjwtsecretkey2026driveeaseplatformsecure`).
3. **Role-Based Access Control (RBAC):**
   * Actions modifying fleet inventory (`/vehicle/add`, `/vehicle/update/**`, `/vehicle/delete/**`) strictly require authority `ROLE_ADMIN`.
   * User management (`/user/displayall`, `/user/delete/**`) strictly requires authority `ROLE_ADMIN`.
   * Standard booking and personal profile endpoints allow both `ROLE_CUSTOMER` and `ROLE_ADMIN`.
4. **CORS Governance:** CORS headers are managed **strictly at the API Gateway level**. Downstream microservices must not set conflicting `@CrossOrigin` annotations.
5. **Uniform Error Handling:** Handled via `@RestControllerAdvice` returning JSON structures:
   ```json
   {
     "timestamp": "2026-09-22T09:30:00.000",
     "status": 404,
     "message": "Resource not found with specified identifier"
   }
   ```

---

## ⚠️ Edge Cases, Logic Audits & Best Practices

| Area | Current Logic / Rule | Edge Case / Recommendation |
| :--- | :--- | :--- |
| **Date Overlap vs. Vehicle Status** | Booking checks `checkAvailability(vehicleId, startDate, endDate)` and only blocks if the vehicle is in `MAINTENANCE` / `OUT_OF_SERVICE`. | Ensures back-to-back rentals and future reservations are permitted without blocking the vehicle prematurely. |
| **Token Expiry** | Set to **24 hours** (`86400000 ms`). | In production, implement a short-lived Access Token (15–30 mins) paired with a secure Refresh Token mechanism. |
| **Feign Fault Tolerance & Circuit Breaking** | Managed via **Resilience4j Circuit Breaker** (`@CircuitBreaker`) on `vehicleClient` calls with automatic fallback handlers and self-healing. | Fully implemented: protects against cascading failures, high latency, thread exhaustion, and unhandled microservice outages. |
| **Distributed Transactions** | Booking state is saved locally, and vehicle status is updated via REST. | If `VehicleService` is temporarily unavailable during status update, consider publishing domain events via Kafka/RabbitMQ (Saga Pattern) for eventual consistency. |
| **User ID in Booking** | `BookingRequest` receives `userId` in the payload. | For customer safety, verify that the `userId` in the request body matches the authenticated `Principal`'s user ID so users cannot book on behalf of other accounts without admin privileges. |

---

### 👨‍💻 Maintainer & Authorship
* **Project:** DriveEase SOA-SDP Microservices
* **Repository:** `dineshchanduaragala/soa-sdp-backend-driveease`
* **Target Environment:** Java 21 LTS / Spring Boot 4.x / Spring Cloud 2025.x
