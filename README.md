# ClinicQueue Management System

An open-source Java web application for managing
clinic appointments, patient tokens and consultation queues.

## Features

- Admin and receptionist authentication
- Doctor and appointment management
- Patient token generation
- Live consultation queue
- Daily appointment reports
- Duplicate booking prevention
- Role-based access control
- CSRF protection and password hashing

## Technology Stack

- Java JDK 27
- Jakarta Servlet 6.1 and JSP
- Apache Tomcat 11
- Microsoft SQL Server 2025 Express
- Maven
- HTML, CSS and JavaScript

## Installation

1. Install Java 27, Maven, Tomcat 11 and SQL Server.
2. Configure JAVA_HOME, CATALINA_HOME and Maven PATH.
3. Execute database.sql using SQL Server Management Studio.
4. Create a dedicated database user with limited permissions.
5. Configure the following environment variables:

   CLINIC_DB_USER
   CLINIC_DB_PASSWORD
   CLINIC_ADMIN_PASSWORD
   CLINIC_RECEPTION_PASSWORD

6. Build the application using:

   mvn clean package

7. Deploy target/clinic-queue.war to Tomcat webapps.
8. Start Tomcat and open:

   http://localhost:8080/clinic-queue/app

Windows launch scripts may require local path adjustments.

## Security and Privacy

The project uses PBKDF2 password hashing,
prepared statements and session-based authentication.

This project is intended for educational and local
demonstration purposes. Use fictional patient data only.
Production deployment requires further security review.

## Contributing

Bug reports, improvements and pull requests are welcome.

## License

MIT License (see LICENSE).

## Maintainer

Mohammad Hashir