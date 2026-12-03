# AI Usage Log

**Project:** Clinic Appointment Booking (Jakarta EE 11 / WildFly 42 / PostgreSQL 17)

- **Student:** Ameni Gharbi
- **AI Assistants Used:** Claude, Codex, and Antigravity

## 1. Overview of My Work and AI Assistance

I developed this project based on my own ideas, requirements, design choices, and understanding of the clinic appointment booking workflow.

Throughout development, I defined what the application should do, how its users should interact with it, which business rules should be applied, and how the different parts of the application should work together.

I regularly provided AI assistants with my own explanations, requirements, proposed solutions, code attempts, Java methods, SQL queries, and test scenarios. I used their assistance mainly to understand technical problems, identify mistakes, correct my attempts, improve implementations, and obtain clearer versions of functions or configurations.

For example, when working on services, models, repositories, tests, or database configuration, I first explained the expected behavior or provided my initial attempt. The AI then helped me understand what was incorrect, suggested corrections, and explained how the improved version worked.

AI assistance also included generating or modifying some implementation elements when necessary. These contributions are identified in the chronological log rather than being presented as entirely manual work.

The project requirements, business decisions, expected application behavior, and acceptance of the final changes remained my responsibility.

## 2. How I Used AI During Development

| Area | My contribution and initial work | How AI helped me |
|---|---|---|
| Project requirements | I explained the clinic's workflow, user roles, appointment rules, and expected features. | Helped clarify my requirements, identify missing cases, and organize them into a technical plan. |
| Java methods and functions | I described the expected behavior of methods and sometimes supplied my first implementation. | Reviewed my logic, identified errors, explained the problems, and suggested corrected or improved versions. |
| Services | I defined the business rules for booking, cancellation, availability, authentication, and account management. | Helped correct service methods, improve validation, and understand transaction boundaries. |
| Models and entities | I identified the information that the application needed to store, including doctors, users, appointments, specialties, and availability slots. | Helped review entity attributes, relationships, JPA annotations, and mappings. |
| Repositories | I explained the information each repository needed to retrieve or update. | Helped correct JPQL queries, parameters, entity relationships, and database access methods. |
| Tests | I described the expected behavior and provided test scenarios or initial test attempts. | Helped identify missing assertions, correct test logic, improve test cases, and explain failures. Some test implementations were also generated or modified with AI assistance. |
| Database configuration | I chose PostgreSQL as the application database and explained the intended development and production environments. | Helped me understand the configuration and provided commands for database setup, connection checks, schema verification, and testing. |
| SQL scripts | I described the required database structure and constraints. | Helped review SQL statements, correct syntax, and align the schema with the JPA entities. |
| Jakarta EE configuration | I explained the deployment environment and the problems encountered with WildFly, JPA, Hibernate, and JTA. | Helped diagnose configuration errors and suggest corrections to persistence and deployment settings. |
| Servlets and REST API | I described the expected browser and API behavior, including validation and error responses. | Helped review request handling, DTO validation, HTTP responses, and security checks. |
| JSP and forms | I described the information that users should enter and the messages they should receive. | Helped correct form validation, improve error messages, and align the interface with backend rules. |
| Documentation | I provided the project structure, technical information, and documentation requirements. | Helped organize, clarify, correct, and complete technical explanations and Markdown files. |
| Debugging | I supplied error messages, logs, commands, and the context in which problems occurred. | Helped interpret the errors, identify possible causes, and suggest troubleshooting steps. |

## 3. Chronological Log

| Date | Assistant / Tool | My initial work, idea, or question | How AI helped me | My review and decisions |
|---|---|---|---|---|
| 2026-11-19 | Claude | I provided the assignment brief and asked for help understanding the project requirements. | Helped organize the requirements into an R1–R12 planning structure and explain the expected project and viva topics. | I reviewed the proposed structure and decided the final project scope. |
| 2026-11-23 | Claude | I explained how I wanted the Patient, Doctor, and Reception roles to work. | Helped clarify role responsibilities and correct my understanding of how anonymous patients and registered staff should be represented. | I chose the final role organization and kept patients independent from staff accounts. |
| 2026-11-23 | Claude | I proposed a one-hour cancellation rule and asked how to implement it. | Explained how to calculate the cancellation deadline and helped clarify where the rule should be checked. | I selected the one-hour rule and the calculation based on the appointment start time. |
| 2026-11-23 | Claude | I shared my initial user stories and asked for corrections and missing cases. | Helped improve the wording and identify cases involving reception booking, cancellation codes, appointment overlaps, and availability. | I selected the changes that matched my requirements. |
| 2026-11-23 | Claude | I proposed an appointment overlap condition and asked whether my logic was correct. | Explained the correct interval comparison: `existing.start < requested.end AND existing.end > requested.start`. | I adopted half-open intervals `[start, end)` to allow two consultations to be adjacent without overlapping. |
| 2026-11-23 | Claude | I explained how reception-created appointments should be identified in my database. | Helped review the relationship and correct the ERD using a `bookedBy` foreign key. | I chose the final relationship and adjusted it to match my schema. |
| 2026-11-23 | Claude | I provided my design ideas and asked for help organizing the design note. | Helped structure my explanations about the problem, user stories, entities, concurrency, and availability rules. | I reviewed the document and retained the design decisions I had selected. |
| 2026-11-23 | Claude | I explained what should happen when a doctor changes availability or becomes inactive while appointments already exist. | Helped compare possible solutions and explain how to preserve existing appointments. | I kept the existing five-entity model and selected service-level handling for affected appointments. |
| 2026-11-25 | Codex | I provided the objectives for the initial implementation steps and explained the JPA model and testing requirements. | Helped correct and complete entity mappings, repository methods, transaction configuration, and H2 test configuration. | I reviewed the entity relationships and verified the Maven build and initial tests. |
| 2026-11-25 | Codex | I described the expected behavior of booking, availability, user management, and security functions. | Helped review and improve Java methods in services, Servlets, and security filters. It also helped complete some implementation and test code. | I reviewed the business rules, session behavior, and the distinction between unit tests and database concurrency tests. |
| 2026-11-26 | Codex | I explained the REST endpoints I needed and provided PostgreSQL requirements and initial test expectations. | Helped correct REST resources, DTOs, repository queries, exception handling, and PostgreSQL integration tests. It also helped review my function and test attempts. | I reviewed the HTTP behavior and checked the PostgreSQL concurrency test results. |
| 2026-11-27 | Antigravity | I described problems involving appointment rescheduling, role navigation, access restrictions, and error handling. | Helped correct the appointment lifecycle, transaction rollback handling, security checks, and the related reception pages. Some implementation and test changes were also produced with AI assistance. | I reviewed the status transitions, role separation, locking order, and interface behavior. |
| 2026-11-28 | Antigravity | I requested help consolidating the project branch and correcting the documentation language and Git tracking. | Provided Git commands and helped update documentation and tracking configuration. | I checked the branch history and confirmed that local study notes remained excluded from Git. |
| 2026-12-01 | Antigravity | I supplied the WildFly and PostgreSQL environment details, the observed HTTP error, and my expected production behavior. | Helped diagnose the Hibernate/JTA connection issue, correct persistence configuration, review deployment scripts, and prepare database verification commands. | I executed credentialed database operations in my own terminal and verified the application using my own environment. |
| 2026-12-01 | Antigravity | I specified the final validation requirements: Gmail-only emails, mandatory patient email and phone, and password complexity. I also described the required documentation structure and screenshots. | Helped correct and centralize validation methods, update relevant services, forms, DTOs, Servlets, and tests, reorganize documentation, and capture actual SQL and test evidence. | I reviewed the validation rules, error messages, test results, documentation, and remaining release checks. |
| 2026-12-02 | Antigravity | I asked to check whether the running application was truly in production mode without demo data, review how `dev`/`prod` switching works, enforce the rule preventing passed appointments from being cancelled or rescheduled, and add structured comments explaining the mission, methods, conditions, and actions across every code file. | Verified the active WildFly deployment state, explained Maven profile resource filtering, implemented past-appointment cancellation and rescheduling guards across `AppointmentService`, Servlets, JSP views, and tests (`183` tests total), added structured `MISSION` headers, method Javadocs, and inline condition/action comments across all source, JSP, asset, test, configuration, and script files without altering behavior, updated the test report screenshot, and verified `-Pprod` deployment on WildFly 42. | I reviewed the past-appointment rules, commented files, full test/WAR build output, and live `-Pprod` deployment state before preparing the final commit. |

## 4. Examples of My Development Workflow

The following examples describe how I used AI assistance while working on different parts of the application.

### 4.1 Java methods and services

I explained what a method should do and provided the business rule or my initial code attempt.

For example, when working on appointment booking, I described the conditions that must be checked before saving an appointment. AI helped me review the method, identify missing validation, correct the logic, and explain why the checks were necessary.

The same approach was used for methods in:

- `AppointmentService`
- `AvailabilityService`
- `UserService`
- `AuthService`

### 4.2 Models and JPA entities

I identified the information that needed to be stored and explained the relationships between the application's objects.

AI helped me correct or clarify:

- Entity attributes and data types.
- Primary keys and foreign keys.
- `@OneToMany`, `@ManyToOne`, and other JPA relationships.
- `mappedBy` and ownership of relationships.
- Constraints and database mappings.

The entities included `Appointment`, `AvailabilitySlot`, `Doctor`, `Specialty`, and `User`.

### 4.3 Repositories and database queries

I described what information I needed from the database and the conditions for retrieving it.

AI helped me review repository methods, correct JPQL queries, understand query parameters, and check that database access matched the entity relationships.

### 4.4 Unit and integration tests

I described the behavior I wanted to verify and supplied test scenarios or initial test code.

AI helped me:

- Correct test methods and assertions.
- Identify missing test cases.
- Understand why a test failed.
- Improve test coverage.
- Distinguish mocked unit tests from database integration tests.
- Verify appointment overlap and concurrent booking behavior.

Some test classes and test implementations were also completed or modified with AI assistance.

### 4.5 Database and PostgreSQL configuration

I selected PostgreSQL for the application database and explained the development and production configuration requirements.

AI helped me understand the configuration files and supplied commands for tasks such as:

- Creating and checking the database.
- Applying or validating the SQL schema.
- Checking database connectivity.
- Configuring the WildFly datasource.
- Running Maven tests.
- Verifying the production deployment.

I executed credentialed commands in my own environment and kept database passwords in my own environment variables.

### 4.6 Debugging and troubleshooting

When an error occurred, I supplied the error message, logs, command output, and the steps that caused the problem.

AI helped me interpret the error, identify the relevant configuration or code, and try a correction. I then checked the result through the available tests, builds, or manual application verification.

## 5. Verification and Final Responsibility

I remain responsible for the project's requirements, business decisions, final design choices, and acceptance of the implementation.

I performed database provisioning and credentialed operations in my own environment. I also reviewed the application through builds, automated tests, deployment checks, and manual browser verification.

AI assistance was used as a development and learning aid to explain concepts, review my attempts, correct mistakes, suggest improvements, and help complete some technical implementation tasks.

I reviewed the resulting changes and take responsibility for understanding the final application, including its services, models, repositories, tests, database configuration, security rules, and deployment process.

My objective is to be able to explain and defend the implementation during the project presentation and viva.