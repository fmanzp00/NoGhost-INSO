-- RF-43, RF-16 y RF-29: puestos de trabajo (aforo), turnos, pausas, ausencias y citas.
-- Se ejecuta automáticamente tras 01-esquema.sql y 10-usuarios.sql con el volumen vacío.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS puesto_trabajo (
    id             INT UNSIGNED NOT NULL AUTO_INCREMENT,
    identificador  VARCHAR(30)  NOT NULL,
    tipo           VARCHAR(60)  NOT NULL,
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_puesto_trabajo PRIMARY KEY (id),
    CONSTRAINT uk_puesto_identificador UNIQUE (identificador)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- dia_semana sigue ISO-8601 (java.time.DayOfWeek): 1 = lunes ... 7 = domingo.
CREATE TABLE IF NOT EXISTS turno (
    id           INT UNSIGNED     NOT NULL AUTO_INCREMENT,
    id_empleado  INT UNSIGNED     NOT NULL,
    dia_semana   TINYINT UNSIGNED NOT NULL,
    hora_inicio  TIME             NOT NULL,
    hora_fin     TIME             NOT NULL,
    CONSTRAINT pk_turno PRIMARY KEY (id),
    CONSTRAINT fk_turno_empleado FOREIGN KEY (id_empleado) REFERENCES usuario (id),
    CONSTRAINT ck_turno_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_turno_horas CHECK (hora_fin > hora_inicio)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS pausa (
    id           INT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_turno     INT UNSIGNED NOT NULL,
    hora_inicio  TIME         NOT NULL,
    hora_fin     TIME         NOT NULL,
    CONSTRAINT pk_pausa PRIMARY KEY (id),
    CONSTRAINT fk_pausa_turno FOREIGN KEY (id_turno) REFERENCES turno (id) ON DELETE CASCADE,
    CONSTRAINT ck_pausa_horas CHECK (hora_fin > hora_inicio)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ausencia (
    id            INT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_empleado   INT UNSIGNED NOT NULL,
    fecha_inicio  DATE         NOT NULL,
    fecha_fin     DATE         NOT NULL,
    motivo        VARCHAR(200) NOT NULL,
    CONSTRAINT pk_ausencia PRIMARY KEY (id),
    CONSTRAINT fk_ausencia_empleado FOREIGN KEY (id_empleado) REFERENCES usuario (id),
    CONSTRAINT ck_ausencia_fechas CHECK (fecha_fin >= fecha_inicio)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- profesional_activo vale id_profesional mientras la cita ocupa hueco y NULL cuando está cancelada.
-- En SQL un índice UNIQUE permite varios NULL, de modo que cancelar una cita libera el hueco para
-- futuras reservas, mientras que dos citas activas del mismo profesional e inicio quedan impedidas.
CREATE TABLE IF NOT EXISTS cita (
    id                  INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    codigo              VARCHAR(20)   NOT NULL,
    id_cliente          INT UNSIGNED  NOT NULL,
    id_servicio         INT UNSIGNED  NOT NULL,
    id_profesional      INT UNSIGNED  NOT NULL,
    id_registrada_por   INT UNSIGNED  NULL,
    inicio              DATETIME      NOT NULL,
    fin                 DATETIME      NOT NULL,
    estado              ENUM('Pendiente', 'Completada', 'Cancelada', 'No asistido', 'Cancelada sin cargo')
                                      NOT NULL DEFAULT 'Pendiente',
    canal               ENUM('TELEGRAM', 'ESCRITORIO', 'PRESENCIAL', 'TELEFONICA') NOT NULL,
    precio_aplicado     DECIMAL(10,2) NOT NULL,
    codigo_promocion    VARCHAR(40)   NULL,
    fecha_creacion      DATETIME      NOT NULL,
    avisada_24h         BOOLEAN       NOT NULL DEFAULT FALSE,
    avisada_1h          BOOLEAN       NOT NULL DEFAULT FALSE,
    ultima_modificacion TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    profesional_activo  INT UNSIGNED  AS (
        IF(estado IN ('Cancelada', 'Cancelada sin cargo'), NULL, id_profesional)
    ) STORED,
    CONSTRAINT pk_cita PRIMARY KEY (id),
    CONSTRAINT uk_cita_codigo UNIQUE (codigo),
    CONSTRAINT uk_cita_profesional_inicio_activo UNIQUE (profesional_activo, inicio),
    CONSTRAINT fk_cita_cliente FOREIGN KEY (id_cliente) REFERENCES usuario (id),
    CONSTRAINT fk_cita_servicio FOREIGN KEY (id_servicio) REFERENCES servicio (id),
    CONSTRAINT fk_cita_profesional FOREIGN KEY (id_profesional) REFERENCES usuario (id),
    CONSTRAINT fk_cita_registrada_por FOREIGN KEY (id_registrada_por) REFERENCES usuario (id),
    CONSTRAINT ck_cita_intervalo CHECK (fin > inicio),
    CONSTRAINT ck_cita_precio CHECK (precio_aplicado >= 0),
    INDEX idx_cita_rango (inicio, fin),
    INDEX idx_cita_cliente (id_cliente, inicio)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
