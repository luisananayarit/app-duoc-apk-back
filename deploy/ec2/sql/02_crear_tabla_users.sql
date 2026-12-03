-- Master Martini · identidad-service
-- Ejecutar dentro de la base master_martini_identidad (USE master_martini_identidad;).
-- Debe coincidir con model/User.java: Hibernate valida el esquema al arrancar (ddl-auto=validate).
CREATE TABLE users (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    email        VARCHAR(255) NOT NULL,
    password     VARCHAR(255) NOT NULL,
    role         VARCHAR(255) NOT NULL,
    nombre       VARCHAR(255) NOT NULL,
    telefono     VARCHAR(30)  NULL,
    tipo_negocio VARCHAR(50)  NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMINISTRADOR', 'CLIENTE')),
    CONSTRAINT ck_users_tipo_negocio CHECK (tipo_negocio IS NULL OR tipo_negocio IN
        ('Pastelería', 'Panadería', 'Chocolatería', 'Heladería', 'Restaurante', 'Casino', 'Otro'))
);
