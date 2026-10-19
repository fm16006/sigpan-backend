-- HU-59: datos de la empresa (tabla de una sola fila).
-- Se siembra con los mismos textos que hasta ahora estaban fijos en el frontend
-- (BUSINESS_INFO), para que el ticket no cambie hasta que un administrador lo edite.
CREATE TABLE IF NOT EXISTS empresa (
    id                INTEGER      PRIMARY KEY CHECK (id = 1),
    razon_social      VARCHAR(120) NOT NULL,
    nombre_comercial  VARCHAR(100) NOT NULL,
    nit               VARCHAR(17)  NOT NULL,
    nrc               VARCHAR(9)   NOT NULL,
    giro              VARCHAR(150) NOT NULL,
    direccion         VARCHAR(200) NOT NULL,
    telefono          VARCHAR(20)  NOT NULL,
    correo            VARCHAR(100),
    logo_url          VARCHAR(500),
    logo_blob         VARCHAR(300),
    actualizado_en    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO empresa (id, razon_social, nombre_comercial, nit, nrc, giro, direccion, telefono)
VALUES (1, 'SigPan, S.A. de C.V.', 'Panadería SigPan', '0000-000000-000-0', '000000-0',
        'Elaboración y venta de pan', 'San Salvador, El Salvador', '0000-0000')
ON CONFLICT (id) DO NOTHING;
