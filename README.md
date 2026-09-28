# 🚗 DriveEase — Enterprise Backend Microservices Ecosystem
### PS005: Fleet Lifecycle & Rental Asset Management Platform

---

## 📖 Table of Contents
1. [Executive Overview](#-executive-overview)
2. [Problem Statement Alignment (PS005)](#-problem-statement-alignment-ps005)
3. [Technology Stack](#-technology-stack)
4. [System Architecture](#-system-architecture)
5. [Microservices Breakdown](#-microservices-breakdown)
   - [1. Eureka Discovery Server (Port: 8761)](#1-eureka-discovery-server-port-8761)
   - [2. Spring Cloud API Gateway (Port: 6004)](#2-spring-cloud-api-gateway-port-6004)
   - [3. User Management Service (Port: 6001)](#3-user-management-service-port-6001)
   - [4. Vehicle Fleet Service (Port: 6002)](#4-vehicle-fleet-service-port-6002)
   - [5. Booking & Reservation Service (Port: 6003)](#5-booking--reservation-service-port-6003)
6. [Inter-Service Communication & Circuit Breaker Architecture](#-inter-service-communication--circuit-breaker-architecture)
   - [A. Booking Service → Vehicle Service (VehicleClient)](#a-booking-service--vehicle-service-vehicleclient)
   - [B. User Service → Booking Service (BookingClient)](#b-user-service--booking-service-bookingclient)
   - [C. Resilience4j Circuit Breaker Engine & States](#c-resilience4j-circuit-breaker-engine--states)
7. [Complete REST API Catalog](#-complete-rest-api-catalog)
8. [Spring Boot Actuator Monitoring Matrix](#-spring-boot-actuator-monitoring-matrix)
9. [Swagger UI / OpenAPI Documentation](#-swagger-ui--openapi-documentation)
10. [Database Setup & Prerequisites](#-database-setup--prerequisites)
11. [Startup Sequence & Execution Guide](#-startup-sequence--execution-guide)
12. [Security, Governance & Best Practices](#-security-governance--best-practices)

---

## 🌟 Executive Overview
**DriveEase** is an enterprise-grade, distributed microservices platform engineered for commercial vehicle rentals, real-time fleet availability tracking, telematics lifecycle monitoring, and user identity management.

Built with **Java 21**, **Spring Boot 4.x**, and **Spring Cloud 2025.x**, the architecture isolates domain responsibilities into autonomous microservices, orchestrated dynamically via **Netflix Eureka**, routed through a centralized **Spring Cloud API Gateway**, secured with **stateless JWT RBAC**, and fortified against network faults using **Resilience4j Circuit Breakers**.

---

## 🎯 Problem Statement Alignment (PS005)

| Problem Statement Requirement | Implementation in DriveEase Backend |
| :--- | :--- |
| **Vehicle Listing & Availability** | `VehicleService` exposes dynamic inventory, categories, price rates, and real-time statuses (`AVAILABLE`, `BOOKED`, `MAINTENANCE`, `OUT_OF_SERVICE`, `DECOMMISSIONED`). |
| **Accurate Vehicle State Tracking** | Synchronized state transitions triggered upon booking creation (`AVAILABLE` $\rightarrow$ `BOOKED`), return processing (`BOOKED` $\rightarrow$ `AVAILABLE`), and maintenance schedules. |
| **Overlapping Booking Prevention** | `BookingService` enforces date mathematical collision checks (`requestedStart <= existingEnd && requestedEnd >= existingStart`) to prevent double bookings. |
| **Duration Lifecycles & Total Amount** | Automatic calculation using `ChronoUnit.DAYS.between(startDate, endDate) * pricePerDay`. |
| **JWT Endpoint Security** | Stateless HMAC-SHA256 tokens carrying role-based authorities (`ROLE_CUSTOMER`, `ROLE_ADMIN`). |
| **Eureka Service Discovery** | DNS-free dynamic discovery and client-side load balancing (`lb://`). |
| **Inter-Service Communication** | Declarative Spring Cloud OpenFeign clients connecting `BookingService` $\leftrightarrow$ `VehicleService` and `UserService` $\leftrightarrow$ `BookingService`. |

---

## 🛠️ Technology Stack
* **Language & Runtime:** Java 21 (LTS)
* **Framework:** Spring Boot 4.1.1
* **Cloud & Discovery:** Spring Cloud 2025.1.3 (Eureka Server, OpenFeign, Spring Cloud Gateway WebMVC)
* **Fault Tolerance & Circuit Breaking:** Resilience4j (`spring-cloud-starter-circuitbreaker-resilience4j`)
* **Security & Authentication:** Spring Security 6.x, JJWT 0.11.5 (JSON Web Token), BCrypt Password Encoder
* **Persistence & Database:** Spring Data JPA, Hibernate, PostgreSQL
* **Observability & Diagnostics:** Spring Boot Starter Actuator, Micrometer
* **Documentation & Contracts:** SpringDoc OpenAPI 3.0.3 (Swagger UI)
* **Build Tool:** Apache Maven Wrapper (`./mvnw.cmd`)

---

## 🏛️ System Architecture

```mermaid
flowchart TD
    Client["Client / Frontend App / Postman"]

    subgraph GatewayLayer ["Routing & Security Layer"]
        Gateway["API Gateway : 6004\n(Central CORS & LoadBalancer)"]
    end

    subgraph DiscoveryLayer ["Service Registry"]
        Eureka["Eureka Server : 8761\n(Dynamic Registration)"]
    end

    subgraph CoreServices ["Business Microservices"]
        UserService["User Service : 6001\n(Auth & User Profiles)"]
        VehicleService["Vehicle Service : 6002\n(Fleet & Telematics)"]
        BookingService["Booking Service : 6003\n(Reservation Engine)"]
    end

    subgraph DatabaseLayer ["PostgreSQL Databases"]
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
    UserService -.->|Feign: getBookingsByUserId| BookingService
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

### 2. Spring Cloud API Gateway (Port: 6004)
* **Directory:** `APIGateway/`
* **Purpose:** Central reverse proxy for all client traffic. Routes requests dynamically via Eureka `lb://` URIs and handles global CORS headers.
* **Routing Rules:**
  * `/user/**` $\rightarrow$ `lb://user-service`
  * `/vehicle/**` $\rightarrow$ `lb://vehicle-service`
  * `/booking/**` $\rightarrow$ `lb://booking-service`

---

### 3. User Management Service (Port: 6001)
* **Directory:** `UserService/`
* **Database:** PostgreSQL `driveease_userdb`
* **Purpose:** Handles user registration, BCrypt password hashing, JWT generation, user profile updates, and composite profile + rental history aggregation via `BookingClient`.
* **Roles:** `ROLE_CUSTOMER`, `ROLE_ADMIN`

---

### 4. Vehicle Fleet Service (Port: 6002)
* **Directory:** `VehicleService/`
* **Database:** PostgreSQL `driveease_vehicledb`
* **Purpose:** Manages vehicle assets, categories (Sedan, SUV, Luxury, Electric), daily rental rates, seat capacities, and fleet telematics states (`AVAILABLE`, `BOOKED`, `MAINTENANCE`, `OUT_OF_SERVICE`, `DECOMMISSIONED`).

---

### 5. Booking & Reservation Service (Port: 6003)
* **Directory:** `BookingService/`
* **Database:** PostgreSQL `driveease_bookingdb`
* **Purpose:** Validates rental date intervals, enforces overlap prevention algorithms, computes billing amounts (`pricePerDay * days`), transitions booking statuses (`CONFIRMED`, `CANCELLED`, `COMPLETED`), and synchronizes vehicle status via `VehicleClient`.

---

## 🔄 Inter-Service Communication & Circuit Breaker Architecture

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

### B. User Service → Booking Service (`BookingClient`)
When a user or admin requests user profile details along with their rental bookings, `UserService` calls `BookingService` to retrieve their booking records:
```java
@FeignClient(name = "booking-service", fallback = BookingClient.BookingClientFallback.class)
public interface BookingClient {
    @GetMapping("/booking/displaybyuser")
    List<BookingDTO> getBookingsByUserId(@RequestParam("userid") Long userId);
}
```

### C. Resilience4j Circuit Breaker Engine & States
Both `BookingService` and `UserService` are protected with **Resilience4j Circuit Breakers** configured in `application.properties`:

```mermaid
stateDiagram-v2
    [*] --> CLOSED : Normal Operation (Calls route to target service)
    CLOSED --> OPEN : Failure Rate >= 50% (Window: 10 calls)
    OPEN --> HALF_OPEN : 10 Seconds Wait Duration Elapsed
    HALF_OPEN --> CLOSED : 3 Consecutive Trial Calls Succeed
    HALF_OPEN --> OPEN : Trial Call Fails
    OPEN --> Fallback : Immediate execution of Fallback bean (No network call)
```

#### Fallback Safeguards:
1. **`VehicleClientFallback` in BookingService:** If `VehicleService` is down, returns a clear, user-friendly exception instead of crashing with an unhandled 500 error.
2. **`BookingClientFallback` in UserService:** If `BookingService` is down, returns an empty list `[]` so the user can still access their profile without service failure.

---

## 📚 Complete REST API Catalog

> All requests can be made directly to the **API Gateway** (`http://localhost:6004`) or to the individual microservice ports.

### 👤 User Service (`/user/**`)

| HTTP Method | Endpoint | Access Level | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/user/` | Public | Service health welcome message |
| `POST` | `/user/add` | Public | Register new customer or admin |
| `POST` | `/user/login` | Public | Authenticate user & receive JWT token |
| `GET` | `/user/profile` or `/user/displayprofile` | `ADMIN`, `CUSTOMER` | Get profile of logged-in user |
| `GET` | `/user/profile/bookings` or `/user/displayprofilebookings` | `ADMIN`, `CUSTOMER` | **Composite**: Get profile + all rental bookings |
| `PUT` | `/user/updateprofile` or `/user/profile` | `ADMIN`, `CUSTOMER` | **Update profile**: Update logged-in user profile |
| `GET` | `/user/displayall` | `ADMIN` Only | Retrieve all registered users |
| `GET` | `/user/display/{id}` | `ADMIN` Only | Retrieve user details by ID |
| `GET` | `/user/display/{id}/bookings` | `ADMIN` Only | **Composite**: Retrieve user details + bookings by ID |
| `PUT` | `/user/update/{id}` | `ADMIN` Only | Update user profile and role by ID |
| `DELETE` | `/user/delete/{id}` | `ADMIN` Only | Delete user account by ID |

---

### 🚘 Vehicle Service (`/vehicle/**`)

| HTTP Method | Endpoint | Access Level | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/vehicle/` | Public | Service health welcome message |
| `POST` | `/vehicle/add` | `ADMIN` Only | Add new vehicle to fleet inventory |
| `GET` | `/vehicle/displayall` | Public | List all vehicles across all categories |
| `GET` | `/vehicle/displayavailable` or `/vehicle/available` | Public | List all vehicles currently available |
| `GET` | `/vehicle/displaybystatus/{status}` or `/vehicle/status/{status}` | Public | Filter vehicles by status (`AVAILABLE`, `BOOKED`, `MAINTENANCE`) |
| `GET` | `/vehicle/display/{id}` | Public | Get single vehicle specifications by ID |
| `PUT` | `/vehicle/update/{id}` | `ADMIN` Only | Update vehicle specifications and pricing |
| `DELETE` | `/vehicle/delete/{id}` | `ADMIN` Only | Remove vehicle asset from fleet |
| `PUT` | `/vehicle/updatestatus/{id}` | Public / Feign | Update vehicle status (Used by OpenFeign) |
| `GET` | `/vehicle/checkavailability/{id}` | Public | Check instant availability status of vehicle |
| `POST` | `/vehicle/demo-token` | Public | Utility endpoint to generate test JWT token |

---

### 📑 Booking Service (`/booking/**`)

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
| `PUT` | `/booking/cancel/{id}` or `/booking/cancelbooking/{id}` | `ADMIN`, `CUSTOMER` | Cancel reservation and release vehicle |
| `PUT` | `/booking/return/{id}` or `/booking/returnvehicle/{id}` | `ADMIN`, `CUSTOMER` | Process vehicle return & complete booking |

---

## 📊 Spring Boot Actuator Monitoring Matrix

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

Create three PostgreSQL databases in your local or remote instance:

```sql
-- Connect to PostgreSQL
CREATE DATABASE driveease_userdb;
CREATE DATABASE driveease_vehicledb;
CREATE DATABASE driveease_bookingdb;
```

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

### Execution Commands (Powershell or Bash):

```bash
# 1. Start Eureka Server
cd EurekaServer && ./mvnw.cmd spring-boot:run

# 2. Start API Gateway
cd APIGateway && ./mvnw.cmd spring-boot:run

# 3. Start User Service
cd UserService && ./mvnw.cmd spring-boot:run

# 4. Start Vehicle Service
cd VehicleService && ./mvnw.cmd spring-boot:run

# 5. Start Booking Service
cd BookingService && ./mvnw.cmd spring-boot:run
```

---

## 🛡️ Security, Governance & Best Practices

1. **Stateless JWT Security:** Authentication is completely stateless (`SessionCreationPolicy.STATELESS`). Role-based authorization (`hasRole('ADMIN')`, `hasAnyRole('ADMIN', 'CUSTOMER')`) is enforced at method and endpoint levels.
2. **Centralized API Gateway CORS:** Cross-Origin Resource Sharing is controlled at the API Gateway level to avoid conflicts.
3. **Resilience & Fault Isolation:** Unreachable microservices gracefully trigger Circuit Breaker fallbacks without blocking client threads or throwing unhandled 500 exceptions.
4. **Standardized Exception Format:** Uniform error responses managed via `@RestControllerAdvice`:
   ```json
   {
     "timestamp": "2026-09-28T10:00:00.000",
     "status": 400,
     "message": "Vehicle is already booked for the selected dates"
   }
   ```
