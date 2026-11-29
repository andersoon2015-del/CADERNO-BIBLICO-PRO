-- Aplicar antes de atualizar a API em um banco PostgreSQL já existente.
-- Executar uma única vez (é seguro repetir).
ALTER TABLE users
  ADD COLUMN IF NOT EXISTS token_version INTEGER NOT NULL DEFAULT 0;
