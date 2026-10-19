-- HU-18: merma esperada de proceso (DD-06) guardada en la formula
ALTER TABLE formulas
    ADD COLUMN porcentaje_merma NUMERIC(5,2) NOT NULL DEFAULT 0;

ALTER TABLE formulas
    ADD CONSTRAINT ck_formulas_porcentaje_merma CHECK (porcentaje_merma BETWEEN 0 AND 100);
