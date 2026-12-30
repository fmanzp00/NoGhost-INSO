-- RF-04 y RF-02: penalizaciones económicas del motor Anti-Ghosting.
-- Se ejecuta tras 20-reservas.sql en el arranque inicial de MariaDB.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS penalizacion (
    id              INT UNSIGNED     NOT NULL AUTO_INCREMENT,
    id_cita         INT UNSIGNED     NOT NULL,
    id_cliente      INT UNSIGNED     NOT NULL,
    tipo            ENUM('CANCELACION_TARDIA', 'INASISTENCIA') NOT NULL,
    porcentaje      DECIMAL(5,2)     NOT NULL,
    importe         DECIMAL(10,2)    NOT NULL,
    estado          ENUM('PENDIENTE', 'CARGADA', 'PAGADA', 'ANULADA') NOT NULL DEFAULT 'PENDIENTE',
    motivo          VARCHAR(255)     NULL,
    fecha_creacion  DATETIME         NOT NULL,
    CONSTRAINT pk_penalizacion PRIMARY KEY (id),
    CONSTRAINT uk_penalizacion_cita UNIQUE (id_cita),
    CONSTRAINT fk_penalizacion_cita FOREIGN KEY (id_cita) REFERENCES cita (id),
    CONSTRAINT fk_penalizacion_cliente FOREIGN KEY (id_cliente) REFERENCES usuario (id),
    CONSTRAINT ck_penalizacion_porcentaje CHECK (porcentaje > 0 AND porcentaje <= 100),
    CONSTRAINT ck_penalizacion_importe CHECK (importe > 0),
    INDEX idx_penalizacion_cliente_estado (id_cliente, estado)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
