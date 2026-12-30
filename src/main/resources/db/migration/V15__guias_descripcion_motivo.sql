-- V15: descripción del motivo de traslado de la guía ("des_traslado" → cbc:HandlingInstructions).
-- SUNAT la exige con el motivo 13 (Otros). Solo agrega una columna nula: las guías existentes y los clientes que no la
-- envían no cambian.
ALTER TABLE dispatch_guides ADD COLUMN IF NOT EXISTS des_traslado varchar(100) NULL;
