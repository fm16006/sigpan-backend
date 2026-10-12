ALTER TABLE public.materias_primas
DROP COLUMN IF EXISTS stock,
    DROP COLUMN IF EXISTS stock_minimo;