# LibraryPro - Digital Library Management System

A JavaFX desktop application for managing library books, members,
borrowing, returns, overdue loans and fines.

Originally developed as an object-oriented programming coursework
project and subsequently extended to improve reliability,
maintainability and database consistency.

## Features

- Library dashboard and borrowing statistics
- Book management and inventory tracking
- Member registration and management
- Book searching and member borrowing history
- Book issuing and returning
- Automatic due-date and overdue-fine calculation
- Fine payment recording
- Overdue, inventory and membership reports
- Input validation and database error handling

## Technology Stack

- Java 21
- JavaFX
- MySQL
- JDBC
- Maven
- JUnit 5
- H2 for automated database tests

## Architecture

The application separates its responsibilities into packages:

| Package | Responsibility |
| --- | --- |
| controller | JavaFX interface and event handling |
| dao | Database queries and persistence |
| db | Database connections and exceptions |
| model | Domain objects and loan policies |
| util | Input validation and interface utilities |

## Loan Policies

| Member type | Loan period | Daily overdue fine |
| --- | --- | --- |
| Student | 14 days | GBP 5 |
| Faculty | 30 days | GBP 3 |
| Public | 7 days | GBP 10 |

## Requirements

- JDK 21
- Apache Maven
- MySQL Server

## Database Setup

Create a dedicated development database in MySQL:

```sql
CREATE DATABASE librarypro_dev;
USE librarypro_dev;
```

Execute `database/schema.sql` in the selected database.

The schema creates the books, members, transactions and fines tables.

Configure a dedicated MySQL account with the access required by
the application.

Set the database configuration in PowerShell:

```powershell
$env:LIBRARY_DB_URL = "jdbc:mysql://localhost:3306/librarypro_dev"
$env:LIBRARY_DB_USER = "library_user"

$securePassword = Read-Host "MySQL password" -AsSecureString

$env:LIBRARY_DB_PASSWORD = (
    New-Object System.Management.Automation.PSCredential(
        $env:LIBRARY_DB_USER, $securePassword
    )
).GetNetworkCredential().Password
```

Replace the example username with your configured MySQL account.

Database credentials must not be committed to source control.

## Running the Application

```powershell
mvn javafx:run
```

The login screen provides a demonstration account intended for
local educational use.

## Running Tests

```powershell
mvn clean test
```

The automated test suite covers:

- Loan periods and fine calculations
- Book and member input validation
- Database connection lifecycle
- Database queries and operation failures
- Atomic borrowing and returning
- Transaction rollback
- Duplicate return prevention
- Inventory consistency

Automated database tests use H2. Core application workflows
have also been manually verified against MySQL.

## Reliability Improvements

Borrowing and returning operations use database transactions to
maintain consistency between borrowing records, inventory and fines.

Failed transactional operations are rolled back. Input validation
and explicit database error handling reduce invalid data and
misleading application results.

## Known Limitations

- Authentication is intended for demonstration, not production use.
- Automated database testing does not replace MySQL-specific testing.
- Newer JDK versions may produce JavaFX compatibility warnings.

## Author

Pujan Rasaili

BSc (Hons) Software Engineering
University of Bedfordshire
