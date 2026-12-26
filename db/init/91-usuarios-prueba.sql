-- Usuarios de prueba, uno por rol, para desarrollo y para la demo. NO usar en producción.
-- Sirven para que todos puedan probar sus pantallas sin esperar al registro (RF-06).
--
--   Rol            Correo                    Teléfono    Contraseña
--   Administrador  admin@noghost.local       600000001   Admin1234!
--   Empleado       empleado@noghost.local    600000002   Empleado1234!
--   Cliente        cliente@noghost.local     600000003   Cliente1234!
--
-- En la tabla solo se guarda el hash bcrypt de cada contraseña (coste 12).

SET NAMES utf8mb4;

INSERT INTO usuario (rol, nombre, apellidos, telefono, correo, correo_verificado, hash_clave,
                     estado, canal_alta) VALUES
    ('ADMINISTRADOR', 'Ana',    'Admin Prueba',    '600000001', 'admin@noghost.local',    TRUE,
     '$2a$12$0goZvbyOTdnj7TccpepZF.dIKxCZ3w/RPxgdEzb5RXQpNEKL0VV6a', 'ACTIVA', NULL),
    ('EMPLEADO',      'Eva',    'Empleada Prueba', '600000002', 'empleado@noghost.local', TRUE,
     '$2a$12$yECZqSF1SV5gQm18kIJEB.qcG.5O3p7oAm3wTXS.1RYD9F7Uccjxi', 'ACTIVA', NULL),
    ('CLIENTE',       'Carlos', 'Cliente Prueba',  '600000003', 'cliente@noghost.local',  TRUE,
     '$2a$12$u94XX93LC/j92UdMHrw6tuPJhaQxM3iw0B1xWyR6Hn9AO1zNQoNDq', 'ACTIVA', 'ESCRITORIO');
