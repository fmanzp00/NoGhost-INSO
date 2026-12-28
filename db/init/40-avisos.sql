-- RF-22 / CU-22: avisos al cliente. Cada aviso se guarda siempre aquí, que es su panel de
-- avisos en la app (patrón Decorator: NotificadorPanel), y además sale por Telegram si el
-- cliente tiene el chat vinculado (DecoradorTelegram).
-- mostrada_en_panel: el cliente ya lo ha visto en el panel. enviada_por_telegram: también se
-- mandó a su chat. Si se borra el cliente, se borran sus avisos.
-- Se ejecuta después de 30-antighosting.sql, solo con el volumen vacío. En una BD ya creada,
-- cárgalo a mano sobre la BD existente.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS notificacion (
    id                    BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    cliente_id            INT UNSIGNED    NOT NULL,
    -- Qué clase de aviso es: CAMBIO_CITA, PENALIZACION, PERSONALIZADO...
    tipo                  VARCHAR(30)     NOT NULL,
    texto                 VARCHAR(1000)   NOT NULL,
    fecha_hora            DATETIME        NOT NULL,
    mostrada_en_panel     BOOLEAN         NOT NULL DEFAULT FALSE,
    enviada_por_telegram  BOOLEAN         NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_notificacion PRIMARY KEY (id),
    CONSTRAINT fk_notificacion_cliente FOREIGN KEY (cliente_id) REFERENCES usuario (id)
        ON DELETE CASCADE,
    INDEX idx_notificacion_cliente (cliente_id, fecha_hora)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
