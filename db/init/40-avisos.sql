-- RF-22 / CU-22: avisos al cliente y cola de salida hacia el bot.
-- Cada aviso se guarda siempre en notificacion, que es su panel de avisos en la app (patrón
-- Decorator: NotificadorPanel), y además sale por Telegram si el cliente tiene el chat
-- vinculado (DecoradorTelegram), a través de la cola mensaje_saliente.
-- mostrada_en_panel: el cliente ya lo ha visto en el panel. enviada_por_telegram: también se
-- mandó a su chat. Si se borra el cliente, se borran sus avisos.
-- Se ejecuta después de 30-antighosting.sql, solo con el volumen vacío. En una BD ya creada,
-- cárgalo a mano sobre la BD existente (CREATE TABLE IF NOT EXISTS: se puede repetir).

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

-- Cola de salida (patrón outbox): la app no habla con Telegram. Guarda aquí cada mensaje y el
-- bot, que es quien tiene el token, lo envía y lo marca como enviado (TareaEnvioPendientes).
-- tipo: TELEGRAM o CORREO. destino: el chat de Telegram o la dirección de correo.
CREATE TABLE IF NOT EXISTS mensaje_saliente (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    tipo        VARCHAR(20)     NOT NULL,
    destino     VARCHAR(150)    NOT NULL,
    asunto      VARCHAR(200)    NULL,
    cuerpo      VARCHAR(2000)   NOT NULL,
    creado_en   DATETIME        NOT NULL,
    enviado     BOOLEAN         NOT NULL DEFAULT FALSE,
    enviado_en  DATETIME        NULL,
    CONSTRAINT pk_mensaje_saliente PRIMARY KEY (id),
    INDEX idx_mensaje_pendiente (enviado, creado_en)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
