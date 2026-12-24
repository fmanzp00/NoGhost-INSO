-- Datos de prueba para desarrollo. NO usar en producción.
-- El último servicio está inactivo: la app solo debe mostrar los tres primeros.

SET NAMES utf8mb4;

INSERT INTO servicio (nombre, duracion_min, precio, activo) VALUES
    ('Corte de pelo',        30, 15.00, TRUE),
    ('Tinte completo',       90, 45.00, TRUE),
    ('Manicura',             45, 20.00, TRUE),
    ('Depilación de cejas',  15,  8.50, FALSE);
