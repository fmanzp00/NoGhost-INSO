-- RF-20: lista negra de clientes (bloqueos temporales o indefinidos).
-- Se ejecuta tras 30-antighosting.sql en el arranque inicial de MariaDB.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS bloqueo_cliente (
    id                   INT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_cliente           INT UNSIGNED NOT NULL,
    motivo               VARCHAR(255) NOT NULL,
    fecha_inicio         DATETIME     NOT NULL,
    fecha_fin            DATETIME     NULL,
    activo               BOOLEAN      NOT NULL DEFAULT TRUE,
    fecha_levantamiento  DATETIME     NULL,
    CONSTRAINT pk_bloqueo_cliente PRIMARY KEY (id),
    CONSTRAINT fk_bloqueo_cliente_usuario FOREIGN KEY (id_cliente) REFERENCES usuario (id),
    CONSTRAINT ck_bloqueo_fechas CHECK (fecha_fin IS NULL OR fecha_fin > fecha_inicio),
    INDEX idx_bloqueo_cliente_activo (id_cliente, activo, fecha_fin),
    INDEX idx_bloqueo_vencidos (activo, fecha_fin)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
