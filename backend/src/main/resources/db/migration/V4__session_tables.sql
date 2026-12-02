-- V4: Spring Session JDBC tables.
--
-- These are created by Flyway rather than by Spring Session's own initialiser so that the schema
-- is versioned with everything else. Column names and types match
-- org.springframework.session.jdbc.JdbcIndexedSessionRepository exactly; the PRINCIPAL_NAME index
-- is what makes "delete every session for this user" fast during a role change.

CREATE TABLE spring_session (
    primary_id            CHAR(36) NOT NULL,
    session_id            CHAR(36) NOT NULL,
    creation_time         BIGINT NOT NULL,
    last_access_time      BIGINT NOT NULL,
    max_inactive_interval INT NOT NULL,
    expiry_time           BIGINT NOT NULL,
    principal_name        VARCHAR(100),
    CONSTRAINT pk_spring_session PRIMARY KEY (primary_id)
);

CREATE UNIQUE INDEX uq_spring_session_id ON spring_session (session_id);
CREATE INDEX ix_spring_session_principal_name ON spring_session (principal_name);
CREATE INDEX ix_spring_session_expiry_time ON spring_session (expiry_time);

CREATE TABLE spring_session_attributes (
    session_primary_id CHAR(36) NOT NULL,
    attribute_name     VARCHAR(200) NOT NULL,
    attribute_bytes    BYTEA NOT NULL,
    CONSTRAINT pk_spring_session_attributes
        PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT fk_spring_session_attributes
        FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
);
