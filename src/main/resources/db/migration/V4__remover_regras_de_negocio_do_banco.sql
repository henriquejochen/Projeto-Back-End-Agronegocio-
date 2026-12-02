-- Remove constraints CHECK e predicado de negócio do banco para manter regras exclusivamente na aplicação.
ALTER TABLE talhoes
    DROP CONSTRAINT IF EXISTS talhoes_area_hectares_check;

ALTER TABLE culturas
    DROP CONSTRAINT IF EXISTS culturas_ciclo_dias_check;

ALTER TABLE plantios
    DROP CONSTRAINT IF EXISTS plantios_area_hectares_check,
    DROP CONSTRAINT IF EXISTS plantios_check,
    DROP CONSTRAINT IF EXISTS plantios_check1;

DROP INDEX IF EXISTS idx_plantios_ativos_talhao;
CREATE INDEX IF NOT EXISTS idx_plantios_talhao ON plantios(talhao_id);
