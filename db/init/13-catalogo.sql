-- RF-08 (catálogo de servicios): descripción breve de cada servicio.
-- Se ejecuta después de 01-esquema.sql. En una base de datos ya creada hay que lanzarlo a mano.

SET NAMES utf8mb4;

ALTER TABLE servicio ADD COLUMN IF NOT EXISTS descripcion VARCHAR(255) NOT NULL DEFAULT '' AFTER nombre;
