CREATE TABLE auth_users (
    id UUID PRIMARY KEY,
    email VARCHAR(320) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    first_name VARCHAR(50) NOT NULL,
    telephone VARCHAR(16),
    CONSTRAINT uk_auth_users_email UNIQUE (email)
);

CREATE TABLE auth_user_roles (
    user_id UUID NOT NULL,
    role VARCHAR(20) NOT NULL,
    CONSTRAINT pk_auth_user_roles PRIMARY KEY (user_id, role),
    CONSTRAINT fk_auth_user_roles_user FOREIGN KEY (user_id)
        REFERENCES auth_users (id) ON DELETE CASCADE
);
