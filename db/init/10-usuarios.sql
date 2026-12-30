-- RF-01, RF-44 y RF-11: usuarios y control de acceso basado en roles (RBAC).
-- Cada usuario tiene un rol y cada rol tiene permisos; nunca se dan permisos a una persona.
-- Se ejecuta después de 01-esquema.sql, solo con el volumen vacío. En una BD ya creada:
--   docker compose down -v && docker compose up -d db

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS rol (
    codigo  VARCHAR(20)  NOT NULL,
    nombre  VARCHAR(50)  NOT NULL,
    CONSTRAINT pk_rol PRIMARY KEY (codigo)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS permiso (
    codigo       VARCHAR(40)  NOT NULL,
    descripcion  VARCHAR(150) NOT NULL,
    CONSTRAINT pk_permiso PRIMARY KEY (codigo)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS rol_permiso (
    rol      VARCHAR(20) NOT NULL,
    permiso  VARCHAR(40) NOT NULL,
    CONSTRAINT pk_rol_permiso PRIMARY KEY (rol, permiso),
    CONSTRAINT fk_rol_permiso_rol FOREIGN KEY (rol) REFERENCES rol (codigo),
    CONSTRAINT fk_rol_permiso_permiso FOREIGN KEY (permiso) REFERENCES permiso (codigo)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Una sola tabla para Cliente, Empleado y Administrador: la columna rol dice qué es cada uno.
-- hash_clave guarda el hash bcrypt (60 caracteres), nunca la contraseña. Es NULL en un cliente
-- dado de alta sin contraseña (por ejemplo, desde Telegram o en el local).
CREATE TABLE IF NOT EXISTS usuario (
    id                 INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    rol                VARCHAR(20)   NOT NULL,
    nombre             VARCHAR(80)   NOT NULL,
    apellidos          VARCHAR(120)  NOT NULL DEFAULT '',
    telefono           VARCHAR(20)   NOT NULL,
    correo             VARCHAR(150)  NULL,
    correo_verificado  BOOLEAN       NOT NULL DEFAULT FALSE,
    hash_clave         CHAR(60)      NULL,
    estado             ENUM('ACTIVA', 'INACTIVA', 'BAJA') NOT NULL DEFAULT 'ACTIVA',
    fecha_alta         DATE          NOT NULL DEFAULT (CURRENT_DATE),
    -- Solo para clientes
    canal_alta         ENUM('TELEGRAM', 'ESCRITORIO', 'PRESENCIAL', 'TELEFONICA') NULL,
    avisos_huecos      BOOLEAN       NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_usuario PRIMARY KEY (id),
    CONSTRAINT uk_usuario_telefono UNIQUE (telefono),
    CONSTRAINT uk_usuario_correo UNIQUE (correo),
    CONSTRAINT fk_usuario_rol FOREIGN KEY (rol) REFERENCES rol (codigo)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Datos de referencia: roles, permisos y qué permisos tiene cada rol.
INSERT INTO rol (codigo, nombre) VALUES
    ('ADMINISTRADOR', 'Administrador'),
    ('EMPLEADO',      'Empleado'),
    ('CLIENTE',       'Cliente');

INSERT INTO permiso (codigo, descripcion) VALUES
    ('CATALOGO_VER',          'Ver el catálogo de servicios'),
    ('RESERVA_PROPIA',        'Reservar, ver y cancelar las citas propias'),
    ('AGENDA_VER',            'Ver la agenda del local'),
    ('CITA_GESTIONAR',        'Marcar asistencia o inasistencia, cancelar y modificar citas'),
    ('RESERVA_PRESENCIAL',    'Reservar una cita para un cliente en el local'),
    ('COBRO_REGISTRAR',       'Registrar cobros y deudas en caja'),
    ('CLIENTE_VER',           'Ver la ficha y el historial de los clientes'),
    ('CATALOGO_EDITAR',       'Crear, modificar y dar de baja servicios'),
    ('USUARIO_GESTIONAR',     'Crear, modificar y dar de baja usuarios'),
    ('AUDITORIA_VER',         'Consultar el registro de auditoría'),
    ('CONFIGURACION_EDITAR',  'Cambiar horarios, penalizaciones y parámetros del sistema'),
    ('DEUDA_PERDONAR',        'Perdonar deudas y penalizaciones'),
    ('INFORME_VER',           'Generar informes'),
    ('PROMOCION_GESTIONAR',   'Crear y desactivar promociones');

INSERT INTO rol_permiso (rol, permiso) VALUES
    ('CLIENTE',       'CATALOGO_VER'),
    ('CLIENTE',       'RESERVA_PROPIA'),
    ('EMPLEADO',      'CATALOGO_VER'),
    ('EMPLEADO',      'AGENDA_VER'),
    ('EMPLEADO',      'CITA_GESTIONAR'),
    ('EMPLEADO',      'RESERVA_PRESENCIAL'),
    ('EMPLEADO',      'COBRO_REGISTRAR'),
    ('EMPLEADO',      'CLIENTE_VER'),
    ('ADMINISTRADOR', 'CATALOGO_VER'),
    ('ADMINISTRADOR', 'AGENDA_VER'),
    ('ADMINISTRADOR', 'CITA_GESTIONAR'),
    ('ADMINISTRADOR', 'RESERVA_PRESENCIAL'),
    ('ADMINISTRADOR', 'COBRO_REGISTRAR'),
    ('ADMINISTRADOR', 'CLIENTE_VER'),
    ('ADMINISTRADOR', 'CATALOGO_EDITAR'),
    ('ADMINISTRADOR', 'USUARIO_GESTIONAR'),
    ('ADMINISTRADOR', 'AUDITORIA_VER'),
    ('ADMINISTRADOR', 'CONFIGURACION_EDITAR'),
    ('ADMINISTRADOR', 'DEUDA_PERDONAR'),
    ('ADMINISTRADOR', 'INFORME_VER'),
    ('ADMINISTRADOR', 'PROMOCION_GESTIONAR');
