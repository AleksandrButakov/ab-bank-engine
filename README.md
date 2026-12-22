# AB Bank Credit Engine

Распределенная микросервисная система для автоматизации жизненного цикла кредитных продуктов физических лиц.
Спроектирована по принципам **Clean Architecture** и **Domain-Driven Design (DDD)** с акцентом на отказоустойчивость
(Event-Driven) и конкурентную обработку данных.

## 🏛️ Архитектура системы

Система состоит из трех изолированных микросервисов со своими независимыми базами данных PostgreSQL и асинхронным
взаимодействием через брокер сообщений Apache Kafka.

```text
               [ Браузер / Клиент (UI) ]
                           │
                           ▼ (REST API)
        ┌──────────────────────────────────────┐
        │         1. USER-SERVICE              │ (Порт: 8081)
        │  - Регистрация физлиц и ведение      │ (БД: users_db : 5432)
        │    текущих балансов счетов.          │
        └──────────────────────────────────────┘
              │                           ▲
              │ (REST / WebClient)        │ (Kafka Event: loan-activated)
              ▼                           │
        ┌──────────────────────────────────────┐
        │       2. SCORING-CONVEYOR            │ (Порт: 8082)
        │  - Неблокирующий реактивный скоринг  │ (Стек: Spring WebFlux)
        │    (проверка черных списков и ПДН).  │
        └──────────────────────────────────────┘
              │
              │ (Kafka Event: scoring-approved)
              ▼
        ┌──────────────────────────────────────┐
        │       3. LOAN-PROCESSING             │ (Порт: 8083)
        │  - Кредитное ядро, графики платежей, │ (БД: loans_db : 5433)
        │    многопоточный batch-процессинг.   │
        └──────────────────────────────────────┘
```

## ⚙️ Ключевые технические решения

* **Реактивный конвейер (`scoring-conveyor`):** На базе **Spring WebFlux** реализован неблокирующий параллельный опрос
  внешних проверок (БКИ, Антифрод, расчет ПДН) через `Mono.zip` с публикацией одобренных заявок в топик
  `scoring-approved`.
* **Eventual Consistency:** `loan-processing` создает кредитный договор с графиком платежей и публикует событие
  `loan-activated`, по которому `user-service` зачисляет средства на баланс клиента.
* **Highload Batch Processing:** Регламентное закрытие операционного дня (ежедневное начисление процентов) реализовано
  через пакетную обработку и кастомный `ThreadPoolExecutor`, ограниченный по числу ядер CPU (в сочетании с Virtual
  Threads Java 21 для I/O-операций).
* **Защита от Race Condition:** На уровне JPA-сущностей применен механизм **Optimistic Locking (`@Version`)** для
  предотвращения потери данных при конкурентных операциях со счетами и кредитами.
* **Качество и тестирование:** Изоляция слоев через DTO и MapStruct, версионирование схем БД через Liquibase, Unit-тесты
  (`StepVerifier`, Mockito) и интеграционные тесты с реальным PostgreSQL на **Testcontainers**.

## 🛠️ Технологический стек

* **Core:** Java 21 (Virtual Threads), Spring Boot 3.4, Spring WebFlux, Spring Data JPA
* **Инфраструктура и БД:** PostgreSQL 16, Liquibase, Apache Kafka (KRaft mode), Docker Compose
* **Инструменты:** Gradle (Kotlin DSL), MapStruct, Lombok, Springdoc OpenAPI (Swagger), JUnit 5, Testcontainers

## 🚀 Быстрый запуск локально

### 1. Поднятие инфраструктуры (БД и Kafka)

```bash
docker compose up -d
```

### 2. Сборка и прогон тестов (требуется запущенный Docker для Testcontainers)

```bash
./gradlew build
```

### 3. Запуск микросервисов

Запустите main-классы приложений в IntelliJ IDEA (или через `./gradlew bootRun`):

* `UserServiceApplication` (порт `8081`)
* `ScoringConveyorApplication` (порт `8082`)
* `LoanProcessingApplication` (порт `8083`)

## 🖥️ Веб-интерфейс и документация API

* **Клиентский UI банка:** `http://localhost:8081`
* **Kafka UI (мониторинг топиков):** `http://localhost:8080`
* **Swagger UI (User Service):** `http://localhost:8081/swagger-ui.html`
* **Swagger UI (Scoring Conveyor):** `http://localhost:8082/swagger-ui.html`
* **Swagger UI (Loan Processing):** `http://localhost:8083/swagger-ui.html`
