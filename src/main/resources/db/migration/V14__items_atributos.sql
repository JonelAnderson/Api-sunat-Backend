-- V14: propiedades del ítem (catálogo 55) en factura, boleta y notas.
-- Alimenta cac:AdditionalItemProperty. Primer uso: transporte terrestre de pasajeros (códigos 3050-3060, RS 114-2019/SUNAT,
-- Anexo 8): número de asiento, datos del pasajero, origen, destino, fecha y hora de inicio del viaje.
-- Solo agrega columnas nulas: los documentos existentes y los clientes que no envían "atributos" no cambian.
ALTER TABLE invoice_items     ADD COLUMN IF NOT EXISTS atributos jsonb;
ALTER TABLE boleta_items      ADD COLUMN IF NOT EXISTS atributos jsonb;
ALTER TABLE credit_note_items ADD COLUMN IF NOT EXISTS atributos jsonb;
ALTER TABLE debit_note_items  ADD COLUMN IF NOT EXISTS atributos jsonb;
