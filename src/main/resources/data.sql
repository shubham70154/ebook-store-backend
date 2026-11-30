-- Insert default roles
INSERT INTO roles (name)
SELECT 'CUSTOMER'
    WHERE NOT EXISTS (
    SELECT 1 FROM roles WHERE name = 'CUSTOMER'
);

INSERT INTO roles (name)
SELECT 'ADMIN'
    WHERE NOT EXISTS (
    SELECT 1 FROM roles WHERE name = 'ADMIN'
);

-- Insert sample books
INSERT INTO books (
    title, author, description, price, total_quantity, available_quantity, category, cover_image_url, active, created_at, updated_at
)
SELECT
    'Java Fundamentals',
    'Joshua Bloch',
    'Best practices for Java programming.',
    650.00,
    10,
    10,
    'Programming',
    NULL,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
    WHERE NOT EXISTS (
    SELECT 1 FROM books
    WHERE title = 'Java Fundamentals'
      AND author = 'Joshua Bloch'
);

INSERT INTO books (
    title, author, description, price, total_quantity, available_quantity, category, cover_image_url, active, created_at, updated_at
)
SELECT
    'Spring Boot in Action',
    'Robert C. Martin',
    'A handbook of agile software craftsmanship.',
    550.00,
    15,
    15,
    'Programming',
    NULL,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
    WHERE NOT EXISTS (
    SELECT 1 FROM books
    WHERE title = 'Spring Boot in Action'
      AND author = 'Robert C. Martin'
);

INSERT INTO books (
    title, author, description, price, total_quantity, available_quantity, category, cover_image_url, active, created_at, updated_at
)
SELECT
    'Spring in Action',
    'Craig Walls',
    'Learn Spring framework and Spring Boot.',
    720.00,
    20,
    20,
    'Programming',
    NULL,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
    WHERE NOT EXISTS (
    SELECT 1 FROM books
    WHERE title = 'Spring in Action'
      AND author = 'Craig Walls'
);

INSERT INTO books (
    title, author, description, price, total_quantity, available_quantity, category, cover_image_url, active, created_at, updated_at
)
SELECT
    'React Js for Beginners',
    'Craig Walls',
    'Learn React Js framework and Spring Boot.',
    720.00,
    5,
    5,
    'Programming',
    NULL,
    TRUE,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
    WHERE NOT EXISTS (
    SELECT 1 FROM books
    WHERE title = 'React Js for Beginners'
      AND author = 'Craig Walls'
);