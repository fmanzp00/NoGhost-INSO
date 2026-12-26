-- RF-41: consentimiento de privacidad (RGPD) de cada cliente.
-- Se guarda cuándo y por dónde aceptó las condiciones, como prueba para el RGPD.
-- Sin una fila aquí, el cliente tiene que aceptarlas al entrar por primera vez.
-- Se ejecuta después de 10-usuarios.sql, solo con el volumen vacío. En una BD ya creada:
--   docker compose down -v && docker compose up -d db

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS consentimiento_rgpd (
    id                 INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    usuario_id         INT UNSIGNED  NOT NULL,
    fecha_hora         DATETIME      NOT NULL,
    canal              ENUM('TELEGRAM', 'ESCRITORIO', 'PRESENCIAL', 'TELEFONICA') NOT NULL,
    -- TRUE si también aceptó las condiciones de cargo en la tarjeta (módulo de pago activo)
    condiciones_cargo  BOOLEAN       NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_consentimiento_rgpd PRIMARY KEY (id),
    CONSTRAINT fk_consentimiento_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
