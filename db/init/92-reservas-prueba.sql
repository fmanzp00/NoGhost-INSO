-- Datos semilla de puestos, turnos, pausas y citas de prueba para desarrollo y demo.
-- Se ejecuta después de 90-datos-prueba.sql (servicios 1..4) y 91-usuarios-prueba.sql
-- (1: Ana Admin, 2: Eva Empleada, 3: Carlos Cliente).

SET NAMES utf8mb4;

-- Aforo del establecimiento: 2 puestos activos.
INSERT INTO puesto_trabajo (identificador, tipo, activo) VALUES
    ('SILLON-1',  'Sillón de peluquería', TRUE),
    ('TOCADOR-1', 'Tocador de estética',  TRUE);

-- Turnos de lunes (1) a sábado (6) de 09:00 a 20:00 para Ana (id 1) y Eva (id 2).
INSERT INTO turno (id_empleado, dia_semana, hora_inicio, hora_fin) VALUES
    (1, 1, '09:00:00', '20:00:00'),
    (1, 2, '09:00:00', '20:00:00'),
    (1, 3, '09:00:00', '20:00:00'),
    (1, 4, '09:00:00', '20:00:00'),
    (1, 5, '09:00:00', '20:00:00'),
    (1, 6, '09:00:00', '14:00:00'),
    (2, 1, '09:00:00', '20:00:00'),
    (2, 2, '09:00:00', '20:00:00'),
    (2, 3, '09:00:00', '20:00:00'),
    (2, 4, '09:00:00', '20:00:00'),
    (2, 5, '09:00:00', '20:00:00'),
    (2, 6, '09:00:00', '14:00:00');

-- Pausa de comida de 14:00 a 16:00 en los turnos de jornada completa (lunes a viernes).
INSERT INTO pausa (id_turno, hora_inicio, hora_fin)
SELECT id, '14:00:00', '16:00:00'
FROM turno
WHERE dia_semana BETWEEN 1 AND 5;

-- Cita pendiente futura de prueba para Carlos (id 3) con Eva (id 2), evitando caer en domingo.
SET @dia_futura = IF(
    DAYOFWEEK(DATE_ADD(CURRENT_DATE, INTERVAL 2 DAY)) = 1,
    DATE_ADD(CURRENT_DATE, INTERVAL 3 DAY),
    DATE_ADD(CURRENT_DATE, INTERVAL 2 DAY)
);

INSERT INTO cita (
    codigo, id_cliente, id_servicio, id_profesional, inicio, fin,
    estado, canal, precio_aplicado, fecha_creacion
) VALUES (
    'NG-DEMO0001',
    3,
    1,
    2,
    TIMESTAMP(@dia_futura, '10:00:00'),
    TIMESTAMP(@dia_futura, '10:30:00'),
    'Pendiente',
    'ESCRITORIO',
    15.00,
    CURRENT_TIMESTAMP
);
