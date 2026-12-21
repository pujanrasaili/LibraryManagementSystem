-- LibraryPro database schema
-- MySQL 8.0+
-- Execute inside a newly created, empty database.

CREATE TABLE books (
    book_id INT NOT NULL AUTO_INCREMENT,
    isbn VARCHAR(20),
    title VARCHAR(100),
    author VARCHAR(100),
    category VARCHAR(50),
    total_copies INT,
    available_copies INT,
    PRIMARY KEY (book_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE members (
    member_id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100),
    email VARCHAR(100),
    phone VARCHAR(20),
    member_type VARCHAR(20),
    join_date DATE,
    PRIMARY KEY (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE transactions (
    transaction_id INT NOT NULL AUTO_INCREMENT,
    book_id INT,
    member_id INT,
    borrow_date DATE,
    due_date DATE,
    return_date DATE,
    status VARCHAR(20),
    PRIMARY KEY (transaction_id),
    CONSTRAINT transactions_ibfk_1
        FOREIGN KEY (book_id) REFERENCES books (book_id),
    CONSTRAINT transactions_ibfk_2
        FOREIGN KEY (member_id) REFERENCES members (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE fines (
    fine_id INT NOT NULL AUTO_INCREMENT,
    transaction_id INT,
    amount DOUBLE,
    paid VARCHAR(5),
    PRIMARY KEY (fine_id),
    CONSTRAINT fines_ibfk_1
        FOREIGN KEY (transaction_id)
        REFERENCES transactions (transaction_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
