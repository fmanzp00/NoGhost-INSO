-- RF-17 / CU-17: registro de auditoría de las operaciones sensibles.
-- Es de solo añadido: los dos disparadores de abajo rechazan cualquier UPDATE o DELETE.
-- usuario_id no tiene clave foránea a propósito: el registro tiene que sobrevivir aunque el
-- usuario se borre, y nada debe poder cambiarlo en cascada. Es NULL si no se sabe quién fue
-- (por ejemplo, un intento de acceso con un correo que no existe).
-- Se ejecuta después de 11-privacidad.sql, solo con el volumen vacío. En una BD ya creada:
--   docker compose down -v && docker compose up -d db

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS registro_auditoria (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    fecha_hora        DATETIME(3)     NOT NULL,
    usuario_id        INT UNSIGNED    NULL,
    tipo_accion       VARCHAR(40)     NOT NULL,
    entidad_afectada  VARCHAR(80)     NOT NULL,
    valor_anterior    VARCHAR(500)    NULL,
    valor_nuevo       VARCHAR(500)    NULL,
    justificacion     VARCHAR(500)    NULL,
    -- CORRECTO o RECHAZADO
    resultado         VARCHAR(20)     NOT NULL,
    CONSTRAINT pk_registro_auditoria PRIMARY KEY (id),
    INDEX idx_auditoria_fecha (fecha_hora),
    INDEX idx_auditoria_usuario (usuario_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TRIGGER IF NOT EXISTS registro_auditoria_sin_cambios
    BEFORE UPDATE ON registro_auditoria FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El registro de auditoria es de solo lectura';

CREATE TRIGGER IF NOT EXISTS registro_auditoria_sin_borrados
    BEFORE DELETE ON registro_auditoria FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'El registro de auditoria no se puede borrar';
