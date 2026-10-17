INSERT INTO eventos (titulo, descripcion, estado)
SELECT nuevo.titulo, nuevo.descripcion, TRUE
FROM (VALUES
          ('CREAR_CUENTA', 'Creacion de una cuenta de usuario'),
          ('CONFIRMAR_CUENTA', 'Confirmacion del correo de una cuenta'),
          ('ACTUALIZAR_DATOS_CUENTA', 'Actualizacion de los datos de una cuenta'),
          ('LOGIN', 'Inicio de sesion'),
          ('ENVIO_CORREO', 'Envio de un correo'),
          ('PETICION_PEDIDO', 'Registro de un pedido en linea'),
          ('PEDIDO_ACTUALIZADO', 'Cambio de estado de un pedido'),
          ('REGISTRO_INFORMACION', 'Creacion de un registro'),
          ('ACTUALIZACION_INFORMACION', 'Modificacion de un registro'),
          ('ELIMINAR_INFORMACION', 'Eliminacion de un registro')
     ) AS nuevo (titulo, descripcion)
WHERE NOT EXISTS (SELECT 1 FROM eventos e WHERE e.titulo = nuevo.titulo);
