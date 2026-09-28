# 🚗 DriveEase — Enterprise Microservices Ecosystem
### PS005: Fleet Lifecycle & Rental Asset Management Platform

---

## 📖 Table of Contents
1. [Executive Overview](#-executive-overview)
2. [Problem Statement Alignment (PS005)](#-problem-statement-alignment-ps005)
3. [Technology Stack](#-technology-stack)
4. [System Architecture](#-system-architecture)
5. [In-Depth Service Verification Matrix](#-in-depth-service-verification-matrix)
6. [Microservices Breakdown & Deep Inspection](#-microservices-breakdown--deep-inspection)
   - [1. Eureka Discovery Server (Port: 8761)](#1-eureka-discovery-server-port-8761)
   - [2. Spring Cloud API Gateway (Port: 6004)](#2-spring-cloud-api-gateway-port-6004)
   - [3. User Management Service (Port: 6001)](#3-user-management-service-port-6001)
   - [4. Vehicle Fleet Service (Port: 6002)](#4-vehicle-fleet-service-port-6002)
   - [5. Booking & Reservation Service (Port: 6003)](#5-booking--reservation-service-port-6003)
7. [Inter-Service Communication & Fault Tolerance](#-inter-service-communication--fault-tolerance)
   - [A. Booking Service → Vehicle Service (VehicleClient)](#a-booking-service--vehicle-service-vehicleclient)
   - [B. Booking Service → User Service (UserClient)](#b-booking-service--user-service-userclient)
   - [C. User Service → Booking Service (BookingClient)](#c-user-service--booking-service-bookingclient)
   - [D. Feign JWT Token Relay Mechanism](#d-feign-jwt-token-relay-mechanism)
   - [E. Resilience4j Circuit Breaker Engine & Fallback Policies](#e-resilience4j-circuit-breaker-engine--fallback-policies)
8. [Complete REST API Catalog & Request/Response Contracts](#-complete-rest-api-catalog--requestresponse-contracts)
9. [Spring Boot Actuator Monitoring Matrix](#-spring-boot-actuator-monitoring-matrix)
10. [Swagger UI / OpenAPI Documentation Guide](#-swagger-ui--openapi-documentation-guide)
11. [Database Setup & Schema Specifications](#-database-setup--schema-specifications)
12. [Startup Sequence & Execution Guide](#-startup-sequence--execution-guide)
13. [End-to-End Verification Scenarios](#-end-to-end-verification-scenarios)
14. [Security, Governance & Best Practices](#-security-governance--best-practices)

---

## 🌟 Executive Overview
**DriveEase** is an enterprise-grade, distributed microservices platform engineered for commercial vehicle rental management, real-time fleet telematics tracking, asset lifecycle monitoring, and user identity management.

Built using **Java 21 (LTS)**, **Spring Boot 4.1.1**, and **Spring Cloud 2025.1.3**, the system decouples domain concerns into dedicated autonomous microservices, orchestrated via **Netflix Eureka**, routed through a centralized **Spring Cloud Gateway (WebMVC)**, secured with **stateless JWT RBAC (Role-Based Access Control)**, and guarded against cascade failures using **Resilience4j Circuit Breakers**.

---

## 🎯 Problem Statement Alignment (PS005)

| Problem Statement Requirement | Backend Implementation Status | Architectural Verification |
| :--- | :---: | :--- |
| **Vehicle Listing & Inventory** | ✅ **VERIFIED** | `VehicleService` exposes dynamic inventory, categories (Sedan, SUV, Luxury, Electric), rate models, seat counts, and fuel types. |
| **Fleet State Lifecycle Tracking** | ✅ **VERIFIED** | State transitions automatically synchronized upon booking creation (`AVAILABLE` $\rightarrow$ `BOOKED`), return processing (`BOOKED` $\rightarrow$ `AVAILABLE`), and cancel (`BOOKED` $\rightarrow$ `AVAILABLE`). |
| **User Existence & Identity Check** | ✅ **VERIFIED** | `BookingService` dynamically validates user existence via `UserClient` (`UserService`) before accepting any reservation. |
| **Overlapping Booking Collision Prevention** | ✅ **VERIFIED** | Enforces temporal collision checks (`requestedStart < existingEnd && requestedEnd > existingStart`) preventing double reservations. |
| **Duration Lifecycle & Billing Calculation** | ✅ **VERIFIED** | Automatic calculation using `ChronoUnit.DAYS.between(startDate, endDate) * pricePerDay`. |
| **JWT Stateless Security & RBAC** | ✅ **VERIFIED** | HMAC-SHA256 tokens carrying role-based authorities (`ROLE_CUSTOMER`, `ROLE_ADMIN`) with automatic Feign Token Relay. |
| **Eureka Service Discovery** | ✅ **VERIFIED** | DNS-free dynamic discovery and client-side load balancing (`lb://`). |
| **Inter-Service Communication** | ✅ **VERIFIED** | Declarative Spring Cloud OpenFeign clients connecting `BookingService` $\leftrightarrow$ `VehicleService`, `BookingService` $\rightarrow$ `UserService`, and `UserService` $\leftrightarrow$ `BookingService`. |
| **Circuit Breakers & Fault Tolerance** | ✅ **VERIFIED** | Resilience4j circuit breakers with sliding windows, failure rate thresholds, and graceful fallbacks. |

---

## 🛠️ Technology Stack

* **Language & Runtime:** Java 21 (LTS)
* **Framework:** Spring Boot 4.1.1
* **Cloud & Discovery:** Spring Cloud 2025.1.3 (Eureka Server, OpenFeign, Spring Cloud Gateway WebMVC)
* **Fault Tolerance & Circuit Breaking:** Resilience4j (`spring-cloud-starter-circuitbreaker-resilience4j`)
* **Security & Authentication:** Spring Security 6.x, JJWT 0.11.5 (JSON Web Token), BCrypt Password Encoder
* **Persistence & Database:** Spring Data JPA, Hibernate 6.x, PostgreSQL
* **Observability & Diagnostics:** Spring Boot Starter Actuator, Micrometer
* **Documentation & Contracts:** SpringDoc OpenAPI 3.0.3 (Swagger UI)
* **Build Tool:** Apache Maven Wrapper (`./mvnw.cmd`)

---

## 🏛️ System Architecture

```mermaid
flowchart TD
    Client["Client / Frontend App / Postman / Swagger"]

    subgraph GatewayLayer ["Routing & Security Layer"]
        Gateway["API Gateway : 6004\n(Central CORS & LoadBalancer)"]
    end

    subgraph DiscoveryLayer ["Service Registry"]
        Eureka["Eureka Discovery Server : 8761\n(Dynamic Registration & Heartbeat)"]
    end

    subgraph CoreServices ["Business Microservices"]
        UserService["User Service : 6001\n(Auth, Profiles & JWT Issuer)"]
        VehicleService["Vehicle Service : 6002\n(Fleet Assets & Telematics)"]
        BookingService["Booking Service : 6003\n(Reservation & Billing Engine)"]
    end

    subgraph DatabaseLayer ["PostgreSQL Persistence Layer"]
        UserDB[("driveease_userdb\n:5432")]
        VehicleDB[("driveease_vehicledb\n:5432")]
        BookingDB[("driveease_bookingdb\n:5432")]
    end

    Client -->|HTTP Requests / Bearer Token| Gateway
    Gateway -->|Resolve Services| Eureka
    CoreServices -->|Heartbeat & Register| Eureka

    Gateway -->|/user/**| UserService
    Gateway -->|/vehicle/**| VehicleService
    Gateway -->|/booking/**| BookingService

    UserService --> UserDB
    VehicleService --> VehicleDB
    BookingService --> BookingDB

    BookingService -.->|Feign: getVehicleById & updateVehicleStatus| VehicleService
    BookingService -.->|Feign: getUserById / Validate User| UserService
    UserService -.->|Feign: getBookingsByUserId| BookingService
```

---

## ✅ In-Depth Service Verification Matrix

All 5 microservices have been inspected in-depth. The table below provides the comprehensive status:

| Service Name | Port | Build Status | Database | Key Responsibilities | Verification Status |
| :--- | :---: | :---: | :--- | :--- | :---: |
| **Eureka Server** | `8761` | `SUCCESS` | N/A | Central service registry and instance heartbeat monitor | ✅ **WORKING** |
| **API Gateway** | `6004` | `SUCCESS` | N/A | Dynamic `lb://` routing, global CORS filter, reverse proxy | ✅ **WORKING** |
| **User Service** | `6001` | `SUCCESS` | PostgreSQL (`driveease_userdb`) | Registration, BCrypt Auth, JWT Token issuance, composite profile + booking queries | ✅ **WORKING** |
| **Vehicle Service** | `6002` | `SUCCESS` | PostgreSQL (`driveease_vehicledb`) | Fleet catalog, category filtering, availability checks, state transitions | ✅ **WORKING** |
| **Booking Service** | `6003` | `SUCCESS` | PostgreSQL (`driveease_bookingdb`) | Overlap collision checks, total billing calculation, booking lifecycle orchestration | ✅ **WORKING** |

---

## 📦 Microservices Breakdown & Deep Inspection

### 1. Eureka Discovery Server (Port: 8761)
* **Directory:** `EurekaServer/`
* **Annotations:** `@SpringBootApplication`, `@EnableEurekaServer`
* **Configuration:**
  * `eureka.client.register-with-eureka=false`
  * `eureka.client.fetch-registry=false`
  * `eureka.server.wait-time-in-ms-when-sync-empty=0`
* **Health Endpoint:** [http://localhost:8761/actuator/health](http://localhost:8761/actuator/health)
* **Dashboard:** [http://localhost:8761](http://localhost:8761)

---

### 2. Spring Cloud API Gateway (Port: 6004)
* **Directory:** `APIGateway/`
* **Annotations:** `@SpringBootApplication`, `@EnableDiscoveryClient`
* **CORS Config:** Configured in `CorsConfig.java` allowing `*` origins, credentials, and methods `GET, POST, PUT, DELETE, OPTIONS, PATCH`.
* **Routing Rules:**
  * Route ID: `user-service` $\rightarrow$ `Path=/user/**` $\rightarrow$ `lb://user-service`
  * Route ID: `vehicle-service` $\rightarrow$ `Path=/vehicle/**` $\rightarrow$ `lb://vehicle-service`
  * Route ID: `booking-service` $\rightarrow$ `Path=/booking/**` $\rightarrow$ `lb://booking-service`
* **Health Endpoint:** [http://localhost:6004/actuator/health](http://localhost:6004/actuator/health)

---

### 3. User Management Service (Port: 6001)
* **Directory:** `UserService/`
* **Database:** PostgreSQL `driveease_userdb`
* **Annotations:** `@SpringBootApplication`, `@EnableDiscoveryClient`, `@EnableFeignClients`
* **Security & Auth:**
  * Password hashing via `BCryptPasswordEncoder`
  * JWT Generation via `JwtUtil` (HS256, 24-hour expiration)
  * PreAuthorize validation for `ROLE_ADMIN` and `ROLE_CUSTOMER`
* **Composite Endpoint:** `GET /user/profile/bookings` and `GET /user/display/{id}/bookings` dynamically aggregate user data and booking history from `BookingService` using `BookingClient`.
* **Swagger UI:** [http://localhost:6001/swagger-ui/index.html](http://localhost:6001/swagger-ui/index.html)

---

### 4. Vehicle Fleet Service (Port: 6002)
* **Directory:** `VehicleService/`
* **Database:** PostgreSQL `driveease_vehicledb`
* **Annotations:** `@SpringBootApplication`, `@EnableDiscoveryClient`
* **State Management:**
  * Supported statuses: `AVAILABLE`, `BOOKED`, `MAINTENANCE`, `OUT_OF_SERVICE`, `DECOMMISSIONED`
  * Status transition endpoint: `PUT /vehicle/updatestatus/{id}?status=...` (allows inter-service synchronization from `BookingService`)
* **Swagger UI:** [http://localhost:6002/swagger-ui/index.html](http://localhost:6002/swagger-ui/index.html)

---

### 5. Booking & Reservation Service (Port: 6003)
* **Directory:** `BookingService/`
* **Database:** PostgreSQL `driveease_bookingdb`
* **Annotations:** `@SpringBootApplication`, `@EnableDiscoveryClient`, `@EnableFeignClients`
* **Core Business Logic:**
  * **User Existence Verification:** Invokes `userClient.getUserById(userId)` before confirming booking.
  * **Vehicle Verification:** Invokes `vehicleClient.getVehicleById(vehicleId)` to check active status and price rate.
  * **Date Collision Check:** `findByVehicleIdAndStartDateLessThanAndEndDateGreaterThan` query checks if vehicle is reserved during the requested interval.
  * **Automatic Fleet State Update:** Invokes `vehicleClient.updateVehicleStatus(vehicleId, "BOOKED")` on create, and `updateVehicleStatus(vehicleId, "AVAILABLE")` on cancellation or return.
* **Swagger UI:** [http://localhost:6003/swagger-ui/index.html](http://localhost:6003/swagger-ui/index.html)

---

## 🔄 Inter-Service Communication & Fault Tolerance

### A. Booking Service → Vehicle Service (`VehicleClient`)
When a customer reserves a vehicle, `BookingService` calls `VehicleService` to verify vehicle price/status and mark it as `BOOKED`:
```java
@FeignClient(name = "vehicle-service", fallback = VehicleClient.VehicleClientFallback.class)
public interface VehicleClient {
    @GetMapping("/vehicle/display/{id}")
    VehicleResponse getVehicleById(@PathVariable("id") Long id);

    @PutMapping("/vehicle/updatestatus/{id}")
    VehicleResponse updateVehicleStatus(@PathVariable("id") Long id, @RequestParam("status") String status);
}
```

### B. Booking Service → User Service (`UserClient`)
When creating or updating a booking, `BookingService` calls `UserService` to validate that the provided `userId` exists before proceeding:
```java
@FeignClient(name = "user-service", fallback = UserClient.UserClientFallback.class)
public interface UserClient {
    @GetMapping("/user/display/{id}")
    UserResponse getUserById(@PathVariable("id") Long id);
}
```

### C. User Service → Booking Service (`BookingClient`)
When a user or admin requests user profile details along with their rental bookings, `UserService` calls `BookingService` to retrieve their booking records:
```java
@FeignClient(name = "booking-service", fallback = BookingClient.BookingClientFallback.class)
public interface BookingClient {
    @GetMapping("/booking/displaybyuser")
    List<BookingDTO> getBookingsByUserId(@RequestParam("userid") Long userId);
}
```

### D. Feign JWT Token Relay Mechanism
To ensure secure inter-service calls, both `UserService` and `BookingService` include a Feign `RequestInterceptor` (`FeignClientConfig`) that intercepts incoming HTTP requests, extracts the JWT `Authorization: Bearer <token>` header, and propagates it forward to all downstream Feign REST calls:
```java
@Configuration
public class FeignClientConfig {
    @Bean
    public RequestInterceptor requestInterceptor() {
        return requestTemplate -> {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                String authHeader = attributes.getRequest().getHeader("Authorization");
                if (authHeader != null && !authHeader.isBlank()) {
                    requestTemplate.header("Authorization", authHeader);
                }
            }
        };
    }
}
```

### E. Resilience4j Circuit Breaker Engine & Fallback Policies
`BookingService` and `UserService` are protected with **Resilience4j Circuit Breakers** configured in `application.properties`:

```mermaid
stateDiagram-v2
    [*] --> CLOSED : Normal Operation (Calls route to target service)
    CLOSED --> OPEN : Failure Rate >= 50% (Sliding Window: 10 calls)
    OPEN --> HALF_OPEN : 10 Seconds Wait Duration Elapsed
    HALF_OPEN --> CLOSED : 3 Consecutive Trial Calls Succeed
    HALF_OPEN --> OPEN : Trial Call Fails
    OPEN --> Fallback : Immediate execution of Fallback bean (No network call)
```

#### Fallback Safeguards:
1. **`VehicleClientFallback` in BookingService:** If `VehicleService` is down, gracefully informs the client that the service is undergoing recovery rather than failing with an unhandled 500 error.
2. **`UserClientFallback` in BookingService:** If `UserService` is unreachable, safely returns `null` triggering a controlled `ResourceNotFoundException`.
3. **`BookingClientFallback` in UserService:** If `BookingService` is down, returns an empty list `[]` so the user can still view their personal profile without downtime.

---

## 📚 Complete REST API Catalog & Request/Response Contracts

> All requests can be made directly to the **API Gateway** (`http://localhost:6004`) or to the individual microservice ports.

### 👤 User Management Service (`/user/**`)

| HTTP Method | Endpoint | Access Level | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/user/` | Public | Service health welcome message |
| `POST` | `/user/add` | Public | Register new customer or admin |
| `POST` | `/user/login` | Public | Authenticate user & receive JWT token |
| `GET` | `/user/profile` | `ADMIN`, `CUSTOMER` | Get profile of logged-in user |
| `GET` | `/user/profile/bookings` | `ADMIN`, `CUSTOMER` | **Composite**: Get profile + all rental bookings |
| `PUT` | `/user/profile` | `ADMIN`, `CUSTOMER` | **Update profile**: Update logged-in user profile |
| `GET` | `/user/displayall` | `ADMIN` Only | Retrieve all registered users |
| `GET` | `/user/display/{id}` | `ADMIN`, `CUSTOMER` / Feign | Retrieve user details by ID |
| `GET` | `/user/display/{id}/bookings` | `ADMIN` Only | **Composite**: Retrieve user details + bookings by ID |
| `PUT` | `/user/update/{id}` | `ADMIN` Only | Update user profile and role by ID |
| `DELETE` | `/user/delete/{id}` | `ADMIN` Only | Delete user account by ID |

#### Example: User Registration Request (`POST /user/add`)
```json
{
  "name": "Alex Mercer",
  "email": "alex.mercer@driveease.com",
  "password": "SecurePassword123!",
  "contact": "+1 (555) 019-2834",
  "role": "CUSTOMER"
}
```

#### Example: User Login Response (`POST /user/login`)
```json
{
  "id": 1,
  "name": "Alex Mercer",
  "email": "alex.mercer@driveease.com",
  "contact": "+1 (555) 019-2834",
  "role": "CUSTOMER",
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

---

### 🚘 Vehicle Fleet Service (`/vehicle/**`)

| HTTP Method | Endpoint | Access Level | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/vehicle/` | Public | Service health welcome message |
| `POST` | `/vehicle/add` | `ADMIN` Only | Add new vehicle to fleet inventory |
| `GET` | `/vehicle/displayall` | Public | List all vehicles across all categories |
| `GET` | `/vehicle/available` | Public | List all vehicles currently available |
| `GET` | `/vehicle/status/{status}` | Public | Filter vehicles by status (`AVAILABLE`, `BOOKED`, `MAINTENANCE`) |
| `GET` | `/vehicle/display/{id}` | Public | Get single vehicle specifications by ID |
| `PUT` | `/vehicle/update/{id}` | `ADMIN` Only | Update vehicle specifications and pricing |
| `DELETE` | `/vehicle/delete/{id}` | `ADMIN` Only | Remove vehicle asset from fleet |
| `PUT` | `/vehicle/updatestatus/{id}` | Public / Feign | Update vehicle status (Used by OpenFeign) |
| `GET` | `/vehicle/checkavailability/{id}` | Public | Check instant availability status of vehicle |

#### Example: Add Vehicle Request (`POST /vehicle/add`)
```json
{
  "vehicleNumber": "KA01-MJ-9090",
  "name": "Model S Plaid",
  "brand": "Tesla",
  "model": "2025",
  "category": "Electric",
  "pricePerDay": 120.0,
  "status": "AVAILABLE",
  "location": "Airport Hub Terminal 2",
  "fuelType": "Electric",
  "seatingCapacity": 5
}
```

---

### 📑 Booking & Reservation Service (`/booking/**`)

| HTTP Method | Endpoint | Access Level | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/booking/` | Public | Service health welcome message |
| `POST` | `/booking/add` | `ADMIN`, `CUSTOMER` | Create new vehicle reservation |
| `GET` | `/booking/displayall` | `ADMIN` Only | Retrieve all system booking records |
| `GET` | `/booking/display/{id}` | `ADMIN`, `CUSTOMER` | Get booking details by ID |
| `PUT` | `/booking/update/{id}` | `ADMIN`, `CUSTOMER` | Modify booking dates or vehicle asset |
| `DELETE` | `/booking/delete/{id}` | `ADMIN` Only | Delete booking record (inactive bookings only) |
| `GET` | `/booking/displaybyuser?userid={id}` | `ADMIN`, `CUSTOMER` | View rental history for specific user |
| `GET` | `/booking/displaybyvehicle?vehicleid={id}` | `ADMIN` Only | View rental history for specific vehicle |
| `GET` | `/booking/displaybystatus?status={status}` | `ADMIN` Only | Filter bookings by status (`CONFIRMED`, `CANCELLED`, `COMPLETED`) |
| `GET` | `/booking/checkavailability/{vehicleid}` | Public | Check date range availability without booking |
| `PUT` | `/booking/cancel/{id}` | `ADMIN`, `CUSTOMER` | Cancel reservation and release vehicle |
| `PUT` | `/booking/return/{id}` | `ADMIN`, `CUSTOMER` | Process vehicle return & complete booking |

#### Example: Create Booking Request (`POST /booking/add`)
```json
{
  "userId": 1,
  "vehicleId": 1,
  "startDate": "2026-10-01",
  "endDate": "2026-10-05"
}
```

#### Example: Create Booking Response (`POST /booking/add`)
```json
{
  "id": 101,
  "userId": 1,
  "vehicleId": 1,
  "startDate": "2026-10-01",
  "endDate": "2026-10-05",
  "status": "CONFIRMED",
  "totalAmount": 480.0,
  "createdAt": "2026-09-28T11:00:00",
  "updatedAt": "2026-09-28T11:00:00"
}
```

---

## 📊 Spring Boot Actuator Monitoring Matrix

| Service | Port | Health Check | Application Info | Bean Graph | Request Mappings | Real-Time Metrics |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Eureka Server** | `8761` | [:8761/actuator/health](http://localhost:8761/actuator/health) | [:8761/actuator/info](http://localhost:8761/actuator/info) | [:8761/actuator/beans](http://localhost:8761/actuator/beans) | [:8761/actuator/mappings](http://localhost:8761/actuator/mappings) | [:8761/actuator/metrics](http://localhost:8761/actuator/metrics) |
| **API Gateway** | `6004` | [:6004/actuator/health](http://localhost:6004/actuator/health) | [:6004/actuator/info](http://localhost:6004/actuator/info) | [:6004/actuator/beans](http://localhost:6004/actuator/beans) | [:6004/actuator/mappings](http://localhost:6004/actuator/mappings) | [:6004/actuator/metrics](http://localhost:6004/actuator/metrics) |
| **User Service** | `6001` | [:6001/actuator/health](http://localhost:6001/actuator/health) | [:6001/actuator/info](http://localhost:6001/actuator/info) | [:6001/actuator/beans](http://localhost:6001/actuator/beans) | [:6001/actuator/mappings](http://localhost:6001/actuator/mappings) | [:6001/actuator/metrics](http://localhost:6001/actuator/metrics) |
| **Vehicle Service** | `6002` | [:6002/actuator/health](http://localhost:6002/actuator/health) | [:6002/actuator/info](http://localhost:6002/actuator/info) | [:6002/actuator/beans](http://localhost:6002/actuator/beans) | [:6002/actuator/mappings](http://localhost:6002/actuator/mappings) | [:6002/actuator/metrics](http://localhost:6002/actuator/metrics) |
| **Booking Service** | `6003` | [:6003/actuator/health](http://localhost:6003/actuator/health) | [:6003/actuator/info](http://localhost:6003/actuator/info) | [:6003/actuator/beans](http://localhost:6003/actuator/beans) | [:6003/actuator/mappings](http://localhost:6003/actuator/mappings) | [:6003/actuator/metrics](http://localhost:6003/actuator/metrics) |

---

## 📑 Swagger UI / OpenAPI Documentation Guide

Each microservice generates interactive OpenAPI 3.0 documentation with built-in JWT Bearer authentication:

* **User Service Swagger UI:** [http://localhost:6001/swagger-ui/index.html](http://localhost:6001/swagger-ui/index.html)
* **Vehicle Service Swagger UI:** [http://localhost:6002/swagger-ui/index.html](http://localhost:6002/swagger-ui/index.html)
* **Booking Service Swagger UI:** [http://localhost:6003/swagger-ui/index.html](http://localhost:6003/swagger-ui/index.html)

#### How to Authorize in Swagger UI:
1. Log in via `POST /user/login` (or register via `POST /user/add`).
2. Copy the returned `token` string.
3. In Swagger UI, click the **Authorize** button (padlock icon).
4. Enter `Bearer <your_token>` or paste your token and click **Authorize**.

---

## 🗄️ Database Setup & Schema Specifications

Create three PostgreSQL databases in your local or remote instance:

```sql
-- Execute in PostgreSQL (psql / pgAdmin)
CREATE DATABASE driveease_userdb;
CREATE DATABASE driveease_vehicledb;
CREATE DATABASE driveease_bookingdb;
```

### Table Structures (Auto-created via Hibernate `ddl-auto=update`):

1. **`driveease_userdb` $\rightarrow$ `users` table:**
   * `id` (BIGSERIAL PRIMARY KEY)
   * `name` (VARCHAR NOT NULL)
   * `email` (VARCHAR NOT NULL UNIQUE)
   * `password` (VARCHAR NOT NULL - BCrypt Hashed)
   * `contact` (VARCHAR NOT NULL)
   * `role` (VARCHAR NOT NULL - `CUSTOMER` / `ADMIN`)

2. **`driveease_vehicledb` $\rightarrow$ `vehicles` table:**
   * `id` (BIGSERIAL PRIMARY KEY)
   * `vehicle_number` (VARCHAR NOT NULL UNIQUE)
   * `name` (VARCHAR NOT NULL)
   * `brand` (VARCHAR NOT NULL)
   * `model` (VARCHAR NOT NULL)
   * `category` (VARCHAR NOT NULL)
   * `price_per_day` (DOUBLE PRECISION NOT NULL)
   * `status` (VARCHAR NOT NULL - `AVAILABLE` / `BOOKED` / `MAINTENANCE`)
   * `location` (VARCHAR NOT NULL)
   * `fuel_type` (VARCHAR NOT NULL)
   * `seating_capacity` (INT NOT NULL)

3. **`driveease_bookingdb` $\rightarrow$ `bookings` table:**
   * `id` (BIGSERIAL PRIMARY KEY)
   * `user_id` (BIGINT NOT NULL)
   * `vehicle_id` (BIGINT NOT NULL)
   * `start_date` (DATE NOT NULL)
   * `end_date` (DATE NOT NULL)
   * `status` (VARCHAR NOT NULL - `CONFIRMED` / `CANCELLED` / `COMPLETED`)
   * `total_amount` (DOUBLE PRECISION NOT NULL)
   * `created_at` (TIMESTAMP)
   * `updated_at` (TIMESTAMP)

---

## 🚀 Startup Sequence & Execution Guide

Start the services in the following order:

```
1. PostgreSQL Databases (Port 5432)
       │
       ▼
2. EurekaServer (Port 8761) ── (Wait ~10s for registry warmup)
       │
       ▼
3. APIGateway (Port 6004)
       │
       ▼
4. Business Microservices (UserService : 6001, VehicleService : 6002, BookingService : 6003)
```

### Execution Commands:

```powershell
# 1. Start Eureka Discovery Server
cd EurekaServer; .\mvnw.cmd spring-boot:run

# 2. Start Spring Cloud API Gateway
cd APIGateway; .\mvnw.cmd spring-boot:run

# 3. Start User Service
cd UserService; .\mvnw.cmd spring-boot:run

# 4. Start Vehicle Service
cd VehicleService; .\mvnw.cmd spring-boot:run

# 5. Start Booking Service
cd BookingService; .\mvnw.cmd spring-boot:run
```

---

## 🧪 End-to-End Verification Scenarios

### Scenario 1: Customer Registration & Login
1. `POST http://localhost:6004/user/add` with new user payload.
2. `POST http://localhost:6004/user/login` $\rightarrow$ Returns JWT token with `ROLE_CUSTOMER`.

### Scenario 2: Admin Adds Vehicle Fleet
1. Log in as `ADMIN` $\rightarrow$ Receive Admin JWT token.
2. `POST http://localhost:6004/vehicle/add` (with `Authorization: Bearer <ADMIN_TOKEN>`) $\rightarrow$ Creates vehicle in `AVAILABLE` state.

### Scenario 3: Customer Books Vehicle & State Transition
1. `POST http://localhost:6004/booking/add` with `userId`, `vehicleId`, `startDate`, and `endDate`.
2. `BookingService` verifies user via `UserClient` and vehicle via `VehicleClient`.
3. Checks date collision $\rightarrow$ Computes `totalAmount`.
4. Saves booking as `CONFIRMED` and automatically transitions vehicle status to `BOOKED`.

### Scenario 4: Overlapping Collision Prevention
1. Submit another booking request for the same `vehicleId` during the overlapping date window.
2. `BookingService` rejects request with HTTP 400: *"Vehicle is already booked for the selected dates"*.

### Scenario 5: Vehicle Return & Release
1. `PUT http://localhost:6004/booking/return/{id}`.
2. Booking status transitions to `COMPLETED`.
3. Vehicle status automatically transitions back to `AVAILABLE`.

### Scenario 6: Composite User Rental History
1. `GET http://localhost:6004/user/profile/bookings` with user JWT token.
2. `UserService` calls `BookingService` via `BookingClient` and returns the unified composite profile response.

---

## 🛡️ Security, Governance & Best Practices

1. **Stateless JWT Security:** Authentication is completely stateless (`SessionCreationPolicy.STATELESS`). Role-based authorization (`hasRole('ADMIN')`, `hasAnyRole('ADMIN', 'CUSTOMER')`) is enforced at method and endpoint levels.
2. **Centralized API Gateway CORS:** Cross-Origin Resource Sharing is controlled uniformly at the API Gateway level.
3. **Resilience & Fault Isolation:** Circuit breaker fallbacks prevent cascading failures when any downstream microservice experiences downtime or network latency.
4. **Standardized Exception Format:** Uniform JSON error responses managed across all services via `@RestControllerAdvice`:
   ```json
   {
     "timestamp": "2026-09-28T11:00:00.000",
     "status": 400,
     "message": "Vehicle is already booked for the selected dates"
   }
   ```
