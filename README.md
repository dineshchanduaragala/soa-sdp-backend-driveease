# 🚗 DriveEase — Enterprise Microservices Ecosystem
### Course: SOA Programming & Microservices (24SDCS03A)
### Problem Statement: PS005 — Fleet Lifecycle & Rental Asset Management Platform

---

## 📖 Table of Contents
1. [Executive Overview & Syllabus Alignment](#-executive-overview--syllabus-alignment)
2. [Problem Statement Alignment (PS005)](#-problem-statement-alignment-ps005)
3. [Technology Stack](#-technology-stack)
4. [System Architecture & Communication Flow](#-system-architecture--communication-flow)
5. [In-Depth Service Verification Matrix](#-in-depth-service-verification-matrix)
6. [Microservices Breakdown & Implementation Details](#-microservices-breakdown--implementation-details)
   - [1. Netflix Eureka Discovery Server (Port: 8761)](#1-netflix-eureka-discovery-server-port-8761)
   - [2. Spring Cloud API Gateway (Port: 6004)](#2-spring-cloud-api-gateway-port-6004)
   - [3. User Management Service (Port: 6001)](#3-user-management-service-port-6001)
   - [4. Vehicle Fleet Service (Port: 6002)](#4-vehicle-fleet-service-port-6002)
   - [5. Booking & Reservation Service (Port: 6003)](#5-booking--reservation-service-port-6003)
7. [Security Architecture & Single Sign-On (SSO) Flow](#-security-architecture--single-sign-on-sso-flow)
   - [Why Security Packages Exist in Every Service (Zero-Trust)](#why-security-packages-exist-in-every-service-zero-trust)
   - [Single Token Propagation Flow](#single-token-propagation-flow)
   - [Feign RequestInterceptor Token Relay](#feign-requestinterceptor-token-relay)
8. [Inter-Service Communication & Fault Tolerance](#-inter-service-communication--fault-tolerance)
   - [Resilience4j Circuit Breaker Engine & Fallbacks](#resilience4j-circuit-breaker-engine--fallbacks)
9. [Comprehensive Microservices Testing Suite (CO-4)](#-comprehensive-microservices-testing-suite-co-4)
   - [Repository Tests (JUnit 5 + Spring Data JPA)](#1-repository-testing-suite)
   - [Service Logic Tests (Pure JUnit 5 — No Mockito)](#2-service-layer--business-logic-testing)
   - [Controller & Security Tests (JUnit 5 + MockMvc)](#3-controller--security-testing-suite)
   - [How to Execute the Test Suites](#how-to-execute-the-test-suites)
10. [Complete REST API Catalog & Request/Response Contracts](#-complete-rest-api-catalog--requestresponse-contracts)
11. [Spring Boot Actuator Monitoring Matrix](#-spring-boot-actuator-monitoring-matrix)
12. [Swagger UI / OpenAPI Documentation Guide](#-swagger-ui--openapi-documentation-guide)
13. [Database Setup & Schema Specifications](#-database-setup--schema-specifications)
14. [Startup Sequence & Execution Guide](#-startup-sequence--execution-guide)
15. [End-to-End Verification Scenarios](#-end-to-end-verification-scenarios)

---

## 🌟 Executive Overview & Syllabus Alignment

**DriveEase** is an enterprise-grade, distributed microservices platform engineered for commercial vehicle rental management, real-time fleet telematics tracking, asset lifecycle monitoring, and user identity management.

Built using **Java 21 (LTS)**, **Spring Boot 4.1.1**, and **Spring Cloud 2025.1.3**, the system decouples domain concerns into dedicated autonomous microservices, orchestrated via **Netflix Eureka**, routed through a centralized **Spring Cloud Gateway (WebMVC)**, secured with **stateless JWT RBAC (Role-Based Access Control)**, and guarded against cascade failures using **Resilience4j Circuit Breakers**.

### 🎓 Course Outcome (CO) Implementation Status

| Course Outcome | Syllabus Description | Implementation in DriveEase | Status |
| :--- | :--- | :--- | :---: |
| **CO-1: SOA Foundations** | SOA principles, services, contracts, endpoints, governance, orchestration. | Decoupled domain services with strict DTO contracts, declarative Feign orchestration, REST endpoints, and OpenAPI documentation. | ✅ **IMPLEMENTED** |
| **CO-2: Microservices Security** | JWT authentication, Spring Security, CORS, role-based authorization (RBAC). | Stateless JWT security with HMAC-SHA256, centralized Gateway CORS filter, BCrypt hashing, and method-level security (`@PreAuthorize`). | ✅ **IMPLEMENTED** |
| **CO-3: Service Discovery & Infra** | Eureka Server/Client, Spring Cloud Gateway routing & load balancing, Database-per-service pattern. | Central Eureka registry (8761), Spring Cloud Gateway (6004) routing with `lb://`, 3 isolated PostgreSQL databases. | ✅ **IMPLEMENTED** |
| **CO-4: Microservices Testing** | Unit, integration, and security testing; JUnit 5, AssertJ, `@SpringBootTest`, `@Transactional`. | **55 Passing Automated Tests** written in **pure JUnit 5** (Zero Mockito): testing Repositories, Business Logic, and Security. | ✅ **IMPLEMENTED** |
| **CO-5: IaC, Docker & Cloud** | Multi-stage Docker, Docker Compose, Terraform, Vagrant, Cloud deployment. | *Phase 2 Scope (to be implemented upon request).* | ⏳ *Pending Phase 2* |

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
| **Booking Workflow Testing** | ✅ **VERIFIED** | Comprehensive JUnit 5 test suite validating booking collision logic, billing, cancellation, returns, and security access. |

---

## 🛠️ Technology Stack

* **Language & Runtime:** Java 21 (LTS)
* **Framework:** Spring Boot 4.1.1
* **Cloud & Discovery:** Spring Cloud 2025.1.3 (Eureka Server, OpenFeign, Spring Cloud Gateway WebMVC)
* **Fault Tolerance & Circuit Breaking:** Resilience4j (`spring-cloud-starter-circuitbreaker-resilience4j`)
* **Security & Authentication:** Spring Security 6.x / 7.x, JJWT 0.11.5 (JSON Web Token), BCrypt Password Encoder
* **Persistence & Database:** Spring Data JPA, Hibernate 7.x / 6.x, PostgreSQL
* **Testing Stack (CO-4):** JUnit 5 (Jupiter), AssertJ, Spring Test MockMvc, `@SpringBootTest`, `@Transactional`
* **Observability & Diagnostics:** Spring Boot Starter Actuator, Micrometer
* **Documentation & Contracts:** SpringDoc OpenAPI 3.0.3 (Swagger UI)
* **Build Tool:** Apache Maven Wrapper (`./mvnw.cmd`)

---

## 🏛️ System Architecture & Communication Flow

```mermaid
flowchart TD
    Client["Client / Frontend App / Postman / Swagger"]

    subgraph GatewayLayer ["Routing & Security Layer"]
        Gateway["API Gateway : 6004\n(Central CORS & LoadBalancer)"]
    end

    subgraph DiscoveryLayer ["Service Registry"]
        Eureka["Eureka Discovery Server : 8761\n(Dynamic Registration & Heartbeat)"]
    end

    subgraph CoreServices ["Autonomous Business Microservices"]
        UserService["User Service : 6001\n(Auth, Profiles & JWT Issuer)"]
        VehicleService["Vehicle Service : 6002\n(Fleet Assets & Telematics)"]
        BookingService["Booking Service : 6003\n(Reservation & Billing Engine)"]
    end

    subgraph DatabaseLayer ["PostgreSQL Persistence Layer (Database-per-Service)"]
        UserDB[("driveease_userdb\n:5432")]
        VehicleDB[("driveease_vehicledb\n:5432")]
        BookingDB[("driveease_bookingdb\n:5432")]
    end

    Client -->|HTTP Requests / Bearer Token| Gateway
    Gateway -->|Resolve Services via lb://| Eureka
    CoreServices -->|Heartbeat & Register| Eureka

    Gateway -->|/user/**| UserService
    Gateway -->|/vehicle/**| VehicleService
    Gateway -->|/booking/**| BookingService

    UserService --> UserDB
    VehicleService --> VehicleDB
    BookingService --> BookingDB

    BookingService -.->|Feign + Bearer Token Relay| VehicleService
    BookingService -.->|Feign + Bearer Token Relay| UserService
    UserService -.->|Feign + Bearer Token Relay| BookingService
```

---

## ✅ In-Depth Service Verification Matrix

| Service Name | Port | Build Status | Database | Key Responsibilities | Test Suite Status |
| :--- | :---: | :---: | :--- | :--- | :---: |
| **Eureka Server** | `8761` | `SUCCESS` | N/A | Central service registry and instance heartbeat monitor | 1 / 1 Passed |
| **API Gateway** | `6004` | `SUCCESS` | N/A | Dynamic `lb://` routing, global CORS filter, reverse proxy | 1 / 1 Passed |
| **User Service** | `6001` | `SUCCESS` | PostgreSQL (`driveease_userdb`) | Registration, BCrypt Auth, JWT Token issuance, composite profile + booking queries | 17 / 17 Passed |
| **Vehicle Service** | `6002` | `SUCCESS` | PostgreSQL (`driveease_vehicledb`) | Fleet catalog, category filtering, availability checks, state transitions | 15 / 15 Passed |
| **Booking Service** | `6003` | `SUCCESS` | PostgreSQL (`driveease_bookingdb`) | Overlap collision checks, total billing calculation, booking lifecycle orchestration | 21 / 21 Passed |
| **TOTAL** | | | | **All 5 Services Fully Validated** | **55 / 55 Passed** |

---

## 🔒 Security Architecture & Single Sign-On (SSO) Flow

### Why Security Packages Exist in Every Service (Zero-Trust)

A common question in microservices design:
> *"When a user logs in, do they get one token or multiple tokens? Why is there a security package in all 3 services?"*

1. **You use ONLY ONE SINGLE TOKEN:**
   When the user logs in at `POST /user/login`, `UserService` acts as the **Identity Provider (IdP)** and generates **one signed JWT**. The client stores this token and sends it in the `Authorization: Bearer <token>` header for **all** requests to `BookingService`, `VehicleService`, and `APIGateway`.

2. **Zero-Trust Token Validation (Resource Servers):**
   `VehicleService` and `BookingService` are **Resource Servers**. They do **not** issue tokens; they only **validate** incoming tokens. Because all three services share the same platform key:
   ```properties
   jwt.secret=driveeasefleetmanagementjwtsecretkey2026driveeaseplatformsecure
   ```
   Both `BookingService` and `VehicleService` can verify the signature and extract the user's role (`ROLE_CUSTOMER` or `ROLE_ADMIN`) in **CPU memory (< 1ms)** without making a network call to `UserService` or querying a database!

3. **Protection Against Direct Internal Calls:**
   Even if an attacker bypasses the gateway and calls `http://localhost:6002/vehicle/delete/1` directly, `VehicleService`'s `JwtFilter` immediately blocks the request with **HTTP 401 Unauthorized**.

### Feign RequestInterceptor Token Relay

When a client calls `BookingService` to create a booking, `BookingService` must internally call `VehicleService` to update the vehicle's state to `BOOKED`. 

To ensure the downstream call remains authenticated, both `BookingService` and `UserService` use a Feign `RequestInterceptor` located in `configuration/FeignClientConfig.java`:

```java
@Configuration
public class FeignClientConfig {

    @Bean
    public RequestInterceptor requestInterceptor() {
        return template -> {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                String authHeader = request.getHeader("Authorization");
                if (authHeader != null && !authHeader.isBlank()) {
                    // Propagate the Bearer Token to the downstream microservice
                    template.header("Authorization", authHeader);
                }
            }
        };
    }
}
```

```
[ Client ] ──(Authorization: Bearer Token)──► [ BookingService ]
                                                    │
                                                    │ Feign RequestInterceptor
                                                    │ (relays Bearer Token)
                                                    ▼
                                              [ VehicleService ] (Protected)
```

---

## 🔄 Inter-Service Communication & Fault Tolerance

### Resilience4j Circuit Breaker Engine & Fallbacks

Both `BookingService` and `UserService` are protected against cascading network failures using **Resilience4j Circuit Breakers** configured in `application.properties`:

```mermaid
stateDiagram-v2
    [*] --> CLOSED : Normal Operation (Calls route to target service)
    CLOSED --> OPEN : Failure Rate >= 50% (Sliding Window: 10 calls)
    OPEN --> HALF_OPEN : 10 Seconds Wait Duration Elapsed
    HALF_OPEN --> CLOSED : 3 Consecutive Trial Calls Succeed
    HALF_OPEN --> OPEN : Trial Call Fails
    OPEN --> Fallback : Immediate execution of Fallback bean (No network call)
```

#### Implemented Fallback Safeties:
1. **`VehicleClientFallback` in BookingService:** If `VehicleService` is down or recovering, throws a controlled `BookingException("Vehicle Service is temporarily unavailable (Circuit Breaker Active)")` instead of crashing with an unhandled HTTP 500.
2. **`UserClientFallback` in BookingService:** Safely returns `null`, triggering a controlled `ResourceNotFoundException`.
3. **`BookingClientFallback` in UserService:** Returns an empty booking list `[]` so users can still view their profile when the booking database or service is undergoing maintenance.

---

## 🧪 Comprehensive Microservices Testing Suite (CO-4)

The project includes **55 automated tests** built with **pure JUnit 5 (Jupiter)** and Spring Test. **Zero Mockito (`org.mockito.*`) was used.**

### 1. Repository Testing Suite (`@SpringBootTest` + `@Transactional`)
All repository tests run within transactions that automatically roll back, preventing database pollution:
* **[UserRepositoryTest.java](file:///C:/Users/ASUS/Downloads/SOAPROJECTWORKSPACE/DriveEase-backend/UserService/src/test/java/com/klef/soa/sdp/repository/UserRepositoryTest.java)** (4 Tests):
  - `testSaveAndFindById`: Verifies persistence and auto-generated ID.
  - `testFindByEmail_Success`: Tests retrieval by unique email.
  - `testFindByEmail_NotFound`: Tests empty optional return for missing users.
  - `testSaveDuplicateEmail_ThrowsException`: Enforces database unique email constraints (`DataIntegrityViolationException`).
* **[VehicleRepositoryTest.java](file:///C:/Users/ASUS/Downloads/SOAPROJECTWORKSPACE/DriveEase-backend/VehicleService/src/test/java/com/klef/soa/sdp/repository/VehicleRepositoryTest.java)** (4 Tests):
  - `testSaveAndFindById`: Validates fleet asset creation.
  - `testFindByStatus`: Tests filtering by operational status (`AVAILABLE`, `MAINTENANCE`).
  - `testFindByCategory`: Tests category filtering (`Electric`, `SUV`, `Sedan`).
  - `testFindByFuelType`: Tests powertrain queries.
* **[BookingRepositoryTest.java](file:///C:/Users/ASUS/Downloads/SOAPROJECTWORKSPACE/DriveEase-backend/BookingService/src/test/java/com/klef/soa/sdp/repository/BookingRepositoryTest.java)** (5 Tests):
  - `testSaveAndFindById`, `testFindByUserId`, `testFindByVehicleId`, `testFindByStatus`.
  - `testDateOverlapQuery_DetectsOverlap`: Tests temporal collision query:
    $$\text{requestedStart} < \text{existingEnd} \quad \text{AND} \quad \text{requestedEnd} > \text{existingStart}$$
    Validates overlapping start, overlapping end, adjacent dates (no collision), and disjoint ranges.

### 2. Service Layer & Business Logic Testing
* **[BookingServiceLogicTest.java](file:///C:/Users/ASUS/Downloads/SOAPROJECTWORKSPACE/DriveEase-backend/BookingService/src/test/java/com/klef/soa/sdp/service/BookingServiceLogicTest.java)** (8 Tests):
  - Mathematical billing calculation: $\text{days} \times \text{pricePerDay}$.
  - Validation: start date after end date throws `BookingException`.
  - Validation: same-day 0-day booking throws `BookingException`.
  - Parameter validation: missing user ID or date range.
  - Lifecycle rules: cancelled booking cannot be re-cancelled; returned booking cannot be re-returned.
  - Boundary interval logic checks.
* **[UserServiceLogicTest.java](file:///C:/Users/ASUS/Downloads/SOAPROJECTWORKSPACE/DriveEase-backend/UserService/src/test/java/com/klef/soa/sdp/service/UserServiceLogicTest.java)** (4 Tests):
  - BCrypt salt hashing and password match verification.
  - JWT token generation, expiration timestamp checks, subject extraction, and role claim parsing.
  - Role normalization: strips `ROLE_` prefix and defaults null roles to `CUSTOMER`.
* **[VehicleServiceLogicTest.java](file:///C:/Users/ASUS/Downloads/SOAPROJECTWORKSPACE/DriveEase-backend/VehicleService/src/test/java/com/klef/soa/sdp/service/VehicleServiceLogicTest.java)** (3 Tests):
  - State machine transition rules (`AVAILABLE` $\rightarrow$ `BOOKED` $\rightarrow$ `AVAILABLE` $\rightarrow$ `MAINTENANCE`).
  - DTO mapping and field completeness.
  - VehicleService token verification.

### 3. Controller & Security Testing Suite (`MockMvc` + Spring Security)
Tests the actual Spring Security filter chain with real tokens:
* **[UserControllerSecurityTest.java](file:///C:/Users/ASUS/Downloads/SOAPROJECTWORKSPACE/DriveEase-backend/UserService/src/test/java/com/klef/soa/sdp/controller/UserControllerSecurityTest.java)** (8 Tests):
  - Public endpoints return `200 OK`.
  - Protected endpoints without Bearer token return `401 Unauthorized`.
  - Protected admin endpoints accessed by customer token return `403 Forbidden`.
  - Protected admin endpoints accessed by admin token return `200 OK`.
  - Bad credentials on login return `401 Unauthorized`.
* **[VehicleControllerSecurityTest.java](file:///C:/Users/ASUS/Downloads/SOAPROJECTWORKSPACE/DriveEase-backend/VehicleService/src/test/java/com/klef/soa/sdp/controller/VehicleControllerSecurityTest.java)** (7 Tests):
  - Public catalog endpoints return `200 OK`.
  - `POST /vehicle/add` without token returns `401 Unauthorized`.
  - `POST /vehicle/add` with customer token returns `403 Forbidden`.
  - `POST /vehicle/add` with admin token returns `201 Created`.
* **[BookingControllerSecurityTest.java](file:///C:/Users/ASUS/Downloads/SOAPROJECTWORKSPACE/DriveEase-backend/BookingService/src/test/java/com/klef/soa/sdp/controller/BookingControllerSecurityTest.java)** (7 Tests):
  - Public availability check returns `200 OK`.
  - `POST /booking/add` without token returns `401 Unauthorized`.
  - Admin booking views accessed by customer return `403 Forbidden`.
  - Admin booking views accessed by admin return `200 OK`.

### How to Execute the Test Suites

Run from PowerShell at the project root:

```powershell
# 1. Run User Service Tests (17 tests)
cd UserService; .\mvnw.cmd test

# 2. Run Vehicle Service Tests (15 tests)
cd ..\VehicleService; .\mvnw.cmd test

# 3. Run Booking Service Tests (21 tests)
cd ..\BookingService; .\mvnw.cmd test

# 4. Run API Gateway & Eureka Tests
cd ..\APIGateway; .\mvnw.cmd test
cd ..\EurekaServer; .\mvnw.cmd test
```

---

## 📚 Complete REST API Catalog & Request/Response Contracts

> All requests can be routed through the **API Gateway** (`http://localhost:6004`) or called directly to individual service ports.

### 👤 User Management Service (`/user/**` — Port: 6001)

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

### 🚘 Vehicle Fleet Service (`/vehicle/**` — Port: 6002)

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

### 📑 Booking & Reservation Service (`/booking/**` — Port: 6003)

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
  "startDate": "2026-11-01",
  "endDate": "2026-11-05"
}
```

#### Example: Create Booking Response (`POST /booking/add`)
```json
{
  "id": 101,
  "userId": 1,
  "vehicleId": 1,
  "startDate": "2026-11-01",
  "endDate": "2026-11-05",
  "status": "CONFIRMED",
  "totalAmount": 480.0,
  "createdAt": "2026-10-29T11:00:00",
  "updatedAt": "2026-10-29T11:00:00"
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

Each business microservice generates interactive OpenAPI 3.0 documentation with built-in JWT Bearer authentication:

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

Create three PostgreSQL databases in your local PostgreSQL instance:

```sql
-- Execute in PostgreSQL (psql / pgAdmin)
CREATE DATABASE driveease_userdb;
CREATE DATABASE driveease_vehicledb;
CREATE DATABASE driveease_bookingdb;
```

### Table Structures (Auto-managed via Hibernate `ddl-auto=update`):

1. **`driveease_userdb` $\rightarrow$ `users` table:**
   * `id` (BIGSERIAL PRIMARY KEY)
   * `name` (VARCHAR NOT NULL)
   * `email` (VARCHAR NOT NULL UNIQUE)
   * `password` (VARCHAR NOT NULL - BCrypt Hashed)
   * `contact` (VARCHAR NOT NULL UNIQUE)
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

3. **`driveease_bookingdb` $\rightarrow$ `booking_table` table:**
   * `booking_id` (BIGSERIAL PRIMARY KEY)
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
2. `UserService` calls `BookingService` via `BookingClient` (propagating token via Feign RequestInterceptor) and returns the unified composite profile response.
