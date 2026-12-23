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