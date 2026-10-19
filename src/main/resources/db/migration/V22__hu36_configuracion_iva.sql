-- HU-36: el IVA pasa a ser configurable desde los datos de la empresa.
-- Por defecto nada cambia: el IVA aplica, va incluido en el precio y la tasa es 13 %.
-- No depende de nombres de restricciones ni indices de migraciones anteriores (en produccion
-- el esquema original lo creo Hibernate); las restricciones nuevas llevan nombre propio.

-- Configuracion vigente (tabla de una sola fila).
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS aplica_iva   BOOLEAN      NOT NULL DEFAULT TRUE;
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS iva_incluido BOOLEAN      NOT NULL DEFAULT TRUE;
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS tasa_iva     NUMERIC(5,2) NOT NULL DEFAULT 13.00;

ALTER TABLE empresa DROP CONSTRAINT IF EXISTS ck_empresa_tasa_iva_rango;
ALTER TABLE empresa ADD CONSTRAINT ck_empresa_tasa_iva_rango CHECK (tasa_iva >= 0 AND tasa_iva <= 100);

-- Producto exento de IVA.
ALTER TABLE productos ADD COLUMN IF NOT EXISTS exento_iva BOOLEAN NOT NULL DEFAULT FALSE;

-- Cada venta y cada pedido en linea (tabla ventas) guardan su desglose y la configuracion con la
-- que se calcularon: cambiar la configuracion despues no modifica lo ya registrado.
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS aplica_iva        BOOLEAN        NOT NULL DEFAULT TRUE;
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS iva_incluido      BOOLEAN        NOT NULL DEFAULT TRUE;
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS tasa_iva_aplicada NUMERIC(5,2)   NOT NULL DEFAULT 13.00;
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS ventas_gravadas   NUMERIC(10,2)  NOT NULL DEFAULT 0;
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS ventas_exentas    NUMERIC(10,2)  NOT NULL DEFAULT 0;
ALTER TABLE ventas ADD COLUMN IF NOT EXISTS iva               NUMERIC(10,2)  NOT NULL DEFAULT 0;

-- Si la linea fue exenta cuando se vendio (para el precio sin IVA del comprobante de credito fiscal).
ALTER TABLE venta_detalle ADD COLUMN IF NOT EXISTS exento BOOLEAN NOT NULL DEFAULT FALSE;

-- Las ventas existentes se calcularon con el criterio de siempre: todo gravado, IVA incluido al 13 %.
UPDATE ventas
   SET ventas_gravadas = ROUND(total / 1.13, 2),
       iva             = total - ROUND(total / 1.13, 2),
       ventas_exentas  = 0
 WHERE ventas_gravadas = 0 AND ventas_exentas = 0 AND iva = 0 AND total > 0;
