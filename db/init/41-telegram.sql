-- RF-18 / CU-18: vinculación 1:1 entre una cuenta de cliente y un chat de Telegram.
-- Se mantiene en tabla propia para no alterar 10-usuarios.sql.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS vinculacion_telegram (
    id_cliente    INT UNSIGNED NOT NULL,
    chat_id       VARCHAR(64)  NOT NULL,
    vinculado_en  DATETIME     NOT NULL,
    CONSTRAINT pk_vinculacion_telegram PRIMARY KEY (id_cliente),
    CONSTRAINT uk_vinculacion_telegram_chat UNIQUE (chat_id),
    CONSTRAINT fk_vinculacion_telegram_cliente FOREIGN KEY (id_cliente) REFERENCES usuario (id)
        ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
