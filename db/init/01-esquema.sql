-- Esquema de la base de datos de NoGhost.
-- Fase 0: solo la tabla servicio. El resto de tablas se añadirán aquí.
-- Se ejecuta automáticamente la primera vez que arranca el contenedor db (volumen vacío).

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS servicio (
    id            INT UNSIGNED      NOT NULL AUTO_INCREMENT,
    nombre        VARCHAR(100)      NOT NULL,
    duracion_min  SMALLINT UNSIGNED NOT NULL,
    precio        DECIMAL(10,2)     NOT NULL,
    activo        BOOLEAN           NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_servicio PRIMARY KEY (id),
    CONSTRAINT uk_servicio_nombre UNIQUE (nombre),
    CONSTRAINT ck_servicio_duracion CHECK (duracion_min > 0),
    CONSTRAINT ck_servicio_precio CHECK (precio >= 0)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
