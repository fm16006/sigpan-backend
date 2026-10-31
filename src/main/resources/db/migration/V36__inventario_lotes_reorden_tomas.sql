-- Inventario de insumos: punto de reorden, mermas, lotes con vencimiento, unidades alternas y toma fisica.

-- HU-13: punto de reorden y cantidad sugerida de compra.
ALTER TABLE materias_primas
    ADD COLUMN IF NOT EXISTS punto_reorden NUMERIC(10, 3) NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS cantidad_reorden NUMERIC(10, 3);

-- Los que ya tenian minimo arrancan con el reorden en el doble del minimo.
UPDATE materias_primas SET punto_reorden = stock_minimo * 2 WHERE punto_reorden = 0 AND stock_minimo > 0;

-- HU-14 y HU-67: clase del movimiento (MERMA, AJUSTE, TOMA_FISICA...) y lotes de donde salio.
ALTER TABLE movimientos_inventario
    ADD COLUMN IF NOT EXISTS clase VARCHAR(20),
    ADD COLUMN IF NOT EXISTS lotes VARCHAR(255);

-- HU-66: unidades alternas de compra con su factor a la unidad base.
CREATE TABLE IF NOT EXISTS unidades_materia_prima (
    id               SERIAL PRIMARY KEY,
    materia_prima_id INTEGER        NOT NULL REFERENCES materias_primas (id) ON DELETE CASCADE,
    nombre           VARCHAR(30)    NOT NULL,
    factor           NUMERIC(12, 4) NOT NULL CHECK (factor > 0),
    CONSTRAINT uq_unidad_materia UNIQUE (materia_prima_id, nombre)
);

-- HU-65: lote, vencimiento y unidad en la linea de compra.
ALTER TABLE compras_detalle
    ADD COLUMN IF NOT EXISTS lote VARCHAR(40),
    ADD COLUMN IF NOT EXISTS fecha_vencimiento DATE,
    ADD COLUMN IF NOT EXISTS unidad VARCHAR(30),
    ADD COLUMN IF NOT EXISTS cantidad_unidad NUMERIC(10, 3),
    ADD COLUMN IF NOT EXISTS costo_unidad NUMERIC(12, 4);

-- HU-65 y HU-67: lotes con existencia propia.
CREATE TABLE IF NOT EXISTS lotes_materia_prima (
    id                SERIAL PRIMARY KEY,
    materia_prima_id  INTEGER        NOT NULL REFERENCES materias_primas (id),
    compra_detalle_id INTEGER REFERENCES compras_detalle (id),
    numero            VARCHAR(40),
    fecha_vencimiento DATE,
    fecha_ingreso     TIMESTAMP      NOT NULL DEFAULT now(),
    cantidad_inicial  NUMERIC(10, 3) NOT NULL,
    cantidad          NUMERIC(10, 3) NOT NULL CHECK (cantidad >= 0)
);

CREATE INDEX IF NOT EXISTS ix_lotes_materia_vencimiento
    ON lotes_materia_prima (materia_prima_id, fecha_vencimiento) WHERE cantidad > 0;

-- HU-54: toma fisica.
CREATE TABLE IF NOT EXISTS tomas_fisicas (
    id           SERIAL PRIMARY KEY,
    fecha        TIMESTAMP   NOT NULL DEFAULT now(),
    fecha_cierre TIMESTAMP,
    estado       VARCHAR(10) NOT NULL DEFAULT 'ABIERTA' CHECK (estado IN ('ABIERTA', 'CERRADA', 'ANULADA')),
    usuario_id   INTEGER REFERENCES usuarios (id),
    observacion  VARCHAR(255)
);

-- Una sola toma abierta a la vez.
CREATE UNIQUE INDEX IF NOT EXISTS uq_toma_abierta ON tomas_fisicas (estado) WHERE estado = 'ABIERTA';

CREATE TABLE IF NOT EXISTS tomas_fisicas_detalle (
    id               SERIAL PRIMARY KEY,
    toma_id          INTEGER        NOT NULL REFERENCES tomas_fisicas (id) ON DELETE CASCADE,
    materia_prima_id INTEGER        NOT NULL REFERENCES materias_primas (id),
    saldo_sistema    NUMERIC(10, 3) NOT NULL,
    contado          NUMERIC(10, 3),
    CONSTRAINT uq_toma_materia UNIQUE (toma_id, materia_prima_id)
);

-- Lo que ya habia queda como un lote sin numero ni vencimiento, para que lotes y saldo cuadren.
INSERT INTO lotes_materia_prima (materia_prima_id, cantidad_inicial, cantidad)
SELECT materia_prima_id, SUM(cantidad), SUM(cantidad)
FROM inventario_materia_prima
WHERE cantidad > 0
GROUP BY materia_prima_id;
