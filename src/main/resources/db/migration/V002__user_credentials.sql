CREATE TABLE user_credentials (
    user_id VARCHAR(255) PRIMARY KEY,
    salt VARBINARY(16) NOT NULL,
    password_hash VARBINARY(32) NOT NULL,
    iterations INT NOT NULL CHECK (iterations > 0),
    CHECK (OCTET_LENGTH(salt) = 16),
    CHECK (OCTET_LENGTH(password_hash) = 32),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;
