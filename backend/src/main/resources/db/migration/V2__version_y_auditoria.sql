-- Fase 2: bloqueo optimista (version) y auditoría de quién crea y modifica.
-- creado_por y actualizado_por quedan en NULL en los registros que crea el sistema
-- (administrador inicial) o que existían antes de esta migración.

ALTER TABLE empresa
  ADD COLUMN version         BIGINT NOT NULL DEFAULT 0 AFTER id,
  ADD COLUMN creado_por      BIGINT NULL AFTER creado_en,
  ADD COLUMN actualizado_por BIGINT NULL AFTER actualizado_en;

ALTER TABLE usuario
  ADD COLUMN version         BIGINT NOT NULL DEFAULT 0 AFTER id,
  ADD COLUMN creado_por      BIGINT NULL AFTER creado_en,
  ADD COLUMN actualizado_por BIGINT NULL AFTER actualizado_en;

ALTER TABLE usuario_empresa
  ADD COLUMN version         BIGINT NOT NULL DEFAULT 0 AFTER id,
  ADD COLUMN creado_por      BIGINT NULL AFTER creado_en,
  ADD COLUMN actualizado_por BIGINT NULL AFTER actualizado_en;
