CREATE TABLE users (
    id VARCHAR(255) PRIMARY KEY,
    name text NOT NULL,
    email VARCHAR(320) NOT NULL UNIQUE,
    role VARCHAR(16) NOT NULL CHECK (role IN ('user', 'admin')),
    active boolean NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE recipes (
    id VARCHAR(255) PRIMARY KEY,
    author_id VARCHAR(255) NOT NULL,
    FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE RESTRICT,
    title text NOT NULL,
    description text,
    category VARCHAR(255) NOT NULL,
    image_url text,
    status VARCHAR(16) NOT NULL CHECK (status IN ('pending', 'approved', 'rejected')),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE recipe_ingredients (
    recipe_id VARCHAR(255) NOT NULL,
    FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE CASCADE,
    position integer NOT NULL CHECK (position >= 0),
    content text NOT NULL,
    PRIMARY KEY (recipe_id, position)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE recipe_instructions (
    recipe_id VARCHAR(255) NOT NULL,
    FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE CASCADE,
    position integer NOT NULL CHECK (position >= 0),
    content text NOT NULL,
    PRIMARY KEY (recipe_id, position)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE comments (
    id VARCHAR(255) PRIMARY KEY,
    recipe_id VARCHAR(255) NOT NULL,
    FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE CASCADE,
    user_id VARCHAR(255) NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    content text NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE ratings (
    id VARCHAR(511) PRIMARY KEY,
    recipe_id VARCHAR(255) NOT NULL,
    FOREIGN KEY (recipe_id) REFERENCES recipes (id) ON DELETE CASCADE,
    user_id VARCHAR(255) NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
    score smallint NOT NULL CHECK (score BETWEEN 1 AND 5),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT ratings_recipe_user_unique UNIQUE (recipe_id, user_id)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

-- Actor identifiers outlive user records and can refer to system actors.
CREATE TABLE activity_logs (
    id VARCHAR(255) PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL,
    action VARCHAR(64) NOT NULL,
    details text,
    occurred_at DATETIME(6) NOT NULL
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE settings (
    id VARCHAR(255) PRIMARY KEY,
    setting_key VARCHAR(255) NOT NULL UNIQUE,
    value text NOT NULL,
    description text,
    updated_at DATETIME(6) NOT NULL,
    updated_by VARCHAR(255)
) ENGINE=InnoDB DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE INDEX recipes_author_idx ON recipes (author_id, id);
CREATE INDEX recipes_status_idx ON recipes (status, id);
CREATE INDEX recipes_category_idx ON recipes (category, id);
CREATE INDEX comments_recipe_idx ON comments (recipe_id, id);
CREATE INDEX comments_user_idx ON comments (user_id, id);
CREATE INDEX ratings_user_idx ON ratings (user_id);
CREATE INDEX activity_logs_recent_idx ON activity_logs (occurred_at DESC, id);
CREATE INDEX activity_logs_user_idx ON activity_logs (user_id, occurred_at DESC, id);
CREATE INDEX activity_logs_action_idx ON activity_logs (action, occurred_at DESC, id);
